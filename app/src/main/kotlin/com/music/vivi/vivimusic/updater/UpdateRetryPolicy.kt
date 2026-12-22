package com.music.vivi.vivimusic.updater

import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

internal fun retryDelaySeconds(
    status: Int,
    retryAfter: String?,
    remaining: String?,
    reset: String?,
    nowSeconds: Long,
): Long? {
    if (status != 429 && (status != 403 || (remaining != "0" && retryAfter.isNullOrBlank())))
        return null
    val requestedDelay = retryAfter?.let { value ->
        value.trim().toLongOrNull()
            ?: runCatching {
                ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toEpochSecond() -
                    nowSeconds
            }
                .getOrNull()
    }
    return (requestedDelay ?: reset?.toLongOrNull()?.minus(nowSeconds) ?: 60L).coerceIn(1L, 86_400L)
}

internal class DownloadHttpError(val status: Int, val retryAfter: String?) :
    java.io.IOException("Update download returned HTTP $status")

// Retry the transfer only. Never retry an invalid signature, digest, or package.
internal fun downloadRetryDelayMs(error: java.io.IOException, attempt: Int): Long? {
    if (attempt !in 0..1) return null
    when (error) {
        is DownloadHttpError -> {
            val wait =
                retryDelaySeconds(
                    error.status,
                    error.retryAfter,
                    null,
                    null,
                    System.currentTimeMillis() / 1000L,
                )
            if (wait != null) return if (wait <= 30) wait * 1000L else null
            when (error.status) {
                403,
                404,
                410 -> return null
                408,
                in 500..599 -> Unit
                else -> return null
            }
        }
        is java.net.SocketException,
        is java.net.SocketTimeoutException,
        is java.net.UnknownHostException,
        is java.io.EOFException -> Unit
        else -> return null
    }
    return if (attempt == 0) 1000L else 3000L
}
