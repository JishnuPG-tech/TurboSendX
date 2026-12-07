package com.example.core.network

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.example.core.domain.DeviceType
import com.example.core.domain.Formatters
import com.example.core.domain.IncomingOffer
import com.example.core.domain.ItemKind
import com.example.core.domain.Peer
import com.example.core.domain.SharedItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.RandomAccessFile
import java.net.Socket
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLServerSocket

val ProtocolJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

@Serializable
data class OfferFileDto(
    val index: Int,
    val name: String,
    val bytes: Long,
    val kind: String,
    val mime: String
)

@Serializable
data class OfferRequestDto(
    val senderId: String,
    val senderName: String,
    val senderType: String,
    val senderPort: Int,
    val files: List<OfferFileDto>,
    val directSsid: String? = null,
    val directPass: String? = null
)

@Serializable
data class OfferResponseDto(
    val offerId: String,
    val status: String,
    val sessionId: String? = null,
    val token: String? = null
)

@Serializable
data class OffsetsResponseDto(
    val offsets: Map<Int, Long>
)

@Serializable
data class ControlRequestDto(
    val action: String // "pause", "resume", "cancel"
)

@Serializable
data class CompleteRequestDto(
    val index: Int,
    val sha256: String
)

@Serializable
data class CompleteResponseDto(
    val status: String // "ok" or "mismatch"
)

@Serializable
data class HelloRequestDto(
    val id: String,
    val name: String,
    val type: String = "Phone",
    val port: Int = 53317,
    val fp: String = "",
    val token: String = ""
)

data class ReceiveCallbacks(
    val onOfferReceived: (IncomingOffer) -> Unit,
    val onPeerHello: ((Peer) -> Unit)? = null,
    val onDirectLinkOffered: ((String, String) -> Unit)? = null,
    val onOfferExpired: (String) -> Unit,
    val onReceiveStarted: (sessionId: String, offer: IncomingOffer) -> Unit,
    val onFileProgress: (sessionId: String, fileIndex: Int, doneBytes: Long, totalBytes: Long) -> Unit,
    val onFileCompleted: (sessionId: String, fileIndex: Int, sha256: String, savedUri: String) -> Unit,
    val onFileFailed: (sessionId: String, fileIndex: Int) -> Unit,
    val onRemoteControl: (sessionId: String, action: String) -> Unit,
    val getSaveTreeUri: () -> String?,
    val shouldAutoAccept: () -> Boolean
)

/**
 * Local HTTPS/TLS 1.1+ server for TurboSend peer-to-peer protocol (PRD 7.6).
 */
class TransferProtocolServer(
    private val context: Context,
    private val tlsManager: TlsIdentityManager,
    private val callbacks: ReceiveCallbacks
) {
    companion object {
        const val DEFAULT_PORT = 53317
        const val OFFER_EXPIRY_MS = 60_000L
        private const val RATE_LIMIT_WINDOW_MS = 60_000L
        private const val MAX_OFFERS_PER_MIN = 10
        private const val STREAM_BUFFER_SIZE = 1024 * 1024
    }

    private data class PendingOfferRecord(
        val offer: IncomingOffer,
        var status: String = "pending", // pending, accepted, declined, expired
        var sessionId: String? = null,
        var token: String? = null
    )

    private data class ReceiveSession(
        val sessionId: String,
        val token: String,
        val offer: IncomingOffer,
        val stagingDir: File,
        val offsets: ConcurrentHashMap<Int, Long> = ConcurrentHashMap(),
        val partFiles: ConcurrentHashMap<Int, File> = ConcurrentHashMap(),
        @Volatile var paused: Boolean = false,
        @Volatile var cancelled: Boolean = false
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: SSLServerSocket? = null
    private var acceptJob: Job? = null
    private val offers = ConcurrentHashMap<String, PendingOfferRecord>()
    private val sessions = ConcurrentHashMap<String, ReceiveSession>()
    private val rateLimiter = ConcurrentHashMap<String, MutableList<Long>>()

    @Volatile
    var boundPort: Int = 0
        private set

    fun start(preferredPort: Int = DEFAULT_PORT): Int {
        if (serverSocket != null && boundPort > 0) return boundPort
        val factory = tlsManager.getServerSslContext().serverSocketFactory
        var bound: SSLServerSocket? = null
        for (port in preferredPort..(preferredPort + 35)) {
            val attempt = runCatching {
                factory.createServerSocket(port) as SSLServerSocket
            }.getOrNull()
            if (attempt != null) {
                bound = attempt
                break
            }
        }
        if (bound == null) {
            bound = runCatching { factory.createServerSocket(0) as SSLServerSocket }.getOrNull()
        }
        val socket = bound ?: return 0
        serverSocket = socket
        boundPort = socket.localPort

        acceptJob = scope.launch {
            while (isActive && !socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                launch {
                    runCatching { handleClient(client) }
                        .onFailure { android.util.Log.w("TurboSendQR", "server client error: ${it.javaClass.simpleName}: ${it.message}") }
                }
            }
        }
        return boundPort
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        boundPort = 0
    }

    fun acceptOffer(offerId: String): String? {
        val record = offers[offerId] ?: return null
        if (record.status != "pending") return record.sessionId
        val sessionId = UUID.randomUUID().toString()
        val token = UUID.randomUUID().toString()
        val stagingDir = File(context.cacheDir, "recv_$sessionId").apply { mkdirs() }
        val session = ReceiveSession(
            sessionId = sessionId,
            token = token,
            offer = record.offer,
            stagingDir = stagingDir
        )
        sessions[sessionId] = session
        record.status = "accepted"
        record.sessionId = sessionId
        record.token = token
        callbacks.onReceiveStarted(sessionId, record.offer)
        return sessionId
    }

    fun declineOffer(offerId: String) {
        offers[offerId]?.let { rec ->
            if (rec.status == "pending") rec.status = "declined"
        }
    }

    fun setSessionPaused(sessionId: String, paused: Boolean) {
        sessions[sessionId]?.paused = paused
    }

    fun cancelSession(sessionId: String) {
        sessions[sessionId]?.cancelled = true
    }

    private fun handleClient(socket: Socket) {
        socket.use { sock ->
            sock.soTimeout = 30_000
            sock.tcpNoDelay = true
            sock.sendBufferSize = STREAM_BUFFER_SIZE
            sock.receiveBufferSize = STREAM_BUFFER_SIZE
            val input = BufferedInputStream(sock.getInputStream(), STREAM_BUFFER_SIZE)
            val output = BufferedOutputStream(sock.getOutputStream(), STREAM_BUFFER_SIZE)
            val reqLine = readAsciiLine(input) ?: return
            val parts = reqLine.split(' ')
            if (parts.size < 2) return
            val method = parts[0]
            val path = parts[1].substringBefore('?')

            val headers = HashMap<String, String>()
            while (true) {
                val line = readAsciiLine(input) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    headers[line.substring(0, colon).trim().lowercase()] =
                        line.substring(colon + 1).trim()
                }
            }

            val remoteIp = sock.inetAddress?.hostAddress.orEmpty()
            val contentLength = headers["content-length"]?.toLongOrNull() ?: 0L

            when {
                method == "POST" && path == "/v1/hello" -> {
                    handleHelloPost(remoteIp, input, contentLength, output)
                }
                method == "POST" && path == "/v1/offer" -> {
                    handleOfferPost(remoteIp, input, contentLength, output)
                }
                method == "GET" && path.startsWith("/v1/offer/") -> {
                    val offerId = path.removePrefix("/v1/offer/")
                    handleOfferGet(offerId, output)
                }
                method == "GET" && path.startsWith("/v1/session/") && path.endsWith("/offsets") -> {
                    val sessionId = path.removePrefix("/v1/session/").removeSuffix("/offsets")
                    handleOffsetsGet(sessionId, headers, output)
                }
                method == "PUT" && path.startsWith("/v1/session/") && path.contains("/file/") -> {
                    val tail = path.removePrefix("/v1/session/")
                    val sessionId = tail.substringBefore("/file/")
                    val index = tail.substringAfter("/file/").toIntOrNull() ?: -1
                    handleFilePut(sessionId, index, headers, input, contentLength, output)
                }
                method == "POST" && path.startsWith("/v1/session/") && path.endsWith("/control") -> {
                    val sessionId = path.removePrefix("/v1/session/").removeSuffix("/control")
                    handleControlPost(sessionId, headers, input, contentLength, output)
                }
                method == "POST" && path.startsWith("/v1/session/") && path.endsWith("/complete") -> {
                    val sessionId = path.removePrefix("/v1/session/").removeSuffix("/complete")
                    handleCompletePost(sessionId, headers, input, contentLength, output)
                }
                else -> writeJson(output, 404, """{"error":"not_found"}""")
            }
        }
    }

    private fun handleHelloPost(
        remoteIp: String,
        input: InputStream,
        contentLength: Long,
        output: BufferedOutputStream
    ) {
        val bodyStr = if (contentLength in 1..4096) {
            readExactBytes(input, contentLength.toInt()).toString(Charsets.UTF_8)
        } else {
            ""
        }
        val req = runCatching { ProtocolJson.decodeFromString<HelloRequestDto>(bodyStr) }.getOrNull()
        if (req != null) {
            val peer = Peer(
                id = req.id.ifBlank { remoteIp },
                name = req.name.ifBlank { "Receiver" },
                type = if (req.type.equals("PC", ignoreCase = true)) DeviceType.Pc else DeviceType.Phone,
                addresses = listOf(remoteIp),
                port = req.port,
                fingerprint = req.fp,
                fastLink = true
            )
            callbacks.onPeerHello?.invoke(peer)
            writeJson(output, 200, """{"ok":true}""")
        } else {
            writeJson(output, 400, """{"error":"invalid_hello"}""")
        }
    }

    private fun handleOfferPost(
        remoteIp: String,
        input: InputStream,
        contentLength: Long,
        output: BufferedOutputStream
    ) {
        if (!allowRateLimit(remoteIp)) {
            writeJson(output, 429, """{"error":"rate_limited"}""")
            return
        }
        if (contentLength <= 0L || contentLength > 2 * 1024 * 1024L) {
            writeJson(output, 400, """{"error":"invalid_body"}""")
            return
        }
        val bodyStr = readExactBytes(input, contentLength.toInt()).toString(Charsets.UTF_8)
        val req = runCatching { ProtocolJson.decodeFromString<OfferRequestDto>(bodyStr) }.getOrNull()
        if (req == null || req.files.isEmpty() || req.files.any { it.bytes < 0L || it.name.isBlank() }) {
            writeJson(output, 400, """{"error":"invalid_manifest"}""")
            return
        }

        val offerId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val items = req.files.map { dto ->
            val safeName = Formatters.sanitizeFileName(dto.name)
            val kind = runCatching { ItemKind.valueOf(dto.kind) }
                .getOrDefault(Formatters.inferItemKind(safeName, dto.mime))
            SharedItem(
                uri = "",
                name = safeName,
                bytes = dto.bytes,
                kind = kind,
                mime = dto.mime.ifBlank { "application/octet-stream" }
            )
        }
        val offer = IncomingOffer(
            offerId = offerId,
            senderId = req.senderId.take(64),
            senderName = req.senderName.take(24).ifBlank { "Device" },
            senderType = if (req.senderType.equals("Pc", ignoreCase = true)) DeviceType.Pc else DeviceType.Phone,
            senderAddress = remoteIp,
            senderPort = req.senderPort,
            files = items,
            totalBytes = items.sumOf { it.bytes },
            receivedAtMillis = now,
            expiresAtMillis = now + OFFER_EXPIRY_MS
        )

        val record = PendingOfferRecord(offer = offer)
        offers[offerId] = record

        if (callbacks.shouldAutoAccept() && NetworkUtils.getAvailableStorageBytes() >= offer.totalBytes) {
            acceptOffer(offerId)
        } else {
            if (!req.directSsid.isNullOrBlank() && !req.directPass.isNullOrBlank()) {
                callbacks.onDirectLinkOffered?.invoke(req.directSsid, req.directPass)
            }
            callbacks.onOfferReceived(offer)
            scope.launch {
                delay(OFFER_EXPIRY_MS)
                val current = offers[offerId]
                if (current != null && current.status == "pending") {
                    current.status = "expired"
                    callbacks.onOfferExpired(offerId)
                }
            }
        }

        val resp = OfferResponseDto(
            offerId = offerId,
            status = record.status,
            sessionId = record.sessionId,
            token = record.token
        )
        writeJson(output, 200, ProtocolJson.encodeToString(resp))
    }

    private fun handleOfferGet(offerId: String, output: BufferedOutputStream) {
        val record = offers[offerId]
        if (record == null) {
            writeJson(output, 404, """{"error":"unknown_offer"}""")
            return
        }
        if (record.status == "pending" && System.currentTimeMillis() > record.offer.expiresAtMillis) {
            record.status = "expired"
            callbacks.onOfferExpired(offerId)
        }
        val resp = OfferResponseDto(
            offerId = offerId,
            status = record.status,
            sessionId = record.sessionId,
            token = record.token
        )
        writeJson(output, 200, ProtocolJson.encodeToString(resp))
    }

    private fun handleOffsetsGet(
        sessionId: String,
        headers: Map<String, String>,
        output: BufferedOutputStream
    ) {
        val session = validateSession(sessionId, headers) ?: run {
            writeJson(output, 403, """{"error":"unauthorized"}""")
            return
        }
        val resp = OffsetsResponseDto(offsets = session.offsets.toMap())
        writeJson(output, 200, ProtocolJson.encodeToString(resp))
    }

    private fun handleFilePut(
        sessionId: String,
        fileIndex: Int,
        headers: Map<String, String>,
        input: InputStream,
        contentLength: Long,
        output: BufferedOutputStream
    ) {
        val session = validateSession(sessionId, headers) ?: run {
            writeJson(output, 403, """{"error":"unauthorized"}""")
            return
        }
        val fileMeta = session.offer.files.getOrNull(fileIndex) ?: run {
            writeJson(output, 404, """{"error":"invalid_index"}""")
            return
        }
        val startOffset = parseContentRangeStart(headers["content-range"]) ?: 0L
        val declaredTotal = fileMeta.bytes
        if (startOffset < 0L || startOffset + contentLength > declaredTotal) {
            // PRD 7.6: stop if a sender exceeds declared size
            writeJson(output, 413, """{"error":"size_exceeded"}""")
            return
        }

        val partFile = session.partFiles.computeIfAbsent(fileIndex) {
            File(session.stagingDir, "part_$fileIndex.bin")
        }

        var written = startOffset
        var lastEmit = 0L
        try {
            RandomAccessFile(partFile, "rw").use { raf ->
                raf.seek(startOffset)
                val buf = ByteArray(1024 * 1024)
                var remaining = contentLength
                while (remaining > 0L) {
                    if (session.cancelled) {
                        writeJson(output, 499, """{"error":"cancelled"}""")
                        return
                    }
                    while (session.paused && !session.cancelled) {
                        Thread.sleep(150L)
                    }
                    val toRead = minOf(buf.size.toLong(), remaining).toInt()
                    val read = input.read(buf, 0, toRead)
                    if (read <= 0) break
                    raf.write(buf, 0, read)
                    written += read
                    remaining -= read
                    session.offsets[fileIndex] = written
                    val now = System.currentTimeMillis()
                    if (now - lastEmit >= 250L || remaining == 0L) {
                        lastEmit = now
                        callbacks.onFileProgress(sessionId, fileIndex, written, declaredTotal)
                    }
                }
            }
            writeJson(output, 200, """{"written":$written}""")
        } catch (_: Exception) {
            callbacks.onFileFailed(sessionId, fileIndex)
            writeJson(output, 500, """{"error":"io_error"}""")
        }
    }

    private fun handleControlPost(
        sessionId: String,
        headers: Map<String, String>,
        input: InputStream,
        contentLength: Long,
        output: BufferedOutputStream
    ) {
        val body = if (contentLength in 1..4096) {
            readExactBytes(input, contentLength.toInt()).toString(Charsets.UTF_8)
        } else {
            ""
        }
        val dto = runCatching { ProtocolJson.decodeFromString<ControlRequestDto>(body) }.getOrNull()
        val session = sessions[sessionId]
        if (session != null) {
            when (dto?.action) {
                "pause" -> session.paused = true
                "resume" -> session.paused = false
                "cancel" -> session.cancelled = true
            }
        }
        dto?.action?.let { callbacks.onRemoteControl(sessionId, it) }
        writeJson(output, 200, """{"ok":true}""")
    }

    private fun handleCompletePost(
        sessionId: String,
        headers: Map<String, String>,
        input: InputStream,
        contentLength: Long,
        output: BufferedOutputStream
    ) {
        val session = validateSession(sessionId, headers) ?: run {
            writeJson(output, 403, """{"error":"unauthorized"}""")
            return
        }
        val body = if (contentLength in 1..4096) {
            readExactBytes(input, contentLength.toInt()).toString(Charsets.UTF_8)
        } else {
            ""
        }
        val req = runCatching { ProtocolJson.decodeFromString<CompleteRequestDto>(body) }.getOrNull()
        val fileMeta = req?.let { session.offer.files.getOrNull(it.index) }
        val partFile = req?.let { session.partFiles[it.index] }
        if (req == null || fileMeta == null || partFile == null || !partFile.exists()) {
            writeJson(output, 400, """{"error":"missing_file"}""")
            return
        }

        val actualSha = computeFileSha256(partFile)
        if (!actualSha.equals(req.sha256, ignoreCase = true)) {
            // Reset offset so sender can retry corrupt file
            partFile.delete()
            session.offsets[req.index] = 0L
            writeJson(output, 200, ProtocolJson.encodeToString(CompleteResponseDto("mismatch")))
            return
        }

        val savedUri = commitReceivedFile(partFile, fileMeta.name, fileMeta.mime)
        partFile.delete()
        callbacks.onFileCompleted(sessionId, req.index, actualSha, savedUri)
        writeJson(output, 200, ProtocolJson.encodeToString(CompleteResponseDto("ok")))
    }

    private fun commitReceivedFile(partFile: File, rawName: String, mime: String): String {
        val treeUriStr = callbacks.getSaveTreeUri()
        if (!treeUriStr.isNullOrBlank()) {
            val treeUri = runCatching { Uri.parse(treeUriStr) }.getOrNull()
            val tree = treeUri?.let { DocumentFile.fromTreeUri(context, it) }
            if (tree != null && tree.canWrite()) {
                val existing = tree.listFiles().mapNotNull { it.name }.toSet()
                val finalName = Formatters.deduplicateFileName(rawName, existing)
                val target = tree.createFile(mime.ifBlank { "application/octet-stream" }, finalName)
                if (target != null) {
                    context.contentResolver.openOutputStream(target.uri)?.use { out ->
                        FileInputStream(partFile).use { input ->
                            input.copyTo(out, STREAM_BUFFER_SIZE)
                        }
                    }
                    return target.uri.toString()
                }
            }
        }

        // Default: Downloads/TurboSend via MediaStore on API 29+ or direct Downloads dir on API < 29
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val finalName = Formatters.sanitizeFileName(rawName)
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, finalName)
                put(MediaStore.Downloads.MIME_TYPE, mime.ifBlank { "application/octet-stream" })
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/TurboSend")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(partFile).use { input ->
                        input.copyTo(out, STREAM_BUFFER_SIZE)
                    }
                }
                val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
                return uri.toString()
            }
        }

        val fallbackDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "TurboSend")
            .apply { mkdirs() }
        val existing = fallbackDir.list()?.toSet().orEmpty()
        val finalName = Formatters.deduplicateFileName(rawName, existing)
        val outFile = File(fallbackDir, finalName)
        FileInputStream(partFile).use { input ->
            FileOutputStream(outFile).use { out ->
                input.copyTo(out, STREAM_BUFFER_SIZE)
            }
        }
        return Uri.fromFile(outFile).toString()
    }

    private fun validateSession(sessionId: String, headers: Map<String, String>): ReceiveSession? {
        val session = sessions[sessionId] ?: return null
        val token = headers["x-turbosend-token"] ?: return null
        return if (session.token == token) session else null
    }

    private fun allowRateLimit(ip: String): Boolean {
        val now = System.currentTimeMillis()
        val timestamps = rateLimiter.computeIfAbsent(ip) { mutableListOf() }
        synchronized(timestamps) {
            timestamps.removeAll { now - it > RATE_LIMIT_WINDOW_MS }
            if (timestamps.size >= MAX_OFFERS_PER_MIN) return false
            timestamps.add(now)
            return true
        }
    }

    private fun parseContentRangeStart(header: String?): Long? {
        if (header.isNullOrBlank()) return null
        // Format: bytes <start>-<end>/<total>
        return header.removePrefix("bytes ").substringBefore('-').trim().toLongOrNull()
    }

    private fun readAsciiLine(input: InputStream): String? {
        val sb = StringBuilder()
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) return if (sb.isEmpty()) null else sb.toString()
            if (b == '\n'.code) {
                if (prev == '\r'.code && sb.isNotEmpty()) sb.setLength(sb.length - 1)
                return sb.toString()
            }
            sb.append(b.toChar())
            prev = b
        }
    }

    private fun readExactBytes(input: InputStream, count: Int): ByteArray {
        val out = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(out, offset, count - offset)
            if (read <= 0) break
            offset += read
        }
        return if (offset == count) out else out.copyOf(offset)
    }

    private fun writeJson(out: BufferedOutputStream, code: Int, json: String) {
        val reason = when (code) {
            200 -> "OK"
            400 -> "Bad Request"
            403 -> "Forbidden"
            404 -> "Not Found"
            413 -> "Payload Too Large"
            429 -> "Too Many Requests"
            else -> "Error"
        }
        val bytes = json.toByteArray(Charsets.UTF_8)
        val headers = "HTTP/1.1 $code $reason\r\n" +
            "Content-Type: application/json\r\n" +
            "Content-Length: ${bytes.size}\r\n" +
            "Connection: close\r\n\r\n"
        out.write(headers.toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    private fun computeFileSha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(STREAM_BUFFER_SIZE)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                md.update(buf, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}

/**
 * Peer-to-peer HTTPS client using OkHttp with TLS certificate fingerprint pinning.
 */
class TransferProtocolClient(
    private val context: Context,
    private val tlsManager: TlsIdentityManager
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val octetMediaType = "application/octet-stream".toMediaType()

    fun buildClientForPeer(peer: Peer): OkHttpClient {
        val (sslCtx, tm) = tlsManager.createPinnedClientSslContext(peer.fingerprint)
        return OkHttpClient.Builder()
            .sslSocketFactory(sslCtx.socketFactory, tm)
            .hostnameVerifier { _, _ -> true } // LAN IP pinned strictly via leaf certificate SHA-256
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    /**
     * @param targetFingerprint  fingerprint of the SENDER's cert (from the QR) — used to pin the connection.
     * @param selfFingerprint    fingerprint of THIS device's cert — what the sender must pin when it
     *                           connects back with the offer. (Previously the sender's fp was sent here.)
     */
    fun sendHello(
        targetIp: String,
        targetPort: Int,
        targetFingerprint: String,
        selfId: String,
        selfName: String,
        selfPort: Int,
        selfFingerprint: String,
        token: String
    ): Boolean {
        val dummyPeer = Peer(
            id = "group-owner",
            name = "Group Owner",
            type = DeviceType.Phone,
            addresses = listOf(targetIp),
            port = targetPort,
            fingerprint = targetFingerprint,
            fastLink = true
        )
        val httpClient = buildClientForPeer(dummyPeer)
        val reqDto = HelloRequestDto(
            id = selfId,
            name = selfName,
            type = "Phone",
            port = selfPort,
            fp = selfFingerprint,
            token = token
        )
        val req = Request.Builder()
            .url("https://$targetIp:$targetPort/v1/hello")
            .post(ProtocolJson.encodeToString(reqDto).toRequestBody(jsonMediaType))
            .build()
        return try {
            httpClient.newCall(req).execute().use { resp ->
                android.util.Log.d("TurboSendQR", "hello -> $targetIp:$targetPort http=${resp.code}")
                resp.isSuccessful
            }
        } catch (t: Throwable) {
            android.util.Log.w("TurboSendQR", "hello to $targetIp:$targetPort failed: ${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    fun sendOffer(
        client: OkHttpClient,
        peer: Peer,
        selfId: String,
        selfName: String,
        selfPort: Int,
        items: List<SharedItem>,
        directSsid: String? = null,
        directPass: String? = null
    ): OfferResponseDto? {
        val host = peer.primaryAddress ?: return null
        val reqDto = OfferRequestDto(
            senderId = selfId,
            senderName = selfName,
            senderType = "Phone",
            senderPort = selfPort,
            files = items.mapIndexed { idx, item ->
                OfferFileDto(
                    index = idx,
                    name = item.name,
                    bytes = item.bytes,
                    kind = item.kind.name,
                    mime = item.mime
                )
            },
            directSsid = directSsid,
            directPass = directPass
        )
        val req = Request.Builder()
            .url("https://$host:${peer.port}/v1/offer")
            .post(ProtocolJson.encodeToString(reqDto).toRequestBody(jsonMediaType))
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                ProtocolJson.decodeFromString<OfferResponseDto>(body)
            }
        }.onFailure {
            android.util.Log.w("TurboSendQR", "offer to $host:${peer.port} failed: ${it.javaClass.simpleName}: ${it.message}")
        }.getOrNull()
    }

    fun pollOffer(client: OkHttpClient, peer: Peer, offerId: String): OfferResponseDto? {
        val host = peer.primaryAddress ?: return null
        val req = Request.Builder()
            .url("https://$host:${peer.port}/v1/offer/$offerId")
            .get()
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string() ?: return@use null
                ProtocolJson.decodeFromString<OfferResponseDto>(body)
            }
        }.getOrNull()
    }

    fun fetchOffsets(
        client: OkHttpClient,
        peer: Peer,
        sessionId: String,
        token: String
    ): Map<Int, Long> {
        val host = peer.primaryAddress ?: return emptyMap()
        val req = Request.Builder()
            .url("https://$host:${peer.port}/v1/session/$sessionId/offsets")
            .header("X-TurboSend-Token", token)
            .get()
            .build()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyMap()
                val body = resp.body?.string() ?: return@use emptyMap()
                ProtocolJson.decodeFromString<OffsetsResponseDto>(body).offsets
            }
        }.getOrDefault(emptyMap())
    }

    fun sendControl(
        client: OkHttpClient,
        peer: Peer,
        sessionId: String,
        token: String,
        action: String
    ) {
        val host = peer.primaryAddress ?: return
        val req = Request.Builder()
            .url("https://$host:${peer.port}/v1/session/$sessionId/control")
            .header("X-TurboSend-Token", token)
            .post(ProtocolJson.encodeToString(ControlRequestDto(action)).toRequestBody(jsonMediaType))
            .build()
        runCatching { client.newCall(req).execute().close() }
    }

    fun streamFile(
        client: OkHttpClient,
        peer: Peer,
        sessionId: String,
        token: String,
        fileIndex: Int,
        item: SharedItem,
        startOffset: Long,
        isPaused: () -> Boolean,
        isCancelled: () -> Boolean,
        onBytesSent: (Long) -> Unit
    ): String? {
        val host = peer.primaryAddress ?: return null
        val remaining = (item.bytes - startOffset).coerceAtLeast(0L)
        val shaHex = computeItemSha256(item) ?: return null

        val body = object : RequestBody() {
            override fun contentType() = octetMediaType
            override fun contentLength() = remaining
            override fun writeTo(sink: BufferedSink) {
                val input = openItemStream(item) ?: throw java.io.IOException("Cannot open item")
                input.use { stream ->
                    var toSkip = startOffset
                    while (toSkip > 0L) {
                        val skipped = stream.skip(toSkip)
                        if (skipped <= 0L) break
                        toSkip -= skipped
                    }
                    val buf = ByteArray(1024 * 1024)
                    var sent = startOffset
                    while (sent < item.bytes) {
                        if (isCancelled()) throw java.io.IOException("Cancelled")
                        while (isPaused() && !isCancelled()) {
                            Thread.sleep(150L)
                        }
                        val read = stream.read(buf)
                        if (read <= 0) break
                        sink.write(buf, 0, read)
                        sent += read
                        onBytesSent(sent)
                    }
                    sink.flush()
                }
            }
        }

        val endByte = (item.bytes - 1L).coerceAtLeast(startOffset)
        val req = Request.Builder()
            .url("https://$host:${peer.port}/v1/session/$sessionId/file/$fileIndex")
            .header("X-TurboSend-Token", token)
            .header("Content-Range", "bytes $startOffset-$endByte/${item.bytes}")
            .put(body)
            .build()

        val putOk = runCatching {
            client.newCall(req).execute().use { it.isSuccessful }
        }.getOrDefault(false)
        if (!putOk) return null

        // Verify SHA-256 with receiver
        val completeReq = Request.Builder()
            .url("https://$host:${peer.port}/v1/session/$sessionId/complete")
            .header("X-TurboSend-Token", token)
            .post(
                ProtocolJson.encodeToString(CompleteRequestDto(fileIndex, shaHex))
                    .toRequestBody(jsonMediaType)
            )
            .build()
        val verified = runCatching {
            client.newCall(completeReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val text = resp.body?.string() ?: return@use false
                ProtocolJson.decodeFromString<CompleteResponseDto>(text).status == "ok"
            }
        }.getOrDefault(false)
        return if (verified) shaHex else null
    }

    private fun openItemStream(item: SharedItem): InputStream? {
        val uri = runCatching { Uri.parse(item.uri) }.getOrNull() ?: return null
        return if (uri.scheme == "file") {
            val f = File(uri.path ?: return null)
            if (f.exists() && f.canRead()) FileInputStream(f) else null
        } else {
            runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
        }
    }

    private fun computeItemSha256(item: SharedItem): String? {
        val stream = openItemStream(item) ?: return null
        return runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(1024 * 1024)
            stream.use { input ->
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    md.update(buf, 0, read)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }
}
