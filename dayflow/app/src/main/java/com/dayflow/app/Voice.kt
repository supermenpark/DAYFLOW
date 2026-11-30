package com.dayflow.app

import android.content.Context
import java.util.Calendar

object Voice {

    // 예: "내일 오후 3시 치과", "모레 저녁 7시 반 약속"
    fun add(c: Context, text: String): String {
        var off = 0
        if (text.contains("모레")) off = 2 else if (text.contains("내일")) off = 1

        val rg = Regex("(오전|오후|아침|저녁|밤)?\\s*(\\d{1,2})\\s*시\\s*(반|(\\d{1,2})\\s*분)?")
        val mt = rg.find(text) ?: return "시간을 못 알아들었어요. 예: 내일 오후 3시 치과"
        val ap = mt.groupValues[1]
        var h = mt.groupValues[2].toIntOrNull() ?: return "시간을 못 알아들었어요"
        val mi = if (mt.groupValues[3] == "반") 30 else (mt.groupValues[4].toIntOrNull() ?: 0)
        if ((ap == "오후" || ap == "저녁" || ap == "밤") && h < 12) h += 12
        else if (ap == "" && h in 1..6) h += 12
        if (h > 23 || mi > 59) return "시간을 못 알아들었어요"

        var title = text.replace(mt.value, " ")
            .replace("오늘", " ").replace("내일", " ").replace("모레", " ")
            .replace("일정 추가", " ").replace("|", " ").trim()
        if (title.endsWith("에")) title = title.dropLast(1).trim()
        if (title.startsWith("에 ")) title = title.drop(2).trim()
        if (title.isEmpty()) title = "일정"

        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_MONTH, off)
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)

        Scheduler.schedule(c, y, m, d, h, mi, 0, title)
        val list = Scheduler.loadEvents(c, y, m, d)
        list.add(h.toString() + "|" + mi + "|" + title + "|0")
        Scheduler.saveEvents(c, y, m, d, list)
        return m.toString() + "월 " + d + "일 " + String.format("%02d:%02d", h, mi) + " \"" + title + "\" 등록 (당일 알림)"
    }
}
