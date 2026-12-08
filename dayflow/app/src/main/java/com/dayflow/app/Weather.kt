package com.dayflow.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executors

object Weather {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()

    private const val PREF_NAME = "dayflow_weather"
    private const val KEY_CITY = "city_index"
    private const val KEY_DATA = "weather_data"
    private const val KEY_DAILY = "weather_daily"
    private const val KEY_TIME = "weather_time"
    private const val DEFAULT_CITY = 1 // 부산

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
            val o = JSONObject()
            o.put("city", city)
            o.put("temperature", temperature)
            o.put("description", description)
            o.put("humidity", humidity)
            o.put("wind", wind)
            o.put("high", high)
            o.put("low", low)
            return o
        }

        companion object {
            fun fromJson(json: JSONObject): WeatherInfo {
                return WeatherInfo(
                    city = json.optString("city", "지역"),
                    temperature = json.optString("temperature", "--°"),
                    description = json.optString("description", "날씨 확인 중"),
                    humidity = json.optString("humidity", "--%"),
                    wind = json.optString("wind", "--"),
                    high = json.optString("high", "--°"),
                    low = json.optString("low", "--°")
                )
            }
        }
    }

    data class DayInfo(
        val date: String,
        val code: Int,
        val high: String,
        val low: String
    )

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    // ───────── 지역 (번호로 저장) ─────────

    fun city(context: Context): Int {
        val i = try {
            prefs(context).getInt(KEY_CITY, DEFAULT_CITY)
        } catch (_: Exception) {
            DEFAULT_CITY
        }
        return if (i in names.indices) i else DEFAULT_CITY
    }

    fun cityName(context: Context): String {
        return names[city(context)]
    }

    fun setCity(context: Context, index: Int) {
        if (index !in names.indices) return
        // 지역이 바뀌면 이전 지역 날씨는 지움
        prefs(context).edit()
            .putInt(KEY_CITY, index)
            .remove(KEY_DATA)
            .remove(KEY_DAILY)
            .apply()
    }

    // ───────── 화면에 쓰는 글자 ─────────

    private fun dateKey(y: Int, m: Int, d: Int): String {
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
    }

    private fun todayKey(): String {
        val c = Calendar.getInstance()
        return dateKey(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    // 달력 칸에 들어가는 짧은 날씨 (예: ☀️12°)
    fun label(context: Context, y: Int, m: Int, d: Int): String {
        val key = dateKey(y, m, d)
        val day = findDay(context, key)
        if (day != null) {
            return iconOf(day.code) + day.high
        }
        if (key == todayKey()) {
            val saved = getSaved(context)
            if (saved != null) return saved.temperature
        }
        return ""
    }

    // 날짜 화면·카드에 쓰는 설명
    fun detail(context: Context, y: Int, m: Int, d: Int): String {
        val key = dateKey(y, m, d)
        if (key == todayKey()) {
            val saved = getSaved(context)
            if (saved != null) return saved.detail()
            return detail(context)
        }
        val day = findDay(context, key)
        if (day != null) {
            return "${cityName(context)} ${iconOf(day.code)} ${weatherDescription(day.code)} · 최고 ${day.high} / 최저 ${day.low}"
        }
        return "예보 정보 없음"
    }

    fun label(context: Context): String {
        val saved = getSaved(context)
        return if (saved != null) {
            "${saved.city} ${saved.temperature} ${saved.description}"
        } else {
            "${cityName(context)} · 날씨 확인 중"
        }
    }

    fun detail(context: Context): String {
        val saved = getSaved(context)
        return saved?.detail() ?: "${cityName(context)}\n날씨 정보를 불러오는 중입니다."
    }

    // ───────── 저장된 데이터 읽기 ─────────

    fun getSaved(context: Context): WeatherInfo? {
        return try {
            val raw = prefs(context).getString(KEY_DATA, null)
            if (raw == null) null else WeatherInfo.fromJson(JSONObject(raw))
        } catch (_: Exception) {
            null
        }
    }

    private fun findDay(context: Context, key: String): DayInfo? {
        return try {
            val raw = prefs(context).getString(KEY_DAILY, null) ?: return null
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optString("date") == key) {
                    return DayInfo(
                        key,
                        o.optInt("code", -1),
                        o.optString("high", "--°"),
                        o.optString("low", "--°")
                    )
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun lastUpdated(context: Context): Long {
        return prefs(context).getLong(KEY_TIME, 0L)
    }

    // ───────── 인터넷에서 새로 받아오기 ─────────

    fun refresh(context: Context, done: (() -> Unit)? = null) {
        val appContext = context.applicationContext

        executor.execute {
            try {
                val index = city(appContext)
                val selected = names[index]

                val urlString =
                    "https://api.open-meteo.com/v1/forecast" +
                        "?latitude=${lats[index]}" +
                        "&longitude=${lons[index]}" +
                        "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m" +
                        "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                        "&forecast_days=14" +
                        "&timezone=Asia%2FSeoul"

                val connection = URL(urlString).openConnection() as HttpURLConnection
                connection.connectTimeout = 10000
                connection.readTimeout = 10000
                connection.requestMethod = "GET"

                try {
                    val response = connection.inputStream.bufferedReader().use { it.readText() }

                    val root = JSONObject(response)
                    val current = root.getJSONObject("current")
                    val daily = root.getJSONObject("daily")

                    val temperature = current.optDouble("temperature_2m", Double.NaN)
                    val humidity = current.optInt("relative_humidity_2m", -1)
                    val wind = current.optDouble("wind_speed_10m", Double.NaN)
                    val code = current.optInt("weather_code", -1)

                    val times = daily.getJSONArray("time")
                    val codes = daily.getJSONArray("weather_code")
                    val maxes = daily.getJSONArray("temperature_2m_max")
                    val mins = daily.getJSONArray("temperature_2m_min")

                    val dailyArr = JSONArray()
                    for (i in 0 until times.length()) {
                        val o = JSONObject()
                        o.put("date", times.getString(i))
                        o.put("code", codes.optInt(i, -1))
                        o.put("high", formatTemperature(maxes.optDouble(i, Double.NaN)))
                        o.put("low", formatTemperature(mins.optDouble(i, Double.NaN)))
                        dailyArr.put(o)
                    }

                    val todayMax = maxes.optDouble(0, Double.NaN)
                    val todayMin = mins.optDouble(0, Double.NaN)

                    val info = WeatherInfo(
                        city = selected,
                        temperature = formatTemperature(temperature),
                        description = weatherDescription(code),
                        humidity = if (humidity >= 0) "$humidity%" else "--%",
                        wind = if (wind.isNaN() || wind.isInfinite()) "--" else "${wind.toInt()} km/h",
                        high = formatTemperature(todayMax),
                        low = formatTemperature(todayMin)
                    )

                    // 받아오는 동안 지역이 바뀌었으면 저장하지 않음
                    if (city(appContext) == index) {
                        prefs(appContext).edit()
                            .putString(KEY_DATA, info.toJson().toString())
                            .putString(KEY_DAILY, dailyArr.toString())
                            .putLong(KEY_TIME, System.currentTimeMillis())
                            .apply()
                    }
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

    private fun formatTemperature(value: Double): String {
        return if (value.isNaN() || value.isInfinite()) {
            "--°"
        } else {
            "${Math.round(value)}°"
        }
    }

    private fun iconOf(code: Int): String {
        return when (code) {
            0, 1 -> "☀️"
            2 -> "⛅"
            3 -> "☁️"
            45, 48 -> "🌫️"
            51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> "🌧️"
            71, 73, 75, 77, 85, 86 -> "❄️"
            95, 96, 99 -> "⛈️"
            else -> "☁️"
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
