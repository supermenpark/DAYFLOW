package com.dayflow.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

class MainActivity : Activity() {

    private var year = 0
    private var month = 0
    private lateinit var monthTitle: TextView
    private lateinit var todayBtn: TextView
    private lateinit var gridBox: LinearLayout
    private lateinit var pages: FrameLayout
    private lateinit var tabs: ArrayList<TextView>
    private lateinit var rail: LinearLayout
    private lateinit var openBtn: TextView
    private var ready = false
    private var cur = 0
    private var ringDialog: AlertDialog? = null

    private fun dp(v: Int): Int {
        return (v * resources.displayMetrics.density).toInt()
    }

    private fun heavyTypeface(bold: Boolean): Typeface {
        return if (bold) {
            if (Build.VERSION.SDK_INT >= 28) {
                Typeface.create(Typeface.SANS_SERIF, 800, false)
            } else {
                Typeface.create("sans-serif-black", Typeface.BOLD)
            }
        } else {
            if (Build.VERSION.SDK_INT >= 28) {
                Typeface.create(Typeface.SANS_SERIF, 600, false)
            } else {
                Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
        }
    }

    private fun label(s: String, size: Float, bold: Boolean): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.typeface = heavyTypeface(bold)
        return t
    }

    private fun cellText(s: String, size: Float, color: String, bold: Boolean): TextView {
        val t = label(s, size, bold)
        t.gravity = Gravity.CENTER
        t.setTextColor(Color.parseColor(color))
        return t
    }

    private fun wrap(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    }

    private fun round(color: String, r: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(Color.parseColor(color))
        g.cornerRadius = dp(r).toFloat()
        return g
    }

    // ===== 음각 그라데이션 버튼 =====
    private fun engraved(tint: Int, radiusDp: Int = 14): Drawable {
        val top: String
        val bottom: String
        val edge: String
        when (tint) {
            0 -> { top = "#D3E2F8"; bottom = "#EAF2FD"; edge = "#B7CBEA" }
            1 -> { top = "#D8E6F7"; bottom = "#EEF5FC"; edge = "#BCD0E8" }
            2 -> { top = "#DCE3F3"; bottom = "#F0F3FB"; edge = "#C2CBE3" }
            3 -> { top = "#D5E4EE"; bottom = "#ECF4F8"; edge = "#B9CCDA" }
            else -> { top = "#DDE3EC"; bottom = "#F2F5F9"; edge = "#C5CED9" }
        }
        val r = dp(radiusDp).toFloat()

        val highlight = GradientDrawable()
        highlight.setColor(Color.WHITE)
        highlight.cornerRadius = r

        val body = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor(top), Color.parseColor(bottom))
        )
        body.cornerRadius = r
        body.setStroke(dp(1), Color.parseColor(edge))

        val innerShadow = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.argb(38, 70, 100, 150), Color.TRANSPARENT)
        )
        innerShadow.cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)

        val layers = LayerDrawable(arrayOf<Drawable>(highlight, body, innerShadow))
        layers.setLayerInset(0, 0, dp(1), 0, 0)
        layers.setLayerInset(1, 0, 0, 0, dp(1))
        layers.setLayerInset(2, dp(1), dp(1), dp(1), 0)
        layers.setLayerHeight(2, dp(7))
        layers.setLayerGravity(2, Gravity.TOP)
        return layers
    }

    private fun styleButton(v: TextView, tint: Int, radiusDp: Int = 14) {
        v.background = engraved(tint, radiusDp)
        v.setTextColor(Color.parseColor("#25477D"))
        v.setShadowLayer(1f, 0f, 1f, Color.WHITE)
        v.isAllCaps = false
        v.elevation = 0f
        v.stateListAnimator = null
    }

    // ===== 오늘로 돌아가기 =====
    private fun resetToday() {
        val n = Calendar.getInstance()
        year = n.get(Calendar.YEAR)
        month = n.get(Calendar.MONTH) + 1
    }

    private fun goToday() {
        resetToday()
        drawMonth()
    }

    private fun daysInMonthOf(y: Int, m: Int): Int {
        val c = Calendar.getInstance()
        c.set(Calendar.YEAR, y)
        c.set(Calendar.MONTH, m - 1)
        c.set(Calendar.DAY_OF_MONTH, 1)
        return c.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    private fun showScrollDateDialog(
        title: String,
        initYear: Int,
        initMonth: Int,
        initDay: Int,
        onPicked: (yy: Int, mm: Int, dd: Int) -> Unit
    ) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER
        row.setPadding(dp(12), dp(12), dp(12), dp(4))

        val yearPicker = NumberPicker(this).apply {
            minValue = 1920
            maxValue = 2100
            value = initYear
            wrapSelectorWheel = false
        }
        val monthPicker = NumberPicker(this).apply {
            minValue = 1
            maxValue = 12
            value = initMonth
            wrapSelectorWheel = true
        }
        val dayPicker = NumberPicker(this).apply {
            minValue = 1
            maxValue = daysInMonthOf(initYear, initMonth)
            value = initDay.coerceIn(1, daysInMonthOf(initYear, initMonth))
            wrapSelectorWheel = true
        }

        val syncDays = {
            val maxD = daysInMonthOf(yearPicker.value, monthPicker.value)
            dayPicker.maxValue = maxD
            if (dayPicker.value > maxD) {
                dayPicker.value = maxD
            }
        }
        yearPicker.setOnValueChangedListener { _, _, _ -> syncDays() }
        monthPicker.setOnValueChangedListener { _, _, _ -> syncDays() }

        row.addView(yearPicker)
        row.addView(label("년", 15f, true).apply {
            setTextColor(Color.parseColor("#222222"))
            setPadding(dp(2), 0, dp(8), 0)
        })
        row.addView(monthPicker)
        row.addView(label("월", 15f, true).apply {
            setTextColor(Color.parseColor("#222222"))
            setPadding(dp(2), 0, dp(8), 0)
        })
        row.addView(dayPicker)
        row.addView(label("일", 15f, true).apply {
            setTextColor(Color.parseColor("#222222"))
            setPadding(dp(2), 0, 0, 0)
        })

        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(row)
            .setPositiveButton("확인") { _, _ ->
                onPicked(yearPicker.value, monthPicker.value, dayPicker.value)
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun pickYearMonth() {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER
        row.setPadding(dp(16), dp(12