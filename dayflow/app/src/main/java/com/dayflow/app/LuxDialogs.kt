package com.dayflow.app

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.ScrollView
import android.widget.Toast
import java.util.Calendar

// 달력 팝업과 같은 디자인의 공통 팝업
internal fun MainActivity.showLuxDialog(
    title: String,
    content: View,
    okText: String,
    icon: String,
    onOk: () -> Unit
) {
    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    box.background = luxBackground(22, 0)
    box.setPadding(dp(14), dp(18), dp(14), dp(16))

    // 머리: 달력 팝업과 같은 금빛 아이콘 + 제목 + 장식선
    val head = LinearLayout(this)
    head.orientation = LinearLayout.VERTICAL
    head.gravity = Gravity.CENTER_HORIZONTAL
    head.addView(luxBadge(icon, 56, 0), LinearLayout.LayoutParams(dp(56), dp(56)))

    val titleView = serif(title, 19f, true, "#3F4128")
    titleView.gravity = Gravity.CENTER
    titleView.setPadding(0, dp(10), 0, dp(6))
    head.addView(titleView)

    fun hairline(): View {
        val v = View(this)
        v.setBackgroundColor(Color.parseColor("#DCC98F"))
        return v
    }

    val ornament = LinearLayout(this)
    ornament.orientation = LinearLayout.HORIZONTAL
    ornament.gravity = Gravity.CENTER_VERTICAL
    ornament.addView(hairline(), LinearLayout.LayoutParams(0, dp(1), 1f))
    val diamond = label("◆", 8f, false)
    diamond.setTextColor(Color.parseColor("#B08A3C"))
    diamond.setPadding(dp(10), 0, dp(10), 0)
    ornament.addView(diamond)
    ornament.addView(hairline(), LinearLayout.LayoutParams(0, dp(1), 1f))

    val olp = LinearLayout.LayoutParams(-1, -2)
    olp.setMargins(dp(20), 0, dp(20), dp(4))
    head.addView(ornament, olp)
    box.addView(head, LinearLayout.LayoutParams(-1, -2))

    val clp = LinearLayout.LayoutParams(-1, -2)
    clp.topMargin = dp(8)
    box.addView(content, clp)

    val scroll = ScrollView(this)
    scroll.addView(box)
    val dialog = AlertDialog.Builder(this).setView(scroll).create()
    dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

    val buttons = LinearLayout(this)
    buttons.orientation = LinearLayout.HORIZONTAL

    fun addButton(text: String, tint: Int, action: () -> Unit) {
        val b = label(text, 15f, true)
        b.gravity = Gravity.CENTER
        styleButton(b, tint, 14)
        b.setPadding(0, dp(12), 0, dp(12))
        b.setOnClickListener { action() }
        val lp = wrap()
        lp.setMargins(dp(4), 0, dp(4), 0)
        buttons.addView(b, lp)
    }

    addButton("취소", 2) { dialog.dismiss() }
    addButton(okText, 0) {
        box.clearFocus() // 직접 입력한 숫자도 반영
        dialog.dismiss()
        onOk()
    }

    val blp = LinearLayout.LayoutParams(-1, -2)
    blp.topMargin = dp(14)
    box.addView(buttons, blp)
    dialog.show()
}

internal fun MainActivity.luxInput(hintText: String): EditText {
    val e = EditText(this)
    e.hint = hintText
    e.textSize = 15f
    e.setTextColor(Color.parseColor("#222222"))
    e.setHintTextColor(Color.parseColor("#A7A092"))
    e.background = round("#F8F5ED", 12)
    e.setPadding(dp(12), dp(12), dp(12), dp(12))
    return e
}

private fun MainActivity.luxPicker(min: Int, max: Int, start: Int): NumberPicker {
    val p = NumberPicker(this)
    p.minValue = min
    p.maxValue = max
    p.value = start.coerceIn(min, max)
    return p
}

private fun MainActivity.luxPickerRow(vararg items: Pair<NumberPicker, String>): LinearLayout {
    val row = LinearLayout(this)
    row.orientation = LinearLayout.HORIZONTAL
    row.gravity = Gravity.CENTER
    row.background = round("#F8F5ED", 14)
    row.setPadding(dp(4), dp(8), dp(4), dp(8))
    for ((picker, unit) in items) {
        row.addView(picker)
        val t = label(unit, 15f, true)
        t.setTextColor(Color.parseColor("#4A4D2E"))
        t.setPadding(dp(2), 0, dp(8), 0)
        row.addView(t)
    }
    return row
}

// 생일·D-day·메모 날짜 선택
internal fun MainActivity.showScrollDateDialog(
    title: String,
    initYear: Int,
    initMonth: Int,
    initDay: Int,
    onPicked: (yy: Int, mm: Int, dd: Int) -> Unit
) {
    val yp = luxPicker(1920, 2100, initYear)
    yp.wrapSelectorWheel = false
    val mp = luxPicker(1, 12, initMonth)
    val dayP = luxPicker(1, daysInMonthOf(initYear, initMonth), initDay)

    fun syncDays() {
        dayP.maxValue = daysInMonthOf(yp.value, mp.value)
    }
    yp.setOnValueChangedListener { _, _, _ -> syncDays() }
    mp.setOnValueChangedListener { _, _, _ -> syncDays() }

    showLuxDialog(title, luxPickerRow(yp to "년", mp to "월", dayP to "일"), "확인",
        if (title.contains("생일")) "🎂" else "📅") {
        onPicked(yp.value, mp.value, dayP.value)
    }
}

internal fun MainActivity.pickYearMonth() {
    val yp = luxPicker(1970, 2100, year)
    yp.wrapSelectorWheel = false
    val mp = luxPicker(1, 12, month)

    showLuxDialog("연·월 선택", luxPickerRow(yp to "년", mp to "월"), "이동", "🗓") {
        year = yp.value
        month = mp.value
        drawMonth()
    }
}

internal fun MainActivity.quickAddEventForDay(y: Int, m: Int, d: Int) {
    val input = luxInput("${m}월 ${d}일 할 일 또는 메모 입력")

    showLuxDialog("${y}년 ${m}월 ${d}일 빠른 추가", input, "저장", "✏️") {
        val text = input.text.toString().trim()
        if (text.isNotEmpty()) {
            val current = Scheduler.loadEvents(this, y, m, d).toMutableList()
            current.add(text)
            Scheduler.saveEvents(this, y, m, d, current)
            WidgetProvider.refresh(this)
            Toast.makeText(this, "저장했어요", Toast.LENGTH_SHORT).show()
            show(0)
        } else {
            Toast.makeText(this, "내용을 입력해 주세요", Toast.LENGTH_SHORT).show()
        }
    }
}

// D-day 등록
internal fun MainActivity.addDday() {
    val n = Calendar.getInstance()
    showScrollDateDialog(
        "D-day 날짜 선택",
        n.get(Calendar.YEAR),
        n.get(Calendar.MONTH) + 1,
        n.get(Calendar.DAY_OF_MONTH)
    ) { yy, mm, dd ->
        val e = luxInput("이름 (예: 여행, 시험)")
        showLuxDialog("D-day 이름", e, "저장", "📌") {
            val t = e.text.toString().trim()
            if (t.isNotEmpty()) {
                Extra.ddaySet(this, yy, mm, dd, t)
                WidgetProvider.refresh(this)
                show(cur)
            } else {
                Toast.makeText(this, "D-day 이름을 입력해 주세요", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

// 날씨 지역 선택
internal fun MainActivity.pickWeatherRegion() {
    val now = Weather.city(this)
    val items = Weather.names.mapIndexed { i, name ->
        LuxItem(
            i,
            if (i == now) "✅" else "📍",
            name,
            if (i == now) "지금 선택한 지역" else "",
            i % 3
        )
    }

    showLuxMenu("📍 날씨 지역 선택", items) { which ->
        Weather.setCity(this, which)
        Weather.refresh(this) {
            runOnUiThread {
                if (cur == 0 && !isFinishing && !isEmbeddedActive()) show(0)
            }
        }
        show(0)
    }
}

// 일정·메모 검색
internal fun MainActivity.showSearchDialog() {
    val input = luxInput("검색할 단어 (일정·메모)")
    input.setSingleLine(true)

    showLuxDialog("일정·메모 검색", input, "검색", "🔍") {
        val q = input.text.toString().trim()
        if (q.isEmpty()) {
            Toast.makeText(this, "검색어를 입력해 주세요", Toast.LENGTH_SHORT).show()
        } else {
            runSearch(q)
        }
    }
}

// 오늘 기준 앞뒤 1년 범위에서 일정과 메모를 찾음
internal fun MainActivity.runSearch(q: String) {
    val hits = ArrayList<SearchHit>()
    val c = Calendar.getInstance()
    c.add(Calendar.DAY_OF_MONTH, -365)

    for (i in 0..730) {
        val y = c.get(Calendar.YEAR)
        val m = c.get(Calendar.MONTH) + 1
        val d = c.get(Calendar.DAY_OF_MONTH)

        for (raw in Scheduler.loadEvents(this, y, m, d)) {
            val t = eventText(raw)
            if (t.contains(q, true)) hits.add(SearchHit(y, m, d, "📌 $t"))
        }
        val memo = Scheduler.getMemo(this, y, m, d)
        if (memo.isNotBlank() && memo.contains(q, true)) {
            val line = memo.lines().firstOrNull { it.contains(q, true) } ?: memo
            hits.add(SearchHit(y, m, d, "📝 " + line.trim().take(30)))
        }
        if (hits.size >= 60) break
        c.add(Calendar.DAY_OF_MONTH, 1)
    }

    if (hits.isEmpty()) {
        Toast.makeText(this, "'$q' 검색 결과가 없어요", Toast.LENGTH_SHORT).show()
        return
    }

    val items = hits.mapIndexed { i, h ->
        val parts = splitIcon(h.text)
        LuxItem(
            i,
            parts.first,
            parts.second,
            "${h.y}.${h.m}.${h.d} (${weekdayKo(h.y, h.m, h.d)})",
            i % 3
        )
    }

    showLuxMenu("🔍 검색 결과 ${hits.size}건", items) { which ->
        val h = hits[which]
        openNestedDay(h.y, h.m, h.d, null, null)
    }
}

// 날짜 화면의 메모 입력 팝업
internal fun MainActivity.editMemoDialog(y: Int, m: Int, d: Int) {
    val input = luxInput("메모를 입력하세요")
    input.setText(Scheduler.getMemo(this, y, m, d))
    input.minLines = 6
    input.gravity = Gravity.TOP or Gravity.START

    showLuxDialog("${m}월 ${d}일 메모", input, "저장", "📝") {
        Scheduler.setMemo(this, y, m, d, input.text.toString().trim())
        WidgetProvider.refresh(this)
        Toast.makeText(this, "저장했어요", Toast.LENGTH_SHORT).show()
        show(0)
    }
}
