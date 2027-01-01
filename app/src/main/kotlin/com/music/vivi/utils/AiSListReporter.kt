/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.utils

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reports a channel to AiSList (Override92/AiSList, aisloplist.com; lists are CC BY-NC 4.0).
 *
 * The submission contract is the one AiSList's own clients use: a JSON POST to
 * `https://api.aisloplist.com` with `channel_handle` (including `@`), `video_url` as evidence,
 * and the submitter-chosen `username` shown on AiSList's public leaderboard. Responses: 200
 * accepted for review, 409 already listed/pending, 429 rate limited, 400 rejected.
 *
 * Verified 2026-12-31 against Morphe's `AiSListSubmitRequest.java`
 * (MorpheApp/morphe-patches, `extensions/youtube/.../utils/requests/`) and Flow's
 * `AiChannelReporter.kt` (Flow-Tube/Flow): both POST to the bare host root — there is no
 * `/submit` or `/report` path. AiSList publishes no API documentation, so do not add a path
 * without re-checking those clients.
 *
 * The channel handle is resolved from the video's public oEmbed author URL, since YouTube
 * Music items expose only a display name and channel ID. Any failure — including the API host
 * being unreachable or timing out — is reported as a typed result so the UI can offer the
 * GitHub issues / Discord fallback instead of failing silently.
 */
object AiSListReporter {
    const val SUBMIT_URL = "https://api.aisloplist.com"
    const val GITHUB_ISSUES_URL =
        "https://github.com/Override92/AiSList/issues/new?template=report-ai-channel.md"
    const val DISCORD_URL = "https://discord.gg/6zn9y2GYbE"

    private const val TIMEOUT_MS = 10_000

    enum class Result {
        SENT,
        ALREADY_LISTED,
        RATE_LIMITED,
        REJECTED,
        NO_HANDLE,
        UNREACHABLE,
        FAILED,
    }

    suspend fun report(videoId: String, username: String): Result =
        withContext(Dispatchers.IO) {
            val handle =
                try {
                    resolveHandle(videoId)
                } catch (_: IOException) {
                    return@withContext Result.UNREACHABLE
                } ?: return@withContext Result.NO_HANDLE
            submit(handle, videoId, username)
        }

    private fun resolveHandle(videoId: String): String? {
        val watchUrl = "https://www.youtube.com/watch?v=$videoId"
        val oEmbedUrl =
            "https://www.youtube.com/oembed?url=" +
                URLEncoder.encode(watchUrl, "UTF-8") +
                "&format=json"
        val connection = URL(oEmbedUrl).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            if (connection.responseCode != 200) return null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val authorUrl =
                Regex(""""author_url"\s*:\s*"([^"]+)"""").find(body)?.groupValues?.get(1)
                    ?: return null
            return handleFromAuthorUrl(authorUrl)
        } finally {
            connection.disconnect()
        }
    }

    private fun submit(handle: String, videoId: String, username: String): Result {
        val connection = URL(SUBMIT_URL).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.setRequestProperty("Content-Type", "application/json")
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.doOutput = true
            connection.outputStream.use {
                it.write(submitBody(handle, videoId, username).toByteArray(Charsets.UTF_8))
            }
            return resultForStatus(connection.responseCode)
        } catch (_: IOException) {
            // Includes connect/read timeouts, e.g. when api.aisloplist.com is unreachable
            // from the user's network. The UI offers GitHub/Discord as a fallback.
            return Result.UNREACHABLE
        } finally {
            connection.disconnect()
        }
    }

    internal fun resultForStatus(code: Int): Result =
        when (code) {
            in 200..299 -> Result.SENT
            409 -> Result.ALREADY_LISTED
            429 -> Result.RATE_LIMITED
            400 -> Result.REJECTED
            else -> Result.FAILED
        }

    internal fun handleFromAuthorUrl(authorUrl: String): String? {
        val decoded = authorUrl.replace("\\/", "/")
        val index = decoded.indexOf("/@")
        if (index < 0) return null
        val handle = decoded.substring(index + 1).substringBefore('/').substringBefore('?')
        return handle.takeIf(::isValidHandle)
    }

    /** Mirrors the API's handle rules: `@` plus 3–30 letters, digits, marks, `_`, `-`, `.`. */
    internal fun isValidHandle(handle: String): Boolean {
        if (!handle.startsWith("@")) return false
        val codePoints = handle.codePointCount(0, handle.length)
        if (codePoints !in 4..31) return false
        var i = 1
        while (i < handle.length) {
            val codePoint = handle.codePointAt(i)
            val type = Character.getType(codePoint)
            if (
                !Character.isLetterOrDigit(codePoint) &&
                    type != Character.NON_SPACING_MARK.toInt() &&
                    type != Character.COMBINING_SPACING_MARK.toInt() &&
                    type != Character.ENCLOSING_MARK.toInt() &&
                    codePoint != '_'.code &&
                    codePoint != '-'.code &&
                    codePoint != '.'.code
            ) {
                return false
            }
            i += Character.charCount(codePoint)
        }
        return true
    }

    internal fun submitBody(handle: String, videoId: String, username: String): String =
        buildString {
            append("{\"channel_handle\":")
            appendJsonString(handle)
            append(",\"video_url\":")
            appendJsonString("https://www.youtube.com/watch?v=$videoId")
            append(",\"username\":")
            appendJsonString(username)
            append('}')
        }

    private fun StringBuilder.appendJsonString(value: String) {
        append('"')
        for (char in value) {
            when (char) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else ->
                    if (char < ' ') append("\\u%04x".format(char.code)) else append(char)
            }
        }
        append('"')
    }
}
