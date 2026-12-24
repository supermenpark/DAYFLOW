package com.dayflow.app

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Calendar

private fun MainActivity.smartText(
    text: String,
    size: Float = 13f,
    bold: Boolean = false,
    color: String = "#2B2A1C"
): TextView {
    return TextView(this).apply {
        this.text = text
        this.textSize = size
        this.typeface = if (bold) {
            Typeface.DEFAULT_BOLD
        } else {
            Typeface.DEFAULT
        }
        setTextColor(Color.parseColor(color))
    }
}

private fun MainActivity.smartDialog(
    title: String,
    body: LinearLayout
) {
    val sv = ScrollView(this).apply {
        setPadding(dp(16), dp(10), dp(16), dp(10))
        addView(body)
    }

    AlertDialog.Builder(this)
        .setTitle(title)
        .setView(sv)
        .setPositiveButton("닫기", null)
        .showLuxPopup()
}

internal fun MainActivity.showSmartPriorities() {
    val now = Calendar.getInstance()
    val y = now.get(Calendar.YEAR)
    val m = now.get(Calendar.MONTH) + 1
    val d = now.get(Calendar.DAY_OF_MONTH)

    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(8), dp(6), dp(8), dp(6))
    }

    box.addView(
        smartText(
            "${y}년 ${m}월 ${d}일 우선순위 일정",
            15f,
            true,
            "#2B2A1C"
        )
    )

    val events = Scheduler.loadEvents(this, y, m, d)

    if (events.isEmpty()) {
        box.addView(
            smartText(
                "오늘 등록된 일정이 없어요.",
                13f,
                false,
                "#666666"
            ).apply {
                setPadding(0, dp(8), 0, 0)
            }
        )
    } else {
        events.forEachIndexed { idx, raw ->
            val prefix = if (isDone(raw)) "✅ " else "▫️ "

            box.addView(
                smartText(
                    "${idx + 1}. $prefix${eventText(raw)}",
                    13.5f,
                    !isDone(raw),
                    "#2B2A1C"
                ).apply {
                    setPadding(0, dp(6), 0, 0)
                }
            )
        }
    }

    smartDialog("⭐ 오늘 우선순위", box)
}

internal fun MainActivity.showSmartAutoArrange() {
    val now = Calendar.getInstance()
    val y = now.get(Calendar.YEAR)
    val m = now.get(Calendar.MONTH) + 1
    val d = now.get(Calendar.DAY_OF_MONTH)

    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(8), dp(6), dp(8), dp(6))
    }

    box.addView(
        smartText(
            "${y}년 ${m}월 ${d}일 일정 정리 제안",
            15f,
            true,
            "#2B2A1C"
        )
    )

    val events = Scheduler.loadEvents(this, y, m, d)
    val pending = events.filter { !isDone(it) }
    val doneList = events.filter { isDone(it) }

    box.addView(
        smartText(
            "남은 일정: ${pending.size}건 / 완료: ${doneList.size}건",
            13f,
            false,
            "#555943"
        ).apply {
            setPadding(0, dp(6), 0, dp(6))
        }
    )

    if (pending.isEmpty()) {
        box.addView(
            smartText(
                "남은 일정이 없어요. 오늘 하루도 깔끔해요!",
                13f,
                false,
                "#2E6B2E"
            )
        )
    } else {
        pending.forEachIndexed { idx, raw ->
            box.addView(
                smartText(
                    "• ${idx + 1}순위: ${eventText(raw)}",
                    13.5f,
                    true,
                    "#2B2A1C"
                ).apply {
                    setPadding(0, dp(4), 0, 0)
                }
            )
        }
    }

    smartDialog("🪄 일정 자동 정리", box)
}

internal fun MainActivity.showSmartChecklist(
    y: Int,
    m: Int,
    d: Int
) {
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(8), dp(6), dp(8), dp(6))
    }

    val headerRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    headerRow.addView(
        smartText(
            "${y}년 ${m}월 ${d}일 체크리스트",
            15f,
            true,
            "#2B2A1C"
        )
    )

    box.addView(headerRow)

    val events = Scheduler.loadEvents(this, y, m, d)
    val memo = Scheduler.getMemo(this, y, m, d)

    if (events.isNotEmpty()) {
        box.addView(
            smartText(
                "[일정]",
                13f,
                true,
                "#555943"
            ).apply {
                setPadding(0, dp(8), 0, dp(2))
            }
        )

        events.forEach { raw ->
            val mark = if (isDone(raw)) "☑" else "☐"

            box.addView(
                smartText(
                    "$mark ${eventText(raw)}",
                    13f,
                    false,
                    "#2B2A1C"
                ).apply {
                    setPadding(dp(4), dp(2), 0, dp(2))
                }
            )
        }
    }

    if (memo.isNotBlank()) {
        box.addView(
            smartText(
                "[메모]",
                13f,
                true,
                "#555943"
            ).apply {
                setPadding(0, dp(8), 0, dp(2))
            }
        )

        box.addView(
            smartText(
                memo,
                13f,
                false,
                "#2B2A1C"
            ).apply {
                setPadding(dp(4), dp(2), 0, dp(2))
            }
        )
    }

    if (events.isEmpty() && memo.isBlank()) {
        box.addView(
            smartText(
                "${y}년 ${m}월 ${d}일에 기록된 항목이 없어요.",
                13f,
                false,
                "#666666"
            ).apply {
                setPadding(0, dp(8), 0, 0)
            }
        )
    }

    smartDialog(
        "📋 ${y}년 ${m}월 ${d}일 체크리스트",
        box
    )
}

internal fun MainActivity.showSmartSearch() {
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(8), dp(6), dp(8), dp(6))
    }

    val now = Calendar.getInstance()
    val y = now.get(Calendar.YEAR)
    val m = now.get(Calendar.MONTH) + 1
    val d = now.get(Calendar.DAY_OF_MONTH)

    box.addView(
        smartText(
            "${y}년 ${m}월 ${d}일 기준 일정·메모 요약",
            14.5f,
            true,
            "#2B2A1C"
        )
    )

    val todayEvents = Scheduler.loadEvents(this, y, m, d)
    val todayMemo = Scheduler.getMemo(this, y, m, d)

    box.addView(
        smartText(
            "• 오늘 일정: ${
                if (todayEvents.isEmpty()) "없음"
                else "${todayEvents.size}건"
            }",
            13f,
            false,
            "#2B2A1C"
        ).apply {
            setPadding(0, dp(6), 0, 0)
        }
    )

    box.addView(
        smartText(
            "• 오늘 메모: ${
                if (todayMemo.isBlank()) "없음"
                else todayMemo.take(80)
            }",
            13f,
            false,
            "#2B2A1C"
        ).apply {
            setPadding(0, dp(4), 0, 0)
        }
    )

    smartDialog("🔍 스마트 요약·검색", box)
}
