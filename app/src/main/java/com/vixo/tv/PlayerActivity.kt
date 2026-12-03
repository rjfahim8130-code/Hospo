package com.vixo.tv

import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlin.math.abs

class PlayerActivity : AppCompatActivity() {

    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var tvGestureFeedback: TextView
    private lateinit var tvSpeed: TextView

    private var videoUri: Uri? = null
    private var currentSpeed = 1.0f
    private val speeds = floatArrayOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    private var brightness = 0.5f
    private var volumeAtStart = 0f
    private var startY = 0f
    private var startX = 0f
    private var isBrightnessGesture = false
    private var isVolumeGesture = false

    private lateinit var gestureDetector: GestureDetector

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)

        WindowCompat.setDecorFitsSystemWindows(window, false)

        videoUri = intent.getStringExtra("video_uri")?.let { Uri.parse(it) }

        playerView = findViewById(R.id.playerView)
        tvGestureFeedback = findViewById(R.id.tvGestureFeedback)
        tvSpeed = findViewById(R.id.tvSpeed)

        // Long press on player to change speed
        playerView.setOnLongClickListener {
            showSpeedDialog()
            true
        }

        setupGestures()
        updateOrientationUi(resources.configuration.orientation)
    }

    private fun setupGestures() {
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                val width = playerView.width
                player?.let {
                    if (e.x < width / 2) {
                        it.seekTo((it.currentPosition - 10000).coerceAtLeast(0))
                        showFeedback("« 10s")
                    } else {
                        it.seekTo(it.currentPosition + 10000)
                        showFeedback("10s »")
                    }
                }
                return true
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (playerView.isControllerFullyVisible) {
                    playerView.hideController()
                } else {
                    playerView.showController()
                }
                return true
            }
        })

        playerView.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.x
                    startY = event.y
                    isBrightnessGesture = false
                    isVolumeGesture = false
                    val am = getSystemService(AUDIO_SERVICE) as AudioManager
                    volumeAtStart = am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.x - startX
                    val dy = event.y - startY
                    val width = playerView.width.toFloat()

                    if (!isBrightnessGesture && !isVolumeGesture) {
                        if (abs(dy) > abs(dx) && abs(dy) > 40) {
                            if (startX < width / 2) isBrightnessGesture = true
                            else isVolumeGesture = true
                        }
                    }

                    if (isBrightnessGesture) {
                        val delta = -dy / playerView.height
                        brightness = (brightness + delta).coerceIn(0.01f, 1f)
                        val lp = window.attributes
                        lp.screenBrightness = brightness
                        window.attributes = lp
                        showFeedback("Brightness ${(brightness * 100).toInt()}%")
                        startY = event.y
                    } else if (isVolumeGesture) {
                        val am = getSystemService(AUDIO_SERVICE) as AudioManager
                        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                        val delta = -dy / playerView.height
                        val newVol = (volumeAtStart + delta * maxVol).coerceIn(0f, maxVol.toFloat())
                        am.setStreamVolume(AudioManager.STREAM_MUSIC, newVol.toInt(), 0)
                        showFeedback("Volume ${(newVol / maxVol * 100).toInt()}%")
                        startY = event.y
                        volumeAtStart = newVol
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isBrightnessGesture = false
                    isVolumeGesture = false
                }
            }
            true
        }
    }

    private fun showFeedback(text: String) {
        tvGestureFeedback.text = text
        tvGestureFeedback.visibility = View.VISIBLE
        tvGestureFeedback.animate().cancel()
        tvGestureFeedback.alpha = 1f
        tvGestureFeedback.postDelayed({
            tvGestureFeedback.animate().alpha(0f).setDuration(300).withEndAction {
                tvGestureFeedback.visibility = View.GONE
            }.start()
        }, 700)
    }

    private fun showSpeedDialog() {
        val labels = speeds.map { "${it}x" }.toTypedArray()
        val currentIndex = speeds.indexOf(currentSpeed).coerceAtLeast(0)

        AlertDialog.Builder(this)
            .setTitle("Playback Speed")
            .setSingleChoiceItems(labels, currentIndex) { dialog, which ->
                currentSpeed = speeds[which]
                player?.playbackParameters = PlaybackParameters(currentSpeed)
                tvSpeed.text = "${currentSpeed}x"
                tvSpeed.visibility = View.VISIBLE
                tvSpeed.postDelayed({ tvSpeed.visibility = View.GONE }, 1500)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun initializePlayer() {
        if (player == null) {
            player = ExoPlayer.Builder(this).build().also { exo ->
                playerView.player = exo
                exo.playWhenReady = true
                videoUri?.let {
                    exo.setMediaItem(MediaItem.fromUri(it))
                    exo.prepare()
                    exo.play()
                }
            }
        }
    }

    private fun releasePlayer() {
        player?.release()
        player = null
    }

    private fun updateOrientationUi(orientation: Int) {
        if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
            enterImmersive()
        } else {
            exitImmersive()
        }
    }

    private fun enterImmersive() {
        val controller = WindowInsetsControllerCompat(window, findViewById(R.id.playerRoot))
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun exitImmersive() {
        val controller = WindowInsetsControllerCompat(window, findViewById(R.id.playerRoot))
        controller.show(WindowInsetsCompat.Type.systemBars())
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateOrientationUi(newConfig.orientation)
    }

    override fun onStart() {
        super.onStart()
        initializePlayer()
    }

    override fun onStop() {
        super.onStop()
        releasePlayer()
    }
}
