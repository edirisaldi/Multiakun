package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.AmberBackup
import com.example.ui.theme.CyanAccent
import com.example.ui.theme.EmeraldActive
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.RoseAccent
import com.example.ui.theme.VioletAccent
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AccountCategory(val label: String, val shortLabel: String) {
    SOCIAL("Media Sosial", "Sosmed"),
    AI("Platform AI", "AI");

    companion object {
        fun fromRaw(raw: String?): AccountCategory =
            entries.firstOrNull { it.name == raw } ?: SOCIAL
    }
}

enum class AccountStatus(val label: String, val color: Color) {
    ACTIVE("Aktif", EmeraldActive),
    BACKUP("Cadangan", AmberBackup),
    CHECK("Perlu Cek", Color(0xFFEF4444));

    companion object {
        fun fromRaw(raw: String?): AccountStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

enum class WorkspaceColor(val label: String, val color: Color) {
    INDIGO("Indigo", IndigoPrimary),
    CYAN("Biru Cyan", CyanAccent),
    ROSE("Coral", RoseAccent),
    EMERALD("Zamrud", EmeraldActive),
    AMBER("Amber", AmberBackup),
    VIOLET("Violet", VioletAccent);

    companion object {
        fun fromRaw(raw: String?): WorkspaceColor =
            entries.firstOrNull { it.name == raw } ?: INDIGO
    }
}

enum class WorkspaceFocus(val label: String) {
    ALL("Semua"),
    SOCIAL("Media Sosial"),
    AI("Platform AI");

    companion object {
        fun fromRaw(raw: String?): WorkspaceFocus =
            entries.firstOrNull { it.name == raw } ?: ALL
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Workspace(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val colorKey: String = WorkspaceColor.INDIGO.name,
    val focus: String = WorkspaceFocus.ALL.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val accentColor: WorkspaceColor
        get() = WorkspaceColor.fromRaw(colorKey)

    val focusType: WorkspaceFocus
        get() = WorkspaceFocus.fromRaw(focus)
}

@Keep
@IgnoreExtraProperties
data class ManagedAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val platform: String = "",
    val category: String = AccountCategory.SOCIAL.name,
    val handle: String = "",
    val workspaceId: String? = null,
    val workspaceName: String? = null,
    val loginUrl: String = "",
    val planTier: String = "Gratis",
    val status: String = AccountStatus.ACTIVE.name,
    val pinned: Boolean = false,
    val twoFaEnabled: Boolean = false,
    val notes: String = "",
    val lastOpenedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val categoryType: AccountCategory
        get() = AccountCategory.fromRaw(category)

    val statusType: AccountStatus
        get() = AccountStatus.fromRaw(status)
}

data class PlatformPreset(
    val name: String,
    val shortCode: String,
    val category: AccountCategory,
    val loginUrl: String,
    val accentHex: Color,
    val hintHandle: String,
    val defaultPlans: List<String>,
)

object PlatformCatalog {
    val allPresets: List<PlatformPreset> = listOf(
        // Social Media
        PlatformPreset(
            name = "Instagram",
            shortCode = "IG",
            category = AccountCategory.SOCIAL,
            loginUrl = "https://www.instagram.com/",
            accentHex = Color(0xFFE1306C),
            hintHandle = "@username",
            defaultPlans = listOf("Gratis", "Kreator", "Bisnis", "Meta Verified"),
        ),
        PlatformPreset(
            name = "TikTok",
            shortCode = "TT",
            category = AccountCategory.SOCIAL,
            loginUrl = "https://www.tiktok.com/",
            accentHex = Color(0xFF0F172A),
            hintHandle = "@username",
            defaultPlans = listOf("Gratis", "Kreator", "Bisnis"),
        ),
        PlatformPreset(
            name = "YouTube",
            shortCode = "YT",
            category = AccountCategory.SOCIAL,
            loginUrl = "https://studio.youtube.com/",
            accentHex = Color(0xFFDC2626),
            hintHandle = "@channel / email",
            defaultPlans = listOf("Gratis", "Premium", "Partner"),
        ),
        PlatformPreset(
            name = "X (Twitter)",
            shortCode = "X",
            category = AccountCategory.SOCIAL,
            loginUrl = "https://x.com/",
            accentHex = Color(0xFF1E293B),
            hintHandle = "@handle",
            defaultPlans = listOf("Gratis", "Premium", "Premium+"),
        ),
        PlatformPreset(
            name = "LinkedIn",
            shortCode = "IN",
            category = AccountCategory.SOCIAL,
            loginUrl = "https://www.linkedin.com/",
            accentHex = Color(0xFF0A66C2),
            hintHandle = "email / slug profil",
            defaultPlans = listOf("Gratis", "Premium", "Sales Nav"),
        ),
        PlatformPreset(
            name = "Threads",
            shortCode = "TH",
            category = AccountCategory.SOCIAL,
            loginUrl = "https://www.threads.net/",
            accentHex = Color(0xFF334155),
            hintHandle = "@username",
            defaultPlans = listOf("Gratis", "Meta Verified"),
        ),
        PlatformPreset(
            name = "Facebook",
            shortCode = "FB",
            category = AccountCategory.SOCIAL,
            loginUrl = "https://business.facebook.com/",
            accentHex = Color(0xFF1877F2),
            hintHandle = "email / halaman",
            defaultPlans = listOf("Gratis", "Bisnis", "Meta Verified"),
        ),
        PlatformPreset(
            name = "Telegram",
            shortCode = "TG",
            category = AccountCategory.SOCIAL,
            loginUrl = "https://web.telegram.org/",
            accentHex = Color(0xFF229ED9),
            hintHandle = "@username / no HP",
            defaultPlans = listOf("Gratis", "Premium"),
        ),
        PlatformPreset(
            name = "Reddit",
            shortCode = "RD",
            category = AccountCategory.SOCIAL,
            loginUrl = "https://www.reddit.com/",
            accentHex = Color(0xFFFF4500),
            hintHandle = "u/username",
            defaultPlans = listOf("Gratis", "Premium"),
        ),
        PlatformPreset(
            name = "Pinterest",
            shortCode = "PI",
            category = AccountCategory.SOCIAL,
            loginUrl = "https://www.pinterest.com/",
            accentHex = Color(0xFFE60023),
            hintHandle = "@username",
            defaultPlans = listOf("Gratis", "Bisnis"),
        ),
        // AI Platforms
        PlatformPreset(
            name = "ChatGPT",
            shortCode = "CG",
            category = AccountCategory.AI,
            loginUrl = "https://chatgpt.com/",
            accentHex = Color(0xFF10A37F),
            hintHandle = "email login",
            defaultPlans = listOf("Gratis", "Plus", "Pro", "Team"),
        ),
        PlatformPreset(
            name = "Claude",
            shortCode = "CL",
            category = AccountCategory.AI,
            loginUrl = "https://claude.ai/",
            accentHex = Color(0xFFD97706),
            hintHandle = "email login",
            defaultPlans = listOf("Gratis", "Pro", "Max", "Team"),
        ),
        PlatformPreset(
            name = "Gemini",
            shortCode = "GM",
            category = AccountCategory.AI,
            loginUrl = "https://gemini.google.com/",
            accentHex = Color(0xFF4F46E5),
            hintHandle = "akun@gmail.com",
            defaultPlans = listOf("Gratis", "AI Pro", "AI Ultra", "Workspace"),
        ),
        PlatformPreset(
            name = "Perplexity",
            shortCode = "PX",
            category = AccountCategory.AI,
            loginUrl = "https://www.perplexity.ai/",
            accentHex = Color(0xFF0891B2),
            hintHandle = "email login",
            defaultPlans = listOf("Gratis", "Pro", "Max"),
        ),
        PlatformPreset(
            name = "Midjourney",
            shortCode = "MJ",
            category = AccountCategory.AI,
            loginUrl = "https://www.midjourney.com/",
            accentHex = Color(0xFF475569),
            hintHandle = "email / Discord",
            defaultPlans = listOf("Basic", "Standard", "Pro", "Mega"),
        ),
        PlatformPreset(
            name = "DeepSeek",
            shortCode = "DS",
            category = AccountCategory.AI,
            loginUrl = "https://chat.deepseek.com/",
            accentHex = Color(0xFF2563EB),
            hintHandle = "email login",
            defaultPlans = listOf("Gratis", "API"),
        ),
        PlatformPreset(
            name = "Grok",
            shortCode = "GK",
            category = AccountCategory.AI,
            loginUrl = "https://grok.com/",
            accentHex = Color(0xFF0F172A),
            hintHandle = "@handle / email",
            defaultPlans = listOf("Gratis", "SuperGrok", "X Premium"),
        ),
        PlatformPreset(
            name = "GitHub Copilot",
            shortCode = "GH",
            category = AccountCategory.AI,
            loginUrl = "https://github.com/features/copilot",
            accentHex = Color(0xFF7C3AED),
            hintHandle = "username GitHub",
            defaultPlans = listOf("Gratis", "Pro", "Pro+", "Business"),
        ),
        PlatformPreset(
            name = "Suno",
            shortCode = "SN",
            category = AccountCategory.AI,
            loginUrl = "https://suno.com/",
            accentHex = Color(0xFFEA580C),
            hintHandle = "email login",
            defaultPlans = listOf("Gratis", "Pro", "Premier"),
        ),
        PlatformPreset(
            name = "Notion AI",
            shortCode = "NT",
            category = AccountCategory.AI,
            loginUrl = "https://www.notion.so/",
            accentHex = Color(0xFF334155),
            hintHandle = "email workspace",
            defaultPlans = listOf("Gratis", "Plus", "Business"),
        ),
        PlatformPreset(
            name = "Muse AI",
            shortCode = "MS",
            category = AccountCategory.AI,
            loginUrl = "https://muse.ai/",
            accentHex = Color(0xFF9333EA),
            hintHandle = "email / akun Meta",
            defaultPlans = listOf("Gratis", "Plus", "Pro", "Team"),
        ),
    )

    fun findPreset(platformName: String): PlatformPreset? =
        allPresets.firstOrNull { it.name.equals(platformName.trim(), ignoreCase = true) }

    fun badgeColorFor(platformName: String, category: AccountCategory): Color {
        findPreset(platformName)?.let { return it.accentHex }
        return if (category == AccountCategory.AI) CyanAccent else RoseAccent
    }

    fun shortCodeFor(platformName: String): String {
        findPreset(platformName)?.let { return it.shortCode }
        val clean = platformName.trim().filter { it.isLetterOrDigit() }
        return when {
            clean.length >= 2 -> clean.take(2).uppercase()
            clean.isNotEmpty() -> clean.uppercase()
            else -> "AK"
        }
    }
}
