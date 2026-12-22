/** vivimusic Project (C) 2026 Licensed under GPL-3.0 | See git history for contributors */
package com.music.vivi.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.PlaybackException
import com.music.vivi.R
import com.music.vivi.playback.PlaybackFailure
import com.music.vivi.playback.classifyPlaybackFailure
import com.music.vivi.playback.httpResponse
import com.music.vivi.playback.playbackCauses

@Composable
fun PlaybackError(
    error: PlaybackException,
    retry: () -> Unit,
) {
    val status = error.httpResponse()?.responseCode
    val failure =
        classifyPlaybackFailure(
            error,
            status,
            error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        )
    val errorMessage =
        when (failure) {
            PlaybackFailure.AGE_RESTRICTED -> stringResource(R.string.playback_age_restricted)
            PlaybackFailure.SIGN_IN -> stringResource(R.string.playback_sign_in)
            PlaybackFailure.RATE_LIMITED -> stringResource(R.string.playback_rate_limit)
            PlaybackFailure.SERVER -> stringResource(R.string.playback_server_error)
            PlaybackFailure.HTTP -> stringResource(R.string.playback_http_error)
            PlaybackFailure.OTHER ->
                error.playbackCauses().mapNotNull { it.message }.lastOrNull { it.isNotBlank() }
                    ?: stringResource(R.string.error_unknown)
        }
    val code =
        status?.let { "HTTP $it · ${error.errorCode}" }
            ?: "${getErrorCodeName(error.errorCode)} (${error.errorCode})"

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth().padding(16.dp),
    ) {
        // Error icon
        Icon(
            painter = painterResource(R.drawable.error),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(48.dp),
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Main error message
        Text(
            text = stringResource(R.string.error_playback_failed),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Error details
        Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Error code
        Text(
            text = code,
            style =
                MaterialTheme.typography.bodySmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                ),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Retry button
        Button(
            onClick = retry,
            shape = RoundedCornerShape(20.dp),
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                ),
        ) {
            Icon(
                painter = painterResource(R.drawable.replay),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = stringResource(R.string.retry))
        }
    }
}

/** Get human-readable error code name from PlaybackException error code */
private fun getErrorCodeName(errorCode: Int): String {
    return when (errorCode) {
        PlaybackException.ERROR_CODE_UNSPECIFIED -> "Unspecified"
        PlaybackException.ERROR_CODE_REMOTE_ERROR -> "Remote error"
        PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> "Behind live window"
        PlaybackException.ERROR_CODE_TIMEOUT -> "Timeout"
        PlaybackException.ERROR_CODE_FAILED_RUNTIME_CHECK -> "Failed runtime check"
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> "I/O unspecified"
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED -> "I/O network connection failed"
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
            "I/O network connection timeout"
        PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE -> "I/O invalid HTTP content type"
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "I/O bad HTTP status"
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> "I/O file not found"
        PlaybackException.ERROR_CODE_IO_NO_PERMISSION -> "I/O no permission"
        PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED -> "I/O cleartext not permitted"
        PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE ->
            "I/O read position out of range"
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED -> "Parsing container malformed"
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED -> "Parsing manifest malformed"
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ->
            "Parsing container unsupported"
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED -> "Parsing manifest unsupported"
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED -> "Decoder initialization failed"
        PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED -> "Decoder query failed"
        PlaybackException.ERROR_CODE_DECODING_FAILED -> "Decoding failed"
        PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
            "Decoding format exceeds capabilities"
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED -> "Decoding format unsupported"
        PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED -> "Audio track initialization failed"
        PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED -> "Audio track write failed"
        PlaybackException.ERROR_CODE_DRM_UNSPECIFIED -> "DRM unspecified"
        PlaybackException.ERROR_CODE_DRM_SCHEME_UNSUPPORTED -> "DRM scheme unsupported"
        PlaybackException.ERROR_CODE_DRM_PROVISIONING_FAILED -> "DRM provisioning failed"
        PlaybackException.ERROR_CODE_DRM_CONTENT_ERROR -> "DRM content error"
        PlaybackException.ERROR_CODE_DRM_LICENSE_ACQUISITION_FAILED ->
            "DRM license acquisition failed"
        PlaybackException.ERROR_CODE_DRM_DISALLOWED_OPERATION -> "DRM disallowed operation"
        PlaybackException.ERROR_CODE_DRM_SYSTEM_ERROR -> "DRM system error"
        PlaybackException.ERROR_CODE_DRM_DEVICE_REVOKED -> "DRM device revoked"
        PlaybackException.ERROR_CODE_DRM_LICENSE_EXPIRED -> "DRM license expired"
        else -> "Unknown error"
    }
}
