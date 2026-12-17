package com.example.ui.mobile

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.firebase.UserAuthState
import com.example.ui.MainViewModel
import com.example.ui.settings.AccountCloudSettingsPage
import com.example.ui.settings.AdvancedDiagnosticsSettingsPage
import com.example.ui.settings.DedicatedAkashvaniSyncPage
import com.example.ui.settings.DedicatedHealthScannerPage
import com.example.ui.settings.DedicatedLogoManagerPage
import com.example.ui.settings.SettingsDestination
import com.example.ui.settings.StoragePerformanceSettingsPage
import com.example.ui.theme.CyberTheme
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import com.example.ui.AnimationQualityTier
import com.example.ui.PerformanceProfileMode
import com.example.ui.StartupAnimationMode
import com.example.ui.StartupAnimationThumbnail
import com.example.ui.WaveRadioStartupOverlay
import com.example.ui.rememberAnimationQualityTier
import java.io.File
import java.io.FileOutputStream

private enum class MobileSheetSubView {
    ROOT,
    APPEARANCE_THEME,
    APPEARANCE_ACCENT,
    APPEARANCE_STARTUP_ANIMATION,
    APPEARANCE_TEXT_SIZE,
    PLAYBACK_QUALITY,
    PLAYBACK_CONTROLS,
    RADIO_TOOLS,
    ABOUT,
    HEALTH_SCANNER,
    LOGO_MANAGER,
    AKASHVANI_SYNC,
    ACCOUNT_CLOUD,
    PERFORMANCE,
    STORAGE,
    DIAGNOSTICS
}

/**
 * Minimalist Mobile Profile & Settings Panel inspired by Apple Settings & modern Android.
 * Organized cleanly with a compact Google profile header, scannable grouped rows,
 * dedicated subpages for detailed pickers, and zero non-functional placeholders.
 */
@Composable
fun UnifiedProfileSettingsOverlay(
    visible: Boolean,
    viewModel: MainViewModel,
    reduceAnimations: Boolean,
    onDismiss: () -> Unit,
    onOpenWebsite: () -> Unit
) {
    val animMs = if (reduceAnimations) 0 else 260

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(
            initialOffsetY = { it / 3 },
            animationSpec = tween(animMs, easing = FastOutSlowInEasing)
        ) + fadeIn(tween(animMs)),
        exit = slideOutVertically(
            targetOffsetY = { it / 3 },
            animationSpec = tween(animMs)
        ) + fadeOut(tween(animMs))
    ) {
        val palette = LocalMobilePalette.current
        var subView by remember { mutableStateOf(MobileSheetSubView.ROOT) }
        val accentId by viewModel.accentColorId.collectAsState()
        val cyberAccent = CyberTheme.getAccentColor(accentId)

        BackHandler(enabled = subView != MobileSheetSubView.ROOT) {
            subView = when (subView) {
                MobileSheetSubView.HEALTH_SCANNER,
                MobileSheetSubView.LOGO_MANAGER,
                MobileSheetSubView.AKASHVANI_SYNC,
                MobileSheetSubView.DIAGNOSTICS -> MobileSheetSubView.RADIO_TOOLS
                else -> MobileSheetSubView.ROOT
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(palette.background)
                .testTag("mobile_unified_profile_settings_sheet")
        ) {
            AnimatedContent(
                targetState = subView,
                transitionSpec = {
                    fadeIn(tween(if (reduceAnimations) 0 else 170))
                        .togetherWith(fadeOut(tween(if (reduceAnimations) 0 else 110)))
                },
                label = "mobile_profile_subview"
            ) { current ->
                when (current) {
                    MobileSheetSubView.ROOT -> MobileProfileSettingsRoot(
                        viewModel = viewModel,
                        onClose = onDismiss,
                        onOpenSubView = { subView = it }
                    )
                    MobileSheetSubView.APPEARANCE_THEME -> MinimalThemeSubPage(
                        viewModel = viewModel,
                        onBack = { subView = MobileSheetSubView.ROOT }
                    )
                    MobileSheetSubView.APPEARANCE_ACCENT -> MinimalAccentColorSubPage(
                        viewModel = viewModel,
                        onBack = { subView = MobileSheetSubView.ROOT }
                    )
                    MobileSheetSubView.APPEARANCE_STARTUP_ANIMATION -> MinimalStartupAnimationSubPage(
                        viewModel = viewModel,
                        reduceAnimations = reduceAnimations,
                        onBack = { subView = MobileSheetSubView.ROOT }
                    )
                    MobileSheetSubView.APPEARANCE_TEXT_SIZE -> MinimalTextSizeSubPage(
                        viewModel = viewModel,
                        onBack = { subView = MobileSheetSubView.ROOT }
                    )
                    MobileSheetSubView.PLAYBACK_QUALITY -> MinimalAudioQualitySubPage(
                        viewModel = viewModel,
                        onBack = { subView = MobileSheetSubView.ROOT }
                    )
                    MobileSheetSubView.PLAYBACK_CONTROLS -> MinimalPlaybackControlsSubPage(
                        viewModel = viewModel,
                        onBack = { subView = MobileSheetSubView.ROOT }
                    )
                    MobileSheetSubView.RADIO_TOOLS -> MinimalRadioToolsSubPage(
                        viewModel = viewModel,
                        onBack = { subView = MobileSheetSubView.ROOT },
                        onOpenSubView = { subView = it }
                    )
                    MobileSheetSubView.ABOUT -> MinimalAboutSubPage(
                        onBack = { subView = MobileSheetSubView.ROOT },
                        onOpenWebsite = onOpenWebsite
                    )
                    MobileSheetSubView.HEALTH_SCANNER -> DedicatedHealthScannerPage(
                        viewModel = viewModel,
                        accentColor = cyberAccent,
                        onBack = { subView = MobileSheetSubView.RADIO_TOOLS }
                    )
                    MobileSheetSubView.LOGO_MANAGER -> DedicatedLogoManagerPage(
                        viewModel = viewModel,
                        accentColor = cyberAccent,
                        onBack = { subView = MobileSheetSubView.RADIO_TOOLS }
                    )
                    MobileSheetSubView.AKASHVANI_SYNC -> DedicatedAkashvaniSyncPage(
                        viewModel = viewModel,
                        accentColor = cyberAccent,
                        onBack = { subView = MobileSheetSubView.RADIO_TOOLS }
                    )
                    MobileSheetSubView.ACCOUNT_CLOUD -> AccountCloudSettingsPage(
                        viewModel = viewModel,
                        accentColor = cyberAccent,
                        onBack = { subView = MobileSheetSubView.ROOT }
                    )
                    MobileSheetSubView.PERFORMANCE -> MinimalPerformanceSubPage(
                        viewModel = viewModel,
                        onBack = { subView = MobileSheetSubView.ROOT }
                    )
                    MobileSheetSubView.STORAGE -> StoragePerformanceSettingsPage(
                        viewModel = viewModel,
                        accentColor = cyberAccent,
                        onBack = { subView = MobileSheetSubView.ROOT }
                    )
                    MobileSheetSubView.DIAGNOSTICS -> AdvancedDiagnosticsSettingsPage(
                        viewModel = viewModel,
                        accentColor = cyberAccent,
                        onBack = { subView = MobileSheetSubView.RADIO_TOOLS },
                        onNavigate = { dest ->
                            subView = when (dest) {
                                SettingsDestination.TOOL_HEALTH_SCANNER -> MobileSheetSubView.HEALTH_SCANNER
                                SettingsDestination.TOOL_AKASHVANI_SYNC -> MobileSheetSubView.AKASHVANI_SYNC
                                SettingsDestination.TOOL_LOGO_MANAGER -> MobileSheetSubView.LOGO_MANAGER
                                else -> MobileSheetSubView.RADIO_TOOLS
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MobileProfileSettingsRoot(
    viewModel: MainViewModel,
    onClose: () -> Unit,
    onOpenSubView: (MobileSheetSubView) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalMobilePalette.current

    val userName by viewModel.userName.collectAsState()
    val userTagline by viewModel.userTagline.collectAsState()
    val userAvatarSeed by viewModel.userAvatarSeed.collectAsState()
    val authState by viewModel.userAuthState.collectAsState()
    val avatarPreference by viewModel.userAvatarPreference.collectAsState()
    val stationsLayoutMode by viewModel.mobileStationsLayoutMode.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val accentId by viewModel.accentColorId.collectAsState()
    val showMobileNavLabels by viewModel.showMobileNavLabels.collectAsState()
    val startupAnimationMode by viewModel.startupAnimationMode.collectAsState()
    val fontSizeOption by viewModel.fontSizeOption.collectAsState()
    val sleepTimerSeconds by viewModel.sleepTimerRemainingSeconds.collectAsState()
    val playbackPrefs by viewModel.playbackPreferences.collectAsState()
    val performanceMode by viewModel.performanceProfileMode.collectAsState()
    val listeningProfile by viewModel.listeningProfile.collectAsState()

    var showAvatarPickerSheet by remember { mutableStateOf(false) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    val displayName = remember(userName, authState) {
        UserAvatarResolver.resolveDisplayName(userName, authState)
    }
    val accountSubtitle = remember(authState) {
        UserAvatarResolver.resolveAccountSubtitle(authState)
    }
    val avatarSelectionLabel = remember(avatarPreference, authState) {
        UserAvatarResolver.currentSelectionLabel(avatarPreference, authState)
    }
    val accentDisplay = remember(accentId) {
        val norm = accentId.trim().lowercase()
        MobileWavePalettes.mobileAccentSwatches.firstOrNull { (id, _, _) ->
            id == norm || (id == "lavender" && norm == "purple") || (id == "coral" && norm == "orange")
        } ?: MobileWavePalettes.mobileAccentSwatches.first()
    }
    val qualityLabel = remember(playbackPrefs.audioQuality) {
        when (playbackPrefs.audioQuality.uppercase()) {
            "AUTO" -> "Auto"
            "STANDARD" -> "Standard"
            "DATA_SAVER" -> "Data Saver"
            else -> "High"
        }
    }
    val sleepTimerLabel = remember(sleepTimerSeconds) {
        if (sleepTimerSeconds > 0) ArtworkColorSampler.formatSleepCountdown(sleepTimerSeconds) else "Off"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Minimal Top Bar
        item(key = "sheet_top_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Settings",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    color = palette.primaryText
                )

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onClose)
                        .semantics { contentDescription = "Close settings" }
                        .testTag("mobile_profile_close_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(palette.surface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = palette.primaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Compact Profile Header (single entry point for account info & tappable avatar picker)
        item(key = "compact_profile_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.surface)
                    .clickable(role = Role.Button) { onOpenSubView(MobileSheetSubView.ACCOUNT_CLOUD) }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("mobile_profile_header_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Change profile avatar"
                        ) { showAvatarPickerSheet = true }
                        .testTag("mobile_profile_avatar_edit_button"),
                    contentAlignment = Alignment.Center
                ) {
                    MobileUserAvatarCircle(
                        userName = displayName,
                        userAvatarSeed = userAvatarSeed,
                        authState = authState,
                        avatarPreference = avatarPreference,
                        sizeDp = 54,
                        showEditBadge = true
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName,
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = accountSubtitle,
                        fontSize = 13.sp,
                        color = palette.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Manage account",
                    tint = palette.secondaryText.copy(alpha = 0.65f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Section 1: Appearance
        item(key = "section_appearance") {
            MinimalSettingsGroup(title = "Appearance") {
                MinimalSettingsRow(
                    icon = when (themeMode) {
                        AppThemeMode.LIGHT -> Icons.Outlined.LightMode
                        AppThemeMode.DARK -> Icons.Outlined.DarkMode
                        AppThemeMode.SYSTEM -> Icons.Outlined.SettingsBrightness
                    },
                    title = "Theme",
                    value = themeMode.label,
                    onClick = { onOpenSubView(MobileSheetSubView.APPEARANCE_THEME) },
                    modifier = Modifier.testTag("settings_row_theme")
                )
                MinimalSettingsDivider()
                MinimalSettingsRow(
                    icon = Icons.Outlined.Palette,
                    title = "Accent Color",
                    value = accentDisplay.second,
                    leadingValueDotColor = accentDisplay.third,
                    onClick = { onOpenSubView(MobileSheetSubView.APPEARANCE_ACCENT) },
                    modifier = Modifier.testTag("settings_row_accent")
                )
                MinimalSettingsDivider()
                MinimalSettingsRow(
                    icon = Icons.Outlined.GridView,
                    title = "Station Layout",
                    value = if (stationsLayoutMode == MobileStationsLayoutMode.GRID) "Grid" else "List",
                    showChevron = false,
                    onClick = { viewModel.toggleMobileStationsLayoutMode() },
                    modifier = Modifier.testTag("settings_row_station_layout")
                )
                MinimalSettingsDivider()
                MinimalSettingsSwitchRow(
                    icon = Icons.Outlined.Label,
                    title = "Navigation Labels",
                    checked = showMobileNavLabels,
                    onCheckedChange = { viewModel.setShowMobileNavLabels(it) },
                    modifier = Modifier.testTag("settings_row_nav_labels")
                )
                MinimalSettingsDivider()
                MinimalSettingsSwitchRow(
                    icon = Icons.Outlined.Animation,
                    title = "Reduce Motion",
                    checked = playbackPrefs.reduceAnimations,
                    onCheckedChange = { viewModel.setReduceAnimations(it) },
                    modifier = Modifier.testTag("settings_row_reduce_motion")
                )
                MinimalSettingsDivider()
                MinimalSettingsRow(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "Startup Animation",
                    value = startupAnimationMode.label,
                    onClick = { onOpenSubView(MobileSheetSubView.APPEARANCE_STARTUP_ANIMATION) },
                    modifier = Modifier.testTag("settings_row_startup_animation")
                )
                MinimalSettingsDivider()
                MinimalSettingsRow(
                    icon = Icons.Outlined.FormatSize,
                    title = "Text Size",
                    value = fontSizeOption,
                    onClick = { onOpenSubView(MobileSheetSubView.APPEARANCE_TEXT_SIZE) },
                    modifier = Modifier.testTag("settings_row_text_size")
                )
            }
        }

        // Section 2: Playback
        item(key = "section_playback") {
            MinimalSettingsGroup(title = "Playback") {
                MinimalSettingsRow(
                    icon = Icons.Outlined.GraphicEq,
                    title = "Audio Quality",
                    value = qualityLabel,
                    onClick = { onOpenSubView(MobileSheetSubView.PLAYBACK_QUALITY) },
                    modifier = Modifier.testTag("settings_row_audio_quality")
                )
                MinimalSettingsDivider()
                MinimalSettingsRow(
                    icon = Icons.Outlined.Timer,
                    title = "Sleep Timer",
                    value = sleepTimerLabel,
                    valueHighlight = sleepTimerSeconds > 0,
                    onClick = { showSleepTimerDialog = true },
                    modifier = Modifier.testTag("settings_row_sleep_timer")
                )
                MinimalSettingsDivider()
                MinimalSettingsRow(
                    icon = Icons.Outlined.Tune,
                    title = "Audio & Controls",
                    onClick = { onOpenSubView(MobileSheetSubView.PLAYBACK_CONTROLS) },
                    modifier = Modifier.testTag("settings_row_playback_controls")
                )
            }
        }

        // Section 3: Data & Storage
        item(key = "section_data_storage") {
            MinimalSettingsGroup(title = "Data & Storage") {
                MinimalSettingsRow(
                    icon = Icons.Outlined.Speed,
                    title = "Performance",
                    value = performanceMode.shortLabel,
                    onClick = { onOpenSubView(MobileSheetSubView.PERFORMANCE) },
                    modifier = Modifier.testTag("settings_row_performance")
                )
                MinimalSettingsDivider()
                MinimalSettingsRow(
                    icon = Icons.Outlined.Storage,
                    title = "Storage & Cache",
                    onClick = { onOpenSubView(MobileSheetSubView.STORAGE) },
                    modifier = Modifier.testTag("settings_row_storage")
                )
                MinimalSettingsDivider()
                MinimalSettingsRow(
                    icon = Icons.Outlined.HealthAndSafety,
                    title = "Radio Tools",
                    onClick = { onOpenSubView(MobileSheetSubView.RADIO_TOOLS) },
                    modifier = Modifier.testTag("settings_row_radio_tools")
                )
                MinimalSettingsDivider()
                MinimalSettingsRow(
                    icon = Icons.Outlined.DeleteOutline,
                    title = "Clear Listening History",
                    value = if (listeningProfile.stationRecords.isEmpty()) "Empty" else "${listeningProfile.stationRecords.size}",
                    onClick = { showClearHistoryDialog = true },
                    modifier = Modifier.testTag("settings_row_clear_history")
                )
            }
        }

        // Section 4: Account
        item(key = "section_account") {
            MinimalSettingsGroup(title = "Account") {
                MinimalSettingsRow(
                    icon = Icons.Outlined.Edit,
                    title = "Manage Profile",
                    onClick = { showEditProfileDialog = true },
                    modifier = Modifier.testTag("settings_row_edit_profile")
                )
                MinimalSettingsDivider()
                MinimalSettingsRow(
                    icon = Icons.Outlined.Face,
                    title = "Change Avatar",
                    value = avatarSelectionLabel,
                    onClick = { showAvatarPickerSheet = true },
                    modifier = Modifier.testTag("settings_row_change_avatar")
                )
                MinimalSettingsDivider()
                MinimalSettingsRow(
                    icon = Icons.Outlined.CloudSync,
                    title = "Cloud Sync",
                    value = if (authState is UserAuthState.SignedIn) "Synced" else "Guest",
                    onClick = { onOpenSubView(MobileSheetSubView.ACCOUNT_CLOUD) },
                    modifier = Modifier.testTag("settings_row_cloud_sync")
                )
            }
        }

        // Section 5: About
        item(key = "section_about") {
            MinimalSettingsGroup(title = "About") {
                MinimalSettingsRow(
                    icon = Icons.Outlined.Info,
                    title = "About Wave Radio",
                    value = "v1.0",
                    onClick = { onOpenSubView(MobileSheetSubView.ABOUT) },
                    modifier = Modifier.testTag("settings_row_about")
                )
            }
        }

        // Bottom Restrained Sign Out Action (when signed in)
        if (authState is UserAuthState.SignedIn) {
            item(key = "section_sign_out") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.surface)
                        .clickable(role = Role.Button) { showSignOutDialog = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("settings_row_sign_out"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = null,
                        tint = palette.errorText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Sign Out",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.errorText
                    )
                }
            }
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    // Avatar Picker Bottom Sheet (Google photo when available + Aurora, Wave, Eclipse)
    if (showAvatarPickerSheet) {
        MobileAvatarPickerBottomSheet(
            userName = displayName,
            authState = authState,
            avatarPreference = avatarPreference,
            userAvatarSeed = userAvatarSeed,
            onSelectGooglePhoto = {
                viewModel.selectGoogleProfilePicture()
                Toast.makeText(context, "Using Google profile picture", Toast.LENGTH_SHORT).show()
            },
            onSelectPreset = { preset ->
                viewModel.selectPredefinedAvatar(preset)
                Toast.makeText(context, "${preset.displayName} avatar selected", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showAvatarPickerSheet = false }
        )
    }

    // Edit Profile Dialog (display name + quick link to Avatar Picker)
    if (showEditProfileDialog) {
        var draftName by remember { mutableStateOf(displayName) }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            containerColor = palette.surface,
            title = {
                Text(
                    text = "Manage Profile",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.primaryText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        singleLine = true,
                        label = { Text("Display Name") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.primaryAccent,
                            unfocusedBorderColor = palette.hairlineBorder,
                            focusedTextColor = palette.primaryText,
                            unfocusedTextColor = palette.primaryText
                        )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surfaceSubtle)
                            .clickable {
                                showEditProfileDialog = false
                                showAvatarPickerSheet = true
                            }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Face,
                            contentDescription = null,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Change Avatar ($avatarSelectionLabel)",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.primaryText
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val cleaned = draftName.trim().ifBlank { "Listener" }
                        viewModel.updateProfile(cleaned, userAvatarSeed, userTagline)
                        showEditProfileDialog = false
                        Toast.makeText(context, "Profile updated", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Save", color = palette.primaryAccent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text("Cancel", color = palette.secondaryText)
                }
            }
        )
    }

    // Sleep Timer Picker Dialog
    if (showSleepTimerDialog) {
        val presets = listOf(0 to "Off", 5 to "5 minutes", 10 to "10 minutes", 15 to "15 minutes", 30 to "30 minutes", 45 to "45 minutes", 60 to "60 minutes")
        AlertDialog(
            onDismissRequest = { showSleepTimerDialog = false },
            containerColor = palette.surface,
            title = {
                Text(
                    text = "Sleep Timer",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.primaryText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    presets.forEach { (mins, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    viewModel.setSleepTimer(mins)
                                    showSleepTimerDialog = false
                                    Toast.makeText(
                                        context,
                                        if (mins > 0) "Sleep timer set for $mins min" else "Sleep timer turned off",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = label,
                                fontSize = 14.5.sp,
                                color = palette.primaryText
                            )
                            val isActivePreset = (mins == 0 && sleepTimerSeconds == 0) ||
                                (mins > 0 && sleepTimerSeconds in ((mins - 1) * 60 + 1)..(mins * 60))
                            if (isActivePreset) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected",
                                    tint = palette.primaryAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepTimerDialog = false }) {
                    Text("Close", color = palette.primaryAccent)
                }
            }
        )
    }

    // Clear Listening History Confirmation Dialog
    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = palette.surface,
            title = {
                Text(
                    text = "Clear Listening History?",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.primaryText
                )
            },
            text = {
                Text(
                    text = "This removes your saved listening history and resets personalized station suggestions. Your favorites stay safe.",
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                    color = palette.secondaryText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearListeningHistoryAndRecommendations()
                        showClearHistoryDialog = false
                        Toast.makeText(context, "Listening history cleared", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Clear", color = palette.errorText, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel", color = palette.secondaryText)
                }
            }
        )
    }

    // Sign Out Confirmation Dialog
    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            containerColor = palette.surface,
            title = {
                Text(
                    text = "Sign Out?",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.primaryText
                )
            },
            text = {
                Text(
                    text = "You can continue listening as a guest and sign back in anytime to sync your favorites.",
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                    color = palette.secondaryText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        viewModel.signOut()
                        Toast.makeText(context, "Signed out", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Sign Out", color = palette.errorText, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancel", color = palette.secondaryText)
                }
            }
        )
    }
}

@Composable
private fun MinimalSubPageScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalMobilePalette.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "subpage_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onBack)
                        .semantics { contentDescription = "Back" },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = palette.primaryText,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                    color = palette.primaryText
                )
            }
        }
        item(key = "subpage_body") {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = content
            )
        }
    }
}

@Composable
private fun MinimalThemeSubPage(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val themeMode by viewModel.themeMode.collectAsState()
    MinimalSubPageScaffold(title = "Theme", onBack = onBack) {
        MinimalSettingsGroup(title = "App Theme") {
            AppThemeMode.entries.forEachIndexed { idx, mode ->
                if (idx > 0) MinimalSettingsDivider()
                MinimalSelectableOptionRow(
                    icon = when (mode) {
                        AppThemeMode.LIGHT -> Icons.Outlined.LightMode
                        AppThemeMode.DARK -> Icons.Outlined.DarkMode
                        AppThemeMode.SYSTEM -> Icons.Outlined.SettingsBrightness
                    },
                    title = mode.label,
                    selected = themeMode == mode,
                    onClick = { viewModel.setThemeMode(mode) }
                )
            }
        }
    }
}

@Composable
private fun MinimalAccentColorSubPage(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val accentId by viewModel.accentColorId.collectAsState()
    val norm = accentId.trim().lowercase()

    MinimalSubPageScaffold(title = "Accent Color", onBack = onBack) {
        MinimalSettingsGroup(title = "Choose Accent") {
            MobileWavePalettes.mobileAccentSwatches.forEachIndexed { idx, (id, label, color) ->
                if (idx > 0) MinimalSettingsDivider()
                val isSelected = norm == id ||
                    (id == "lavender" && (norm == "purple" || norm.isBlank())) ||
                    (id == "coral" && norm == "orange")
                MinimalAccentOptionRow(
                    label = label,
                    swatchColor = color,
                    selected = isSelected,
                    onClick = { viewModel.setAccentColor(id) }
                )
            }
        }
    }
}

@Composable
private fun MinimalStartupAnimationSubPage(
    viewModel: MainViewModel,
    reduceAnimations: Boolean,
    onBack: () -> Unit
) {
    val palette = LocalMobilePalette.current
    val selectedMode by viewModel.startupAnimationMode.collectAsState()
    var previewMode by remember { mutableStateOf<StartupAnimationMode?>(null) }
    val qualityTier = rememberAnimationQualityTier(userReduceMotion = reduceAnimations)

    BackHandler(enabled = previewMode != null) {
        previewMode = null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MinimalSubPageScaffold(title = "Startup Animation", onBack = onBack) {
            Text(
                text = "Choose how Wave Radio opens on cold launch. Warm starts and background resumes always return straight to your screen.",
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = palette.secondaryText,
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            MinimalSettingsGroup(title = "Launch Style") {
                StartupAnimationMode.entries.forEachIndexed { idx, mode ->
                    if (idx > 0) MinimalSettingsDivider()
                    val isSelected = selectedMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) {
                                viewModel.setStartupAnimationMode(mode)
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("startup_option_${mode.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StartupAnimationThumbnail(
                            mode = mode,
                            accentColor = palette.primaryAccent
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = mode.label,
                                    fontSize = 15.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (isSelected) palette.primaryAccent else palette.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = palette.primaryAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = mode.shortDescription,
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                                color = palette.secondaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (mode.supportsPreview) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Surface(
                                    onClick = { previewMode = mode },
                                    shape = RoundedCornerShape(10.dp),
                                    color = palette.surfaceSubtle,
                                    modifier = Modifier
                                        .heightIn(min = 34.dp)
                                        .testTag("startup_preview_btn_${mode.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.PlayCircle,
                                            contentDescription = null,
                                            tint = palette.primaryAccent,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Preview",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = palette.primaryAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Full-screen preview overlay — runs without restarting the app or interrupting radio playback
        previewMode?.let { modeToPreview ->
            WaveRadioStartupOverlay(
                mode = modeToPreview,
                accentColor = palette.primaryAccent,
                isEssentialDataReady = true,
                qualityTier = if (qualityTier == AnimationQualityTier.STATIC) {
                    AnimationQualityTier.BALANCED
                } else {
                    qualityTier
                },
                isPreview = true,
                onComplete = { previewMode = null }
            )
        }
    }
}

@Composable
private fun MinimalTextSizeSubPage(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val fontSizeOption by viewModel.fontSizeOption.collectAsState()
    val options = listOf("Small", "Medium", "Large")
    MinimalSubPageScaffold(title = "Text Size", onBack = onBack) {
        MinimalSettingsGroup(title = "Interface Text") {
            options.forEachIndexed { idx, option ->
                if (idx > 0) MinimalSettingsDivider()
                MinimalSelectableOptionRow(
                    title = option,
                    selected = fontSizeOption.equals(option, ignoreCase = true),
                    onClick = { viewModel.setFontSizeOption(option) }
                )
            }
        }
    }
}

@Composable
private fun MinimalAudioQualitySubPage(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val playbackPrefs by viewModel.playbackPreferences.collectAsState()
    val options = listOf(
        "AUTO" to "Auto",
        "HIGH" to "High",
        "STANDARD" to "Standard",
        "DATA_SAVER" to "Data Saver"
    )
    MinimalSubPageScaffold(title = "Audio Quality", onBack = onBack) {
        MinimalSettingsGroup(title = "Streaming Bitrate") {
            options.forEachIndexed { idx, (wire, label) ->
                if (idx > 0) MinimalSettingsDivider()
                MinimalSelectableOptionRow(
                    title = label,
                    selected = playbackPrefs.audioQuality.equals(wire, ignoreCase = true),
                    onClick = { viewModel.setAudioQuality(wire) }
                )
            }
        }
    }
}

@Composable
private fun MinimalPerformanceSubPage(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val palette = LocalMobilePalette.current
    val selectedMode by viewModel.performanceProfileMode.collectAsState()
    val playbackPrefs by viewModel.playbackPreferences.collectAsState()
    val effectiveTier = rememberAnimationQualityTier(userReduceMotion = playbackPrefs.reduceAnimations)
    val snapshot = remember(selectedMode, effectiveTier, playbackPrefs.reduceAnimations) {
        viewModel.getAdaptivePerformanceSnapshot()
    }

    MinimalSubPageScaffold(title = "Performance", onBack = onBack) {
        MinimalSettingsGroup(title = "Performance Profile") {
            PerformanceProfileMode.entries.forEachIndexed { idx, mode ->
                if (idx > 0) MinimalSettingsDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(role = Role.RadioButton) {
                            viewModel.setPerformanceProfileMode(mode)
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("performance_option_${mode.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mode.label,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.primaryText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = mode.description,
                            fontSize = 12.sp,
                            color = palette.secondaryText
                        )
                    }
                    if (selectedMode == mode) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Selected",
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        MinimalSettingsGroup(title = "Active Device Adaptation") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Device Tier: ${snapshot.hardwareProfileName} (${snapshot.memoryClassMb} MB class, ${snapshot.cpuCores} cores, ${snapshot.refreshRateHz.toInt()} Hz)",
                    fontSize = 12.5.sp,
                    color = palette.primaryText,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Active Rendering: ${effectiveTier.name.lowercase().replaceFirstChar { it.uppercase() }} • Image Cache ${(snapshot.coilMemoryCachePercent * 100).toInt()}% RAM",
                    fontSize = 12.sp,
                    color = palette.secondaryText
                )
                if (snapshot.isPowerSaveMode || snapshot.isThermalThrottled || playbackPrefs.reduceAnimations) {
                    Text(
                        text = buildString {
                            append("Safety limits active: ")
                            val reasons = mutableListOf<String>()
                            if (playbackPrefs.reduceAnimations) reasons.add("Reduce Motion")
                            if (snapshot.isPowerSaveMode) reasons.add("OS Battery Saver")
                            if (snapshot.isThermalThrottled) reasons.add("Thermal Protection")
                            if (snapshot.isLowRamDevice) reasons.add("Low RAM")
                            append(reasons.joinToString(", "))
                        },
                        fontSize = 11.5.sp,
                        color = palette.primaryAccent
                    )
                }
            }
        }
    }
}

@Composable
private fun MinimalPlaybackControlsSubPage(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalMobilePalette.current
    val volume by viewModel.volume.collectAsState()
    val playbackPrefs by viewModel.playbackPreferences.collectAsState()

    MinimalSubPageScaffold(title = "Audio & Controls", onBack = onBack) {
        MinimalSettingsGroup(title = "Playback Volume") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Player Volume",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.primaryText
                    )
                    Text(
                        text = "${(volume * 100).toInt()}%",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primaryAccent
                    )
                }
                Slider(
                    value = volume,
                    onValueChange = { viewModel.setVolume(it) },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.primaryAccent,
                        activeTrackColor = palette.primaryAccent,
                        inactiveTrackColor = palette.surfaceSubtle
                    )
                )
            }
        }

        MinimalSettingsGroup(title = "Playback Behavior") {
            MinimalSettingsSwitchRow(
                title = "Background Playback",
                checked = playbackPrefs.backgroundPlaybackEnabled,
                onCheckedChange = { viewModel.setBackgroundPlayback(it) }
            )
            MinimalSettingsDivider(inset = false)
            MinimalSettingsSwitchRow(
                title = "Auto-Reconnect",
                checked = playbackPrefs.autoReconnectEnabled,
                onCheckedChange = { viewModel.setAutoReconnect(it) }
            )
            MinimalSettingsDivider(inset = false)
            MinimalSettingsSwitchRow(
                title = "Audio Focus",
                checked = playbackPrefs.audioFocusEnabled,
                onCheckedChange = { viewModel.setAudioFocusEnabled(it) }
            )
            MinimalSettingsDivider(inset = false)
            MinimalSettingsSwitchRow(
                title = "Bluetooth & Headset Controls",
                checked = playbackPrefs.bluetoothControlsEnabled,
                onCheckedChange = { viewModel.setBluetoothControlsEnabled(it) }
            )
        }

        MinimalSettingsGroup(title = "Notifications & Lock Screen") {
            MinimalSettingsSwitchRow(
                title = "Notification Artwork",
                checked = playbackPrefs.showNotificationArtwork,
                onCheckedChange = { viewModel.setShowNotificationArtwork(it) }
            )
            MinimalSettingsDivider(inset = false)
            MinimalSettingsSwitchRow(
                title = "Favorite Action in Notification",
                checked = playbackPrefs.showFavoriteInNotification,
                onCheckedChange = { viewModel.setShowFavoriteInNotification(it) }
            )
            MinimalSettingsDivider(inset = false)
            MinimalSettingsSwitchRow(
                title = "Lock Screen Controls",
                checked = playbackPrefs.lockScreenControlsEnabled,
                onCheckedChange = { viewModel.setLockScreenControlsEnabled(it) }
            )
            MinimalSettingsDivider(inset = false)
            MinimalSettingsRow(
                icon = Icons.Outlined.Notifications,
                title = "System Notification Settings",
                onClick = {
                    val intent = Intent().apply {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            action = Settings.ACTION_APP_NOTIFICATION_SETTINGS
                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        } else {
                            action = Settings.ACTION_APPLICATION_DETAILS_SETTINGS
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                    }
                    runCatching { context.startActivity(intent) }
                }
            )
        }
    }
}

@Composable
private fun MinimalRadioToolsSubPage(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenSubView: (MobileSheetSubView) -> Unit
) {
    val syncDiag by viewModel.syncDiagnostics.collectAsState()
    val logoState by viewModel.logoManagerState.collectAsState()

    MinimalSubPageScaffold(title = "Radio Tools", onBack = onBack) {
        MinimalSettingsGroup(title = "Station Management") {
            MinimalSettingsRow(
                icon = Icons.Outlined.HealthAndSafety,
                title = "Station Health Scanner",
                onClick = { onOpenSubView(MobileSheetSubView.HEALTH_SCANNER) }
            )
            MinimalSettingsDivider()
            MinimalSettingsRow(
                icon = Icons.Outlined.PhotoLibrary,
                title = "Station Logo Manager",
                value = if (logoState.missingCount > 0) "${logoState.missingCount} missing" else "Ready",
                onClick = { onOpenSubView(MobileSheetSubView.LOGO_MANAGER) }
            )
            MinimalSettingsDivider()
            MinimalSettingsRow(
                icon = Icons.Outlined.Sync,
                title = "Akashvani Live Sync",
                value = "${syncDiag.dynamicAirStations} live",
                onClick = { onOpenSubView(MobileSheetSubView.AKASHVANI_SYNC) }
            )
            MinimalSettingsDivider()
            MinimalSettingsRow(
                icon = Icons.Outlined.Tune,
                title = "Playback Diagnostics",
                onClick = { onOpenSubView(MobileSheetSubView.DIAGNOSTICS) }
            )
        }
    }
}

@Composable
private fun MinimalAboutSubPage(
    onBack: () -> Unit,
    onOpenWebsite: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalMobilePalette.current
    var activeLegalDialog by remember { mutableStateOf<String?>(null) }

    MinimalSubPageScaffold(title = "About Wave Radio", onBack = onBack) {
        MinimalSettingsGroup(title = "Application") {
            MinimalSettingsRow(
                icon = Icons.Outlined.Info,
                title = "Version",
                value = "1.0",
                showChevron = false,
                onClick = {}
            )
            MinimalSettingsDivider()
            MinimalSettingsRow(
                icon = Icons.Outlined.PrivacyTip,
                title = "Privacy Policy",
                onClick = { activeLegalDialog = "privacy" }
            )
            MinimalSettingsDivider()
            MinimalSettingsRow(
                icon = Icons.Outlined.Description,
                title = "Terms of Service",
                onClick = { activeLegalDialog = "terms" }
            )
            MinimalSettingsDivider()
            MinimalSettingsRow(
                icon = Icons.Outlined.HelpOutline,
                title = "Help & Feedback",
                onClick = { activeLegalDialog = "help" }
            )
            MinimalSettingsDivider()
            MinimalSettingsRow(
                icon = Icons.Outlined.Public,
                title = "Official Website",
                onClick = onOpenWebsite
            )
            MinimalSettingsDivider()
            MinimalSettingsRow(
                icon = Icons.Outlined.Share,
                title = "Share Wave Radio",
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "Listen to 1,650+ live Indian and global radio stations on Wave Radio!"
                        )
                    }
                    runCatching {
                        context.startActivity(Intent.createChooser(shareIntent, "Share Wave Radio"))
                    }
                }
            )
            MinimalSettingsDivider()
            MinimalSettingsRow(
                icon = Icons.Outlined.Info,
                title = "Open Source Licenses",
                onClick = { activeLegalDialog = "licenses" }
            )
        }
    }

    if (activeLegalDialog != null) {
        val (title, body) = when (activeLegalDialog) {
            "privacy" -> "Privacy Policy" to
                "Wave Radio stores your favorites, avatar selection, and listener preferences securely in your private Firebase account record (accessible only to your signed-in UID). Listening history for 'Suggested for you' stays locally on your device, and your Google profile photo is never modified."
            "terms" -> "Terms of Service" to
                "Wave Radio streams publicly available internet radio broadcasts directly from their respective broadcasters. Station availability and stream schedules are provided by each broadcaster."
            "help" -> "Help & Feedback" to
                "If a station stream buffers or is temporarily offline, use Radio Tools -> Station Health Scanner to verify active streams, or visit our official website for support and station requests."
            else -> "Open Source Licenses" to
                "Wave Radio is built with Jetpack Compose, AndroidX Media3 (ExoPlayer), Coil, Room, and Firebase SDKs under their respective Apache 2.0 open source licenses."
        }
        AlertDialog(
            onDismissRequest = { activeLegalDialog = null },
            containerColor = palette.surface,
            title = {
                Text(
                    text = title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.primaryText
                )
            },
            text = {
                Text(
                    text = body,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                    color = palette.secondaryText
                )
            },
            confirmButton = {
                TextButton(onClick = { activeLegalDialog = null }) {
                    Text("Close", color = palette.primaryAccent)
                }
            }
        )
    }
}

// =========================================================================
//  MINIMALIST REUSABLE SETTINGS PRIMITIVES (Apple Settings / Modern Android)
// =========================================================================

@Composable
private fun MinimalSettingsGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalMobilePalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp,
            color = palette.secondaryText,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(palette.surface),
            content = content
        )
    }
}

@Composable
private fun MinimalSettingsDivider(inset: Boolean = true) {
    val palette = LocalMobilePalette.current
    HorizontalDivider(
        color = palette.divider.copy(alpha = 0.55f),
        thickness = 0.5.dp,
        modifier = Modifier.padding(start = if (inset) 48.dp else 16.dp)
    )
}

@Composable
private fun MinimalSettingsRow(
    icon: ImageVector,
    title: String,
    value: String? = null,
    valueHighlight: Boolean = false,
    leadingValueDotColor: Color? = null,
    showChevron: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMobilePalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(enabled = showChevron, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = palette.secondaryText,
            modifier = Modifier.size(19.dp)
        )
        Spacer(modifier = Modifier.width(13.dp))
        Text(
            text = title,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = palette.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (leadingValueDotColor != null) {
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(leadingValueDotColor)
            )
            Spacer(modifier = Modifier.width(7.dp))
        }
        if (!value.isNullOrBlank()) {
            Text(
                text = value,
                fontSize = 13.5.sp,
                fontWeight = if (valueHighlight) FontWeight.SemiBold else FontWeight.Normal,
                color = if (valueHighlight) palette.primaryAccent else palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showChevron) {
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = palette.secondaryText.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun MinimalSettingsSwitchRow(
    icon: ImageVector? = null,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalMobilePalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.secondaryText,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(13.dp))
        }
        Text(
            text = title,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Medium,
            color = palette.primaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.onAccent,
                checkedTrackColor = palette.primaryAccent,
                uncheckedTrackColor = palette.surfaceSubtle,
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun MinimalSelectableOptionRow(
    icon: ImageVector? = null,
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalMobilePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) palette.primaryAccent else palette.secondaryText,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(13.dp))
        }
        Text(
            text = title,
            fontSize = 14.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) palette.primaryAccent else palette.primaryText,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Selected",
                tint = palette.primaryAccent,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun MinimalAccentOptionRow(
    label: String,
    swatchColor: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalMobilePalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(swatchColor)
        )
        Spacer(modifier = Modifier.width(13.dp))
        Text(
            text = label,
            fontSize = 14.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) palette.primaryAccent else palette.primaryText,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Selected",
                tint = palette.primaryAccent,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

private fun copyProfilePhotoToInternalStorage(context: Context, sourceUri: Uri): Uri? {
    return try {
        val outFile = File(context.filesDir, "user_profile_photo_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(outFile).use { output ->
                input.copyTo(output)
            }
        }
        Uri.fromFile(outFile)
    } catch (_: Exception) {
        null
    }
}
