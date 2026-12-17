package com.example.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.firebase.UserAuthState
import com.example.ui.MainViewModel
import com.example.ui.theme.CyberTheme

/**
 * Clean, categorized Settings Homepage with functional instant search
 * across all individual settings and direct navigation to each category subpage.
 */
@Composable
fun SettingsHomeScreen(
    viewModel: MainViewModel,
    accentColor: Color,
    onBack: () -> Unit,
    onNavigate: (SettingsDestination) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current

    val playbackPrefs by viewModel.playbackPreferences.collectAsState()
    val syncDiagnostics by viewModel.syncDiagnostics.collectAsState()
    val logoState by viewModel.logoManagerState.collectAsState()
    val authState by viewModel.userAuthState.collectAsState()
    val sessionDiag by viewModel.sessionDiagnostics.collectAsState()
    val stations by viewModel.stations.collectAsState()
    val accentId by viewModel.accentColorId.collectAsState()

    val searchResults = remember(searchQuery) {
        SettingsSearchIndex.search(searchQuery)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberTheme.AppBackground)
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Top Bar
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
                    .testTag("settings_back_button")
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
                    text = "Settings",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
                Text(
                    text = "Organized preferences & live radio tools",
                    fontSize = 11.5.sp,
                    color = CyberTheme.TextMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Functional Settings Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_search_input"),
            placeholder = {
                Text(
                    text = "Search settings (notification, scanner, AIR, logos...)",
                    fontSize = 13.sp,
                    color = CyberTheme.TextMuted
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search settings",
                    tint = if (searchQuery.isNotEmpty()) accentColor else CyberTheme.TextMuted
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = {
                        searchQuery = ""
                        focusManager.clearFocus()
                    }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search",
                            tint = Color.White
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color(0xFF101322),
                unfocusedContainerColor = Color(0xFF101322),
                focusedBorderColor = accentColor,
                unfocusedBorderColor = Color(0x22FFFFFF),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                cursorColor = accentColor
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() })
        )

        Spacer(modifier = Modifier.height(14.dp))

        if (searchQuery.isNotBlank()) {
            if (searchResults.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No settings found for \"$searchQuery\"",
                        color = CyberTheme.TextMuted,
                        fontSize = 13.5.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(searchResults, key = { it.id }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(CyberTheme.CardBackground)
                                .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(16.dp))
                                .clickable {
                                    focusManager.clearFocus()
                                    onNavigate(entry.destination)
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("settings_search_result_${entry.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = entry.subtitle,
                                    fontSize = 11.5.sp,
                                    color = CyberTheme.TextMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = entry.categoryLabel.uppercase(),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accentColor,
                                    letterSpacing = 0.7.sp
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Open ${entry.title}",
                                tint = CyberTheme.TextMuted
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(SettingsSearchIndex.topLevelCategories, key = { it.destination.name }) { category ->
                    val dynamicSummary = when (category.destination) {
                        SettingsDestination.APPEARANCE ->
                            "Accent: ${accentId.replaceFirstChar { it.uppercase() }} • Compact: ${if (playbackPrefs.compactStationCards) "On" else "Off"}"
                        SettingsDestination.AUDIO_PLAYBACK ->
                            "Quality: ${playbackPrefs.audioQuality} • Auto-Reconnect: ${if (playbackPrefs.autoReconnectEnabled) "On" else "Off"}"
                        SettingsDestination.NOTIFICATIONS_MEDIA ->
                            "Persistent on failure: ${if (playbackPrefs.persistentSessionOnFailure) "Enabled" else "Off"} • Artwork: ${if (playbackPrefs.showNotificationArtwork) "On" else "Off"}"
                        SettingsDestination.RADIO_MANAGEMENT ->
                            "${stations.size} stations • ${syncDiagnostics.verifiedWorkingStations} verified • ${logoState.correctCount} logos"
                        SettingsDestination.ACCOUNT_CLOUD ->
                            when (val s = authState) {
                                is UserAuthState.SignedIn -> "Signed in as ${s.displayName.ifBlank { s.email }}"
                                else -> "Not signed in • Tap to enable Cloud Sync"
                            }
                        SettingsDestination.STORAGE_PERFORMANCE ->
                            "Logo cache & temporary storage management"
                        SettingsDestination.ADVANCED_DIAGNOSTICS ->
                            "Session: ${sessionDiag.playbackState.displayLabel} • Switches: ${sessionDiag.stationSwitchCount}"
                        SettingsDestination.ABOUT ->
                            "Wave Radio v1.0 • Website, Share & Licenses"
                        else -> category.subtitle
                    }

                    SettingsCategoryCard(
                        meta = category,
                        dynamicSubtitle = dynamicSummary,
                        onClick = { onNavigate(category.destination) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCategoryCard(
    meta: SettingsCategoryMeta,
    dynamicSubtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CyberTheme.CardBackground)
            .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag("settings_category_${meta.destination.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(meta.badgeColor.copy(alpha = 0.16f))
                .border(1.dp, meta.badgeColor.copy(alpha = 0.45f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = meta.icon,
                contentDescription = meta.title,
                tint = meta.badgeColor,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = meta.title,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = dynamicSubtitle,
                fontSize = 11.5.sp,
                color = CyberTheme.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Open ${meta.title}",
            tint = CyberTheme.TextMuted
        )
    }
}
