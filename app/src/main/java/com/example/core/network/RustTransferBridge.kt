package com.example.core.network

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.transfer_ffi.FfiFileMetadata
import uniffi.transfer_ffi.ResumeStoreHandle
import uniffi.transfer_ffi.SessionControlHandle
import uniffi.transfer_ffi.TransferProgressCallback
import uniffi.transfer_ffi.coreVersion
import uniffi.transfer_ffi.preallocateFile
import uniffi.transfer_ffi.prepareFileMetadata
import uniffi.transfer_ffi.sendFileQuic
import uniffi.transfer_ffi.startQuicServer
import java.io.File

/**
 * Kotlin bridge to the Rust `transfer-ffi` (`quinn` + `blake3` + SQLite WAL) engine.
 */
object RustTransferBridge {
    private const val TAG = "RustTransferBridge"

    @Volatile
    private var initialized = false

    fun ensureLoaded(): Boolean {
        if (initialized) return true
        return try {
            val ver = coreVersion()
            Log.i(TAG, "Loaded Rust transfer-ffi core v$ver")
            initialized = true
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to load Rust transfer-ffi", t)
            false
        }
    }

    suspend fun prepareMetadata(path: String, relativePath: String): FfiFileMetadata =
        withContext(Dispatchers.IO) {
            prepareFileMetadata(path, relativePath)
        }

    suspend fun preallocate(path: String, totalSize: Long) =
        withContext(Dispatchers.IO) {
            preallocateFile(path, totalSize.toULong())
        }

    fun createSessionControl(): SessionControlHandle = SessionControlHandle()

    suspend fun openResumeStore(context: Context): ResumeStoreHandle =
        withContext(Dispatchers.IO) {
            val dbFile = File(context.filesDir, "turbosend_resume.db")
            ResumeStoreHandle.open("sqlite://${dbFile.absolutePath}?mode=rwc")
        }

    suspend fun sendFileQuic(
        targetIp: String,
        port: Int,
        filePath: String,
        control: SessionControlHandle,
        onProgress: (bytesTransferred: Long, totalBytes: Long) -> Unit
    ) = withContext(Dispatchers.IO) {
        sendFileQuic(
            targetIp = targetIp,
            port = port.toUShort(),
            filePath = filePath,
            control = control,
            callback = object : TransferProgressCallback {
                override fun onProgress(bytesTransferred: ULong, totalBytes: ULong) {
                    onProgress(bytesTransferred.toLong(), totalBytes.toLong())
                }
            }
        )
    }

    suspend fun startQuicServer(port: Int, saveDir: String) =
        withContext(Dispatchers.IO) {
            startQuicServer(port.toUShort(), saveDir)
        }
}
