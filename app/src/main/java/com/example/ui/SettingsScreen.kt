package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.CyberTheme

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenWebsite: () -> Unit
) {
    val context = LocalContext.current

    // Persistent section expanded states
    val prefs = remember(context) {
        context.getSharedPreferences("wave_radio_settings_sections", Context.MODE_PRIVATE)
    }

    var accountExpanded by remember { mutableStateOf(prefs.getBoolean("section_account", false)) }
    var healthScannerExpanded by remember { mutableStateOf(prefs.getBoolean("section_health_scanner", true)) }
    var syncHealthExpanded by remember { mutableStateOf(prefs.getBoolean("section_sync_health", true)) }
    var playbackExpanded by remember { mutableStateOf(prefs.getBoolean("section_playback", true)) }
    var appearanceExpanded by remember { mutableStateOf(prefs.getBoolean("section_appearance", true)) }
    var displayExpanded by remember { mutableStateOf(prefs.getBoolean("section_display", false)) }
    var websiteExpanded by remember { mutableStateOf(prefs.getBoolean("section_website", false)) }
    var shareExpanded by remember { mutableStateOf(prefs.getBoolean("section_share", false)) }
    var rateExpanded by remember { mutableStateOf(prefs.getBoolean("section_rate", false)) }
    var aboutExpanded by remember { mutableStateOf(prefs.getBoolean("section_about", false)) }

    fun toggleSection(key: String, current: Boolean, onUpdate: (Boolean) -> Unit) {
        val next = !current
        onUpdate(next)
        prefs.edit().putBoolean(key, next).apply()
    }

    val allExpanded = accountExpanded && healthScannerExpanded && syncHealthExpanded && playbackExpanded && appearanceExpanded &&
            displayExpanded && websiteExpanded && shareExpanded && rateExpanded && aboutExpanded

    fun setAllExpanded(expand: Boolean) {
        accountExpanded = expand
        healthScannerExpanded = expand
        syncHealthExpanded = expand
        playbackExpanded = expand
        appearanceExpanded = expand
        displayExpanded = expand
        websiteExpanded = expand
        shareExpanded = expand
        rateExpanded = expand
        aboutExpanded = expand

        prefs.edit()
            .putBoolean("section_account", expand)
            .putBoolean("section_health_scanner", expand)
            .putBoolean("section_sync_health", expand)
            .putBoolean("section_playback", expand)
            .putBoolean("section_appearance", expand)
            .putBoolean("section_display", expand)
            .putBoolean("section_website", expand)
            .putBoolean("section_share", expand)
            .putBoolean("section_rate", expand)
            .putBoolean("section_about", expand)
            .apply()
    }

    // Audio stream quality
    var audioQuality by remember {
        mutableStateOf(prefs.getString("audio_stream_quality", "HIGH") ?: "HIGH")
    }

    // Preference states from ViewModel
    val glassStyle by viewModel.glassStyle.collectAsState()
    val fontSizeOption by viewModel.fontSizeOption.collectAsState()
    val accentColorId by viewModel.accentColorId.collectAsState()
    val appLanguage by viewModel.appLanguage.collectAsState()
    val websiteOpenMode by viewModel.websiteOpenMode.collectAsState()
    val autoPlayOnLaunch by viewModel.autoPlayOnLaunch.collectAsState()
    val userName by viewModel.userName.collectAsState()
    val userAvatarSeed by viewModel.userAvatarSeed.collectAsState()
    val syncDiagnostics by viewModel.syncDiagnostics.collectAsState()
    val scannerState by viewModel.scannerState.collectAsState()

    // Dynamic accent color respecting user selection
    val accentColor = CyberTheme.getAccentColor(accentColorId)

    // Dialog states
    var showResetDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberTheme.AppBackground)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(top = 8.dp, bottom = 128.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Settings Header with Expand All / Collapse All
            item(key = "header") {
                SettingsHeader(
                    onBack = onBack,
                    onReset = { showResetDialog = true },
                    allExpanded = allExpanded,
                    onToggleAllExpanded = { setAllExpanded(!allExpanded) },
                    accentColor = accentColor
                )
            }

            // 2. Live Configuration Overview Strip
            item(key = "overview_strip") {
                SettingsOverviewStrip(
                    accentColor = accentColor,
                    accentColorId = accentColorId,
                    glassStyle = glassStyle,
                    fontSize = fontSizeOption,
                    language = appLanguage
                )
            }

            // 3. Section: Account & Profile
            item(key = "account_section") {
                SettingsSectionCard(
                    sectionTitle = "Account & Profile",
                    sectionSubtitle = "Your listener identity and avatar",
                    sectionIcon = Icons.Default.Person,
                    accentColor = accentColor,
                    isExpanded = accountExpanded,
                    onToggleExpand = {
                        toggleSection("section_account", accountExpanded) { accountExpanded = it }
                    }
                ) {
                    AccountSettingsGroup(
                        viewModel = viewModel,
                        userName = userName,
                        userAvatarSeed = userAvatarSeed,
                        accentColor = accentColor
                    )
                }
            }

            // 3a. Section: Radio Health Scanner (Silent genuine audio verification & auto-repair)
            item(key = "radio_health_scanner_section") {
                val scannerSub = when {
                    scannerState.isRunning -> "Scanning ${scannerState.overallProgressPercent}% • ${scannerState.activeScans.size} active • ${scannerState.repairedStations} repaired"
                    scannerState.hasResumableQueue -> "Paused (${scannerState.remainingStations} remaining) • ${scannerState.workingStations} working"
                    else -> "${scannerState.workingStations} working • ${scannerState.failedStations} failed • ${scannerState.settings.mode.label}"
                }
                SettingsSectionCard(
                    sectionTitle = "Radio Health Scanner",
                    sectionSubtitle = scannerSub,
                    sectionIcon = Icons.Default.HealthAndSafety,
                    accentColor = accentColor,
                    isExpanded = healthScannerExpanded,
                    onToggleExpand = {
                        toggleSection("section_health_scanner", healthScannerExpanded) { healthScannerExpanded = it }
                    }
                ) {
                    RadioHealthScannerSection(
                        viewModel = viewModel,
                        accentColor = accentColor
                    )
                }
            }

            // 3b. Section: Station Sync & Stream Verification Dashboard
            item(key = "sync_health_section") {
                SettingsSectionCard(
                    sectionTitle = "Station Sync & Health",
                    sectionSubtitle = "${syncDiagnostics.totalUniqueStations} unique • ${syncDiagnostics.verifiedWorkingStations} verified • Live AIR",
                    sectionIcon = Icons.Default.CloudSync,
                    accentColor = accentColor,
                    isExpanded = syncHealthExpanded,
                    onToggleExpand = {
                        toggleSection("section_sync_health", syncHealthExpanded) { syncHealthExpanded = it }
                    }
                ) {
                    StationSyncDashboardCard(
                        viewModel = viewModel,
                        accentColor = accentColor
                    )
                }
            }

            // 4. Section: Playback Settings
            item(key = "playback_section") {
                SettingsSectionCard(
                    sectionTitle = "Playback Settings",
                    sectionSubtitle = "Auto-play on launch and stream quality",
                    sectionIcon = Icons.Default.PlayCircle,
                    accentColor = accentColor,
                    isExpanded = playbackExpanded,
                    onToggleExpand = {
                        toggleSection("section_playback", playbackExpanded) { playbackExpanded = it }
                    }
                ) {
                    PlaybackSettingsGroup(
                        autoPlayEnabled = autoPlayOnLaunch,
                        onToggleAutoPlay = { viewModel.setAutoPlayOnLaunch(it) },
                        currentQuality = audioQuality,
                        onSelectQuality = { q ->
                            audioQuality = q
                            prefs.edit().putString("audio_stream_quality", q).apply()
                            Toast.makeText(context, "Stream quality: $q", Toast.LENGTH_SHORT).show()
                        },
                        accentColor = accentColor
                    )
                }
            }

            // 5. Section: Appearance & Theme
            item(key = "appearance_section") {
                SettingsSectionCard(
                    sectionTitle = "Appearance & Theme",
                    sectionSubtitle = "Make the app look the way you like",
                    sectionIcon = Icons.Default.Palette,
                    accentColor = accentColor,
                    isExpanded = appearanceExpanded,
                    onToggleExpand = {
                        toggleSection("section_appearance", appearanceExpanded) { appearanceExpanded = it }
                    }
                ) {
                    AppearanceSettingsGroup(
                        currentGlassStyle = glassStyle,
                        onSelectGlassStyle = { viewModel.setGlassStyle(it) },
                        currentAccentColorId = accentColorId,
                        onSelectAccentColor = { viewModel.setAccentColor(it) },
                        currentFontSize = fontSizeOption,
                        onSelectFontSize = { viewModel.setFontSizeOption(it) },
                        accentColor = accentColor
                    )
                }
            }

            // 6. Section: Display & Language
            item(key = "display_section") {
                SettingsSectionCard(
                    sectionTitle = "Display & Language",
                    sectionSubtitle = "Interface text scaling and regional language",
                    sectionIcon = Icons.Default.Language,
                    accentColor = accentColor,
                    isExpanded = displayExpanded,
                    onToggleExpand = {
                        toggleSection("section_display", displayExpanded) { displayExpanded = it }
                    }
                ) {
                    DisplayLanguageSettingsGroup(
                        currentLanguage = appLanguage,
                        onSelectLanguage = {
                            viewModel.setAppLanguage(it)
                            Toast.makeText(context, "Language set to $it", Toast.LENGTH_SHORT).show()
                        },
                        currentFontSize = fontSizeOption,
                        onSelectFontSize = { viewModel.setFontSizeOption(it) },
                        accentColor = accentColor
                    )
                }
            }

            // 7. Section: Website & Web Player
            item(key = "website_section") {
                SettingsSectionCard(
                    sectionTitle = "Website & Web Player",
                    sectionSubtitle = "Web radio portal embed and launch options",
                    sectionIcon = Icons.Default.Public,
                    accentColor = accentColor,
                    isExpanded = websiteExpanded,
                    onToggleExpand = {
                        toggleSection("section_website", websiteExpanded) { websiteExpanded = it }
                    }
                ) {
                    WebPortalSettingsGroup(
                        currentMode = websiteOpenMode,
                        onSelectMode = { viewModel.setWebsiteOpenMode(it) },
                        onOpenWebsite = onOpenWebsite,
                        accentColor = accentColor
                    )
                }
            }

            // 8. Section: Share Wave Radio
            item(key = "share_section") {
                SettingsSectionCard(
                    sectionTitle = "Share Wave Radio",
                    sectionSubtitle = "Invite friends to ${syncDiagnostics.totalUniqueStations} live radio stations",
                    sectionIcon = Icons.Default.Share,
                    accentColor = accentColor,
                    isExpanded = shareExpanded,
                    onToggleExpand = {
                        toggleSection("section_share", shareExpanded) { shareExpanded = it }
                    }
                ) {
                    ShareSettingsGroup(
                        context = context,
                        accentColor = accentColor
                    )
                }
            }

            // 9. Section: Rate Wave Radio
            item(key = "rate_section") {
                SettingsSectionCard(
                    sectionTitle = "Rate Wave Radio",
                    sectionSubtitle = "Support the app with a 5-star rating on Google Play",
                    sectionIcon = Icons.Default.Star,
                    accentColor = accentColor,
                    isExpanded = rateExpanded,
                    onToggleExpand = {
                        toggleSection("section_rate", rateExpanded) { rateExpanded = it }
                    }
                ) {
                    RateSettingsGroup(
                        context = context,
                        accentColor = accentColor
                    )
                }
            }

            // 10. Section: About & System
            item(key = "about_section") {
                SettingsSectionCard(
                    sectionTitle = "About & System",
                    sectionSubtitle = "Version 2.0, privacy policy, and system reset",
                    sectionIcon = Icons.Default.Info,
                    accentColor = accentColor,
                    isExpanded = aboutExpanded,
                    onToggleExpand = {
                        toggleSection("section_about", aboutExpanded) { aboutExpanded = it }
                    }
                ) {
                    AboutSettingsGroup(
                        totalStationsCount = syncDiagnostics.totalUniqueStations,
                        onOpenPrivacyPolicy = { showPrivacyDialog = true },
                        onOpenTerms = { showTermsDialog = true },
                        onResetSettings = { showResetDialog = true },
                        accentColor = accentColor
                    )
                }
            }
        }

        // Reset Confirmation Dialog
        if (showResetDialog) {
            AlertDialog(
                onDismissRequest = { showResetDialog = false },
                containerColor = CyberTheme.CardBackground,
                titleContentColor = Color.White,
                textContentColor = CyberTheme.TextMuted,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "Reset all settings?",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                },
                text = {
                    Text(
                        text = "Reset all appearance, playback, web mode, and language preferences to factory defaults?\n\nYour favorites, stations list, and playback history will remain safe.",
                        fontSize = 13.sp,
                        color = Color(0xFFC0C0D4),
                        lineHeight = 19.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.resetSettingsToDefault()
                            showResetDialog = false
                            Toast.makeText(context, "Settings reset to default", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Reset Defaults", fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showResetDialog = false }
                    ) {
                        Text("Cancel", color = CyberTheme.TextMuted)
                    }
                }
            )
        }

        // Privacy Policy Dialog
        if (showPrivacyDialog) {
            InfoPolicyDialog(
                title = "Privacy Policy",
                content = "Wave Radio respects your privacy. We do not sell, track, or monetize personal user data.\n\nAudio streams are connected directly over standard HTTPS/HTTP protocols. Local preferences, station history, and favorites are stored exclusively on your device.\n\nOfficial web portal: https://lalit-op.github.io/harshu/radio/",
                accentColor = accentColor,
                onDismiss = { showPrivacyDialog = false }
            )
        }

        // Terms of Service Dialog
        if (showTermsDialog) {
            InfoPolicyDialog(
                title = "Terms of Service",
                content = "Wave Radio provides audio stream indexing and cyber listening controls for publicly broadcast online radio stations.\n\nAll music, audio streams, logos, and trademarks belong to their respective radio broadcasters.\n\nBy using Wave Radio, you agree to enjoy broadcasts for personal, non-commercial listening.",
                accentColor = accentColor,
                onDismiss = { showTermsDialog = false }
            )
        }
    }
}

/**
 * Top App Bar with back navigation, prominent title, Reset action, and Expand/Collapse All toggle
 */
@Composable
private fun SettingsHeader(
    onBack: () -> Unit,
    onReset: () -> Unit,
    allExpanded: Boolean,
    onToggleAllExpanded: () -> Unit,
    accentColor: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Back button
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x18FFFFFF))
                    .border(1.dp, Color(0x20FFFFFF), RoundedCornerShape(14.dp))
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Expand All / Collapse All Toggle Button
                Surface(
                    onClick = onToggleAllExpanded,
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0x18FFFFFF),
                    border = BorderStroke(1.dp, Color(0x24FFFFFF))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = if (allExpanded) "Collapse All" else "Expand All",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = if (allExpanded) "▲" else "▼",
                            fontSize = 10.sp,
                            color = accentColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Quick Reset Action Button
                Surface(
                    onClick = onReset,
                    shape = RoundedCornerShape(14.dp),
                    color = accentColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Reset Settings",
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Reset",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Settings",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    letterSpacing = (-0.5).sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Tune your Wave Radio experience",
                    fontSize = 13.sp,
                    color = CyberTheme.TextMuted,
                    fontWeight = FontWeight.Medium
                )
            }

            // Cyber Radio v2.0 Pill Badge
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(accentColor.copy(alpha = 0.25f), Color(0x15FFFFFF))
                        )
                    )
                    .border(1.dp, accentColor.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "WAVE v2.0",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

/**
 * Interactive summary strip showing current settings pills
 */
@Composable
private fun SettingsOverviewStrip(
    accentColor: Color,
    accentColorId: String,
    glassStyle: String,
    fontSize: String,
    language: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Color Chip
        OverviewChip(
            label = accentColorId.replaceFirstChar { it.uppercase() },
            leading = {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
        )

        // Glass Style Chip
        OverviewChip(
            label = "${glassStyle.replaceFirstChar { it.uppercase() }} Glass",
            leading = {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(12.dp)
                )
            }
        )

        // Font Size Chip
        OverviewChip(
            label = "$fontSize Text",
            leading = null
        )

        // Language Chip
        OverviewChip(
            label = language,
            leading = {
                Text(
                    text = when {
                        language.startsWith("Es", ignoreCase = true) -> "🇪🇸"
                        language.startsWith("De", ignoreCase = true) -> "🇩🇪"
                        else -> "🇺🇸"
                    },
                    fontSize = 11.sp
                )
            }
        )
    }
}

@Composable
private fun OverviewChip(
    label: String,
    leading: (@Composable () -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0x14FFFFFF),
        border = BorderStroke(1.dp, Color(0x1EFFFFFF))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            leading?.invoke()
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFD0D0E0)
            )
        }
    }
}

/**
 * Modern Glassmorphic Section Container Card with Expand / Collapse Support
 */
@Composable
private fun SettingsSectionCard(
    sectionTitle: String,
    sectionSubtitle: String? = null,
    sectionIcon: ImageVector,
    accentColor: Color,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    content: @Composable () -> Unit
) {
    val rotationAngle by animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = tween(durationMillis = 260),
        label = "expand_icon_rotation"
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = CyberTheme.CardBackground,
        border = BorderStroke(1.dp, if (isExpanded) accentColor.copy(alpha = 0.28f) else Color(0x18FFFFFF)),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (isExpanded) 6.dp else 2.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = if (isExpanded) accentColor.copy(alpha = 0.15f) else Color.Transparent
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Clickable Section Category Header (Full row is interactive with min 48dp touch target)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onToggleExpand() }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(accentColor.copy(alpha = if (isExpanded) 0.18f else 0.10f))
                            .border(
                                1.dp,
                                accentColor.copy(alpha = if (isExpanded) 0.45f else 0.22f),
                                RoundedCornerShape(11.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = sectionIcon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = sectionTitle,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            letterSpacing = 0.4.sp
                        )
                        if (!sectionSubtitle.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = sectionSubtitle,
                                fontSize = 11.sp,
                                color = CyberTheme.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Expand / Collapse indicator icon button on RIGHT (▼ when expanded, ▶ when collapsed)
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (isExpanded) accentColor.copy(alpha = 0.15f) else Color(0x10FFFFFF)
                        )
                        .border(
                            1.dp,
                            if (isExpanded) accentColor.copy(alpha = 0.35f) else Color(0x1CFFFFFF),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = if (isExpanded) "Collapse $sectionTitle" else "Expand $sectionTitle",
                        tint = if (isExpanded) accentColor else Color(0xFFC0C0D4),
                        modifier = Modifier
                            .size(24.dp)
                            .rotate(rotationAngle)
                    )
                }
            }

            // Animated Expandable Content
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(animationSpec = tween(durationMillis = 280)) + fadeIn(animationSpec = tween(durationMillis = 220)),
                exit = shrinkVertically(animationSpec = tween(durationMillis = 280)) + fadeOut(animationSpec = tween(durationMillis = 180))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        color = Color(0x16FFFFFF),
                        thickness = 1.dp,
                        modifier = Modifier.padding(top = 12.dp, bottom = 14.dp)
                    )
                    content()
                }
            }
        }
    }
}

/**
 * Appearance settings group: Glass styles, Accent colors, and Font size
 */
@Composable
private fun AppearanceSettingsGroup(
    currentGlassStyle: String,
    onSelectGlassStyle: (String) -> Unit,
    currentAccentColorId: String,
    onSelectAccentColor: (String) -> Unit,
    currentFontSize: String,
    onSelectFontSize: (String) -> Unit,
    accentColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // A) Aura Glass Styles
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Aura Glass Style",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = currentGlassStyle.replaceFirstChar { it.uppercase() },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor
                )
            }

            val glassOptions = listOf(
                Pair("off", "Off"),
                Pair("classic", "Classic"),
                Pair("frosted", "Frosted"),
                Pair("neon", "Neon"),
                Pair("abyss", "Abyss")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                glassOptions.forEach { (key, label) ->
                    val isSelected = currentGlassStyle.equals(key, ignoreCase = true)
                    val bg = if (isSelected) accentColor.copy(alpha = 0.2f) else Color(0x0CFFFFFF)
                    val border = if (isSelected) accentColor else Color(0x16FFFFFF)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bg)
                            .border(if (isSelected) 1.5.dp else 1.dp, border, RoundedCornerShape(12.dp))
                            .clickable { onSelectGlassStyle(key) }
                            .padding(vertical = 10.dp, horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = accentColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                            }
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else Color(0xFFB0B0C4),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = Color(0x12FFFFFF))

        // B) Theme Accent Color
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Accent Color Palette",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = currentAccentColorId.replaceFirstChar { it.uppercase() },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor
                )
            }

            val accents = listOf(
                Pair("orange", Color(0xFFFF6B00)),
                Pair("cyan", Color(0xFF00E5FF)),
                Pair("purple", Color(0xFFB200FF)),
                Pair("pink", Color(0xFFF91155)),
                Pair("green", Color(0xFF00FF66)),
                Pair("gold", Color(0xFFFFD700))
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x0CFFFFFF))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                accents.forEach { (id, color) ->
                    val isSelected = currentAccentColorId.equals(id, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) Color.White else Color(0x30FFFFFF),
                                shape = CircleShape
                            )
                            .clickable { onSelectAccentColor(id) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = Color.Black,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = Color(0x12FFFFFF))

        // C) App Font Size
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Font Scale",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = when (currentFontSize) {
                        "Small" -> "85%"
                        "Large" -> "118%"
                        else -> "100%"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor
                )
            }

            val fontSizes = listOf("Small", "Medium", "Large")

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x0CFFFFFF))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                fontSizes.forEach { size ->
                    val isSelected = currentFontSize.equals(size, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) accentColor else Color.Transparent)
                            .clickable { onSelectFontSize(size) }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = size,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else CyberTheme.TextMuted
                        )
                    }
                }
            }
        }
    }
}

/**
 * Account & Profile Settings Group
 */
@Composable
private fun AccountSettingsGroup(
    viewModel: MainViewModel,
    userName: String,
    userAvatarSeed: String,
    accentColor: Color
) {
    val context = LocalContext.current
    var isEditingName by remember { mutableStateOf(false) }
    var tempName by remember(userName) { mutableStateOf(userName) }
    val avatarUrl = remember(userAvatarSeed) { getAvatarUrlForSeed(userAvatarSeed, 128) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x0CFFFFFF))
            .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // User Avatar with neon ring
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.2f))
                    .border(2.dp, accentColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = "Avatar",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                if (isEditingName) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = tempName,
                            onValueChange = { tempName = it },
                            singleLine = true,
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accentColor,
                                unfocusedBorderColor = Color(0x30FFFFFF)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                viewModel.updateProfile(tempName.ifBlank { "User" }, userAvatarSeed)
                                isEditingName = false
                                Toast.makeText(context, "Profile updated!", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(Icons.Default.Check, contentDescription = "Save", tint = accentColor)
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (userName.isBlank() || userName == "User") "Wave Radio User" else userName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        IconButton(
                            onClick = { isEditingName = true },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit name",
                                tint = accentColor,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "VIP Listener • Personalized Experience",
                        fontSize = 11.sp,
                        color = accentColor,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        HorizontalDivider(
            color = Color(0x18FFFFFF),
            thickness = 1.dp
        )

        // Firebase Cloud Auth & Firestore Database Sync (only when configured)
        if (viewModel.isFirebaseConfigured) {
            FirebaseAuthCard(
                viewModel = viewModel,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Playback Settings Group with auto-play toggle and audio quality selector
 */
@Composable
private fun PlaybackSettingsGroup(
    autoPlayEnabled: Boolean,
    onToggleAutoPlay: (Boolean) -> Unit,
    currentQuality: String,
    onSelectQuality: (String) -> Unit,
    accentColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Auto-Play on Launch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x0CFFFFFF))
                .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayCircle,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column {
                    Text(
                        text = "Auto-Play on Launch",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Instantly resume your last radio station when opening Wave Radio",
                        fontSize = 11.sp,
                        color = CyberTheme.TextMuted,
                        lineHeight = 15.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Switch(
                checked = autoPlayEnabled,
                onCheckedChange = onToggleAutoPlay,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = accentColor,
                    uncheckedThumbColor = Color(0xFFA0A0B0),
                    uncheckedTrackColor = Color(0x20FFFFFF)
                )
            )
        }

        // Audio Stream Quality
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x0CFFFFFF))
                .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Audio Stream Quality",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = currentQuality.uppercase(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor
                )
            }

            val qualityOptions = listOf(
                Pair("Standard", "128 kbps"),
                Pair("HIGH", "256 kbps"),
                Pair("Ultra", "320 kbps")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x10FFFFFF))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                qualityOptions.forEach { (option, bitrate) ->
                    val isSelected = currentQuality.equals(option, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) accentColor else Color.Transparent)
                            .clickable { onSelectQuality(option) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = option,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else Color(0xFFC0C0D0)
                            )
                            Text(
                                text = bitrate,
                                fontSize = 9.sp,
                                color = if (isSelected) Color.White.copy(alpha = 0.85f) else CyberTheme.TextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Web Radio Portal Settings Group: Choice of open mode & quick web launcher
 */
@Composable
private fun WebPortalSettingsGroup(
    currentMode: WebsiteOpenMode,
    onSelectMode: (WebsiteOpenMode) -> Unit,
    onOpenWebsite: () -> Unit,
    accentColor: Color
) {
    val context = LocalContext.current
    var isCopied by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = "Browse live radio frequencies, view live track metadata, and discover exclusive channels directly from the Wave Radio web portal.",
            fontSize = 12.sp,
            color = Color(0xFFB0B0C4),
            lineHeight = 17.sp
        )

        // URL Copy Box
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x14FFFFFF))
                .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = WAVE_RADIO_WEBSITE_URL,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip = ClipData.newPlainText("Wave Radio Website", WAVE_RADIO_WEBSITE_URL)
                    clipboard.setPrimaryClip(clip)
                    isCopied = true
                    Toast.makeText(context, "Copied URL to clipboard!", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isCopied) accentColor.copy(alpha = 0.3f) else Color(0x18FFFFFF))
            ) {
                Icon(
                    imageVector = if (isCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                    contentDescription = "Copy URL",
                    tint = if (isCopied) accentColor else Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Large Primary Button: Open Wave Radio Website
        Button(
            onClick = onOpenWebsite,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = Color.White
            )
        ) {
            Icon(
                imageVector = Icons.Default.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Open Web Portal",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }

        HorizontalDivider(color = Color(0x12FFFFFF))

        // Open Website Behavior Choices
        Text(
            text = "DEFAULT OPENING MODE",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = CyberTheme.TextMuted,
            letterSpacing = 1.sp
        )

        val modes = listOf(
            Triple(WebsiteOpenMode.CHROME, "In Chrome Browser", "Open directly in Google Chrome browser"),
            Triple(WebsiteOpenMode.OTHER_BROWSER, "Other Browser", "Choose any browser installed on your device"),
            Triple(WebsiteOpenMode.ASK_EVERY_TIME, "Ask Every Time", "Prompt before opening external browser")
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            modes.forEach { (mode, title, desc) ->
                val isSelected = currentMode == mode

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) accentColor.copy(alpha = 0.12f) else Color(0x0CFFFFFF))
                        .border(
                            1.dp,
                            if (isSelected) accentColor else Color(0x12FFFFFF),
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectMode(mode) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = isSelected,
                        onClick = { onSelectMode(mode) },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = accentColor,
                            unselectedColor = CyberTheme.TextMuted
                        )
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = desc,
                            fontSize = 11.sp,
                            color = CyberTheme.TextMuted,
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Display & Language Settings Group
 */
@Composable
private fun DisplayLanguageSettingsGroup(
    currentLanguage: String,
    onSelectLanguage: (String) -> Unit,
    currentFontSize: String,
    onSelectFontSize: (String) -> Unit,
    accentColor: Color
) {
    val languages = listOf(
        Triple("English", "Default • English (US)", "🇺🇸"),
        Triple("Español", "Spanish • Español", "🇪🇸"),
        Triple("Deutsch", "German • Deutsch", "🇩🇪")
    )

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Font Scale / Display Size
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x0CFFFFFF))
                .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Display Font Scale",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = when (currentFontSize) {
                        "Small" -> "85%"
                        "Large" -> "118%"
                        else -> "100%"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor
                )
            }

            val fontSizes = listOf("Small", "Medium", "Large")

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x10FFFFFF))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                fontSizes.forEach { size ->
                    val isSelected = currentFontSize.equals(size, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) accentColor else Color.Transparent)
                            .clickable { onSelectFontSize(size) }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = size,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else CyberTheme.TextMuted
                        )
                    }
                }
            }
        }

        // Language Options
        Text(
            text = "Interface Language",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = CyberTheme.TextMuted,
            letterSpacing = 0.5.sp
        )

        languages.forEach { (name, subtitle, flag) ->
            val isSelected = currentLanguage.startsWith(name, ignoreCase = true)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSelected) accentColor.copy(alpha = 0.14f) else Color(0x0CFFFFFF))
                    .border(
                        1.dp,
                        if (isSelected) accentColor else Color(0x12FFFFFF),
                        RoundedCornerShape(14.dp)
                    )
                    .clickable { onSelectLanguage(name) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(text = flag, fontSize = 22.sp)
                    Column {
                        Text(
                            text = name,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = subtitle,
                            fontSize = 11.sp,
                            color = CyberTheme.TextMuted
                        )
                    }
                }

                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(accentColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Share Wave Radio Settings Group
 */
@Composable
private fun ShareSettingsGroup(
    context: Context,
    accentColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x0CFFFFFF))
            .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Share Wave Radio",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Tell friends about live worldwide cyber radio streaming frequencies",
                fontSize = 11.sp,
                color = CyberTheme.TextMuted,
                lineHeight = 15.sp
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Button(
            onClick = {
                val sendIntent = Intent().apply {
                    action = Intent.ACTION_SEND
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "Listen to live radio stations worldwide on Wave Radio! 📻⚡\n$WAVE_RADIO_WEBSITE_URL"
                    )
                    type = "text/plain"
                }
                val shareIntent = Intent.createChooser(sendIntent, "Share Wave Radio via")
                context.startActivity(shareIntent)
            },
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = Color.White
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Share,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Share", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Rate Wave Radio Settings Group
 */
@Composable
private fun RateSettingsGroup(
    context: Context,
    accentColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x0CFFFFFF))
            .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                repeat(5) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = Color(0xFFFFD700),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Rate on Google Play",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Help us keep Wave Radio ad-free and continuously updated",
                fontSize = 11.sp,
                color = CyberTheme.TextMuted,
                lineHeight = 15.sp
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Button(
            onClick = {
                try {
                    val uri = Uri.parse("market://details?id=${context.packageName}")
                    val goToMarket = Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(goToMarket)
                } catch (e: Exception) {
                    Toast.makeText(context, "Thank you for supporting Wave Radio! ⭐⭐⭐⭐⭐", Toast.LENGTH_LONG).show()
                }
            },
            shape = RoundedCornerShape(10.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFFFD700),
                contentColor = Color.Black
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Text("Rate 5★", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

/**
 * About & System Settings Group
 */
@Composable
private fun AboutSettingsGroup(
    totalStationsCount: Int,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenTerms: () -> Unit,
    onResetSettings: () -> Unit,
    accentColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Wave Radio",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Text(
                    text = "Cyber Audio & Radio Streaming",
                    fontSize = 11.sp,
                    color = CyberTheme.TextMuted
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x14FFFFFF))
                    .border(1.dp, Color(0x20FFFFFF), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "v2.0.0 (Build 2026.9)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }
        }

        HorizontalDivider(color = Color(0x12FFFFFF))

        // Info rows
        AboutRowItem(label = "Playback Engine", value = "Media3 ExoPlayer Adaptive Core")
        AboutRowItem(label = "Curated Broadcasters", value = "$totalStationsCount Unique Live Stations")
        AboutRowItem(label = "Developer & Curator", value = "Wave Radio Team • Lalit OP")
        AboutRowItem(label = "Official Web Hub", value = "https://lalit-op.github.io/harshu/radio/")

        HorizontalDivider(color = Color(0x12FFFFFF))

        // Privacy Policy & Terms Clickable Rows
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x0EFFFFFF))
                    .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(12.dp))
                    .clickable { onOpenPrivacyPolicy() }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Privacy Policy",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFD0D0E4)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x0EFFFFFF))
                    .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(12.dp))
                    .clickable { onOpenTerms() }
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Terms of Service",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFD0D0E4)
                )
            }
        }

        // Restore Defaults Card Action
        Surface(
            onClick = onResetSettings,
            shape = RoundedCornerShape(12.dp),
            color = Color(0x10FF4444),
            border = BorderStroke(1.dp, Color(0x33FF4444)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(vertical = 12.dp, horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = Color(0xFFFF5555),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Restore All Settings to Defaults",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF6666)
                )
            }
        }
    }
}

@Composable
private fun AboutRowItem(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = CyberTheme.TextMuted
        )
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun InfoPolicyDialog(
    title: String,
    content: String,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CyberTheme.CardBackground,
        titleContentColor = Color.White,
        textContentColor = Color(0xFFD0D0E0),
        title = {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = content,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color.White
                )
            ) {
                Text("Close", fontWeight = FontWeight.Bold)
            }
        }
    )
}
