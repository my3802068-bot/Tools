package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MusicTrackInfo(
    val index: Int,
    val title: String,
    val subtitle: String,
    val resId: Int
)

data class MusicPlayerState(
    val isActive: Boolean = false,
    val isPlaying: Boolean = false,
    val currentTrackIndex: Int = 0,
    val currentTrackTitle: String = "Midnight Beat",
    val loopSingle: Boolean = false
)

class MusicPlayerService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var currentTrackIndex: Int = 0
    private var isPlayingNow: Boolean = false
    private var loopSingle: Boolean = false
    private var isForegroundActive: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel()
        if (!isForegroundActive) {
            promoteToForeground()
        }

        when (intent?.action.orEmpty()) {
            ACTION_STOP -> {
                stopAndReleasePlayer()
                _state.value = MusicPlayerState(
                    isActive = false,
                    isPlaying = false,
                    currentTrackIndex = currentTrackIndex,
                    currentTrackTitle = TRACKS[currentTrackIndex].title,
                    loopSingle = loopSingle
                )
                stopForegroundCompat()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PLAY_TRACK -> {
                val trackIdx = (intent?.getIntExtra(EXTRA_TRACK_INDEX, currentTrackIndex) ?: currentTrackIndex)
                    .coerceIn(0, TRACKS.lastIndex)
                startTrack(trackIdx)
                return START_STICKY
            }
            ACTION_TOGGLE_PLAY_PAUSE -> {
                val player = mediaPlayer
                if (player == null) {
                    startTrack(currentTrackIndex)
                } else if (player.isPlaying) {
                    runCatching { player.pause() }
                    isPlayingNow = false
                    publishState()
                    promoteToForeground()
                } else {
                    runCatching { player.start() }
                    isPlayingNow = true
                    publishState()
                    promoteToForeground()
                }
                return START_STICKY
            }
            ACTION_NEXT_TRACK -> {
                val nextIdx = (currentTrackIndex + 1) % TRACKS.size
                startTrack(nextIdx)
                return START_STICKY
            }
            ACTION_TOGGLE_LOOP_SINGLE -> {
                loopSingle = !loopSingle
                runCatching { mediaPlayer?.isLooping = loopSingle }
                publishState()
                promoteToForeground()
                return START_STICKY
            }
            "" -> {
                // Restarted by system while music was active before user turned it off
                startTrack(currentTrackIndex)
                return START_STICKY
            }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep music playing even when user exits or swipes app from recents until user turns it OFF
        if (isPlayingNow || mediaPlayer != null) {
            promoteToForeground()
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun startTrack(trackIndex: Int) {
        currentTrackIndex = trackIndex.coerceIn(0, TRACKS.lastIndex)
        stopAndReleasePlayer()

        val track = TRACKS[currentTrackIndex]
        val created = runCatching {
            MediaPlayer.create(applicationContext, track.resId)?.apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                isLooping = loopSingle
                setOnCompletionListener {
                    if (!loopSingle) {
                        val nextIdx = (currentTrackIndex + 1) % TRACKS.size
                        startTrack(nextIdx)
                    }
                }
                setOnErrorListener { _, _, _ ->
                    val nextIdx = (currentTrackIndex + 1) % TRACKS.size
                    startTrack(nextIdx)
                    true
                }
                start()
            }
        }.getOrNull()

        mediaPlayer = created
        isPlayingNow = created != null
        publishState()
        promoteToForeground()
    }

    private fun stopAndReleasePlayer() {
        runCatching {
            mediaPlayer?.let { mp ->
                if (mp.isPlaying) {
                    mp.stop()
                }
                mp.reset()
                mp.release()
            }
        }
        mediaPlayer = null
        isPlayingNow = false
    }

    private fun publishState() {
        val track = TRACKS[currentTrackIndex]
        _state.value = MusicPlayerState(
            isActive = mediaPlayer != null,
            isPlaying = isPlayingNow,
            currentTrackIndex = currentTrackIndex,
            currentTrackTitle = track.title,
            loopSingle = loopSingle
        )
    }

    private fun promoteToForeground() {
        val notification = buildNotification()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID_MUSIC,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID_MUSIC, notification)
            }
            isForegroundActive = true
        }
    }

    private fun buildNotification(): Notification {
        val track = TRACKS[currentTrackIndex]
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            this,
            501,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = Intent(this, MusicPlayerService::class.java).apply {
            action = ACTION_TOGGLE_PLAY_PAUSE
        }
        val togglePi = PendingIntent.getService(
            this,
            502,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextIntent = Intent(this, MusicPlayerService::class.java).apply {
            action = ACTION_NEXT_TRACK
        }
        val nextPi = PendingIntent.getService(
            this,
            503,
            nextIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, MusicPlayerService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPi = PendingIntent.getService(
            this,
            504,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_MUSIC)
            .setSmallIcon(R.drawable.ic_stat_elite)
            .setContentTitle("${track.title} • SN Tools Music")
            .setContentText(
                if (isPlayingNow) {
                    "Playing in background • ${track.subtitle}"
                } else {
                    "Paused • Tap Play or Turn Off"
                }
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setSound(null)
            .setContentIntent(openPi)
            .addAction(
                R.drawable.ic_stat_elite,
                if (isPlayingNow) "Pause" else "Play",
                togglePi
            )
            .addAction(R.drawable.ic_stat_elite, "Next", nextPi)
            .addAction(R.drawable.ic_stat_elite, "Off", stopPi)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_MUSIC,
                "Background Music Player",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Plays SN Tools background music until you turn it off"
                setSound(null, null)
                enableVibration(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun stopForegroundCompat() {
        isForegroundActive = false
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
    }

    override fun onDestroy() {
        isForegroundActive = false
        stopAndReleasePlayer()
        _state.value = _state.value.copy(isActive = false, isPlaying = false)
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_MUSIC = "elite_music_playback"
        private const val NOTIFICATION_ID_MUSIC = 4301

        const val ACTION_PLAY_TRACK = "com.example.action.MUSIC_PLAY_TRACK"
        const val ACTION_TOGGLE_PLAY_PAUSE = "com.example.action.MUSIC_TOGGLE_PLAY_PAUSE"
        const val ACTION_NEXT_TRACK = "com.example.action.MUSIC_NEXT_TRACK"
        const val ACTION_TOGGLE_LOOP_SINGLE = "com.example.action.MUSIC_TOGGLE_LOOP_SINGLE"
        const val ACTION_STOP = "com.example.action.MUSIC_STOP"
        const val EXTRA_TRACK_INDEX = "extra_track_index"

        val TRACKS = listOf(
            MusicTrackInfo(
                index = 0,
                title = "Midnight Beat (Song 1)",
                subtitle = "Instrumental Synth Groove",
                resId = R.raw.elite_music_1
            ),
            MusicTrackInfo(
                index = 1,
                title = "Zara Zara Remix (Song 2)",
                subtitle = "Melodic Flute & Vocal Edit",
                resId = R.raw.elite_music_2
            )
        )

        private val _state = MutableStateFlow(MusicPlayerState())
        val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

        fun playTrack(context: Context, trackIndex: Int) {
            runCatching {
                val intent = Intent(context.applicationContext, MusicPlayerService::class.java).apply {
                    action = ACTION_PLAY_TRACK
                    putExtra(EXTRA_TRACK_INDEX, trackIndex)
                }
                if (_state.value.isActive) {
                    context.applicationContext.startService(intent)
                } else {
                    ContextCompat.startForegroundService(context.applicationContext, intent)
                }
            }
        }

        fun togglePlayPause(context: Context) {
            runCatching {
                val intent = Intent(context.applicationContext, MusicPlayerService::class.java).apply {
                    action = ACTION_TOGGLE_PLAY_PAUSE
                }
                if (_state.value.isActive) {
                    context.applicationContext.startService(intent)
                } else {
                    ContextCompat.startForegroundService(context.applicationContext, intent)
                }
            }
        }

        fun nextTrack(context: Context) {
            runCatching {
                val intent = Intent(context.applicationContext, MusicPlayerService::class.java).apply {
                    action = ACTION_NEXT_TRACK
                }
                if (_state.value.isActive) {
                    context.applicationContext.startService(intent)
                } else {
                    ContextCompat.startForegroundService(context.applicationContext, intent)
                }
            }
        }

        fun toggleLoopSingle(context: Context) {
            runCatching {
                val intent = Intent(context.applicationContext, MusicPlayerService::class.java).apply {
                    action = ACTION_TOGGLE_LOOP_SINGLE
                }
                if (_state.value.isActive) {
                    context.applicationContext.startService(intent)
                } else {
                    ContextCompat.startForegroundService(context.applicationContext, intent)
                }
            }
        }

        fun stopMusic(context: Context) {
            runCatching {
                val intent = Intent(context.applicationContext, MusicPlayerService::class.java).apply {
                    action = ACTION_STOP
                }
                context.applicationContext.startService(intent)
            }
        }
    }
}
