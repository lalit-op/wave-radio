package com.example.ui.mobile

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.ui.theme.Typography

/**
 * Responsive breakpoint separating the Next-Generation Mobile UI (<= 767dp)
 * from the preserved Desktop / Tablet interface (>= 768dp).
 */
object MobileLayoutBreakpoints {
    const val MOBILE_MAX_WIDTH_DP = 767
    const val DESKTOP_MIN_WIDTH_DP = 768

    fun isMobileWidth(widthDp: Int): Boolean = widthDp <= MOBILE_MAX_WIDTH_DP
}

/**
 * User-selectable theme mode for the Mobile UI.
 * Respects existing preferences without forcing a single mode.
 */
enum class AppThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System");

    companion object {
        fun fromWire(value: String?): AppThemeMode {
            return entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: SYSTEM
        }
    }
}

/**
 * Exact time-of-day periods for the Dynamic Wave Atmosphere Welcome Panel:
 * - 5 AM – 12 PM (hours 5..11): Morning — Golden Dawn
 * - 12 PM – 5 PM (hours 12..16): Afternoon — Azure Sky
 * - 5 PM – 9 PM (hours 17..20): Evening — Crimson Horizon
 * - 9 PM – 5 AM (hours 21..23, 0..4): Night — Cosmic Aurora
 */
enum class MobileBannerTimePeriod {
    MORNING,
    AFTERNOON,
    EVENING,
    NIGHT;

    companion object {
        fun fromHour(hourOfDay24: Int): MobileBannerTimePeriod {
            val normalized = ((hourOfDay24 % 24) + 24) % 24
            return when (normalized) {
                in 5..11 -> MORNING
                in 12..16 -> AFTERNOON
                in 17..20 -> EVENING
                else -> NIGHT
            }
        }
    }
}

/**
 * Pure formatting helpers for personalized greeting and circular profile avatar initials.
 */
object MobileGreetingFormatter {
    private val GENERIC_PLACEHOLDERS = setOf(
        "",
        "user",
        "wave radio user",
        "listener",
        "guest"
    )

    /**
     * Produces "Welcome back, Harshit" when a real user name exists,
     * or "Welcome back!" when no name is set.
     */
    fun formatWelcomeHeadline(rawName: String?): String {
        val cleaned = rawName?.trim().orEmpty()
        if (cleaned.lowercase() in GENERIC_PLACEHOLDERS) {
            return "Welcome back!"
        }
        val firstName = cleaned.split(Regex("\\s+")).firstOrNull()?.take(18).orEmpty()
        return if (firstName.isBlank()) "Welcome back!" else "Welcome back, $firstName"
    }

    /**
     * Extracts 1-2 clean uppercase initials for the circular profile icon fallback.
     */
    fun extractInitials(rawName: String?): String {
        val cleaned = rawName?.trim().orEmpty()
        if (cleaned.lowercase() in GENERIC_PLACEHOLDERS) return "WR"
        val words = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            words.size >= 2 -> "${words[0].first()}${words[1].first()}".uppercase()
            words.size == 1 && words[0].length >= 2 -> words[0].take(2).uppercase()
            words.size == 1 -> words[0].first().uppercase()
            else -> "WR"
        }
    }
}

/**
 * Minimalist Gen Z Mobile Color Palette (Light & Dark).
 * Follows exact design tokens: warm white backgrounds, soft lavender accents,
 * subtle borders, high-contrast typography, and clean surface hierarchy.
 */
@Immutable
data class MobileWavePalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val primaryAccent: Color,
    val onAccent: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val selectedBackground: Color,
    val divider: Color,
    val hairlineBorder: Color,
    val navBarSurface: Color,
    val errorText: Color,
    val errorContainer: Color,
    val liveGreen: Color
)

object MobileWavePalettes {
    val LightDefault = MobileWavePalette(
        isDark = false,
        background = Color(0xFFF8F7FB),
        surface = Color(0xFFFFFFFF),
        surfaceSubtle = Color(0xFFF2F0F7),
        primaryAccent = Color(0xFF7C3AED),
        onAccent = Color(0xFFFFFFFF),
        primaryText = Color(0xFF171717),
        secondaryText = Color(0xFF71717A),
        selectedBackground = Color(0xFFEDE5FA),
        divider = Color(0xFFEBE8F2),
        hairlineBorder = Color(0x14171717),
        navBarSurface = Color(0xFAFFFFFF),
        errorText = Color(0xFFDC2626),
        errorContainer = Color(0xFFFEE2E2),
        liveGreen = Color(0xFF16A34A)
    )

    val DarkDefault = MobileWavePalette(
        isDark = true,
        background = Color(0xFF101014),
        surface = Color(0xFF1A1A21),
        surfaceSubtle = Color(0xFF23232D),
        primaryAccent = Color(0xFFA78BFA),
        onAccent = Color(0xFF120D1D),
        primaryText = Color(0xFFF5F5F7),
        secondaryText = Color(0xFFA1A1AA),
        selectedBackground = Color(0xFF2D2340),
        divider = Color(0xFF282834),
        hairlineBorder = Color(0x18FFFFFF),
        navBarSurface = Color(0xF616161D),
        errorText = Color(0xFFFCA5A5),
        errorContainer = Color(0xFF3B1920),
        liveGreen = Color(0xFF4ADE80)
    )

    /**
     * Resolves a harmonious mobile accent while keeping soft lavender (#7C3AED / #A78BFA)
     * as the clean default identity.
     */
    fun resolvePalette(isDark: Boolean, accentColorId: String): MobileWavePalette {
        val base = if (isDark) DarkDefault else LightDefault
        val normalized = accentColorId.trim().lowercase()
        val (accent, selectedBg) = when (normalized) {
            "lavender", "purple", "" -> {
                if (isDark) Color(0xFFA78BFA) to Color(0xFF2D2340)
                else Color(0xFF7C3AED) to Color(0xFFEDE5FA)
            }
            "coral", "orange" -> if (isDark) Color(0xFFFB923C) to Color(0xFF332118) else Color(0xFFEA580C) to Color(0xFFFFEDD5)
            "pink" -> if (isDark) Color(0xFFF472B6) to Color(0xFF351D2C) else Color(0xFFDB2777) to Color(0xFFFCE7F3)
            "cyan" -> if (isDark) Color(0xFF38BDF8) to Color(0xFF172B3A) else Color(0xFF0284C7) to Color(0xFFE0F2FE)
            "green" -> if (isDark) Color(0xFF34D399) to Color(0xFF152E27) else Color(0xFF059669) to Color(0xFFD1FAE5)
            "gold" -> if (isDark) Color(0xFFFBBF24) to Color(0xFF332A16) else Color(0xFFD97706) to Color(0xFFFEF3C7)
            else -> if (isDark) Color(0xFFA78BFA) to Color(0xFF2D2340) else Color(0xFF7C3AED) to Color(0xFFEDE5FA)
        }
        return base.copy(
            primaryAccent = accent,
            selectedBackground = selectedBg,
            onAccent = if (isDark) Color(0xFF111116) else Color(0xFFFFFFFF)
        )
    }

    val mobileAccentSwatches: List<Triple<String, String, Color>> = listOf(
        Triple("lavender", "Lavender", Color(0xFF7C3AED)),
        Triple("pink", "Rose", Color(0xFFDB2777)),
        Triple("cyan", "Sky", Color(0xFF0284C7)),
        Triple("green", "Mint", Color(0xFF059669)),
        Triple("coral", "Sunset", Color(0xFFEA580C)),
        Triple("gold", "Amber", Color(0xFFD97706))
    )
}

val LocalMobilePalette = staticCompositionLocalOf { MobileWavePalettes.LightDefault }

@Composable
fun MobileWaveTheme(
    themeMode: AppThemeMode,
    accentColorId: String,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> systemDark
    }
    val palette = MobileWavePalettes.resolvePalette(useDark, accentColorId)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    val m3Scheme = if (useDark) {
        darkColorScheme(
            primary = palette.primaryAccent,
            onPrimary = palette.onAccent,
            background = palette.background,
            onBackground = palette.primaryText,
            surface = palette.surface,
            onSurface = palette.primaryText,
            surfaceVariant = palette.surfaceSubtle,
            onSurfaceVariant = palette.secondaryText,
            outline = palette.divider
        )
    } else {
        lightColorScheme(
            primary = palette.primaryAccent,
            onPrimary = palette.onAccent,
            background = palette.background,
            onBackground = palette.primaryText,
            surface = palette.surface,
            onSurface = palette.primaryText,
            surfaceVariant = palette.surfaceSubtle,
            onSurfaceVariant = palette.secondaryText,
            outline = palette.divider
        )
    }

    CompositionLocalProvider(LocalMobilePalette provides palette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = Typography,
            content = content
        )
    }
}
