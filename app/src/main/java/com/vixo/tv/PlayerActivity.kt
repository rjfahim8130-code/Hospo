package com.vixo.tv

import android.app.PictureInPictureParams
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Rational
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlin.math.abs

class PlayerActivity : AppCompatActivity() {

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private lateinit var playerView: androidx.media3.ui.PlayerView
    private lateinit var tvGestureFeedback: TextView

    private lateinit var btnPlayPause: ImageButton
    private lateinit var seekBar: SeekBar
    private lateinit var tvCurrentTime: TextView
    private lateinit var tvTotalTime: TextView
    private lateinit var bottomBar: LinearLayout
    private lateinit var btnLock: ImageButton

    private var videoUri: Uri? = null
    private var videoTitle: String = ""
    private var videoId: Long = 0L
    private var playlist: ArrayList<String> = arrayListOf()
    private var playlistIndex: Int = 0

    private var currentSpeed = 1.0f
    private val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    private var brightness = 0.5f
    private var volumeAtStart = 0f
    private var startY = 0f
    private var startX = 0f
    private var isBrightnessGesture = false
    private var isVolumeGesture = false
    private var isLocked = false
    private var isControllerVisible = true

    private lateinit var gestureDetector: GestureDetector
    private lateinit var playbackGestureHelper: PlaybackGestureHelper
    private val uiHandler = Handler(Looper.getMainLooper())
    private var pendingResumePos = 0L

    private var sleepTimerManager: SleepTimerManager? = null
    private var noisyReceiver: NoisyAudioReceiver? = null
    private var isReceiverRegistered = false

    private val progressRunnable = object : Runnable {
        override fun run() {
            mediaController?.let { p ->
                if (p.isPlaying) {
                    val pos = p.currentPosition
                    val dur = p.duration.coerceAtLeast(0)
                    seekBar.max = dur.toInt()
                    seekBar.progress = pos.toInt()
                    tvCurrentTime.text = formatTime(pos)
                    tvTotalTime.text = if (dur > 0) formatTime(dur) else "--:--"
                }
            }
            uiHandler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        videoUri = intent.getStringExtra("video_uri")?.let { Uri.parse(it) }
        videoTitle = intent.getStringExtra("video_title") ?: "Video"
        videoId = intent.getLongExtra("video_id", 0L)
        playlist = intent.getStringArrayListExtra("playlist") ?: arrayListOf()
        playlistIndex = intent.getIntExtra("playlist_index", 0)

        playerView = findViewById(R.id.playerView)
        tvGestureFeedback = findViewById(R.id.tvGestureFeedback)

        setupCustomController()
        setupGestures()
        restoreWatchProgress()
        updateOrientationUi(resources.configuration.orientation)
        connectToPlaybackService()
    }

    private fun connectToPlaybackService() {
        val sessionToken = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture?.addListener({
            mediaController = controllerFuture?.get()
            playerView.player = mediaController
            mediaController?.addListener(playerListener)
            videoUri?.let {
                mediaController?.setMediaItem(MediaItem.fromUri(it))
                mediaController?.prepare()
                if (pendingResumePos > 0) mediaController?.seekTo(pendingResumePos)
                mediaController?.play()
            }
            setupSleepTimer()
            registerNoisyReceiver()
        }, MoreExecutors.directExecutor())
    }

    private fun setupSleepTimer() {
        mediaController?.let {
            sleepTimerManager = SleepTimerManager(it) {
                runOnUiThread {
                    Toast.makeText(this, "Sleep timer finished, playback paused", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun registerNoisyReceiver() {
        if (isReceiverRegistered) return
        noisyReceiver = NoisyAudioReceiver { mediaController }
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(noisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(noisyReceiver, filter)
        }
        isReceiverRegistered = true
    }

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            if (state == Player.STATE_READY) {
                btnPlayPause.setImageResource(
                    if (mediaController?.isPlaying == true) R.drawable.ic_pause_large
                    else R.drawable.ic_play_large
                )
            }
            if (state == Player.STATE_ENDED) {
                saveWatchProgress()
                playNextIfAvailable()
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            btnPlayPause.setImageResource(
                if (isPlaying) R.drawable.ic_pause_large
                else R.drawable.ic_play_large
            )
        }

        override fun onPlayerError(error: PlaybackException) {
            Toast.makeText(this@PlayerActivity, "Error: ${error.errorCodeName}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun playNextIfAvailable() {
        if (playlistIndex + 1 < playlist.size) {
            playlistIndex++
            videoUri = Uri.parse(playlist[playlistIndex])
            mediaController?.setMediaItem(MediaItem.fromUri(videoUri!!))
            mediaController?.prepare()
            mediaController?.play()
            pendingResumePos = 0L
            Toast.makeText(this, "Playing next video...", Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupCustomController() {
        btnPlayPause = findViewById(R.id.btnPlayPause)
        seekBar = findViewById(R.id.seekBar)
        tvCurrentTime = findViewById(R.id.tvCurrentTime)
        tvTotalTime = findViewById(R.id.tvTotalTime)
        bottomBar = findViewById(R.id.bottomBar)
        btnLock = findViewById(R.id.btnLock)

        btnPlayPause.setOnClickListener {
            mediaController?.let { if (it.isPlaying) it.pause() else it.play() }
        }

        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) tvCurrentTime.text = formatTime(progress.toLong())
            }
            override fun onStartTrackingTouch(sb: SeekBar) { mediaController?.pause() }
            override fun onStopTrackingTouch(sb: SeekBar) {
                mediaController?.seekTo(sb.progress.toLong())
                mediaController?.play()
            }
        })

        findViewById<ImageButton>(R.id.btnBack10).setOnClickListener {
            mediaController?.let { it.seekTo((it.currentPosition - 10000).coerceAtLeast(0)) }
        }
        findViewById<ImageButton>(R.id.btnForward10).setOnClickListener {
            mediaController?.let { it.seekTo(it.currentPosition + 10000) }
        }
        findViewById<ImageButton>(R.id.btnSpeed).setOnClickListener { showSpeedDialog() }
        findViewById<ImageButton>(R.id.btnFullscreen).setOnClickListener { toggleOrientation() }
        findViewById<ImageButton>(R.id.btnSubtitle).setOnClickListener { showSubtitleMenu() }
        findViewById<ImageButton>(R.id.btnAudioTrack).setOnClickListener { showAudioTrackMenu() }
        findViewById<ImageButton>(R.id.btnSleepTimer).setOnClickListener { showSleepTimerDialog() }
        findViewById<ImageButton>(R.id.btnResize).setOnClickListener {
            playbackGestureHelper.toggleResizeMode()
        }

        btnLock.setOnClickListener {
            isLocked = !isLocked
            bottomBar.visibility = if (isLocked) View.GONE else View.VISIBLE
            btnPlayPause.visibility = if (isLocked) View.GONE else View.VISIBLE
        }

        findViewById<ImageButton>(R.id.btnPip).setOnClickListener { enterPipMode() }
    }

    private fun showSleepTimerDialog() {
        val options = arrayOf("Off", "15 minutes", "30 minutes", "45 minutes", "60 minutes")
        AlertDialog.Builder(this)
            .setTitle("Sleep Timer")
            .setItems(options) { dialog, which ->
                if (which == 0) {
                    sleepTimerManager?.cancel()
                    Toast.makeText(this, "Sleep timer cancelled", Toast.LENGTH_SHORT).show()
                } else {
                    val minutes = when (which) {
                        1 -> 15; 2 -> 30; 3 -> 45; 4 -> 60; else -> 30
                    }
                    sleepTimerManager?.start(minutes)
                    Toast.makeText(this, "Sleep timer set: ${minutes}min", Toast.LENGTH_SHORT).show()
                }
                dialog.dismiss()
            }
            .show()
    }

    private fun showSubtitleMenu() {
        val tracks = mediaController?.currentTracks ?: return
        val subtitleGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
        if (subtitleGroups.isEmpty() || subtitleGroups.all { it.length == 0 }) {
            Toast.makeText(this, "No subtitles available", Toast.LENGTH_SHORT).show()
            return
        }

        val options = mutableListOf<String>()
        options.add("Off")
        val overrides = mutableListOf<TrackSelectionOverride?>()
        overrides.add(null)

        subtitleGroups.forEach { group ->
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                val label = format.label ?: format.language ?: "Track ${options.size}"
                options.add(label)
                overrides.add(TrackSelectionOverride(group.mediaTrackGroup, i))
            }
        }

        AlertDialog.Builder(this)
            .setTitle("Subtitles")
            .setItems(options.toTypedArray()) { dialog, which ->
                mediaController?.trackSelectionParameters = mediaController!!.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, which == 0)
                    .apply {
                        val override = overrides[which]
                        if (override != null) setOverrideForType(override)
                        else clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    }
                    .build()
                dialog.dismiss()
            }
            .show()
    }

    private fun showAudioTrackMenu() {
        val tracks = mediaController?.currentTracks ?: return
        val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
        if (audioGroups.isEmpty() || audioGroups.all { it.length == 0 }) {
            Toast.makeText(this, "No audio tracks available", Toast.LENGTH_SHORT).show()
            return
        }

        val options = mutableListOf<String>()
        val overrides = mutableListOf<TrackSelectionOverride>()

        audioGroups.forEach { group ->
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                val label = format.label ?: format.language ?: "Track ${options.size + 1}"
                options.add(label)
                overrides.add(TrackSelectionOverride(group.mediaTrackGroup, i))
            }
        }

        AlertDialog.Builder(this)
            .setTitle("Audio Track")
            .setItems(options.toTypedArray()) { dialog, which ->
                mediaController?.trackSelectionParameters = mediaController!!.trackSelectionParameters
                    .buildUpon()
                    .setOverrideForType(overrides[which])
                    .build()
                dialog.dismiss()
            }
            .show()
    }

    private fun enterPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        } else {
            Toast.makeText(this, "PiP requires Android 8.0+", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && mediaController?.isPlaying == true) {
            enterPipMode()
        }
    }

    override fun onPictureInPictureModeChanged(isInPip: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPip, newConfig)
        if (isInPip) {
            bottomBar.visibility = View.GONE
            btnPlayPause.visibility = View.GONE
        } else {
            if (!isLocked) {
                bottomBar.visibility = View.VISIBLE
                btnPlayPause.visibility = View.VISIBLE
            }
        }
    }

    private fun toggleOrientation() {
        requestedOrientation =
            if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE)
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    }

    private fun setupGestures() {
        playbackGestureHelper = PlaybackGestureHelper(this, playerView) { }

        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                if (isLocked) return true
                val width = playerView.width
                mediaController?.let {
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
                if (isLocked) return true
                isControllerVisible = !isControllerVisible
                bottomBar.visibility = if (isControllerVisible) View.VISIBLE else View.GONE
                btnPlayPause.visibility = if (isControllerVisible) View.VISIBLE else View.GONE
                return true
            }
        })

        playerView.setOnTouchListener { _, event ->
            playbackGestureHelper.onTouchEvent(event)
            gestureDetector.onTouchEvent(event)
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.x; startY = event.y
                    isBrightnessGesture = false; isVolumeGesture = false
                    val am = getSystemService(AUDIO_SERVICE) as AudioManager
                    volumeAtStart = am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()
                }
                MotionEvent.ACTION_MOVE -> {
                    if (isLocked) return@setOnTouchListener true
                    val dx = event.x - startX; val dy = event.y - startY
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
                    isBrightnessGesture = false; isVolumeGesture = false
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
                mediaController?.playbackParameters = PlaybackParameters(currentSpeed)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun restoreWatchProgress() {
        val savedPos = WatchHistoryManager.getPosition(this, videoId)
        if (savedPos > 5000) {
            AlertDialog.Builder(this)
                .setTitle("Continue watching?")
                .setMessage("Resume from ${formatTime(savedPos)}")
                .setPositiveButton("Resume") { _, _ -> pendingResumePos = savedPos }
                .setNegativeButton("Start over", null)
                .show()
        }
    }

    private fun saveWatchProgress() {
        mediaController?.let {
            WatchHistoryManager.savePosition(this, videoId, it.currentPosition)
        }
    }

    private fun updateOrientationUi(orientation: Int) {
        if (orientation == Configuration.ORIENTATION_LANDSCAPE) enterImmersive()
        else exitImmersive()
    }

    private fun enterImmersive() {
        val controller = WindowInsetsControllerCompat(window, findViewById(R.id.playerRoot))
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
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
        uiHandler.post(progressRunnable)
    }

    override fun onStop() {
        super.onStop()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !isInPictureInPictureMode) {
            saveWatchProgress()
        }
        uiHandler.removeCallbacks(progressRunnable)
    }

    override fun onDestroy() {
        sleepTimerManager?.cancel()
        if (isReceiverRegistered) {
            try { unregisterReceiver(noisyReceiver) } catch (_: Exception) { }
            isReceiverRegistered = false
        }
        mediaController?.removeListener(playerListener)
        controllerFuture?.addListener({
            mediaController?.release()
            mediaController = null
        }, MoreExecutors.directExecutor())
        super.onDestroy()
    }

    override fun onBackPressed() {
        if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    private fun formatTime(ms: Long): String {
        val s = ms / 1000
        val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
        return if (h > 0) String.format("%d:%02d:%02d", h, m, sec)
        else String.format("%02d:%02d", m, sec)
    }
}