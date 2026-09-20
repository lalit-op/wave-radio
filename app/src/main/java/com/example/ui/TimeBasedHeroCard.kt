package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.Station
import com.example.ui.theme.CyberTheme

enum class DayPeriod {
    MORNING,
    AFTERNOON,
    EVENING,
    NIGHT
}

data class TimeBasedGreetingInfo(
    val period: DayPeriod,
    val greetingHeadline: String,
    val greetingSubtext: String,
    val greetingMotto: String,
    val emoji: String
)

fun getTimeBasedGreetingInfo(hour: Int): TimeBasedGreetingInfo {
    return when (hour) {
        in 5..11 -> TimeBasedGreetingInfo(
            period = DayPeriod.MORNING,
            greetingHeadline = "Good Morning",
            greetingSubtext = "Start your day with great music",
            greetingMotto = "Stay tuned, stay inspired!",
            emoji = "👋"
        )
        in 12..16 -> TimeBasedGreetingInfo(
            period = DayPeriod.AFTERNOON,
            greetingHeadline = "Good Afternoon",
            greetingSubtext = "Enjoy your afternoon with great music",
            greetingMotto = "Stay tuned, stay inspired!",
            emoji = "👋"
        )
        in 17..21 -> TimeBasedGreetingInfo(
            period = DayPeriod.EVENING,
            greetingHeadline = "Good Evening",
            greetingSubtext = "Relax and unwind with great music",
            greetingMotto = "Stay tuned, stay inspired!",
            emoji = "👋"
        )
        else -> TimeBasedGreetingInfo(
            period = DayPeriod.NIGHT,
            greetingHeadline = "Good Night",
            greetingSubtext = "Relax with music before you call it a day",
            greetingMotto = "Stay tuned, stay inspired!",
            emoji = "🌙"
        )
    }
}

/**
 * Beautiful procedural atmospheric vector artwork for each period of the day
 * (Morning sunrise, Afternoon bright daylight, Evening sunset, Night stars & moon).
 * Provides rich landscape depth while keeping text crystal clear via an integrated dark gradient veil.
 */
@Composable
fun TimeAtmosphereCanvas(
    period: DayPeriod,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "atmosphere_canvas_motion")
    val skyShimmer by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sky_shimmer"
    )

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        when (period) {
            DayPeriod.MORNING -> {
                // Fresh sunrise: Soft sky, warm golden sun glow, misty layers
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF132238),
                            Color(0xFF283652),
                            Color(0xFF4A344B),
                            Color(0xFF5E342C)
                        )
                    )
                )

                // Sun rising on horizon (right-center area)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFDF7A).copy(alpha = 0.55f),
                            Color(0xFFFF9438).copy(alpha = 0.35f),
                            Color(0xFFFF5E36).copy(alpha = 0.10f),
                            Color.Transparent
                        ),
                        center = Offset(width * 0.76f, height * 0.48f),
                        radius = height * 0.65f
                    ),
                    center = Offset(width * 0.76f, height * 0.48f),
                    radius = height * 0.65f
                )

                // Mountain ridges
                val ridge1 = Path().apply {
                    moveTo(0f, height * 0.72f)
                    cubicTo(width * 0.3f, height * 0.52f, width * 0.55f, height * 0.68f, width * 0.78f, height * 0.48f)
                    cubicTo(width * 0.88f, height * 0.56f, width * 0.95f, height * 0.50f, width, height * 0.58f)
                    lineTo(width, height)
                    lineTo(0f, height)
                    close()
                }
                drawPath(ridge1, color = Color(0x384D344B))

                val ridge2 = Path().apply {
                    moveTo(0f, height * 0.82f)
                    cubicTo(width * 0.25f, height * 0.70f, width * 0.5f, height * 0.78f, width * 0.75f, height * 0.64f)
                    lineTo(width, height * 0.75f)
                    lineTo(width, height)
                    lineTo(0f, height)
                    close()
                }
                drawPath(ridge2, color = Color(0x661F1A2C))
            }

            DayPeriod.AFTERNOON -> {
                // Crisp daylight: Blue/cyan sky, soft clouds, natural landscape
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0F2642),
                            Color(0xFF163C66),
                            Color(0xFF1B4E75),
                            Color(0xFF132E4A)
                        )
                    )
                )

                // Bright daylight sun glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFE2F4FF).copy(alpha = 0.45f),
                            Color(0xFF48CAE4).copy(alpha = 0.25f),
                            Color.Transparent
                        ),
                        center = Offset(width * 0.82f, height * 0.32f),
                        radius = height * 0.55f
                    ),
                    center = Offset(width * 0.82f, height * 0.32f),
                    radius = height * 0.55f
                )

                // Soft rolling hill silhouettes
                val hills = Path().apply {
                    moveTo(0f, height * 0.68f)
                    cubicTo(width * 0.35f, height * 0.55f, width * 0.65f, height * 0.72f, width, height * 0.58f)
                    lineTo(width, height)
                    lineTo(0f, height)
                    close()
                }
                drawPath(hills, color = Color(0x4010324F))

                val foregroundHill = Path().apply {
                    moveTo(0f, height * 0.84f)
                    cubicTo(width * 0.4f, height * 0.72f, width * 0.7f, height * 0.80f, width, height * 0.72f)
                    lineTo(width, height)
                    lineTo(0f, height)
                    close()
                }
                drawPath(foregroundHill, color = Color(0x600C1B2C))
            }

            DayPeriod.EVENING -> {
                // Dramatic sunset: Orange, pink, purple sky with mountains and warm sun near horizon
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF1C132E),
                            Color(0xFF38153B),
                            Color(0xFF5E1B3E),
                            Color(0xFF5A2522),
                            Color(0xFF2B121F)
                        )
                    )
                )

                // Sun setting near horizon
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFF9E00).copy(alpha = 0.65f),
                            Color(0xFFFF3366).copy(alpha = 0.40f),
                            Color(0xFF9D4EDD).copy(alpha = 0.15f),
                            Color.Transparent
                        ),
                        center = Offset(width * 0.75f, height * 0.55f),
                        radius = height * 0.60f
                    ),
                    center = Offset(width * 0.75f, height * 0.55f),
                    radius = height * 0.60f
                )

                // Mountain silhouettes
                val peak1 = Path().apply {
                    moveTo(0f, height * 0.70f)
                    cubicTo(width * 0.2f, height * 0.56f, width * 0.45f, height * 0.68f, width * 0.68f, height * 0.52f)
                    cubicTo(width * 0.82f, height * 0.60f, width * 0.92f, height * 0.54f, width, height * 0.62f)
                    lineTo(width, height)
                    lineTo(0f, height)
                    close()
                }
                drawPath(peak1, color = Color(0x5535122E))

                val peak2 = Path().apply {
                    moveTo(0f, height * 0.82f)
                    cubicTo(width * 0.32f, height * 0.70f, width * 0.62f, height * 0.78f, width, height * 0.68f)
                    lineTo(width, height)
                    lineTo(0f, height)
                    close()
                }
                drawPath(peak2, color = Color(0x8019081B))
            }

            DayPeriod.NIGHT -> {
                // Deep navy/black sky, glowing moon, stars, subtle mountain silhouette
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF090D1A),
                            Color(0xFF10172B),
                            Color(0xFF161936),
                            Color(0xFF0C0E1F)
                        )
                    )
                )

                // Crescent / luminous moon glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFD4E5FF).copy(alpha = 0.60f),
                            Color(0xFF7B61FF).copy(alpha = 0.25f),
                            Color(0xFF00D4FF).copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(width * 0.82f, height * 0.32f),
                        radius = height * 0.45f
                    ),
                    center = Offset(width * 0.82f, height * 0.32f),
                    radius = height * 0.45f
                )

                // Moon sphere
                drawCircle(
                    color = Color(0xFFF0F4FF).copy(alpha = 0.85f),
                    center = Offset(width * 0.82f, height * 0.32f),
                    radius = 16f
                )
                // Moon dark bite to create crescent
                drawCircle(
                    color = Color(0xFF10172B),
                    center = Offset(width * 0.82f - 5f, height * 0.32f - 4f),
                    radius = 14f
                )

                // Night mountain silhouette
                val nightMountain = Path().apply {
                    moveTo(0f, height * 0.75f)
                    cubicTo(width * 0.25f, height * 0.60f, width * 0.55f, height * 0.72f, width * 0.8f, height * 0.58f)
                    lineTo(width, height * 0.66f)
                    lineTo(width, height)
                    lineTo(0f, height)
                    close()
                }
                drawPath(nightMountain, color = Color(0x66080A14))
            }
        }

        // Dark gradient overlay to guarantee text legibility
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0xF00A0E17),
                    Color(0xD00A0E17),
                    Color(0x750A0E17)
                )
            )
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0x60000000),
                    Color(0x40000000),
                    Color(0x90000000)
                )
            )
        )
    }
}

/**
 * Decorative music element: animated audio visualizer waveform and tagline
 * Displayed at bottom of Hero Greeting card when no radio is playing.
 * Uses smooth, slow color-changing Wave Radio gradient (Orange -> Pink -> Purple -> Blue)
 * with continuous, non-flashing, elegant sinusoidal animation.
 */
@Composable
fun DecorativeMusicBarsTag(
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ambient_waveform_anim")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambient_wave_phase"
    )

    val gradientOffset by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 600f,
        animationSpec = infiniteRepeatable(
            animation = tween(7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ambient_wave_color_shift"
    )

    val waveGradientBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF2E6BFF), // Blue
            Color(0xFF00E5FF), // Cyan
            Color(0xFF9D4EDD), // Purple
            Color(0xFFFF2E93), // Pink
            Color(0xFFFF7A00), // Orange
            Color(0xFF2E6BFF)  // Blue loop
        ),
        start = Offset(gradientOffset, 0f),
        end = Offset(gradientOffset + 280f, 0f),
        tileMode = TileMode.Repeated
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        // Left small decorative waveform
        Canvas(modifier = Modifier.height(10.dp).width(18.dp)) {
            val barCount = 4
            val barWidth = 2.dp.toPx()
            val spacing = 2.dp.toPx()
            val maxH = size.height
            for (i in 0 until barCount) {
                val wave = kotlin.math.sin(phase + i * 0.9f).toFloat()
                val fraction = 0.35f + ((wave + 1f) / 2f) * 0.65f
                val barH = (maxH * fraction).coerceIn(2.5.dp.toPx(), maxH)
                val left = i * (barWidth + spacing)
                val top = (maxH - barH) / 2f
                drawRoundRect(
                    brush = waveGradientBrush,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = "MUSIC FOR A BETTER YOU",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            style = androidx.compose.ui.text.TextStyle(brush = waveGradientBrush),
            letterSpacing = 1.3.sp
        )

        Spacer(modifier = Modifier.width(8.dp))

        // Right small decorative waveform (symmetrical)
        Canvas(modifier = Modifier.height(10.dp).width(18.dp)) {
            val barCount = 4
            val barWidth = 2.dp.toPx()
            val spacing = 2.dp.toPx()
            val maxH = size.height
            for (i in 0 until barCount) {
                val wave = kotlin.math.sin(phase + (barCount - 1 - i) * 0.9f).toFloat()
                val fraction = 0.35f + ((wave + 1f) / 2f) * 0.65f
                val barH = (maxH * fraction).coerceIn(2.5.dp.toPx(), maxH)
                val left = i * (barWidth + spacing)
                val top = (maxH - barH) / 2f
                drawRoundRect(
                    brush = waveGradientBrush,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }
    }
}
