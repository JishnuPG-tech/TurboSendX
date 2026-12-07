package com.example.core.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.example.core.domain.Formatters
import com.example.core.domain.ItemKind
import com.example.core.domain.SharedItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class LocalItemRepository(private val context: Context) {

    /**
     * Queries launcher-visible installed single-APK apps (Play-policy compliant via <queries>).
     */
    suspend fun loadInstalledApps(): List<SharedItem> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        val seen = HashSet<String>()
        val result = ArrayList<SharedItem>()
        for (info in resolved) {
            val pkg = info.activityInfo?.packageName ?: continue
            if (!seen.add(pkg)) continue
            val appInfo = info.activityInfo.applicationInfo ?: continue
            // PRD 7.8: v1 lists single-APK apps
            if (!appInfo.splitSourceDirs.isNullOrEmpty()) continue
            val apkPath = appInfo.sourceDir ?: continue
            val apkFile = File(apkPath)
            if (!apkFile.exists() || !apkFile.canRead()) continue
            val label = info.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
            result += SharedItem(
                uri = Uri.fromFile(apkFile).toString(),
                name = "$label.apk",
                bytes = apkFile.length(),
                kind = ItemKind.App,
                mime = "application/vnd.android.package-archive"
            )
        }
        result.sortedBy { it.name.lowercase() }
    }

    /**
     * Loads top-level files from SAF-granted folders (Decision D7).
     */
    suspend fun loadFilesFromGrantedFolders(folderUris: Set<String>): List<SharedItem> =
        withContext(Dispatchers.IO) {
            val items = ArrayList<SharedItem>()
            for (uriStr in folderUris) {
                val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: continue
                val tree = DocumentFile.fromTreeUri(context, uri) ?: continue
                if (!tree.exists() || !tree.canRead()) continue
                for (doc in tree.listFiles()) {
                    if (doc.isFile) {
                        val name = doc.name ?: continue
                        val mime = doc.type ?: "application/octet-stream"
                        items += SharedItem(
                            uri = doc.uri.toString(),
                            name = name,
                            bytes = doc.length().coerceAtLeast(0L),
                            kind = Formatters.inferItemKind(name, mime),
                            mime = mime
                        )
                    }
                }
            }
            items.sortedBy { it.name.lowercase() }
        }

    /**
     * Summarizes SAF-granted folders for the Folders tab.
     */
    suspend fun loadGrantedFolders(folderUris: Set<String>): List<SharedItem> =
        withContext(Dispatchers.IO) {
            val folders = ArrayList<SharedItem>()
            for (uriStr in folderUris) {
                val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: continue
                val tree = DocumentFile.fromTreeUri(context, uri) ?: continue
                if (!tree.exists() || !tree.canRead()) continue
                val totalBytes = tree.listFiles()
                    .filter { it.isFile }
                    .sumOf { it.length().coerceAtLeast(0L) }
                folders += SharedItem(
                    uri = uriStr,
                    name = tree.name ?: readableFolderLabel(uri),
                    bytes = totalBytes,
                    kind = ItemKind.Folder,
                    mime = "vnd.android.document/directory",
                    isFolder = true
                )
            }
            folders.sortedBy { it.name.lowercase() }
        }

    /**
     * Expands any selected folder items into their contained files for actual transfer.
     */
    suspend fun expandSelection(selected: List<SharedItem>): List<SharedItem> =
        withContext(Dispatchers.IO) {
            val expanded = ArrayList<SharedItem>()
            for (item in selected) {
                if (item.isFolder) {
                    val uri = runCatching { Uri.parse(item.uri) }.getOrNull() ?: continue
                    val tree = DocumentFile.fromTreeUri(context, uri) ?: continue
                    for (doc in tree.listFiles()) {
                        if (doc.isFile) {
                            val name = doc.name ?: continue
                            val mime = doc.type ?: "application/octet-stream"
                            expanded += SharedItem(
                                uri = doc.uri.toString(),
                                name = name,
                                bytes = doc.length().coerceAtLeast(0L),
                                kind = Formatters.inferItemKind(name, mime),
                                mime = mime
                            )
                        }
                    }
                } else {
                    expanded += item
                }
            }
            expanded
        }

    suspend fun resolveContentUri(uri: Uri): SharedItem? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "file"
        var size = 0L
        runCatching {
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                    }
                }
            }
        }
        if (size == 0L) {
            runCatching {
                resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    if (afd.length >= 0L) size = afd.length
                }
            }
        }
        SharedItem(
            uri = uri.toString(),
            name = name,
            bytes = size,
            kind = Formatters.inferItemKind(name, mime),
            mime = mime
        )
    }

    fun readableFolderLabel(treeUri: Uri): String {
        val doc = DocumentFile.fromTreeUri(context, treeUri)
        val raw = treeUri.lastPathSegment.orEmpty()
        val afterColon = raw.substringAfter(':', raw)
        return when {
            afterColon.isNotBlank() && !afterColon.startsWith("msd") -> afterColon
            !doc?.name.isNullOrBlank() -> doc!!.name!!
            else -> "Selected folder"
        }
    }
}
