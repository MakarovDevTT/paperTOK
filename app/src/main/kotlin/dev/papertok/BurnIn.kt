// Kotlin, runs inside the TikTok process: pixel-shift guard against burn-in / image retention
package dev.papertok

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.View
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import java.util.WeakHashMap

// Moves the activity content by up to 2 dp once a minute along a fixed 9-point loop.
// Side effect: a 2 dp strip of the window background can show at the edges.
object BurnInGuard {
    private const val STEP_MS = 60_000L
    private val PATTERN_DP = arrayOf(0 to 0, 2 to 0, 2 to 2, 0 to 2, -2 to 2, -2 to 0, -2 to -2, 0 to -2, 2 to -2)

    private val handler = Handler(Looper.getMainLooper())
    private val running = WeakHashMap<Activity, Runnable>()

    fun install() {
        try {
            XposedHelpers.findAndHookMethod(Activity::class.java, "onResume", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    (param.thisObject as? Activity)?.let { refresh(it) }
                }
            })
            XposedHelpers.findAndHookMethod(Activity::class.java, "onPause", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    (param.thisObject as? Activity)?.let { stop(it) }
                }
            })
        } catch (t: Throwable) {
            XposedBridge.log("${Config.LOG_TAG}: burn-in hooks failed: $t")
        }
    }

    // Call after the toggle changes: applies without waiting for the next onResume.
    fun refresh(activity: Activity) {
        stop(activity)
        if (Store.toggle(Config.KEY_BURN_IN)) start(activity)
    }

    private fun content_of(activity: Activity): View? = activity.findViewById(android.R.id.content)

    private fun start(activity: Activity) {
        val content = content_of(activity) ?: return
        val density = activity.resources.displayMetrics.density
        var i = 0
        val task = object : Runnable {
            override fun run() {
                if (!Store.toggle(Config.KEY_BURN_IN)) { stop(activity); return }
                val (dx, dy) = PATTERN_DP[i % PATTERN_DP.size]
                content.translationX = dx * density
                content.translationY = dy * density
                i++
                handler.postDelayed(this, STEP_MS)
            }
        }
        running[activity] = task
        handler.post(task)
    }

    private fun stop(activity: Activity) {
        running.remove(activity)?.let { handler.removeCallbacks(it) }
        content_of(activity)?.let { it.translationX = 0f; it.translationY = 0f }
    }
}
