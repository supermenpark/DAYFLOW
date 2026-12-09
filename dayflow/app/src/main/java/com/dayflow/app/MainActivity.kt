package com.dayflow.app

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private var tvWeather: TextView? = null
    private var tvWeatherDetail: TextView? = null
    private var weatherToggleIndex: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvWeather = findViewById(R.id.tvWeather)
        tvWeatherDetail = findViewById(R.id.tvWeatherDetail)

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

    private fun setupButtonListeners() {
        findViewById<Button>(R.id.btnSchedule)?.setOnClickListener {
            Toast.makeText(this, "일정 메뉴를 선택했습니다.", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnReminder)?.setOnClickListener {
            Toast.makeText(this, "알림 / 디데이 메뉴를 선택했습니다.", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnDiary)?.setOnClickListener {
            Toast.makeText(this, "오늘의 기록 메뉴를 선택했습니다.", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnRefreshWeather)?.setOnClickListener {
            weatherToggleIndex = (weatherToggleIndex + 1) % 3
            when (weatherToggleIndex) {
                0 -> updateWeather(
                    condition = "맑음",
                    tempCelsius = 8,
                    feelsLikeCelsius = 6,
                    humidityPercent = 45
                )
                1 -> updateWeather(
                    condition = "구름 조금",
                    tempCelsius = 7,
                    feelsLikeCelsius = 5,
                    humidityPercent = 52
                )
                else -> updateWeather(
                    condition = "쌀쌀함",
                    tempCelsius = 4,
                    feelsLikeCelsius = 1,
                    humidityPercent = 40
                )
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
