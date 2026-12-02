// Kotlin, runs inside the TikTok process: the PaperTOK settings screen, built in code (no module resources needed)
package dev.papertok

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

// Graph-paper background matching the logo: warm sheet, thin blue grid.
private class PaperBackground(private val density: Float, private val sheet_color: Int) : Drawable() {
    private val sheet = Paint().apply { color = sheet_color }
    private val grid = Paint().apply { color = 0x40496AB8; strokeWidth = 1f }

    override fun draw(canvas: Canvas) {
        val b = bounds
        canvas.drawRect(b, sheet)
        val step = 24f * density
        var x = b.left.toFloat()
        while (x <= b.right) { canvas.drawLine(x, b.top.toFloat(), x, b.bottom.toFloat(), grid); x += step }
        var y = b.top.toFloat()
        while (y <= b.bottom) { canvas.drawLine(b.left.toFloat(), y, b.right.toFloat(), y, grid); y += step }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}

object PaperSettingsUi {

    fun show(activity: Activity) {
        val p = Theme.palette()
        val density = activity.resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val dialog = Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen)
        apply_glass(dialog, p)

        val column = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(48), dp(16), dp(32))
        }
        column.addView(TextView(activity).apply {
            text = "paperTOK"
            textSize = 32f
            setTextColor(p.ink)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
        column.addView(View(activity).apply {
            background = GradientDrawable().apply { setColor(p.accent); cornerRadius = dp(2).toFloat() }
        }, LinearLayout.LayoutParams(dp(48), dp(4)).apply { topMargin = dp(4); bottomMargin = dp(8) })
        column.addView(TextView(activity).apply {
            text = "paper tiktok settings"
            textSize = 14f
            setTextColor(p.ink_soft)
            setPadding(0, 0, 0, dp(16))
        })

        for (f in Registry.all) column.addView(row(activity, dialog, f, p, ::dp), card_params(::dp))

        column.addView(TextView(activity).apply {
            text = "Close"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(p.accent)
            background = card_background(p, ::dp)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setOnClickListener { dialog.dismiss() }
        }, card_params(::dp))

        val window_background: Drawable = when (p.style) {
            PaperStyle.PAPER -> PaperBackground(density, p.window_fill)
            else -> ColorDrawable(p.window_fill)
        }
        val root = FrameLayout(activity).apply {
            background = window_background
            addView(ScrollView(activity).apply { addView(column) },
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        }
        dialog.setContentView(root)
        dialog.show()
    }

    // Liquid glass: blur of what is behind the window, API 31+. Not verified on a device; older APIs get the tinted fill only.
    private fun apply_glass(dialog: Dialog, p: Palette) {
        if (p.style != PaperStyle.GLASS || Build.VERSION.SDK_INT < 31) return
        val w = dialog.window ?: return
        w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        w.setBackgroundBlurRadius(80)
        val lp = w.attributes
        lp.blurBehindRadius = 40
        w.attributes = lp
    }

    private fun card_background(p: Palette, dp: (Int) -> Int) = GradientDrawable().apply {
        setColor(p.card_fill)
        cornerRadius = dp(p.corner_dp).toFloat()
        if ((p.card_stroke ushr 24) != 0) setStroke(dp(1), p.card_stroke)
    }

    private fun card_params(dp: (Int) -> Int) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
    ).apply { bottomMargin = dp(12) }

    private fun row(activity: Activity, dialog: Dialog, f: Feature, p: Palette, dp: (Int) -> Int): View {
        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = card_background(p, dp)
            elevation = dp(p.card_elevation_dp).toFloat()
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val texts = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(TextView(activity).apply { text = f.title; textSize = 17f; setTextColor(p.ink) })
        texts.addView(TextView(activity).apply { text = f.summary; textSize = 13f; setTextColor(p.ink_soft) })
        box.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        // Re-render the whole screen after a change that affects the look.
        fun reopen() { dialog.dismiss(); show(activity) }

        fun value_view(text: String) = TextView(activity).apply {
            this.text = text; textSize = 15f; setTextColor(p.accent)
            setPadding(dp(12), 0, 0, 0)
        }

        when (f.kind) {
            Feature.Kind.TOGGLE -> box.addView(Switch(activity).apply {
                isChecked = Store.toggle(f.id)
                val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
                thumbTintList = ColorStateList(states, intArrayOf(p.accent, p.ink_soft))
                trackTintList = ColorStateList(states, intArrayOf(Theme.with_alpha(p.accent, 0x66), 0x33808080))
                setOnCheckedChangeListener { _, on ->
                    Store.set_toggle(f.id, on)
                    if (f.id == Config.KEY_BURN_IN) BurnInGuard.refresh(activity)
                }
            })

            Feature.Kind.REGION -> {
                val value = value_view(Store.region()?.uppercase() ?: "real")
                box.addView(value)
                box.setOnClickListener {
                    val labels = (listOf("Real region (off)") + Config.REGIONS.map { "${it.second} (${it.first})" }).toTypedArray()
                    AlertDialog.Builder(activity).setTitle("Region").setItems(labels) { _, i ->
                        Store.set_region(if (i == 0) null else Config.REGIONS[i - 1].first)
                        value.text = Store.region()?.uppercase() ?: "real"
                    }.show()
                }
            }

            Feature.Kind.STYLE -> {
                box.addView(value_view(p.style.label))
                box.setOnClickListener {
                    val styles = PaperStyle.values()
                    AlertDialog.Builder(activity).setTitle("Style")
                        .setItems(styles.map { it.label }.toTypedArray()) { _, i ->
                            Store.set_string(Config.KEY_STYLE, styles[i].id)
                            reopen()
                        }.show()
                }
            }

            Feature.Kind.ACCENT -> {
                box.addView(value_view(String.format("#%06X", p.accent and 0xFFFFFF)))
                box.setOnClickListener {
                    val labels = (Theme.ACCENT_PRESETS.map { it.first } + "Custom hex...").toTypedArray()
                    AlertDialog.Builder(activity).setTitle("Accent color").setItems(labels) { _, i ->
                        if (i < Theme.ACCENT_PRESETS.size) {
                            Store.set_int(Config.KEY_ACCENT, Theme.ACCENT_PRESETS[i].second)
                            reopen()
                        } else {
                            ask_hex(activity) { color -> Store.set_int(Config.KEY_ACCENT, color); reopen() }
                        }
                    }.show()
                }
            }
        }
        return box
    }

    private fun ask_hex(activity: Activity, on_color: (Int) -> Unit) {
        val input = EditText(activity).apply {
            hint = "#RRGGBB"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        AlertDialog.Builder(activity).setTitle("Custom color").setView(input)
            .setPositiveButton("OK") { _, _ ->
                val color = Theme.parse_accent(input.text.toString())
                if (color == null) Toast.makeText(activity, "Use #RRGGBB", Toast.LENGTH_SHORT).show() else on_color(color)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
