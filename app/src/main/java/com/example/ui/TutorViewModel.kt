package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.TutorAiRepository
import com.example.audio.TeacherAudioController
import com.example.data.TutorPreferences
import com.example.data.TutorUserSettings
import com.example.domain.AppUiLanguage
import com.example.domain.AudioPlaybackState
import com.example.domain.AudioStatus
import com.example.domain.GradeLevel
import com.example.domain.LanguageMode
import com.example.domain.SubjectTopic
import com.example.domain.TeacherVoice
import com.example.domain.TutorMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "TutorViewModel"

enum class TutorTab {
    CLASS_BOARD,
    TOPICS_NOTES
}

data class TutorUiState(
    val selectedTab: TutorTab = TutorTab.CLASS_BOARD,
    val messages: List<TutorMessage> = emptyList(),
    val activeLessonId: String? = null,
    val draftQuestion: String = "",
    val customLanguageDraft: String = "",
    val attachedImage: Bitmap? = null,
    val settings: TutorUserSettings = TutorUserSettings(),
    val playbackState: AudioPlaybackState = AudioPlaybackState(),
    val isSubmitting: Boolean = false,
    val streamingChars: Int = 0,
    val isSettingsSheetOpen: Boolean = false
) {
    val activeLesson: TutorMessage?
        get() = activeLessonId?.let { id -> messages.firstOrNull { it.id == id } }
            ?: messages.lastOrNull()
}

class TutorViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TutorAiRepository(application.applicationContext)
    private val preferences = TutorPreferences(application.applicationContext)
    private val audioController = TeacherAudioController(application.applicationContext)

    private val _uiState = MutableStateFlow(TutorUiState())
    val uiState: StateFlow<TutorUiState> = _uiState.asStateFlow()

    private val speedSteps = listOf(0.85f, 1.0f, 1.15f, 1.25f)
    private var activeVoiceJob: Job? = null

    init {
        viewModelScope.launch {
            preferences.settingsFlow.collect { userSettings ->
                _uiState.update { state ->
                    state.copy(
                        settings = userSettings,
                        customLanguageDraft = state.customLanguageDraft.ifEmpty {
                            userSettings.customLanguageName
                        }
                    )
                }
                audioController.setPlaybackSpeed(userSettings.playbackSpeed)
            }
        }

        viewModelScope.launch {
            audioController.playbackState.collect { playback ->
                _uiState.update { state ->
                    val updatedMessages = state.messages.map { msg ->
                        if (msg.id == playback.activeMessageId) {
                            val newStatus = when {
                                msg.audioStatus == AudioStatus.SYNTHESIZING -> AudioStatus.SYNTHESIZING
                                playback.isPlaying -> AudioStatus.PLAYING
                                msg.audioFile != null || msg.usingDeviceTtsFallback -> AudioStatus.PAUSED
                                else -> msg.audioStatus
                            }
                            msg.copy(audioStatus = newStatus)
                        } else if (msg.audioStatus == AudioStatus.PLAYING) {
                            msg.copy(
                                audioStatus = if (msg.audioFile != null) AudioStatus.READY else AudioStatus.IDLE
                            )
                        } else {
                            msg
                        }
                    }
                    state.copy(
                        messages = updatedMessages,
                        playbackState = playback
                    )
                }
            }
        }

        audioController.setOnPlaybackFinishedListener { finishedMessageId ->
            _uiState.update { state ->
                state.copy(
                    messages = state.messages.map { msg ->
                        if (msg.id == finishedMessageId) {
                            msg.copy(
                                audioStatus = if (msg.audioFile != null) AudioStatus.READY else AudioStatus.IDLE
                            )
                        } else {
                            msg
                        }
                    }
                )
            }
        }
    }

    fun selectTab(tab: TutorTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun openLessonOnBoard(messageId: String) {
        _uiState.update {
            it.copy(
                activeLessonId = messageId,
                selectedTab = TutorTab.CLASS_BOARD
            )
        }
    }

    fun onDraftQuestionChange(text: String) {
        _uiState.update { it.copy(draftQuestion = text) }
    }

    fun onCustomLanguageDraftChange(text: String) {
        _uiState.update { it.copy(customLanguageDraft = text) }
    }

    fun onImageAttached(bitmap: Bitmap?) {
        _uiState.update { it.copy(attachedImage = bitmap) }
    }

    fun openSettingsSheet() {
        _uiState.update { it.copy(isSettingsSheetOpen = true) }
    }

    fun closeSettingsSheet() {
        _uiState.update { it.copy(isSettingsSheetOpen = false) }
    }

    fun selectAppUiLanguage(uiLanguage: AppUiLanguage) {
        viewModelScope.launch {
            preferences.setAppUiLanguage(uiLanguage)
        }
    }

    fun selectLanguageMode(mode: LanguageMode) {
        viewModelScope.launch {
            preferences.setLanguageMode(mode)
            if (mode == LanguageMode.BENGALI) {
                preferences.setAppUiLanguage(AppUiLanguage.BENGALI)
            } else if (mode == LanguageMode.ENGLISH) {
                preferences.setAppUiLanguage(AppUiLanguage.ENGLISH)
            } else if (mode == LanguageMode.BILINGUAL) {
                preferences.setAppUiLanguage(AppUiLanguage.BILINGUAL)
            }
        }
    }

    fun applyCustomLanguage(languageName: String) {
        val cleaned = languageName.trim()
        if (cleaned.isEmpty()) return
        _uiState.update { it.copy(customLanguageDraft = cleaned) }
        viewModelScope.launch {
            preferences.setCustomLanguageName(cleaned)
            preferences.setLanguageMode(LanguageMode.CUSTOM)
        }
    }

    fun selectTeacherVoice(voice: TeacherVoice) {
        viewModelScope.launch { preferences.setTeacherVoice(voice) }
    }

    fun selectSubjectTopic(topic: SubjectTopic) {
        viewModelScope.launch { preferences.setSubjectTopic(topic) }
    }

    fun selectGradeLevel(level: GradeLevel) {
        viewModelScope.launch { preferences.setGradeLevel(level) }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoSpeak(enabled) }
    }

    fun askFollowUp(followUpPrompt: String) {
        val active = _uiState.value.activeLesson ?: return
        val combinedPrompt = buildString {
            appendLine("Previous topic: ${active.topicTitle.ifBlank { active.questionText }}")
            appendLine("Student's follow-up request: $followUpPrompt")
        }
        askQuestion(
            overridePrompt = combinedPrompt,
            displayLabel = followUpPrompt,
            overrideLanguage = active.languageMode,
            overrideCustomLanguage = active.customLanguageName,
            overrideSubject = active.subject
        )
    }

    fun askQuestion(
        overridePrompt: String? = null,
        displayLabel: String? = null,
        overrideLanguage: LanguageMode? = null,
        overrideCustomLanguage: String? = null,
        overrideSubject: SubjectTopic? = null
    ) {
        val currentState = _uiState.value
        val questionText = (overridePrompt ?: currentState.draftQuestion).trim()
        val image = if (overridePrompt == null) currentState.attachedImage else null

        if (questionText.isEmpty() && image == null) return
        if (currentState.isSubmitting) return

        val language = overrideLanguage ?: currentState.settings.languageMode
        val customLang = overrideCustomLanguage ?: currentState.settings.customLanguageName
        val subject = overrideSubject ?: currentState.settings.subjectTopic
        val grade = currentState.settings.gradeLevel

        if (overrideLanguage != null && overrideLanguage != LanguageMode.CUSTOM) {
            selectLanguageMode(overrideLanguage)
        }
        if (overrideSubject != null) selectSubjectTopic(overrideSubject)

        val shownQuestion = (displayLabel ?: questionText).ifEmpty {
            "Photo problem explanation"
        }

        val newMessage = TutorMessage(
            questionText = shownQuestion,
            attachedImage = image,
            subject = subject,
            gradeLevel = grade,
            languageMode = language,
            customLanguageName = customLang,
            isAnswerStreaming = true
        )

        _uiState.update {
            it.copy(
                selectedTab = TutorTab.CLASS_BOARD,
                messages = it.messages + newMessage,
                activeLessonId = newMessage.id,
                draftQuestion = if (overridePrompt == null) "" else it.draftQuestion,
                attachedImage = if (overridePrompt == null) null else it.attachedImage,
                isSubmitting = true,
                streamingChars = 0
            )
        }

        viewModelScope.launch {
            try {
                val lesson = repository.generateLesson(
                    question = questionText,
                    attachedImage = image,
                    languageMode = language,
                    customLanguageName = customLang,
                    subject = subject,
                    gradeLevel = grade,
                    onProgressChars = { chars ->
                        _uiState.update { it.copy(streamingChars = chars) }
                    }
                )

                _uiState.update { state ->
                    state.copy(
                        isSubmitting = false,
                        streamingChars = 0,
                        messages = state.messages.map { msg ->
                            if (msg.id == newMessage.id) {
                                msg.copy(
                                    topicTitle = lesson.topicTitle,
                                    markdownAnswer = lesson.markdownAnswer,
                                    spokenScript = lesson.spokenScript,
                                    isAnswerStreaming = false,
                                    answerError = null
                                )
                            } else {
                                msg
                            }
                        }
                    )
                }

                if (_uiState.value.settings.autoSpeak) {
                    synthesizeAndPlay(newMessage.id)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Lesson generation timed out", e)
                markAnswerError(
                    newMessage.id,
                    "The explanation timed out. Please tap Retry to try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate lesson", e)
                markAnswerError(
                    newMessage.id,
                    e.localizedMessage ?: "Could not generate an answer right now."
                )
            }
        }
    }

    fun retryAnswer(messageId: String) {
        val msg = _uiState.value.messages.firstOrNull { it.id == messageId } ?: return
        if (_uiState.value.isSubmitting) return

        _uiState.update { state ->
            state.copy(
                isSubmitting = true,
                streamingChars = 0,
                messages = state.messages.map {
                    if (it.id == messageId) {
                        it.copy(isAnswerStreaming = true, answerError = null)
                    } else {
                        it
                    }
                }
            )
        }

        viewModelScope.launch {
            try {
                val lesson = repository.generateLesson(
                    question = msg.questionText,
                    attachedImage = msg.attachedImage,
                    languageMode = msg.languageMode,
                    customLanguageName = msg.customLanguageName,
                    subject = msg.subject,
                    gradeLevel = msg.gradeLevel,
                    onProgressChars = { chars ->
                        _uiState.update { it.copy(streamingChars = chars) }
                    }
                )
                _uiState.update { state ->
                    state.copy(
                        isSubmitting = false,
                        streamingChars = 0,
                        messages = state.messages.map {
                            if (it.id == messageId) {
                                it.copy(
                                    topicTitle = lesson.topicTitle,
                                    markdownAnswer = lesson.markdownAnswer,
                                    spokenScript = lesson.spokenScript,
                                    isAnswerStreaming = false,
                                    answerError = null
                                )
                            } else {
                                it
                            }
                        }
                    )
                }
                if (_uiState.value.settings.autoSpeak) {
                    synthesizeAndPlay(messageId)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Lesson retry timed out", e)
                markAnswerError(messageId, "The explanation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Lesson retry failed", e)
                markAnswerError(messageId, e.localizedMessage ?: "Failed to generate answer.")
            }
        }
    }

    fun onPlayPauseClicked(messageId: String) {
        val msg = _uiState.value.messages.firstOrNull { it.id == messageId } ?: return
        val playback = _uiState.value.playbackState

        if (playback.activeMessageId == messageId && playback.isPlaying) {
            audioController.pause()
            return
        }

        if (msg.usingDeviceTtsFallback) {
            useDeviceVoiceFallback(messageId)
            return
        }

        val cachedFile = msg.audioFile
        if (cachedFile != null && cachedFile.exists()) {
            audioController.playWavFile(
                messageId = messageId,
                file = cachedFile,
                speed = _uiState.value.settings.playbackSpeed
            )
        } else if (msg.audioStatus != AudioStatus.SYNTHESIZING) {
            synthesizeAndPlay(messageId)
        }
    }

    fun synthesizeAndPlay(messageId: String) {
        val msg = _uiState.value.messages.firstOrNull { it.id == messageId } ?: return
        if (msg.spokenScript.isBlank()) return

        activeVoiceJob?.cancel()
        audioController.stopAll()

        _uiState.update { state ->
            state.copy(
                messages = state.messages.map {
                    if (it.id == messageId) {
                        it.copy(
                            audioStatus = AudioStatus.SYNTHESIZING,
                            audioError = null,
                            usingDeviceTtsFallback = false
                        )
                    } else {
                        it
                    }
                }
            )
        }

        val voice = _uiState.value.settings.teacherVoice
        activeVoiceJob = viewModelScope.launch {
            try {
                val wavFile = repository.synthesizeTeacherSpeech(
                    messageId = messageId,
                    spokenScript = msg.spokenScript,
                    voice = voice,
                    languageMode = msg.languageMode,
                    customLanguageName = msg.customLanguageName
                )
                _uiState.update { state ->
                    state.copy(
                        messages = state.messages.map {
                            if (it.id == messageId) {
                                it.copy(
                                    audioFile = wavFile,
                                    audioStatus = AudioStatus.READY,
                                    audioSourceLabel = "Gemini ${voice.displayName}",
                                    audioError = null
                                )
                            } else {
                                it
                            }
                        }
                    )
                }
                audioController.playWavFile(
                    messageId = messageId,
                    file = wavFile,
                    speed = _uiState.value.settings.playbackSpeed
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini TTS timed out", e)
                markAudioError(messageId, "Voice synthesis timed out. Retry or use Device Voice.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini TTS synthesis failed", e)
                markAudioError(
                    messageId,
                    e.localizedMessage ?: "Gemini voice could not be generated."
                )
            }
        }
    }

    fun useDeviceVoiceFallback(messageId: String) {
        val msg = _uiState.value.messages.firstOrNull { it.id == messageId } ?: return
        if (msg.spokenScript.isBlank()) return

        _uiState.update { state ->
            state.copy(
                messages = state.messages.map {
                    if (it.id == messageId) {
                        it.copy(
                            usingDeviceTtsFallback = true,
                            audioSourceLabel = "Device Voice",
                            audioError = null,
                            audioStatus = AudioStatus.PLAYING
                        )
                    } else {
                        it
                    }
                }
            )
        }

        audioController.speakWithDeviceFallback(
            messageId = messageId,
            text = msg.spokenScript,
            languageMode = msg.languageMode,
            onError = { err ->
                markAudioError(messageId, err)
            }
        )
    }

    fun seekAudio(positionMs: Int) {
        audioController.seekTo(positionMs)
    }

    fun cyclePlaybackSpeed() {
        val current = _uiState.value.settings.playbackSpeed
        val idx = speedSteps.indexOfFirst { kotlin.math.abs(it - current) < 0.05f }
        val next = speedSteps[(idx + 1) % speedSteps.size]
        audioController.setPlaybackSpeed(next)
        viewModelScope.launch {
            preferences.setPlaybackSpeed(next)
        }
    }

    fun stopAudio() {
        activeVoiceJob?.cancel()
        audioController.stopAll()
    }

    fun clearSession() {
        stopAudio()
        _uiState.update {
            it.copy(
                messages = emptyList(),
                activeLessonId = null,
                isSubmitting = false,
                streamingChars = 0
            )
        }
    }

    private fun markAnswerError(messageId: String, message: String) {
        _uiState.update { state ->
            state.copy(
                isSubmitting = false,
                streamingChars = 0,
                messages = state.messages.map {
                    if (it.id == messageId) {
                        it.copy(isAnswerStreaming = false, answerError = message)
                    } else {
                        it
                    }
                }
            )
        }
    }

    private fun markAudioError(messageId: String, message: String) {
        _uiState.update { state ->
            state.copy(
                messages = state.messages.map {
                    if (it.id == messageId) {
                        it.copy(audioStatus = AudioStatus.ERROR, audioError = message)
                    } else {
                        it
                    }
                }
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioController.release()
    }
}
