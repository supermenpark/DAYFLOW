package com.dayflow.app

import android.app.AlertDialog
import android.graphics.Color
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private data class SmartSlot(
    val start: Int,
    val end: Int
) {
    val minutes: Int
        get() = end - start

    fun label(): String = String.format(
        Locale.KOREA,
        "%02d:%02d~%02d:%02d",
        start / 60,
        start % 60,
        end / 60,
        end % 60
    )
}

private data class SmartHit(
    val year: Int,
    val month: Int,
    val day: Int,
    val text: String,
    val memo: Boolean
)

private fun MainActivity.smartDateKey(
    y: Int,
    m: Int,
    d: Int
): String =
    String.format(
        Locale.KOREA,
        "%04d%02d%02d",
        y,
        m,
        d
    )

private fun MainActivity.smartRoot(): LinearLayout {
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(
            dp(18),
            dp(10),
            dp(18),
            dp(16)
        )
    }
}

private fun MainActivity.smartText(
    text: String,
    size: Float = 14f,
    bold: Boolean = false
): TextView {
    return label(text, size, bold).apply {
        setTextColor(
            Color.parseColor("#4D4A39")
        )
        setPadding(
            0,
            dp(5),
            0,
            dp(5)
        )
    }
}

private fun MainActivity.smartSection(
    root: LinearLayout,
    title: String
) {
    root.addView(
        smartText(title, 16f, true).apply {
            setTextColor(
                Color.parseColor("#77704C")
            )
            setPadding(
                0,
                dp(13),
                0,
                dp(6)
            )
        }
    )
}

private fun MainActivity.smartButton(
    root: LinearLayout,
    title: String,
    detail: String,
    action: () -> Unit
) {
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(
            dp(14),
            dp(10),
            dp(14),
            dp(10)
        )
        background = softGradient(
            16,
            "#FBF8EF",
            "#EEE7D6",
            "#D8CCB1"
        )
        isClickable = true
        isFocusable = true
    }

    box.addView(
        smartText(title, 15f, true)
    )

    box.addView(
        smartText(detail, 11.5f)
    )

    val lp = LinearLayout.LayoutParams(
        -1,
        -2
    )

    lp.bottomMargin = dp(8)

    root.addView(box, lp)

    box.setOnClickListener {
        action()
    }
}

private fun MainActivity.smartToday():
    Triple<Int, Int, Int> {

    val c = Calendar.getInstance()

    return Triple(
        c.get(Calendar.YEAR),
        c.get(Calendar.MONTH) + 1,
        c.get(Calendar.DAY_OF_MONTH)
    )
}

private fun MainActivity.smartMinutes(
    raw: String
): Int? {

    val value = undone(raw)

    if (!isTimed(value)) {
        return null
    }

    val p = value.split("|")

    val h = p.getOrNull(0)
        ?.trim()
        ?.toIntOrNull()
        ?: return null

    val m = p.getOrNull(1)
        ?.trim()
        ?.toIntOrNull()
        ?: return null

    if (h !in 0..23 || m !in 0..59) {
        return null
    }

    return h * 60 + m
}

private fun MainActivity.smartSlots(
    events: List<String>
): List<SmartSlot> {

    val occupied = events
        .filter { !isDone(it) }
        .mapNotNull { raw ->

            val start = smartMinutes(raw)
                ?: return@mapNotNull null

            SmartSlot(
                start,
                (start + 60).coerceAtMost(24 * 60)
            )
        }
        .sortedBy { it.start }

    val result = mutableListOf<SmartSlot>()

    var cursor = 8 * 60

    for (item in occupied) {

        if (item.start > cursor) {

            val gap = SmartSlot(
                cursor,
                item.start
            )

            if (gap.minutes >= 30) {
                result.add(gap)
            }
        }

        cursor = maxOf(
            cursor,
            item.end
        )
    }

    if (cursor < 21 * 60) {

        val gap = SmartSlot(
            cursor,
            21 * 60
        )

        if (gap.minutes >= 30) {
            result.add(gap)
        }
    }

    return result
}

private fun MainActivity.smartAddTimedEvent(
    y: Int,
    m: Int,
    d: Int,
    minute: Int,
    title: String
) {

    val list = Scheduler
        .loadEvents(this, y, m, d)
        .toMutableList()

    val h = minute / 60
    val mi = minute % 60

    val raw = "$h|$mi|$title"

    if (
        list.any {
            smartMinutes(it) == minute &&
            !isDone(it)
        }
    ) {

        Toast.makeText(
            this,
            "해당 시간에 일정이 이미 있어요.",
            Toast.LENGTH_SHORT
        ).show()

        return
    }

    list.add(raw)

    Scheduler.saveEvents(
        this,
        y,
        m,
        d,
        list
    )

    WidgetProvider.refresh(this)

    Toast.makeText(
        this,
        "빈 시간에 일정을 배치했어요.",
        Toast.LENGTH_SHORT
    ).show()

    show(0)
}

internal fun MainActivity.showSmartAssistant() {

    val root = smartRoot()

    val scroll = ScrollView(this)

    scroll.addView(root)

    val today = smartToday()

    val events = Scheduler.loadEvents(
        this,
        today.first,
        today.second,
        today.third
    )

    val remaining = events.filterNot {
        isDone(it)
    }

    val slots = smartSlots(events)

    val nextDday = Extra.ddayNext(this)
        ?: Extra.ddayGet(
            this,
            today.first,
            today.second,
            today.third
        )

    smartSection(
        root,
        "오늘의 스마트 브리핑"
    )

    root.addView(
        smartText(
            "오늘 일정 ${events.size}건 · " +
            "완료 ${events.count { isDone(it) }}건 · " +
            "남은 일정 ${remaining.size}건"
        )
    )

    root.addView(
        smartText(
            if (slots.isEmpty()) {
                "분석 가능한 30분 이상의 빈 시간이 없어요."
            } else {
                "활용 가능한 빈 시간 ${slots.size}곳을 찾았어요."
            }
        )
    )

    if (nextDday != null) {
        root.addView(
            smartText(
                "다가오는 D-day · $nextDday"
            )
        )
    }

    smartSection(
        root,
        "스마트 비서 기능"
    )

    smartButton(
        root,
        "◷ 빈 시간 활용 매니저",
        "일정 사이의 여유 시간을 찾아 보여줘요."
    ) {
        showSmartFreeTime()
    }

    smartButton(
        root,
        "✦ 오늘의 우선순위",
        "미완료 일정 중 먼저 처리할 일을 추천해요."
    ) {
        showSmartPriorities()
    }

    smartButton(
        root,
        "＋ 스마트 일정 배치",
        "비어 있는 시간에 할 일을 배치해요."
    ) {
        showSmartAutoArrange()
    }

    smartButton(
        root,
        "□ 준비물 체크리스트",
        "오늘 외출·회의·여행 준비물을 관리해요."
    ) {
        showSmartChecklist(
            today.first,
            today.second,
            today.third
        )
    }

    smartButton(
        root,
        "⌕ 통합 검색",
        "일정과 메모를 검색해요."
    ) {
        showSmartSearch()
    }

    AlertDialog.Builder(this)
        .setTitle("DAYFLOW 스마트 비서")
        .setView(scroll)
        .setPositiveButton("닫기", null)
        .show()
}

internal fun MainActivity.showSmartFreeTime() {

    val today = smartToday()

    val events = Scheduler.loadEvents(
        this,
        today.first,
        today.second,
        today.third
    )

    val slots = smartSlots(events)

    val root = smartRoot()

    smartSection(
        root,
        "오늘의 빈 시간"
    )

    if (slots.isEmpty()) {

        root.addView(
            smartText(
                "현재 일정 기준으로 " +
                "30분 이상의 빈 시간이 없어요."
            )
        )

    } else {

        slots.forEach { slot ->

            root.addView(
                smartText(
                    "${slot.label()} · ${slot.minutes}분"
                )
            )
        }

        root.addView(
            smartText(
                "시간 지정 일정 기준으로 계산해요."
            )
        )
    }

    AlertDialog.Builder(this)
        .setTitle("빈 시간 활용 매니저")
        .setView(root)
        .setPositiveButton("확인", null)
        .show()
}