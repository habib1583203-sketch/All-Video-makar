package com.example.data.model

import android.net.Uri

enum class SocialPlatform(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val tagline: String,
    val recommendedAspect: String
) {
    TIKTOK(
        id = "tiktok",
        displayName = "TikTok",
        shortLabel = "TikTok",
        tagline = "Fast hooks, punchy scripts & rhythmic pacing",
        recommendedAspect = "9:16"
    ),
    YOUTUBE(
        id = "youtube",
        displayName = "YouTube",
        shortLabel = "YouTube",
        tagline = "Search-friendly titles, descriptions & Shorts",
        recommendedAspect = "9:16 / 16:9"
    ),
    INSTAGRAM(
        id = "instagram",
        displayName = "Instagram",
        shortLabel = "Instagram",
        tagline = "Reels hooks, aesthetic captions & focused tags",
        recommendedAspect = "9:16 / 4:5"
    ),
    FACEBOOK(
        id = "facebook",
        displayName = "Facebook",
        shortLabel = "Facebook",
        tagline = "Community-friendly stories & clear discussion hooks",
        recommendedAspect = "9:16 / 1:1"
    ),
    WHATSAPP_STATUS(
        id = "whatsapp_status",
        displayName = "WhatsApp Status",
        shortLabel = "Status",
        tagline = "Short, personal updates built for quick taps",
        recommendedAspect = "9:16"
    );

    companion object {
        fun fromId(id: String): SocialPlatform =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: TIKTOK
    }
}

enum class AppLanguage(
    val id: String,
    val displayName: String,
    val nativeLabel: String,
    val isRtl: Boolean
) {
    ENGLISH("english", "English", "English", false),
    URDU("urdu", "Urdu", "اردو", true),
    ROMAN_URDU("roman_urdu", "Roman Urdu", "Roman Urdu", false);

    companion object {
        fun fromId(id: String): AppLanguage =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ENGLISH
    }
}

enum class ThemeMode(val id: String, val label: String) {
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System");

    companion object {
        fun fromId(id: String): ThemeMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DARK
    }
}

enum class AccentColorOption(val id: String, val label: String) {
    ORANGE("orange", "Orange"),
    BLUE("blue", "Blue"),
    GREEN("green", "Green"),
    ROSE("rose", "Rose");

    companion object {
        fun fromId(id: String): AccentColorOption =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ORANGE
    }
}

data class MediaSelection(
    val uri: Uri,
    val displayName: String,
    val isVideo: Boolean,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L
)

enum class VideoNichePreset(
    val id: String,
    val label: String,
    private val englishPrompt: String,
    private val urduPrompt: String,
    private val romanUrduPrompt: String
) {
    TECH(
        id = "tech",
        label = "Tech",
        englishPrompt = "Quick hands-on tech review: show the standout feature in the first 3 seconds, one honest drawback, and who it's actually worth buying for.",
        urduPrompt = "مختصر ٹیک ریویو: پہلے 3 سیکنڈ میں سب سے خاص فیچر دکھائیں، ایک سچی کمی بتائیں، اور واضح کریں کہ یہ کس کے لیے بہترین ہے۔",
        romanUrduPrompt = "Short tech review: pehle 3 seconds mein best feature dikhao, ek honest kami batao, aur yeh kis ke liye worth it hai share karo."
    ),
    LIFESTYLE(
        id = "lifestyle",
        label = "Lifestyle",
        englishPrompt = "A cozy day-in-my-life routine: share a small realistic habit, what actually helps your day feel calmer, and a relatable takeaway.",
        urduPrompt = "روزمرہ زندگی کی سادہ جھلک: ایک چھوٹی سی عملی عادت شیئر کریں جو دن کو بہتر بناتی ہے اور دیکھنے والوں سے سوال پوچھیں۔",
        romanUrduPrompt = "Daily routine vlog: ek chhoti si realistic habit share karo jo din ko behtar banati hai, aur aakhir mein viewers se unki routine poochho."
    ),
    FITNESS(
        id = "fitness",
        label = "Fitness",
        englishPrompt = "Quick beginner-friendly workout tip: highlight one common form mistake, show the clean fix step-by-step, and give simple rep guidance.",
        urduPrompt = "آسان فٹنس ٹپ: ورزش کی ایک عام غلطی دکھائیں، صحیح طریقہ قدم بہ قدم بتائیں، اور سادہ ریپس گائیڈ شیئر کریں۔",
        romanUrduPrompt = "Beginner fitness tip: ek common workout mistake dikhao, uska sahi form step-by-step samjhao, aur simple reps guide do."
    ),
    TRAVEL(
        id = "travel",
        label = "Travel",
        englishPrompt = "Mini travel guide: open with the best view, share timing and budget tips people usually miss, and one honest highlight worth visiting.",
        urduPrompt = "مختصر ٹریول گائیڈ: سب سے خوبصورت منظر سے آغاز کریں، وقت اور بجٹ کی وہ ٹپ بتائیں جو اکثر لوگ بھول جاتے ہیں، اور ایک خاص جگہ تجویز کریں۔",
        romanUrduPrompt = "Mini travel guide: best view se start karo, timing aur budget ka practical tip batao jo log miss kar dete hain, aur ek honest highlight share karo."
    );

    fun promptFor(language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> englishPrompt
        AppLanguage.URDU -> urduPrompt
        AppLanguage.ROMAN_URDU -> romanUrduPrompt
    }

    fun matchesText(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        return trimmed == englishPrompt || trimmed == urduPrompt || trimmed == romanUrduPrompt
    }
}

data class PlatformPostContent(
    val platform: SocialPlatform,
    val hook: String,
    val script: String,
    val titleOrCaption: String,
    val hashtags: List<String>,
    val songMood: String,
    val musicSearchWords: List<String>,
    val hookOptions: List<String> = emptyList(),
    val visualSummary: String = ""
) {
    fun resolvedHookOptions(): List<String> {
        val cleaned = hookOptions.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        return when {
            cleaned.isNotEmpty() -> cleaned
            hook.isNotBlank() -> listOf(hook.trim())
            else -> emptyList()
        }
    }

    fun formatForSharing(): String = buildString {
        if (hook.isNotBlank()) {
            appendLine("Hook: $hook")
            appendLine()
        }
        if (script.isNotBlank()) {
            appendLine("Script:")
            appendLine(script)
            appendLine()
        }
        if (titleOrCaption.isNotBlank()) {
            appendLine(titleOrCaption)
            appendLine()
        }
        if (hashtags.isNotEmpty()) {
            appendLine(hashtags.joinToString(" ") { if (it.startsWith("#")) it else "#$it" })
        }
        if (songMood.isNotBlank() || musicSearchWords.isNotEmpty()) {
            appendLine()
            append("Music mood: $songMood")
            if (musicSearchWords.isNotEmpty()) {
                append(" | Library search: ${musicSearchWords.joinToString(", ")}")
            }
        }
    }.trim()
}

data class GeneratedPostBundle(
    val id: Long = 0L,
    val createdAtMs: Long = System.currentTimeMillis(),
    val primaryPlatform: SocialPlatform,
    val language: AppLanguage,
    val userIdea: String,
    val mediaUriString: String?,
    val mediaDisplayName: String?,
    val isVideo: Boolean,
    val variantNumber: Int = 1,
    val postsByPlatform: Map<SocialPlatform, PlatformPostContent>,
    val rulesCheck: RulesCheckResult? = null,
    val modelUsed: String = ""
) {
    fun formatAllPlatformsForSharing(): String = buildString {
        val ordered = SocialPlatform.entries.mapNotNull { postsByPlatform[it] }
        ordered.forEachIndexed { index, post ->
            if (index > 0) {
                appendLine()
                appendLine("--------------------")
                appendLine()
            }
            appendLine("=== ${post.platform.displayName.uppercase()} ===")
            append(post.formatForSharing())
            appendLine()
        }
    }.trim()
}

enum class RuleStatus(val id: String, val label: String, val summary: String) {
    LOOKS_OK(
        "looks_ok",
        "Looks OK",
        "No obvious policy concerns detected in this estimate."
    ),
    RISKY(
        "risky",
        "Risky",
        "Some details may trigger moderation or reduced reach. Review suggested fixes."
    ),
    DO_NOT_UPLOAD(
        "do_not_upload",
        "Do not upload",
        "Serious potential guideline conflict detected. Edit before publishing."
    );

    companion object {
        fun fromId(id: String): RuleStatus = when (id.lowercase().trim()) {
            "looks_ok", "ok", "safe" -> LOOKS_OK
            "do_not_upload", "danger", "blocked", "reject" -> DO_NOT_UPLOAD
            else -> RISKY
        }
    }
}

data class RuleIssue(
    val id: String,
    val timestamp: String,
    val reason: String,
    val relatedRule: String,
    val suggestedFix: String,
    val severity: String = "medium",
    val isFixed: Boolean = false
)

data class RulesCheckResult(
    val status: RuleStatus,
    val summary: String,
    val issues: List<RuleIssue>,
    val disclaimer: String,
    val checkedAtMs: Long = System.currentTimeMillis()
)

enum class EditableField(val key: String, val label: String) {
    IDEA("idea", "Post Idea"),
    LANGUAGE("language", "Language"),
    HOOK("hook", "Hook"),
    SCRIPT("script", "Script"),
    CAPTION("caption", "Title / Caption"),
    HASHTAGS("hashtags", "Hashtags");

    companion object {
        fun fromKey(key: String): EditableField? =
            entries.firstOrNull { it.key.equals(key.trim(), ignoreCase = true) }
    }
}

data class PendingFieldChange(
    val field: EditableField,
    val newValue: String,
    val reason: String
)

data class ChatMessageItem(
    val id: Long = 0L,
    val threadId: Long,
    val isUser: Boolean,
    val text: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val sharedContextLabel: String? = null,
    val pendingChange: PendingFieldChange? = null,
    val changeApplied: Boolean = false,
    val changeDismissed: Boolean = false
)

data class ChatThreadItem(
    val id: Long,
    val title: String,
    val updatedAtMs: Long
)

data class UpdateInfo(
    val versionName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val htmlUrl: String
)

sealed interface DownloadState {
    data object Idle : DownloadState
    data class Downloading(val progressPercent: Int, val downloadedBytes: Long, val totalBytes: Long) : DownloadState
    data class ReadyToInstall(val filePath: String) : DownloadState
    data class Error(val message: String) : DownloadState
}

sealed interface GenerationState {
    data object Idle : GenerationState
    data class Running(val stepLabel: String, val progress: Float) : GenerationState
    data class Error(val message: String, val isQuotaError: Boolean = false) : GenerationState
}

sealed interface RulesCheckState {
    data object Idle : RulesCheckState
    data object Loading : RulesCheckState
    data class Fixing(val issueId: String?) : RulesCheckState
    data class Error(val message: String, val isQuotaError: Boolean = false) : RulesCheckState
}

data class ScreenContextSnapshot(
    val screenName: String,
    val summary: String
)
