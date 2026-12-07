package com.example.core.network

import android.content.Context
import android.net.Uri
import com.example.core.domain.Formatters
import com.example.core.domain.SharedItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.net.ServerSocket
import java.net.Socket
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap

data class BrowserClient(
    val id: String,
    val remoteAddress: String,
    val userAgent: String,
    val approved: Boolean
)

data class WebShareState(
    val running: Boolean = false,
    val url: String? = null,
    val port: Int = 53317,
    val wifiAvailable: Boolean = true,
    val connectedCount: Int = 0,
    val pendingClients: List<BrowserClient> = emptyList()
)

/**
 * Plain HTTP read-only server for browser downloads (PRD 5.13 & 7.6).
 * Only runs while WebShare is open, serves only chosen items, requires on-phone tap to allow each new browser.
 */
class WebShareServer(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var sharedItems: List<SharedItem> = emptyList()
    private val clients = ConcurrentHashMap<String, BrowserClient>()

    private val _state = MutableStateFlow(WebShareState())
    val state: StateFlow<WebShareState> = _state.asStateFlow()

    fun start(items: List<SharedItem>, preferredPort: Int = 53317) {
        stop()
        sharedItems = items
        clients.clear()

        val ip = NetworkUtils.getLocalLanIpv4Address()
        if (ip == null) {
            _state.value = WebShareState(running = false, url = null, wifiAvailable = false)
            return
        }

        val boundSocket = bindPort(preferredPort)
        if (boundSocket == null) {
            _state.value = WebShareState(running = false, url = null, wifiAvailable = false)
            return
        }
        serverSocket = boundSocket
        val port = boundSocket.localPort
        _state.value = WebShareState(
            running = true,
            url = "http://$ip:$port",
            port = port,
            wifiAvailable = true,
            connectedCount = 0,
            pendingClients = emptyList()
        )

        acceptJob = scope.launch {
            while (isActive && !boundSocket.isClosed) {
                val socket = runCatching { boundSocket.accept() }.getOrNull() ?: break
                launch { handleConnection(socket) }
            }
        }
    }

    fun approveClient(clientId: String) {
        clients[clientId]?.let { existing ->
            clients[clientId] = existing.copy(approved = true)
            publishClientState()
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        clients.clear()
        _state.value = WebShareState(running = false)
    }

    private fun bindPort(preferredPort: Int): ServerSocket? {
        for (port in preferredPort..(preferredPort + 40)) {
            val socket = runCatching { ServerSocket(port) }.getOrNull()
            if (socket != null) return socket
        }
        return runCatching { ServerSocket(0) }.getOrNull()
    }

    private fun handleConnection(socket: Socket) {
        socket.use { sock ->
            sock.soTimeout = 30_000
            val reader = BufferedReader(InputStreamReader(BufferedInputStream(sock.getInputStream())))
            val out = BufferedOutputStream(sock.getOutputStream())
            val requestLine = reader.readLine() ?: return
            val parts = requestLine.split(' ')
            if (parts.size < 2) return
            val method = parts[0]
            val rawPath = parts[1]
            val path = rawPath.substringBefore('?')

            var userAgent = "Browser"
            var contentLength = -1L
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isEmpty()) break
                if (line.startsWith("User-Agent:", ignoreCase = true)) {
                    userAgent = line.substringAfter(':').trim().take(60)
                } else if (line.startsWith("Content-Length:", ignoreCase = true)) {
                    contentLength = line.substringAfter(':').trim().toLongOrNull() ?: -1L
                }
            }

            if (method != "GET" && method != "HEAD" && method != "POST") {
                writeTextResponse(out, "405 Method Not Allowed", "text/plain", "Method Not Allowed")
                return
            }

            val remoteIp = sock.inetAddress?.hostAddress ?: "unknown"
            val client = clients.computeIfAbsent(remoteIp) {
                BrowserClient(
                    id = remoteIp,
                    remoteAddress = remoteIp,
                    userAgent = simplifyUserAgent(userAgent),
                    approved = false
                )
            }
            publishClientState()

            if (!client.approved) {
                writeTextResponse(out, "200 OK", "text/html; charset=utf-8", buildWaitingHtml())
                return
            }

            if (method == "POST" && path.startsWith("/upload")) {
                handleBrowserUpload(rawPath, contentLength, sock.getInputStream(), out)
                return
            }

            if (path == "/" || path == "/index.html") {
                writeTextResponse(out, "200 OK", "text/html; charset=utf-8", buildLandingHtml())
                return
            }

            if (path.startsWith("/download/")) {
                val idx = path.removePrefix("/download/").toIntOrNull()
                val item = idx?.let { sharedItems.getOrNull(it) }
                if (item == null) {
                    writeTextResponse(out, "404 Not Found", "text/plain", "Not Found")
                    return
                }
                streamFile(out, item, headOnly = method == "HEAD")
                return
            }

            writeTextResponse(out, "404 Not Found", "text/plain", "Not Found")
        }
    }

    private fun streamFile(out: BufferedOutputStream, item: SharedItem, headOnly: Boolean) {
        val stream = openItemStream(item) ?: run {
            writeTextResponse(out, "404 Not Found", "text/plain", "File unavailable")
            return
        }
        stream.use { input ->
            val safeName = Formatters.sanitizeFileName(item.name)
            val encoded = URLEncoder.encode(safeName, "UTF-8").replace("+", "%20")
            val headers = buildString {
                append("HTTP/1.1 200 OK\r\n")
                append("Content-Type: ${item.mime.ifBlank { "application/octet-stream" }}\r\n")
                if (item.bytes > 0L) append("Content-Length: ${item.bytes}\r\n")
                append("Content-Disposition: attachment; filename=\"$safeName\"; filename*=UTF-8''$encoded\r\n")
                append("Connection: close\r\n\r\n")
            }
            out.write(headers.toByteArray(Charsets.UTF_8))
            if (!headOnly) {
                val buf = ByteArray(256 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    out.write(buf, 0, read)
                }
            }
            out.flush()
        }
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

    private fun writeTextResponse(
        out: BufferedOutputStream,
        status: String,
        contentType: String,
        body: String
    ) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val headers = buildString {
            append("HTTP/1.1 $status\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(headers.toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    private fun handleBrowserUpload(
        rawPath: String,
        contentLength: Long,
        input: java.io.InputStream,
        out: BufferedOutputStream
    ) {
        if (contentLength <= 0L) {
            writeTextResponse(out, "400 Bad Request", "application/json", """{"ok":false,"error":"Missing Content-Length"}""")
            return
        }
        val maxUploadBytes = 500L * 1024L * 1024L
        if (contentLength > maxUploadBytes) {
            writeTextResponse(out, "413 Payload Too Large", "application/json", """{"ok":false,"error":"Upload exceeds 500 MB limit"}""")
            return
        }
        val rawName = rawPath.substringAfter("name=", "upload_${System.currentTimeMillis()}.bin")
            .substringBefore("&")
        val decodedName = runCatching { java.net.URLDecoder.decode(rawName, "UTF-8") }.getOrDefault(rawName)
        val safeName = Formatters.sanitizeFileName(decodedName).ifBlank { "upload_${System.currentTimeMillis()}.bin" }

        val dir = java.io.File(
            android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS),
            "TurboSend"
        ).apply { mkdirs() }
        var dest = java.io.File(dir, safeName)
        if (dest.exists()) {
            val base = dest.nameWithoutExtension
            val ext = dest.extension.let { if (it.isNotEmpty()) ".$it" else "" }
            dest = java.io.File(dir, "${base}_${System.currentTimeMillis()}$ext")
        }

        val tempFile = java.io.File(dir, "${dest.name}.part")
        val buf = ByteArray(256 * 1024)
        var remaining = contentLength
        var completed = false
        try {
            java.io.FileOutputStream(tempFile).use { fos ->
                while (remaining > 0L) {
                    val toRead = minOf(buf.size.toLong(), remaining).toInt()
                    val read = input.read(buf, 0, toRead)
                    if (read <= 0) break
                    fos.write(buf, 0, read)
                    remaining -= read
                }
            }
            if (remaining > 0L) {
                writeTextResponse(out, "400 Bad Request", "application/json", """{"ok":false,"error":"Incomplete upload"}""")
                return
            }
            if (!tempFile.renameTo(dest)) {
                writeTextResponse(out, "500 Internal Server Error", "application/json", """{"ok":false,"error":"Failed to finalize upload"}""")
                return
            }
            completed = true
            writeTextResponse(out, "200 OK", "application/json", """{"ok":true,"name":"${dest.name}"}""")
        } finally {
            if (!completed && tempFile.exists()) {
                tempFile.delete()
            }
        }
    }

    private fun publishClientState() {
        val all = clients.values.toList()
        _state.value = _state.value.copy(
            connectedCount = all.count { it.approved },
            pendingClients = all.filter { !it.approved }
        )
    }

    private fun simplifyUserAgent(ua: String): String = when {
        ua.contains("Edg/", ignoreCase = true) -> "Edge"
        ua.contains("Firefox", ignoreCase = true) -> "Firefox"
        ua.contains("Chrome", ignoreCase = true) -> "Chrome"
        ua.contains("Safari", ignoreCase = true) -> "Safari"
        else -> "Browser"
    }

    private fun escapeHtml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun buildWaitingHtml(): String = """
        <!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
        <meta http-equiv="refresh" content="2">
        <title>TurboSend</title><style>
        body{background:#0B0D10;color:#F2F4F8;font:15px/1.5 system-ui,sans-serif;margin:0;display:grid;place-items:center;min-height:100vh;padding:18px}
        .c{background:#14181F;border:1px solid #232A35;border-radius:16px;padding:24px;max-width:380px;text-align:center}
        h1{margin:0 0 8px;font-size:22px}p{margin:0;color:#94A3B8;font-size:13px}
        </style></head><body><div class="c"><h1>Waiting for approval</h1>
        <p>Tap Allow on the sending phone to open these files.</p></div></body></html>
    """.trimIndent()

    private fun buildLandingHtml(): String {
        val rows = sharedItems.mapIndexed { idx, item ->
            """
            <div class="li">
              <div class="t"><b>${escapeHtml(item.name)}</b><span>${escapeHtml(Formatters.formatBytes(item.bytes))}</span></div>
              <a class="btn" href="/download/$idx">Download</a>
            </div>
            """.trimIndent()
        }.joinToString("")
        return """
            <!doctype html><html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <title>TurboSend</title><style>
            :root{--bg:#0B0D10;--s1:#14181F;--s2:#1C222B;--line:#232A35;--on:#F2F4F8;--on2:#94A3B8;--pri:#FF6D00;--onpri:#1A0C00}
            *{box-sizing:border-box;margin:0}body{background:var(--bg);color:var(--on);font:15px/1.5 system-ui,sans-serif;padding:24px 18px}
            .w{max-width:480px;margin:0 auto}h1{font-size:28px;margin-bottom:4px}.m{color:var(--on2);font-size:13px;margin-bottom:18px}
            .lst{background:var(--s1);border:1px solid var(--line);border-radius:16px;overflow:hidden}
            .li{display:flex;align-items:center;gap:12px;padding:12px 14px;border-bottom:1px solid var(--line)}.li:last-child{border:0}
            .t{flex:1;min-width:0}.t b{display:block;font-size:14px;font-weight:500;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
            .t span{font-size:12px;color:var(--on2)}.btn{background:var(--pri);color:var(--onpri);padding:8px 14px;border-radius:10px;text-decoration:none;font-weight:600;font-size:13px;white-space:nowrap}
            .note{margin-top:14px;font-size:12px;color:var(--on2)}
            </style></head><body><div class="w"><h1>TurboSend</h1>
            <p class="m">Send files. Nothing else.</p>
            <div class="lst">$rows</div>
            <p class="note">This link uses local HTTP on your Wi-Fi network and is visible to devices on the same network.</p>
            <div style="margin-top:20px;padding:18px;border:1.5px dashed #555;border-radius:14px;text-align:center;" id="dropzone">
                <div style="font-weight:600;margin-bottom:6px;">Send files to phone (Web Drop)</div>
                <div style="font-size:13px;opacity:0.75;margin-bottom:10px;">Drag &amp; drop files here or pick from computer</div>
                <input type="file" id="fileInput" multiple style="display:none"/>
                <button onclick="document.getElementById('fileInput').click()" style="background:#d97757;color:#fff;border:none;padding:8px 16px;border-radius:10px;cursor:pointer;font-weight:600;">Choose files</button>
                <div id="uploadStatus" style="margin-top:10px;font-size:13px;"></div>
            </div>
            <script>
            (function(){
                const dz = document.getElementById('dropzone');
                const fi = document.getElementById('fileInput');
                const st = document.getElementById('uploadStatus');
                async function uploadFiles(files){
                    for (const f of files) {
                        st.textContent = 'Uploading ' + f.name + '...';
                        const res = await fetch('/upload?name=' + encodeURIComponent(f.name), { method: 'POST', body: f });
                        if (res.ok) st.textContent = 'Sent ' + f.name + ' to Downloads/TurboSend';
                        else st.textContent = 'Failed: ' + f.name;
                    }
                }
                fi.addEventListener('change', e => uploadFiles(e.target.files));
                dz.addEventListener('dragover', e => { e.preventDefault(); dz.style.borderColor = '#d97757'; });
                dz.addEventListener('dragleave', () => { dz.style.borderColor = '#555'; });
                dz.addEventListener('drop', e => { e.preventDefault(); dz.style.borderColor = '#555'; uploadFiles(e.dataTransfer.files); });
            })();
            </script>
            </div></body></html>
        """.trimIndent()
    }
}
