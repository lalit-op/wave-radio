package com.example.ui.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Storage
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

enum class SettingsDestination(
    val title: String,
    val parent: SettingsDestination? = null
) {
    HOME("Settings", null),
    APPEARANCE("Appearance", HOME),
    AUDIO_PLAYBACK("Audio & Playback", HOME),
    NOTIFICATIONS_MEDIA("Notifications & Media", HOME),
    RADIO_MANAGEMENT("Radio Management", HOME),
    TOOL_HEALTH_SCANNER("Radio Health Scanner", RADIO_MANAGEMENT),
    TOOL_LOGO_MANAGER("Station Logo Manager", RADIO_MANAGEMENT),
    TOOL_AKASHVANI_SYNC("Dynamic Akashvani Sync", RADIO_MANAGEMENT),
    ACCOUNT_CLOUD("Account & Cloud", HOME),
    STORAGE_PERFORMANCE("Storage & Performance", HOME),
    ADVANCED_DIAGNOSTICS("Advanced & Diagnostics", HOME),
    ABOUT("About Wave Radio", HOME)
}

data class SettingsCategoryMeta(
    val destination: SettingsDestination,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val badgeColor: Color
)

data class SettingsSearchEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val categoryLabel: String,
    val keywords: List<String>,
    val destination: SettingsDestination
)

/**
 * Pure JVM-testable searchable index covering every individual setting
 * and management tool across all 8 Settings categories.
 */
object SettingsSearchIndex {

    val allEntries: List<SettingsSearchEntry> = listOf(
        // A. Appearance
        SettingsSearchEntry(
            id = "accent_color",
            title = "Accent Color & Neon Theme",
            subtitle = "Choose Wave Orange, Pink, Cyan, Purple, or Emerald glow",
            categoryLabel = "Appearance",
            keywords = listOf("theme", "color", "accent", "neon", "orange", "pink", "cyan", "appearance"),
            destination = SettingsDestination.APPEARANCE
        ),
        SettingsSearchEntry(
            id = "glass_style",
            title = "Glassmorphism Surface Style",
            subtitle = "Switch between Classic, Frost, Obsidian, and Neon Glass",
            categoryLabel = "Appearance",
            keywords = listOf("glass", "style", "surface", "background", "obsidian", "frost", "appearance"),
            destination = SettingsDestination.APPEARANCE
        ),
        SettingsSearchEntry(
            id = "font_scale",
            title = "Typography & Text Size",
            subtitle = "Adjust app font scale (Small, Medium, Large)",
            categoryLabel = "Appearance",
            keywords = listOf("font", "text", "size", "scale", "typography", "accessibility"),
            destination = SettingsDestination.APPEARANCE
        ),
        SettingsSearchEntry(
            id = "compact_cards",
            title = "Compact Station Cards",
            subtitle = "Display denser station list rows to see more channels",
            categoryLabel = "Appearance",
            keywords = listOf("compact", "density", "cards", "list", "rows", "layout"),
            destination = SettingsDestination.APPEARANCE
        ),
        SettingsSearchEntry(
            id = "reduce_animations",
            title = "Reduce Animations",
            subtitle = "Minimize continuous glow and waveform motion",
            categoryLabel = "Appearance",
            keywords = listOf("animation", "motion", "reduce", "battery", "performance", "accessibility"),
            destination = SettingsDestination.APPEARANCE
        ),
        SettingsSearchEntry(
            id = "app_language",
            title = "App Language",
            subtitle = "Select display language preference",
            categoryLabel = "Appearance",
            keywords = listOf("language", "locale", "hindi", "english", "regional"),
            destination = SettingsDestination.APPEARANCE
        ),

        // B. Audio & Playback
        SettingsSearchEntry(
            id = "audio_quality",
            title = "Audio Stream Quality",
            subtitle = "Auto, High, Standard, or Data Saver preference",
            categoryLabel = "Audio & Playback",
            keywords = listOf("quality", "bitrate", "audio", "stream", "high", "data saver"),
            destination = SettingsDestination.AUDIO_PLAYBACK
        ),
        SettingsSearchEntry(
            id = "background_playback",
            title = "Background Playback",
            subtitle = "Keep live radio playing when app is minimized or swiped",
            categoryLabel = "Audio & Playback",
            keywords = listOf("background", "service", "playback", "minimize", "foreground"),
            destination = SettingsDestination.AUDIO_PLAYBACK
        ),
        SettingsSearchEntry(
            id = "auto_reconnect",
            title = "Auto-Reconnect on Failure",
            subtitle = "Automatically recover from transient drops or network loss",
            categoryLabel = "Audio & Playback",
            keywords = listOf("reconnect", "retry", "recovery", "network", "drop", "buffer"),
            destination = SettingsDestination.AUDIO_PLAYBACK
        ),
        SettingsSearchEntry(
            id = "resume_last_station",
            title = "Resume Last Station",
            subtitle = "Keep your last tuned station ready on launch",
            categoryLabel = "Audio & Playback",
            keywords = listOf("resume", "launch", "startup", "last", "autoplay"),
            destination = SettingsDestination.AUDIO_PLAYBACK
        ),
        SettingsSearchEntry(
            id = "auto_skip_failed",
            title = "Auto-Skip Unavailable Stations",
            subtitle = "Optionally jump to next station if current stream fails (Off by default)",
            categoryLabel = "Audio & Playback",
            keywords = listOf("skip", "failed", "broken", "unavailable", "auto"),
            destination = SettingsDestination.AUDIO_PLAYBACK
        ),
        SettingsSearchEntry(
            id = "audio_focus",
            title = "Audio Focus Handling",
            subtitle = "Pause or duck radio during calls and other media apps",
            categoryLabel = "Audio & Playback",
            keywords = listOf("focus", "calls", "duck", "interrupt", "audio"),
            destination = SettingsDestination.AUDIO_PLAYBACK
        ),
        SettingsSearchEntry(
            id = "bluetooth_controls",
            title = "Bluetooth & Headset Controls",
            subtitle = "Control play, pause, and station switching from headsets & car audio",
            categoryLabel = "Audio & Playback",
            keywords = listOf("bluetooth", "headset", "car", "buttons", "media", "remote"),
            destination = SettingsDestination.AUDIO_PLAYBACK
        ),
        SettingsSearchEntry(
            id = "equalizer_sleep",
            title = "Equalizer & Sleep Timer",
            subtitle = "Sound presets and automatic sleep countdown",
            categoryLabel = "Audio & Playback",
            keywords = listOf("equalizer", "eq", "bass", "sleep", "timer", "sound"),
            destination = SettingsDestination.AUDIO_PLAYBACK
        ),

        // C. Notifications & Media Controls
        SettingsSearchEntry(
            id = "persistent_notification",
            title = "Persistent Notification on Failure",
            subtitle = "Keep Android media notification controls alive if a station fails",
            categoryLabel = "Notifications & Media",
            keywords = listOf("notification", "persistent", "disappear", "media", "session", "error", "retry"),
            destination = SettingsDestination.NOTIFICATIONS_MEDIA
        ),
        SettingsSearchEntry(
            id = "notification_artwork",
            title = "Show Station Artwork in Notification",
            subtitle = "Display cached station logo on notification & lock screen",
            categoryLabel = "Notifications & Media",
            keywords = listOf("artwork", "logo", "cover", "notification", "image"),
            destination = SettingsDestination.NOTIFICATIONS_MEDIA
        ),
        SettingsSearchEntry(
            id = "notification_favorite",
            title = "Favourite Action in Notification",
            subtitle = "Include quick Favourite toggle button in media controls",
            categoryLabel = "Notifications & Media",
            keywords = listOf("favorite", "favourite", "heart", "notification", "action", "button"),
            destination = SettingsDestination.NOTIFICATIONS_MEDIA
        ),
        SettingsSearchEntry(
            id = "lock_screen_controls",
            title = "Lock Screen Media Controls",
            subtitle = "Manage playback visibility and controls on lock screen",
            categoryLabel = "Notifications & Media",
            keywords = listOf("lock", "screen", "notification", "system", "channel"),
            destination = SettingsDestination.NOTIFICATIONS_MEDIA
        ),

        // D. Radio Management & Dedicated Tools
        SettingsSearchEntry(
            id = "health_scanner",
            title = "Radio Health Scanner",
            subtitle = "Quick 45s, Standard 60s, and Deep 120s silent stream verification",
            categoryLabel = "Radio Management",
            keywords = listOf("scanner", "health", "verify", "broken", "working", "quick", "deep", "scan"),
            destination = SettingsDestination.TOOL_HEALTH_SCANNER
        ),
        SettingsSearchEntry(
            id = "logo_manager",
            title = "Station Logo Manager",
            subtitle = "Discover, validate, repair, and cache station logos",
            categoryLabel = "Radio Management",
            keywords = listOf("logo", "artwork", "icons", "missing", "repair", "cache", "images"),
            destination = SettingsDestination.TOOL_LOGO_MANAGER
        ),
        SettingsSearchEntry(
            id = "akashvani_sync",
            title = "Dynamic Akashvani Sync",
            subtitle = "Live GitHub AIR station synchronization and stream diagnostics",
            categoryLabel = "Radio Management",
            keywords = listOf("akashvani", "air", "all india radio", "sync", "github", "epg", "hls"),
            destination = SettingsDestination.TOOL_AKASHVANI_SYNC
        ),
        SettingsSearchEntry(
            id = "unavailable_stations",
            title = "Unavailable & Failed Stations",
            subtitle = "Inspect offline stations and retry or scan failed channels",
            categoryLabel = "Radio Management",
            keywords = listOf("unavailable", "offline", "failed", "broken", "stations", "database"),
            destination = SettingsDestination.RADIO_MANAGEMENT
        ),

        // E. Account & Cloud
        SettingsSearchEntry(
            id = "google_signin_cloud",
            title = "Google Sign-In & Cloud Sync",
            subtitle = "Firebase Authentication and Firestore favourites backup",
            categoryLabel = "Account & Cloud",
            keywords = listOf("account", "google", "sign in", "login", "firebase", "firestore", "cloud", "sync", "profile"),
            destination = SettingsDestination.ACCOUNT_CLOUD
        ),

        // F. Storage & Performance
        SettingsSearchEntry(
            id = "cache_storage",
            title = "Cache & Storage Management",
            subtitle = "Inspect disk cache usage and clear temporary or logo cache",
            categoryLabel = "Storage & Performance",
            keywords = listOf("storage", "cache", "clear", "disk", "memory", "wifi", "performance"),
            destination = SettingsDestination.STORAGE_PERFORMANCE
        ),

        // G. Advanced & Diagnostics
        SettingsSearchEntry(
            id = "media_diagnostics",
            title = "Media Session & Playback Diagnostics",
            subtitle = "Inspect live MediaSession state, player reuse, and last stream errors",
            categoryLabel = "Advanced & Diagnostics",
            keywords = listOf("diagnostics", "debug", "media session", "exoplayer", "logs", "error", "advanced"),
            destination = SettingsDestination.ADVANCED_DIAGNOSTICS
        ),
        SettingsSearchEntry(
            id = "reset_settings",
            title = "Reset Settings to Default",
            subtitle = "Restore default theme, playback, and notification preferences",
            categoryLabel = "Advanced & Diagnostics",
            keywords = listOf("reset", "default", "restore", "factory", "advanced"),
            destination = SettingsDestination.ADVANCED_DIAGNOSTICS
        ),

        // H. About Wave Radio
        SettingsSearchEntry(
            id = "about_wave",
            title = "About Wave Radio",
            subtitle = "App version, official website, share, privacy policy, and licenses",
            categoryLabel = "About Wave Radio",
            keywords = listOf("about", "version", "website", "share", "privacy", "license", "open source"),
            destination = SettingsDestination.ABOUT
        )
    )

    fun search(query: String): List<SettingsSearchEntry> {
        val cleaned = query.trim().lowercase()
        if (cleaned.isEmpty()) return emptyList()
        val tokens = cleaned.split(" ").filter { it.isNotBlank() }
        return allEntries.filter { entry ->
            tokens.all { token ->
                entry.title.lowercase().contains(token) ||
                    entry.subtitle.lowercase().contains(token) ||
                    entry.categoryLabel.lowercase().contains(token) ||
                    entry.keywords.any { it.contains(token) }
            }
        }
    }

    val topLevelCategories: List<SettingsCategoryMeta> = listOf(
        SettingsCategoryMeta(
            destination = SettingsDestination.APPEARANCE,
            title = "Appearance",
            subtitle = "Theme accent, glass surface, text size & layout density",
            icon = Icons.Default.Palette,
            badgeColor = Color(0xFFFF7A00)
        ),
        SettingsCategoryMeta(
            destination = SettingsDestination.AUDIO_PLAYBACK,
            title = "Audio & Playback",
            subtitle = "Stream quality, auto-reconnect, background audio & EQ",
            icon = Icons.Default.GraphicEq,
            badgeColor = Color(0xFF00E5FF)
        ),
        SettingsCategoryMeta(
            destination = SettingsDestination.NOTIFICATIONS_MEDIA,
            title = "Notifications & Media",
            subtitle = "Persistent media player, lock screen & notification artwork",
            icon = Icons.Default.NotificationsActive,
            badgeColor = Color(0xFFFF2E93)
        ),
        SettingsCategoryMeta(
            destination = SettingsDestination.RADIO_MANAGEMENT,
            title = "Radio Management",
            subtitle = "Health Scanner, Station Logo Manager & Akashvani Sync",
            icon = Icons.Default.Radio,
            badgeColor = Color(0xFF00E676)
        ),
        SettingsCategoryMeta(
            destination = SettingsDestination.ACCOUNT_CLOUD,
            title = "Account & Cloud",
            subtitle = "Google Sign-In, profile & cloud favourites backup",
            icon = Icons.Default.AccountCircle,
            badgeColor = Color(0xFF9D4EDD)
        ),
        SettingsCategoryMeta(
            destination = SettingsDestination.STORAGE_PERFORMANCE,
            title = "Storage & Performance",
            subtitle = "Image cache, Wi-Fi rules & temporary data cleanup",
            icon = Icons.Default.Storage,
            badgeColor = Color(0xFFFFB700)
        ),
        SettingsCategoryMeta(
            destination = SettingsDestination.ADVANCED_DIAGNOSTICS,
            title = "Advanced & Diagnostics",
            subtitle = "Live MediaSession telemetry, logs & reset preferences",
            icon = Icons.Default.Build,
            badgeColor = Color(0xFF4CC9F0)
        ),
        SettingsCategoryMeta(
            destination = SettingsDestination.ABOUT,
            title = "About Wave Radio",
            subtitle = "Version, website, share, privacy & open-source licenses",
            icon = Icons.Default.Info,
            badgeColor = Color(0xFF8E9AAF)
        )
    )
}
