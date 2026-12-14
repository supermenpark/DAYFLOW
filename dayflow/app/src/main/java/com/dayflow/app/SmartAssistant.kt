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
internal fun MainActivity.showSmartAutoArrange() {

    val today = smartToday()

    val events = Scheduler.loadEvents(
        this,
        today.first,
        today.second,
        today.third
    )

    val unscheduled = events.filter {
        !isDone(it) && !isTimed(it)
    }

    val slots = smartSlots(events)

    val root = smartRoot()

    smartSection(
        root,
        "일정 자동 배치 제안"
    )

    if (unscheduled.isEmpty()) {

        root.addView(
            smartText(
                "시간이 정해지지 않은 미완료 일정이 없어요."
            )
        )

    } else if (slots.none { it.minutes >= 60 }) {

        root.addView(
            smartText(
                "60분 이상 빈 시간이 없어 자동 배치를 제안하기 어려워요."
            )
        )

    } else {

        val slot = slots.first {
            it.minutes >= 60
        }

        root.addView(
            smartText(
                "가장 먼저 비는 시간: ${slot.label()}"
            )
        )

        root.addView(
            smartText(
                "시간 미지정 일정 ${unscheduled.size}건 중 하나를 선택하세요."
            )
        )

        unscheduled.forEach { task ->

            val name = undone(task)

            smartButton(
                root,
                "＋ $name",
                "선택한 빈 시간에 일정 추가"
            ) {

                AlertDialog.Builder(this)
                    .setTitle("일정 배치 확인")
                    .setMessage(
                        "${slot.label()}에\n$name\n일정을 추가할까요?"
                    )
                    .setPositiveButton("배치") { _, _ ->

                        smartAddTimedEvent(
                            today.first,
                            today.second,
                            today.third,
                            slot.start,
                            name
                        )
                    }
                    .setNegativeButton(
                        "취소",
                        null
                    )
                    .show()
            }
        }
    }

    AlertDialog.Builder(this)
        .setTitle("스마트 일정 자동 배치")
        .setView(
            ScrollView(this).apply {
                addView(root)
            }
        )
        .setPositiveButton("닫기", null)
        .show()
}

internal fun MainActivity.showSmartChecklist(
    y: Int,
    m: Int,
    d: Int
) {

    val prefs = getSharedPreferences(
        "dayflow_smart_assistant",
        android.content.Context.MODE_PRIVATE
    )

    val key = "checklist_${smartDateKey(y, m, d)}"

    val root = smartRoot()

    fun render() {

        root.removeAllViews()

        smartSection(
            root,
            "${m}월 ${d}일 준비물"
        )

        val items = prefs.getStringSet(
            key,
            emptySet()
        )?.toMutableSet() ?: mutableSetOf()

        if (items.isEmpty()) {

            root.addView(
                smartText(
                    "준비물을 추가해 보세요."
                )
            )
        }

        items.sorted().forEach { item ->

            val completed = item.startsWith("✓ ")

            val plain = item.removePrefix("✓ ")

            val line = smartText(
                (if (completed) "☑  " else "□  ") + plain,
                14f,
                completed
            )

            line.setOnClickListener {

                val updated = prefs.getStringSet(
                    key,
                    emptySet()
                )?.toMutableSet() ?: mutableSetOf()

                updated.remove(item)

                updated.add(
                    if (completed) plain
                    else "✓ $plain"
                )

                prefs.edit()
                    .putStringSet(key, updated)
                    .apply()

                render()
            }

            root.addView(line)
        }

        val add = smartText(
            "＋ 준비물 추가",
            14f,
            true
        ).apply {

            gravity = Gravity.CENTER

            background = softGradient(
                14,
                "#F7F2E3",
                "#E7DFC7",
                "#D5C9A8"
            )

            setPadding(
                dp(12),
                dp(11),
                dp(12),
                dp(11)
            )
        }

        root.addView(add)

        add.setOnClickListener {

            val input = EditText(this).apply {
                hint = "예: 우산, 서류, 충전기"
            }

            AlertDialog.Builder(this)
                .setTitle("준비물 추가")
                .setView(input)
                .setPositiveButton("저장") { _, _ ->

                    val value = input.text
                        .toString()
                        .trim()

                    if (value.isNotEmpty()) {

                        val updated = prefs.getStringSet(
                            key,
                            emptySet()
                        )?.toMutableSet() ?: mutableSetOf()

                        updated.add(value)

                        prefs.edit()
                            .putStringSet(key, updated)
                            .apply()

                        render()
                    }
                }
                .setNegativeButton(
                    "취소",
                    null
                )
                .show()
        }
    }

    render()

    AlertDialog.Builder(this)
        .setTitle("준비물 체크리스트")
        .setView(
            ScrollView(this).apply {
                addView(root)
            }
        )
        .setPositiveButton("닫기", null)
        .show()
}
internal fun MainActivity.showSmartPriorities() {
    val (y, m, d) = smartToday()
    val events = Scheduler.loadEvents(this, y, m, d)

    val unfinished = events.filter { !isDone(it) }
    val completed = events.filter { isDone(it) }
    val timed = unfinished.filter { isTimed(undone(it)) }
    val untimed = unfinished.filter { !isTimed(undone(it)) }

    val root = smartRoot()

    smartSection(root, "오늘의 우선순위")
    smartText(root, "$y년 $m월 $d일", 13f, false)

    smartSection(root, "1. 먼저 확인할 일정")
    if (timed.isEmpty()) {
        smartText(root, "시간이 지정된 미완료 일정이 없습니다.", 14f)
    } else {
        timed.sortedBy { smartMinutes(it) ?: 1440 }.forEach {
            smartText(root, "⏰ ${eventText(it)}", 15f, true)
        }
    }

    smartSection(root, "2. 처리할 할 일")
    if (untimed.isEmpty()) {
        smartText(root, "남은 할 일이 없습니다.", 14f)
    } else {
        untimed.forEach {
            smartText(root, "□ ${eventText(it)}", 14f)
        }
    }

    smartSection(root, "3. 오늘의 진행 상황")
    smartText(root, "전체 일정 ${events.size}건", 14f)
    smartText(root, "완료 ${completed.size}건 · 미완료 ${unfinished.size}건", 14f)

    val percent = if (events.isEmpty()) 0
        else completed.size * 100 / events.size

    smartText(root, "오늘의 완료율 $percent%", 19f, true)

    smartSection(root, "제나의 제안")
    val advice = when {
        unfinished.isEmpty() -> "오늘 계획한 일을 모두 마쳤어요. 충분히 쉬어도 좋겠습니다."
        timed.isNotEmpty() -> "시간이 정해진 일정부터 확인하고, 남은 할 일은 여유 시간에 처리해 보세요."
        else -> "남은 할 일 중 가장 중요한 한 가지부터 시작해 보세요."
    }
    smartText(root, advice, 14f)

    AlertDialog.Builder(this)
        .setTitle("오늘의 우선순위")
        .setView(ScrollView(this).apply {
            addView(root)
            setPadding(dp(16), dp(8), dp(16), dp(8))
        })
        .setPositiveButton("닫기", null)
        .show()
}

internal fun MainActivity.showSmartSearch() {
    val input = EditText(this)
    input.hint = "일정 또는 메모 검색어 입력"
    input.inputType = InputType.TYPE_CLASS_TEXT
    input.setSingleLine(true)

    AlertDialog.Builder(this)
        .setTitle("DAYFLOW 통합 검색")
        .setMessage("저장된 일정과 메모에서 검색합니다.")
        .setView(input)
        .setPositiveButton("검색") { _, _ ->
            val keyword = input.text.toString().trim()
            if (keyword.isEmpty()) {
                Toast.makeText(this, "검색어를 입력해 주세요.", Toast.LENGTH_SHORT).show()
            } else {
                runSmartSearch(keyword)
            }
        }
        .setNegativeButton("취소", null)
        .show()
}

private fun MainActivity.runSmartSearch(keyword: String) {
    val today = Calendar.getInstance()
    val results = mutableListOf<String>()

    for (offset in -365..365) {
        val date = Calendar.getInstance().apply {
            timeInMillis = today.timeInMillis
            add(Calendar.DAY_OF_MONTH, offset)
        }

        val y = date.get(Calendar.YEAR)
        val m = date.get(Calendar.MONTH) + 1
        val d = date.get(Calendar.DAY_OF_MONTH)

        val events = Scheduler.loadEvents(this, y, m, d)
        for (event in events) {
            if (eventText(event).contains(keyword, ignoreCase = true)) {
                results.add(
                    "📅 $y.$m.$d\n${eventText(event)}"
                )
            }
        }

        val memo = Scheduler.getMemo(this, y, m, d)
        if (memo.contains(keyword, ignoreCase = true)) {
            results.add(
                "📝 $y.$m.$d\n$memo"
            )
        }
    }

    val message = if (results.isEmpty()) {
        "검색 결과가 없습니다."
    } else {
        "검색 결과 ${results.size}건\n\n" +
            results.take(100).joinToString("\n\n────────────\n\n")
    }

    AlertDialog.Builder(this)
        .setTitle("검색 결과")
        .setMessage(message)
        .setPositiveButton("확인", null)
        .show()
}
internal fun MainActivity.showSmartPriorities() {
    val (y, m, d) = smartToday()
    val events = Scheduler.loadEvents(this, y, m, d)
    val unfinished = events.filter { !isDone(it) }
    val completed = events.filter { isDone(it) }

    val root = smartRoot()
    smartSection(root, "오늘의 우선순위")

    root.addView(smartText("$y년 $m월 $d일"))
    root.addView(smartText("전체 ${events.size}건 · 완료 ${completed.size}건 · 남은 일정 ${unfinished.size}건"))

    unfinished.forEach {
        root.addView(smartText("□ ${eventText(it)}"))
    }

    val percent = if (events.isEmpty()) 0 else completed.size * 100 / events.size
    root.addView(smartText("오늘의 완료율 $percent%", 19f, true))

    AlertDialog.Builder(this)
        .setTitle("오늘의 우선순위")
        .setView(ScrollView(this).apply { addView(root) })
        .setPositiveButton("닫기", null)
        .show()
}

internal fun MainActivity.showSmartAutoArrange() {
    val (y, m, d) = smartToday()
    val events = Scheduler.loadEvents(this, y, m, d)
    val tasks = events.filter { !isDone(it) && !isTimed(it) }

    val root = smartRoot()
    smartSection(root, "스마트 일정 배치")

    if (tasks.isEmpty()) {
        root.addView(smartText("시간을 지정하지 않은 미완료 일정이 없습니다."))
    } else {
        tasks.forEach { task ->
            smartButton(root, undone(task), "일정 확인") {
                Toast.makeText(this, "기존 일정에서 시간을 지정해 주세요.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    AlertDialog.Builder(this)
        .setTitle("스마트 일정 배치")
        .setView(ScrollView(this).apply { addView(root) })
        .setPositiveButton("닫기", null)
        .show()
}

internal fun MainActivity.showSmartChecklist(y: Int, m: Int, d: Int) {
    val prefs = getSharedPreferences("dayflow_smart_assistant", android.content.Context.MODE_PRIVATE)
    val key = "checklist_${smartDateKey(y, m, d)}"
    val root = smartRoot()

    fun render() {
        root.removeAllViews()
        smartSection(root, "${m}월 ${d}일 준비물")

        val items = prefs.getStringSet(key, emptySet())?.toMutableSet() ?: mutableSetOf()

        items.sorted().forEach { item ->
            val done = item.startsWith("✓ ")
            val name = item.removePrefix("✓ ")
            val line = smartText((if (done) "☑ " else "□ ") + name)
            line.setOnClickListener {
                val updated = prefs.getStringSet(key, emptySet())?.toMutableSet() ?: mutableSetOf()
                updated.remove(item)
                updated.add(if (done) name else "✓ $name")
                prefs.edit().putStringSet(key, updated).apply()
                render()
            }
            root.addView(line)
        }

        val add = smartText("＋ 준비물 추가", 15f, true)
        add.setOnClickListener {
            val input = EditText(this)
            input.hint = "준비물 입력"
            AlertDialog.Builder(this)
                .setTitle("준비물 추가")
                .setView(input)
                .setPositiveButton("저장") { _, _ ->
                    val name = input.text.toString().trim()
                    if (name.isNotEmpty()) {
                        val updated = prefs.getStringSet(key, emptySet())?.toMutableSet() ?: mutableSetOf()
                        updated.add(name)
                        prefs.edit().putStringSet(key, updated).apply()
                        render()
                    }
                }
                .setNegativeButton("취소", null)
                .show()
        }
        root.addView(add)
    }

    render()
    AlertDialog.Builder(this)
        .setTitle("준비물 체크리스트")
        .setView(ScrollView(this).apply { addView(root) })
        .setPositiveButton("닫기", null)
        .show()
}

internal fun MainActivity.showSmartSearch() {
    val input = EditText(this)
    input.hint = "일정 또는 메모 검색어"

    AlertDialog.Builder(this)
        .setTitle("DAYFLOW 통합 검색")
        .setView(input)
        .setPositiveButton("검색") { _, _ ->
            val keyword = input.text.toString().trim()
            if (keyword.isNotEmpty()) {
                val now = Calendar.getInstance()
                val results = mutableListOf<String>()

                for (offset in -365..365) {
                    val date = Calendar.getInstance().apply {
                        timeInMillis = now.timeInMillis
                        add(Calendar.DAY_OF_MONTH, offset)
                    }
                    val y = date.get(Calendar.YEAR)
                    val m = date.get(Calendar.MONTH) + 1
                    val d = date.get(Calendar.DAY_OF_MONTH)

                    Scheduler.loadEvents(this, y, m, d).forEach {
                        if (eventText(it).contains(keyword, true)) {
                            results.add("일정 $y.$m.$d\n${eventText(it)}")
                        }
                    }

                    val memo = Scheduler.getMemo(this, y, m, d)
                    if (memo.contains(keyword, true)) {
                        results.add("메모 $y.$m.$d\n$memo")
                    }
                }

                AlertDialog.Builder(this)
                    .setTitle("검색 결과 ${results.size}건")
                    .setMessage(results.take(100).joinToString("\n\n"))
                    .setPositiveButton("확인", null)
                    .show()
            }
        }
        .setNegativeButton("취소", null)
        .show()
}

