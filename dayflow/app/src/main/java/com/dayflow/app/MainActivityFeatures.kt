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
internal val themeNames = arrayOf("골드 올리브", "미드나잇 블루", "로즈 와인")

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
    Pal("#D9D1A2", "#A4A268", "#66683A", "#9A9C60", "#5B5E2F", "#D9CB7C", "#80824C", "#474925", "#BDB05F"),
    Pal("#C9D6E8", "#6F85A8", "#2E3F63", "#7C94BD", "#34466E", "#C9D8F0", "#4E6590", "#222F4D", "#A9BCE0"),
    Pal("#F3D9D6", "#C98F94", "#8A4C58", "#C9868E", "#8A4C58", "#F1C9CC", "#B06A75", "#6E3441", "#E8B7BD")
)

internal class SearchHit(val y: Int, val m: Int, val d: Int, val text: String)

// ───────── 저장소 (기분·테마·잠금) ─────────

internal fun MainActivity.uiPrefs() = getSharedPreferences("dayflow_ui", Context.MODE_PRIVATE)

internal fun MainActivity.moodPrefs() = getSharedPreferences("dayflow_mood", Context.MODE_PRIVATE)

internal fun MainActivity.lockPrefs() = getSharedPreferences("dayflow_lock", Context.MODE_PRIVATE)

// ───────── 테마 ─────────

internal fun MainActivity.themeIndex(): Int {
    val i = uiPrefs().getInt("theme", 0)
    return if (i in PALS.indices) i else 0
}

internal fun MainActivity.pal(): Pal {
    return PALS[themeIndex()]
}

internal fun MainActivity.pickTheme() {
    AlertDialog.Builder(this)
        .setTitle("🎨 테마 선택")
        .setItems(themeNames) { _, which ->
            uiPrefs().edit().putInt("theme", which).apply()
            applyTheme()
        }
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
