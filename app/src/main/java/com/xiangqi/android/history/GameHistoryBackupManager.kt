package com.xiangqi.android.history

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AutoBackupMetadata(
    val enabled: Boolean,
    val supported: Boolean,
    val lastBackupMs: Long,
    val locationLabel: String
)

class GameHistoryBackupManager(private val context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val isAutoBackupSupported: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    fun loadMetadata(): AutoBackupMetadata {
        return AutoBackupMetadata(
            enabled = prefs.getBoolean(KEY_AUTO_ENABLED, true),
            supported = isAutoBackupSupported,
            lastBackupMs = prefs.getLong(KEY_LAST_BACKUP_MS, 0L),
            locationLabel = prefs.getString(KEY_LAST_BACKUP_LABEL, DEFAULT_DOCUMENTS_LABEL)
                ?.takeIf { it.isNotBlank() } ?: DEFAULT_DOCUMENTS_LABEL
        )
    }

    fun setAutoBackupEnabled(enabled: Boolean): AutoBackupMetadata {
        prefs.edit().putBoolean(KEY_AUTO_ENABLED, enabled).apply()
        return loadMetadata()
    }

    fun syncAutoBackup(entries: List<GameHistoryEntry>): Result<AutoBackupMetadata> {
        val current = loadMetadata()
        // Never overwrite an existing external backup with an empty list.
        if (entries.isEmpty() || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return Result.success(current)
        }
        return runCatching {
            val now = System.currentTimeMillis()
            val bytes = GameHistoryBackupCodec.encodeJson(
                entries = entries,
                exportedAtMs = now
            ).toByteArray(Charsets.UTF_8)

            val (uri, label) = writeAutoBackupQ(bytes)
            prefs.edit()
                .putString(KEY_AUTO_URI, uri.toString())
                .putLong(KEY_LAST_BACKUP_MS, now)
                .putString(KEY_LAST_BACKUP_LABEL, label)
                .apply()
            loadMetadata()
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun writeAutoBackupQ(bytes: ByteArray): Pair<Uri, String> {
        // 1. Reuse cached URI if still writable.
        val cachedUriStr = prefs.getString(KEY_AUTO_URI, null)
        if (!cachedUriStr.isNullOrBlank()) {
            val cachedUri = runCatching { Uri.parse(cachedUriStr) }.getOrNull()
            if (cachedUri != null && tryOverwriteUri(cachedUri, bytes)) {
                val label = prefs.getString(KEY_LAST_BACKUP_LABEL, DEFAULT_DOCUMENTS_LABEL)
                    ?: DEFAULT_DOCUMENTS_LABEL
                return cachedUri to label
            }
        }

        // 2. Try Documents/中国象棋 via MediaStore.Files
        val documentsResult = runCatching {
            val collection = MediaStore.Files.getContentUri("external")
            val relativeDir = "${Environment.DIRECTORY_DOCUMENTS}/$BACKUP_FOLDER_NAME"
            val existing = findOwnedBackupUri(collection, relativeDir)
            if (existing != null && tryOverwriteUri(existing, bytes)) {
                existing to DEFAULT_DOCUMENTS_LABEL
            } else {
                val inserted = insertAndWriteQ(collection, relativeDir, bytes)
                inserted to DEFAULT_DOCUMENTS_LABEL
            }
        }
        if (documentsResult.isSuccess) {
            return documentsResult.getOrThrow()
        }

        // 3. Fallback to Download/中国象棋 via MediaStore.Downloads for ROM compatibility
        val downloadsCollection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val downloadsDir = "${Environment.DIRECTORY_DOWNLOADS}/$BACKUP_FOLDER_NAME"
        val existingDownload = findOwnedBackupUri(downloadsCollection, downloadsDir)
        if (existingDownload != null && tryOverwriteUri(existingDownload, bytes)) {
            return existingDownload to DEFAULT_DOWNLOADS_LABEL
        }
        val insertedDownload = insertAndWriteQ(downloadsCollection, downloadsDir, bytes)
        return insertedDownload to DEFAULT_DOWNLOADS_LABEL
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun findOwnedBackupUri(collection: Uri, relativeDir: String): Uri? {
        val projection = arrayOf(MediaStore.MediaColumns._ID)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        val args = arrayOf(AUTO_BACKUP_FILE_NAME, "$relativeDir%")
        return runCatching {
            appContext.contentResolver.query(collection, projection, selection, args, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(0)
                    ContentUris.withAppendedId(collection, id)
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun insertAndWriteQ(collection: Uri, relativeDir: String, bytes: ByteArray): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, AUTO_BACKUP_FILE_NAME)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = appContext.contentResolver
        val inserted = resolver.insert(collection, values)
            ?: throw IllegalStateException("无法创建外部备份文件")
        try {
            val stream = resolver.openOutputStream(inserted, "wt")
                ?: throw IllegalStateException("无法写入外部备份文件")
            stream.use { it.write(bytes) }
            val readyValues = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(inserted, readyValues, null, null)
            return inserted
        } catch (t: Throwable) {
            runCatching { resolver.delete(inserted, null, null) }
            throw t
        }
    }

    private fun tryOverwriteUri(uri: Uri, bytes: ByteArray): Boolean {
        return runCatching {
            val stream = appContext.contentResolver.openOutputStream(uri, "wt") ?: return false
            stream.use { it.write(bytes) }
            true
        }.getOrDefault(false)
    }

    fun exportToUri(uri: Uri, entries: List<GameHistoryEntry>): Result<Int> {
        return runCatching {
            val json = GameHistoryBackupCodec.encodeJson(
                entries = entries,
                exportedAtMs = System.currentTimeMillis()
            )
            val stream = appContext.contentResolver.openOutputStream(uri, "wt")
                ?: throw IllegalStateException("无法打开目标文件进行写入")
            stream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            entries.size
        }
    }

    fun readTextFromUri(uri: Uri): Result<String> {
        return runCatching {
            val input = appContext.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("无法读取所选文件")
            input.use { stream ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > GameHistoryBackupCodec.MAX_BACKUP_BYTES) {
                        throw IllegalArgumentException("文件过大，不是有效的象棋历史备份文件")
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray().toString(Charsets.UTF_8)
            }
        }
    }

    fun createShareableBackupUri(entries: List<GameHistoryEntry>): Result<Uri> {
        return runCatching {
            val dir = File(appContext.cacheDir, SHARE_DIR_NAME)
            if (dir.exists()) {
                dir.listFiles()?.forEach { runCatching { it.delete() } }
            } else {
                dir.mkdirs()
            }
            val file = File(dir, defaultBackupFileName())
            val json = GameHistoryBackupCodec.encodeJson(
                entries = entries,
                exportedAtMs = System.currentTimeMillis()
            )
            file.writeText(json, Charsets.UTF_8)
            FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file
            )
        }
    }

    fun defaultBackupFileName(): String {
        val formatter = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault())
        return "xiangqi_history_${formatter.format(Date())}.json"
    }

    fun initialDocumentsBackupUri(): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        return runCatching {
            DocumentsContract.buildDocumentUri(
                "com.android.externalstorage.documents",
                "primary:${Environment.DIRECTORY_DOCUMENTS}/$BACKUP_FOLDER_NAME"
            )
        }.getOrNull()
    }

    companion object {
        private const val PREFS_NAME = "xiangqi_backup_meta_prefs"
        private const val KEY_AUTO_ENABLED = "auto_backup_enabled"
        private const val KEY_AUTO_URI = "auto_backup_uri"
        private const val KEY_LAST_BACKUP_MS = "last_auto_backup_ms"
        private const val KEY_LAST_BACKUP_LABEL = "last_auto_backup_label"
        private const val SHARE_DIR_NAME = "backup_exports"
        const val BACKUP_FOLDER_NAME = "中国象棋"
        const val AUTO_BACKUP_FILE_NAME = "xiangqi_history_auto_backup.json"
        const val DEFAULT_DOCUMENTS_LABEL = "Documents/$BACKUP_FOLDER_NAME/$AUTO_BACKUP_FILE_NAME"
        const val DEFAULT_DOWNLOADS_LABEL = "Download/$BACKUP_FOLDER_NAME/$AUTO_BACKUP_FILE_NAME"
    }
}
