package com.example

import android.app.Activity
import android.app.Application
import android.os.Bundle

/**
 * Manages app session and launch state across the application lifecycle.
 *
 * Distinguishes:
 * 1. COLD START (new application process created):
 *    - Process static memory initializes: hasShownSplashInProcess = false
 *    - On a genuine cold start, savedInstanceState is null and splash has not been shown in this process.
 *      The custom splash screen runs once.
 *
 * 2. TASK RECREATION / RETURN / SWIPING FROM RECENTS:
 *    - If the user swipes Wave Radio away from recents or returns to an active session,
 *      or if the task is recreated while the process is alive (e.g. background radio playback),
 *      hasShownSplashInProcess is already true.
 *      The custom splash is skipped and Home screen opens immediately with no delay.
 *
 * 3. PROPER APP EXIT / PROCESS TERMINATION:
 *    - When the application process terminates completely, process static memory resets so
 *      the next genuine cold launch displays the splash screen anew.
 */
object AppSessionManager : Application.ActivityLifecycleCallbacks {

    @Volatile
    var hasShownSplashInProcess: Boolean = false
        private set

    @Volatile
    var activeActivityCount: Int = 0
        private set

    fun init(app: Application) {
        app.registerActivityLifecycleCallbacks(this)
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}

    override fun onActivityStarted(activity: Activity) {
        activeActivityCount++
    }

    override fun onActivityResumed(activity: Activity) {}

    override fun onActivityPaused(activity: Activity) {}

    override fun onActivityStopped(activity: Activity) {
        if (activeActivityCount > 0) {
            activeActivityCount--
        }
    }

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}

    override fun onActivityDestroyed(activity: Activity) {}

    fun markSplashShown() {
        hasShownSplashInProcess = true
    }

    /**
     * Determines whether the custom splash screen should be shown.
     *
     * @param savedInstanceState Bundle passed to Activity.onCreate
     * @return True ONLY on a genuine cold process launch where splash has not yet been shown
     *         in this process lifetime and there is no saved activity instance state.
     */
    fun shouldShowSplash(savedInstanceState: Any?): Boolean {
        if (hasShownSplashInProcess) return false
        if (savedInstanceState != null) return false
        return true
    }
}
