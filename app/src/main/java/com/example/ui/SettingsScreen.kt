package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.ui.settings.AboutWaveRadioPage
import com.example.ui.settings.AccountCloudSettingsPage
import com.example.ui.settings.AdvancedDiagnosticsSettingsPage
import com.example.ui.settings.AppearanceSettingsPage
import com.example.ui.settings.AudioPlaybackSettingsPage
import com.example.ui.settings.DedicatedAkashvaniSyncPage
import com.example.ui.settings.DedicatedHealthScannerPage
import com.example.ui.settings.DedicatedLogoManagerPage
import com.example.ui.settings.NotificationsMediaSettingsPage
import com.example.ui.settings.RadioManagementSettingsPage
import com.example.ui.settings.SettingsDestination
import com.example.ui.settings.SettingsHomeScreen
import com.example.ui.settings.StoragePerformanceSettingsPage
import com.example.ui.theme.CyberTheme

/**
 * Reorganized Wave Radio Settings host.
 * Provides a clean, compact Settings homepage with functional search and
 * dedicated subpages for all 8 categories + full-screen Radio Management tools.
 */
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenWebsite: () -> Unit
) {
    val accentId by viewModel.accentColorId.collectAsState()
    val accentColor = CyberTheme.getAccentColor(accentId)

    var currentDestinationName by rememberSaveable { mutableStateOf(SettingsDestination.HOME.name) }
    val currentDestination = rememberSaveable(currentDestinationName) {
        runCatching { SettingsDestination.valueOf(currentDestinationName) }
            .getOrDefault(SettingsDestination.HOME)
    }

    val navigateUp: () -> Unit = {
        val parent = currentDestination.parent
        if (parent != null) {
            currentDestinationName = parent.name
        } else {
            onBack()
        }
    }

    BackHandler(enabled = currentDestination != SettingsDestination.HOME) {
        navigateUp()
    }

    AnimatedContent(
        targetState = currentDestination,
        transitionSpec = {
            if (targetState.parent == initialState) {
                (slideInHorizontally { it / 4 } + fadeIn()).togetherWith(fadeOut())
            } else {
                (slideInHorizontally { -it / 4 } + fadeIn()).togetherWith(fadeOut())
            }
        },
        label = "settings_navigation_transition"
    ) { destination ->
        when (destination) {
            SettingsDestination.HOME -> SettingsHomeScreen(
                viewModel = viewModel,
                accentColor = accentColor,
                onBack = onBack,
                onNavigate = { target -> currentDestinationName = target.name }
            )
            SettingsDestination.APPEARANCE -> AppearanceSettingsPage(
                viewModel = viewModel,
                accentColor = accentColor,
                onBack = navigateUp
            )
            SettingsDestination.AUDIO_PLAYBACK -> AudioPlaybackSettingsPage(
                viewModel = viewModel,
                accentColor = accentColor,
                onBack = navigateUp
            )
            SettingsDestination.NOTIFICATIONS_MEDIA -> NotificationsMediaSettingsPage(
                viewModel = viewModel,
                accentColor = accentColor,
                onBack = navigateUp
            )
            SettingsDestination.RADIO_MANAGEMENT -> RadioManagementSettingsPage(
                viewModel = viewModel,
                accentColor = accentColor,
                onBack = navigateUp,
                onNavigate = { target -> currentDestinationName = target.name }
            )
            SettingsDestination.TOOL_HEALTH_SCANNER -> DedicatedHealthScannerPage(
                viewModel = viewModel,
                accentColor = accentColor,
                onBack = navigateUp
            )
            SettingsDestination.TOOL_LOGO_MANAGER -> DedicatedLogoManagerPage(
                viewModel = viewModel,
                accentColor = accentColor,
                onBack = navigateUp
            )
            SettingsDestination.TOOL_AKASHVANI_SYNC -> DedicatedAkashvaniSyncPage(
                viewModel = viewModel,
                accentColor = accentColor,
                onBack = navigateUp
            )
            SettingsDestination.ACCOUNT_CLOUD -> AccountCloudSettingsPage(
                viewModel = viewModel,
                accentColor = accentColor,
                onBack = navigateUp
            )
            SettingsDestination.STORAGE_PERFORMANCE -> StoragePerformanceSettingsPage(
                viewModel = viewModel,
                accentColor = accentColor,
                onBack = navigateUp
            )
            SettingsDestination.ADVANCED_DIAGNOSTICS -> AdvancedDiagnosticsSettingsPage(
                viewModel = viewModel,
                accentColor = accentColor,
                onBack = navigateUp,
                onNavigate = { target -> currentDestinationName = target.name }
            )
            SettingsDestination.ABOUT -> AboutWaveRadioPage(
                viewModel = viewModel,
                accentColor = accentColor,
                onBack = navigateUp,
                onOpenWebsite = onOpenWebsite
            )
        }
    }
}
