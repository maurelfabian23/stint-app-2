package com.stint.feature.livetiming

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Plays one team-radio clip at a time (official recordings served by OpenF1 over HTTPS).
 *
 * [playingUrl] is observable Compose state, so the UI can show which clip is active. Tapping the
 * active clip again stops it; a playback error or the end of the clip also resets the state.
 */
class RadioPlayer {
    private var player: MediaPlayer? = null

    /** URL of the clip currently loading/playing, or `null` when idle. */
    var playingUrl: String? by mutableStateOf(null)
        private set

    fun toggle(url: String) {
        if (playingUrl == url) stop() else play(url)
    }

    private fun play(url: String) {
        stop()
        val mediaPlayer = MediaPlayer()
        try {
            mediaPlayer.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            mediaPlayer.setDataSource(url)
            mediaPlayer.setOnPreparedListener { it.start() }
            mediaPlayer.setOnCompletionListener { stop() }
            mediaPlayer.setOnErrorListener { _, _, _ ->
                stop()
                true
            }
            player = mediaPlayer
            playingUrl = url
            mediaPlayer.prepareAsync()
        } catch (e: Exception) {
            mediaPlayer.release()
            player = null
            playingUrl = null
        }
    }

    fun stop() {
        player?.release()
        player = null
        playingUrl = null
    }
}

/** A [RadioPlayer] tied to the composition: playback stops when the caller leaves the screen. */
@Composable
fun rememberRadioPlayer(): RadioPlayer {
    val player = remember { RadioPlayer() }
    DisposableEffect(player) {
        onDispose { player.stop() }
    }
    return player
}
