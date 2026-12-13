package com.jamik.offlarp

import android.content.Context
import android.net.Uri
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class TelegramBotSource(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val cacheDir: File by lazy {
        File(context.cacheDir, "tg_bot_videos").apply { mkdirs() }
    }

    fun extractToken(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        val parts = trimmed.split(Regex("[^A-Za-z0-9:_-]"))
        for (part in parts) {
            val colonIdx = part.indexOf(':')
            if (colonIdx in 6..12) {
                val left = part.substring(0, colonIdx)
                val right = part.substring(colonIdx + 1)
                if (left.all { it.isDigit() } && right.length >= 25 && right.all { it.isLetterOrDigit() || it == '_' || it == '-' }) {
                    return part
                }
            }
        }
        return null
    }

    fun loadVideos(
        tokenOrLink: String,
        chatFilter: String = "",
        maxDurationMs: Long = VideoSource.MAX_SHORT_VIDEO_MS
    ): Result<List<Video>> = runCatching {
        val token = extractToken(tokenOrLink)
            ?: error("Не найден токен бота. Укажите токен 123456:ABC... или ссылку с ним.")

        val updatesUrl = "https://api.telegram.org/bot$token/getUpdates?limit=100"
        val updatesJson = httpGetString(updatesUrl)
        val root = json.parseToJsonElement(updatesJson).jsonObject
        val ok = root["ok"]?.jsonPrimitive?.contentOrNull == "true"
        if (!ok) {
            val desc = root["description"]?.jsonPrimitive?.contentOrNull ?: "Ошибка Telegram Bot API"
            error(desc)
        }

        val updates = root["result"]?.jsonArray ?: JsonArray(emptyList())
        val filterClean = chatFilter.trim().removePrefix("@").lowercase()
        val found = mutableListOf<Video>()

        for (updEl in updates) {
            val upd = updEl.jsonObject
            val msg = (upd["message"] ?: upd["channel_post"] ?: upd["edited_message"])?.jsonObject
                ?: continue

            val chatObj = msg["chat"]?.jsonObject
            val chatId = chatObj?.get("id")?.jsonPrimitive?.longOrNull?.toString().orEmpty()
            val chatUsername = chatObj?.get("username")?.jsonPrimitive?.contentOrNull?.lowercase().orEmpty()
            val chatTitle = chatObj?.get("title")?.jsonPrimitive?.contentOrNull?.lowercase().orEmpty()

            if (filterClean.isNotEmpty()) {
                val matches = chatId.lowercase() == filterClean ||
                    chatUsername == filterClean ||
                    chatTitle.contains(filterClean)
                if (!matches) continue
            }

            val dateSec = msg["date"]?.jsonPrimitive?.longOrNull ?: 0L
            val videoObj = msg["video"]?.jsonObject
            val docObj = msg["document"]?.jsonObject

            val mediaObj: JsonObject?
            val isVideoDoc: Boolean
            if (videoObj != null) {
                mediaObj = videoObj
                isVideoDoc = true
            } else if (docObj != null) {
                val mime = docObj["mime_type"]?.jsonPrimitive?.contentOrNull.orEmpty().lowercase()
                if (mime.startsWith("video/")) {
                    mediaObj = docObj
                    isVideoDoc = true
                } else {
                    mediaObj = null
                    isVideoDoc = false
                }
            } else {
                mediaObj = null
                isVideoDoc = false
            }

            if (!isVideoDoc || mediaObj == null) continue

            val durSec = mediaObj["duration"]?.jsonPrimitive?.longOrNull ?: 0L
            val durMs = durSec * 1000L
            if (durMs > maxDurationMs) continue

            val fileId = mediaObj["file_id"]?.jsonPrimitive?.contentOrNull ?: continue
            val rawName = mediaObj["file_name"]?.jsonPrimitive?.contentOrNull
                ?: "tg_${fileId.takeLast(8)}.mp4"

            val localFile = downloadIfNeeded(token, fileId, rawName)
            if (localFile != null && localFile.exists() && localFile.length() > 0L) {
                found += Video(
                    uri = Uri.fromFile(localFile),
                    name = rawName,
                    modified = if (dateSec > 0L) dateSec * 1000L else localFile.lastModified(),
                    durationMs = durMs
                )
            }
        }

        found.distinctBy { it.name + "_" + it.durationMs }
    }

    private fun downloadIfNeeded(token: String, fileId: String, fileName: String): File? {
        val safeName = fileName.map { ch -> if (ch.isLetterOrDigit() || ch == '.' || ch == '_' || ch == '-') ch else '_' }.joinToString("")
        val target = File(cacheDir, "${fileId.hashCode()}_$safeName")
        if (target.exists() && target.length() > 0L) return target

        val encodedId = URLEncoder.encode(fileId, "UTF-8")
        val infoStr = httpGetString("https://api.telegram.org/bot$token/getFile?file_id=$encodedId")
        val infoRoot = json.parseToJsonElement(infoStr).jsonObject
        if (infoRoot["ok"]?.jsonPrimitive?.contentOrNull != "true") return null
        val filePath = infoRoot["result"]?.jsonObject?.get("file_path")?.jsonPrimitive?.contentOrNull
            ?: return null

        val fileUrl = "https://api.telegram.org/file/bot$token/$filePath"
        val conn = (URL(fileUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output)
                }
            }
            target
        } catch (_: Exception) {
            runCatching { target.delete() }
            null
        } finally {
            conn.disconnect()
        }
    }

    private fun httpGetString(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 20_000
        }
        return try {
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        } finally {
            conn.disconnect()
        }
    }
}
