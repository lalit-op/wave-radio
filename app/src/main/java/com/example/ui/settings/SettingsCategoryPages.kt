package com.example.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StreamStatus
import com.example.scanner.ScanTarget
import com.example.ui.FirebaseAuthCard
import com.example.ui.MainViewModel
import com.example.ui.RadioHealthScannerSection
import com.example.ui.StationLogoManagerSection
import com.example.ui.StationSyncDashboardCard
import com.example.ui.WebsiteOpenMode
import com.example.ui.theme.CyberTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsSubpageScaffold(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberTheme.AppBackground)
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color(0x1AFFFFFF))
                    .testTag("settings_subpage_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    color = CyberTheme.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CyberTheme.CardBackground)
            .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!title.isNullOrBlank()) {
            Text(
                text = title.uppercase(),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.9.sp,
                color = CyberTheme.TextMuted
            )
        }
        content()
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    testTagName: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTagName != null) Modifier.testTag(testTagName) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                color = CyberTheme.TextMuted,
                lineHeight = 15.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = Color(0xFF9EA5B8),
                uncheckedTrackColor = Color(0xFF23273A)
            )
        )
    }
}

@Composable
private fun SettingsChoiceChips(
    options: List<Pair<String, String>>,
    selectedKey: String,
    accentColor: Color,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (key, label) ->
            val selected = key == selectedKey
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) accentColor.copy(alpha = 0.22f) else Color(0x14FFFFFF))
                    .border(1.dp, if (selected) accentColor else Color(0x1AFFFFFF), RoundedCornerShape(12.dp))
                    .clickable { onSelect(key) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) accentColor else Color.White
                )
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    testTagName: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x12FFFFFF))
            .border(0.8.dp, Color(0x18FFFFFF), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .then(if (testTagName != null) Modifier.testTag(testTagName) else Modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(iconTint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = title, tint = iconTint, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                color = CyberTheme.TextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = CyberTheme.TextMuted
        )
    }
}

// ============================================================
// A. APPEARANCE PAGE
// ============================================================
@Composable
fun AppearanceSettingsPage(
    viewModel: MainViewModel,
    accentColor: Color,
    onBack: () -> Unit
) {
    val accentId by viewModel.accentColorId.collectAsState()
    val glassStyle by viewModel.glassStyle.collectAsState()
    val fontSizeOption by viewModel.fontSizeOption.collectAsState()
    val appLanguage by viewModel.appLanguage.collectAsState()
    val prefs by viewModel.playbackPreferences.collectAsState()

    SettingsSubpageScaffold(
        title = "Appearance",
        subtitle = "Neon theme accent, glass surface, typography & layout",
        onBack = onBack
    ) {
        SettingsGroupCard(title = "Accent Color") {
            val accents = listOf(
                Triple("orange", "Wave Orange", CyberTheme.WaveOrange),
                Triple("pink", "Neon Pink", CyberTheme.WavePink),
                Triple("cyan", "Electric Cyan", CyberTheme.WaveBlue),
                Triple("purple", "Cyber Purple", CyberTheme.WavePurple),
                Triple("green", "Emerald Pulse", Color(0xFF00E676))
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                accents.forEach { (id, label, color) ->
                    val selected = accentId == id
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) color.copy(alpha = 0.18f) else Color(0x10FFFFFF))
                            .border(1.2.dp, if (selected) color else Color(0x18FFFFFF), RoundedCornerShape(14.dp))
                            .clickable { viewModel.setAccentColor(id) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(color),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(text = label, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    }
                }
            }
        }

        SettingsGroupCard(title = "Glassmorphism Surface") {
            SettingsChoiceChips(
                options = listOf(
                    "classic" to "Classic Dark",
                    "frost" to "Frosted Glass",
                    "obsidian" to "Obsidian",
                    "neon" to "Neon Rim"
                ),
                selectedKey = glassStyle,
                accentColor = accentColor,
                onSelect = { viewModel.setGlassStyle(it) }
            )
        }

        SettingsGroupCard(title = "Typography & Display Density") {
            Text(text = "Text Size", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            SettingsChoiceChips(
                options = listOf("Small" to "Small", "Medium" to "Medium (Default)", "Large" to "Large"),
                selectedKey = fontSizeOption,
                accentColor = accentColor,
                onSelect = { viewModel.setFontSizeOption(it) }
            )
            HorizontalDivider(color = Color(0x14FFFFFF))
            SettingsToggleRow(
                title = "Compact Station Cards",
                subtitle = "Use tighter row spacing to show more channels on screen",
                checked = prefs.compactStationCards,
                accentColor = accentColor,
                testTagName = "toggle_compact_cards",
                onCheckedChange = { viewModel.setCompactStationCards(it) }
            )
            HorizontalDivider(color = Color(0x14FFFFFF))
            SettingsToggleRow(
                title = "Reduce Animations",
                subtitle = "Minimize continuous glow, gradient, and waveform animations",
                checked = prefs.reduceAnimations,
                accentColor = accentColor,
                testTagName = "toggle_reduce_animations",
                onCheckedChange = { viewModel.setReduceAnimations(it) }
            )
        }

        SettingsGroupCard(title = "Language Preference") {
            SettingsChoiceChips(
                options = listOf("English" to "English", "Hindi" to "हिन्दी (Hindi)", "Tamil" to "தமிழ்", "Telugu" to "తెలుగు", "Bengali" to "বাংলা"),
                selectedKey = appLanguage,
                accentColor = accentColor,
                onSelect = { viewModel.setAppLanguage(it) }
            )
        }
    }
}

// ============================================================
// B. AUDIO & PLAYBACK PAGE
// ============================================================
@Composable
fun AudioPlaybackSettingsPage(
    viewModel: MainViewModel,
    accentColor: Color,
    onBack: () -> Unit
) {
    val prefs by viewModel.playbackPreferences.collectAsState()
    val eqEnabled by viewModel.eqEnabled.collectAsState()
    val eqPreset by viewModel.eqPreset.collectAsState()
    val sleepMins by viewModel.sleepTimerRemaining.collectAsState()

    SettingsSubpageScaffold(
        title = "Audio & Playback",
        subtitle = "Streaming resilience, background audio & sound preferences",
        onBack = onBack
    ) {
        SettingsGroupCard(title = "Stream Quality Preference") {
            SettingsChoiceChips(
                options = listOf(
                    "AUTO" to "Auto",
                    "HIGH" to "High",
                    "STANDARD" to "Standard",
                    "DATA_SAVER" to "Data Saver"
                ),
                selectedKey = prefs.audioQuality,
                accentColor = accentColor,
                onSelect = { viewModel.setAudioQuality(it) }
            )
        }

        SettingsGroupCard(title = "Playback & Recovery Behavior") {
            SettingsToggleRow(
                title = "Background Playback",
                subtitle = "Keep live radio playing when app is minimized or swiped from recents",
                checked = prefs.backgroundPlaybackEnabled,
                accentColor = accentColor,
                testTagName = "toggle_background_playback",
                onCheckedChange = { viewModel.setBackgroundPlayback(it) }
            )
            HorizontalDivider(color = Color(0x14FFFFFF))
            SettingsToggleRow(
                title = "Auto-Reconnect on Failure",
                subtitle = "Retry transient drops with exponential backoff & recover when internet returns",
                checked = prefs.autoReconnectEnabled,
                accentColor = accentColor,
                testTagName = "toggle_auto_reconnect",
                onCheckedChange = { viewModel.setAutoReconnect(it) }
            )
            HorizontalDivider(color = Color(0x14FFFFFF))
            SettingsToggleRow(
                title = "Auto-Skip Unavailable Stations",
                subtitle = "Automatically skip to the next channel if a stream fails (Off by default)",
                checked = prefs.autoSkipFailedStation,
                accentColor = accentColor,
                testTagName = "toggle_auto_skip_failed",
                onCheckedChange = { viewModel.setAutoSkipFailedStation(it) }
            )
        }

        SettingsGroupCard(title = "Audio Focus & External Controls") {
            SettingsToggleRow(
                title = "Audio Focus Handling",
                subtitle = "Pause or lower volume during phone calls and navigation prompts",
                checked = prefs.audioFocusEnabled,
                accentColor = accentColor,
                onCheckedChange = { viewModel.setAudioFocusEnabled(it) }
            )
            HorizontalDivider(color = Color(0x14FFFFFF))
            SettingsToggleRow(
                title = "Bluetooth & Headset Controls",
                subtitle = "Respond to Play/Pause/Next/Previous from Bluetooth devices & car systems",
                checked = prefs.bluetoothControlsEnabled,
                accentColor = accentColor,
                onCheckedChange = { viewModel.setBluetoothControlsEnabled(it) }
            )
        }

        SettingsGroupCard(title = "Equalizer & Sleep Timer") {
            SettingsToggleRow(
                title = "Audio Equalizer",
                subtitle = "Active preset: $eqPreset",
                checked = eqEnabled,
                accentColor = accentColor,
                onCheckedChange = { viewModel.toggleEqEnabled() }
            )
            if (eqEnabled) {
                SettingsChoiceChips(
                    options = listOf("Flat", "Pop", "Rock", "Jazz", "Classical", "Bass Boost", "Vocal").map { it to it },
                    selectedKey = eqPreset,
                    accentColor = accentColor,
                    onSelect = { viewModel.setEqPreset(it) }
                )
            }
            HorizontalDivider(color = Color(0x14FFFFFF))
            Text(
                text = if (sleepMins > 0) "Sleep Timer: $sleepMins min remaining" else "Sleep Timer: Off",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White
            )
            SettingsChoiceChips(
                options = listOf("0" to "Off", "15" to "15m", "30" to "30m", "45" to "45m", "60" to "60m"),
                selectedKey = sleepMins.toString(),
                accentColor = accentColor,
                onSelect = { viewModel.setSleepTimer(it.toIntOrNull() ?: 0) }
            )
        }
    }
}

// ============================================================
// C. NOTIFICATIONS & MEDIA CONTROLS PAGE
// ============================================================
@Composable
fun NotificationsMediaSettingsPage(
    viewModel: MainViewModel,
    accentColor: Color,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.playbackPreferences.collectAsState()

    SettingsSubpageScaffold(
        title = "Notifications & Media",
        subtitle = "Android Media3 notification, artwork & lock screen controls",
        onBack = onBack
    ) {
        SettingsGroupCard(title = "Persistent Media Session") {
            SettingsToggleRow(
                title = "Keep Media Notification on Stream Failure",
                subtitle = "Preserve Previous, Retry, Next & Favourite controls when a station fails to load",
                checked = prefs.persistentSessionOnFailure,
                accentColor = accentColor,
                testTagName = "toggle_persistent_session",
                onCheckedChange = { viewModel.setPersistentSessionOnFailure(it) }
            )
            HorizontalDivider(color = Color(0x14FFFFFF))
            SettingsToggleRow(
                title = "Show Station Artwork",
                subtitle = "Display cached station logo on notification & lock screen",
                checked = prefs.showNotificationArtwork,
                accentColor = accentColor,
                testTagName = "toggle_notification_artwork",
                onCheckedChange = { viewModel.setShowNotificationArtwork(it) }
            )
            HorizontalDivider(color = Color(0x14FFFFFF))
            SettingsToggleRow(
                title = "Show Favourite Button",
                subtitle = "Quick-toggle Favourite directly inside the Android media player",
                checked = prefs.showFavoriteInNotification,
                accentColor = accentColor,
                testTagName = "toggle_notification_favorite",
                onCheckedChange = { viewModel.setShowFavoriteInNotification(it) }
            )
            HorizontalDivider(color = Color(0x14FFFFFF))
            SettingsToggleRow(
                title = "Lock Screen Controls",
                subtitle = "Show Wave Radio transport controls on device lock screen",
                checked = prefs.lockScreenControlsEnabled,
                accentColor = accentColor,
                onCheckedChange = { viewModel.setLockScreenControlsEnabled(it) }
            )
        }

        SettingsGroupCard(title = "Android System Notification Channel") {
            SettingsActionRow(
                icon = Icons.Default.Notifications,
                iconTint = CyberTheme.WavePink,
                title = "Open System Notification Settings",
                subtitle = "Configure Android lock-screen visibility, badge, and channel priority",
                onClick = {
                    try {
                        val intent = Intent().apply {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                action = Settings.ACTION_APP_NOTIFICATION_SETTINGS
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            } else {
                                action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                                data = android.net.Uri.parse("package:${context.packageName}")
                            }
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    } catch (_: Exception) {
                        Toast.makeText(context, "Unable to open system notification settings", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
    }
}

// ============================================================
// D. RADIO MANAGEMENT HUB + DEDICATED FULL-SCREEN TOOLS
// ============================================================
@Composable
fun RadioManagementSettingsPage(
    viewModel: MainViewModel,
    accentColor: Color,
    onBack: () -> Unit,
    onNavigate: (SettingsDestination) -> Unit
) {
    val stations by viewModel.stations.collectAsState()
    val syncDiag by viewModel.syncDiagnostics.collectAsState()
    val scannerState by viewModel.scannerState.collectAsState()
    val logoState by viewModel.logoManagerState.collectAsState()

    val unavailableStations = remember(stations) {
        stations.filter {
            it.status == StreamStatus.TEMPORARILY_UNAVAILABLE ||
                it.status == StreamStatus.PLAYBACK_FAILED ||
                it.status == StreamStatus.UNSUPPORTED
        }
    }

    SettingsSubpageScaffold(
        title = "Radio Management",
        subtitle = "Health scanner, logo discovery, Akashvani sync & stream status",
        onBack = onBack
    ) {
        SettingsGroupCard(title = "Dedicated Management Tools") {
            SettingsActionRow(
                icon = Icons.Default.HealthAndSafety,
                iconTint = Color(0xFF00E676),
                title = "Radio Health Scanner",
                subtitle = if (scannerState.isRunning) {
                    "Scanning: ${scannerState.stationsScanned}/${scannerState.totalQueued} • ${scannerState.workingStations} working"
                } else {
                    "Quick 45s, Standard 60s & Deep 120s silent stream verification"
                },
                testTagName = "open_tool_health_scanner",
                onClick = { onNavigate(SettingsDestination.TOOL_HEALTH_SCANNER) }
            )
            SettingsActionRow(
                icon = Icons.Default.PhotoLibrary,
                iconTint = CyberTheme.WaveOrange,
                title = "Station Logo Manager",
                subtitle = "${logoState.correctCount} valid • ${logoState.missingCount} missing • ${logoState.brokenOrMismatchedCount} broken",
                testTagName = "open_tool_logo_manager",
                onClick = { onNavigate(SettingsDestination.TOOL_LOGO_MANAGER) }
            )
            SettingsActionRow(
                icon = Icons.Default.Sync,
                iconTint = Color(0xFF00E5FF),
                title = "Dynamic Akashvani Sync",
                subtitle = "${syncDiag.dynamicAirStations} AIR stations • Live GitHub feed & playback diagnostics",
                testTagName = "open_tool_akashvani_sync",
                onClick = { onNavigate(SettingsDestination.TOOL_AKASHVANI_SYNC) }
            )
        }

        SettingsGroupCard(title = "Unavailable & Failed Stations (${unavailableStations.size})") {
            if (unavailableStations.isEmpty()) {
                Text(
                    text = "No stations are currently marked unavailable.",
                    fontSize = 12.5.sp,
                    color = CyberTheme.TextMuted
                )
            } else {
                Text(
                    text = "${unavailableStations.size} stations reported connection or playback failures. You can re-test them silently in the Health Scanner.",
                    fontSize = 12.sp,
                    color = CyberTheme.TextMuted
                )
                unavailableStations.take(6).forEach { st ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x10FFFFFF))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = st.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(text = st.lastStatusNote.ifBlank { st.status.name }, fontSize = 10.5.sp, color = Color(0xFFFFAB91), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { viewModel.playStation(st) }) {
                            Text("Retry", color = accentColor, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Button(
                    onClick = {
                        viewModel.startHealthScan(target = ScanTarget.FAILED)
                        onNavigate(SettingsDestination.TOOL_HEALTH_SCANNER)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan All Failed Stations", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// ============================================================
// E. ACCOUNT & CLOUD PAGE
// ============================================================
@Composable
fun AccountCloudSettingsPage(
    viewModel: MainViewModel,
    accentColor: Color,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val currentName by viewModel.userName.collectAsState()
    val currentTagline by viewModel.userTagline.collectAsState()
    val currentSeed by viewModel.userAvatarSeed.collectAsState()
    val authState by viewModel.userAuthState.collectAsState()
    val avatarPreference by viewModel.userAvatarPreference.collectAsState()

    val resolvedDisplayName = remember(currentName, authState) {
        com.example.ui.mobile.UserAvatarResolver.resolveDisplayName(currentName, authState)
    }
    val avatarLabel = remember(avatarPreference, authState) {
        com.example.ui.mobile.UserAvatarResolver.currentSelectionLabel(avatarPreference, authState)
    }

    var editName by remember(resolvedDisplayName) { mutableStateOf(resolvedDisplayName) }
    var editTagline by remember(currentTagline) { mutableStateOf(currentTagline) }
    var showAvatarPicker by remember { mutableStateOf(false) }

    SettingsSubpageScaffold(
        title = "Account & Cloud",
        subtitle = "Google Sign-In, Firestore sync & listener profile",
        onBack = onBack
    ) {
        FirebaseAuthCard(viewModel = viewModel)

        SettingsGroupCard(title = "Listener Profile") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x14FFFFFF))
                    .clickable { showAvatarPicker = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                com.example.ui.mobile.MobileUserAvatarCircle(
                    userName = resolvedDisplayName,
                    userAvatarSeed = currentSeed,
                    authState = authState,
                    avatarPreference = avatarPreference,
                    sizeDp = 52,
                    showEditBadge = true
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Profile Picture",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "$avatarLabel • Tap to change",
                        color = CyberTheme.TextMuted,
                        fontSize = 12.sp
                    )
                }
            }

            OutlinedTextField(
                value = editName,
                onValueChange = { editName = it },
                label = { Text("Display Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = Color(0x28FFFFFF),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp)
            )
            OutlinedTextField(
                value = editTagline,
                onValueChange = { editTagline = it },
                label = { Text("Bio / Tagline") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = Color(0x28FFFFFF),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp)
            )
            Button(
                onClick = {
                    viewModel.updateProfile(editName.trim().ifBlank { "Listener" }, currentSeed, editTagline.trim())
                    Toast.makeText(context, "Profile saved", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save Profile & Sync", fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showAvatarPicker) {
        com.example.ui.mobile.MobileAvatarPickerBottomSheet(
            userName = resolvedDisplayName,
            authState = authState,
            avatarPreference = avatarPreference,
            userAvatarSeed = currentSeed,
            onSelectGooglePhoto = {
                viewModel.selectGoogleProfilePicture()
                Toast.makeText(context, "Using Google profile picture", Toast.LENGTH_SHORT).show()
            },
            onSelectPreset = { preset ->
                viewModel.selectPredefinedAvatar(preset)
                Toast.makeText(context, "${preset.displayName} avatar selected", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showAvatarPicker = false }
        )
    }
}

// ============================================================
// F. STORAGE & PERFORMANCE PAGE
// ============================================================
@Composable
fun StoragePerformanceSettingsPage(
    viewModel: MainViewModel,
    accentColor: Color,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val logoState by viewModel.logoManagerState.collectAsState()
    val scannerState by viewModel.scannerState.collectAsState()
    var totalCacheBytes by remember { mutableLongStateOf(viewModel.estimateCacheSizeBytes()) }

    fun formatBytes(bytes: Long): String = when {
        bytes >= 1024L * 1024L -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> "${bytes / 1024L} KB"
        else -> "$bytes B"
    }

    val selectedPerfMode by viewModel.performanceProfileMode.collectAsState()

    SettingsSubpageScaffold(
        title = "Storage & Performance",
        subtitle = "Adaptive performance, cache footprint & network efficiency",
        onBack = onBack
    ) {
        SettingsGroupCard(title = "Performance Profile") {
            com.example.ui.PerformanceProfileMode.entries.forEachIndexed { idx, mode ->
                if (idx > 0) HorizontalDivider(color = Color(0x14FFFFFF))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.setPerformanceProfileMode(mode) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mode.label, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        Text(mode.description, color = CyberTheme.TextMuted, fontSize = 11.5.sp)
                    }
                    if (selectedPerfMode == mode) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        SettingsGroupCard(title = "Cache Overview") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Total App Cache", color = CyberTheme.TextMuted, fontSize = 13.sp)
                Text(formatBytes(totalCacheBytes), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Station Logo Disk Cache", color = CyberTheme.TextMuted, fontSize = 13.sp)
                Text(formatBytes(logoState.cachedDiskBytes), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            HorizontalDivider(color = Color(0x14FFFFFF))
            OutlinedButton(
                onClick = {
                    viewModel.clearLogoImageCache()
                    totalCacheBytes = viewModel.estimateCacheSizeBytes()
                    Toast.makeText(context, "Logo image cache cleared", Toast.LENGTH_SHORT).show()
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = accentColor, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Clear Station Logo Cache", color = Color.White)
            }
            Button(
                onClick = {
                    viewModel.clearTemporaryCache()
                    totalCacheBytes = viewModel.estimateCacheSizeBytes()
                    Toast.makeText(context, "Temporary cache & recent searches cleared", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Clear All Temporary Cache", fontWeight = FontWeight.Bold)
            }
        }

        SettingsGroupCard(title = "Network & Data Efficiency") {
            SettingsToggleRow(
                title = "Wi-Fi Only Logo Downloads",
                subtitle = "Avoid mobile data usage during background logo discovery",
                checked = logoState.settings.wifiOnlyDownloads,
                accentColor = accentColor,
                onCheckedChange = { viewModel.setWifiOnlyLogoDownloads(it) }
            )
            HorizontalDivider(color = Color(0x14FFFFFF))
            SettingsToggleRow(
                title = "Wi-Fi Only Health Scanner",
                subtitle = "Restrict automated stream health scans to Wi-Fi networks",
                checked = scannerState.settings.wifiOnly,
                accentColor = accentColor,
                onCheckedChange = { viewModel.setScannerWifiOnly(it) }
            )
        }
    }
}

// ============================================================
// G. ADVANCED & DIAGNOSTICS PAGE
// ============================================================
@Composable
fun AdvancedDiagnosticsSettingsPage(
    viewModel: MainViewModel,
    accentColor: Color,
    onBack: () -> Unit,
    onNavigate: (SettingsDestination) -> Unit
) {
    val context = LocalContext.current
    val diag by viewModel.sessionDiagnostics.collectAsState()
    val syncDiag by viewModel.syncDiagnostics.collectAsState()
    var showResetDialog by remember { mutableStateOf(false) }

    val formattedErrTime = remember(diag.lastErrorTimestamp) {
        if (diag.lastErrorTimestamp <= 0L) "None"
        else SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.getDefault()).format(Date(diag.lastErrorTimestamp))
    }

    SettingsSubpageScaffold(
        title = "Advanced & Diagnostics",
        subtitle = "Live Media3 session telemetry, logs & reset",
        onBack = onBack
    ) {
        SettingsGroupCard(title = "Live Media Session Diagnostics") {
            DiagnosticRow("Playback State", diag.playbackState.displayLabel)
            DiagnosticRow("Service Alive", if (diag.serviceAlive) "Running" else "Stopped")
            DiagnosticRow("MediaSession Active", if (diag.sessionActive) "Active" else "Inactive")
            DiagnosticRow("Recoverable Mode", if (diag.notificationRecoverableMode) "Preserving Controls" else "Normal")
            DiagnosticRow("ExoPlayer Instances Created", "${diag.playerCreationCount}")
            DiagnosticRow("Audio Session ID", "${diag.audioSessionId}")
            DiagnosticRow("Station Switches", "${diag.stationSwitchCount}")
            DiagnosticRow("Active Station", diag.activeStationName.ifBlank { "None" })
            DiagnosticRow("Retry Attempts", "${diag.retryAttempt} / ${diag.maxRetries}")
            DiagnosticRow("Last Error Time", formattedErrTime)
            if (diag.lastErrorReason.isNotBlank()) {
                Text(
                    text = "Last Error: ${diag.lastErrorReason}",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFFFF8A80)
                )
            }
            if (diag.activeStreamUrl.isNotBlank()) {
                Text(
                    text = "URL: ${diag.activeStreamUrl}",
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFF80DEEA),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HorizontalDivider(color = Color(0x14FFFFFF))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val report = buildString {
                            appendLine("Wave Radio Media Diagnostics")
                            appendLine("State: ${diag.playbackState}")
                            appendLine("ServiceAlive: ${diag.serviceAlive}, SessionActive: ${diag.sessionActive}")
                            appendLine("PlayerCreations: ${diag.playerCreationCount}, Switches: ${diag.stationSwitchCount}")
                            appendLine("Station: ${diag.activeStationName} (#${diag.activeStationId})")
                            appendLine("URL: ${diag.activeStreamUrl}")
                            appendLine("LastError: ${diag.lastErrorReason} (code ${diag.lastErrorCode})")
                            appendLine("AIR Sync: ${syncDiag.dynamicAirStations} channels")
                        }
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cb?.setPrimaryClip(ClipData.newPlainText("Wave Radio Diagnostics", report))
                        Toast.makeText(context, "Diagnostics copied to clipboard", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, tint = accentColor, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copy Report", color = Color.White, fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        viewModel.stopPlaybackExplicitly()
                        Toast.makeText(context, "Playback session explicitly stopped", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.StopCircle, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Stop Session", color = Color(0xFFFF8A80), fontSize = 12.sp)
                }
            }
        }

        SettingsGroupCard(title = "Logs & Reports") {
            SettingsActionRow(
                icon = Icons.Default.HealthAndSafety,
                iconTint = Color(0xFF00E676),
                title = "Scanner Reports & History",
                subtitle = "Export CSV/JSON verification reports and scan logs",
                onClick = { onNavigate(SettingsDestination.TOOL_HEALTH_SCANNER) }
            )
            SettingsActionRow(
                icon = Icons.Default.Sync,
                iconTint = Color(0xFF00E5FF),
                title = "Akashvani Sync Logs",
                subtitle = "Inspect latest GitHub upstream timestamp, HTTP errors & URLs",
                onClick = { onNavigate(SettingsDestination.TOOL_AKASHVANI_SYNC) }
            )
        }

        SettingsGroupCard(title = "Reset Preferences") {
            SettingsActionRow(
                icon = Icons.Default.RestartAlt,
                iconTint = Color(0xFFFF5252),
                title = "Reset Settings to Default",
                subtitle = "Restore default appearance, playback, and notification settings (keeps favourites)",
                testTagName = "settings_reset_button",
                onClick = { showResetDialog = true }
            )
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = Color(0xFF141828),
            icon = { Icon(Icons.Default.WarningAmber, contentDescription = null, tint = Color(0xFFFF5252)) },
            title = { Text("Reset Settings?", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "This restores default theme, playback, and notification preferences. Your favourites and radio database are preserved.",
                    color = CyberTheme.TextMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.resetSettingsToDefault()
                    showResetDialog = false
                    Toast.makeText(context, "Settings restored to defaults", Toast.LENGTH_SHORT).show()
                }) {
                    Text("Reset", color = Color(0xFFFF5252), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = Color.White)
                }
            }
        )
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 12.sp, color = CyberTheme.TextMuted)
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ============================================================
// H. ABOUT WAVE RADIO PAGE
// ============================================================
@Composable
fun AboutWaveRadioPage(
    viewModel: MainViewModel,
    accentColor: Color,
    onBack: () -> Unit,
    onOpenWebsite: () -> Unit
) {
    val context = LocalContext.current
    val websiteOpenMode by viewModel.websiteOpenMode.collectAsState()
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }

    SettingsSubpageScaffold(
        title = "About Wave Radio",
        subtitle = "Version, website, share, privacy & open-source notices",
        onBack = onBack
    ) {
        SettingsGroupCard {
            Text(text = "Wave Radio", fontSize = 18.sp, fontWeight = FontWeight.Black, color = Color.White)
            Text(text = "Version 1.0 • Android Media3 Live Radio Platform", fontSize = 12.sp, color = accentColor, fontWeight = FontWeight.SemiBold)
            Text(
                text = "Live Indian & global internet radio featuring Akashvani dynamic synchronization, silent stream health verification, and intelligent station logo discovery.",
                fontSize = 12.5.sp,
                color = CyberTheme.TextMuted,
                lineHeight = 18.sp
            )
        }

        SettingsGroupCard(title = "Website & Sharing") {
            SettingsActionRow(
                icon = Icons.Default.OpenInBrowser,
                iconTint = CyberTheme.WaveBlue,
                title = "Open Official Website",
                subtitle = "Launch Wave Radio web experience",
                onClick = onOpenWebsite
            )
            Text(text = "Browser Preference", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CyberTheme.TextMuted)
            SettingsChoiceChips(
                options = listOf(
                    WebsiteOpenMode.CHROME.name to "Chrome",
                    WebsiteOpenMode.OTHER_BROWSER.name to "Chooser",
                    WebsiteOpenMode.ASK_EVERY_TIME.name to "Ask"
                ),
                selectedKey = websiteOpenMode.name,
                accentColor = accentColor,
                onSelect = { viewModel.setWebsiteOpenMode(WebsiteOpenMode.fromKey(it)) }
            )
            HorizontalDivider(color = Color(0x14FFFFFF))
            SettingsActionRow(
                icon = Icons.Default.Share,
                iconTint = CyberTheme.WaveOrange,
                title = "Share Wave Radio",
                subtitle = "Invite friends to listen to live radio channels",
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Wave Radio")
                        putExtra(Intent.EXTRA_TEXT, "Listen to live Indian, Akashvani & global radio on Wave Radio!")
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share Wave Radio"))
                }
            )
        }

        SettingsGroupCard(title = "Legal & Open Source") {
            SettingsActionRow(
                icon = Icons.Default.PrivacyTip,
                iconTint = Color(0xFF00E676),
                title = "Privacy Policy",
                subtitle = "How preferences, local cache & optional cloud sync work",
                onClick = { showPrivacyDialog = true }
            )
            SettingsActionRow(
                icon = Icons.Default.Description,
                iconTint = Color(0xFF9D4EDD),
                title = "Open-Source Licenses",
                subtitle = "AndroidX Media3, Jetpack Compose, Room, Coil, OkHttp & Firebase",
                onClick = { showLicensesDialog = true }
            )
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = Color(0xFF141828),
            title = { Text("Privacy Policy", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Wave Radio stores playback preferences, station health results, and recent searches locally on your device. If you choose to sign in with Google, your profile name, tagline, and favourite station IDs are synced securely to Firebase Firestore under your authenticated account.",
                    color = CyberTheme.TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text("Close", color = accentColor, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            containerColor = Color(0xFF141828),
            title = { Text("Open-Source Licenses", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "AndroidX Media3 / ExoPlayer — Apache License 2.0",
                        "Jetpack Compose & Material 3 — Apache License 2.0",
                        "AndroidX Room & Navigation — Apache License 2.0",
                        "Coil Image Loader — Apache License 2.0",
                        "OkHttp & Kotlinx Coroutines — Apache License 2.0",
                        "Firebase Android SDK — Apache License 2.0",
                        "Akashvani Directory (codito/akashvani) — Open Source"
                    ).forEach { line ->
                        Text(text = "• $line", color = CyberTheme.TextMuted, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicensesDialog = false }) {
                    Text("Close", color = accentColor, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

// ============================================================
// DEDICATED FULL-SCREEN RADIO MANAGEMENT TOOL PAGES
// ============================================================
@Composable
fun DedicatedHealthScannerPage(
    viewModel: MainViewModel,
    accentColor: Color,
    onBack: () -> Unit
) {
    SettingsSubpageScaffold(
        title = "Radio Health Scanner",
        subtitle = "Silent independent audio verification & export",
        onBack = onBack
    ) {
        RadioHealthScannerSection(viewModel = viewModel, accentColor = accentColor)
    }
}

@Composable
fun DedicatedLogoManagerPage(
    viewModel: MainViewModel,
    accentColor: Color,
    onBack: () -> Unit
) {
    SettingsSubpageScaffold(
        title = "Station Logo Manager",
        subtitle = "Official broadcaster, Radio Browser & Wikimedia logo discovery",
        onBack = onBack
    ) {
        StationLogoManagerSection(viewModel = viewModel, accentColor = accentColor)
    }
}

@Composable
fun DedicatedAkashvaniSyncPage(
    viewModel: MainViewModel,
    accentColor: Color,
    onBack: () -> Unit
) {
    SettingsSubpageScaffold(
        title = "Dynamic Akashvani Sync",
        subtitle = "Live GitHub AIR station synchronization & stream diagnostics",
        onBack = onBack
    ) {
        StationSyncDashboardCard(viewModel = viewModel, accentColor = accentColor)
    }
}
