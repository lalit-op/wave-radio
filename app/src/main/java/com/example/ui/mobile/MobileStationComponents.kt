package com.example.ui.mobile

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Station
import com.example.ui.MainViewModel
import com.example.ui.StationLogoImage

data class MobileCategoryOption(
    val displayLabel: String,
    val filterKey: String
)

object MobileRadioCategories {
    val defaultCategories: List<MobileCategoryOption> = listOf(
        MobileCategoryOption("All", "All Stations"),
        MobileCategoryOption("Music", "Music"),
        MobileCategoryOption("FM", "FM Radio"),
        MobileCategoryOption("AIR", "All India Radio"),
        MobileCategoryOption("Hindi", "Hindi"),
        MobileCategoryOption("English", "English"),
        MobileCategoryOption("Punjabi", "Punjabi"),
        MobileCategoryOption("Regional", "Regional Radio"),
        MobileCategoryOption("Devotional", "Devotional"),
        MobileCategoryOption("News", "News"),
        MobileCategoryOption("Bollywood", "Bollywood"),
        MobileCategoryOption("Retro", "Retro Music"),
        MobileCategoryOption("Classical", "Classical"),
        MobileCategoryOption("Tamil", "Tamil"),
        MobileCategoryOption("Telugu", "Telugu"),
        MobileCategoryOption("Malayalam", "Malayalam"),
        MobileCategoryOption("Bengali", "Bengali"),
        MobileCategoryOption("Marathi", "Marathi"),
        MobileCategoryOption("Gujarati", "Gujarati"),
        MobileCategoryOption("Kannada", "Kannada")
    )

    /**
     * Non-redundant genre/category filters for Explore so users can combine pure categories
     * with the dedicated Language filter row without duplicate language pills.
     */
    val exploreGenreCategories: List<MobileCategoryOption> = listOf(
        MobileCategoryOption("All", "All Stations"),
        MobileCategoryOption("Music", "Music"),
        MobileCategoryOption("FM", "FM Radio"),
        MobileCategoryOption("AIR", "All India Radio"),
        MobileCategoryOption("Bollywood", "Bollywood"),
        MobileCategoryOption("Devotional", "Devotional"),
        MobileCategoryOption("News", "News"),
        MobileCategoryOption("Retro", "Retro Music"),
        MobileCategoryOption("Classical", "Classical"),
        MobileCategoryOption("International", "International")
    )
}

/**
 * Compact, horizontally scrollable pill-shaped category selector.
 * Uses subtle surface differentiation instead of heavy outlines.
 */
@Composable
fun MobileCategoryPillRow(
    categories: List<MobileCategoryOption> = MobileRadioCategories.defaultCategories,
    selectedFilterKey: String,
    onSelectCategory: (String) -> Unit,
    reduceAnimations: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    modifier: Modifier = Modifier
) {
    val palette = LocalMobilePalette.current
    val haptic = LocalHapticFeedback.current
    val animMs = if (reduceAnimations) 0 else 180

    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("mobile_category_pill_row"),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(categories, key = { it.filterKey }) { option ->
            val isSelected = selectedFilterKey.equals(option.filterKey, ignoreCase = true) ||
                (option.displayLabel == "All" && (selectedFilterKey.equals("All", ignoreCase = true) || selectedFilterKey.equals("All Stations", ignoreCase = true)))

            val bgColor by animateColorAsState(
                targetValue = if (isSelected) palette.selectedBackground else palette.surface,
                animationSpec = tween(animMs),
                label = "pill_bg"
            )
            val txtColor by animateColorAsState(
                targetValue = if (isSelected) palette.primaryAccent else palette.secondaryText,
                animationSpec = tween(animMs),
                label = "pill_text"
            )

            Box(
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(bgColor)
                    .clickable(
                        role = Role.Tab,
                        onClick = {
                            if (!isSelected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSelectCategory(option.filterKey)
                        }
                    )
                    .padding(horizontal = 14.dp)
                    .testTag("mobile_category_pill_${option.displayLabel.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = option.displayLabel,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = txtColor,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Pure, JVM-testable metadata formatter that generates clean, deduplicated
 * "Category / Language" subtitles from actual station database fields.
 */
object StationMetadataFormatter {
    private val INVALID_VALUES = setOf(
        "",
        "null",
        "undefined",
        "unknown",
        "none",
        "n/a",
        "na",
        "-",
        "all",
        "all stations"
    )

    private val UPPERCASE_ACRONYMS = setOf("AIR", "FM", "AM", "EDM", "DJ", "UK", "USA", "BBC", "NPR", "TV")

    fun formatCategoryLanguage(station: Station): String {
        return formatCategoryLanguage(
            rawCategory = station.category,
            rawLanguage = station.language,
            isDynamicAir = station.isDynamicAir
        )
    }

    fun formatCategoryLanguage(
        rawCategory: String?,
        rawLanguage: String?,
        isDynamicAir: Boolean = false
    ): String {
        val categoryTokens = parseTokens(rawCategory).map(::normalizeCategoryToken).filter { it.isNotEmpty() }
        val languageTokens = parseTokens(rawLanguage).map(::normalizeLanguageToken).filter { it.isNotEmpty() }

        val primaryCategory = categoryTokens.firstOrNull() ?: if (isDynamicAir) "AIR" else ""
        val primaryLanguage = languageTokens.firstOrNull() ?: ""

        val result = LinkedHashSet<String>()
        val seenLower = HashSet<String>()

        fun addIfUnique(value: String) {
            val trimmed = value.trim()
            if (trimmed.isEmpty()) return
            val key = trimmed.lowercase()
            if (key in INVALID_VALUES) return
            if (seenLower.add(key)) {
                result.add(trimmed)
            }
        }

        addIfUnique(primaryCategory)
        addIfUnique(primaryLanguage)

        // If the station had multiple clean categories and no separate language, keep a second distinct tag only if missing language
        if (result.size == 1 && primaryLanguage.isEmpty() && categoryTokens.size > 1) {
            addIfUnique(categoryTokens[1])
        }

        return result.joinToString(" / ")
    }

    private fun parseTokens(raw: String?): List<String> {
        val cleaned = raw?.trim().orEmpty()
        if (cleaned.lowercase() in INVALID_VALUES) return emptyList()
        return cleaned
            .split(',', '/', '|', '•', '·', ';')
            .map { it.trim() }
            .filter { token -> token.isNotEmpty() && token.lowercase() !in INVALID_VALUES }
    }

    private fun normalizeCategoryToken(token: String): String {
        val lower = token.trim().lowercase()
        if (lower in INVALID_VALUES) return ""
        return when (lower) {
            "all india radio", "akashvani", "air radio", "air" -> "AIR"
            "fm radio", "fm" -> "FM"
            "regional radio", "regional" -> "Regional"
            "retro music", "retro", "oldies" -> "Retro"
            "news & talk", "news and talk", "news/talk", "news" -> "News"
            "devotional & spiritual", "devotional", "spiritual" -> "Devotional"
            "bollywood music", "bollywood" -> "Bollywood"
            "classical music", "indian classical", "classical" -> "Classical"
            "international radio", "international" -> "International"
            "music radio", "music" -> "Music"
            else -> formatReadableLabel(token)
        }
    }

    private fun normalizeLanguageToken(token: String): String {
        val lower = token.trim().lowercase()
        if (lower in INVALID_VALUES) return ""
        return formatReadableLabel(token)
    }

    private fun formatReadableLabel(token: String): String {
        val trimmed = token.trim()
        if (trimmed.uppercase() in UPPERCASE_ACRONYMS) return trimmed.uppercase()
        return trimmed
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                val upper = word.uppercase()
                if (upper in UPPERCASE_ACRONYMS) {
                    upper
                } else {
                    word.replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase() else ch.toString()
                    }
                }
            }
    }
}

/**
 * Compact, minimalistic horizontal station row:
 * - Left: 44dp rounded station logo
 * - Center: Clean station name (15sp) + concise Category / Language metadata (12sp)
 * - Right: Simple play/pause circular button (plus optional remove-favorite action on Favorites screen)
 * Long-press opens Station Details sheet for metadata on demand.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MobileStationRow(
    station: Station,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isLoading: Boolean,
    viewModel: MainViewModel,
    onPlayClick: () -> Unit,
    onRowClick: () -> Unit = onPlayClick,
    onLongPressDetails: (() -> Unit)? = null,
    showRemoveFavorite: Boolean = false,
    onRemoveFavorite: (() -> Unit)? = null,
    reduceAnimations: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalMobilePalette.current
    val haptic = LocalHapticFeedback.current
    val animMs = if (reduceAnimations) 0 else 180
    val metadataSubtitle = remember(station.id, station.category, station.language, station.isDynamicAir) {
        StationMetadataFormatter.formatCategoryLanguage(station)
    }

    val containerColor by animateColorAsState(
        targetValue = if (isCurrent) palette.selectedBackground else palette.surface,
        animationSpec = tween(animMs),
        label = "row_bg"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(containerColor)
            .combinedClickable(
                onClick = onRowClick,
                onLongClick = onLongPressDetails
            )
            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
            .testTag("mobile_station_row_${station.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StationLogoImage(
            station = station,
            thumbnailSizeDp = 44.dp,
            shape = RoundedCornerShape(12.dp),
            viewModel = viewModel,
            modifier = Modifier.size(44.dp)
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = station.name,
                fontSize = 15.sp,
                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isCurrent) palette.primaryAccent else palette.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (metadataSubtitle.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = metadataSubtitle,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    color = palette.secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("mobile_station_meta_${station.id}")
                )
            }
        }

        if (showRemoveFavorite && onRemoveFavorite != null) {
            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onRemoveFavorite()
                },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("mobile_remove_fav_${station.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = "Remove ${station.name} from favorites",
                    tint = palette.primaryAccent,
                    modifier = Modifier.size(19.dp)
                )
            }
        }

        // Clean circular play/pause button inside 48dp accessible touch target
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(
                    role = Role.Button,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPlayClick()
                    }
                )
                .semantics {
                    contentDescription = if (isCurrent && isPlaying) {
                        "Pause ${station.name}"
                    } else {
                        "Play ${station.name}"
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCurrent) palette.primaryAccent else palette.surfaceSubtle
                    ),
                contentAlignment = Alignment.Center
            ) {
                when {
                    isCurrent && isLoading -> {
                        CircularProgressIndicator(
                            color = palette.onAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    isCurrent && isPlaying -> {
                        Icon(
                            imageVector = Icons.Default.Pause,
                            contentDescription = null,
                            tint = palette.onAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = if (isCurrent) palette.onAccent else palette.primaryText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Expandable / Dedicated Mobile Search Field with auto-focus, clear, and optional close action.
 */
@Composable
fun MobileSearchInputField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClose: (() -> Unit)? = null,
    autoFocus: Boolean = false,
    placeholder: String = "Search stations, language, genre...",
    modifier: Modifier = Modifier
) {
    val palette = LocalMobilePalette.current
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .focusRequester(focusRequester)
            .testTag("mobile_search_input"),
        placeholder = {
            Text(
                text = placeholder,
                fontSize = 14.sp,
                color = palette.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search",
                tint = if (query.isNotBlank()) palette.primaryAccent else palette.secondaryText,
                modifier = Modifier.size(20.dp)
            )
        },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.testTag("mobile_search_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search",
                            tint = palette.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                } else if (onClose != null) {
                    IconButton(
                        onClick = {
                            focusManager.clearFocus()
                            onClose()
                        },
                        modifier = Modifier.testTag("mobile_search_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close search",
                            tint = palette.secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = palette.surface,
            unfocusedContainerColor = palette.surface,
            focusedBorderColor = palette.primaryAccent.copy(alpha = 0.55f),
            unfocusedBorderColor = Color.Transparent,
            focusedTextColor = palette.primaryText,
            unfocusedTextColor = palette.primaryText,
            cursorColor = palette.primaryAccent
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(
            onSearch = {
                onSubmit()
                focusManager.clearFocus()
            }
        )
    )
}

/**
 * On-demand Station Details bottom sheet (triggered via long-press on any station row)
 * so additional metadata remains accessible without cluttering default home rows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MobileStationDetailsSheet(
    station: Station,
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val palette = LocalMobilePalette.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        contentColor = palette.primaryText,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StationLogoImage(
                    station = station,
                    thumbnailSizeDp = 56.dp,
                    shape = RoundedCornerShape(14.dp),
                    viewModel = viewModel,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = station.name,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.primaryText
                    )
                    if (station.slogan.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = station.slogan,
                            fontSize = 13.sp,
                            color = palette.secondaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceSubtle)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailInfoLine("Category", station.category.ifBlank { "Radio" })
                if (station.language.isNotBlank()) DetailInfoLine("Language", station.language)
                if (station.location.isNotBlank()) DetailInfoLine("Region", station.location)
                DetailInfoLine("Stream Health", station.status.label)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = {
                        onToggleFavorite()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = palette.surfaceSubtle,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (station.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = null,
                            tint = palette.primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (station.isFavorite) "Saved" else "Favorite",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primaryText
                        )
                    }
                }

                Surface(
                    onClick = {
                        onPlay()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = palette.primaryAccent,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = palette.onAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Play Now",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.onAccent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailInfoLine(label: String, value: String) {
    val palette = LocalMobilePalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontSize = 13.sp, color = palette.secondaryText)
        Text(text = value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.primaryText)
    }
}
