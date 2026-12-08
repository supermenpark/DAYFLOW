
package com.dayflow.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

object Weather {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()

    private const val PREF_NAME = "dayflow_weather"
    private const val KEY_CITY = "selected_city"
    private const val KEY_DATA = "weather_data"
    private const val KEY_TIME = "weather_time"

    val names = arrayOf(
        "서울", "부산", "대구", "인천",
        "광주", "대전", "울산", "수원",
        "제주", "강릉", "전주", "창원"
    )

    private val lats = doubleArrayOf(
        37.57, 35.18, 35.87, 37.46,
        35.16, 36.35, 35.54, 37.26,
        33.50, 37.75, 35.82, 35.23
    )

    private val lons = doubleArrayOf(
        126.98, 129.08, 128.60, 126.71,
        126.85, 127.38, 129.31, 127.00,
        126.53, 128.88, 127.15, 128.68
    )

    data class WeatherInfo(
        val city: String,
        val temperature: String,
        val description: String,
        val humidity: String,
        val wind: String,
        val high: String,
        val low: String
    ) {
        fun summary(): String {
            return "$temperature · $description"
        }

        fun detail(): String {
            return "$city  $temperature\n$description\n최고 $high / 최저 $low\n습도 $humidity · 바람 $wind"
        }

        fun toJson(): JSONObject {
            return JSONObject().apply {
                put("city", city)
                put("temperature", temperature)
                put("description", description)
                put("humidity", humidity)
                put("wind", wind)
                put("high", high)
                put("low", low)
            }
        }

        companion object {
            fun fromJson(json: JSONObject): WeatherInfo {
                return WeatherInfo(
                    city = json.optString("city", "지역"),
                    temperature = json.optString("temperature", "--°"),
                    description = json.optString("description", "날씨 확인 중"),
                    humidity = json.optString("humidity", "--%"),
                    wind = json.optString("wind", "-- m/s"),
                    high = json.optString("high", "--°"),
                    low = json.optString("low", "--°")
                )
            }
        }
    }

    fun city(context: Context): String {
        val prefs = context.getSharedPreferences(
            PREF_NAME, Context.MODE_PRIVATE
        )
        return prefs.getString(KEY_CITY, "부산") ?: "부산"
    }

    fun setCity(context: Context, city: String) {
        if (city !in names) return

        context.getSharedPreferences(
            PREF_NAME, Context.MODE_PRIVATE
        ).edit().putString(KEY_CITY, city).apply()
    }

    fun label(context: Context): String {
        val saved = getSaved(context)
        return if (saved != null) {
            "${saved.city} ${saved.temperature} ${saved.description}"
        } else {
            "${city(context)} · 날씨 확인 중"
        }
    }

    fun detail(context: Context): String {
        return getSaved(context)?.detail()
            ?: "${city(context)}\n날씨 정보를 불러오는 중입니다."
    }

    fun getSaved(context: Context): WeatherInfo? {
        return try {
            val raw = context.getSharedPreferences(
                PREF_NAME, Context.MODE_PRIVATE
            ).getString(KEY_DATA, null) ?: return null

            WeatherInfo.fromJson(JSONObject(raw))
        } catch (_: Exception) {
            null
        }
    }

    fun refresh(
        context: Context,
        done: (() -> Unit)? = null
    ) {
        val appContext = context.applicationContext

        executor.execute {
            try {
                val selected = city(appContext)
                val index = names.indexOf(selected).coerceAtLeast(0)

                val urlString =
                    "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=${lats[index]}" +
                    "&longitude=${lons[index]}" +
                    "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m" +
                    "&daily=temperature_2m_max,temperature_2m_min" +
                    "&timezone=Asia%2FSeoul"

                val connection = URL(urlString)
                    .openConnection() as HttpURLConnection

                connection.connectTimeout = 10000
                connection.readTimeout = 10000
                connection.requestMethod = "GET"

                try {
                    val response = connection.inputStream
                        .bufferedReader()
                        .use { it.readText() }

                    val root = JSONObject(response)
                    val current = root.getJSONObject("current")
                    val daily = root.getJSONObject("daily")

                    val temperature =
                        current.optDouble("temperature_2m", Double.NaN)

                    val humidity =
                        current.optInt("relative_humidity_2m", -1)

                    val wind =
                        current.optDouble("wind_speed_10m", Double.NaN)

                    val code = current.optInt("weather_code", -1)

                    val max = daily.getJSONArray(
                        "temperature_2m_max"
                    ).optDouble(0, Double.NaN)

                    val min = daily.getJSONArray(
                        "temperature_2m_min"
                    ).optDouble(0, Double.NaN)

                    val info = WeatherInfo(
                        city = selected,
                        temperature = formatTemperature(temperature),
                        description = weatherDescription(code),
                        humidity = if (humidity >= 0) "$humidity%" else "--%",
                        wind = if (wind.isFinite()) {
                            "${wind.toInt()} km/h"
                        } else {
                            "--"
                        },
                        high = formatTemperature(max),
                        low = formatTemperature(min)
                    )

                    appContext.getSharedPreferences(
                        PREF_NAME, Context.MODE_PRIVATE
                    ).edit()
                        .putString(KEY_DATA, info.toJson().toString())
                        .putLong(KEY_TIME, System.currentTimeMillis())
                        .apply()

                } finally {
                    connection.disconnect()
                }

            } catch (_: Exception) {
                // 네트워크 오류 시 기존 저장 날씨 정보를 유지합니다.
            }

            mainHandler.post {
                done?.invoke()
            }
        }
    }

    fun lastUpdated(context: Context): Long {
        return context.getSharedPreferences(
            PREF_NAME, Context.MODE_PRIVATE
        ).getLong(KEY_TIME, 0L)
    }

    private fun formatTemperature(value: Double): String {
        return if (value.isFinite()) {
            "${value.toInt()}°"
        } else {
            "--°"
        }
    }

    private fun weatherDescription(code: Int): String {
        return when (code) {
            0 -> "맑음"
            1 -> "대체로 맑음"
            2 -> "구름 조금"
            3 -> "흐림"
            45, 48 -> "안개"
            51, 53, 55 -> "이슬비"
            56, 57 -> "어는 이슬비"
            61, 63, 65 -> "비"
            66, 67 -> "어는 비"
            71, 73, 75 -> "눈"
            77 -> "싸락눈"
            80, 81, 82 -> "소나기"
            85, 86 -> "눈 소나기"
            95 -> "뇌우"
            96, 99 -> "우박 동반 뇌우"
            else -> "날씨 확인 중"
        }
    }
}
