package com.example.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import com.example.ui.theme.CyberTheme
import java.io.File
import java.io.FileOutputStream

@Composable
fun ProfileScreen(
    viewModel: MainViewModel,
    onOpenWebsite: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val accentPink = Color(0xFFFF2E93)
    val accentPurple = Color(0xFF8A2BE2)
    val accentBlue = Color(0xFF00D2FF)

    // Dynamic User Profile Data
    val userName by viewModel.userName.collectAsState()
    val userAvatarSeed by viewModel.userAvatarSeed.collectAsState()
    val userTagline by viewModel.userTagline.collectAsState()
    val allStations by viewModel.stations.collectAsState()
    val favoriteStations by viewModel.favoriteStations.collectAsState(initial = emptyList())

    val displayName = if (userName.isBlank() || userName == "User") "Wave Radio User" else userName

    var showEditProfileDialog by remember { mutableStateOf(false) }

    val imageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                add(SvgDecoder.Factory())
            }
            .build()
    }

    val mainAvatarUrl = getAvatarUrlForSeed(userAvatarSeed, size = 256)

    val density = LocalDensity.current
    val initialOffsetPx = remember(density) { with(density) { 18.dp.toPx() } }

    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isVisible = true
    }

    val headerAlpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 350, delayMillis = 0, easing = FastOutSlowInEasing),
        label = "headerAlpha"
    )
    val headerOffset by animateFloatAsState(
        targetValue = if (isVisible) 0f else initialOffsetPx * 0.7f,
        animationSpec = tween(durationMillis = 350, delayMillis = 0, easing = FastOutSlowInEasing),
        label = "headerOffset"
    )

    val cardAlpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 400, delayMillis = 60, easing = FastOutSlowInEasing),
        label = "cardAlpha"
    )
    val cardOffset by animateFloatAsState(
        targetValue = if (isVisible) 0f else initialOffsetPx,
        animationSpec = tween(durationMillis = 400, delayMillis = 60, easing = FastOutSlowInEasing),
        label = "cardOffset"
    )
    val cardScale by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0.97f,
        animationSpec = tween(durationMillis = 400, delayMillis = 60, easing = FastOutSlowInEasing),
        label = "cardScale"
    )

    val settingsAlpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 400, delayMillis = 120, easing = FastOutSlowInEasing),
        label = "settingsAlpha"
    )
    val settingsOffset by animateFloatAsState(
        targetValue = if (isVisible) 0f else initialOffsetPx,
        animationSpec = tween(durationMillis = 400, delayMillis = 120, easing = FastOutSlowInEasing),
        label = "settingsOffset"
    )

    val websiteAlpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 400, delayMillis = 180, easing = FastOutSlowInEasing),
        label = "websiteAlpha"
    )
    val websiteOffset by animateFloatAsState(
        targetValue = if (isVisible) 0f else initialOffsetPx,
        animationSpec = tween(durationMillis = 400, delayMillis = 180, easing = FastOutSlowInEasing),
        label = "websiteOffset"
    )

    val shareAlpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 400, delayMillis = 240, easing = FastOutSlowInEasing),
        label = "shareAlpha"
    )
    val shareOffset by animateFloatAsState(
        targetValue = if (isVisible) 0f else initialOffsetPx,
        animationSpec = tween(durationMillis = 400, delayMillis = 240, easing = FastOutSlowInEasing),
        label = "shareOffset"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberTheme.AppBackground)
            .testTag("profile_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        // Subtle top ambient neon glow (pink/purple gradient)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0x24FF2E93),
                            Color(0x128A2BE2),
                            Color.Transparent
                        ),
                        center = Offset(240f, 0f),
                        radius = 650f
                    )
                )
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ============================================================
            // 1. HEADER
            // ============================================================
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = headerAlpha
                            translationY = headerOffset
                        }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = "PROFILE",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Manage your preferences & account",
                        fontSize = 13.sp,
                        color = CyberTheme.TextMuted,
                        fontWeight = FontWeight.Normal
                    )
                }
            }

            // ============================================================
            // 2. PROFILE CARD (Compact Glassmorphic with Neon Gradient Border)
            // ============================================================
            item {
                val profileCardShape = RoundedCornerShape(22.dp)
                val cardBorder = Brush.linearGradient(
                    listOf(
                        accentPink.copy(alpha = 0.7f),
                        accentPurple.copy(alpha = 0.5f),
                        accentBlue.copy(alpha = 0.6f)
                    )
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = cardAlpha
                            translationY = cardOffset
                            scaleX = cardScale
                            scaleY = cardScale
                        }
                        .shadow(
                            elevation = 12.dp,
                            shape = profileCardShape,
                            ambientColor = Color(0x66000000),
                            spotColor = Color(0x33FF2E93)
                        )
                        .clip(profileCardShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xF5161228),
                                    Color(0xF50D0A18)
                                )
                            )
                        )
                        .border(1.2.dp, cardBorder, profileCardShape)
                        .padding(18.dp)
                        .testTag("profile_card")
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // Upper portion: [Avatar + Status Indicator] | [User Name + Tagline] | [Edit Profile Button]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // LEFT: User's profile/avatar image with status indicator
                            Box(
                                modifier = Modifier.size(66.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(62.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF1B142E))
                                        .border(
                                            2.dp,
                                            Brush.sweepGradient(
                                                listOf(
                                                    accentPink,
                                                    accentPurple,
                                                    accentBlue,
                                                    accentPink
                                                )
                                            ),
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(mainAvatarUrl)
                                            .crossfade(true)
                                            .build(),
                                        imageLoader = imageLoader,
                                        contentDescription = "Profile Avatar",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                }

                                // Online status indicator
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .align(Alignment.BottomEnd)
                                        .offset(x = (-2).dp, y = (-2).dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF00E676))
                                        .border(2.dp, Color(0xFF0E0B19), CircleShape)
                                )
                            }

                            Spacer(modifier = Modifier.width(14.dp))

                            // CENTER: User's actual display name and tagline
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = displayName,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = userTagline,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentPink,
                                    letterSpacing = 0.4.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            // RIGHT: "Edit Profile" button with pencil icon
                            Surface(
                                onClick = { showEditProfileDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0x1CFF2E93),
                                border = BorderStroke(1.dp, Color(0x66FF2E93)),
                                modifier = Modifier.testTag("profile_edit_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Edit Profile",
                                        tint = accentPink,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Edit Profile",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // ============================================================
                        // 3. PROFILE STATISTICS (Only [Live Sessions] and [Saved Stations])
                        // ============================================================
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0x0EFFFFFF))
                                .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(14.dp))
                                .padding(vertical = 12.dp, horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 1. All Channels (Dynamic)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Radio,
                                        contentDescription = null,
                                        tint = accentPink,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "All Channels",
                                        fontSize = 11.sp,
                                        color = CyberTheme.TextMuted,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${allStations.size} Channels",
                                    fontSize = 15.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            // Subtle vertical separator
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(26.dp)
                                    .background(Color(0x1AFFFFFF))
                            )

                            // 2. Saved Stations (Dynamic)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Favorite,
                                        contentDescription = null,
                                        tint = Color(0xFFFF3366),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Saved Stations",
                                        fontSize = 11.sp,
                                        color = CyberTheme.TextMuted,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${favoriteStations.size} Saved",
                                    fontSize = 15.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // ============================================================
            // 3.5. FIREBASE AUTH & FIRESTORE CLOUD DATABASE
            // ============================================================
            if (viewModel.isFirebaseConfigured) {
                item {
                    FirebaseAuthCard(
                        viewModel = viewModel,
                        modifier = Modifier.graphicsLayer {
                            alpha = cardAlpha
                            translationY = cardOffset
                        },
                        onNavigateToSettings = onNavigateToSettings
                    )
                }
            }

            // ============================================================
            // 4. SETTINGS (First menu item immediately after Profile Card)
            // ============================================================
            item {
                ProfileMenuCard(
                    icon = Icons.Default.Settings,
                    iconTint = accentPink,
                    title = "Settings",
                    subtitle = "Playback, theme, language, and more",
                    borderBrush = Brush.horizontalGradient(
                        listOf(
                            accentPink.copy(alpha = 0.65f),
                            accentPurple.copy(alpha = 0.35f),
                            Color(0x18FFFFFF)
                        )
                    ),
                    testTag = "profile_settings_card",
                    modifier = Modifier.graphicsLayer {
                        alpha = settingsAlpha
                        translationY = settingsOffset
                    },
                    onClick = onNavigateToSettings
                )
            }

            // ============================================================
            // 5. WAVE RADIO WEBSITE (Below Settings)
            // ============================================================
            item {
                ProfileMenuCard(
                    icon = Icons.Default.Public,
                    iconTint = accentBlue,
                    title = "Wave Radio Website",
                    subtitle = "Visit our official website",
                    borderBrush = Brush.horizontalGradient(
                        listOf(
                            accentBlue.copy(alpha = 0.65f),
                            Color(0xFF0077FF).copy(alpha = 0.35f),
                            Color(0x18FFFFFF)
                        )
                    ),
                    testTag = "profile_website_card",
                    modifier = Modifier.graphicsLayer {
                        alpha = websiteAlpha
                        translationY = websiteOffset
                    },
                    onClick = onOpenWebsite
                )
            }

            // ============================================================
            // 6. SHARE WAVE RADIO (Below Website)
            // ============================================================
            item {
                ProfileMenuCard(
                    icon = Icons.Default.Share,
                    iconTint = accentPurple,
                    title = "Share Wave Radio",
                    subtitle = "Tell your friends about us",
                    borderBrush = Brush.horizontalGradient(
                        listOf(
                            accentPurple.copy(alpha = 0.65f),
                            accentPink.copy(alpha = 0.35f),
                            Color(0x18FFFFFF)
                        )
                    ),
                    testTag = "profile_share_card",
                    modifier = Modifier.graphicsLayer {
                        alpha = shareAlpha
                        translationY = shareOffset
                    },
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Wave Radio")
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Listen to live radio stations worldwide on Wave Radio! 📻⚡\n$WAVE_RADIO_WEBSITE_URL"
                            )
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share Wave Radio via"))
                    }
                )
            }

            // ============================================================
            // 7. FOOTER
            // ============================================================
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Wave Radio v2.0.0",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CyberTheme.TextMuted.copy(alpha = 0.7f)
                    )
                    Text(
                        text = "Neon Vibes • Cyber Audio Engine",
                        fontSize = 10.sp,
                        color = CyberTheme.TextMuted.copy(alpha = 0.45f),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }

        // ============================================================
        // EDIT PROFILE DIALOG (Data-Driven, updates ViewModel reactively)
        // ============================================================
        if (showEditProfileDialog) {
            EditProfileDialog(
                currentName = displayName,
                currentTagline = userTagline,
                currentSeed = userAvatarSeed,
                imageLoader = imageLoader,
                onDismiss = { showEditProfileDialog = false },
                onSave = { newName, newTagline, newSeed ->
                    viewModel.updateProfile(newName, newSeed, newTagline)
                    showEditProfileDialog = false
                    Toast.makeText(context, "Profile updated successfully!", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }
}

/**
 * Reusable sleek Glassmorphism Card for Profile Menu Items (Settings, Website, Share)
 */
@Composable
private fun ProfileMenuCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    borderBrush: Brush,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val cardShape = RoundedCornerShape(18.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = cardShape,
                ambientColor = Color(0x66000000),
                spotColor = iconTint.copy(alpha = 0.3f)
            )
            .clip(cardShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xF5161228),
                        Color(0xF50D0A18)
                    )
                )
            )
            .border(1.2.dp, borderBrush, cardShape)
            .clickable(onClick = onClick)
            .padding(16.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon container with neon tint
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconTint.copy(alpha = 0.16f))
                    .border(1.dp, iconTint.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = CyberTheme.TextMuted,
                    lineHeight = 16.sp
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Right-facing arrow / chevron
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(0x14FFFFFF))
                    .border(1.dp, Color(0x1AFFFFFF), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Navigate",
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

private fun saveBitmapToInternalStorage(context: Context, bitmap: Bitmap): Uri? {
    return try {
        val file = File(context.filesDir, "avatar_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
        Uri.fromFile(file)
    } catch (e: Exception) {
        null
    }
}

private fun copyUriToInternalStorage(context: Context, sourceUri: Uri): Uri? {
    return try {
        val file = File(context.filesDir, "avatar_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(file).use { output ->
                input.copyTo(output)
            }
        }
        Uri.fromFile(file)
    } catch (e: Exception) {
        null
    }
}

/**
 * Polished modal dialog for editing profile name, tagline, and selecting avatar with Camera and Gallery image picker.
 */
@Composable
private fun EditProfileDialog(
    currentName: String,
    currentTagline: String,
    currentSeed: String,
    imageLoader: ImageLoader,
    onDismiss: () -> Unit,
    onSave: (name: String, tagline: String, seed: String) -> Unit
) {
    val context = LocalContext.current
    var nameInput by remember { mutableStateOf(currentName) }
    var taglineInput by remember { mutableStateOf(currentTagline) }
    var selectedSeed by remember { mutableStateOf(currentSeed) }
    val accentPink = Color(0xFFFF2E93)
    val accentBlue = Color(0xFF00D2FF)
    val accentPurple = Color(0xFF8A2BE2)
    val avatarOptions = ALL_AVATAR_OPTIONS

    // Activity Result Launchers for Camera & Gallery
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        if (bitmap != null) {
            val savedUri = saveBitmapToInternalStorage(context, bitmap)
            if (savedUri != null) {
                selectedSeed = savedUri.toString()
                Toast.makeText(context, "Avatar captured from camera!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Failed to save captured photo", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        if (isGranted) {
            cameraLauncher.launch(null)
        } else {
            Toast.makeText(context, "Camera permission is required to capture a photo", Toast.LENGTH_LONG).show()
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedUri = copyUriToInternalStorage(context, uri)
            if (savedUri != null) {
                selectedSeed = savedUri.toString()
                Toast.makeText(context, "Avatar selected from gallery!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Failed to load selected photo", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        val dialogShape = RoundedCornerShape(22.dp)
        Surface(
            shape = dialogShape,
            color = Color(0xF8151224),
            border = BorderStroke(1.2.dp, Color(0x44FF2E93)),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Dialog Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Edit Profile",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = CyberTheme.TextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Current Avatar Preview & Device Picker Options (Camera / Gallery)
                val currentPreviewUrl = getAvatarUrlForSeed(selectedSeed, size = 256)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x0EFFFFFF))
                        .border(1.dp, Color(0x18FFFFFF), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Avatar Preview with Glowing Border
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF1B142E))
                            .border(
                                2.dp,
                                Brush.sweepGradient(
                                    listOf(
                                        accentPink,
                                        accentPurple,
                                        accentBlue,
                                        accentPink
                                    )
                                ),
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(currentPreviewUrl)
                                .crossfade(true)
                                .build(),
                            imageLoader = imageLoader,
                            contentDescription = "Avatar Preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    // Buttons to launch Camera or Gallery
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Custom Avatar",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Camera Button
                            Surface(
                                onClick = {
                                    val hasCameraPermission = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA
                                    ) == PackageManager.PERMISSION_GRANTED

                                    if (hasCameraPermission) {
                                        cameraLauncher.launch(null)
                                    } else {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0x22FF2E93),
                                border = BorderStroke(1.dp, accentPink.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .testTag("avatar_camera_button")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhotoCamera,
                                        contentDescription = "Camera",
                                        tint = accentPink,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Camera",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                            }

                            // Gallery Button
                            Surface(
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0x2200D2FF),
                                border = BorderStroke(1.dp, accentBlue.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .testTag("avatar_gallery_button")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PhotoLibrary,
                                        contentDescription = "Gallery",
                                        tint = accentBlue,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Gallery",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                // Display Name Input
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Display Name", color = CyberTheme.TextMuted, fontSize = 12.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentPink,
                        unfocusedBorderColor = Color(0x22FFFFFF),
                        focusedLabelColor = accentPink,
                        unfocusedLabelColor = CyberTheme.TextMuted,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_name_input")
                )

                // Tagline / Status Input
                OutlinedTextField(
                    value = taglineInput,
                    onValueChange = { taglineInput = it },
                    label = { Text("Profile Subtitle / Tagline", color = CyberTheme.TextMuted, fontSize = 12.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentPink,
                        unfocusedBorderColor = Color(0x22FFFFFF),
                        focusedLabelColor = accentPink,
                        unfocusedLabelColor = CyberTheme.TextMuted,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_profile_tagline_input")
                )

                Text(
                    text = "Or Choose Preset Avatar",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CyberTheme.TextMuted
                )

                // Avatar Grid
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.height(130.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(avatarOptions) { _, item ->
                        val isSelected = item.seed == selectedSeed
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) accentPink.copy(alpha = 0.22f) else Color(0x0EFFFFFF))
                                .border(
                                    width = if (isSelected) 1.5.dp else 0.5.dp,
                                    color = if (isSelected) accentPink else Color(0x14FFFFFF),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { selectedSeed = item.seed }
                                .padding(vertical = 6.dp, horizontal = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) accentPink.copy(alpha = 0.35f) else Color(0x15FFFFFF)),
                                contentAlignment = Alignment.Center
                            ) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data("https://api.dicebear.com/7.x/${item.style}/png?seed=${item.seed}&size=128&backgroundColor=transparent")
                                        .crossfade(true)
                                        .build(),
                                    imageLoader = imageLoader,
                                    contentDescription = item.name,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = item.name,
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) Color.White else CyberTheme.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Action Buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0x22FFFFFF)),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Text(text = "Cancel", color = CyberTheme.TextMuted, fontSize = 13.sp)
                    }

                    Button(
                        onClick = {
                            val resolvedName = nameInput.trim().ifBlank { "Wave Radio User" }
                            val resolvedTagline = taglineInput.trim().ifBlank { "Neon Vibes" }
                            onSave(resolvedName, resolvedTagline, selectedSeed)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accentPink),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("save_profile_button")
                    ) {
                        Text(
                            text = "Save Profile",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
