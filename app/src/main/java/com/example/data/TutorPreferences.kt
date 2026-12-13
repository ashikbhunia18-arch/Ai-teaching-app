package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AppUiLanguage
import com.example.domain.GradeLevel
import com.example.domain.LanguageMode
import com.example.domain.SubjectTopic
import com.example.domain.TeacherVoice
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tutorDataStore by preferencesDataStore(name = "pathshala_preferences")

data class TutorUserSettings(
    val appUiLanguage: AppUiLanguage = AppUiLanguage.BILINGUAL,
    val languageMode: LanguageMode = LanguageMode.BILINGUAL,
    val customLanguageName: String = "",
    val teacherVoice: TeacherVoice = TeacherVoice.SULAFAT,
    val subjectTopic: SubjectTopic = SubjectTopic.ALL,
    val gradeLevel: GradeLevel = GradeLevel.SECONDARY,
    val autoSpeak: Boolean = true,
    val playbackSpeed: Float = 1.0f
) {
    val activeTeachingLanguageLabel: String
        get() = languageMode.labelWithCustom(customLanguageName)
}

class TutorPreferences(private val context: Context) {
    private object Keys {
        val APP_UI_LANGUAGE = stringPreferencesKey("app_ui_language")
        val LANGUAGE_MODE = stringPreferencesKey("language_mode")
        val CUSTOM_LANGUAGE_NAME = stringPreferencesKey("custom_language_name")
        val TEACHER_VOICE = stringPreferencesKey("teacher_voice")
        val SUBJECT_TOPIC = stringPreferencesKey("subject_topic")
        val GRADE_LEVEL = stringPreferencesKey("grade_level")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
    }

    val settingsFlow: Flow<TutorUserSettings> = context.tutorDataStore.data.map { prefs ->
        val uiLang = prefs[Keys.APP_UI_LANGUAGE]?.let { name ->
            AppUiLanguage.entries.firstOrNull { it.name == name }
        } ?: AppUiLanguage.BILINGUAL
        val lang = prefs[Keys.LANGUAGE_MODE]?.let { name ->
            LanguageMode.entries.firstOrNull { it.name == name }
        } ?: LanguageMode.BILINGUAL
        val customLang = prefs[Keys.CUSTOM_LANGUAGE_NAME] ?: ""
        val voice = prefs[Keys.TEACHER_VOICE]?.let { id ->
            TeacherVoice.entries.firstOrNull { it.voiceId == id }
        } ?: TeacherVoice.SULAFAT
        val subject = prefs[Keys.SUBJECT_TOPIC]?.let { name ->
            SubjectTopic.entries.firstOrNull { it.name == name }
        } ?: SubjectTopic.ALL
        val level = prefs[Keys.GRADE_LEVEL]?.let { name ->
            GradeLevel.entries.firstOrNull { it.name == name }
        } ?: GradeLevel.SECONDARY
        val autoSpeak = prefs[Keys.AUTO_SPEAK] ?: true
        val speed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f
        TutorUserSettings(
            appUiLanguage = uiLang,
            languageMode = lang,
            customLanguageName = customLang,
            teacherVoice = voice,
            subjectTopic = subject,
            gradeLevel = level,
            autoSpeak = autoSpeak,
            playbackSpeed = speed
        )
    }

    suspend fun setAppUiLanguage(language: AppUiLanguage) {
        context.tutorDataStore.edit { it[Keys.APP_UI_LANGUAGE] = language.name }
    }

    suspend fun setLanguageMode(mode: LanguageMode) {
        context.tutorDataStore.edit { it[Keys.LANGUAGE_MODE] = mode.name }
    }

    suspend fun setCustomLanguageName(name: String) {
        context.tutorDataStore.edit { it[Keys.CUSTOM_LANGUAGE_NAME] = name }
    }

    suspend fun setTeacherVoice(voice: TeacherVoice) {
        context.tutorDataStore.edit { it[Keys.TEACHER_VOICE] = voice.voiceId }
    }

    suspend fun setSubjectTopic(topic: SubjectTopic) {
        context.tutorDataStore.edit { it[Keys.SUBJECT_TOPIC] = topic.name }
    }

    suspend fun setGradeLevel(level: GradeLevel) {
        context.tutorDataStore.edit { it[Keys.GRADE_LEVEL] = level.name }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.tutorDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.tutorDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed }
    }
}
