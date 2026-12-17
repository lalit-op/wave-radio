package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.Station
import com.example.logo.AkashvaniLogoCatalog
import kotlin.math.abs

/**
 * Optimized Coil-backed station artwork component used across all station cards and players.
 *
 * - Uses lightweight AsyncImage instead of SubcomposeAsyncImage to eliminate subcomposition
 *   overhead inside scrolling LazyColumn/LazyVerticalGrid lists.
 * - Downsamples images to exact thumbnail pixel dimensions matching the container size.
 * - Adapts crossfade & RGB_565 bitmap memory usage to the active AnimationQualityTier.
 * - Never renders an empty or broken image container: automatically displays clean generated
 *   fallback artwork (station initials + category icon + deterministic gradient) whenever a logo
 *   is missing, loading, or fails to decode.
 */
@Composable
fun StationLogoImage(
    station: Station,
    modifier: Modifier = Modifier,
    thumbnailSizeDp: Dp = 64.dp,
    shape: Shape = RoundedCornerShape(12.dp),
    contentScale: ContentScale = ContentScale.Crop,
    viewModel: MainViewModel? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val logoUrl = station.logo.trim().ifBlank { station.image.trim() }
    val qualityTier = rememberAnimationQualityTier(userReduceMotion = false)
    val allowRgb565 = qualityTier == AnimationQualityTier.REDUCED || qualityTier == AnimationQualityTier.STATIC
    val crossfadeMs = when (qualityTier) {
        AnimationQualityTier.FULL -> 120
        AnimationQualityTier.BALANCED -> 80
        AnimationQualityTier.REDUCED, AnimationQualityTier.STATIC -> 0
    }

    // Trigger gentle, bounded lazy discovery if station currently has no verified logo
    LaunchedEffect(station.id, logoUrl) {
        if (logoUrl.isBlank()) {
            viewModel?.requestLazyLogoResolve(station)
        }
    }

    val targetPx = remember(thumbnailSizeDp, density) {
        with(density) { (thumbnailSizeDp.toPx() * 1.15f).toInt().coerceIn(72, 384) }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF141726)),
        contentAlignment = Alignment.Center
    ) {
        if (logoUrl.isBlank()) {
            GeneratedStationFallbackArtwork(
                station = station,
                compact = thumbnailSizeDp <= 60.dp,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            var loadSucceeded by remember(logoUrl) { mutableStateOf(false) }

            if (!loadSucceeded) {
                GeneratedStationFallbackArtwork(
                    station = station,
                    compact = thumbnailSizeDp <= 60.dp,
                    modifier = Modifier.fillMaxSize()
                )
            }

            val request = remember(logoUrl, targetPx, allowRgb565, crossfadeMs) {
                ImageRequest.Builder(context)
                    .data(logoUrl)
                    .size(targetPx, targetPx)
                    .precision(Precision.INEXACT)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .allowRgb565(allowRgb565)
                    .crossfade(crossfadeMs)
                    .allowHardware(true)
                    .build()
            }

            AsyncImage(
                model = request,
                contentDescription = station.name,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize(),
                onLoading = { loadSucceeded = false },
                onSuccess = { loadSucceeded = true },
                onError = {
                    loadSucceeded = false
                    viewModel?.reportRuntimeLogoLoadFailure(station, logoUrl)
                }
            )
        }
    }
}

/**
 * Clean, deterministic programmatic fallback artwork using:
 * - Station initials (up to 2 letters, skipping generic prefixes when possible)
 * - Category icon & short tag
 * - Consistent rich gradient palette seeded by station identity & category
 *
 * Visually crisp and intentionally typographic — never disguised as an official broadcaster logo.
 */
@Composable
fun GeneratedStationFallbackArtwork(
    station: Station,
    compact: Boolean = true,
    modifier: Modifier = Modifier
) {
    val initials = remember(station.name) { StationFallbackStyle.extractInitials(station.name) }
    val palette = remember(station.id, station.category, station.color) {
        StationFallbackStyle.gradientFor(station)
    }
    val categoryIcon = remember(station.category, station.name) {
        StationFallbackStyle.iconFor(station)
    }
    val shortTag = remember(station.category, station.isDynamicAir) {
        StationFallbackStyle.shortCategoryTag(station)
    }

    Box(
        modifier = modifier.background(Brush.linearGradient(palette)),
        contentAlignment = Alignment.Center
    ) {
        // Subtle category watermark icon in bottom-right corner
        Icon(
            imageVector = categoryIcon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.16f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(if (compact) 3.dp else 8.dp)
                .size(if (compact) 18.dp else 34.dp)
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Text(
                text = initials,
                fontSize = if (compact) 17.sp else 28.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.8.sp,
                color = Color.White,
                maxLines = 1
            )
            if (!compact) {
                Text(
                    text = shortTag,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

object StationFallbackStyle {

    private val PALETTES: List<List<Color>> = listOf(
        listOf(Color(0xFF1E3A8A), Color(0xFF0EA5E9)), // Deep Indigo -> Sky
        listOf(Color(0xFF7C2D12), Color(0xFFEA580C)), // Warm Saffron -> Orange
        listOf(Color(0xFF581C87), Color(0xFFA855F7)), // Royal Violet -> Orchid
        listOf(Color(0xFF064E3B), Color(0xFF10B981)), // Deep Emerald -> Jade
        listOf(Color(0xFF881337), Color(0xFFF43F5E)), // Crimson -> Rose
        listOf(Color(0xFF164E63), Color(0xFF06B6D4)), // Ocean Teal -> Cyan
        listOf(Color(0xFF713F12), Color(0xFFEAB308)), // Bronze -> Amber Gold
        listOf(Color(0xFF312E81), Color(0xFF6366F1))  // Midnight -> Electric Blue
    )

    fun extractInitials(stationName: String): String {
        val cleaned = stationName
            .replace(Regex("\\([^)]*\\)"), " ")
            .replace(Regex("[^A-Za-z0-9\\s]"), " ")
            .trim()
        if (cleaned.isBlank()) return "WR"

        val allWords = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        val meaningful = allWords.filterNot {
            it.equals("radio", ignoreCase = true) ||
                it.equals("fm", ignoreCase = true) ||
                it.equals("am", ignoreCase = true) ||
                it.equals("online", ignoreCase = true) ||
                it.equals("live", ignoreCase = true) ||
                it.all { ch -> ch.isDigit() }
        }
        val words = if (meaningful.isNotEmpty()) meaningful else allWords
        return when {
            words.size >= 2 -> "${words[0][0]}${words[1][0]}".uppercase()
            words.size == 1 && words[0].length >= 2 -> words[0].take(2).uppercase()
            else -> words[0].uppercase()
        }
    }

    fun gradientFor(station: Station): List<Color> {
        val cat = station.category.lowercase()
        return when {
            AkashvaniLogoCatalog.isAirStation(station) -> listOf(Color(0xFF9A3412), Color(0xFFF97316))
            cat.contains("news") -> listOf(Color(0xFF991B1B), Color(0xFFEF4444))
            cat.contains("devotional") || cat.contains("bhakt") -> listOf(Color(0xFF92400E), Color(0xFFF59E0B))
            cat.contains("classical") -> listOf(Color(0xFF4C1D95), Color(0xFF8B5CF6))
            cat.contains("retro") || cat.contains("classic") -> listOf(Color(0xFF831843), Color(0xFFEC4899))
            else -> {
                val seed = station.stableKey.ifBlank { station.name }.hashCode()
                PALETTES[abs(seed) % PALETTES.size]
            }
        }
    }

    fun iconFor(station: Station): ImageVector {
        val cat = station.category.lowercase()
        return when {
            AkashvaniLogoCatalog.isAirStation(station) -> Icons.Default.Radio
            cat.contains("news") -> Icons.Default.Newspaper
            cat.contains("devotional") || cat.contains("bhakt") -> Icons.Default.SelfImprovement
            cat.contains("classical") -> Icons.Default.LibraryMusic
            cat.contains("international") || cat.contains("english") -> Icons.Default.Public
            cat.contains("bollywood") || cat.contains("hindi") -> Icons.Default.MusicNote
            cat.contains("retro") -> Icons.Default.Headphones
            else -> Icons.Default.GraphicEq
        }
    }

    fun shortCategoryTag(station: Station): String {
        if (AkashvaniLogoCatalog.isAirStation(station)) return "AIR"
        return station.category.trim().take(12).ifBlank { "RADIO" }.uppercase()
    }
}
