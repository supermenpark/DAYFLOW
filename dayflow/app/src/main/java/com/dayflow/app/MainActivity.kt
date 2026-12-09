package com.dayflow.app

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private var tvWeather: TextView? = null
    private var tvWeatherDetail: TextView? = null
    private var weatherToggleIndex: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layoutResId = resources.getIdentifier("activity_main", "layout", packageName)
        if (layoutResId != 0) {
            setContentView(layoutResId)
        }

        tvWeather = findViewByIdName("tvWeather") as? TextView
        tvWeatherDetail = findViewByIdName("tvWeatherDetail") as? TextView

        val rootView = findViewById<View>(android.R.id.content)
        applyGoldBorderToAllButtons(rootView)

        updateWeather(
            condition = "맑음",
            tempCelsius = 8,
            feelsLikeCelsius = 6,
            humidityPercent = 45
        )

        setupButtonListeners()
    }

    private fun findViewByIdName(name: String): View? {
        val id = resources.getIdentifier(name, "id", packageName)
        return if (id != 0) findViewById(id) else null
    }

    private fun setupButtonListeners() {
        (findViewByIdName("btnSchedule") as? Button)?.setOnClickListener {
            try {
                val targetClass = Class.forName("$packageName.DayActivity")
                startActivity(Intent(this, targetClass))
            } catch (_: Exception) {
                Toast.makeText(this, "일정 메뉴를 선택했습니다.", Toast.LENGTH_SHORT).show()
            }
        }

        (findViewByIdName("btnReminder") as? Button)?.setOnClickListener {
            Toast.makeText(this, "알림 / 디데이 메뉴를 선택했습니다.", Toast.LENGTH_SHORT).show()
        }

        (findViewByIdName("btnDiary") as? Button)?.setOnClickListener {
            Toast.makeText(this, "오늘의 기록 메뉴를 선택했습니다.", Toast.LENGTH_SHORT).show()
        }

        (findViewByIdName("btnRefreshWeather") as? Button)?.setOnClickListener {
            weatherToggleIndex = (weatherToggleIndex + 1) % 3
            when (weatherToggleIndex) {
                0 -> updateWeather("맑음", 8, 6, 45)
                1 -> updateWeather("구름 조금", 7, 5, 52)
                else -> updateWeather("쌀쌀함", 4, 1, 40)
            }
            Toast.makeText(this, "날씨 정보를 갱신했습니다.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun applyGoldBorderToAllButtons(view: View) {
        if (view is Button) {
            val paddingLeft = view.paddingLeft.takeIf { it > 0 } ?: dpToPx(16f)
            val paddingTop = view.paddingTop.takeIf { it > 0 } ?: dpToPx(12f)
            val paddingRight = view.paddingRight.takeIf { it > 0 } ?: dpToPx(16f)
            val paddingBottom = view.paddingBottom.takeIf { it > 0 } ?: dpToPx(12f)

            val goldDrawable = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(Color.WHITE)
                setStroke(dpToPx(1.5f), Color.parseColor("#C9A23F"))
                cornerRadius = dpToPx(12f).toFloat()
            }

            view.background = goldDrawable
            view.setPadding(paddingLeft, paddingTop, paddingRight, paddingBottom)
        } else if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                applyGoldBorderToAllButtons(view.getChildAt(i))
            }
        }
    }

    private fun updateWeather(
        condition: String,
        tempCelsius: Int,
        feelsLikeCelsius: Int,
        humidityPercent: Int
    ) {
        tvWeather?.text = "$condition · ${tempCelsius}°C"
        tvWeatherDetail?.text = "체감 ${feelsLikeCelsius}°C · 습도 ${humidityPercent}%"
    }

    private fun dpToPx(dp: Float): Int {
        return (dp * resources.displayMetrics.density).toInt()
    }
}

object DataMirror {
    private const val PREF_NAME = "dayflow_data_mirror_prefs"
    private const val KEY_READY = "mirror_ready"
    private const val KEY_LATEST_DATA = "mirror_latest_data"

    fun isReady(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_READY, false)
    }

    fun markReady(context: Context, ready: Boolean = true) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_READY, ready).apply()
    }

    fun save(context: Context, data: String = "") {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LATEST_DATA, data).putBoolean(KEY_READY, true).apply()
    }

    fun saveIfReady(context: Context, data: String = "") {
        if (isReady(context)) {
            save(context, data)
        }
    }

    fun readLatest(context: Context): String {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LATEST_DATA, "") ?: ""
    }

    fun restore(context: Context, data: String = readLatest(context)): Boolean {
        save(context, data)
        return true
    }
}
