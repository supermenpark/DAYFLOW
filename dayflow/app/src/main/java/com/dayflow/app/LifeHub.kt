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
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// DAYFLOW 라이프 허브: 기존 일정·날씨·D-day를 읽고 습관/시간 기록은 별도 저장합니다.
internal fun MainActivity.lifePrefs() =
    getSharedPreferences("dayflow_life_hub", MODE_PRIVATE)

internal fun MainActivity.lifeDateKey(): String =
    SimpleDateFormat("yyyyMMdd", Locale.KOREA).format(Calendar.getInstance().time)

internal fun MainActivity.lifeHabits(): JSONArray = try {
    JSONArray(lifePrefs().getString("habits", "[]") ?: "[]")
} catch (_: Exception) { JSONArray() }

internal fun MainActivity.lifeLogs(): JSONArray = try {
    JSONArray(lifePrefs().getString("time_logs", "[]") ?: "[]")
} catch (_: Exception) { JSONArray() }

internal fun MainActivity.lifeChecked(): MutableSet<String> =
    lifePrefs().getStringSet("checked_${lifeDateKey()}", emptySet())?.toMutableSet()
        ?: mutableSetOf()

internal fun MainActivity.lifeText(text: String, size: Float = 14f, bold: Boolean = false): TextView {
    val v = label(text, size, bold)
    v.setTextColor(Color.parseColor("#4D4A39"))
    v.setPadding(0, dp(5), 0, dp(5))
    return v
}

internal fun MainActivity.lifeAction(text: String): TextView {
    val v = label(text, 13f, true)
    v.gravity = Gravity.CENTER
    v.setTextColor(Color.parseColor("#5C5A43"))
    v.background = softGradient(14, "#F7F2E3", "#E7DFC7", "#D5C9A8")
    v.setPadding(dp(10), dp(9), dp(10), dp(9))
    return v
}

internal fun MainActivity.lifeHubCard(): View {
    val c = card()
    val head = LinearLayout(this)
    head.orientation = LinearLayout.HORIZONTAL
    head.gravity = Gravity.CENTER_VERTICAL
    val title = lifeText("✨ DAYFLOW 라이프 허브", 16f, true)
    head.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
    head.addView(lifeText("열기  ›", 13f, true))
    c.addView(head)
    val events = lifeTodayEvents()
    val habits = lifeHabits()
    c.addView(lifeText(
        "일정 ${events.count { isDone(it) }}/${events.size} 완료  ·  습관 ${lifeChecked().size}/${habits.length()} 달성",
        13f
    ))
    c.addView(lifeText("하루 매니저 · 타임라인 · 습관 · 시간 분석 · 성장 기록", 11.5f))
    c.setOnClickListener { showLifeHub() }
    return c
}

internal fun MainActivity.lifeTodayEvents(): List<String> {
    val c = Calendar.getInstance()
    return Scheduler.loadEvents(this, c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
}

internal fun MainActivity.showLifeHub() {
    val scroll = ScrollView(this)

    val root = LinearLayout(this)
    root.orientation = LinearLayout.VERTICAL
    root.setPadding(dp(18), dp(8), dp(18), dp(16))
    scroll.addView(root)

    fun section(s: String) {
        val v = lifeText(s, 16f, true)
        v.setTextColor(Color.parseColor("#686443"))
        v.setPadding(0, dp(13), 0, dp(5))
        root.addView(v)
    }

    fun line(s: String) {
        root.addView(lifeText(s, 13f))
    }

    val now = Calendar.getInstance()
    val y = now.get(Calendar.YEAR)
    val m = now.get(Calendar.MONTH) + 1
    val d = now.get(Calendar.DAY_OF_MONTH)

    val events = Scheduler.loadEvents(this, y, m, d)
    val completed = events.count { isDone(it) }
    val remaining = events.filterNot { isDone(it) }
    val weather = Weather.getSaved(this)
    val dday = Extra.ddayNext(this) ?: Extra.ddayGet(this, y, m, d)

    section("오늘의 하루 매니저")
    line("오늘 일정 ${events.size}건 중 ${completed}건 완료")

    when {
        remaining.isEmpty() && events.isNotEmpty() ->
            line("🎉 오늘 일정을 모두 마쳤어요. 잠시 쉬어가세요.")

        remaining.size >= 5 ->
            line("중요한 일 1~2개를 먼저 골라 처리하는 것을 추천해요.")

        remaining.isNotEmpty() ->
            line("시간이 정해진 일정부터 확인하고 하나씩 끝내 보세요.")

        else ->
            line("오늘은 여유가 있어요. 꼭 해야 할 일 한 가지를 정해 보세요.")
    }

    if (dday != null) {
        line("📍 다가오는 D-day: $dday")
    }

    line(
        if (weather == null) {
            "날씨는 홈 화면에서 확인할 수 있어요."
        } else {
            "${weather.description} · ${weather.temperature} · ${Weather.cityName(this)}"
        }
    )

    section("하루 흐름 · 시간순 일정")

    val sorted = events.sortedBy {
        if (!isTimed(it)) {
            Int.MAX_VALUE
        } else {
            val p = undone(it).split("|")
            (p[0].trim().toIntOrNull() ?: 0) * 60 +
                (p[1].trim().toIntOrNull() ?: 0)
        }
    }

    if (sorted.isEmpty()) {
        line("등록된 일정이 없습니다.")
    }

    sorted.forEach {
        line((if (isDone(it)) "✓ " else "• ") + eventText(it))
    }

    section("습관 챌린지")

    val habits = lifeHabits()
    val checked = lifeChecked()

    if (habits.length() == 0) {
        line("습관 추가를 눌러 매일 실천할 항목을 등록하세요.")
    }

    for (i in 0 until habits.length()) {
        val h = habits.optJSONObject(i) ?: continue
        val id = h.optString("id")
        val name = h.optString("name")

        val item = lifeText(
            (if (checked.contains(id)) "☑ " else "□ ") + name,
            14f,
            checked.contains(id)
        )

        item.setOnClickListener {
            val set = lifeChecked()

            if (!set.add(id)) {
                set.remove(id)
            }

            lifePrefs().edit()
                .putStringSet("checked_${lifeDateKey()}", set)
                .apply()

            showLifeHub()
        }

        root.addView(item)
    }

    val habitRow = LinearLayout(this)
    habitRow.orientation = LinearLayout.HORIZONTAL

    val addHabit = lifeAction("＋ 습관 추가")
    val deleteHabit = lifeAction("습관 삭제")

    habitRow.addView(
        addHabit,
        LinearLayout.LayoutParams(0, dp(42), 1f)
    )

    habitRow.addView(
        deleteHabit,
        LinearLayout.LayoutParams(0, dp(42), 1f)
    )

    root.addView(habitRow)

    addHabit.setOnClickListener {
        val input = EditText(this)
        input.hint = "예: 20분 걷기"

        AlertDialog.Builder(this)
            .setTitle("습관 추가")
            .setView(input)
            .setPositiveButton("저장") { _, _ ->
                val name = input.text.toString().trim()

                if (name.isNotEmpty()) {
                    val a = lifeHabits()

                    a.put(
                        JSONObject()
                            .put("id", System.currentTimeMillis().toString())
                            .put("name", name)
                    )

                    lifePrefs().edit()
                        .putString("habits", a.toString())
                        .apply()

                    showLifeHub()
                }
            }
            .setNegativeButton("취소", null)
            .show()
    }    deleteHabit.setOnClickListener {
        if (habits.length() == 0) {
            Toast.makeText(
                this,
                "등록된 습관이 없습니다.",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            val names = Array(habits.length()) { i ->
                habits.optJSONObject(i)?.optString("name") ?: ""
            }

            AlertDialog.Builder(this)
                .setTitle("삭제할 습관 선택")
                .setItems(names) { _, which ->
                    val a = JSONArray()

                    for (i in 0 until habits.length()) {
                        if (i != which) {
                            a.put(habits.getJSONObject(i))
                        }
                    }

                    lifePrefs().edit()
                        .putString("habits", a.toString())
                        .apply()

                    showLifeHub()
                }
                .setNegativeButton("취소", null)
                .show()
        }
    }

    section("시간 분석 · 활동 시간")

    val logs = lifeLogs()
    val todayKey = lifeDateKey()

    val todayMinutes = (0 until logs.length()).sumOf { i ->
        val o = logs.optJSONObject(i)

        if (o?.optString("date") == todayKey) {
            o.optInt("minutes")
        } else {
            0
        }
    }

    line("오늘 기록: ${todayMinutes / 60}시간 ${todayMinutes % 60}분")

    val monthKey = todayKey.substring(0, 6)
    val totals = linkedMapOf<String, Int>()

    for (i in 0 until logs.length()) {
        val o = logs.optJSONObject(i) ?: continue

        if (o.optString("date").startsWith(monthKey)) {
            val name = o.optString("category", "기타")
            totals[name] = (totals[name] ?: 0) + o.optInt("minutes")
        }
    }

    if (totals.isEmpty()) {
        line("이번 달 활동 기록이 아직 없습니다.")
    }

    totals.toList()
        .sortedByDescending { it.second }
        .forEach { (name, mins) ->
            line("$name · ${mins / 60}시간 ${mins % 60}분")
        }

    val addTime = lifeAction("＋ 활동 시간 기록")

    root.addView(
        addTime,
        LinearLayout.LayoutParams(-1, dp(42))
    )

    addTime.setOnClickListener {
        showLifeTimeDialog()
    }

    section("성장 기록")

    val allChecks = lifePrefs().all
        .filterKeys { it.startsWith("checked_") }
        .sumOf { entry ->
            (entry.value as? Set<*>)?.size ?: 0
        }

    val totalMinutes = (0 until logs.length()).sumOf {
        logs.optJSONObject(it)?.optInt("minutes") ?: 0
    }

    line("누적 습관 실천: ${allChecks}회")
    line("오늘 완료한 일정: ${completed}건")
    line("누적 활동 시간: ${totalMinutes / 60}시간")

    AlertDialog.Builder(this)
        .setTitle("DAYFLOW 라이프 허브")
        .setView(scroll)
        .setPositiveButton("닫기", null)
        .show()
}internal fun MainActivity.showLifeTimeDialog() {
    val category = EditText(this)
    category.hint = "활동 이름 (예: 운동, 독서, 업무)"

    val minutes = EditText(this)
    minutes.hint = "사용 시간(분)"
    minutes.inputType = InputType.TYPE_CLASS_NUMBER

    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    box.setPadding(dp(20), dp(8), dp(20), 0)

    box.addView(category)
    box.addView(minutes)

    AlertDialog.Builder(this)
        .setTitle("활동 시간 기록")
        .setView(box)
        .setPositiveButton("저장") { _, _ ->
            val name = category.text.toString().trim()
            val value = minutes.text.toString().toIntOrNull()

            if (name.isNotEmpty() && value != null && value > 0) {
                val logs = lifeLogs()

                logs.put(
                    JSONObject()
                        .put("date", lifeDateKey())
                        .put("category", name)
                        .put("minutes", value)
                )

                lifePrefs().edit()
                    .putString("time_logs", logs.toString())
                    .apply()

                Toast.makeText(
                    this,
                    "활동 시간을 저장했어요.",
                    Toast.LENGTH_SHORT
                ).show()

                showLifeHub()
            } else {
                Toast.makeText(
                    this,
                    "활동 이름과 시간을 확인해 주세요.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        .setNegativeButton("취소", null)
        .show()
}