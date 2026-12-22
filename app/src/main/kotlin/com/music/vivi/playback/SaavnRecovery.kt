package com.music.vivi.playback

internal data class SaavnRecovery(
    val mediaId: String,
    val rejectedUrl: String,
    val useYouTube: Boolean,
)

internal fun recoverSaavnStream(
    previous: SaavnRecovery?,
    mediaId: String,
    client: String?,
    cachedUrl: String?,
    requestUrl: String?,
    statusCode: Int?,
): SaavnRecovery? {
    if (client != "JioSaavn" || cachedUrl == null || cachedUrl != requestUrl) return null
    if (statusCode != 401 && statusCode != 403 && statusCode != 404 && statusCode != 410)
        return null
    return SaavnRecovery(mediaId, cachedUrl, useYouTube = previous?.mediaId == mediaId)
}
