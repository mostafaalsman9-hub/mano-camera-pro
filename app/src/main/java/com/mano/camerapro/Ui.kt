package com.mano.camerapro

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*

object C {
    val BG = Color.parseColor("#07060F")
    val PANEL = Color.parseColor("#14112B")
    val PANEL2 = Color.parseColor("#1D1840")
    val PURPLE = Color.parseColor("#8B5CF6")
    val BLUE = Color.parseColor("#3B82F6")
    val CYAN = Color.parseColor("#22D3EE")
    val TEXT = Color.parseColor("#F4F2FF")
    val MUTED = Color.parseColor("#9A95C4")
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun Context.rect(color: Int, radius: Int, strokeColor: Int = 0, stroke: Int = 0): GradientDrawable =
    GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
        if (stroke > 0) setStroke(dp(stroke), strokeColor)
    }

fun Context.grad(c1: Int, c2: Int, radius: Int, horizontal: Boolean = true): GradientDrawable =
    GradientDrawable(
        if (horizontal) GradientDrawable.Orientation.RIGHT_LEFT else GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(c1, c2)
    ).apply { cornerRadius = dp(radius).toFloat() }

fun Context.label(text: String, sp: Float = 14f, color: Int = C.TEXT, bold: Boolean = false): TextView =
    TextView(this).apply {
        this.text = text; textSize = sp; setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
        layoutDirection = View.LAYOUT_DIRECTION_RTL
    }

fun Context.chip(text: String, selected: Boolean = false, onClick: () -> Unit): TextView =
    label(text, 13f, if (selected) Color.WHITE else C.MUTED, selected).apply {
        gravity = Gravity.CENTER
        setPadding(dp(14), dp(8), dp(14), dp(8))
        background = if (selected) grad(C.PURPLE, C.BLUE, 20) else rect(C.PANEL2, 20)
        setOnClickListener { onClick() }
    }

fun Context.gradButton(text: String, onClick: () -> Unit): TextView =
    label(text, 15f, Color.WHITE, true).apply {
        gravity = Gravity.CENTER
        setPadding(dp(18), dp(12), dp(18), dp(12))
        background = grad(C.PURPLE, C.BLUE, 24)
        setOnClickListener { onClick() }
    }

fun Context.ghostButton(text: String, onClick: () -> Unit): TextView =
    label(text, 14f, C.TEXT, false).apply {
        gravity = Gravity.CENTER
        setPadding(dp(16), dp(11), dp(16), dp(11))
        background = rect(C.PANEL2, 24)
        setOnClickListener { onClick() }
    }

fun Context.slider(max: Int, progress: Int, onChange: (Int, Boolean) -> Unit): SeekBar =
    SeekBar(this).apply {
        this.max = max; this.progress = progress
        progressTintList = android.content.res.ColorStateList.valueOf(C.PURPLE)
        thumbTintList = android.content.res.ColorStateList.valueOf(C.CYAN)
        layoutDirection = View.LAYOUT_DIRECTION_LTR
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) = onChange(p, fromUser)
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
    }

fun lp(w: Int, h: Int, weight: Float = 0f) = LinearLayout.LayoutParams(w, h, weight)
const val MATCH = -1
const val WRAP = -2
