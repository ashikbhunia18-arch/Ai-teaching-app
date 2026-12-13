package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.domain.AudioPlaybackState
import com.example.domain.LanguageMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private const val TAG = "TeacherAudioController"

class TeacherAudioController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _playbackState = MutableStateFlow(AudioPlaybackState())
    val playbackState: StateFlow<AudioPlaybackState> = _playbackState.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null
    private var currentFilePath: String? = null

    private var deviceTts: TextToSpeech? = null
    private var isDeviceTtsReady = false
    private var isUsingDeviceTts = false

    private var onPlaybackFinished: ((String) -> Unit)? = null

    fun setOnPlaybackFinishedListener(listener: (String) -> Unit) {
        onPlaybackFinished = listener
    }

    fun playWavFile(messageId: String, file: File, speed: Float = _playbackState.value.playbackSpeed) {
        stopDeviceTts()
        isUsingDeviceTts = false

        val state = _playbackState.value
        // If same message & same file is already loaded and paused, just resume
        if (state.activeMessageId == messageId && currentFilePath == file.absolutePath && mediaPlayer != null) {
            resume()
            return
        }

        releaseMediaPlayer()

        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(file.absolutePath)
                prepare()
                applySpeed(this, speed)
                setOnCompletionListener {
                    stopProgressTicker()
                    val finishedId = _playbackState.value.activeMessageId
                    _playbackState.update {
                        it.copy(
                            isPlaying = false,
                            currentPositionMs = it.durationMs
                        )
                    }
                    if (finishedId != null) {
                        onPlaybackFinished?.invoke(finishedId)
                    }
                }
                start()
            }

            mediaPlayer = player
            currentFilePath = file.absolutePath
            _playbackState.value = AudioPlaybackState(
                activeMessageId = messageId,
                isPlaying = true,
                currentPositionMs = 0,
                durationMs = player.duration.coerceAtLeast(1),
                playbackSpeed = speed
            )
            startProgressTicker()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to play WAV file", e)
            releaseMediaPlayer()
            _playbackState.update { it.copy(isPlaying = false) }
        }
    }

    fun pause() {
        if (isUsingDeviceTts) {
            stopDeviceTts()
            _playbackState.update { it.copy(isPlaying = false) }
            return
        }
        val player = mediaPlayer ?: return
        if (player.isPlaying) {
            player.pause()
            stopProgressTicker()
            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    currentPositionMs = player.currentPosition
                )
            }
        }
    }

    fun resume() {
        val player = mediaPlayer ?: return
        if (!player.isPlaying) {
            // If playback had reached the end, seek back to 0 for replay
            if (player.currentPosition >= (player.duration - 150).coerceAtLeast(0)) {
                player.seekTo(0)
            }
            applySpeed(player, _playbackState.value.playbackSpeed)
            player.start()
            _playbackState.update { it.copy(isPlaying = true) }
            startProgressTicker()
        }
    }

    fun seekTo(positionMs: Int) {
        val player = mediaPlayer ?: return
        val clamped = positionMs.coerceIn(0, player.duration.coerceAtLeast(0))
        player.seekTo(clamped)
        _playbackState.update { it.copy(currentPositionMs = clamped) }
    }

    fun setPlaybackSpeed(speed: Float) {
        _playbackState.update { it.copy(playbackSpeed = speed) }
        val player = mediaPlayer
        if (player != null) {
            val wasPlaying = player.isPlaying
            applySpeed(player, speed)
            if (!wasPlaying && player.isPlaying) {
                player.pause()
            }
        }
        deviceTts?.setSpeechRate(speed)
    }

    fun speakWithDeviceFallback(
        messageId: String,
        text: String,
        languageMode: LanguageMode,
        onError: (String) -> Unit
    ) {
        releaseMediaPlayer()
        isUsingDeviceTts = true

        val initAndSpeak = { tts: TextToSpeech ->
            val locale = when (languageMode) {
                LanguageMode.BENGALI -> Locale("bn", "BD")
                LanguageMode.ENGLISH -> Locale.US
                LanguageMode.BILINGUAL, LanguageMode.CUSTOM -> {
                    val hasBengali = text.any { it in '\u0980'..'\u09FF' }
                    if (hasBengali) Locale("bn", "BD") else Locale.getDefault()
                }
            }
            val result = tts.setLanguage(locale)
            if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.US)
            }
            tts.setPitch(1.02f)
            tts.setSpeechRate(_playbackState.value.playbackSpeed)
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _playbackState.update {
                        it.copy(
                            activeMessageId = messageId,
                            isPlaying = true,
                            currentPositionMs = 0,
                            durationMs = 0
                        )
                    }
                }

                override fun onDone(utteranceId: String?) {
                    _playbackState.update { it.copy(isPlaying = false) }
                    onPlaybackFinished?.invoke(messageId)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    _playbackState.update { it.copy(isPlaying = false) }
                    onError("Device voice could not read this message.")
                }
            })
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, messageId)
        }

        val existing = deviceTts
        if (existing != null && isDeviceTtsReady) {
            initAndSpeak(existing)
        } else {
            deviceTts?.shutdown()
            deviceTts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    isDeviceTtsReady = true
                    deviceTts?.let(initAndSpeak)
                } else {
                    isDeviceTtsReady = false
                    onError("Device text-to-speech engine unavailable.")
                }
            }
        }
    }

    fun stopAll() {
        releaseMediaPlayer()
        stopDeviceTts()
        _playbackState.value = AudioPlaybackState(playbackSpeed = _playbackState.value.playbackSpeed)
    }

    fun release() {
        stopAll()
        deviceTts?.shutdown()
        deviceTts = null
        isDeviceTtsReady = false
    }

    private fun applySpeed(player: MediaPlayer, speed: Float) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                player.playbackParams = PlaybackParams().setSpeed(speed)
            } catch (e: Exception) {
                Log.w(TAG, "PlaybackParams speed adjustment unsupported", e)
            }
        }
    }

    private fun startProgressTicker() {
        stopProgressTicker()
        progressJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer
                if (player != null && player.isPlaying) {
                    _playbackState.update {
                        it.copy(
                            currentPositionMs = player.currentPosition,
                            durationMs = player.duration.coerceAtLeast(1)
                        )
                    }
                }
                delay(150L)
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun releaseMediaPlayer() {
        stopProgressTicker()
        currentFilePath = null
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    private fun stopDeviceTts() {
        try {
            deviceTts?.stop()
        } catch (_: Exception) {
        }
        isUsingDeviceTts = false
    }
}
