package com.example.domain

import android.graphics.Bitmap
import java.io.File
import java.util.UUID

enum class AppUiLanguage(
    val label: String,
    val shortLabel: String
) {
    BENGALI("বাংলা (Bengali UI)", "বাংলা"),
    ENGLISH("English UI", "EN"),
    BILINGUAL("বাংলা + English", "বাংলা+EN")
}

enum class LanguageMode(
    val displayLabel: String,
    val shortLabel: String,
    val bcp47Code: String?,
    val promptDirective: String
) {
    BILINGUAL(
        displayLabel = "Bilingual (বাংলা + English)",
        shortLabel = "বাংলা + EN",
        bcp47Code = null,
        promptDirective = "Explain warmly in natural bilingual Bengali and English (use Bengali for warm conversational classroom teaching, keeping standard scientific/math terms clear in both languages)."
    ),
    BENGALI(
        displayLabel = "বাংলা (Bengali)",
        shortLabel = "বাংলা",
        bcp47Code = "bn-BD",
        promptDirective = "Explain completely and warmly in clear, natural standard Bengali (বাংলা), keeping math and chemical formulas in standard LaTeX/IUPAC symbols."
    ),
    ENGLISH(
        displayLabel = "English",
        shortLabel = "English",
        bcp47Code = "en-US",
        promptDirective = "Explain warmly and clearly in natural, encouraging English suitable for a student."
    ),
    CUSTOM(
        displayLabel = "Custom Language (নিজের ইচ্ছামতো)",
        shortLabel = "Custom",
        bcp47Code = null,
        promptDirective = "Explain warmly and naturally in the requested language."
    );

    fun labelWithCustom(customName: String): String {
        return if (this == CUSTOM && customName.isNotBlank()) customName.trim() else shortLabel
    }

    fun directiveWithCustom(customName: String): String {
        val cleaned = customName.trim()
        return if (this == CUSTOM && cleaned.isNotEmpty()) {
            "Explain completely and warmly in natural, clear $cleaned, keeping all math and chemical formulas in standard LaTeX/IUPAC notation, and write the spokenScript naturally in $cleaned."
        } else {
            promptDirective
        }
    }
}

enum class SubjectTopic(
    val label: String,
    val bengaliLabel: String
) {
    ALL("All Subjects", "সব বিষয়"),
    MATH("Mathematics", "গণিত"),
    CHEMISTRY("Chemistry", "রসায়ন"),
    PHYSICS("Physics", "পদার্থবিজ্ঞান")
}

enum class GradeLevel(
    val label: String,
    val bengaliLabel: String,
    val promptContext: String
) {
    SCHOOL("Class 6–8", "৬ষ্ঠ–৮ম শ্রেণি", "Middle school level: simple intuition, everyday analogies, very gentle steps."),
    SECONDARY("Class 9–10", "৯ম–১০ম শ্রেণি", "Secondary / Madhyamik board exam level: clear formula derivations and neat step-by-step solutions."),
    HIGHER_SECONDARY("Class 11–12", "১১শ–১২শ শ্রেণি", "Higher secondary / HS level: rigorous mathematical & chemical reasoning with exam tips."),
    COLLEGE("College / Prep", "কলেজ / ভর্তি", "Undergraduate / competitive exam level: deep conceptual clarity and exact notation.")
}

enum class TeacherVoice(
    val voiceId: String,
    val displayName: String,
    val toneDescription: String
) {
    SULAFAT("Sulafat", "Sulafat", "Warm & caring teacher"),
    VINDEMIATRIX("Vindemiatrix", "Vindemiatrix", "Gentle & patient mentor"),
    AOEDE("Aoede", "Aoede", "Bright & encouraging"),
    KORE("Kore", "Kore", "Clear & structured"),
    CHARON("Charon", "Charon", "Deep & steady professor")
}

enum class AudioStatus {
    IDLE,
    SYNTHESIZING,
    READY,
    PLAYING,
    PAUSED,
    ERROR
}

data class TutorMessage(
    val id: String = UUID.randomUUID().toString(),
    val questionText: String,
    val attachedImage: Bitmap? = null,
    val subject: SubjectTopic = SubjectTopic.ALL,
    val gradeLevel: GradeLevel = GradeLevel.SECONDARY,
    val languageMode: LanguageMode = LanguageMode.BILINGUAL,
    val customLanguageName: String = "",
    val topicTitle: String = "",
    val markdownAnswer: String = "",
    val spokenScript: String = "",
    val isAnswerStreaming: Boolean = false,
    val answerError: String? = null,
    val audioStatus: AudioStatus = AudioStatus.IDLE,
    val audioFile: File? = null,
    val audioSourceLabel: String = "Gemini Teacher Voice",
    val audioError: String? = null,
    val usingDeviceTtsFallback: Boolean = false
)

data class AudioPlaybackState(
    val activeMessageId: String? = null,
    val isPlaying: Boolean = false,
    val currentPositionMs: Int = 0,
    val durationMs: Int = 0,
    val playbackSpeed: Float = 1.0f
)

data class CuratedPrompt(
    val label: String,
    val subtitle: String,
    val subject: SubjectTopic,
    val promptText: String,
    val suggestedLanguage: LanguageMode
)

val PopularCustomLanguageSuggestions = listOf(
    "हिन्दी (Hindi)",
    "অসমীয়া (Assamese)",
    "اردو (Urdu)",
    "தமிழ் (Tamil)",
    "العربية (Arabic)",
    "Español (Spanish)",
    "Français (French)"
)

val DefaultCuratedPrompts = listOf(
    CuratedPrompt(
        label = "দ্বিঘাত সমীকরণ (Quadratic Formula)",
        subtitle = "Math • ax² + bx + c = 0 ধাপে ধাপে সমাধান",
        subject = SubjectTopic.MATH,
        promptText = "দ্বিঘাত সমীকরণ ax² + bx + c = 0 সমাধানের সূত্রটি ধাপে ধাপে সহজভাবে বোঝাও।",
        suggestedLanguage = LanguageMode.BILINGUAL
    ),
    CuratedPrompt(
        label = "প্রশমন বিক্রিয়া (H₂SO₄ + NaOH)",
        subtitle = "Chemistry • সমতাবিধান ও আয়নিক সমীকরণ",
        subject = SubjectTopic.CHEMISTRY,
        promptText = "সালফিউরিক অ্যাসিড (H₂SO₄) ও সোডিয়াম হাইড্রক্সাইড (NaOH)-এর প্রশমন বিক্রিয়াটি সমতাবিধান করে বোঝাও।",
        suggestedLanguage = LanguageMode.BENGALI
    ),
    CuratedPrompt(
        label = "গতির সমীকরণ (Newton's Equations)",
        subtitle = "Physics • v = u + at ও s = ut + ½at²",
        subject = SubjectTopic.PHYSICS,
        promptText = "গতির সমীকরণ v = u + at এবং s = ut + ½at² সহজ উদাহরণসহ প্রমাণ ও ব্যাখ্যা করো।",
        suggestedLanguage = LanguageMode.BILINGUAL
    ),
    CuratedPrompt(
        label = "Integration by Parts (∫ x·eˣ dx)",
        subtitle = "Calculus • Step-by-step ILATE rule",
        subject = SubjectTopic.MATH,
        promptText = "Explain how to evaluate the integral ∫ x · eˣ dx step by step.",
        suggestedLanguage = LanguageMode.ENGLISH
    ),
    CuratedPrompt(
        label = "Haber Process Equilibrium",
        subtitle = "Chemistry • N₂ + 3H₂ ⇌ 2NH₃ & Le Chatelier",
        subject = SubjectTopic.CHEMISTRY,
        promptText = "Explain the Haber process for ammonia synthesis (N₂ + 3H₂ ⇌ 2NH₃, ΔH = -92 kJ/mol) and Le Chatelier's principle.",
        suggestedLanguage = LanguageMode.BILINGUAL
    ),
    CuratedPrompt(
        label = "ওহমের সূত্র (Ohm's Law & Circuits)",
        subtitle = "Physics • V = IR এবং রোধের শ্রেণি ও সমান্তরাল সমবায়",
        subject = SubjectTopic.PHYSICS,
        promptText = "ওহমের সূত্র (V = IR) এবং শ্রেণি ও সমান্তরাল সমবায়ে তুল্য রোধের সূত্র উদাহরণসহ বোঝাও।",
        suggestedLanguage = LanguageMode.BENGALI
    )
)
