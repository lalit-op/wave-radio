package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CyberTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StationSyncDashboardCard(
    viewModel: MainViewModel,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val diagnostics by viewModel.syncDiagnostics.collectAsState()

    val formattedLastSync = remember(diagnostics.lastAirSyncAt) {
        if (diagnostics.lastAirSyncAt <= 0L) {
            "Not yet synced"
        } else {
            val fmt = SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.getDefault())
            fmt.format(Date(diagnostics.lastAirSyncAt))
        }
    }

    val formattedFailureTime = remember(diagnostics.lastPlaybackFailureAt) {
        if (diagnostics.lastPlaybackFailureAt <= 0L) {
            ""
        } else {
            val fmt = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
            fmt.format(Date(diagnostics.lastPlaybackFailureAt))
        }
    }

    val httpBadgeText = when {
        diagnostics.lastAirHttpCode in 200..299 -> "HTTP ${diagnostics.lastAirHttpCode}"
        diagnostics.lastAirHttpCode > 0 -> "HTTP ${diagnostics.lastAirHttpCode}"
        diagnostics.lastAirSyncAt > 0L -> "Cached"
        else -> null
    }
    val httpBadgeColor = when {
        diagnostics.lastAirHttpCode in 200..299 -> Color(0xFF00E676)
        diagnostics.lastAirHttpCode > 0 -> Color(0xFFFF5252)
        else -> Color(0xFFFFB74D)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("station_sync_dashboard_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Live Akashvani Sync Status Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x10FFFFFF))
                .border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (diagnostics.isSyncingAir) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = accentColor
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = "Akashvani Live Sync",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = if (diagnostics.isSyncingAir) "Syncing Akashvani..." else "Akashvani Live Feed",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Last sync: $formattedLastSync",
                        fontSize = 11.sp,
                        color = CyberTheme.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (diagnostics.airUpstreamCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF00E676).copy(alpha = 0.15f))
                            .border(1.dp, Color(0xFF00E676).copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "${diagnostics.airUpstreamCount} Live AIR",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF00E676)
                        )
                    }
                }
                if (httpBadgeText != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(httpBadgeColor.copy(alpha = 0.14f))
                            .border(1.dp, httpBadgeColor.copy(alpha = 0.42f), RoundedCornerShape(7.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                            .testTag("air_http_status_badge")
                    ) {
                        Text(
                            text = httpBadgeText,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = httpBadgeColor
                        )
                    }
                }
            }
        }

        // Live Akashvani Fetch & Playback Diagnostics Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x0DFFFFFF))
                .border(1.dp, Color(0x1CFFFFFF), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("air_live_diagnostics_panel"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "AKASHVANI STREAM DIAGNOSTICS",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                color = Color(0xFF00E5FF)
            )

            // Latest Fetched AIR URL
            if (diagnostics.lastFetchedAirUrl.isNotBlank()) {
                val epgTag = if (diagnostics.lastFetchedAirEpgId.isNotBlank()) {
                    " (EPG #${diagnostics.lastFetchedAirEpgId})"
                } else {
                    ""
                }
                Text(
                    text = "Latest fetched AIR: ${diagnostics.lastFetchedAirStationName}$epgTag",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = diagnostics.lastFetchedAirUrl,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFF7DD3FC),
                    lineHeight = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("air_latest_fetched_url")
                )
            } else {
                Text(
                    text = "Latest fetched AIR URL: Play any AIR station or tap Refresh AIR",
                    fontSize = 11.sp,
                    color = CyberTheme.TextMuted
                )
            }

            // HTTP Sync Error (if any)
            if (!diagnostics.lastAirSyncError.isNullOrBlank()) {
                HorizontalDivider(color = Color(0x16FFFFFF), modifier = Modifier.padding(vertical = 2.dp))
                Text(
                    text = "Sync HTTP Error: ${diagnostics.lastAirSyncError}",
                    fontSize = 11.sp,
                    color = Color(0xFFFFB74D),
                    lineHeight = 15.sp,
                    modifier = Modifier.testTag("air_sync_http_error")
                )
            }

            // Last Playback Failure Reason (if any)
            HorizontalDivider(color = Color(0x16FFFFFF), modifier = Modifier.padding(vertical = 2.dp))
            if (diagnostics.lastPlaybackFailureReason.isNotBlank()) {
                val timeSuffix = if (formattedFailureTime.isNotBlank()) " • $formattedFailureTime" else ""
                Text(
                    text = "Last Playback Failure (${diagnostics.lastPlaybackFailureStation}$timeSuffix)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFF8A65),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = diagnostics.lastPlaybackFailureReason,
                    fontSize = 11.sp,
                    color = Color(0xFFFFCDD2),
                    lineHeight = 15.sp,
                    modifier = Modifier.testTag("air_playback_failure_reason")
                )
                if (diagnostics.lastPlaybackFailureUrl.isNotBlank()) {
                    Text(
                        text = diagnostics.lastPlaybackFailureUrl,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFFB0BEC5),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = "Playback health: No stream playback failures recorded",
                    fontSize = 11.sp,
                    color = Color(0xFF80CBC4)
                )
            }
        }

        // Primary 3-column summary pills (Total, Verified, Dynamic AIR)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricPill(
                label = "Total Unique",
                value = diagnostics.totalUniqueStations.toString(),
                tint = accentColor,
                modifier = Modifier.weight(1f)
            )
            MetricPill(
                label = "Verified",
                value = diagnostics.verifiedWorkingStations.toString(),
                tint = Color(0xFF00E676),
                modifier = Modifier.weight(1f)
            )
            MetricPill(
                label = "Dynamic AIR",
                value = diagnostics.dynamicAirStations.toString(),
                tint = Color(0xFF00E5FF),
                modifier = Modifier.weight(1f)
            )
        }

        // Detailed real counts table
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x0BFFFFFF))
                .border(1.dp, Color(0x16FFFFFF), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            DiagnosticCountRow("Existing stations retained", diagnostics.existingRetained.toString(), Color.White)
            DiagnosticCountRow("Newly imported stations", diagnostics.newlyImported.toString(), Color(0xFF7DD3FC))
            DiagnosticCountRow("Duplicate stations merged", diagnostics.duplicatesMerged.toString(), Color(0xFFC4B5FD))
            DiagnosticCountRow("Broken URLs repaired", diagnostics.brokenUrlsRepaired.toString(), Color(0xFF00E676))
            HorizontalDivider(color = Color(0x16FFFFFF), modifier = Modifier.padding(vertical = 2.dp))
            DiagnosticCountRow("Verified working streams", diagnostics.verifiedWorkingStations.toString(), Color(0xFF00E676))
            DiagnosticCountRow("Unverified streams", diagnostics.unverifiedStations.toString(), Color(0xFFFFD54F))
            DiagnosticCountRow("Temporarily unavailable", diagnostics.temporarilyUnavailableStations.toString(), Color(0xFFFF8A65))
        }

        // Batch verification progress note if active or recently finished
        if (diagnostics.verificationProgressText.isNotBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x12FFFFFF))
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                if (diagnostics.isVerifyingBatch) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = accentColor
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF00E676),
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = diagnostics.verificationProgressText,
                    fontSize = 11.sp,
                    color = Color(0xFFDCE4F5),
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Action Buttons (min 48dp height for accessibility)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { viewModel.refreshAkashvaniNow() },
                enabled = !diagnostics.isSyncingAir,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("refresh_air_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color.White,
                    disabledContainerColor = accentColor.copy(alpha = 0.35f)
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh AIR stations",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (diagnostics.isSyncingAir) "Syncing..." else "Refresh AIR",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }

            OutlinedButton(
                onClick = { viewModel.verifyStationBatch(25) },
                enabled = !diagnostics.isVerifyingBatch,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("verify_batch_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.HealthAndSafety,
                    contentDescription = "Verify stream batch",
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (diagnostics.isVerifyingBatch) "Checking..." else "Check 25",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        // Source attribution note
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Radio,
                contentDescription = null,
                tint = CyberTheme.TextMuted,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = "Pre-play 60s AIR cache • Auto-syncs every 15m • Force-refresh on failure",
                fontSize = 10.5.sp,
                color = CyberTheme.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MetricPill(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.10f))
            .border(1.dp, tint.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontSize = 17.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            color = tint
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFFD0D6E4),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DiagnosticCountRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = Color(0xFFC2C8D8),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            color = valueColor
        )
    }
}
