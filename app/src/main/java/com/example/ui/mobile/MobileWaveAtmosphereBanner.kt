package com.example.ui.mobile

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.PowerManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pure JVM-testable formatting & time helpers for the Dynamic Wave Atmosphere Welcome Panel.
 */
object WaveAtmosphereClockFormatter {

    /**
     * Formats 24-hour (hourOfDay, minute) into a clean 12-hour digital string
     * WITHOUT AM/PM, WITHOUT seconds, and WITHOUT leading zero on hours (e.g. "8:30", "12:05").
     */
    fun format12HourNoAmPm(hourOfDay24: Int, minute: Int): String {
        val normHour = ((hourOfDay24 % 24) + 24) % 24
        val normMin = minute.coerceIn(0, 59)
        val hour12 = when (val mod = normHour % 12) {
            0 -> 12
            else -> mod
        }
        return "%d:%02d".format(hour12, normMin)
    }

    /**
     * Extracts the clean saved user profile name to display directly beneath "Welcome back,".
     */
    fun resolveProfileDisplayName(rawName: String?): String {
        val cleaned = rawName?.trim().orEmpty()
        val generic = setOf("", "user", "wave radio user", "guest")
        if (cleaned.lowercase() in generic) return "Listener"
        return cleaned.take(24)
    }
}

/**
 * Dynamic Wave Atmosphere Welcome Panel:
 * - Four distinct animated environments driven by local device time:
 *   Morning (Golden Dawn, 5 AM–12 PM), Afternoon (Azure Sky, 12 PM–5 PM),
 *   Evening (Crimson Horizon, 5 PM–9 PM), Night (Cosmic Aurora, 9 PM–5 AM).
 * - Multi-layer programmatic Canvas animations: top aurora ribbons & atmospheric particles,
 *   celestial sun/moon with orbital ring, mountain silhouettes (evening), and 4–6 layered
 *   sinusoidal musical waveforms at the bottom.
 * - Interactive tap ripple + subtle optional gravity tilt parallax.
 * - Minute-boundary BroadcastReceiver clock (12h, no AM/PM, no seconds, no date) isolated
 *   so clock updates never rebuild the ambient Canvas.
 * - Automatic performance scaling on low-RAM / battery-saver devices, lifecycle pause when
 *   backgrounded or covered, and static Reduce Motion support.
 */
@Composable
fun DynamicWaveAtmosphereWelcomePanel(
    userName: String,
    isVisible: Boolean,
    reduceAnimations: Boolean,
    isScrolling: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalMobilePalette.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var isLifecycleResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    // Track local hour only so time-of-day environments transition smoothly with minimal recomposition
    val initialCal = remember { Calendar.getInstance() }
    var currentHour by remember { mutableIntStateOf(initialCal.get(Calendar.HOUR_OF_DAY)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isLifecycleResumed = true
                    val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                    if (h != currentHour) currentHour = h
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isLifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                if (h != currentHour) currentHour = h
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        runCatching { context.registerReceiver(receiver, filter) }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    val qualityTier = com.example.ui.rememberAnimationQualityTier(
        userReduceMotion = reduceAnimations,
        refreshKey = isLifecycleResumed,
        isScrolling = isScrolling
    )
    val shouldAnimate = isVisible && isLifecycleResumed && qualityTier.allowsContinuousMotion
    val period = remember(currentHour) { MobileBannerTimePeriod.fromHour(currentHour) }
    val displayName = remember(userName) { WaveAtmosphereClockFormatter.resolveProfileDisplayName(userName) }

    // Optional lightweight tilt parallax (gravity sensor at UI rate, auto-unregistered when paused)
    var tiltX by remember { mutableStateOf(0f) }
    var tiltY by remember { mutableStateOf(0f) }

    DisposableEffect(context, shouldAnimate, qualityTier) {
        if (!shouldAnimate || !qualityTier.allowsParallaxSensor) {
            tiltX = 0f
            tiltY = 0f
            onDispose { }
        } else {
            val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
                ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    val values = event?.values ?: return
                    if (values.size < 2) return
                    val targetX = (values[0] / 9.81f).coerceIn(-1f, 1f)
                    val targetY = ((values[1] - 4.5f) / 9.81f).coerceIn(-1f, 1f)
                    // Smooth low-pass filter so parallax feels silky without jitter
                    tiltX = tiltX * 0.88f + targetX * 0.12f
                    tiltY = tiltY * 0.88f + targetY * 0.12f
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            if (sensorManager != null && sensor != null) {
                runCatching { sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI) }
            }
            onDispose {
                runCatching { sensorManager?.unregisterListener(listener) }
            }
        }
    }

    // Interactive touch ripple state
    var rippleCenter by remember { mutableStateOf(Offset.Unspecified) }
    val rippleProgress = remember { Animatable(1f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(168.dp)
            .clip(RoundedCornerShape(18.dp))
            .pointerInput(reduceAnimations) {
                detectTapGestures { tapOffset ->
                    if (!reduceAnimations) {
                        rippleCenter = tapOffset
                        scope.launch {
                            rippleProgress.snapTo(0f)
                            rippleProgress.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
                            )
                        }
                    }
                }
            }
            .testTag("mobile_welcome_banner_${period.name.lowercase()}")
    ) {
        // Smooth transition when the time-of-day environment changes
        AnimatedContent(
            targetState = period,
            transitionSpec = {
                fadeIn(tween(if (!qualityTier.allowsContinuousMotion) 0 else 500))
                    .togetherWith(fadeOut(tween(if (!qualityTier.allowsContinuousMotion) 0 else 380)))
            },
            modifier = Modifier.fillMaxSize(),
            label = "wave_atmosphere_environment"
        ) { activePeriod ->
            AtmosphereAnimatedBackdrop(
                period = activePeriod,
                accentColor = palette.primaryAccent,
                animate = shouldAnimate,
                qualityTier = qualityTier,
                tiltX = tiltX,
                tiltY = tiltY,
                rippleCenter = rippleCenter,
                rippleProgress = rippleProgress.value
            )
        }

        // Subtle contrast scrim behind foreground typography so greeting & clock stay crystal-clear
        val isBrightSky = period == MobileBannerTimePeriod.MORNING || period == MobileBannerTimePeriod.AFTERNOON
        val scrimBrush = remember(isBrightSky) {
            Brush.horizontalGradient(
                colors = if (isBrightSky) {
                    listOf(Color(0x3D0B172A), Color(0x180B172A), Color(0x2E0B172A))
                } else {
                    listOf(Color(0x52090A1A), Color(0x20090A1A), Color(0x3D090A1A))
                }
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(scrimBrush)
        )

        // Personalized Welcome Greeting + Isolated Animated 12-Hour Digital Clock
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Welcome back,",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.3).sp,
                    color = Color(0xF5FFFFFF),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("mobile_welcome_label")
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = displayName,
                    fontSize = 27.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("mobile_welcome_username")
                )
            }

            IsolatedAnimatedDigitalClock(
                reduceAnimations = !qualityTier.allowsContinuousMotion
            )
        }
    }
}

@Composable
private fun IsolatedAnimatedDigitalClock(
    reduceAnimations: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var formattedTime by remember {
        val cal = Calendar.getInstance()
        mutableStateOf(
            WaveAtmosphereClockFormatter.format12HourNoAmPm(
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE)
            )
        )
    }

    val refreshTime = remember {
        {
            val cal = Calendar.getInstance()
            val next = WaveAtmosphereClockFormatter.format12HourNoAmPm(
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE)
            )
            if (next != formattedTime) formattedTime = next
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTime()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                refreshTime()
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        runCatching { context.registerReceiver(receiver, filter) }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    val clockStyle = remember {
        TextStyle(
            fontSize = 50.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = (-1.5).sp,
            fontFeatureSettings = "tnum",
            color = Color.White,
            shadow = Shadow(
                color = Color(0x45000000),
                offset = Offset(0f, 3f),
                blurRadius = 10f
            )
        )
    }

    Row(
        modifier = modifier.testTag("mobile_welcome_clock"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        formattedTime.forEachIndexed { index, ch ->
            if (ch == ':' || reduceAnimations) {
                Text(
                    text = ch.toString(),
                    style = clockStyle,
                    maxLines = 1,
                    softWrap = false
                )
            } else {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        (slideInVertically(animationSpec = tween(320, easing = FastOutSlowInEasing)) { height -> height / 2 } +
                            fadeIn(animationSpec = tween(240)))
                            .togetherWith(
                                slideOutVertically(animationSpec = tween(280, easing = FastOutSlowInEasing)) { height -> -height / 2 } +
                                    fadeOut(animationSpec = tween(200))
                            )
                    },
                    label = "clock_digit_$index"
                ) { digit ->
                    Text(
                        text = digit.toString(),
                        style = clockStyle,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

private val NIGHT_STAR_COORDS: Array<FloatArray> = arrayOf(
    floatArrayOf(0.14f, 0.22f, 1.8f, 0.0f),
    floatArrayOf(0.28f, 0.16f, 1.4f, 1.1f),
    floatArrayOf(0.45f, 0.26f, 2.0f, 2.3f),
    floatArrayOf(0.56f, 0.14f, 1.5f, 3.4f),
    floatArrayOf(0.84f, 0.20f, 1.9f, 4.2f),
    floatArrayOf(0.91f, 0.46f, 1.6f, 5.1f),
    floatArrayOf(0.40f, 0.56f, 1.4f, 1.8f),
    floatArrayOf(0.54f, 0.48f, 1.7f, 2.9f)
)

@Composable
private fun AtmosphereAnimatedBackdrop(
    period: MobileBannerTimePeriod,
    accentColor: Color,
    animate: Boolean,
    qualityTier: com.example.ui.AnimationQualityTier,
    tiltX: Float,
    tiltY: Float,
    rippleCenter: Offset,
    rippleProgress: Float
) {
    // Reusable Path pool — zero per-frame Path allocations during 60 FPS animation
    val paths = remember { List(10) { Path() } }
    val lowComplexity = !qualityTier.allowsParticles

    val wavePhase: Float
    val slowDrift: Float
    val celestialFloat: Float
    val orbitalDeg: Float

    if (animate) {
        val transition = rememberInfiniteTransition(label = "wave_atmosphere_${period.name}")
        val wp by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "atmosphere_wave_phase"
        )
        val sd by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "atmosphere_slow_drift"
        )
        val cf by transition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "atmosphere_celestial_float"
        )
        val od by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "atmosphere_orbital"
        )
        wavePhase = wp
        slowDrift = sd
        celestialFloat = cf
        orbitalDeg = od
    } else {
        wavePhase = 0.6f
        slowDrift = 0.25f
        celestialFloat = 0f
        orbitalDeg = 28f
    }

    val skyColors = remember(period) {
        when (period) {
            // Morning — Golden Dawn: refreshing blue top to warm golden dawn horizon
            MobileBannerTimePeriod.MORNING -> listOf(
                Color(0xFF1D6FA5),
                Color(0xFF3E9DC8),
                Color(0xFFE7A967)
            )
            // Afternoon — Azure Sky: bright azure blue and crisp cyan atmosphere
            MobileBannerTimePeriod.AFTERNOON -> listOf(
                Color(0xFF0A66C2),
                Color(0xFF1995D6),
                Color(0xFF38BDF8)
            )
            // Evening — Crimson Horizon: cinematic deep purple to crimson to sunset orange
            MobileBannerTimePeriod.EVENING -> listOf(
                Color(0xFF281242),
                Color(0xFF8C214A),
                Color(0xFFDF5A2B)
            )
            // Night — Cosmic Aurora: deep midnight navy to royal indigo/purple
            MobileBannerTimePeriod.NIGHT -> listOf(
                Color(0xFF0A0F2C),
                Color(0xFF1A164B),
                Color(0xFF2F1B5E)
            )
        }
    }

    val skyBrush = remember(skyColors) { Brush.verticalGradient(colors = skyColors) }
    val wavePalette = remember(period, accentColor) {
        when (period) {
            MobileBannerTimePeriod.MORNING -> listOf(Color(0xFFFDE68A), Color(0xFF2DD4BF), Color(0xFF93C5FD), accentColor, Color(0xFFFBBF24))
            MobileBannerTimePeriod.AFTERNOON -> listOf(Color(0xFFE0F2FE), Color(0xFF38BDF8), Color(0xFF67E8F9), accentColor, Color(0xFFBAE6FD))
            MobileBannerTimePeriod.EVENING -> listOf(Color(0xFFFB923C), Color(0xFFC084FC), Color(0xFFF472B6), accentColor, Color(0xFFFDE047))
            MobileBannerTimePeriod.NIGHT -> listOf(Color(0xFFA78BFA), Color(0xFF2DD4BF), Color(0xFF818CF8), accentColor, Color(0xFF67E8F9))
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val pxX = tiltX * 10.dp.toPx()
        val pxY = tiltY * 6.dp.toPx()

        // 1. Base Sky Gradient (cached outside frame loop)
        drawRect(
            brush = skyBrush,
            size = size
        )

        // 2. Top Aurora Ribbons & Upper Radio-Frequency Atmosphere
        val topRibbon1 = paths[0]
        val topRibbon2 = paths[1]
        val ribbonPrimary = when (period) {
            MobileBannerTimePeriod.MORNING -> Color(0xFF7DD3FC)
            MobileBannerTimePeriod.AFTERNOON -> Color(0xFFBAE6FD)
            MobileBannerTimePeriod.EVENING -> Color(0xFFFDA4AF)
            MobileBannerTimePeriod.NIGHT -> Color(0xFF34D399)
        }
        val ribbonSecondary = when (period) {
            MobileBannerTimePeriod.MORNING -> Color(0xFFFDE68A)
            MobileBannerTimePeriod.AFTERNOON -> Color(0xFF67E8F9)
            MobileBannerTimePeriod.EVENING -> Color(0xFFC084FC)
            MobileBannerTimePeriod.NIGHT -> accentColor
        }

        drawAuroraRibbon(
            path = topRibbon1,
            width = w,
            baseY = h * 0.16f + pxY * 0.35f,
            amp = h * 0.08f,
            phase = wavePhase * 0.8f,
            color = ribbonPrimary.copy(alpha = if (period == MobileBannerTimePeriod.NIGHT) 0.24f else 0.17f),
            strokeWidth = 14.dp.toPx()
        )
        if (!lowComplexity) {
            drawAuroraRibbon(
                path = topRibbon2,
                width = w,
                baseY = h * 0.24f - pxY * 0.25f,
                amp = h * 0.06f,
                phase = -wavePhase * 0.6f + 1.4f,
                color = ribbonSecondary.copy(alpha = if (period == MobileBannerTimePeriod.NIGHT) 0.22f else 0.14f),
                strokeWidth = 10.dp.toPx()
            )
        }

        // 3. Environment-Specific Celestial & Landscape Artwork
        when (period) {
            MobileBannerTimePeriod.MORNING -> {
                val sunCenter = Offset(w * 0.72f + pxX * 0.7f, h * 0.50f + celestialFloat * 5.dp.toPx() + pxY * 0.5f)
                // Soft sunlight aura
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x99FDE68A), Color(0x33F59E0B), Color.Transparent),
                        center = sunCenter,
                        radius = 58.dp.toPx()
                    ),
                    center = sunCenter,
                    radius = 58.dp.toPx()
                )
                // Rotating sunlight rays + orbital ring
                rotate(degrees = orbitalDeg * 0.5f, pivot = sunCenter) {
                    val rayCount = if (lowComplexity) 6 else 10
                    for (i in 0 until rayCount) {
                        val a = (i * (360.0 / rayCount)) * PI / 180.0
                        val r1 = 22.dp.toPx()
                        val r2 = (30 + (i % 2) * 5).dp.toPx()
                        drawLine(
                            color = Color(0x70FEF3C7),
                            start = Offset(sunCenter.x + (cos(a) * r1).toFloat(), sunCenter.y + (sin(a) * r1).toFloat()),
                            end = Offset(sunCenter.x + (cos(a) * r2).toFloat(), sunCenter.y + (sin(a) * r2).toFloat()),
                            strokeWidth = 1.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }
                drawCircle(color = Color(0xFFFFE082), center = sunCenter, radius = 17.dp.toPx())

                // Drifting morning mist & soft clouds
                val cloudShift = ((slowDrift * w * 0.4f) % (w * 0.45f)) - w * 0.15f
                drawSoftCloud(Offset(w * 0.28f + cloudShift + pxX * 0.4f, h * 0.24f), 46.dp.toPx(), 13.dp.toPx(), Color(0x2CFFFFFF))
                drawSoftCloud(Offset(w * 0.60f - cloudShift * 0.5f + pxX * 0.3f, h * 0.68f), 64.dp.toPx(), 12.dp.toPx(), Color(0x28FFF7ED))
            }

            MobileBannerTimePeriod.AFTERNOON -> {
                val sunCenter = Offset(w * 0.74f + pxX * 0.7f, h * 0.30f + celestialFloat * 4.dp.toPx() + pxY * 0.4f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x99FFFBEB), Color(0x4438BDF8), Color.Transparent),
                        center = sunCenter,
                        radius = 56.dp.toPx()
                    ),
                    center = sunCenter,
                    radius = 56.dp.toPx()
                )
                // Crisp rotating orbital halo & sun rays
                drawCircle(
                    color = Color(0x38FFFFFF),
                    radius = 27.dp.toPx(),
                    center = sunCenter,
                    style = Stroke(width = 1.dp.toPx())
                )
                rotate(degrees = orbitalDeg, pivot = sunCenter) {
                    drawCircle(
                        color = Color(0xCCFFFFFF),
                        radius = 2.6.dp.toPx(),
                        center = Offset(sunCenter.x + 27.dp.toPx(), sunCenter.y)
                    )
                }
                drawCircle(color = Color(0xFFFFF8D6), center = sunCenter, radius = 16.dp.toPx())

                // Slowly drifting layered clouds
                val driftA = ((slowDrift * w * 0.55f) % (w * 0.7f)) - w * 0.2f
                val driftB = ((slowDrift * w * 0.35f) % (w * 0.6f)) - w * 0.1f
                drawSoftCloud(Offset(w * 0.35f + driftA + pxX * 0.4f, h * 0.22f), 58.dp.toPx(), 16.dp.toPx(), Color(0x36FFFFFF))
                drawSoftCloud(Offset(w * 0.16f + driftB + pxX * 0.6f, h * 0.52f), 48.dp.toPx(), 13.dp.toPx(), Color(0x26FFFFFF))
                if (!lowComplexity) {
                    drawSoftCloud(Offset(w * 0.64f - driftB * 0.4f, h * 0.44f), 42.dp.toPx(), 12.dp.toPx(), Color(0x28E0F2FE))
                }
            }

            MobileBannerTimePeriod.EVENING -> {
                // Setting sun low on crimson horizon
                val sunCenter = Offset(w * 0.66f + pxX * 0.5f, h * 0.62f + celestialFloat * 3.dp.toPx() + pxY * 0.3f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xAAFB923C), Color(0x44F43F5E), Color.Transparent),
                        center = sunCenter,
                        radius = 64.dp.toPx()
                    ),
                    center = sunCenter,
                    radius = 64.dp.toPx()
                )
                drawCircle(color = Color(0xFFFDBA74), center = sunCenter, radius = 19.dp.toPx())

                // Layered mountain silhouettes with subtle parallax motion
                val backMountain = paths[2]
                val frontMountain = paths[3]
                val parallaxFar = sin(slowDrift * 2.0 * PI).toFloat() * 4.dp.toPx() + pxX * 0.35f
                val parallaxNear = sin(slowDrift * 2.0 * PI + 1.0).toFloat() * 7.dp.toPx() + pxX * 0.75f

                backMountain.reset()
                backMountain.moveTo(-20f, h)
                backMountain.lineTo(-20f, h * 0.72f)
                backMountain.lineTo(w * 0.18f + parallaxFar, h * 0.55f)
                backMountain.lineTo(w * 0.38f + parallaxFar, h * 0.68f)
                backMountain.lineTo(w * 0.58f + parallaxFar, h * 0.52f)
                backMountain.lineTo(w * 0.80f + parallaxFar, h * 0.64f)
                backMountain.lineTo(w + 20f, h * 0.54f)
                backMountain.lineTo(w + 20f, h)
                backMountain.close()
                drawPath(path = backMountain, color = Color(0x663B1347))

                frontMountain.reset()
                frontMountain.moveTo(-20f, h)
                frontMountain.lineTo(-20f, h * 0.82f)
                frontMountain.lineTo(w * 0.14f + parallaxNear, h * 0.68f)
                frontMountain.lineTo(w * 0.34f + parallaxNear, h * 0.80f)
                frontMountain.lineTo(w * 0.64f + parallaxNear, h * 0.67f)
                frontMountain.lineTo(w * 0.86f + parallaxNear, h * 0.76f)
                frontMountain.lineTo(w + 20f, h * 0.70f)
                frontMountain.lineTo(w + 20f, h)
                frontMountain.close()
                drawPath(path = frontMountain, color = Color(0x99230D36))
            }

            MobileBannerTimePeriod.NIGHT -> {
                // Floating luminous crescent moon + orbital ring
                val moonCenter = Offset(w * 0.70f + pxX * 0.65f, h * 0.33f + celestialFloat * 4.5.dp.toPx() + pxY * 0.45f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x66C4B5FD), Color(0x2238BDF8), Color.Transparent),
                        center = moonCenter,
                        radius = 48.dp.toPx()
                    ),
                    center = moonCenter,
                    radius = 48.dp.toPx()
                )
                drawCircle(
                    color = Color(0x33C4B5FD),
                    radius = 25.dp.toPx(),
                    center = moonCenter,
                    style = Stroke(width = 1.dp.toPx())
                )
                rotate(degrees = orbitalDeg, pivot = moonCenter) {
                    drawCircle(
                        color = Color(0xCC5EEAD4),
                        radius = 2.2.dp.toPx(),
                        center = Offset(moonCenter.x + 25.dp.toPx(), moonCenter.y)
                    )
                }
                drawCircle(color = Color(0xFFF5F3FF), center = moonCenter, radius = 15.dp.toPx())
                drawCircle(
                    color = Color(0xFF171444),
                    center = Offset(moonCenter.x - 6.dp.toPx(), moonCenter.y - 3.dp.toPx()),
                    radius = 13.dp.toPx()
                )

                // Softly twinkling stars & floating cosmic particles (reuses top-level constant array)
                val starLimit = if (lowComplexity) 4 else NIGHT_STAR_COORDS.size
                for (i in 0 until starLimit) {
                    val s = NIGHT_STAR_COORDS[i]
                    val twinkle = (0.35f + 0.65f * (0.5f + 0.5f * sin(wavePhase + s[3]))).coerceIn(0.2f, 1f)
                    val driftParticleY = sin(wavePhase * 0.5f + s[3]) * 3.dp.toPx()
                    drawCircle(
                        color = Color(0xFFE9D5FF).copy(alpha = twinkle),
                        radius = s[2].dp.toPx(),
                        center = Offset(w * s[0] + pxX * 0.25f, h * s[1] + driftParticleY)
                    )
                }
            }
        }

        // Moving subtle atmospheric light particles across top/mid region (all environments)
        if (!lowComplexity) {
            val particleColor = when (period) {
                MobileBannerTimePeriod.MORNING -> Color(0xFFFDE68A)
                MobileBannerTimePeriod.AFTERNOON -> Color(0xFFFFFFFF)
                MobileBannerTimePeriod.EVENING -> Color(0xFFFDBA74)
                MobileBannerTimePeriod.NIGHT -> Color(0xFF5EEAD4)
            }
            val particleCount = if (qualityTier == com.example.ui.AnimationQualityTier.FULL) 5 else 3
            for (i in 0 until particleCount) {
                val fracX = ((i * 0.21f + slowDrift * (0.4f + i * 0.08f)) % 1.0f)
                val fracY = 0.18f + (i % 3) * 0.14f + sin(wavePhase + i) * 0.04f
                val alpha = (0.22f + 0.30f * (0.5f + 0.5f * sin(wavePhase + i * 1.3f))).coerceIn(0.12f, 0.55f)
                drawCircle(
                    color = particleColor.copy(alpha = alpha),
                    radius = (1.6f + (i % 2) * 0.8f).dp.toPx(),
                    center = Offset(w * fracX, h * fracY)
                )
            }
        }

        // 4. Bottom Layered Musical Waveforms scaled dynamically by AnimationQualityTier
        val waveCount = qualityTier.waveLayerCount.coerceAtMost(wavePalette.size)
        val stepPx = qualityTier.waveStepPx

        for (layer in 0 until waveCount) {
            val path = paths[4 + layer]
            path.reset()
            val baseY = h * (0.80f + layer * 0.035f) + pxY * (0.15f + layer * 0.08f)
            val amp = h * (0.055f - layer * 0.007f).coerceAtLeast(0.018f)
            val freq = 0.014f + layer * 0.0055f
            val speed = 1.0f + layer * 0.38f
            val dir = if (layer % 2 == 0) 1f else -1f

            var x = 0f
            var first = true
            while (x <= w + stepPx) {
                val clampedX = x.coerceAtMost(w)
                val edge = sin((clampedX / w) * PI).toFloat().coerceIn(0.18f, 1f)
                val y = baseY + sin(clampedX * freq + dir * wavePhase * speed + layer * 1.1f) * amp * edge
                if (first) {
                    path.moveTo(clampedX, y)
                    first = false
                } else {
                    path.lineTo(clampedX, y)
                }
                x += stepPx
            }

            drawPath(
                path = path,
                color = wavePalette[layer].copy(alpha = (0.42f - layer * 0.055f).coerceAtLeast(0.16f)),
                style = Stroke(
                    width = (1.9f - layer * 0.22f).coerceAtLeast(0.9f).dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }

        // 5. Interactive Touch Ripple (subtle expanding light ring when user taps the panel)
        if (rippleCenter != Offset.Unspecified && rippleProgress < 0.99f) {
            val maxR = w * 0.42f
            val r = 10.dp.toPx() + maxR * rippleProgress
            val a = ((1f - rippleProgress) * 0.42f).coerceIn(0f, 1f)
            drawCircle(
                color = Color.White.copy(alpha = a),
                radius = r,
                center = rippleCenter,
                style = Stroke(width = 1.8.dp.toPx())
            )
            drawCircle(
                color = accentColor.copy(alpha = a * 0.65f),
                radius = r * 0.72f,
                center = rippleCenter,
                style = Stroke(width = 1.2.dp.toPx())
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawAuroraRibbon(
    path: Path,
    width: Float,
    baseY: Float,
    amp: Float,
    phase: Float,
    color: Color,
    strokeWidth: Float
) {
    path.reset()
    val step = 12f
    var x = 0f
    var first = true
    while (x <= width + step) {
        val cx = x.coerceAtMost(width)
        val y = baseY + sin(cx * 0.011f + phase) * amp
        if (first) {
            path.moveTo(cx, y)
            first = false
        } else {
            path.lineTo(cx, y)
        }
        x += step
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSoftCloud(
    topLeft: Offset,
    width: Float,
    height: Float,
    color: Color
) {
    drawRoundRect(
        color = color,
        topLeft = topLeft,
        size = Size(width, height),
        cornerRadius = CornerRadius(height / 2f, height / 2f)
    )
    drawCircle(
        color = color,
        radius = height * 0.58f,
        center = Offset(topLeft.x + width * 0.35f, topLeft.y + height * 0.25f)
    )
    drawCircle(
        color = color,
        radius = height * 0.46f,
        center = Offset(topLeft.x + width * 0.65f, topLeft.y + height * 0.32f)
    )
}
