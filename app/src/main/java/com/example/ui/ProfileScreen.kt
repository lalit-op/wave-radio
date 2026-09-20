package com.example.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import com.example.ui.theme.CyberTheme

@Composable
fun ProfileScreen(
    viewModel: MainViewModel,
    onOpenWebsite: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val accentPink = Color(0xFFFF2E93)
    val userName by viewModel.userName.collectAsState()
    val userAvatarSeed by viewModel.userAvatarSeed.collectAsState()
    val favoriteStations by viewModel.favoriteStations.collectAsState(initial = emptyList())

    val displayName = if (userName.isBlank() || userName == "User") "Wave Radio User" else userName

    var nameInput by remember(userName) { mutableStateOf(displayName) }
    var selectedSeed by remember(userAvatarSeed) { mutableStateOf(userAvatarSeed) }
    var showEditProfile by remember { mutableStateOf(false) }

    val avatarOptions = ALL_AVATAR_OPTIONS
    val currentAvatarOption = getAvatarOptionForSeed(selectedSeed)

    val imageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                add(SvgDecoder.Factory())
            }
            .build()
    }

    val mainAvatarUrl = getAvatarUrlForSeed(selectedSeed, size = 256)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberTheme.AppBackground),
        contentAlignment = Alignment.TopCenter
    ) {
        // Subtle top ambient gradient lighting (magenta/purple glow, soft and elegant)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0x22FF2E93),
                            Color(0x108A2BE2),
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
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ============================================================
            // 1. HEADER (Clean top-right, no Settings or VIP buttons)
            // ============================================================
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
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
            // 2. PROFILE CARD (Glassmorphic, avatar, badge, stats, edit button)
            // ============================================================
            item {
                val profileCardShape = RoundedCornerShape(24.dp)
                val cardBorder = Brush.linearGradient(
                    listOf(
                        accentPink.copy(alpha = 0.55f),
                        Color(0xFF8A2BE2).copy(alpha = 0.35f),
                        Color(0x18FFFFFF)
                    )
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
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
                                    Color(0xF0151224),
                                    Color(0xF00D0A18)
                                )
                            )
                        )
                        .border(1.2.dp, cardBorder, profileCardShape)
                        .padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        // User Avatar with circular pink/magenta border & overlapping crown badge
                        Box(
                            modifier = Modifier.size(88.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            // Circular Avatar Container with Pink/Magenta Border
                            Box(
                                modifier = Modifier
                                    .size(82.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF1B142E))
                                    .border(2.5.dp, accentPink, CircleShape),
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

                            // Small premium/crown-style badge overlapping the avatar
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .align(Alignment.BottomEnd)
                                    .offset(x = 2.dp, y = 2.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                Color(0xFFFF2E93),
                                                Color(0xFFFFB300)
                                            )
                                        )
                                    )
                                    .border(2.dp, Color(0xFF100D1C), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WorkspacePremium,
                                    contentDescription = "Premium Badge",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // User Name
                        Text(
                            text = displayName,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )

                        // Small Accent Subtitle: "Neon Vibes"
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Neon Vibes",
                            fontSize = 12.sp,
                            color = accentPink,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.5.sp
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        // Compact Three-Column Statistics Section
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0x0CFFFFFF))
                                .border(1.dp, Color(0x12FFFFFF), RoundedCornerShape(16.dp))
                                .padding(vertical = 12.dp, horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 1. Live Sessions: 991 Live
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Radio,
                                        contentDescription = null,
                                        tint = accentPink,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Live Sessions",
                                        fontSize = 10.5.sp,
                                        color = CyberTheme.TextMuted,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "991 Live",
                                    fontSize = 14.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(26.dp)
                                    .background(Color(0x1AFFFFFF))
                            )

                            // 2. Member Since: July 2024
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CalendarMonth,
                                        contentDescription = null,
                                        tint = Color(0xFF00F0FF),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Member Since",
                                        fontSize = 10.5.sp,
                                        color = CyberTheme.TextMuted,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "July 2024",
                                    fontSize = 14.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(26.dp)
                                    .background(Color(0x1AFFFFFF))
                            )

                            // 3. Saved Stations: 0 Stations (dynamic)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Favorite,
                                        contentDescription = null,
                                        tint = Color(0xFFFF3366),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Saved Stations",
                                        fontSize = 10.5.sp,
                                        color = CyberTheme.TextMuted,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "${favoriteStations.size} Stations",
                                    fontSize = 14.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // "Edit Profile Details" Rounded Outlined Button
                        OutlinedButton(
                            onClick = { showEditProfile = !showEditProfile },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = Color.White
                            ),
                            border = BorderStroke(1.dp, accentPink.copy(alpha = 0.5f)),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                            modifier = Modifier.height(38.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (showEditProfile) Icons.Default.Check else Icons.Default.Edit,
                                    contentDescription = "Edit Profile Details",
                                    modifier = Modifier.size(14.dp),
                                    tint = accentPink
                                )
                                Text(
                                    text = if (showEditProfile) "Close Editor" else "Edit Profile Details",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }

                        // Inline Expandable Profile Editor (preserves existing editing functionality)
                        AnimatedVisibility(visible = showEditProfile) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedTextField(
                                    value = nameInput,
                                    onValueChange = { nameInput = it },
                                    label = { Text("Display Name", color = CyberTheme.TextMuted, fontSize = 11.sp) },
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = accentPink,
                                        unfocusedBorderColor = Color(0x22FFFFFF),
                                        focusedLabelColor = accentPink,
                                        unfocusedLabelColor = CyberTheme.TextMuted,
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Text(
                                    text = "Choose Avatar:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = CyberTheme.TextMuted
                                )

                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(3),
                                    modifier = Modifier.height(180.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    itemsIndexed(avatarOptions) { _, item ->
                                        val isSelected = item == currentAvatarOption
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isSelected) accentPink.copy(alpha = 0.2f) else Color(0x0EFFFFFF))
                                                .border(
                                                    width = if (isSelected) 1.5.dp else 0.5.dp,
                                                    color = if (isSelected) accentPink else Color(0x14FFFFFF),
                                                    shape = RoundedCornerShape(10.dp)
                                                )
                                                .clickable { selectedSeed = item.seed }
                                                .padding(vertical = 6.dp, horizontal = 4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) accentPink.copy(alpha = 0.3f) else Color(0x15FFFFFF)),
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
                                                fontSize = 9.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isSelected) Color.White else CyberTheme.TextMuted,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        viewModel.updateProfile(nameInput.ifBlank { "Wave Radio User" }, selectedSeed)
                                        showEditProfile = false
                                        Toast.makeText(context, "Profile updated successfully!", Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = accentPink),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp)
                                ) {
                                    Text(text = "Save Profile", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }

            // ============================================================
            // 3. SETTINGS CARD (Prominent card directly below profile card)
            // ============================================================
            item {
                val settingsCardShape = RoundedCornerShape(20.dp)
                val settingsBorder = Brush.horizontalGradient(
                    listOf(
                        accentPink.copy(alpha = 0.7f),
                        Color(0xFF8A2BE2).copy(alpha = 0.4f),
                        accentPink.copy(alpha = 0.25f)
                    )
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 10.dp,
                            shape = settingsCardShape,
                            ambientColor = Color(0x66000000),
                            spotColor = Color(0x44FF2E93)
                        )
                        .clip(settingsCardShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xF2181226),
                                    Color(0xF20F0B1A)
                                )
                            )
                        )
                        .border(1.2.dp, settingsBorder, settingsCardShape)
                        .clickable(
                            onClick = onNavigateToSettings,
                            onClickLabel = "Open App Settings"
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Gear icon inside a rounded square with subtle glow
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.radialGradient(
                                        listOf(
                                            accentPink.copy(alpha = 0.28f),
                                            Color(0xFF221535)
                                        )
                                    )
                                )
                                .border(1.dp, accentPink.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings Icon",
                                tint = accentPink,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Settings",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Playback, theme, language, and more",
                                fontSize = 12.sp,
                                color = CyberTheme.TextMuted,
                                lineHeight = 16.sp
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        // Circular arrow/chevron button on the right
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(accentPink.copy(alpha = 0.15f))
                                .border(1.dp, accentPink.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Open Settings",
                                tint = accentPink,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // ============================================================
            // 4. PROFILE ACTIONS (ONE compact card: Share, Website, Rate)
            // ============================================================
            item {
                val actionsCardShape = RoundedCornerShape(20.dp)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(actionsCardShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xF0141122),
                                    Color(0xF00D0A16)
                                )
                            )
                        )
                        .border(1.dp, Color(0x18FFFFFF), actionsCardShape)
                        .padding(vertical = 4.dp, horizontal = 16.dp)
                ) {
                    // 1. Share Wave Radio
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clickable {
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
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x14FFFFFF)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Share",
                                    tint = accentPink,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "Share Wave Radio",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = CyberTheme.TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    HorizontalDivider(color = Color(0x0EFFFFFF))

                    // 2. Wave Radio Website (Directly opens website when tapped)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clickable {
                                onOpenWebsite()
                            }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x14FFFFFF)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Public,
                                    contentDescription = "Wave Radio Website",
                                    tint = Color(0xFF00F0FF),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "Wave Radio Website",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = CyberTheme.TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    HorizontalDivider(color = Color(0x0EFFFFFF))

                    // 3. Rate Wave Radio
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 52.dp)
                            .clickable {
                                try {
                                    val rateIntent = Intent(
                                        Intent.ACTION_VIEW,
                                        android.net.Uri.parse("market://details?id=${context.packageName}")
                                    )
                                    rateIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    context.startActivity(rateIntent)
                                } catch (e: Exception) {
                                    try {
                                        val webRateIntent = Intent(
                                            Intent.ACTION_VIEW,
                                            android.net.Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}")
                                        )
                                        webRateIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(webRateIntent)
                                    } catch (e2: Exception) {
                                        Toast.makeText(context, "Thank you for supporting Wave Radio! ⭐⭐⭐⭐⭐", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0x14FFFFFF)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Rate",
                                    tint = Color(0xFFFFD700),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "Rate Wave Radio",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = CyberTheme.TextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // ============================================================
            // 5. VERSION FOOTER
            // ============================================================
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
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
    }
}
