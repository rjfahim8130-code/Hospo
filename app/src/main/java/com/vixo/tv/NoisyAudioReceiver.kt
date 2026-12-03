package com.vixo.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.media3.common.Player

class NoisyAudioReceiver(
    private val playerProvider: () -> Player?
) : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
            playerProvider()?.pause()
        }
    }
}