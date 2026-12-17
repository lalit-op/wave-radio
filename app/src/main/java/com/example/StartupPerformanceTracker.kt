package com.example

import android.os.SystemClock
import android.util.Log

/**
 * Zero-overhead monotonic startup telemetry tracker for Wave Radio.
 * Records real wall-clock startup milestones (Application.onCreate -> Activity.onCreate ->
 * Essential Local Data Ready -> First Home Interactive) without adding any delay or allocations.
 */
object StartupPerformanceTracker {

    private const val TAG = "WaveStartup"

    data class StartupMetricsSnapshot(
        val appCreateMs: Long = 0L,
        val activityCreateMs: Long = 0L,
        val essentialDataReadyMs: Long = 0L,
        val firstHomeInteractiveMs: Long = 0L,
        val isWarmStart: Boolean = false,
        val startupModeId: String = "",
        val stationCount: Int = 0
    ) {
        val coldStartupToInteractiveMs: Long
            get() = if (appCreateMs > 0L && firstHomeInteractiveMs >= appCreateMs) {
                firstHomeInteractiveMs - appCreateMs
            } else 0L

        val activityToInteractiveMs: Long
            get() = if (activityCreateMs > 0L && firstHomeInteractiveMs >= activityCreateMs) {
                firstHomeInteractiveMs - activityCreateMs
            } else 0L

        val appCreateToEssentialDataMs: Long
            get() = if (appCreateMs > 0L && essentialDataReadyMs >= appCreateMs) {
                essentialDataReadyMs - appCreateMs
            } else 0L
    }

    @Volatile
    private var appCreateAtMs: Long = 0L

    @Volatile
    private var activityCreateAtMs: Long = 0L

    @Volatile
    private var essentialDataReadyAtMs: Long = 0L

    @Volatile
    private var firstHomeInteractiveAtMs: Long = 0L

    @Volatile
    private var isWarmStartSession: Boolean = false

    @Volatile
    private var recordedStartupModeId: String = ""

    @Volatile
    private var loadedStationCount: Int = 0

    internal var clockProvider: () -> Long = { SystemClock.elapsedRealtime() }

    private fun nowMs(): Long = try {
        clockProvider()
    } catch (_: Throwable) {
        System.nanoTime() / 1_000_000L
    }

    fun markAppCreate() {
        if (appCreateAtMs == 0L) {
            appCreateAtMs = nowMs()
        }
    }

    fun markActivityCreate(isWarmStart: Boolean) {
        isWarmStartSession = isWarmStart
        activityCreateAtMs = nowMs()
        if (isWarmStart) {
            firstHomeInteractiveAtMs = 0L
        }
    }

    fun markEssentialDataReady(stationCount: Int) {
        if (essentialDataReadyAtMs == 0L) {
            essentialDataReadyAtMs = nowMs()
            loadedStationCount = stationCount
            logSafe(
                "Essential local data ready ($stationCount stations) in ${snapshot().appCreateToEssentialDataMs}ms from App.onCreate"
            )
        }
    }

    fun markHomeInteractive(startupModeId: String) {
        if (firstHomeInteractiveAtMs == 0L) {
            firstHomeInteractiveAtMs = nowMs()
            recordedStartupModeId = startupModeId
            val snap = snapshot()
            val launchKind = if (snap.isWarmStart) "WARM" else "COLD"
            logSafe(
                "$launchKind startup -> Home interactive (mode=$startupModeId): " +
                    "activityToHome=${snap.activityToInteractiveMs}ms, " +
                    "appToHome=${snap.coldStartupToInteractiveMs}ms, " +
                    "essentialData=${snap.appCreateToEssentialDataMs}ms"
            )
        }
    }

    fun snapshot(): StartupMetricsSnapshot = StartupMetricsSnapshot(
        appCreateMs = appCreateAtMs,
        activityCreateMs = activityCreateAtMs,
        essentialDataReadyMs = essentialDataReadyAtMs,
        firstHomeInteractiveMs = firstHomeInteractiveAtMs,
        isWarmStart = isWarmStartSession,
        startupModeId = recordedStartupModeId,
        stationCount = loadedStationCount
    )

    internal fun resetForTesting(clock: () -> Long = { System.nanoTime() / 1_000_000L }) {
        clockProvider = clock
        appCreateAtMs = 0L
        activityCreateAtMs = 0L
        essentialDataReadyAtMs = 0L
        firstHomeInteractiveAtMs = 0L
        isWarmStartSession = false
        recordedStartupModeId = ""
        loadedStationCount = 0
    }

    private fun logSafe(message: String) {
        try {
            Log.i(TAG, message)
        } catch (_: Throwable) {
            // Safe no-op in pure JVM unit tests
        }
    }
}
