package com.dayflow.app

import android.graphics.Color
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar

// 타임머신: 오늘과 같은 날(작년·재작년…)과 7·30·100·200일 전 기록을 모아서 보여줘요

internal class PastRecord(
    val label: String,
    val y: Int,
    val m: Int,
    val d: Int,
    val daysAgo: Int,
    val events: List<String>,
    val memo: String,
    val mood: Int
)

// 그 날짜에 일정·메모·기분 중 하나라도 있는지
private fun MainActivity.tmHas(y: Int, m: Int, d: Int): Boolean {
    if (Scheduler.loadEvents(this, y, m, d).isNotEmpty()) return true
    if (Scheduler.getMemo(this, y, m, d).isNotBlank()) return true
    return getMood(y, m, d) in 1..5
}

// 기록이 하나라도 있으면 묶어서 돌려주고, 없으면 null
private fun MainActivity.tmRecordOf(
    label: String,
    y: Int,
    m: Int,
    d: Int,
    daysAgo: Int
): PastRecord? {
    val events = Scheduler.loadEvents(this, y, m, d)
    val memo = Scheduler.getMemo(this, y, m, d).trim()
    val mood = getMood(y, m, d)

    if (events.isEmpty() && memo.isEmpty() && mood !in 1..5) return null
    return PastRecord(label, y, m, d, daysAgo, events.toList(), memo, mood)
}

// 지난 기록 모으기 (가까운 순서로 최대 6개)
internal fun MainActivity.tmCollect(): List<PastRecord> {
    val now = Calendar.getInstance()
    val ty = now.get(Calendar.YEAR)
    val tm = now.get(Calendar.MONTH) + 1
    val td = now.get(Calendar.DAY_OF_MONTH)

    val base = Calendar.getInstance()
    base.set(ty, tm - 1, td, 12, 0, 0)

    val found = ArrayList<PastRecord>()
    val seen = HashSet<Int>()

    // 같은 날: 1년 전 ~ 10년 전
    for (k in 1..10) {
        val c = Calendar.getInstance()
        c.set(ty - k, tm - 1, td, 12, 0, 0)

        // 2월 29일처럼 그 해에 없는 날짜는 건너뜀
        if (c.get(Calendar.MONTH) != tm - 1 || c.get(Calendar.DAY_OF_MONTH) != td) continue

        val days = Math.round((base.timeInMillis - c.timeInMillis) / 86400000.0).toInt()
        val r = tmRecordOf("${k}년 전 오늘", c.get(Calendar.YEAR), tm, td, days)
        if (r != null) {
            found.add(r)
            seen.add(r.y * 10000 + r.m * 100 + r.d)
        }
    }

    // 기념일처럼 떨어진 날: 7·30·100·200·300·500·1000일 전
    val marks = intArrayOf(7, 30, 100, 200, 300, 500, 1000)
    for (n in marks) {
        val t = shiftDay(ty, tm, td, -n)
        val key = t.first * 10000 + t.second * 100 + t.third
        if (seen.contains(key)) continue

        val label = if (n == 7) "일주일 전" else "${n}일 전"
        val r = tmRecordOf(label, t.first, t.second, t.third, n)
        if (r != null) {
            found.add(r)
            seen.add(key)
        }
    }

    found.sortBy { it.daysAgo }
    return if (found.size > 6) found.subList(0, 6) else found
}

// 연속 기록 일수 (오늘 기록이 아직 없으면 어제부터 이어서 세요)
internal fun MainActivity.tmStreak(): Int {
    val now = Calendar.getInstance()
    val ty = now.get(Calendar.YEAR)
    val tm = now.get(Calendar.MONTH) + 1
    val td = now.get(Calendar.DAY_OF_MONTH)

    var i = if (tmHas(ty, tm, td)) 0 else 1
    var n = 0

    while (i <= 400) {
        val t = shiftDay(ty, tm, td, -i)
        if (tmHas(t.first, t.second, t.third)) {
            n++
            i++
        } else {
            break
        }
    }
    return n
}// 홈 화면에 들어가는 타임머신 카드
internal fun MainActivity.timeMachineCard(): View {
    val past = tmCollect()
    val streak = tmStreak()

    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    box.background = luxBackground(20, 0)
    box.elevation = dp(4).toFloat()
    box.setPadding(dp(16), dp(14), dp(16), dp(14))

    // ── 제목줄: 금빛 뱃지 + 제목 + 연속 기록 ──
    val head = LinearLayout(this)
    head.orientation = LinearLayout.HORIZONTAL
    head.gravity = Gravity.CENTER_VERTICAL

    val blp = LinearLayout.LayoutParams(dp(40), dp(40))
    blp.rightMargin = dp(10)
    head.addView(luxBadge("🕰", 40, 1), blp)

    val titleCol = LinearLayout(this)
    titleCol.orientation = LinearLayout.VERTICAL
    titleCol.addView(serif("타임머신", 17f, true, "#3F4128"))

    val sub = label("오늘과 같은 날의 기록", 11.5f, false)
    sub.setTextColor(Color.parseColor("#8A8470"))
    titleCol.addView(sub)

    head.addView(titleCol, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

    if (streak >= 1) {
        val chip = label("🔥 ${streak}일 연속", 11.5f, true)
        chip.setTextColor(Color.parseColor("#FFF1C2"))
        chip.background = round("#8E905A", 10)
        chip.setPadding(dp(10), dp(4), dp(10), dp(4))
        head.addView(chip)
    }
    box.addView(head)

    // ── 기록 목록 ──
    if (past.isEmpty()) {
        val empty = label(
            "아직 지난 기록이 없어요.\n오늘 남긴 일정·메모·기분이 먼 훗날의 타임머신이 돼요.",
            13f,
            false
        )
        empty.setTextColor(Color.parseColor("#6F6A52"))
        empty.setLineSpacing(0f, 1.2f)
        empty.setPadding(dp(2), dp(12), dp(2), dp(4))
        box.addView(empty)
    } else {
        for (r in past) {
            val row = LinearLayout(this)
            row.orientation = LinearLayout.VERTICAL
            row.background = round("#FBF5E2", 12)
            row.setPadding(dp(12), dp(10), dp(12), dp(10))

            val top = LinearLayout(this)
            top.orientation = LinearLayout.HORIZONTAL
            top.gravity = Gravity.CENTER_VERTICAL

            val lab = label(r.label, 13.5f, true)
            lab.setTextColor(Color.parseColor("#8A6A1E"))
            top.addView(lab)

            val date = label(
                "   ${r.y}.${r.m}.${r.d} (${weekdayKo(r.y, r.m, r.d)})",
                11f,
                false
            )
            date.setTextColor(Color.parseColor("#8A8470"))
            top.addView(date, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

            if (r.mood in 1..5) {
                top.addView(label(moodEmojis[r.mood - 1], 17f, false))
            }
            row.addView(top)

            // 일정은 최대 2건만 보여주고 나머지는 개수로
            val shown = if (r.events.size > 2) 2 else r.events.size
            for (i in 0 until shown) {
                val raw = r.events[i]
                val prefix = if (isDone(raw)) "✓ " else "• "
                val line = label(prefix + eventText(raw), 13f, false)
                line.setTextColor(Color.parseColor("#454438"))
                line.maxLines = 1
                line.ellipsize = TextUtils.TruncateAt.END
                line.setPadding(0, dp(4), 0, 0)
                row.addView(line)
            }
            if (r.events.size > 2) {
                val more = label("   외 ${r.events.size - 2}건", 11.5f, false)
                more.setTextColor(Color.parseColor("#8A8470"))
                row.addView(more)
            }

            if (r.memo.isNotEmpty()) {
                val memoLine = label("📝 " + r.memo, 12.5f, false)
                memoLine.setTextColor(Color.parseColor("#6F6A52"))
                memoLine.maxLines = 2
                memoLine.ellipsize = TextUtils.TruncateAt.END
                memoLine.setPadding(0, dp(4), 0, 0)
                row.addView(memoLine)
            }

            // 누르면 그 날짜 화면으로
            row.setOnClickListener {
                openNestedDay(r.y, r.m, r.d, null, null)
            }

            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.topMargin = dp(10)
            box.addView(row, lp)
        }

        val hint = label("기록을 누르면 그날로 이동해요", 11f, false)
        hint.setTextColor(Color.parseColor("#A7A092"))
        hint.setPadding(dp(4), dp(8), 0, 0)
        box.addView(hint)
    }

    // ── 미래의 나에게 쓰기 (타임캡슐) ──
    val capsule = nestedActionButton(
        "💌 미래의 나에게 쓰기",
        "정한 날 앱을 열면 도착해요",
        2
    ) {
        Capsule.write(this) { show(0) }
    }
    val clp = LinearLayout.LayoutParams(-1, -2)
    clp.topMargin = dp(12)
    box.addView(capsule, clp)

    return box
}