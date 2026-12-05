package com.pgk.keyboard.design.tokens

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.Gravity
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import com.pgk.keyboard.design.theme.Palette

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()
fun Context.dpf(v: Float): Float = v * resources.displayMetrics.density

fun rounded(color: Int, radius: Float): GradientDrawable =
    GradientDrawable().apply { setColor(color); cornerRadius = radius }

/** Rounded surface with touch ripple. */
fun pressable(color: Int, pressed: Int, radius: Float): Drawable =
    RippleDrawable(ColorStateList.valueOf(pressed), rounded(color, radius), rounded(-1, radius))

fun Context.label(text: CharSequence, sp: Float, color: Int): TextView = TextView(this).apply {
    this.text = text
    setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
    setTextColor(color)
    includeFontPadding = true
}

fun Context.chip(text: CharSequence, palette: Palette, selected: Boolean = false, onClick: () -> Unit): TextView =
    label(text, 14f, if (selected) palette.onAccent else palette.textPrimary).apply {
        gravity = Gravity.CENTER
        minHeight = dp(Dimens.TOUCH_MIN)
        minWidth = dp(Dimens.TOUCH_MIN)
        setPadding(dp(10), dp(4), dp(10), dp(4))
        background = pressable(if (selected) palette.accent else palette.key, palette.keyPressed, dpf(Dimens.KEY_RADIUS.toFloat()))
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
    }

fun Context.iconButton(icon: Int, description: String, palette: Palette, onClick: () -> Unit): ImageButton =
    ImageButton(this).apply {
        setImageResource(icon)
        setColorFilter(palette.textPrimary)
        contentDescription = description
        tooltipText = description
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        val pad = dp((Dimens.TOUCH_MIN - Dimens.ICON) / 2)
        setPadding(pad, pad, pad, pad)
        background = pressable(0, palette.keyPressed, dpf(20f))
        setOnClickListener { onClick() }
    }
