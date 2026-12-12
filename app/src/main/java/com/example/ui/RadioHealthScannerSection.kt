package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.scanner.ConcurrencyProfile
import com.example.scanner.ScanMode
import com.example.scanner.ScanTarget
import com.example.scanner.ScheduleInterval
import com.example.ui.theme.CyberTheme
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun RadioHealthScannerSection(
    viewModel: MainViewModel,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val state by viewModel.scannerState.collectAsState()
    val allStations by viewModel.stations.collectAsState()

    var showSelectStationsDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }

    val scanCategories = remember {
        listOf(
            "All India Radio", "Bollywood", "Hindi", "FM Radio", "Music", "Punjabi",
            "English", "Regional Radio", "Tamil", "Telugu", "Malayalam", "Marathi",
            "Bengali", "Gujarati", "Kannada", "Bhojpuri", "Retro Music",
            "Devotional", "Classical", "Artist Radio", "International", "News", "Community Radio"
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("radio_health_scanner_section"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Live Progress & Real-Time Scanning Dashboard Banner
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0x12FFFFFF))
                .border(
                    1.dp,
                    if (state.isRunning) accentColor.copy(alpha = 0.5f) else Color(0x1EFFFFFF),
                    RoundedCornerShape(16.dp)
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    state.isRunning -> Color(0xFF00E676)
                                    state.isPaused || state.hasResumableQueue -> Color(0xFFFFD54F)
                                    else -> accentColor
                                }
                            )
                    )
                    Text(
                        text = state.statusBanner,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${state.overallProgressPercent}%",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    color = accentColor
                )
            }

            LinearProgressIndicator(
                progress = { state.overallProgressPercent / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = accentColor,
                trackColor = Color(0x1EFFFFFF)
            )

            // Speed, ETA, Active Workers Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Speed: ${String.format(Locale.US, "%.1f", state.stationsPerMinute)} st/min",
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFFC2CAE0)
                )
                Text(
                    text = "ETA: ${formatEta(state.estimatedRemainingSeconds)}",
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFFC2CAE0)
                )
                Text(
                    text = "${state.effectiveConcurrency}x parallel",
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = accentColor
                )
            }

            if (state.throttleNote.isNotBlank()) {
                Text(
                    text = state.throttleNote,
                    fontSize = 10.5.sp,
                    color = Color(0xFFFFB74D)
                )
            }

            // Live 8-metric grid (2 rows of 4)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScannerStatTile("Total", state.totalStations, Color.White, Modifier.weight(1f))
                ScannerStatTile("Scanned", state.stationsScanned, accentColor, Modifier.weight(1f))
                ScannerStatTile("Remaining", state.remainingStations, Color(0xFFB0BEC5), Modifier.weight(1f))
                ScannerStatTile("Working", state.workingStations, Color(0xFF00E676), Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScannerStatTile("Unstable", state.unstableStations, Color(0xFFFFD54F), Modifier.weight(1f))
                ScannerStatTile("Failed", state.failedStations, Color(0xFFFF5252), Modifier.weight(1f))
                ScannerStatTile("Unverified", state.unverifiedStations, Color(0xFF90CAF9), Modifier.weight(1f))
                ScannerStatTile("Repaired", state.repairedStations, Color(0xFF00E5FF), Modifier.weight(1f))
            }

            // Currently Scanning Active Streams List
            if (state.activeScans.isNotEmpty()) {
                HorizontalDivider(color = Color(0x16FFFFFF))
                Text(
                    text = "CURRENTLY SCANNING (${state.activeScans.size}) • SILENT ENGINE",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF00E5FF),
                    letterSpacing = 0.6.sp
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.activeScans.forEach { probe ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x0EFFFFFF))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = probe.stationName,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${probe.phase}${if (probe.bufferingEvents > 0) " • ${probe.bufferingEvents} buf" else ""}",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = accentColor
                                )
                            }
                            LinearProgressIndicator(
                                progress = {
                                    if (probe.targetPlaybackSeconds > 0) {
                                        (probe.elapsedPlaybackSeconds.toFloat() / probe.targetPlaybackSeconds).coerceIn(0f, 1f)
                                    } else {
                                        0f
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = Color(0xFF00E5FF),
                                trackColor = Color(0x1AFFFFFF)
                            )
                        }
                    }
                }
            }
        }

        // 2. Primary Action Controls (Start / Pause / Resume / Stop)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!state.isRunning) {
                Button(
                    onClick = {
                        if (state.settings.target == ScanTarget.SELECTED_STATIONS) {
                            showSelectStationsDialog = true
                        } else {
                            viewModel.startHealthScan()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("scanner_start_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Start Scan", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }

                if (state.hasResumableQueue || state.isPaused) {
                    OutlinedButton(
                        onClick = { viewModel.resumeHealthScan() },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("scanner_resume_button"),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, Color(0xFF00E676).copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color(0xFF00E676), modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Resume", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF00E676))
                    }
                }
            } else {
                OutlinedButton(
                    onClick = { viewModel.pauseHealthScan() },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("scanner_pause_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFFFFD54F).copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Default.Pause, contentDescription = null, tint = Color(0xFFFFD54F), modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Pause", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFFD54F))
                }
            }

            if (state.isRunning || state.isPaused || state.hasResumableQueue) {
                OutlinedButton(
                    onClick = { viewModel.stopHealthScan() },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("scanner_stop_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFFFF5252).copy(alpha = 0.6f)),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Default.Stop, contentDescription = "Stop Scan", tint = Color(0xFFFF5252), modifier = Modifier.size(18.dp))
                }
            }
        }

        // Secondary Controls Row (Retry Failed / Scan History / Export / Clear History)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactScannerActionChip(
                label = "Retry Failed",
                icon = Icons.Default.Replay,
                accentColor = accentColor,
                modifier = Modifier
                    .weight(1f)
                    .testTag("scanner_retry_failed_button"),
                onClick = { viewModel.retryFailedHealthScan() }
            )
            CompactScannerActionChip(
                label = "Scan History",
                icon = Icons.Default.History,
                accentColor = accentColor,
                modifier = Modifier
                    .weight(1f)
                    .testTag("scanner_history_button"),
                onClick = { showHistoryDialog = true }
            )
            CompactScannerActionChip(
                label = "Export",
                icon = Icons.Default.Download,
                accentColor = accentColor,
                modifier = Modifier
                    .weight(1f)
                    .testTag("scanner_export_button"),
                onClick = { showExportDialog = true }
            )
        }

        HorizontalDivider(color = Color(0x14FFFFFF))

        // 3. Scanning Mode Selector (Quick 45s / Standard 60s / Deep 120s / Custom)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Scanning Mode", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(
                    text = "${state.settings.effectiveDurationSeconds()}s / station",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScanMode.entries.forEach { mode ->
                    val selected = state.settings.mode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) accentColor.copy(alpha = 0.22f) else Color(0x0CFFFFFF))
                            .border(if (selected) 1.5.dp else 1.dp, if (selected) accentColor else Color(0x18FFFFFF), RoundedCornerShape(12.dp))
                            .clickable { viewModel.setScannerMode(mode) }
                            .padding(horizontal = 4.dp, vertical = 8.dp)
                            .testTag("scan_mode_${mode.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = mode.label.removeSuffix(" Scan"),
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (selected) Color.White else Color(0xFFB8C0D4),
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                            Text(
                                text = if (mode == ScanMode.CUSTOM) "${state.settings.customDurationSeconds}s" else "${mode.defaultDurationSeconds}s",
                                fontSize = 9.5.sp,
                                color = if (selected) accentColor else CyberTheme.TextMuted,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }

            Text(
                text = state.settings.mode.description,
                fontSize = 11.sp,
                color = CyberTheme.TextMuted
            )

            if (state.settings.mode == ScanMode.CUSTOM) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Custom verification duration", fontSize = 11.5.sp, color = Color(0xFFC8D0E4))
                        Text(
                            text = "${state.settings.customDurationSeconds}s",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = accentColor
                        )
                    }
                    Slider(
                        value = state.settings.customDurationSeconds.toFloat(),
                        onValueChange = { viewModel.setScannerCustomDuration((it / 5f).roundToInt() * 5) },
                        valueRange = 15f..240f,
                        colors = SliderDefaults.colors(
                            thumbColor = accentColor,
                            activeTrackColor = accentColor,
                            inactiveTrackColor = Color(0x24FFFFFF)
                        )
                    )
                }
            }
        }

        HorizontalDivider(color = Color(0x14FFFFFF))

        // 4. Scan Scope / Target Presets (All 7 required options)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Scan Target", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ScanTarget.entries.forEach { target ->
                    val selected = state.settings.target == target
                    Surface(
                        onClick = {
                            viewModel.setScannerTarget(target)
                            if (target == ScanTarget.SELECTED_STATIONS) {
                                showSelectStationsDialog = true
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) accentColor.copy(alpha = 0.22f) else Color(0x0EFFFFFF),
                        border = BorderStroke(1.dp, if (selected) accentColor else Color(0x1CFFFFFF)),
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .testTag("scan_target_${target.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = target.label,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else Color(0xFFC2C8D8)
                            )
                        }
                    }
                }
            }

            if (state.settings.target == ScanTarget.BY_CATEGORY) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    scanCategories.forEach { cat ->
                        val activeCat = state.settings.selectedCategory == cat
                        Surface(
                            onClick = { viewModel.setScannerCategory(cat) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (activeCat) Color(0xFF00E5FF).copy(alpha = 0.2f) else Color(0x0AFFFFFF),
                            border = BorderStroke(1.dp, if (activeCat) Color(0xFF00E5FF) else Color(0x16FFFFFF))
                        ) {
                            Text(
                                text = cat,
                                fontSize = 11.sp,
                                fontWeight = if (activeCat) FontWeight.Bold else FontWeight.Normal,
                                color = if (activeCat) Color.White else CyberTheme.TextMuted,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = Color(0x14FFFFFF))

        // 5. Parallel Concurrency Mode
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Parallel Concurrency", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(
                    text = state.settings.concurrencyProfile.subtitle,
                    fontSize = 11.sp,
                    color = accentColor,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ConcurrencyProfile.entries.forEach { profile ->
                    val selected = state.settings.concurrencyProfile == profile
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) accentColor.copy(alpha = 0.22f) else Color(0x0CFFFFFF))
                            .border(1.dp, if (selected) accentColor else Color(0x18FFFFFF), RoundedCornerShape(12.dp))
                            .clickable { viewModel.setScannerConcurrency(profile) }
                            .padding(horizontal = 4.dp, vertical = 8.dp)
                            .testTag("concurrency_${profile.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = profile.label.replace("Battery Saver", "Saver"),
                                fontSize = 10.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.White else Color(0xFFB8C0D4),
                                maxLines = 1
                            )
                            Text(
                                text = "${profile.maxConcurrent}x",
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = if (selected) accentColor else CyberTheme.TextMuted
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = Color(0x14FFFFFF))

        // 6. Automatic Scheduled Scanning & Wi-Fi Only Toggle
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Automatic Incremental Schedule", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScheduleInterval.entries.forEach { interval ->
                    val selected = state.settings.scheduleInterval == interval
                    Surface(
                        onClick = { viewModel.setScannerSchedule(interval) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) accentColor.copy(alpha = 0.22f) else Color(0x0CFFFFFF),
                        border = BorderStroke(1.dp, if (selected) accentColor else Color(0x18FFFFFF))
                    ) {
                        Text(
                            text = interval.label,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else Color(0xFFB8C0D4),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0x0CFFFFFF))
                    .border(1.dp, Color(0x16FFFFFF), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Wifi, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                    Column {
                        Text("Scan on Wi-Fi Only", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(
                            text = "Saves mobile data & pauses automatically off Wi-Fi",
                            fontSize = 10.5.sp,
                            color = CyberTheme.TextMuted
                        )
                    }
                }
                Switch(
                    checked = state.settings.wifiOnly,
                    onCheckedChange = { viewModel.setScannerWifiOnly(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = accentColor
                    ),
                    modifier = Modifier.testTag("scanner_wifi_only_switch")
                )
            }

            // Quick Clear History action link if history exists
            if (state.history.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Surface(
                        onClick = { viewModel.clearHealthScanHistory() },
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0x10FF5252),
                        border = BorderStroke(1.dp, Color(0x33FF5252)),
                        modifier = Modifier.testTag("scanner_clear_history_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = Color(0xFFFF8A80), modifier = Modifier.size(14.dp))
                            Text("Clear Scan History", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFFF8A80))
                        }
                    }
                }
            }
        }
    }

    if (showSelectStationsDialog) {
        SelectedStationsScanDialog(
            stations = allStations,
            accentColor = accentColor,
            onDismiss = { showSelectStationsDialog = false },
            onStartSelectedScan = { ids ->
                showSelectStationsDialog = false
                viewModel.startHealthScan(
                    target = ScanTarget.SELECTED_STATIONS,
                    selectedStationIds = ids
                )
            }
        )
    }

    if (showExportDialog) {
        ExportHealthReportDialog(
            accentColor = accentColor,
            onBuildContent = { fmt, filter -> viewModel.buildHealthExportContent(fmt, filter) },
            onDismiss = { showExportDialog = false }
        )
    }

    if (showHistoryDialog) {
        ScanHistoryAndDetailsDialog(
            history = state.history,
            records = state.records,
            accentColor = accentColor,
            onClearHistory = { viewModel.clearHealthScanHistory() },
            onDismiss = { showHistoryDialog = false }
        )
    }
}

@Composable
private fun ScannerStatTile(
    label: String,
    value: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.09f))
            .border(1.dp, color.copy(alpha = 0.24f), RoundedCornerShape(10.dp))
            .padding(horizontal = 4.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value.toString(),
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            color = color
        )
        Text(
            text = label,
            fontSize = 9.5.sp,
            color = Color(0xFFC8D0E2),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactScannerActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color(0x12FFFFFF),
        border = BorderStroke(1.dp, Color(0x22FFFFFF)),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatEta(seconds: Long): String {
    if (seconds <= 0L) return "--:--"
    val hrs = seconds / 3600L
    val mins = (seconds % 3600L) / 60L
    val secs = seconds % 60L
    return if (hrs > 0L) {
        String.format(Locale.US, "%dh %02dm", hrs, mins)
    } else {
        String.format(Locale.US, "%02dm %02ds", mins, secs)
    }
}
