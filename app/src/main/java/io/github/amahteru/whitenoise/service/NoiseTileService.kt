package io.github.amahteru.whitenoise.service

import android.content.ComponentName
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors

class NoiseTileService : TileService() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null

    private val playerListener =
        object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                updateTileState(isPlaying)
            }
        }

    override fun onStartListening() {
        super.onStartListening()
        val sessionToken = SessionToken(this, ComponentName(this, NoiseService::class.java))
        val future = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                if (future !== controllerFuture || future.isCancelled) return@addListener
                try {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    updateTileState(controller.isPlaying)
                } catch (e: Exception) {
                    Log.e("NoiseTileService", "Failed to connect to MediaController", e)
                }
            },
            MoreExecutors.directExecutor(),
        )
    }

    override fun onStopListening() {
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        mediaController = null
        controllerFuture = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val controller = mediaController
        if (controller != null) {
            togglePlay(controller)
            return
        }
        val future = controllerFuture ?: return
        future.addListener(
            {
                if (future !== controllerFuture || future.isCancelled) return@addListener
                try {
                    togglePlay(future.get())
                } catch (e: Exception) {
                    Log.e("NoiseTileService", "Failed to connect to MediaController", e)
                }
            },
            MoreExecutors.directExecutor(),
        )
    }

    private fun togglePlay(controller: MediaController) {
        controller.sendFadePlayPause(play = !controller.isPlaying)
    }

    private fun updateTileState(isPlaying: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (isPlaying) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
