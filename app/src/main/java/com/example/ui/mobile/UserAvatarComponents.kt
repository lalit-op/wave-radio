package com.example.ui.mobile

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.firebase.AvatarType
import com.example.firebase.PredefinedAvatar
import com.example.firebase.UserAuthState

/**
 * Shared profile avatar preference state synchronized across Home, Stations,
 * Favorites, Profile & Settings, and Account Management screens.
 */
@androidx.compose.runtime.Immutable
data class UserAvatarPreference(
    val avatarType: AvatarType = AvatarType.GOOGLE,
    val selectedAvatarId: String = PredefinedAvatar.DEFAULT.id,
    val cloudPhotoUrl: String = ""
)

@androidx.compose.runtime.Immutable
sealed class ResolvedUserAvatar {
    data class PhotoUrl(
        val url: String,
        val fallbackPreset: PredefinedAvatar = PredefinedAvatar.DEFAULT
    ) : ResolvedUserAvatar()

    data class Preset(
        val avatar: PredefinedAvatar
    ) : ResolvedUserAvatar()
}

@DrawableRes
fun PredefinedAvatar.drawableResId(): Int = when (this) {
    PredefinedAvatar.AURORA -> R.drawable.avatar_aurora
    PredefinedAvatar.WAVE -> R.drawable.avatar_wave
    PredefinedAvatar.ECLIPSE -> R.drawable.avatar_eclipse
}

/**
 * Pure JVM-testable profile identity & avatar priority resolver.
 *
 * Exact priority order:
 * 1. User-selected avatar saved in Firebase Database (or local cache), if explicitly customized.
 * 2. Profile photo URL available through Firebase Authentication (Google).
 * 3. Existing valid profile image stored in the user's Firebase Database record.
 * 4. Predefined default avatar (Aurora) if no valid profile image is available.
 */
object UserAvatarResolver {
    private val GENERIC_NAMES = setOf("", "user", "wave radio user", "guest")

    fun isValidHttpUrl(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        return trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
    }

    fun isLocalUri(raw: String?): Boolean {
        val trimmed = raw?.trim().orEmpty()
        return trimmed.startsWith("file://", ignoreCase = true) ||
            trimmed.startsWith("content://", ignoreCase = true)
    }

    fun resolveDisplayName(
        localUserName: String?,
        authState: UserAuthState
    ): String {
        val localClean = localUserName?.trim().orEmpty()
        val isLocalGeneric = localClean.lowercase() in GENERIC_NAMES
        return when {
            !isLocalGeneric -> localClean
            authState is UserAuthState.SignedIn && authState.displayName.isNotBlank() -> authState.displayName.trim()
            else -> if (localClean.isNotBlank()) localClean else "Listener"
        }
    }

    fun resolveAccountSubtitle(authState: UserAuthState): String {
        return when (authState) {
            is UserAuthState.SignedIn -> authState.email.trim().ifBlank { "Google account" }
            is UserAuthState.Loading -> "Signing in..."
            else -> "Sign in with Google to sync"
        }
    }

    fun authPhotoUrl(authState: UserAuthState): String? {
        val candidate = (authState as? UserAuthState.SignedIn)?.photoUrl?.trim()
        return candidate?.takeIf { isValidHttpUrl(it) }
    }

    fun hasAvailableGooglePhoto(authState: UserAuthState): Boolean = authPhotoUrl(authState) != null

    fun resolveAvatar(
        preference: UserAvatarPreference,
        authState: UserAuthState,
        localAvatarSeed: String? = null
    ): ResolvedUserAvatar {
        val fallbackPreset = PredefinedAvatar.fromIdOrDefault(preference.selectedAvatarId)

        // Priority 1: Explicitly customized avatar saved in Firebase DB / local cache
        when (preference.avatarType) {
            AvatarType.PRESET -> {
                return ResolvedUserAvatar.Preset(fallbackPreset)
            }
            AvatarType.CUSTOM -> {
                val localUri = localAvatarSeed?.trim().orEmpty()
                if (isLocalUri(localUri) || isValidHttpUrl(localUri)) {
                    return ResolvedUserAvatar.PhotoUrl(url = localUri, fallbackPreset = fallbackPreset)
                }
            }
            AvatarType.DEFAULT -> {
                return ResolvedUserAvatar.Preset(PredefinedAvatar.DEFAULT)
            }
            AvatarType.GOOGLE -> Unit // Proceed to Firebase Auth & DB photo resolution
        }

        // Priority 2: Profile photo URL from Firebase Authentication
        val firebaseAuthPhoto = authPhotoUrl(authState)
        if (firebaseAuthPhoto != null) {
            return ResolvedUserAvatar.PhotoUrl(url = firebaseAuthPhoto, fallbackPreset = fallbackPreset)
        }

        // Priority 3: Existing valid profile image stored in user's Firebase Database record
        val cloudPhoto = preference.cloudPhotoUrl.trim()
        if (isValidHttpUrl(cloudPhoto)) {
            return ResolvedUserAvatar.PhotoUrl(url = cloudPhoto, fallbackPreset = fallbackPreset)
        }

        // Priority 4: Predefined default avatar (Aurora)
        return ResolvedUserAvatar.Preset(fallbackPreset)
    }

    fun currentSelectionLabel(
        preference: UserAvatarPreference,
        authState: UserAuthState
    ): String {
        return when (val resolved = resolveAvatar(preference, authState)) {
            is ResolvedUserAvatar.PhotoUrl -> "Google Photo"
            is ResolvedUserAvatar.Preset -> resolved.avatar.displayName
        }
    }
}

/**
 * Unified circular profile avatar used across Home, Stations, Favorites,
 * Profile & Settings header, and Account Management screens.
 * Uses Coil memory+disk caching for remote Google photos and renders crisp
 * bundled vector avatars offline or on network load errors.
 */
@Composable
fun MobileUserAvatarCircle(
    userName: String,
    userAvatarSeed: String,
    authState: UserAuthState = UserAuthState.SignedOut,
    avatarPreference: UserAvatarPreference = UserAvatarPreference(),
    sizeDp: Int = 38,
    showEditBadge: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalMobilePalette.current
    val context = LocalContext.current
    val resolved = remember(avatarPreference, authState, userAvatarSeed) {
        UserAvatarResolver.resolveAvatar(
            preference = avatarPreference,
            authState = authState,
            localAvatarSeed = userAvatarSeed
        )
    }

    Box(
        modifier = modifier.size(sizeDp.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(palette.selectedBackground),
            contentAlignment = Alignment.Center
        ) {
            when (resolved) {
                is ResolvedUserAvatar.Preset -> {
                    Image(
                        painter = painterResource(id = resolved.avatar.drawableResId()),
                        contentDescription = "${resolved.avatar.displayName} avatar for $userName",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is ResolvedUserAvatar.PhotoUrl -> {
                    val density = LocalDensity.current
                    val targetPx = remember(sizeDp, density) {
                        with(density) { (sizeDp.dp.toPx() * 1.25f).toInt().coerceIn(72, 256) }
                    }
                    val request = remember(resolved.url, targetPx, context) {
                        ImageRequest.Builder(context)
                            .data(resolved.url)
                            .size(targetPx, targetPx)
                            .precision(Precision.INEXACT)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .crossfade(120)
                            .allowHardware(true)
                            .build()
                    }
                    SubcomposeAsyncImage(
                        model = request,
                        contentDescription = "Profile picture for $userName",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        loading = {
                            Image(
                                painter = painterResource(id = resolved.fallbackPreset.drawableResId()),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        },
                        error = {
                            Image(
                                painter = painterResource(id = resolved.fallbackPreset.drawableResId()),
                                contentDescription = "${resolved.fallbackPreset.displayName} fallback avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    )
                }
            }
        }

        if (showEditBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(palette.primaryAccent)
                    .border(1.5.dp, palette.surface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoCamera,
                    contentDescription = "Edit avatar",
                    tint = palette.onAccent,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

/**
 * Clean, modern Avatar Picker bottom sheet offering:
 * - Current Google profile picture (when available via Firebase Authentication)
 * - Aurora, Wave, and Eclipse bundled premium vector avatars
 * Updates immediately and syncs to Firestore under the user's UID.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MobileAvatarPickerBottomSheet(
    userName: String,
    authState: UserAuthState,
    avatarPreference: UserAvatarPreference,
    userAvatarSeed: String,
    onSelectGooglePhoto: () -> Unit,
    onSelectPreset: (PredefinedAvatar) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalMobilePalette.current
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val googlePhotoUrl = remember(authState) { UserAvatarResolver.authPhotoUrl(authState) }
    val resolvedCurrent = remember(avatarPreference, authState, userAvatarSeed) {
        UserAvatarResolver.resolveAvatar(avatarPreference, authState, userAvatarSeed)
    }
    val isGoogleSelected = avatarPreference.avatarType == AvatarType.GOOGLE && googlePhotoUrl != null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.primaryText,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(palette.secondaryText.copy(alpha = 0.28f))
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("mobile_avatar_picker_sheet"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Choose Avatar",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = palette.primaryText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (authState is UserAuthState.SignedIn) {
                    "Synced automatically across your signed-in devices"
                } else {
                    "Saved locally for offline listening"
                },
                fontSize = 12.5.sp,
                color = palette.secondaryText,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Active live preview
            MobileUserAvatarCircle(
                userName = userName,
                userAvatarSeed = userAvatarSeed,
                authState = authState,
                avatarPreference = avatarPreference,
                sizeDp = 76
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Selectable circular avatar grid (Google photo when available + Aurora, Wave, Eclipse)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top
            ) {
                if (googlePhotoUrl != null) {
                    AvatarOptionTile(
                        label = "Google",
                        selected = isGoogleSelected,
                        accentColor = palette.primaryAccent,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectGooglePhoto()
                        },
                        modifier = Modifier.testTag("avatar_option_google")
                    ) {
                        val context = LocalContext.current
                        val density = LocalDensity.current
                        val targetPx = remember(density) {
                            with(density) { 72.dp.toPx().toInt().coerceIn(96, 224) }
                        }
                        val request = remember(googlePhotoUrl, targetPx, context) {
                            ImageRequest.Builder(context)
                                .data(googlePhotoUrl)
                                .size(targetPx, targetPx)
                                .precision(Precision.INEXACT)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .crossfade(120)
                                .allowHardware(true)
                                .build()
                        }
                        SubcomposeAsyncImage(
                            model = request,
                            contentDescription = "Google profile picture",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            loading = {
                                Image(
                                    painter = painterResource(id = R.drawable.avatar_aurora),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            },
                            error = {
                                Image(
                                    painter = painterResource(id = R.drawable.avatar_aurora),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        )
                    }
                }

                PredefinedAvatar.entries.forEach { preset ->
                    val isSelected = when (resolvedCurrent) {
                        is ResolvedUserAvatar.Preset -> resolvedCurrent.avatar == preset
                        is ResolvedUserAvatar.PhotoUrl ->
                            avatarPreference.avatarType == AvatarType.PRESET &&
                                PredefinedAvatar.fromId(avatarPreference.selectedAvatarId) == preset
                    }
                    AvatarOptionTile(
                        label = preset.displayName,
                        selected = isSelected,
                        accentColor = palette.primaryAccent,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectPreset(preset)
                        },
                        modifier = Modifier.testTag("avatar_option_${preset.id}")
                    ) {
                        Image(
                            painter = painterResource(id = preset.drawableResId()),
                            contentDescription = "${preset.displayName} avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            if (googlePhotoUrl != null) {
                Spacer(modifier = Modifier.height(18.dp))
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectGooglePhoto()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isGoogleSelected) palette.selectedBackground else palette.surfaceSubtle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("avatar_use_google_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccountCircle,
                            contentDescription = null,
                            tint = if (isGoogleSelected) palette.primaryAccent else palette.primaryText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isGoogleSelected) "Using Google Profile Picture" else "Use Google Profile Picture",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isGoogleSelected) palette.primaryAccent else palette.primaryText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AvatarOptionTile(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    avatarContent: @Composable () -> Unit
) {
    val palette = LocalMobilePalette.current
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.05f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "avatar_option_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accentColor else Color.Transparent,
        animationSpec = tween(180),
        label = "avatar_option_border"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .semantics { contentDescription = "$label avatar${if (selected) ", selected" else ""}" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .scale(scale),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .border(width = if (selected) 2.5.dp else 0.dp, color = borderColor, shape = CircleShape)
                    .padding(if (selected) 3.dp else 0.dp)
                    .clip(CircleShape)
            ) {
                avatarContent()
            }

            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                        .border(1.5.dp, palette.surface, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = palette.onAccent,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) accentColor else palette.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
