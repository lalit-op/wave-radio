package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.firebase.SyncStatus
import com.example.firebase.UserAuthState
import com.example.ui.theme.CyberTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun Context.findActivity(): Activity? {
    var cur = this
    while (cur is ContextWrapper) {
        if (cur is Activity) return cur
        cur = cur.baseContext
    }
    return null
}

/**
 * Premium Cyberpunk Firebase Auth & Cloud Firestore Persistence Card.
 * Enables Google Sign-In, Email Sign-In, and Guest Sign-In with real-time
 * Firestore database synchronization for favorites, listening stats, and profile data.
 */
@Composable
fun FirebaseAuthCard(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier,
    onNavigateToSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val authState by viewModel.userAuthState.collectAsState()
    val syncStatus by viewModel.firestoreSyncStatus.collectAsState()
    val favoriteStations by viewModel.favoriteStations.collectAsState(initial = emptyList())
    val streakData by viewModel.streakData.collectAsState()

    var showEmailDialog by remember { mutableStateOf(false) }

    val accentPink = Color(0xFFFF2E93)
    val accentBlue = Color(0xFF00D2FF)
    val accentPurple = Color(0xFF8A2BE2)
    val firebaseOrange = Color(0xFFFF9100)
    val successGreen = Color(0xFF00E676)

    // Pulsing animation for active sync status indicator
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("firebase_auth_card"),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF140D26).copy(alpha = 0.85f),
        border = BorderStroke(
            1.dp,
            Brush.horizontalGradient(
                listOf(
                    firebaseOrange.copy(alpha = 0.7f),
                    accentPurple.copy(alpha = 0.5f),
                    accentBlue.copy(alpha = 0.4f)
                )
            )
        ),
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header Row: Firebase Cloud Branding & Database Status Chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(firebaseOrange, Color(0xFFFF3D00))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = "Cloud Database",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column {
                        Text(
                            text = "FIREBASE CLOUD",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                            color = Color.White
                        )
                        Text(
                            text = "Auth & Firestore Database",
                            fontSize = 10.sp,
                            color = CyberTheme.TextMuted,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Database Status Chip
                val statusText = when (authState) {
                    is UserAuthState.SignedIn -> "FIRESTORE ACTIVE"
                    UserAuthState.Loading -> "CONNECTING..."
                    else -> "LOCAL ROOM DB"
                }
                val chipColor = when (authState) {
                    is UserAuthState.SignedIn -> successGreen
                    UserAuthState.Loading -> firebaseOrange
                    else -> accentBlue
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = chipColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, chipColor.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(chipColor.copy(alpha = pulseAlpha))
                        )
                        Text(
                            text = statusText,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = chipColor,
                            letterSpacing = 0.5.sp
                        )
                    }
                }
            }

            // Divider
            HorizontalDivider(
                color = Color(0x18FFFFFF),
                thickness = 1.dp
            )

            // Content Based on Auth State
            when (val state = authState) {
                is UserAuthState.SignedIn -> {
                    // USER SIGNED IN VIEW
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // User Avatar / Photo
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(accentPurple.copy(alpha = 0.3f))
                                .border(1.5.dp, accentBlue, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!state.photoUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = state.photoUrl,
                                    contentDescription = "User Photo",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            } else {
                                Icon(
                                    imageVector = if (state.isAnonymous) Icons.Default.PersonOutline else Icons.Default.Person,
                                    contentDescription = "Account",
                                    tint = accentBlue,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = state.displayName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = if (state.isAnonymous) Color(0x22FFFFFF) else Color(0x2200D2FF),
                                    border = BorderStroke(0.5.dp, if (state.isAnonymous) Color(0x40FFFFFF) else accentBlue.copy(alpha = 0.6f))
                                ) {
                                    Text(
                                        text = if (state.isAnonymous) "Guest" else "Google Auth",
                                        fontSize = 9.sp,
                                        color = if (state.isAnonymous) Color.LightGray else accentBlue,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = state.email,
                                fontSize = 11.sp,
                                color = CyberTheme.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Cloud Sync Stats Box
                    val syncMsg = when (syncStatus) {
                        is SyncStatus.Synced -> {
                            val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
                            "Synced at ${timeFormat.format(Date((syncStatus as SyncStatus.Synced).lastSyncTimestamp))}"
                        }
                        SyncStatus.Syncing -> "Uploading & syncing with Firestore..."
                        is SyncStatus.Error -> "Sync warning: ${(syncStatus as SyncStatus.Error).message.take(40)}..."
                        else -> "Firestore connected & cloud cache active"
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0x0EFFFFFF),
                        border = BorderStroke(1.dp, Color(0x18FFFFFF))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = "Cloud Synced",
                                        tint = successGreen,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = syncMsg,
                                        fontSize = 10.5.sp,
                                        color = Color.White.copy(alpha = 0.9f),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Text(
                                    text = "Backed up: ${favoriteStations.size} Favorites • ${streakData.currentStreak}d Streak",
                                    fontSize = 9.5.sp,
                                    color = CyberTheme.TextMuted
                                )
                            }
                        }
                    }

                    // Action Buttons Row: "Sync Now" & "Sign Out"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Sync Now Button
                        Surface(
                            onClick = {
                                viewModel.triggerCloudSync()
                                Toast.makeText(context, "Syncing with Firestore...", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0x1A00D2FF),
                            border = BorderStroke(1.dp, accentBlue.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("firestore_sync_now_button")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = "Sync Now",
                                    tint = accentBlue,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Sync Now",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        // Sign Out Button
                        Surface(
                            onClick = {
                                viewModel.signOut()
                                Toast.makeText(context, "Signed out of Firebase", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0x1AFF2E93),
                            border = BorderStroke(1.dp, accentPink.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("firebase_sign_out_button")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Logout,
                                    contentDescription = "Sign Out",
                                    tint = accentPink,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Sign Out",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                UserAuthState.Loading -> {
                    // AUTHENTICATING / LOADING VIEW
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = firebaseOrange
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Authenticating with Firebase...",
                            fontSize = 12.sp,
                            color = Color.White,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                else -> {
                    // USER SIGNED OUT VIEW
                    Text(
                        text = "Connect with Google or Firebase to automatically synchronize your favorites, listening streaks, and profile across all devices in real-time.",
                        fontSize = 11.5.sp,
                        color = CyberTheme.TextMuted,
                        lineHeight = 16.sp
                    )

                    // Error banner if any previous attempt failed
                    if (state is UserAuthState.Error) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0x28FF2E93),
                            border = BorderStroke(1.dp, accentPink.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = state.message,
                                    fontSize = 10.5.sp,
                                    color = Color(0xFFFFB4AB),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconButton(
                                    onClick = { viewModel.clearAuthError() },
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Dismiss",
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Primary Button: "Sign In with Google"
                    Surface(
                        onClick = {
                            val activity = context.findActivity()
                            if (activity != null) {
                                viewModel.signInWithGoogle(activity)
                            } else {
                                Toast.makeText(context, "Cannot find host activity", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("google_signin_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            // Google "G" Emblem
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF4285F4),
                                modifier = Modifier.size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "G",
                                        color = Color.White,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Sign in with Google",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1F1F1F)
                            )
                        }
                    }

                    // Secondary Buttons: "Email Sign In" and "Guest Mode"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Email Sign In
                        Surface(
                            onClick = { showEmailDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0x18FFFFFF),
                            border = BorderStroke(1.dp, Color(0x28FFFFFF)),
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .testTag("email_signin_button")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Email,
                                    contentDescription = "Email",
                                    tint = accentBlue,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Email Sign In",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }

                        // Guest Mode (Anonymous)
                        Surface(
                            onClick = {
                                viewModel.signInAnonymously()
                                Toast.makeText(context, "Continuing as Guest with Firebase...", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0x18FFFFFF),
                            border = BorderStroke(1.dp, Color(0x28FFFFFF)),
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .testTag("anonymous_signin_button")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PersonOutline,
                                    contentDescription = "Guest",
                                    tint = firebaseOrange,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Guest Mode",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal Dialog for Email/Password Authentication
    if (showEmailDialog) {
        EmailAuthDialog(
            viewModel = viewModel,
            onDismiss = { showEmailDialog = false }
        )
    }
}

/**
 * Clean modal dialog for Email / Password sign-in or account creation.
 */
@Composable
private fun EmailAuthDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var isRegisterMode by remember { mutableStateOf(false) }
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var isPasswordVisible by remember { mutableStateOf(false) }

    val accentPink = Color(0xFFFF2E93)
    val accentBlue = Color(0xFF00D2FF)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF17102C),
            border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(accentPink, accentBlue))),
            shadowElevation = 16.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isRegisterMode) "Create Firebase Account" else "Firebase Email Sign In",
                        fontSize = 16.sp,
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
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Mode Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x18FFFFFF))
                        .padding(3.dp)
                ) {
                    Surface(
                        onClick = { isRegisterMode = false },
                        shape = RoundedCornerShape(8.dp),
                        color = if (!isRegisterMode) Color(0x3500D2FF) else Color.Transparent,
                        modifier = Modifier.weight(1f).height(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Sign In",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (!isRegisterMode) Color.White else CyberTheme.TextMuted
                            )
                        }
                    }
                    Surface(
                        onClick = { isRegisterMode = true },
                        shape = RoundedCornerShape(8.dp),
                        color = if (isRegisterMode) Color(0x35FF2E93) else Color.Transparent,
                        modifier = Modifier.weight(1f).height(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Register",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isRegisterMode) Color.White else CyberTheme.TextMuted
                            )
                        }
                    }
                }

                // Email Field
                OutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it },
                    label = { Text("Email Address", color = CyberTheme.TextMuted, fontSize = 12.sp) },
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 13.5.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentBlue,
                        unfocusedBorderColor = Color(0x30FFFFFF)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("email_input_field")
                )

                // Password Field
                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = { passwordInput = it },
                    label = { Text("Password", color = CyberTheme.TextMuted, fontSize = 12.sp) },
                    singleLine = true,
                    visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                            Icon(
                                imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = "Toggle password visibility",
                                tint = CyberTheme.TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 13.5.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentBlue,
                        unfocusedBorderColor = Color(0x30FFFFFF)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("password_input_field")
                )

                // Submit Button
                Button(
                    onClick = {
                        val email = emailInput.trim()
                        val pass = passwordInput.trim()
                        if (email.isBlank() || pass.isBlank()) {
                            Toast.makeText(context, "Please enter email and password", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (pass.length < 6) {
                            Toast.makeText(context, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (isRegisterMode) {
                            viewModel.signUpWithEmail(email, pass)
                        } else {
                            viewModel.signInWithEmail(email, pass)
                        }
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (isRegisterMode) accentPink else accentBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("submit_auth_button")
                ) {
                    Text(
                        text = if (isRegisterMode) "Create Account" else "Sign In",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}
