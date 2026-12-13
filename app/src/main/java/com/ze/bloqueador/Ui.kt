package com.ze.bloqueador

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** Cores do app, com modo claro e escuro. */
class Palette(ctx: Context) {
    val dark = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    val bg = if (dark) 0xFF0F1115.toInt() else 0xFFF4F5F7.toInt()
    val card = if (dark) 0xFF1A1D23.toInt() else Color.WHITE
    val text = if (dark) 0xFFECEEF2.toInt() else 0xFF15171C.toInt()
    val muted = if (dark) 0xFF9AA1AD.toInt() else 0xFF6B7280.toInt()
    val line = if (dark) 0xFF2A2E36.toInt() else 0xFFE6E8EC.toInt()
    val primary = 0xFF2563EB.toInt()
    val onPrimary = Color.WHITE
    val good = 0xFF16A34A.toInt()
    val bad = 0xFFDC2626.toInt()
    val warn = 0xFFD97706.toInt()
    val tabSelected = if (dark) 0xFF3A404C.toInt() else Color.WHITE
    val chip = if (dark) 0xFF252932.toInt() else 0xFFEEF0F3.toInt()
    val goodSoft = if (dark) 0xFF13301F.toInt() else 0xFFE8F7EE.toInt()
    val badSoft = if (dark) 0xFF3A1717.toInt() else 0xFFFDECEC.toInt()
    val primarySoft = if (dark) 0xFF1B2A4A.toInt() else 0xFFE8EFFD.toInt()
}

/** Pequenos atalhos para montar telas por código (sem XML, fácil de ler e mudar). */
class Ui(val ctx: Context, val c: Palette) {
    fun dp(v: Int) = (v * ctx.resources.displayMetrics.density).toInt()
    fun dpf(v: Int) = v * ctx.resources.displayMetrics.density

    fun rounded(color: Int, radius: Int = 16, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color); cornerRadius = dpf(radius)
        if (stroke != null) setStroke(dp(1), stroke)
    }

    fun clickable(v: View, color: Int, radius: Int = 16, stroke: Int? = null) {
        v.background = RippleDrawable(ColorStateList.valueOf(0x22000000), rounded(color, radius, stroke), null)
        v.isClickable = true
    }

    fun text(s: CharSequence, size: Float = 15f, color: Int = c.text, bold: Boolean = false) = TextView(ctx).apply {
        text = s; textSize = size; setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    fun vbox(pad: Int = 0) = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
    }
    fun hbox() = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }

    fun card(pad: Int = 18) = vbox(pad).apply { background = rounded(c.card, 20) }

    fun button(label: String, filled: Boolean = true, tag: String? = null, onClick: () -> Unit) =
        text(label, 15f, if (filled) c.onPrimary else c.primary, bold = true).apply {
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(12), dp(16), dp(12))
            clickable(this, if (filled) c.primary else c.primarySoft, 14)
            this.tag = tag
            setOnClickListener { onClick() }
        }

    fun chip(label: String, selected: Boolean = false, tag: String? = null, onClick: () -> Unit) =
        text(label, 14f, if (selected) c.onPrimary else c.text, bold = selected).apply {
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(8), dp(14), dp(8))
            clickable(this, if (selected) c.primary else c.chip, 50)
            this.tag = tag
            setOnClickListener { onClick() }
        }

    fun dot(color: Int, size: Int = 10) = View(ctx).apply {
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color) }
        layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
    }

    fun space(h: Int) = View(ctx).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }

    fun lp(w: Int = -1, h: Int = -2, weight: Float = 0f, top: Int = 0, end: Int = 0) =
        LinearLayout.LayoutParams(w, h, weight).apply {
            topMargin = dp(top)
            if (end != 0) marginEnd = dp(end)
        }

    fun switchTint(s: android.widget.Switch) {
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        s.thumbTintList = ColorStateList(states, intArrayOf(c.primary, if (c.dark) 0xFF8A919C.toInt() else Color.WHITE))
        s.trackTintList = ColorStateList(states, intArrayOf(c.primary and 0x00FFFFFF or 0x66000000, c.line))
    }
}
