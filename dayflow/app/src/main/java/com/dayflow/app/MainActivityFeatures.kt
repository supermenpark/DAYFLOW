package com.dayflow.app

import android.app.Activity
import android.app.AlertDialog
import android.content.ContentValues
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.icu.util.ChineseCalendar
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.Environment
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.text.InputFilter
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale

// ───────── 테마 · 기분 · 검색에서 함께 쓰는 값 ─────────

internal val moodEmojis = arrayOf("😄", "🙂", "😐", "😔", "😢")
internal val moodNames = arrayOf("최고", "좋음", "보통", "별로", "힘듦")
internal val themeNames = arrayOf(
    "골드 올리브", "미드나잇 블루", "로즈 와인", "벚꽃 핑크",
    "포레스트 그린", "다크 블랙", "크리스마스", "가을 단풍"
)
internal val themeIcons = arrayOf("✨", "🌙", "🍷", "🌸", "🌲", "🖤", "🎄", "🍁")
internal val themeModeNames = arrayOf("직접 선택", "🌓 낮·밤 자동", "🍂 계절 자동")

internal class Pal(
    val bg1: String,
    val bg2: String,
    val bg3: String,
    val dark1: String,
    val dark2: String,
    val edge: String,
    val navTop: String,
    val navBot: String,
    val navEdge: String
)

internal val PALS = arrayOf(
    // 0 골드 올리브
    Pal("#D9D1A2", "#A4A268", "#66683A", "#9A9C60", "#5B5E2F", "#D9CB7C", "#80824C", "#474925", "#BDB05F"),
    // 1 미드나잇 블루
    Pal("#C9D6E8", "#6F85A8", "#2E3F63", "#7C94BD", "#34466E", "#C9D8F0", "#4E6590", "#222F4D", "#A9BCE0"),
    // 2 로즈 와인
    Pal("#F3D9D6", "#C98F94", "#8A4C58", "#C9868E", "#8A4C58", "#F1C9CC", "#B06A75", "#6E3441", "#E8B7BD"),
    // 3 벚꽃 핑크
    Pal("#FBE4EA", "#E9A9BC", "#B0607A", "#D4748F", "#9C4560", "#FFE0EA", "#C9627F", "#8A3A55", "#FFD3E0"),
    // 4 포레스트 그린
    Pal("#D6E4CF", "#7FA06F", "#2F4A33", "#5E8A56", "#2F5236", "#CFE3B8", "#4F7A55", "#1E3A25", "#A9CF9B"),
    // 5 다크 블랙
    Pal("#4A4A4A", "#2A2A2A", "#0F0F0F", "#5A5A5A", "#262626", "#D4AF37", "#3A3A3A", "#111111", "#D4AF37"),
    // 6 크리스마스
    Pal("#EAD9C8", "#A9423B", "#5F1E1C", "#2F7D4F", "#1B4D2E", "#F2D27A", "#B5453A", "#6B1F1B", "#F2D27A"),
    // 7 가을 단풍
    Pal("#F0DDC0", "#C98A4B", "#7A4524", "#C77B3A", "#7A3F1C", "#F0CE8B", "#B06A38", "#5E3015", "#E8C27A")
)

internal class SearchHit(val y: Int, val m: Int, val d: Int, val text: String)

// ───────── 저장소 (기분·테마·잠금) ─────────

internal fun MainActivity.uiPrefs() = getSharedPreferences("dayflow_ui", Context.MODE_PRIVATE)

internal fun MainActivity.moodPrefs() = getSharedPreferences("dayflow_mood", Context.MODE_PRIVATE)

internal fun MainActivity.lockPrefs() = getSharedPreferences("dayflow_lock", Context.MODE_PRIVATE)

// ───────── 테마 ─────────

// 계절에 맞는 테마 (봄=벚꽃, 여름=포레스트, 가을=단풍, 12월=크리스마스, 1~2월=미드나잇)
internal fun seasonThemeIndex(month: Int): Int {
    return when (month) {
        3, 4, 5 -> 3
        6, 7, 8 -> 4
        9, 10, 11 -> 7
        12 -> 6
        else -> 1
    }
}

// 직접 고른 테마
internal fun MainActivity.manualThemeIndex(): Int {
    val i = uiPrefs().getInt("theme", 0)
    return if (i in PALS.indices) i else 0
}

// 0: 직접 선택, 1: 낮·밤 자동, 2: 계절 자동
internal fun MainActivity.themeMode(): Int {
    val m = uiPrefs().getInt("theme_mode", 0)
    return if (m in 0..2) m else 0
}

// 지금 실제로 적용되는 테마 번호
internal fun MainActivity.themeIndex(): Int {
    val mode = themeMode()
    if (mode == 1) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return if (hour in 6..17) manualThemeIndex() else 1
    }
    if (mode == 2) {
        return seasonThemeIndex(Calendar.getInstance().get(Calendar.MONTH) + 1)
    }
    return manualThemeIndex()
}

internal fun MainActivity.themeSummary(): String {
    val idx = themeIndex()
    val name = themeIcons[idx] + " " + themeNames[idx]
    val mode = themeMode()
    return if (mode == 0) name else themeModeNames[mode] + " · " + name
}

internal fun MainActivity.pal(): Pal {
    return PALS[themeIndex()]
}

// 색 견본을 보면서 고르는 테마 선택 창
internal fun MainActivity.pickTheme() {
    val sv = ScrollView(this)
    val col = LinearLayout(this)
    col.orientation = LinearLayout.VERTICAL
    col.setPadding(dp(16), dp(8), dp(16), dp(8))
    sv.addView(col)

    var dlg: AlertDialog? = null
    val curIdx = themeIndex()
    val mode = themeMode()

    val info = label("지금 적용 중: " + themeSummary(), 12.5f, true)
    info.setTextColor(Color.parseColor("#555943"))
    info.setPadding(0, 0, 0, dp(8))
    col.addView(info)

    // 적용 방식: 직접 선택 / 낮·밤 자동 / 계절 자동
    val modeRow = LinearLayout(this)
    modeRow.orientation = LinearLayout.HORIZONTAL
    for (mi in 0..2) {
        val chip = label(themeModeNames[mi], 12f, true)
        chip.gravity = Gravity.CENTER
        chip.setPadding(dp(4), dp(10), dp(4), dp(10))
        if (mode == mi) {
            chip.setTextColor(Color.WHITE)
            chip.background = softGradient(14, "#8E9058", "#5B5E2F", "#D9CB7C")
        } else {
            chip.setTextColor(Color.parseColor("#555943"))
            chip.background = round("#F1EBDD", 14)
        }
        chip.setOnClickListener {
            uiPrefs().edit().putInt("theme_mode", mi).apply()
            dlg?.dismiss()
            applyTheme()
        }
        val clp = LinearLayout.LayoutParams(0, -2, 1f)
        clp.setMargins(dp(3), 0, dp(3), 0)
        modeRow.addView(chip, clp)
    }
    col.addView(modeRow)

    val hint = label(
        "🌓 낮(6~18시)은 고른 테마, 밤에는 미드나잇 블루\n🍂 봄 벚꽃 · 여름 포레스트 · 가을 단풍 · 12월 크리스마스",
        11f,
        false
    )
    hint.setTextColor(Color.parseColor("#827D70"))
    hint.setPadding(dp(4), dp(8), 0, dp(4))
    col.addView(hint)

    // 테마 목록 (색 견본 + 이름)
    for (i in PALS.indices) {
        val p = PALS[i]
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(dp(8), dp(6), dp(10), dp(6))
        if (i == curIdx) {
            row.background = softGradient(14, "#F4ECC4", "#E6DAA2", "#D9CB7C")
        }

        val prev = FrameLayout(this)
        val bg = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor(p.bg1), Color.parseColor(p.bg2), Color.parseColor(p.bg3))
        )
        bg.cornerRadius = dp(10).toFloat()
        bg.setStroke(dp(1), Color.parseColor(p.edge))
        prev.background = bg

        val miniCard = View(this)
        miniCard.background = round("#FCF8E8", 4)
        val mcLp = FrameLayout.LayoutParams(dp(44), dp(16), Gravity.TOP or Gravity.CENTER_HORIZONTAL)
        mcLp.topMargin = dp(6)
        prev.addView(miniCard, mcLp)

        val miniNav = View(this)
        miniNav.background = softGradient(5, p.navTop, p.navBot, p.navEdge)
        val mnLp = FrameLayout.LayoutParams(dp(44), dp(9), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
        mnLp.bottomMargin = dp(5)
        prev.addView(miniNav, mnLp)

        row.addView(prev, LinearLayout.LayoutParams(dp(64), dp(46)))

        val name = label(themeIcons[i] + " " + themeNames[i], 14f, true)
        name.setTextColor(Color.parseColor("#454438"))
        name.setPadding(dp(12), 0, 0, 0)
        row.addView(name, LinearLayout.LayoutParams(0, -2, 1f))

        if (i == curIdx) {
            val mark = label("✓ 사용 중", 11.5f, true)
            mark.setTextColor(Color.parseColor("#7A6A2A"))
            row.addView(mark)
        }

        row.setOnClickListener {
            uiPrefs().edit().putInt("theme", i).putInt("theme_mode", 0).apply()
            dlg?.dismiss()
            applyTheme()
        }
        val rlp = LinearLayout.LayoutParams(-1, -2)
        rlp.topMargin = dp(8)
        col.addView(row, rlp)
    }

    dlg = AlertDialog.Builder(this)
        .setTitle("🎨 테마 선택")
        .setView(sv)
        .setNegativeButton("닫기", null)
        .show()
}

// ───────── 하루 기분 기록 ─────────

internal fun MainActivity.getMood(y: Int, m: Int, d: Int): Int {
    return moodPrefs().getInt("$y-$m-$d", 0)
}

internal fun MainActivity.setMood(y: Int, m: Int, d: Int, v: Int) {
    val e = moodPrefs().edit()
    if (v <= 0) {
        e.remove("$y-$m-$d")
    } else {
        e.putInt("$y-$m-$d", v)
    }
    e.apply()
}

internal fun MainActivity.buildMoodRow(y: Int, m: Int, d: Int): View {
    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    box.setPadding(0, 0, 0, dp(10))

    val curMood = getMood(y, m, d)
    val titleText = if (curMood in 1..5) {
        "🙂 오늘의 기분 · ${moodNames[curMood - 1]}"
    } else {
        "🙂 이 날의 기분은 어때요?"
    }
    val title = label(titleText, 12.5f, true)
    title.setTextColor(Color.parseColor("#555943"))
    title.setPadding(0, 0, 0, dp(6))
    box.addView(title)

    val row = LinearLayout(this)
    row.orientation = LinearLayout.HORIZONTAL
    for (i in 1..5) {
        val tv = label(moodEmojis[i - 1], 22f, false)
        tv.gravity = Gravity.CENTER
        tv.setPadding(0, dp(8), 0, dp(8))
        tv.background = if (curMood == i) {
            softGradient(14, "#EADFA6", "#CDBE78", "#B9A95A")
        } else {
            round("#F1EBDD", 14)
        }
        tv.setOnClickListener {
            setMood(y, m, d, if (getMood(y, m, d) == i) 0 else i)
            show(0)
        }
        val lp = LinearLayout.LayoutParams(0, -2, 1f)
        lp.setMargins(dp(3), 0, dp(3), 0)
        row.addView(tv, lp)
    }
    box.addView(row)
    return box
}

// ───────── 월간 리포트 · 연속 기록 ─────────

internal fun MainActivity.hasRecord(y: Int, m: Int, d: Int): Boolean {
    return Scheduler.loadEvents(this, y, m, d).isNotEmpty() ||
        Scheduler.getMemo(this, y, m, d).isNotBlank() ||
        getMood(y, m, d) > 0
}

internal fun MainActivity.currentStreak(): Int {
    val c = Calendar.getInstance()
    val ty = c.get(Calendar.YEAR)
    val tm = c.get(Calendar.MONTH) + 1
    val td = c.get(Calendar.DAY_OF_MONTH)
    // 오늘 아직 기록이 없으면 어제부터 이어서 셈
    if (!hasRecord(ty, tm, td)) c.add(Calendar.DAY_OF_MONTH, -1)

    var streak = 0
    for (i in 0 until 400) {
        val y = c.get(Calendar.YEAR)
        val m = c.get(Calendar.MONTH) + 1
        val d = c.get(Calendar.DAY_OF_MONTH)
        if (hasRecord(y, m, d)) {
            streak++
            c.add(Calendar.DAY_OF_MONTH, -1)
        } else {
            break
        }
    }
    return streak
}

internal fun MainActivity.statBox(value: String, caption: String): View {
    val b = LinearLayout(this)
    b.orientation = LinearLayout.VERTICAL
    b.gravity = Gravity.CENTER
    b.background = round("#F8F5ED", 14)
    b.setPadding(dp(6), dp(10), dp(6), dp(10))
    val v = serif(value, 20f, true, "#2B2A1C")
    v.gravity = Gravity.CENTER
    b.addView(v)
    val cap = label(caption, 11f, false)
    cap.setTextColor(Color.parseColor("#777365"))
    cap.gravity = Gravity.CENTER
    b.addView(cap)
    return b
}

internal fun MainActivity.reportCard(): View {
    val c = card()
    reportBox = c
    return c
}

internal fun MainActivity.fillReport() {
    val c = reportBox ?: return
    c.removeAllViews()

    val dim = daysInMonthOf(year, month)
    var total = 0
    var done = 0
    var memoDays = 0
    var recordDays = 0
    val moodCount = IntArray(5)

    for (d in 1..dim) {
        val ev = Scheduler.loadEvents(this, year, month, d)
        total += ev.size
        done += ev.count { isDone(it) }
        val hasMemo = Scheduler.getMemo(this, year, month, d).isNotBlank()
        if (hasMemo) memoDays++
        val mood = getMood(year, month, d)
        if (mood in 1..5) moodCount[mood - 1]++
        if (ev.isNotEmpty() || hasMemo || mood > 0) recordDays++
    }
    val rate = if (total == 0) 0 else done * 100 / total

    val h = label("📊 ${month}월 리포트", 15f, true)
    h.setTextColor(Color.parseColor("#555943"))
    h.setPadding(0, 0, 0, dp(8))
    c.addView(h)

    val row = LinearLayout(this)
    row.orientation = LinearLayout.HORIZONTAL
    val rateText = if (total == 0) "-" else "${rate}%"
    val boxes = arrayOf(
        statBox(rateText, "일정 달성률"),
        statBox("$done/$total", "완료한 일정"),
        statBox("${recordDays}일", "기록한 날")
    )
    for (b in boxes) {
        val lp = LinearLayout.LayoutParams(0, -2, 1f)
        lp.setMargins(dp(3), 0, dp(3), 0)
        row.addView(b, lp)
    }
    c.addView(row)

    if (total > 0) {
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.background = round("#E8E2D4", 4)
        val fill = View(this)
        fill.background = round("#8B8D68", 4)
        bar.addView(fill, LinearLayout.LayoutParams(0, dp(8), done.toFloat()))
        bar.addView(View(this), LinearLayout.LayoutParams(0, dp(8), (total - done).toFloat()))
        val blp = LinearLayout.LayoutParams(-1, dp(8))
        blp.topMargin = dp(10)
        c.addView(bar, blp)
    }

    val moodSum = moodCount[0] + moodCount[1] + moodCount[2] + moodCount[3] + moodCount[4]
    val moodLine = StringBuilder()
    if (moodSum > 0) {
        moodLine.append("기분  ")
        for (i in 0..4) {
            if (moodCount[i] > 0) moodLine.append(moodEmojis[i]).append(moodCount[i]).append("  ")
        }
    } else {
        moodLine.append("이 달의 기분을 기록해 보세요 (날짜 → 기분 선택)")
    }
    val moodView = label(moodLine.toString(), 13f, false)
    moodView.setTextColor(Color.parseColor("#454438"))
    moodView.setPadding(0, dp(10), 0, 0)
    c.addView(moodView)

    val streak = currentStreak()
    val streakText = if (streak > 0) "🔥 연속 기록 ${streak}일째" else "✨ 오늘 첫 기록을 남겨 보세요"
    val streakView = label(streakText, 13f, true)
    streakView.setTextColor(Color.parseColor("#9B865B"))
    streakView.setPadding(0, dp(6), 0, 0)
    c.addView(streakView)
    val memoView = label("메모를 쓴 날 ${memoDays}일", 12f, false)
    memoView.setTextColor(Color.parseColor("#827D70"))
    memoView.setPadding(0, dp(2), 0, 0)
    c.addView(memoView)
}

// ───────── 날짜 메모 편집 · 공유 ─────────

internal fun MainActivity.editMemoDialog(y: Int, m: Int, d: Int) {
    val input = EditText(this)
    input.setText(Scheduler.getMemo(this, y, m, d))
    input.minLines = 6
    input.gravity = Gravity.TOP or Gravity.START
    input.hint = "메모를 입력하세요"
    val container = FrameLayout(this)
    container.setPadding(dp(20), dp(8), dp(20), 0)
    container.addView(input, FrameLayout.LayoutParams(-1, -2))

    AlertDialog.Builder(this)
        .setTitle("${m}월 ${d}일 메모")
        .setView(container)
        .setPositiveButton("저장") { _, _ ->
            Scheduler.setMemo(this, y, m, d, input.text.toString().trim())
            WidgetProvider.refresh(this)
            Toast.makeText(this, "저장했어요", Toast.LENGTH_SHORT).show()
            show(0)
        }
        .setNegativeButton("취소", null)
        .show()
}

internal fun MainActivity.shareDay(y: Int, m: Int, d: Int) {
    val sb = StringBuilder()
    sb.append("📅 ${y}년 ${m}월 ${d}일 (${weekdayKo(y, m, d)})\n")
    val holiday = CalData.holidayOf(y, m, d)
    if (holiday != null) sb.append("🎉 $holiday\n")
    val dday = Extra.ddayGet(this, y, m, d)
    if (dday != null) sb.append("📌 D-day: $dday\n")
    val mood = getMood(y, m, d)
    if (mood in 1..5) sb.append("기분: ${moodEmojis[mood - 1]} ${moodNames[mood - 1]}\n")

    val events = Scheduler.loadEvents(this, y, m, d)
    if (events.isNotEmpty()) {
        sb.append("\n[일정]\n")
        for (raw in events) {
            sb.append(if (isDone(raw)) "✓ " else "• ")
            sb.append(eventText(raw))
            sb.append("\n")
        }
    }
    val memo = Scheduler.getMemo(this, y, m, d)
    if (memo.isNotBlank()) {
        sb.append("\n[메모]\n")
        sb.append(memo.trim())
        sb.append("\n")
    }
    sb.append("\n— DAYFLOW")

    val send = Intent(Intent.ACTION_SEND)
    send.type = "text/plain"
    send.putExtra(Intent.EXTRA_TEXT, sb.toString())
    keepNested = true
    try {
        startActivity(Intent.createChooser(send, "이 날 공유하기"))
    } catch (_: Exception) {
        Toast.makeText(this, "공유할 앱을 찾을 수 없어요", Toast.LENGTH_SHORT).show()
    }
}

// ───────── 일정·메모 검색 ─────────

internal fun MainActivity.showSearchDialog() {
    val input = EditText(this)
    input.hint = "검색할 단어 (일정·메모)"
    input.setSingleLine(true)
    val container = FrameLayout(this)
    container.setPadding(dp(20), dp(8), dp(20), 0)
    container.addView(input, FrameLayout.LayoutParams(-1, -2))

    AlertDialog.Builder(this)
        .setTitle("🔍 일정·메모 검색")
        .setView(container)
        .setPositiveButton("검색") { _, _ ->
            val q = input.text.toString().trim()
            if (q.isEmpty()) {
                Toast.makeText(this, "검색어를 입력해 주세요", Toast.LENGTH_SHORT).show()
            } else {
                runSearch(q)
            }
        }
        .setNegativeButton("취소", null)
        .show()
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

    val labels = Array<CharSequence>(hits.size) { i ->
        val h = hits[i]
        "${h.y}.${h.m}.${h.d}(${weekdayKo(h.y, h.m, h.d)})  ${h.text}"
    }
    AlertDialog.Builder(this)
        .setTitle("검색 결과 ${hits.size}건")
        .setItems(labels) { _, which ->
            val h = hits[which]
            openNestedDay(h.y, h.m, h.d, null, null)
        }
        .setNegativeButton("닫기", null)
        .show()
}

// ───────── 앱 잠금 (PIN) ─────────

internal fun MainActivity.lockEnabled(): Boolean {
    return lockPrefs().getString("pin_hash", null) != null
}

internal fun MainActivity.hashPin(pin: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(("dayflow:" + pin).toByteArray(Charsets.UTF_8))
    val sb = StringBuilder()
    for (b in bytes) sb.append(String.format("%02x", b))
    return sb.toString()
}

internal fun MainActivity.checkPin(pin: String): Boolean {
    return lockPrefs().getString("pin_hash", null) == hashPin(pin)
}

internal fun MainActivity.pinEditText(hint: String): EditText {
    val e = EditText(this)
    e.hint = hint
    e.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
    e.filters = arrayOf<InputFilter>(InputFilter.LengthFilter(8))
    e.gravity = Gravity.CENTER
    return e
}

internal fun MainActivity.pinContainer(e: EditText): FrameLayout {
    val c = FrameLayout(this)
    c.setPadding(dp(20), dp(8), dp(20), 0)
    c.addView(e, FrameLayout.LayoutParams(-1, -2))
    return c
}

internal fun MainActivity.askPin(title: String, onOk: (String) -> Unit) {
    val e = pinEditText("숫자 4~8자리")
    AlertDialog.Builder(this)
        .setTitle(title)
        .setView(pinContainer(e))
        .setPositiveButton("확인") { _, _ -> onOk(e.text.toString()) }
        .setNegativeButton("취소", null)
        .show()
}

internal fun MainActivity.toggleLock() {
    if (lockEnabled()) {
        askPin("잠금을 끄려면 현재 PIN 입력") { p ->
            if (checkPin(p)) {
                lockPrefs().edit().remove("pin_hash").apply()
                Toast.makeText(this, "앱 잠금을 껐어요", Toast.LENGTH_SHORT).show()
                show(0)
            } else {
                Toast.makeText(this, "PIN이 맞지 않아요", Toast.LENGTH_SHORT).show()
            }
        }
    } else {
        askPin("새 PIN (숫자 4~8자리)") { p1 ->
            if (p1.length < 4) {
                Toast.makeText(this, "4자리 이상 입력해 주세요", Toast.LENGTH_SHORT).show()
            } else {
                askPin("PIN 한 번 더 입력") { p2 ->
                    if (p1 == p2) {
                        lockPrefs().edit().putString("pin_hash", hashPin(p1)).apply()
                        unlocked = true
                        Toast.makeText(this, "앱 잠금을 켰어요", Toast.LENGTH_SHORT).show()
                        show(0)
                    } else {
                        Toast.makeText(this, "PIN이 서로 달라요", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }
}

internal fun MainActivity.showLockDialog() {
    if (lockDialog?.isShowing == true) return
    outerRoot?.visibility = View.INVISIBLE

    val input = pinEditText("PIN 입력")
    val dlg = AlertDialog.Builder(this)
        .setTitle("🔒 DAYFLOW 잠금")
        .setMessage("PIN을 입력해 주세요")
        .setView(pinContainer(input))
        .setCancelable(false)
        .setPositiveButton("확인", null)
        .create()
    lockDialog = dlg
    dlg.setOnShowListener {
        dlg.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener {
            if (checkPin(input.text.toString())) {
                unlocked = true
                outerRoot?.visibility = View.VISIBLE
                dlg.dismiss()
            } else {
                Toast.makeText(this, "PIN이 맞지 않아요", Toast.LENGTH_SHORT).show()
                input.setText("")
            }
        }
    }
    dlg.show()
}
