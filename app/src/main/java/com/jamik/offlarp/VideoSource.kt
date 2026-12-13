package com.jamik.offlarp

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.MediaStore

data class Video(
    val uri: Uri,
    val name: String,
    val modified: Long,
    val durationMs: Long = 0L
)

/**
 * Загружает короткие видео (0..3 минут):
 * - из выбранной папки (включая подпапки) через SAF,
 * - из выбранных файлов SAF,
 * - либо автоматически сканирует галерею/память через MediaStore (от 0 до 180 сек).
 */
class VideoSource(private val context: Context) {
    private val prefs = context.getSharedPreferences("source", Context.MODE_PRIVATE)

    companion object {
        const val MAX_SHORT_VIDEO_MS: Long = 180_000L // 3 минуты
    }

    fun hasConfiguredSource(): Boolean {
        return prefs.getString("folder", null) != null ||
            !prefs.getString("files", null).isNullOrBlank() ||
            prefs.getBoolean("use_gallery", false)
    }

    fun saveFolder(tree: Uri) {
        replaceWith(listOf(tree))
        prefs.edit()
            .remove("files")
            .putBoolean("use_gallery", false)
            .putString("folder", tree.toString())
            .apply()
    }

    fun saveFiles(files: List<Uri>) {
        replaceWith(files)
        prefs.edit()
            .remove("folder")
            .putBoolean("use_gallery", false)
            .putString("files", files.joinToString("\n"))
            .apply()
    }

    fun resetToGalleryScan() {
        prefs.edit()
            .remove("folder")
            .remove("files")
            .putBoolean("use_gallery", true)
            .apply()
    }

    fun enableGalleryScan() {
        prefs.edit()
            .remove("folder")
            .remove("files")
            .putBoolean("use_gallery", true)
            .apply()
    }

    /** Вызывать не из главного потока. Возвращает видео длиной от 0 до 3 минут. */
    fun load(): List<Video> = runCatching {
        val folder = prefs.getString("folder", null)
        val raw = when {
            folder != null -> {
                val tree = Uri.parse(folder)
                scan(tree, DocumentsContract.getTreeDocumentId(tree))
            }
            !prefs.getString("files", null).isNullOrBlank() -> {
                prefs.getString("files", null)
                    ?.split("\n")
                    ?.filter { it.isNotBlank() }
                    ?.mapNotNull { single(Uri.parse(it)) }
                    .orEmpty()
            }
            else -> scanGalleryShortVideos()
        }
        raw.filter { it.durationMs in 0L..MAX_SHORT_VIDEO_MS }
    }.getOrDefault(emptyList())

    fun delete(uri: Uri): Boolean = runCatching {
        if (DocumentsContract.isDocumentUri(context, uri)) {
            DocumentsContract.deleteDocument(context.contentResolver, uri)
        } else {
            context.contentResolver.delete(uri, null, null) > 0
        }
    }.getOrDefault(false)

    private fun scanGalleryShortVideos(): List<Video> {
        val result = mutableListOf<Video>()
        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.DURATION
        )
        val selection = "${MediaStore.Video.Media.DURATION} <= ?"
        val args = arrayOf(MAX_SHORT_VIDEO_MS.toString())
        val sort = "${MediaStore.Video.Media.DATE_MODIFIED} DESC"

        context.contentResolver.query(collection, projection, selection, args, sort)?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val modCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
            val durCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val name = c.getString(nameCol) ?: "video_$id.mp4"
                val mod = c.getLong(modCol) * 1000L
                val dur = c.getLong(durCol)
                if (dur in 0L..MAX_SHORT_VIDEO_MS) {
                    val uri = ContentUris.withAppendedId(collection, id)
                    result += Video(uri, name, mod, dur)
                }
            }
        }
        return result
    }

    private fun readDurationMs(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun single(uri: Uri): Video? = runCatching {
        val columns = arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_LAST_MODIFIED)
        context.contentResolver.query(uri, columns, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val name = c.getString(0) ?: "video"
                val mod = c.getLong(1)
                val dur = readDurationMs(uri)
                Video(uri, name, mod, dur)
            } else null
        }
    }.getOrNull()

    private fun scan(tree: Uri, parentId: String): List<Video> {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parentId)
        val columns = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_LAST_MODIFIED
        )
        val result = mutableListOf<Video>()
        context.contentResolver.query(children, columns, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0)
                val name = c.getString(1) ?: id
                val mime = c.getString(2) ?: ""
                if (mime == Document.MIME_TYPE_DIR) {
                    result += scan(tree, id)
                } else if (mime.startsWith("video/")) {
                    val uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                    val dur = readDurationMs(uri)
                    if (dur in 0L..MAX_SHORT_VIDEO_MS) {
                        result += Video(uri, name, c.getLong(3), dur)
                    }
                }
            }
        }
        return result
    }

    private fun replaceWith(uris: List<Uri>) {
        val resolver = context.contentResolver
        val read = Intent.FLAG_GRANT_READ_URI_PERMISSION
        val write = Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        resolver.persistedUriPermissions.forEach {
            if (it.uri !in uris) runCatching { resolver.releasePersistableUriPermission(it.uri, read) }
        }
        uris.forEach { uri ->
            runCatching { resolver.takePersistableUriPermission(uri, read or write) }
                .onFailure { runCatching { resolver.takePersistableUriPermission(uri, read) } }
        }
    }
}
