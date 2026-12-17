package com.example.ui

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.Display
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * User-selectable performance profile saved locally under Profile & Settings -> Performance.
 * Default for all users is [AUTOMATIC].
 */
enum class PerformanceProfileMode(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String
) {
    AUTOMATIC(
        id = "automatic",
        label = "Automatic — Recommended",
        shortLabel = "Automatic",
        description = "Adapts visuals, caches, and rendering to RAM, CPU, battery & thermal state"
    ),
    BATTERY_SAVER(
        id = "battery_saver",
        label = "Battery Saver",
        shortLabel = "Battery Saver",
        description = "Minimum decorative resource consumption and lighter image caches"
    ),
    BALANCED(
        id = "balanced",
        label = "Balanced",
        shortLabel = "Balanced",
        description = "Smooth animations and responsive scrolling with efficient battery use"
    ),
    HIGH_PERFORMANCE(
        id = "high_performance",
        label = "High Performance",
        shortLabel = "High",
        description = "Full supported visual experience (still honors thermal & memory safety limits)"
    );

    companion object {
        fun fromId(raw: String?): PerformanceProfileMode {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.id == normalized } ?: AUTOMATIC
        }
    }
}

/**
 * Internal adaptive rendering quality tiers for UI animations & GPU effects.
 * Never overrides or mutates saved preferences — dynamically adapts runtime
 * complexity based on device hardware tier, thermal status, memory pressure, and UI frame timing.
 */
enum class AnimationQualityTier {
    /** Full visual richness: all wave layers, particles, and optional subtle parallax. */
    FULL,

    /** Mid-tier hardware: clean smooth motion with slightly lighter particle density. */
    BALANCED,

    /** Low-RAM, thermal pressure, memory trim, or Battery Saver: lightweight wave layers, no sensors/particles. */
    REDUCED,

    /** Reduce Motion or system animator scale == 0: crisp static presentation, zero continuous loops. */
    STATIC;

    val allowsContinuousMotion: Boolean
        get() = this != STATIC

    val allowsParticles: Boolean
        get() = this == FULL || this == BALANCED

    val allowsParallaxSensor: Boolean
        get() = this == FULL

    val waveLayerCount: Int
        get() = when (this) {
            FULL -> 5
            BALANCED -> 4
            REDUCED -> 2
            STATIC -> 3
        }

    val navWaveLayerCount: Int
        get() = when (this) {
            FULL -> 4
            BALANCED -> 3
            REDUCED -> 2
            STATIC -> 0
        }

    val waveStepPx: Float
        get() = when (this) {
            FULL -> 8f
            BALANCED -> 10f
            REDUCED -> 14f
            STATIC -> 12f
        }

    fun particleCount(defaultFullCount: Int = 5): Int = when (this) {
        FULL -> defaultFullCount
        BALANCED -> (defaultFullCount - 2).coerceAtLeast(2)
        REDUCED, STATIC -> 0
    }
}

/**
 * Snapshot of evaluated device hardware, OS constraints, and adaptive engine budgets.
 */
data class AdaptivePerformanceSnapshot(
    val profileMode: PerformanceProfileMode,
    val resolvedTier: AnimationQualityTier,
    val hardwareProfileName: String,
    val memoryClassMb: Int,
    val availableHeapRatio: Float,
    val cpuCores: Int,
    val refreshRateHz: Float,
    val isLowRamDevice: Boolean,
    val isPowerSaveMode: Boolean,
    val isThermalThrottled: Boolean,
    val isMemoryPressureHigh: Boolean,
    val isUiJanking: Boolean
) {
    val coilMemoryCachePercent: Double
        get() = when {
            isLowRamDevice || isMemoryPressureHigh || profileMode == PerformanceProfileMode.BATTERY_SAVER -> 0.10
            resolvedTier == AnimationQualityTier.REDUCED -> 0.12
            resolvedTier == AnimationQualityTier.BALANCED -> 0.16
            else -> 0.20
        }

    val coilDiskCacheMaxBytes: Long
        get() = when {
            isLowRamDevice || profileMode == PerformanceProfileMode.BATTERY_SAVER -> 24L * 1024 * 1024
            resolvedTier == AnimationQualityTier.BALANCED -> 36L * 1024 * 1024
            else -> 48L * 1024 * 1024
        }

    val coilMaxConcurrentRequests: Int
        get() = when {
            isLowRamDevice || profileMode == PerformanceProfileMode.BATTERY_SAVER -> 4
            resolvedTier == AnimationQualityTier.BALANCED -> 8
            else -> 12
        }

    val allowRgb565Bitmaps: Boolean
        get() = isLowRamDevice || isMemoryPressureHigh || resolvedTier == AnimationQualityTier.REDUCED

    val imageCrossfadeMs: Int
        get() = when (resolvedTier) {
            AnimationQualityTier.STATIC, AnimationQualityTier.REDUCED -> 0
            AnimationQualityTier.BALANCED -> 80
            AnimationQualityTier.FULL -> 120
        }

    val mediaMinBufferMs: Int
        get() = if (isLowRamDevice || profileMode == PerformanceProfileMode.BATTERY_SAVER) 8_000 else 12_000

    val mediaMaxBufferMs: Int
        get() = if (isLowRamDevice || profileMode == PerformanceProfileMode.BATTERY_SAVER) 24_000 else 40_000

    val mediaBufferForPlaybackMs: Int
        get() = if (isLowRamDevice) 1_250 else 1_500

    val mediaBufferForPlaybackAfterRebufferMs: Int
        get() = if (isLowRamDevice) 2_500 else 3_500
}

/**
 * Lightweight passive UI frame-time monitor (zero background threads, zero polling when idle).
 * Tracks an exponential moving average of actual UI frame durations so sustained jank
 * automatically steps down heavy decorative rendering.
 */
object RuntimeJankMonitor {
    private const val SLOW_FRAME_THRESHOLD_MS = 26f
    private const val EMA_ALPHA = 0.15f

    @Volatile
    private var emaFrameTimeMs: Float = 16.6f

    @Volatile
    private var isJankState: Boolean = false

    fun recordFrameDurationMs(frameDurationMs: Float) {
        if (frameDurationMs <= 0f || frameDurationMs > 250f) return
        val next = emaFrameTimeMs * (1f - EMA_ALPHA) + frameDurationMs * EMA_ALPHA
        emaFrameTimeMs = next
        isJankState = next > SLOW_FRAME_THRESHOLD_MS
    }

    fun isSustainedJankDetected(): Boolean = isJankState

    fun currentEmaFrameMs(): Float = emaFrameTimeMs

    internal fun resetForTesting() {
        emaFrameTimeMs = 16.6f
        isJankState = false
    }
}

/**
 * Process-wide adaptive performance coordinator storing the user's [PerformanceProfileMode]
 * and tracking real OS memory-pressure trim callbacks without holding Activity/View references.
 */
object AdaptivePerformanceCoordinator {
    const val PREF_KEY_PERFORMANCE_MODE = "performance_profile_mode"

    private val _profileMode = MutableStateFlow(PerformanceProfileMode.AUTOMATIC)
    val profileMode: StateFlow<PerformanceProfileMode> = _profileMode.asStateFlow()

    private val _memoryTrimLevel = MutableStateFlow(0)
    val memoryTrimLevel: StateFlow<Int> = _memoryTrimLevel.asStateFlow()

    @Volatile
    private var initialized: Boolean = false

    fun loadPreference(context: Context, forceReload: Boolean = false): PerformanceProfileMode {
        if (initialized && !forceReload) return _profileMode.value
        val prefs = context.applicationContext.getSharedPreferences("wavecast_prefs", Context.MODE_PRIVATE)
        val loaded = PerformanceProfileMode.fromId(prefs.getString(PREF_KEY_PERFORMANCE_MODE, null))
        _profileMode.value = loaded
        initialized = true
        return loaded
    }

    fun setProfileMode(context: Context, mode: PerformanceProfileMode) {
        _profileMode.value = mode
        initialized = true
        context.applicationContext.getSharedPreferences("wavecast_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString(PREF_KEY_PERFORMANCE_MODE, mode.id)
            .apply()
    }

    fun reportMemoryTrim(level: Int) {
        _memoryTrimLevel.value = level
    }

    fun clearMemoryTrim() {
        _memoryTrimLevel.value = 0
    }

    fun resolveAdaptiveSnapshot(
        context: Context,
        userReduceMotion: Boolean = false
    ): AdaptivePerformanceSnapshot {
        val mode = loadPreference(context)
        val systemScale = AnimationPerformancePolicy.readSystemAnimatorScale(context)
        val pm = runCatching { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }.getOrNull()
        val isPowerSave = runCatching { pm?.isPowerSaveMode == true }.getOrDefault(false)
        val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { pm?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE }.getOrDefault(0)
        } else {
            0
        }
        val isThermalThrottled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
        val isThermalSevere = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE

        val am = runCatching { context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager }.getOrNull()
        val isLowRam = am?.isLowRamDevice == true
        val memClass = am?.memoryClass ?: 256
        val cores = Runtime.getRuntime().availableProcessors()
        val refreshRate = readDisplayRefreshRateHz(context)
        val availHeapRatio = computeAvailableHeapRatio()
        val trimLevel = _memoryTrimLevel.value
        val isMemoryPressure = trimLevel >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW || availHeapRatio < 0.16f
        val isCriticalMemory = trimLevel >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL || availHeapRatio < 0.08f
        val isJanking = RuntimeJankMonitor.isSustainedJankDetected()

        return AnimationPerformancePolicy.resolveSnapshot(
            profileMode = mode,
            userReduceMotion = userReduceMotion,
            systemAnimatorScale = systemScale,
            isPowerSaveMode = isPowerSave,
            isLowRamDevice = isLowRam,
            memoryClassMb = memClass,
            availableHeapRatio = availHeapRatio,
            availableProcessors = cores,
            refreshRateHz = refreshRate,
            isThermalThrottled = isThermalThrottled,
            isThermalSevere = isThermalSevere,
            isMemoryPressureHigh = isMemoryPressure,
            isCriticalMemoryPressure = isCriticalMemory,
            isUiJanking = isJanking
        )
    }

    private fun readDisplayRefreshRateHz(context: Context): Float = runCatching {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        display?.refreshRate ?: 60f
    }.getOrDefault(60f)

    private fun computeAvailableHeapRatio(): Float = runCatching {
        val rt = Runtime.getRuntime()
        val maxMem = rt.maxMemory().coerceAtLeast(1L)
        val usedMem = (rt.totalMemory() - rt.freeMemory()).coerceAtLeast(0L)
        ((maxMem - usedMem).toFloat() / maxMem.toFloat()).coerceIn(0f, 1f)
    }.getOrDefault(0.5f)
}

/**
 * Pure JVM-testable runtime animation & device performance policy resolver.
 */
object AnimationPerformancePolicy {

    fun resolveTier(
        userReduceMotion: Boolean,
        systemAnimatorScale: Float,
        isPowerSaveMode: Boolean,
        isLowRamDevice: Boolean,
        memoryClassMb: Int = 256,
        availableProcessors: Int = 8,
        profileMode: PerformanceProfileMode = PerformanceProfileMode.AUTOMATIC,
        isThermalThrottled: Boolean = false,
        isThermalSevere: Boolean = false,
        isMemoryPressureHigh: Boolean = false,
        isCriticalMemoryPressure: Boolean = false,
        isUiJanking: Boolean = false,
        availableHeapRatio: Float = 0.5f
    ): AnimationQualityTier {
        // Hard Accessibility Rule: Reduce Motion / 0x animator scale ALWAYS wins
        if (userReduceMotion || systemAnimatorScale <= 0f) {
            return AnimationQualityTier.STATIC
        }
        // Hard Protection Guard: High Performance NEVER overrides OS Battery Saver,
        // severe thermal throttling, or critical memory pressure.
        if (isPowerSaveMode || isThermalSevere || isCriticalMemoryPressure) {
            return AnimationQualityTier.REDUCED
        }

        return when (profileMode) {
            PerformanceProfileMode.BATTERY_SAVER -> AnimationQualityTier.REDUCED

            PerformanceProfileMode.BALANCED -> {
                if (isLowRamDevice || isThermalThrottled || isMemoryPressureHigh) {
                    AnimationQualityTier.REDUCED
                } else {
                    AnimationQualityTier.BALANCED
                }
            }

            PerformanceProfileMode.HIGH_PERFORMANCE -> {
                when {
                    // Protect genuinely low-RAM devices even if user toggles High Performance
                    isLowRamDevice || memoryClassMb <= 128 -> AnimationQualityTier.REDUCED
                    isThermalThrottled || isMemoryPressureHigh -> AnimationQualityTier.BALANCED
                    else -> AnimationQualityTier.FULL
                }
            }

            PerformanceProfileMode.AUTOMATIC -> {
                when {
                    isLowRamDevice ||
                        memoryClassMb <= 128 ||
                        availableProcessors <= 4 ||
                        isThermalThrottled ||
                        isMemoryPressureHigh ||
                        availableHeapRatio < 0.16f -> AnimationQualityTier.REDUCED
                    memoryClassMb <= 192 ||
                        availableProcessors <= 6 ||
                        isUiJanking -> AnimationQualityTier.BALANCED
                    else -> AnimationQualityTier.FULL
                }
            }
        }
    }

    fun resolveSnapshot(
        profileMode: PerformanceProfileMode = PerformanceProfileMode.AUTOMATIC,
        userReduceMotion: Boolean = false,
        systemAnimatorScale: Float = 1f,
        isPowerSaveMode: Boolean = false,
        isLowRamDevice: Boolean = false,
        memoryClassMb: Int = 256,
        availableHeapRatio: Float = 0.5f,
        availableProcessors: Int = 8,
        refreshRateHz: Float = 60f,
        isThermalThrottled: Boolean = false,
        isThermalSevere: Boolean = false,
        isMemoryPressureHigh: Boolean = false,
        isCriticalMemoryPressure: Boolean = false,
        isUiJanking: Boolean = false
    ): AdaptivePerformanceSnapshot {
        val resolvedTier = resolveTier(
            userReduceMotion = userReduceMotion,
            systemAnimatorScale = systemAnimatorScale,
            isPowerSaveMode = isPowerSaveMode,
            isLowRamDevice = isLowRamDevice,
            memoryClassMb = memoryClassMb,
            availableProcessors = availableProcessors,
            profileMode = profileMode,
            isThermalThrottled = isThermalThrottled,
            isThermalSevere = isThermalSevere,
            isMemoryPressureHigh = isMemoryPressureHigh,
            isCriticalMemoryPressure = isCriticalMemoryPressure,
            isUiJanking = isUiJanking,
            availableHeapRatio = availableHeapRatio
        )
        val hardwareProfileName = when {
            isLowRamDevice || memoryClassMb <= 128 || availableProcessors <= 4 -> "Low-End Device"
            memoryClassMb <= 192 || availableProcessors <= 6 -> "Balanced"
            else -> "High-Performance"
        }
        return AdaptivePerformanceSnapshot(
            profileMode = profileMode,
            resolvedTier = resolvedTier,
            hardwareProfileName = hardwareProfileName,
            memoryClassMb = memoryClassMb,
            availableHeapRatio = availableHeapRatio,
            cpuCores = availableProcessors,
            refreshRateHz = refreshRateHz.roundToInt().toFloat(),
            isLowRamDevice = isLowRamDevice,
            isPowerSaveMode = isPowerSaveMode,
            isThermalThrottled = isThermalThrottled,
            isMemoryPressureHigh = isMemoryPressureHigh,
            isUiJanking = isUiJanking
        )
    }

    fun stepDownWhileScrolling(tier: AnimationQualityTier, isScrolling: Boolean): AnimationQualityTier {
        if (!isScrolling) return tier
        return when (tier) {
            AnimationQualityTier.FULL -> AnimationQualityTier.BALANCED
            AnimationQualityTier.BALANCED -> AnimationQualityTier.REDUCED
            AnimationQualityTier.REDUCED -> AnimationQualityTier.REDUCED
            AnimationQualityTier.STATIC -> AnimationQualityTier.STATIC
        }
    }

    fun readSystemAnimatorScale(context: Context): Float = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
    }.getOrDefault(1f)

    fun resolveForContext(
        context: Context,
        userReduceMotion: Boolean
    ): AnimationQualityTier = AdaptivePerformanceCoordinator
        .resolveAdaptiveSnapshot(context, userReduceMotion)
        .resolvedTier
}

@Composable
fun rememberAnimationQualityTier(
    userReduceMotion: Boolean,
    refreshKey: Any = Unit,
    isScrolling: Boolean = false
): AnimationQualityTier {
    val context = LocalContext.current
    val profileMode by AdaptivePerformanceCoordinator.profileMode.collectAsState()
    val trimLevel by AdaptivePerformanceCoordinator.memoryTrimLevel.collectAsState()
    val baseTier = remember(context, userReduceMotion, refreshKey, profileMode, trimLevel) {
        AnimationPerformancePolicy.resolveForContext(
            context = context,
            userReduceMotion = userReduceMotion
        )
    }
    return AnimationPerformancePolicy.stepDownWhileScrolling(baseTier, isScrolling)
}
