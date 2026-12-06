package com.dayflow.app

import android.content.Context
import android.icu.util.ChineseCalendar
import java.util.Calendar
import java.util.GregorianCalendar
import kotlin.math.abs

object Fortune {

    private const val PREFS_NAME = "dayflow_fortune"
    private const val KEY_YEAR = "birth_year"
    private const val KEY_MONTH = "birth_month"
    private const val KEY_DAY = "birth_day"
    private const val KEY_IS_LUNAR = "birth_is_lunar"

    private var birthYear: Int = 0
    private var birthMonth: Int = 0
    private var birthDay: Int = 0
    private var birthIsLunar: Boolean = false

    var label: String = ""
        private set

    var message: String = ""
        private set

    var lucky: String = ""
        private set

    private val ZODIAC_ANIMALS = arrayOf(
        "원숭이띠", "닭띠", "개띠", "돼지띠",
        "쥐띠", "소띠", "호랑이띠", "토끼띠",
        "용띠", "뱀띠", "말띠", "양띠"
    )

    private val MESSAGES = arrayOf(
        "작은 계획 하나를 끝내면 하루 전체의 흐름이 가벼워집니다.",
        "서두르기보다 순서를 한 번만 점검하면 실수를 줄일 수 있어요.",
        "가까운 사람과의 짧은 대화가 좋은 힌트를 가져다줍니다.",
        "미뤄 둔 일 중 가장 쉬운 것부터 시작해 보세요.",
        "오늘은 컨디션과 집중력의 균형을 맞추는 것이 핵심입니다.",
        "불필요한 고민을 덜어낼수록 중요한 일에 힘이 실립니다."
    )

    private val LUCKY_ITEMS = arrayOf(
        "따뜻한 차 한 잔",
        "하늘색 메모지",
        "산책 15분",
        "여유 있는 출발",
        "깔끔한 책상 정리",
        "짧은 감사 인사"
    )

    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        birthYear = prefs.getInt(KEY_YEAR, 0)
        birthMonth = prefs.getInt(KEY_MONTH, 0)
        birthDay = prefs.getInt(KEY_DAY, 0)
        birthIsLunar = prefs.getBoolean(KEY_IS_LUNAR, false)
        rebuildLabel()
        refreshDaily(Calendar.getInstance())
    }

    fun setBirth(context: Context, year: Int, month: Int, day: Int, isLunar: Boolean = false) {
        birthYear = year
        birthMonth = month
        birthDay = day
        birthIsLunar = isLunar

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_YEAR, year)
            .putInt(KEY_MONTH, month)
            .putInt(KEY_DAY, day)
            .putBoolean(KEY_IS_LUNAR, isLunar)
            .apply()

        rebuildLabel()
        refreshDaily(Calendar.getInstance())
    }

    fun clearBirth(context: Context) {
        birthYear = 0
        birthMonth = 0
        birthDay = 0
        birthIsLunar = false

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()

        label = ""
        refreshDaily(Calendar.getInstance())
    }

    private fun refreshDaily(cal: Calendar) {
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        message = message(y, m, d, 0)
        lucky = lucky(y, m, d, 0)
    }

    private fun rebuildLabel() {
        if (birthYear <= 0 || birthMonth !in 1..12 || birthDay !in 1..31) {
            label = ""
            return
        }
        val solar = toSolarDate(birthYear, birthMonth, birthDay, birthIsLunar)
        val animal = zodiacAnimal(solar.first)
        val sign = starSign(solar.second, solar.third)
        label = "$animal · $sign"
    }

    fun toSolarDate(year: Int, month: Int, day: Int, isLunar: Boolean): Triple<Int, Int, Int> {
        if (!isLunar) return Triple(year, month, day)
        return try {
            val cc = ChineseCalendar().apply {
                clear()
                set(ChineseCalendar.EXTENDED_YEAR, year + 2637)
                set(ChineseCalendar.MONTH, month - 1)
                set(ChineseCalendar.DAY_OF_MONTH, day)
                set(ChineseCalendar.IS_LEAP_MONTH, 0)
            }
            val greg = GregorianCalendar().apply {
                timeInMillis = cc.timeInMillis
            }
            Triple(
                greg.get(Calendar.YEAR),
                greg.get(Calendar.MONTH) + 1,
                greg.get(Calendar.DAY_OF_MONTH)
            )
        } catch (_: Exception) {
            Triple(year, month, day)
        }
    }

    fun zodiacAnimal(year: Int): String {
        if (year <= 0) return ""
        val idx = ((year % 12) + 12) % 12
        return ZODIAC_ANIMALS[idx]
    }

    fun starSign(month: Int, day: Int): String {
        if (month !in 1..12 || day !in 1..31) return ""
        return when (month) {
            1 -> if (day <= 19) "염소자리" else "물병자리"
            2 -> if (day <= 18) "물병자리" else "물고기자리"
            3 -> if (day <= 20) "물고기자리" else "양자리"
            4 -> if (day <= 19) "양자리" else "황소자리"
            5 -> if (day <= 20) "황소자리" else "쌍둥이자리"
            6 -> if (day <= 21) "쌍둥이자리" else "게자리"
            7 -> if (day <= 22) "게자리" else "사자자리"
            8 -> if (day <= 22) "사자자리" else "처녀자리"
            9 -> if (day <= 22) "처녀자리" else "천칭자리"
            10 -> if (day <= 22) "천칭자리" else "전갈자리"
            11 -> if (day <= 22) "전갈자리" else "사수자리"
            12 -> if (day <= 24) "사수자리" else "염소자리"
            else -> ""
        }
    }

    fun score(year: Int, month: Int, day: Int, seedOffset: Int = 0): Int {
        val baseSeed = abs(year * 372 + month * 31 + day + birthYear * 13 + birthMonth * 7 + birthDay + seedOffset)
        return 60 + (baseSeed % 36)
    }

    fun message(year: Int, month: Int, day: Int, seedOffset: Int = 0): String {
        val idx = abs(year * 19 + month * 11 + day + birthMonth * 3 + birthDay + seedOffset) % MESSAGES.size
        return MESSAGES[idx]
    }

    fun lucky(year: Int, month: Int, day: Int, seedOffset: Int = 0): String {
        val idx = abs(year * 23 + month * 13 + day + birthMonth * 5 + birthDay + seedOffset) % LUCKY_ITEMS.size
        return LUCKY_ITEMS[idx]
    }

    fun today(year: Int, month: Int, day: Int): String {
        return message(year, month, day, 0)
    }
}
