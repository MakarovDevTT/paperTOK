// Kotlin, Xposed module (legacy API 82), embedded into TikTok by LSPatch or run under LSPosed
package dev.papertok

import android.app.Activity
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

class Entry : IXposedHookLoadPackage {
    override fun handleLoadPackage(lp: XC_LoadPackage.LoadPackageParam) {
        if (lp.packageName !in Config.TARGETS) return
        TelephonyHooks.install(lp)
        TikTokHooks.install(lp)
        SettingsInjector.install()
        BurnInGuard.install()
    }
}

// Layer 1: standard Android telephony APIs.
object TelephonyHooks {
    private const val TM = "android.telephony.TelephonyManager"
    private val country_getters = listOf("getSimCountryIso", "getNetworkCountryIso")

    fun install(lp: XC_LoadPackage.LoadPackageParam) {
        for (name in country_getters) {
            try {
                XposedHelpers.findAndHookMethod(TM, lp.classLoader, name, object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        Store.region()?.let { param.result = it }
                    }
                })
            } catch (t: Throwable) {
                XposedBridge.log("${Config.LOG_TAG}: hook $name failed: $t")
            }
        }
        // getSimOperator / getNetworkOperator (MCC+MNC) intentionally not hooked: needs a per-region MCC/MNC table, unset.
    }
}

// Layer 2: TikTok-internal region fields. GATED: class and method names are build-specific and unknown.
object TikTokHooks {
    // Fill from jadx for your exact TikTok version (README, "Finding layer 2"). null = not found yet.
    private val REGION_PROVIDER_CLASS: String? = null
    private val REGION_PROVIDER_METHOD: String? = null

    fun install(lp: XC_LoadPackage.LoadPackageParam) {
        val cls = REGION_PROVIDER_CLASS
        val method = REGION_PROVIDER_METHOD
        if (cls == null || method == null) {
            XposedBridge.log("${Config.LOG_TAG}: layer 2 (TikTok internal region) unset, skipped")
            return
        }
        try {
            XposedHelpers.findAndHookMethod(cls, lp.classLoader, method, object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    Store.region()?.let { param.result = it }
                }
            })
        } catch (t: Throwable) {
            XposedBridge.log("${Config.LOG_TAG}: layer 2 hook failed: $t")
        }
    }
}

// Entries to the PaperTOK screen:
//  1. Three-finger tap on any TikTok screen (always on; works before any TikTok internals are known).
//  2. A "PaperTOK" chip on TikTok's settings screen, only when Config.SETTINGS_ACTIVITY_CLASS is set.
// A native row in TikTok's settings list needs that screen's row/adapter classes, unknown (README).
object SettingsInjector {
    private const val CHIP_TAG = "papertok_chip"
    private const val GESTURE_DEBOUNCE_MS = 1000L
    private var last_gesture = 0L

    fun install() {
        install_gesture()
        val target = Config.SETTINGS_ACTIVITY_CLASS
        if (target == null) {
            XposedBridge.log("${Config.LOG_TAG}: settings activity unset, chip not injected (gesture entry active)")
            return
        }
        install_chip(target)
    }

    private fun install_gesture() {
        try {
            XposedHelpers.findAndHookMethod(
                Activity::class.java, "dispatchTouchEvent", MotionEvent::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val ev = param.args[0] as? MotionEvent ?: return
                        if (ev.actionMasked != MotionEvent.ACTION_POINTER_DOWN || ev.pointerCount != 3) return
                        val now = SystemClock.elapsedRealtime()
                        if (now - last_gesture < GESTURE_DEBOUNCE_MS) return
                        last_gesture = now
                        (param.thisObject as? Activity)?.let { PaperSettingsUi.show(it) }
                    }
                },
            )
        } catch (t: Throwable) {
            XposedBridge.log("${Config.LOG_TAG}: gesture hook failed: $t")
        }
    }

    private fun install_chip(target: String) {
        try {
            XposedHelpers.findAndHookMethod(Activity::class.java, "onResume", object : XC_MethodHook() {
                override fun afterHookedMethod(param: MethodHookParam) {
                    val activity = param.thisObject as? Activity ?: return
                    if (activity.javaClass.name != target) return
                    attach_chip(activity)
                }
            })
        } catch (t: Throwable) {
            XposedBridge.log("${Config.LOG_TAG}: settings hook failed: $t")
        }
    }

    private fun attach_chip(activity: Activity) {
        val content = activity.findViewById<ViewGroup>(android.R.id.content) as? FrameLayout ?: return
        if (content.findViewWithTag<View>(CHIP_TAG) != null) return
        val p = Theme.palette()
        val dp = activity.resources.displayMetrics.density
        val chip = TextView(activity).apply {
            tag = CHIP_TAG
            text = "PaperTOK"
            textSize = 14f
            setTextColor(p.accent)
            setPadding((14 * dp).toInt(), (8 * dp).toInt(), (14 * dp).toInt(), (8 * dp).toInt())
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(0xFFF4F1E8.toInt())
                cornerRadius = 20 * dp
                setStroke((1 * dp).toInt(), Theme.with_alpha(p.accent, 0x66))
            }
            elevation = 6 * dp
            setOnClickListener { PaperSettingsUi.show(activity) }
        }
        content.addView(chip, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.END,
        ).apply { topMargin = (96 * dp).toInt(); marginEnd = (12 * dp).toInt() })
    }
}
