package com.example.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Environment
import android.os.StatFs
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.math.BigInteger
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

object NetworkUtils {

    fun getLocalLanIpv4Address(): String? {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val candidates = mutableListOf<Pair<Int, String>>()
            for (ni in interfaces) {
                if (!ni.isUp || ni.isLoopback || ni.isVirtual) continue
                val name = ni.name.lowercase(Locale.ROOT)
                val priority = when {
                    name.startsWith("wlan") -> 0
                    name.startsWith("ap") || name.startsWith("swlan") -> 1
                    name.startsWith("eth") -> 2
                    else -> 3
                }
                for (addr in ni.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        val ip = addr.hostAddress ?: continue
                        if (addr.isSiteLocalAddress) {
                            candidates += priority to ip
                        } else {
                            candidates += (priority + 10) to ip
                        }
                    }
                }
            }
            candidates.minByOrNull { it.first }?.second
        }.getOrNull()
    }

    fun isWifiOrHotspotAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(activeNetwork)
        val hasWifiTransport = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        if (hasWifiTransport) return true
        // Hotspot or local Wi-Fi AP may not register as active default network
        return getLocalLanIpv4Address() != null
    }

    fun isWifiEnabled(context: Context): Boolean {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager
        return wm?.isWifiEnabled == true
    }

    fun isLocationEnabled(context: Context): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager ?: return false
        val gpsOn = runCatching { lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) }.getOrDefault(false)
        val networkOn = runCatching { lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)
        return gpsOn || networkOn
    }

    fun isHotspotActive(context: Context): Boolean {
        val interfaces = runCatching { NetworkInterface.getNetworkInterfaces()?.toList().orEmpty() }.getOrDefault(emptyList())
        for (ni in interfaces) {
            if (!ni.isUp || ni.isLoopback) continue
            val name = ni.name.lowercase(Locale.ROOT)
            if (name.startsWith("ap") || name.startsWith("swlan") || name.startsWith("wlan1") || name.startsWith("softap")) {
                return true
            }
        }
        return false
    }

    fun getAvailableStorageBytes(): Long {
        return runCatching {
            val stat = StatFs(Environment.getExternalStorageDirectory().path)
            stat.availableBytes
        }.getOrDefault(Long.MAX_VALUE)
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}

/**
 * Generates and persists a per-install self-signed X.509 certificate and RSA-2048 keypair
 * in app-private storage (excluded from backup) for local HTTPS transfer with fingerprint pinning.
 */
class TlsIdentityManager(private val context: Context) {
    private val keyStoreFile: File get() = File(context.filesDir, "tls_identity.p12")
    private val keyAlias = "turbosend_local"
    private val storePassword = "turbosend-local-keystore".toCharArray()

    @Volatile
    private var cachedContext: SSLContext? = null

    @Volatile
    private var cachedFingerprint: String? = null

    fun getFingerprint(): String {
        ensureLoaded()
        return cachedFingerprint.orEmpty()
    }

    fun getServerSslContext(): SSLContext {
        ensureLoaded()
        return cachedContext!!
    }

    fun createPinnedClientSslContext(expectedFingerprint: String): Pair<SSLContext, X509TrustManager> {
        val normalizedExpected = expectedFingerprint.lowercase(Locale.ROOT)
        val trustManager = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                val leaf = chain?.firstOrNull()
                    ?: throw java.security.cert.CertificateException("Empty peer certificate chain")
                val actual = NetworkUtils.sha256Hex(leaf.encoded).lowercase(Locale.ROOT)
                // Require at least 16-char mDNS TXT prefix or full 64-char SHA-256 fingerprint
                if (normalizedExpected.length < 16) {
                    throw java.security.cert.CertificateException(
                        "Invalid or missing peer TLS certificate fingerprint"
                    )
                }
                val matches = actual == normalizedExpected || actual.startsWith(normalizedExpected)
                if (!matches) {
                    throw java.security.cert.CertificateException(
                        "Peer TLS certificate fingerprint mismatch"
                    )
                }
            }

            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val sslContext = SSLContext.getInstance("TLS")
        sslContext.init(null, arrayOf<TrustManager>(trustManager), SecureRandom())
        return sslContext to trustManager
    }

    @Synchronized
    private fun ensureLoaded() {
        if (cachedContext != null && cachedFingerprint != null) return
        val ks = KeyStore.getInstance("PKCS12")
        if (keyStoreFile.exists()) {
            val loaded = runCatching {
                FileInputStream(keyStoreFile).use { ks.load(it, storePassword) }
                val cert = ks.getCertificate(keyAlias) as? X509Certificate
                cert != null && cert.notAfter.after(Date())
            }.getOrDefault(false)
            if (loaded) {
                initFromKeyStore(ks)
                return
            }
        }
        // Generate new RSA-2048 self-signed X.509 certificate
        ks.load(null, null)
        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048, SecureRandom())
        val pair = kpg.generateKeyPair()
        val cert = SelfSignedX509Generator.generate(pair)
        ks.setKeyEntry(keyAlias, pair.private, storePassword, arrayOf(cert))
        FileOutputStream(keyStoreFile).use { ks.store(it, storePassword) }
        initFromKeyStore(ks)
    }

    private fun initFromKeyStore(ks: KeyStore) {
        val cert = ks.getCertificate(keyAlias) as X509Certificate
        cachedFingerprint = NetworkUtils.sha256Hex(cert.encoded)
        val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        kmf.init(ks, storePassword)
        val ctx = SSLContext.getInstance("TLS")
        ctx.init(kmf.keyManagers, null, SecureRandom())
        cachedContext = ctx
    }
}

/**
 * Minimal RFC 5280 v3 DER X.509 self-signed certificate builder with SHA256withRSA.
 * Avoids external crypto dependencies while producing standard valid TLS certificates.
 */
private object SelfSignedX509Generator {
    fun generate(keyPair: KeyPair): X509Certificate {
        val now = System.currentTimeMillis()
        val notBefore = Date(now - 86_400_000L) // -1 day for clock skew
        val notAfter = Date(now + 10L * 365L * 86_400_000L) // +10 years
        val serial = BigInteger(64, SecureRandom()).abs().add(BigInteger.ONE)

        val sha256WithRsaAlgId = derSeq(
            derOid(intArrayOf(1, 2, 840, 113549, 1, 1, 11)), // sha256WithRSAEncryption
            derNull()
        )
        val dn = derSeq(
            derSet(
                derSeq(
                    derOid(intArrayOf(2, 5, 4, 3)), // CN
                    derUtf8String("TurboSend Local")
                )
            )
        )
        val validity = derSeq(derUtcTime(notBefore), derUtcTime(notAfter))
        val version = derExplicit(0, derInt(BigInteger.valueOf(2))) // v3

        val tbs = derSeq(
            version,
            derInt(serial),
            sha256WithRsaAlgId,
            dn,
            validity,
            dn,
            keyPair.public.encoded
        )

        val signatureBytes = signSha256Rsa(tbs, keyPair.private)
        val certDer = derSeq(
            tbs,
            sha256WithRsaAlgId,
            derBitString(signatureBytes)
        )
        val cf = CertificateFactory.getInstance("X.509")
        return cf.generateCertificate(certDer.inputStream()) as X509Certificate
    }

    private fun signSha256Rsa(data: ByteArray, privateKey: PrivateKey): ByteArray {
        val sig = Signature.getInstance("SHA256withRSA")
        sig.initSign(privateKey)
        sig.update(data)
        return sig.sign()
    }

    private fun derSeq(vararg parts: ByteArray): ByteArray = derWrap(0x30, concat(*parts))
    private fun derSet(vararg parts: ByteArray): ByteArray = derWrap(0x31, concat(*parts))
    private fun derExplicit(tag: Int, inner: ByteArray): ByteArray = derWrap(0xA0 or tag, inner)
    private fun derNull(): ByteArray = byteArrayOf(0x05, 0x00)
    private fun derInt(value: BigInteger): ByteArray = derWrap(0x02, value.toByteArray())
    private fun derUtf8String(value: String): ByteArray = derWrap(0x0C, value.toByteArray(Charsets.UTF_8))

    private fun derBitString(bytes: ByteArray): ByteArray {
        val out = ByteArray(bytes.size + 1)
        out[0] = 0x00
        System.arraycopy(bytes, 0, out, 1, bytes.size)
        return derWrap(0x03, out)
    }

    private fun derUtcTime(date: Date): ByteArray {
        val fmt = SimpleDateFormat("yyMMddHHmmss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return derWrap(0x17, fmt.format(date).toByteArray(Charsets.US_ASCII))
    }

    private fun derOid(arcs: IntArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(arcs[0] * 40 + arcs[1])
        for (i in 2 until arcs.size) {
            var v = arcs[i]
            val stack = IntArray(8)
            var len = 0
            stack[len++] = v and 0x7F
            v = v ushr 7
            while (v > 0) {
                stack[len++] = (v and 0x7F) or 0x80
                v = v ushr 7
            }
            for (j in len - 1 downTo 0) out.write(stack[j])
        }
        return derWrap(0x06, out.toByteArray())
    }

    private fun derWrap(tag: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(tag)
        val len = content.size
        when {
            len < 128 -> out.write(len)
            len < 256 -> {
                out.write(0x81)
                out.write(len)
            }
            else -> {
                out.write(0x82)
                out.write((len ushr 8) and 0xFF)
                out.write(len and 0xFF)
            }
        }
        out.write(content)
        return out.toByteArray()
    }

    private fun concat(vararg arrays: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        for (a in arrays) out.write(a)
        return out.toByteArray()
    }
}
