package com.dayflow.app

import android.content.Context
import java.util.Calendar

/** 말로 한 문장에서 시각을 읽어 끌 때까지 울리는 알람을 예약한다 */
object VoiceAlarm {

    /** 예약했으면 안내 문구를, 시각을 못 찾았으면 null을 돌려준다 */
    fun schedule(c: Context, said: String): String? {
        val parsed = parse(said) ?: return null
        val at = parsed.first
        val title = parsed.second
        val id = (at / 1000L % 900000L).toInt() + 100
        AlarmScheduler.set(c, id, at, title)

        val cal = Calendar.getInstance()
        cal.timeInMillis = at
        val h = cal.get(Calendar.HOUR_OF_DAY)
        val m = cal.get(Calendar.MINUTE)
        val ap = if (h < 12) "오전" else "오후"
        val h12 = if (h % 12 == 0) 12 else h % 12
        return "⏰ " + (cal.get(Calendar.MONTH) + 1) + "월 " + cal.get(Calendar.DAY_OF_MONTH) +
            "일 " + ap + " " + h12 + ":" + String.format("%02d", m) + "에 알람이 울려요"
    }

    private fun parse(raw: String): Pair<Long, String>? {
        var s = raw.trim()
            .replace("한 시간", "1시간")
            .replace("두 시간", "2시간")
            .replace("세 시간", "3시간")
            .replace("반 시간", "30분")
        val now = Calendar.getInstance()
        var at: Long? = null
        var rest = s

        // 1) 상대 시간: "N시간 M분 후", "N분 후", "N초 후"
        val rel = Regex("(?:(\\d+)\\s*시간)?\\s*(?:(\\d+)\\s*분)?\\s*(?:(\\d+)\\s*초)?\\s*(후|뒤)")
        val rm = rel.find(s)
        if (rm != null) {
            val hh = rm.groupValues[1].toLongOrNull() ?: 0L
            val mm = rm.groupValues[2].toLongOrNull() ?: 0L
            val ss = rm.groupValues[3].toLongOrNull() ?: 0L
            if (hh + mm + ss > 0) {
                at = now.timeInMillis + (hh * 3600L + mm * 60L + ss) * 1000L
                rest = s.replace(rm.value, " ")
            }
        }

        // 2) 절대 시각: "내일 오후 3시 반", "오전 9시 30분"
        if (at == null) {
            val abs = Regex("(오늘|내일|모레)?\\s*(오전|오후|아침|저녁|밤)?\\s*(\\d{1,2})\\s*시\\s*(?:(\\d{1,2})\\s*분|(반))?")
            val am = abs.find(s) ?: return null
            val day = am.groupValues[1]
            val ap = am.groupValues[2]
            var hour = am.groupValues[3].toInt()
            val minute = when {
                am.groupValues[5].isNotEmpty() -> 30
                am.groupValues[4].isNotEmpty() -> am.groupValues[4].toInt()
                else -> 0
            }
            if (hour > 24 || minute > 59) return null

            val c = Calendar.getInstance()
            c.set(Calendar.SECOND, 0)
            c.set(Calendar.MILLISECOND, 0)
            c.set(Calendar.MINUTE, minute)
            when (day) {
                "내일" -> c.add(Calendar.DAY_OF_YEAR, 1)
                "모레" -> c.add(Calendar.DAY_OF_YEAR, 2)
            }
            if (ap == "오후" || ap == "저녁" || ap == "밤") {
                if (hour < 12) hour += 12
            } else if (ap == "오전" || ap == "아침") {
                if (hour == 12) hour = 0
            }
            c.set(Calendar.HOUR_OF_DAY, hour % 24)

            // 오늘/내일을 말하지 않았고 이미 지난 시각이면 다음 가능한 시각으로
            if (day.isEmpty() && c.timeInMillis <= now.timeInMillis) {
                if (ap.isEmpty() && hour < 12) {
                    c.add(Calendar.HOUR_OF_DAY, 12)
                }
                if (c.timeInMillis <= now.timeInMillis) c.add(Calendar.DAY_OF_YEAR, 1)
            }
            at = c.timeInMillis
            rest = s.replace(am.value, " ")
        }

        // 제목: 시각 표현과 군더더기 말을 빼고 남은 내용
        var title = rest
        for (w in listOf("알람", "울려줘", "울려 줘", "울려", "알려줘", "알려 줘", "알려", "해줘", "해 줘",
            "예약", "일정", "추가", "등록", "설정", "에", "은", "는")) {
            title = title.replace(w, " ")
        }
        title = title.replace(Regex("\\s+"), " ").trim()
        if (title.isEmpty()) title = "알람"
        return Pair(at!!, title)
    }
}