package com.example

import com.example.core.domain.ActiveTransferState
import com.example.core.domain.FileProgressUi
import com.example.core.domain.FileTransferStatus
import com.example.core.domain.Formatters
import com.example.core.domain.ItemKind
import com.example.core.domain.TransferDirection
import com.example.core.domain.TransferStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TurboSendUnitTest {

    @Test
    fun formatBytes_matchesDecimalPrdSpec() {
        assertEquals("0 MB", Formatters.formatBytes(0L))
        assertEquals("220 KB", Formatters.formatBytes(220_000L))
        assertEquals("1 MB", Formatters.formatBytes(1_000_000L))
        assertEquals("260 MB", Formatters.formatBytes(260_000_000L))
        assertEquals("1.0 GB", Formatters.formatBytes(1_000_000_000L))
        assertEquals("7.2 GB", Formatters.formatBytes(7_200_000_000L))
    }

    @Test
    fun formatSpeed_andEta_behaveCorrectly() {
        assertEquals("0 MB/s", Formatters.formatSpeed(0L))
        assertEquals("190 MB/s", Formatters.formatSpeed(190_000_000L))
        assertEquals("500 KB/s", Formatters.formatSpeed(500_000L))

        assertNull(Formatters.computeEtaSeconds(10_000L, 0L))
        assertEquals(0L, Formatters.computeEtaSeconds(0L, 1_000_000L))
        assertEquals(17L, Formatters.computeEtaSeconds(3_230_000_000L, 190_000_000L))
    }

    @Test
    fun sanitizeAndDeduplicateFileNames_blocksTraversalAndAppendsIndex() {
        assertEquals("secret.txt", Formatters.sanitizeFileName("../../etc/secret.txt"))
        assertEquals("photo.jpg", Formatters.sanitizeFileName("C:\\Users\\demo\\photo.jpg"))
        assertEquals("file", Formatters.sanitizeFileName("..."))

        val existing = setOf("report.pdf", "report (1).pdf")
        assertEquals("report (2).pdf", Formatters.deduplicateFileName("report.pdf", existing))
        assertEquals("notes.docx", Formatters.deduplicateFileName("notes.docx", existing))
    }

    @Test
    fun activeTransferState_computesFloorPercentAndCounts() {
        val state = ActiveTransferState(
            sessionId = "s1",
            direction = TransferDirection.Send,
            peerName = "Redmi Note 12",
            status = TransferStatus.InProgress,
            sentBytes = 3_900_000_000L,
            totalBytes = 7_200_000_000L,
            bytesPerSec = 190_000_000L,
            etaSeconds = 17L,
            startedAtMillis = 0L,
            files = listOf(
                FileProgressUi(0, "trip_4k.mp4", ItemKind.Video, 3_200_000_000L, 3_200_000_000L, FileTransferStatus.Completed),
                FileProgressUi(1, "family.mov", ItemKind.Video, 2_600_000_000L, 700_000_000L, FileTransferStatus.Active)
            )
        )
        assertEquals(54, state.percent)
        assertEquals(1, state.completedFileCount)
        assertEquals(26, state.files[1].percent)
    }

    @Test
    fun wifiDirectQrPayload_serializesAndDeserializesCorrectly() {
        val payload = com.example.core.network.WifiDirectQrPayload(
            ssid = "DIRECT-AB-TurboSend",
            pass = "secret123",
            ip = "192.168.49.1",
            port = 53317,
            fp = "abc123def456",
            name = "Pixel 8",
            tok = "token-xyz",
            v = 1
        )
        val json = payload.toJson()
        org.junit.Assert.assertTrue(json.contains("DIRECT-AB-TurboSend"))
        val parsed = com.example.core.network.WifiDirectQrPayload.fromJson(json)
        org.junit.Assert.assertNotNull(parsed)
        assertEquals("DIRECT-AB-TurboSend", parsed?.ssid)
        assertEquals("secret123", parsed?.pass)
        assertEquals("192.168.49.1", parsed?.ip)
        assertEquals(53317, parsed?.port)
        assertEquals("abc123def456", parsed?.fp)
        assertEquals("token-xyz", parsed?.tok)
        assertEquals(1, parsed?.v)
    }

    @Test
    fun hotspotMode_preflightAlwaysSatisfied() {
        val status = com.example.core.ui.components.LinkRequirementsStatus(
            isSupportedApi = true,
            hasPermissions = true,
            missingPermissions = emptyList(),
            isWifiOn = true,
            isLocationOn = true
        )
        org.junit.Assert.assertTrue(status.isAllSatisfied)
    }
}
