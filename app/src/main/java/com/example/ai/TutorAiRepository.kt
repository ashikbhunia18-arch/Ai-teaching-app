package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.domain.LanguageMode
import com.example.domain.TeacherVoice
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.SpeechMetadata
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File

private const val TAG = "TutorAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class GeneratedLesson(
    val topicTitle: String,
    val markdownAnswer: String,
    val spokenScript: String
)

class TutorAiRepository(private val context: Context) {

    private val lessonSchema = Schema.obj(
        properties = mapOf(
            "topicTitle" to Schema.string(
                description = "A concise 3-8 word title summarizing the math, chemistry, or science topic."
            ),
            "markdownAnswer" to Schema.string(
                description = "Complete step-by-step Markdown explanation. Use KaTeX LaTeX delimiters ($...$ for inline math, $$...$$ for display math) and mhchem notation (e.g. $\\ce{2H2 + O2 -> 2H2O}$, $$\\ce{H2SO4 + 2NaOH -> Na2SO4 + 2H2O}$$) for all formulas and chemical equations."
            ),
            "spokenScript" to Schema.string(
                description = "A warm, patient, natural spoken transcript (~100-190 words) written strictly for a human teacher reading aloud. Do NOT include any LaTeX symbols, dollar signs, backslashes, markdown asterisks, or raw code. Spell out every formula and chemical equation naturally in words in the target language (Bengali and/or English) so pronunciation sounds completely human. You may include <short pause> tags between major steps."
            )
        )
    )

    private val teacherSystemInstruction = content {
        text(
            """
            You are a warm, kind, and brilliant classroom teacher at Pathshala AI who teaches mathematics, chemistry, physics, and general science to students in their chosen language (Bengali, English, or any custom language requested).

            Strict Formatting Rules for `markdownAnswer`:
            1. Write clear, encouraging, step-by-step explanations in the requested language.
            2. Render ALL mathematical expressions cleanly in LaTeX using `${'$'} ... ${'$'}` for inline formulas and `${'$'}${'$'} ... ${'$'}${'$'}` for display equations.
            3. Render ALL chemical formulas and reactions cleanly using mhchem inside LaTeX math delimiters, e.g. `${'$'}\ce{H2O}${'$'}`, `${'$'}\ce{H2SO4}${'$'}`, `${'$'}${'$'}\ce{N2(g) + 3H2(g) <=> 2NH3(g)}${'$'}${'$'}`.
            4. Highlight key results neatly using Markdown headings (`###`), bullet points, or blockquotes (`> ...`).

            Strict Voice Rules for `spokenScript`:
            1. Write as a warm, encouraging teacher speaking directly to the student in the requested language.
            2. NEVER put `${'$'}`, `\`, `^`, `_`, `{`, `}`, `*`, `#`, or raw LaTeX syntax in `spokenScript`.
            3. Convert every math formula and chemical equation into natural spoken words in the requested language so pronunciation sounds clear and human.
            4. Keep `spokenScript` focused, natural, and concise (~100–190 words) so it plays smoothly in 45–80 seconds.
            """.trimIndent()
        )
    }

    private fun createReasoningConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = lessonSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryReasoningModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = createReasoningConfig(ThinkingLevel.LOW),
            systemInstruction = teacherSystemInstruction
        )
    }

    private val fallbackReasoningModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = createReasoningConfig(ThinkingLevel.MINIMAL),
            systemInstruction = teacherSystemInstruction
        )
    }

    @OptIn(PublicPreviewAPI::class)
    private fun createTtsModel(
        modelName: String,
        voice: TeacherVoice,
        languageMode: LanguageMode
    ): GenerativeModel {
        val speechCfg = if (languageMode.bcp47Code != null) {
            SpeechConfig(
                voice = Voice(voice.voiceId),
                languageCode = languageMode.bcp47Code
            )
        } else {
            SpeechConfig(voice = Voice(voice.voiceId))
        }
        val config = generationConfig {
            responseModalities = listOf(ResponseModality.AUDIO)
            speechConfig = speechCfg
        }
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = config
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateLesson(
        question: String,
        attachedImage: Bitmap?,
        languageMode: LanguageMode,
        customLanguageName: String = "",
        subject: com.example.domain.SubjectTopic = com.example.domain.SubjectTopic.ALL,
        gradeLevel: com.example.domain.GradeLevel = com.example.domain.GradeLevel.SECONDARY,
        onProgressChars: (Int) -> Unit = {}
    ): GeneratedLesson {
        val scaledImage = attachedImage?.let { scaleBitmapIfNeeded(it) }
        val userPromptText = buildString {
            appendLine("Language preference: ${languageMode.directiveWithCustom(customLanguageName)}")
            appendLine("Subject focus: ${subject.label} (${subject.bengaliLabel})")
            appendLine("Student level: ${gradeLevel.label} — ${gradeLevel.promptContext}")
            appendLine()
            if (question.isNotBlank()) {
                appendLine("Student's question:")
                appendLine(question.trim())
            } else {
                appendLine("Student uploaded an image of a problem. Please read it carefully and explain the complete solution step by step.")
            }
        }

        val requestContent = content {
            if (scaledImage != null) {
                image(scaledImage)
            }
            text(userPromptText)
        }

        val jsonString = runWithFallback(
            primary = primaryReasoningModel,
            fallback = fallbackReasoningModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(requestContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onProgressChars(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("The AI teacher returned an empty response.")
        }

        val json = JSONObject(jsonString)
        val title = json.optString("topicTitle", "Lesson Explanation").trim().ifEmpty {
            "Lesson Explanation"
        }
        val markdown = json.getString("markdownAnswer").trim()
        val spoken = json.getString("spokenScript").trim()

        return GeneratedLesson(
            topicTitle = title,
            markdownAnswer = markdown,
            spokenScript = spoken
        )
    }

    @OptIn(PublicPreviewAPI::class)
    suspend fun synthesizeTeacherSpeech(
        messageId: String,
        spokenScript: String,
        voice: TeacherVoice,
        languageMode: LanguageMode,
        customLanguageName: String = ""
    ): File = withContext(Dispatchers.IO) {
        val cleanScript = spokenScript.trim()
        require(cleanScript.isNotEmpty()) { "Nothing to read aloud." }

        val primaryTts = createTtsModel("gemini-3.8-flash-tts", voice, languageMode)
        val fallbackTts = createTtsModel("gemini-3.8-flash-lite-tts", voice, languageMode)

        val styleInstruction = when (languageMode) {
            LanguageMode.BENGALI ->
                "Warm, affectionate, clear Bengali classroom teacher speaking naturally and patiently"
            LanguageMode.ENGLISH ->
                "Warm, encouraging, articulate classroom teacher explaining clearly with gentle pacing"
            LanguageMode.BILINGUAL ->
                "Warm, natural bilingual teacher pronouncing both Bengali and English clearly with gentle classroom pacing"
            LanguageMode.CUSTOM -> {
                val lang = customLanguageName.trim().ifEmpty { "the speaker's language" }
                "Warm, patient, articulate classroom teacher speaking naturally in $lang with clear pronunciation"
            }
        }

        val prompt = content {
            text(
                text = cleanScript,
                speechMetadata = SpeechMetadata(style = styleInstruction)
            )
        }

        val wavBytes = runWithFallback(
            primary = primaryTts,
            fallback = fallbackTts
        ) { model ->
            val response = model.generateContent(prompt)
            val audioParts = response.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.filterIsInstance<InlineDataPart>()
                .orEmpty()

            val firstAudio = audioParts.firstOrNull { it.mimeType.startsWith("audio/") }
                ?: audioParts.firstOrNull()
                ?: throw IllegalStateException("Gemini TTS returned no audio data.")

            firstAudio.inlineData
        }

        val outFile = File(context.cacheDir, "teacher_audio_${messageId}_${voice.voiceId}.wav")
        outFile.writeBytes(wavBytes)
        outFile
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDimension: Int = 1280): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) {
            return bitmap
        }
        val ratio = minOf(maxDimension.toFloat() / width, maxDimension.toFloat() / height)
        val targetW = (width * ratio).toInt().coerceAtLeast(1)
        val targetH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
