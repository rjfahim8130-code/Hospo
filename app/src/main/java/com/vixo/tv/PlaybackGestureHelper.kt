package com.vixo.tv

import android.content.Context
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView

class PlaybackGestureHelper(
    private val context: Context,
    private val playerView: PlayerView,
    private val onResizeModeChanged: (Int) -> Unit
) {
    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val currentMode = playerView.resizeMode
            when {
                detector.scaleFactor > 1.05f -> {
                    when (currentMode) {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT -> setMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM)
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> setMode(AspectRatioFrameLayout.RESIZE_MODE_FILL)
                        else -> { }
                    }
                }
                detector.scaleFactor < 0.95f -> {
                    when (currentMode) {
                        AspectRatioFrameLayout.RESIZE_MODE_FILL -> setMode(AspectRatioFrameLayout.RESIZE_MODE_ZOOM)
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> setMode(AspectRatioFrameLayout.RESIZE_MODE_FIT)
                        else -> { }
                    }
                }
            }
            return true
        }
    })

    private fun setMode(mode: Int) {
        playerView.resizeMode = mode
        onResizeModeChanged(mode)
    }

    fun onTouchEvent(event: MotionEvent) {
        scaleDetector.onTouchEvent(event)
    }

    fun toggleResizeMode() {
        val next = when (playerView.resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_FIT
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
        setMode(next)
    }
}