package com.example.autoiptv

import android.content.Context
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory

/** Un único reproductor compartido entre la pantalla del móvil y la del coche. */
object PlayerHolder {
    private var player: ExoPlayer? = null

    @OptIn(UnstableApi::class)
    fun get(ctx: Context): ExoPlayer {
        player?.let { return it }
        val app = ctx.applicationContext
        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent("VLC/3.0.18 LibVLC/3.0.18")
        val p = ExoPlayer.Builder(app)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(app, http)))
            .setLoadControl(DefaultLoadControl())
            .build()
        p.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                Toast.makeText(app, "Error de reproducción: ${error.errorCodeName}", Toast.LENGTH_LONG).show()
            }
        })
        player = p
        return p
    }

    fun play(ctx: Context, channel: Channel) {
        val p = get(ctx)
        p.setMediaItem(MediaItem.fromUri(channel.url))
        p.prepare()
        p.playWhenReady = true
    }
}
