package com.example.ui

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Station
import com.example.scanner.ExportFilter
import com.example.scanner.ExportFormat
import com.example.scanner.HealthScanStatus
import com.example.scanner.ScanSessionSummary
import com.example.scanner.StationHealthRecord
import com.example.ui.theme.CyberTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SelectedStationsScanDialog(
    stations: List<Station>,
    accentColor: Color,
    onDismiss: () -> Unit,
    onStartSelectedScan: (Set<Int>) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(setOf<Int>()) }

    val visibleStations = remember(stations, query) {
        val q = query.trim()
        val list = if (q.isEmpty()) stations else stations.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.category.contains(q, ignoreCase = true) ||
                it.location.contains(q, ignoreCase = true)
        }
        list.take(150)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CyberTheme.CardBackground,
        titleContentColor = Color.White,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Select Stations to Scan", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${selectedIds.size} selected",
                        fontSize = 11.sp,
                        color = accentColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = CyberTheme.TextMuted)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Filter by name, category, city...", fontSize = 12.sp, color = CyberTheme.TextMuted) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = accentColor) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentColor,
                        unfocusedBorderColor = Color(0x26FFFFFF),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 310.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(visibleStations, key = { it.id }) { st ->
                        val checked = st.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (checked) accentColor.copy(alpha = 0.14f) else Color(0x0CFFFFFF))
                                .border(
                                    1.dp,
                                    if (checked) accentColor.copy(alpha = 0.5f) else Color(0x16FFFFFF),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    selectedIds = if (checked) selectedIds - st.id else selectedIds + st.id
                                }
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = if (checked) "Selected" else "Not selected",
                                tint = if (checked) accentColor else CyberTheme.TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = st.name,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${st.category} • ${st.location}",
                                    fontSize = 10.5.sp,
                                    color = CyberTheme.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onStartSelectedScan(selectedIds) },
                enabled = selectedIds.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.White),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("start_selected_stations_scan_button")
            ) {
                Text("Scan (${selectedIds.size})", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = CyberTheme.TextMuted)
            }
        }
    )
}

@Composable
fun ExportHealthReportDialog(
    accentColor: Color,
    onBuildContent: (ExportFormat, ExportFilter) -> String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedFormat by remember { mutableStateOf(ExportFormat.JSON) }
    var selectedFilter by remember { mutableStateOf(ExportFilter.ALL) }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            try {
                val content = onBuildContent(ExportFormat.JSON, selectedFilter)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "JSON health report saved", Toast.LENGTH_SHORT).show()
                onDismiss()
            } catch (e: Exception) {
                Toast.makeText(context, "Export failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val content = onBuildContent(ExportFormat.CSV, selectedFilter)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(context, "CSV health report saved", Toast.LENGTH_SHORT).show()
                onDismiss()
            } catch (e: Exception) {
                Toast.makeText(context, "Export failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CyberTheme.CardBackground,
        titleContentColor = Color.White,
        title = {
            Text("Export Health Report", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Format", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportFormat.entries.forEach { fmt ->
                        val active = selectedFormat == fmt
                        Surface(
                            onClick = { selectedFormat = fmt },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) accentColor.copy(alpha = 0.22f) else Color(0x0EFFFFFF),
                            border = BorderStroke(1.dp, if (active) accentColor else Color(0x20FFFFFF)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = fmt.label,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.White else CyberTheme.TextMuted
                                )
                            }
                        }
                    }
                }

                Text("Include Stations", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExportFilter.entries.forEach { filter ->
                        val active = selectedFilter == filter
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) accentColor.copy(alpha = 0.18f) else Color(0x0CFFFFFF))
                                .border(1.dp, if (active) accentColor else Color(0x18FFFFFF), RoundedCornerShape(10.dp))
                                .clickable { selectedFilter = filter }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = filter.label,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color.White else Color(0xFFC2C8D8)
                            )
                            if (active) {
                                Text("●", fontSize = 11.sp, color = accentColor)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val content = onBuildContent(selectedFormat, selectedFilter)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = selectedFormat.mimeType
                            putExtra(Intent.EXTRA_SUBJECT, "Wave Radio Health Report (${selectedFilter.label})")
                            putExtra(Intent.EXTRA_TEXT, content)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share Health Report"))
                        onDismiss()
                    },
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, tint = accentColor, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Share", fontSize = 12.sp, color = Color.White)
                }

                Button(
                    onClick = {
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                        val fileName = "wave_radio_health_${selectedFilter.name.lowercase()}_$stamp.${selectedFormat.extension}"
                        if (selectedFormat == ExportFormat.JSON) {
                            saveJsonLauncher.launch(fileName)
                        } else {
                            saveCsvLauncher.launch(fileName)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("export_save_file_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Save ${selectedFormat.label}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = CyberTheme.TextMuted)
            }
        }
    )
}

@Composable
fun ScanHistoryAndDetailsDialog(
    history: List<ScanSessionSummary>,
    records: Map<Int, StationHealthRecord>,
    accentColor: Color,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableStateOf(0) } // 0 = Scan History, 1 = Station Records
    var statusFilter by remember { mutableStateOf<HealthScanStatus?>(null) }

    val dateFormatter = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    val sortedRecords = remember(records, statusFilter) {
        val list = records.values.sortedByDescending { it.scannedAt }
        val filtered = if (statusFilter == null) list else list.filter { it.status == statusFilter }
        filtered.take(120)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CyberTheme.CardBackground,
        titleContentColor = Color.White,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.History, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                    Text("Scan History & Details", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = CyberTheme.TextMuted)
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Tab selector
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Sessions (${history.size})", "Stations (${records.size})").forEachIndexed { idx, label ->
                        val sel = activeTab == idx
                        Surface(
                            onClick = { activeTab = idx },
                            shape = RoundedCornerShape(10.dp),
                            color = if (sel) accentColor.copy(alpha = 0.22f) else Color(0x0EFFFFFF),
                            border = BorderStroke(1.dp, if (sel) accentColor else Color(0x20FFFFFF)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (sel) Color.White else CyberTheme.TextMuted
                                )
                            }
                        }
                    }
                }

                if (activeTab == 0) {
                    if (history.isEmpty()) {
                        Text(
                            text = "No completed scan sessions yet. Start a scan to record verified health telemetry.",
                            fontSize = 12.sp,
                            color = CyberTheme.TextMuted,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 310.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(history, key = { it.id }) { session ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0x0DFFFFFF))
                                        .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${session.modeLabel} (${session.durationPerStationSec}s)",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Text(
                                            text = session.outcome,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accentColor
                                        )
                                    }
                                    Text(
                                        text = "${session.targetLabel} • ${dateFormatter.format(Date(session.endedAt))}",
                                        fontSize = 10.5.sp,
                                        color = CyberTheme.TextMuted
                                    )
                                    Text(
                                        text = "Scanned ${session.scannedCount}/${session.totalQueued} • OK ${session.workingCount} • Unstable ${session.unstableCount} • Failed ${session.failedCount} • Repaired ${session.repairedCount}",
                                        fontSize = 10.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color(0xFFD0D8E8)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (sortedRecords.isEmpty()) {
                        Text(
                            text = "No stations scanned yet in the health scanner.",
                            fontSize = 12.sp,
                            color = CyberTheme.TextMuted,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 310.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(sortedRecords, key = { it.stationId }) { rec ->
                                val statusColor = healthStatusColor(rec.status)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(0x0DFFFFFF))
                                        .border(1.dp, statusColor.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = rec.stationName,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = rec.status.label,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = statusColor
                                        )
                                    }
                                    Text(
                                        text = "Connect: ${rec.connectionTimeMs}ms • Verified: ${rec.verifiedPlaybackSeconds}s • Buffers: ${rec.bufferingEvents} • Alts: ${rec.alternativeUrlsCount}",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = Color(0xFFC8D0E0)
                                    )
                                    Text(
                                        text = rec.currentUrl,
                                        fontSize = 9.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = CyberTheme.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (rec.failureReason.isNotBlank()) {
                                        Text(
                                            text = "Reason: ${rec.failureReason}",
                                            fontSize = 10.sp,
                                            color = Color(0xFFFFAB91),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (rec.repairStatus != "None" && rec.repairStatus.isNotBlank()) {
                                        Text(
                                            text = "Repair: ${rec.repairStatus}",
                                            fontSize = 10.sp,
                                            color = Color(0xFF00E5FF),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    HorizontalDivider(color = Color(0x10FFFFFF), modifier = Modifier.padding(top = 2.dp))
                                    val lastOkText = if (rec.lastSuccessfulScanAt > 0L) dateFormatter.format(Date(rec.lastSuccessfulScanAt)) else "Never"
                                    val lastFailText = if (rec.lastFailedScanAt > 0L) dateFormatter.format(Date(rec.lastFailedScanAt)) else "Never"
                                    Text(
                                        text = "Last OK: $lastOkText • Last Fail: $lastFailText",
                                        fontSize = 9.5.sp,
                                        color = CyberTheme.TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (activeTab == 0 && history.isNotEmpty()) {
                OutlinedButton(
                    onClick = onClearHistory,
                    border = BorderStroke(1.dp, Color(0xFFFF5252).copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("dialog_clear_scan_history_button")
                ) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = Color(0xFFFF5252), modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear History", fontSize = 11.5.sp, color = Color(0xFFFF8A80))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = accentColor, fontWeight = FontWeight.Bold)
            }
        }
    )
}

fun healthStatusColor(status: HealthScanStatus): Color = when (status) {
    HealthScanStatus.VERIFIED_WORKING -> Color(0xFF00E676)
    HealthScanStatus.AUTOMATICALLY_REPAIRED -> Color(0xFF00E5FF)
    HealthScanStatus.UNSTABLE -> Color(0xFFFFD54F)
    HealthScanStatus.CURRENTLY_SCANNING -> Color(0xFF40C4FF)
    HealthScanStatus.UNVERIFIED -> Color(0xFFB0BEC5)
    HealthScanStatus.TEMPORARILY_UNAVAILABLE -> Color(0xFFFF8A65)
    HealthScanStatus.BROKEN_URL -> Color(0xFFFF5252)
    HealthScanStatus.UNSUPPORTED_FORMAT -> Color(0xFFCE93D8)
    HealthScanStatus.NETWORK_RESTRICTED -> Color(0xFFFFAB40)
}
