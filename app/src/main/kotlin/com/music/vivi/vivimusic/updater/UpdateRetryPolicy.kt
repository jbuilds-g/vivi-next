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
    if (status != 429 && (status != 403 || (remaining != "0" && retryAfter.isNullOrBlank()))) return null
    val requestedDelay = retryAfter?.let { value ->
        value.trim().toLongOrNull()
            ?: runCatching { ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toEpochSecond() - nowSeconds }
                .getOrNull()
    }
    return (requestedDelay ?: reset?.toLongOrNull()?.minus(nowSeconds) ?: 60L).coerceIn(1L, 86_400L)
}
