package com.masterplayer.player

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs

/**
 * Gesture system inspired by popular players (MX / MAX style).
 * Left side  -> Brightness
 * Right side -> Volume
 * Horizontal -> Seek
 * Double tap -> Play/Pause or seek jump
 */
class GestureHandler(
    private val onBrightnessChange: (Float) -> Unit,
    private val onVolumeChange: (Float) -> Unit,
    private val onSeek: (Long) -> Unit,
    private val onDoubleTap: (Boolean) -> Unit, // true = right side
    private val screenWidth: Float,
    private val screenHeight: Float
) {
    private var startX = 0f
    private var startY = 0f
    private var isHorizontal = false
    private var isVertical = false

    fun Modifier.playerGestures(): Modifier = this.then(
        pointerInput(Unit) {
            detectTapGestures(
                onDoubleTap = { offset ->
                    val isRight = offset.x > screenWidth / 2
                    onDoubleTap(isRight)
                }
            )
        }.pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { offset ->
                    startX = offset.x
                    startY = offset.y
                    isHorizontal = false
                    isVertical = false
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    val dx = dragAmount.x
                    val dy = dragAmount.y

                    if (!isHorizontal && !isVertical) {
                        if (abs(dx) > abs(dy) && abs(dx) > 10) {
                            isHorizontal = true
                        } else if (abs(dy) > abs(dx) && abs(dy) > 10) {
                            isVertical = true
                        }
                    }

                    if (isVertical) {
                        val isLeftSide = startX < screenWidth / 2
                        val delta = -dy / screenHeight
                        if (isLeftSide) {
                            onBrightnessChange(delta)
                        } else {
                            onVolumeChange(delta)
                        }
                    } else if (isHorizontal) {
                        // Seek will be calculated with duration later
                        onSeek((dx * 100).toLong())
                    }
                }
            )
        }
    )
}
