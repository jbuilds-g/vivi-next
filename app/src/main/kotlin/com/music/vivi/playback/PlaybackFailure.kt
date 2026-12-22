package com.music.vivi.playback

import androidx.media3.common.PlaybackException
import androidx.media3.datasource.HttpDataSource

internal enum class PlaybackFailure {
    AGE_RESTRICTED,
    SIGN_IN,
    RATE_LIMITED,
    SERVER,
    HTTP,
    OTHER,
}

private val ageRestriction =
    Regex(
        """\b(age[ _-]restricted|age[ _-]restriction|age_check_required|age_verification_required|(?:confirm|verify) your age)\b""",
        RegexOption.IGNORE_CASE,
    )

internal fun Throwable.playbackCauses() = generateSequence(this) { it.cause }.take(16)

internal fun PlaybackException.httpResponse() =
    playbackCauses().filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()

internal fun classifyPlaybackFailure(
    error: Throwable,
    status: Int?,
    badHttpStatus: Boolean,
): PlaybackFailure {
    val messages = error.playbackCauses().mapNotNull { it.message }
    return when {
        messages.any(ageRestriction::containsMatchIn) -> PlaybackFailure.AGE_RESTRICTED
        status == 429 -> PlaybackFailure.RATE_LIMITED
        status != null && status in 500..599 -> PlaybackFailure.SERVER
        messages.any { it.contains("LOGIN_REQUIRED", ignoreCase = true) } -> PlaybackFailure.SIGN_IN
        status != null || badHttpStatus -> PlaybackFailure.HTTP
        else -> PlaybackFailure.OTHER
    }
}
