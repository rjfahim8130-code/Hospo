package com.vixo.tv

import android.os.Handler
import android.os.Looper
import androidx.media3.common.Player

class SleepTimerManager(
    private val player: Player,
    private val onTimerFinished: () -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private var remainingMinutes: Int = 0
    private var isRunning = false

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!isRunning) return
            remainingMinutes--
            if (remainingMinutes <= 0) {
                isRunning = false
                player.pause()
                onTimerFinished()
            } else {
                handler.postDelayed(this, 60_000L)
            }
        }
    }

    fun start(minutes: Int) {
        cancel()
        remainingMinutes = minutes
        isRunning = true
        handler.postDelayed(tickRunnable, 60_000L)
    }

    fun cancel() {
        isRunning = false
        handler.removeCallbacks(tickRunnable)
        remainingMinutes = 0
    }

    fun isActive(): Boolean = isRunning
}