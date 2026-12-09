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

class MainActivity : Activity() {

    companion object {
        private const val REQ_PICK_BANNER = 1001
        private const val REQ_VOICE = 1002
        private const val REQ_RINGTONE = 1003
        private const val REQ_NOTIFICATION = 1004
        private const val REQ_RESTORE = 1005
    }

    private var year = 0
    private var month = 0
    private lateinit var monthTitle: TextView
    private lateinit var todayBtn: TextView
    private lateinit var gridBox: LinearLayout
    private lateinit var pages: FrameLayout
    private lateinit var navBox: LinearLayout
    private var ready = false
    private var cur = 0
    private var ringDialog: AlertDialog? = null

    // 날짜 선택 -> 메모/음악/MY -> 세부 메뉴 상태
    private var nestedDay: Triple<Int, Int, Int>? = null
    private var nestedSection: String? = null // null: 날짜, "memo": 메모, "music": 음악, "my": MY
    private var nestedSubAction: String? = null

    // 앱을 나갔다 돌아왔을 때 메뉴 상태를 정리하기 위한 값
    private var leftAt = 0L
    private var keepNested = false
    private var needRestorePrompt = false

    // 새 기능용 상태
    private lateinit var outerRoot: LinearLayout
    private lateinit var reportBox: LinearLayout
    private var lockDialog: AlertDialog? = null
    private var unlocked = false

    private val moodEmojis = arrayOf("😄", "🙂", "😐", "😔", "😢")
    private val moodNames = arrayOf("최고", "좋음", "보통", "별로", "힘듦")
    private val themeNames = arrayOf("골드 올리브", "미드나잇 블루", "로즈 와인")

    private class Pal(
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

    private val pals = arrayOf(
        Pal("#D9D1A2", "#A4A268", "#66683A", "#9A9C60", "#5B5E2F", "#D9CB7C", "#80824C", "#474925", "#BDB05F"),
        Pal("#C9D6E8", "#6F85A8", "#2E3F63", "#7C94BD", "#34466E", "#C9D8F0", "#4E6590", "#222F4D", "#A9BCE0"),
        Pal("#F3D9D6", "#C98F94", "#8A4C58", "#C9868E", "#8A4C58", "#F1C9CC", "#B06A75", "#6E3441", "#E8B7BD")
    )

    private class SearchHit(val y: Int, val m: Int, val d: Int, val text: String)

    private fun dp(v: Int): Int {
        return (v * resources.displayMetrics.density).toInt()
    }

    private fun heavyTypeface(bold: Boolean): Typeface {
        return if (bold) {
            if (Build.VERSION.SDK_INT >= 28) {
                Typeface.create(Typeface.SANS_SERIF, 800, false)
            } else {
                Typeface.create("sans-serif-black", Typeface.BOLD)
            }
        } else {
            if (Build.VERSION.SDK_INT >= 28) {
                Typeface.create(Typeface.SANS_SERIF, 600, false)
            } else {
                Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
        }
    }

    private fun label(s: String, size: Float, bold: Boolean): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.typeface = heavyTypeface(bold)
        return t
    }

    // 목업의 명조(세리프) 글씨체
    private fun serif(s: String, size: Float, bold: Boolean, color: String): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.typeface = Typeface.create(Typeface.SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        t.setTextColor(Color.parseColor(color))
        return t
    }

    private fun cellText(s: String, size: Float, color: String, bold: Boolean): TextView {
        val t = label(s, size, bold)
        t.gravity = Gravity.CENTER
        t.setTextColor(Color.parseColor(color))
        return t
    }

    private fun wrap(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    }

    private fun round(color: String, r: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(Color.parseColor(color))
        g.cornerRadius = dp(r).toFloat()
        return g
    }

    private fun softGradient(radiusDp: Int, top: String, bottom: String, edge: String? = null): GradientDrawable {
        val g = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor(top), Color.parseColor(bottom))
        )
        g.cornerRadius = dp(radiusDp).toFloat()
        if (edge != null) g.setStroke(dp(1), Color.parseColor(edge))
        return g
    }

    // 전체 배경: 위는 연한 금빛, 아래로 갈수록 짙은 올리브
    private fun pageBackground(): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor(pal().bg1),
                Color.parseColor(pal().bg2),
                Color.parseColor(pal().bg3)
            )
        )
    }

    private fun engraved(tint: Int, radiusDp: Int = 14): Drawable {
        val top: String
        val bottom: String
        val edge: String
        when (tint) {
            0 -> { top = "#F1EBDD"; bottom = "#FBF8F0"; edge = "#D8CCB4" }
            1 -> { top = "#EEE7D8"; bottom = "#FAF7EF"; edge = "#D7CBB3" }
            2 -> { top = "#E8E3D5"; bottom = "#F8F5ED"; edge = "#D2C7AE" }
            3 -> { top = "#E9E5D8"; bottom = "#F8F5ED"; edge = "#D5CBB6" }
            else -> { top = "#E7E2D6"; bottom = "#F7F4EC"; edge = "#D4CBB8" }
        }
        val r = dp(radiusDp).toFloat()

        val highlight = GradientDrawable()
        highlight.setColor(Color.WHITE)
        highlight.cornerRadius = r

        val body = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor(top), Color.parseColor(bottom))
        )
        body.cornerRadius = r
        body.setStroke(dp(1), Color.parseColor(edge))

        val innerShadow = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.argb(32, 100, 91, 65), Color.TRANSPARENT)
        )
        innerShadow.cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)

        val layers = LayerDrawable(arrayOf<Drawable>(highlight, body, innerShadow))
        layers.setLayerInset(0, 0, dp(1), 0, 0)
        layers.setLayerInset(1, 0, 0, 0, dp(1))
        layers.setLayerInset(2, dp(1), dp(1), dp(1), 0)
        if (Build.VERSION.SDK_INT >= 23) {
            layers.setLayerHeight(2, dp(7))
            layers.setLayerGravity(2, Gravity.TOP)
        }
        return layers
    }

    // ───────── 저장소 (기분·테마·잠금) ─────────

    private fun uiPrefs() = getSharedPreferences("dayflow_ui", Context.MODE_PRIVATE)

    private fun moodPrefs() = getSharedPreferences("dayflow_mood", Context.MODE_PRIVATE)

    private fun lockPrefs() = getSharedPreferences("dayflow_lock", Context.MODE_PRIVATE)

    // ───────── 테마 ─────────

    private fun themeIndex(): Int {
        val i = uiPrefs().getInt("theme", 0)
        return if (i in pals.indices) i else 0
    }

    private fun pal(): Pal {
        return pals[themeIndex()]
    }

    private fun applyTheme() {
        if (::outerRoot.isInitialized) outerRoot.background = pageBackground()
        if (::navBox.isInitialized) {
            val p = pal()
            navBox.background = softGradient(30, p.navTop, p.navBot, p.navEdge)
        }
        show(cur)
    }

    private fun pickTheme() {
        AlertDialog.Builder(this)
            .setTitle("🎨 테마 선택")
            .setItems(themeNames) { _, which ->
                uiPrefs().edit().putInt("theme", which).apply()
                applyTheme()
            }
            .show()
    }

    // ───────── 하루 기분 기록 ─────────

    private fun getMood(y: Int, m: Int, d: Int): Int {
        return moodPrefs().getInt("$y-$m-$d", 0)
    }

    private fun setMood(y: Int, m: Int, d: Int, v: Int) {
        val e = moodPrefs().edit()
        if (v <= 0) {
            e.remove("$y-$m-$d")
        } else {
            e.putInt("$y-$m-$d", v)
        }
        e.apply()
    }

    private fun buildMoodRow(y: Int, m: Int, d: Int): View {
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

    private fun hasRecord(y: Int, m: Int, d: Int): Boolean {
        return Scheduler.loadEvents(this, y, m, d).isNotEmpty() ||
            Scheduler.getMemo(this, y, m, d).isNotBlank() ||
            getMood(y, m, d) > 0
    }

    private fun currentStreak(): Int {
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

    private fun statBox(value: String, caption: String): View {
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

    private fun reportCard(): View {
        val c = card()
        reportBox = c
        return c
    }

    private fun fillReport() {
        if (!::reportBox.isInitialized) return
        val c = reportBox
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

    private fun editMemoDialog(y: Int, m: Int, d: Int) {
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

    private fun shareDay(y: Int, m: Int, d: Int) {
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

    private fun showSearchDialog() {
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
    private fun runSearch(q: String) {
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

    private fun lockEnabled(): Boolean {
        return lockPrefs().getString("pin_hash", null) != null
    }

    private fun hashPin(pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(("dayflow:" + pin).toByteArray(Charsets.UTF_8))
        val sb = StringBuilder()
        for (b in bytes) sb.append(String.format("%02x", b))
        return sb.toString()
    }

    private fun checkPin(pin: String): Boolean {
        return lockPrefs().getString("pin_hash", null) == hashPin(pin)
    }

    private fun pinEditText(hint: String): EditText {
        val e = EditText(this)
        e.hint = hint
        e.inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        e.filters = arrayOf<InputFilter>(InputFilter.LengthFilter(8))
        e.gravity = Gravity.CENTER
        return e
    }

    private fun pinContainer(e: EditText): FrameLayout {
        val c = FrameLayout(this)
        c.setPadding(dp(20), dp(8), dp(20), 0)
        c.addView(e, FrameLayout.LayoutParams(-1, -2))
        return c
    }

    private fun askPin(title: String, onOk: (String) -> Unit) {
        val e = pinEditText("숫자 4~8자리")
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(pinContainer(e))
            .setPositiveButton("확인") { _, _ -> onOk(e.text.toString()) }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun toggleLock() {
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

    private fun showLockDialog() {
        if (lockDialog?.isShowing == true) return
        if (::outerRoot.isInitialized) outerRoot.visibility = View.INVISIBLE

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
                    if (::outerRoot.isInitialized) outerRoot.visibility = View.VISIBLE
                    dlg.dismiss()
                } else {
                    Toast.makeText(this, "PIN이 맞지 않아요", Toast.LENGTH_SHORT).show()
                    input.setText("")
                }
            }
        }
        dlg.show()
    }

    // 금빛이 테두리를 따라 계속 움직이는 배경
    private fun goldBorder(base: Drawable?, radiusDp: Int, strokeDp: Float, periodMs: Long): Drawable {
        return GoldBorderDrawable(
            base,
            dp(radiusDp).toFloat(),
            strokeDp * resources.displayMetrics.density,
            periodMs
        )
    }

    private fun styleButton(v: TextView, tint: Int, radiusDp: Int = 14) {
        v.background = engraved(tint, radiusDp)
        v.setTextColor(Color.parseColor("#555943"))
        v.setShadowLayer(1f, 0f, 1f, Color.WHITE)
        v.setAllCaps(false)
        v.elevation = 0f
        v.stateListAnimator = null
    }

    private fun lunarText(y: Int, m: Int, d: Int): String {
        if (Build.VERSION.SDK_INT < 24) return "음력 정보 없음"
        return try {
            val greg = GregorianCalendar(y, m - 1, d)
            val cc = ChineseCalendar()
            cc.timeInMillis = greg.timeInMillis
            val lMonth = cc.get(ChineseCalendar.MONTH) + 1
            val lDay = cc.get(ChineseCalendar.DAY_OF_MONTH)
            val isLeap = cc.get(ChineseCalendar.IS_LEAP_MONTH) == 1
            val prefix = if (isLeap) "윤" else ""
            "음력 ${prefix}${lMonth}월 ${lDay}일"
        } catch (_: Exception) {
            "음력 정보 없음"
        }
    }

    private fun resetToday() {
        val n = Calendar.getInstance()
        year = n.get(Calendar.YEAR)
        month = n.get(Calendar.MONTH) + 1
    }

    private fun goToday() {
        resetToday()
        drawMonth()
    }

    private fun daysInMonthOf(y: Int, m: Int): Int {
        val c = Calendar.getInstance()
        c.set(y, m - 1, 1, 12, 0, 0)
        return c.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    // ───────── 일정 도우미 ─────────

    private fun isDone(raw: String): Boolean {
        return raw.startsWith("[완료] ") || raw.endsWith("|done")
    }

    private fun undone(raw: String): String {
        return raw.removePrefix("[완료] ").removeSuffix("|done")
    }

    // "시|분|제목|알림코드" 형태(일정 화면에서 만든 일정)인지 확인
    private fun isTimed(raw: String): Boolean {
        val p = raw.split("|")
        return p.size >= 3 &&
            p[0].trim().toIntOrNull() != null &&
            p[1].trim().toIntOrNull() != null
    }

    private fun markDone(raw: String): String {
        val base = undone(raw)
        return if (isTimed(base)) {
            if (base.split("|").size >= 4) "$base|done" else "$base||done"
        } else {
            "[완료] $base"
        }
    }

    // 09:30  제목 형태로 보기 좋게 바꿈
    private fun eventText(raw: String): String {
        val core = undone(raw)
        if (isTimed(core)) {
            val p = core.split("|")
            return String.format(
                Locale.getDefault(),
                "%02d:%02d  %s",
                p[0].trim().toInt(),
                p[1].trim().toInt(),
                p[2]
            )
        }
        return core
    }

    private fun cancelAlarmsOf(y: Int, m: Int, d: Int, raw: String) {
        val core = undone(raw)
        if (!isTimed(core)) return
        val p = core.split("|")
        val h = p[0].trim().toInt()
        val mi = p[1].trim().toInt()
        if (p.size > 3) {
            for (cd in p[3].split(",")) {
                val off = cd.toIntOrNull() ?: continue
                try {
                    Scheduler.cancel(this, y, m, d, h, mi, off)
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun shiftDay(y: Int, m: Int, d: Int, delta: Int): Triple<Int, Int, Int> {
        val c = Calendar.getInstance()
        c.set(y, m - 1, d, 12, 0, 0)
        c.add(Calendar.DAY_OF_MONTH, delta)
        return Triple(
            c.get(Calendar.YEAR),
            c.get(Calendar.MONTH) + 1,
            c.get(Calendar.DAY_OF_MONTH)
        )
    }

    private fun weekdayKo(y: Int, m: Int, d: Int): String {
        val c = Calendar.getInstance()
        c.set(y, m - 1, d, 12, 0, 0)
        val names = arrayOf("일", "월", "화", "수", "목", "금", "토")
        return names[c.get(Calendar.DAY_OF_WEEK) - 1]
    }

    // 일정 하나를 다른 날짜로 옮김 (알림도 새 날짜로 다시 예약, 미완료로 되돌림)
    private fun moveEvent(y: Int, m: Int, d: Int, index: Int, delta: Int): Boolean {
        val list = Scheduler.loadEvents(this, y, m, d).toMutableList()
        if (index !in list.indices) return false

        val item = list.removeAt(index)
        val base = undone(item)
        val t = shiftDay(y, m, d, delta)
        val target = Scheduler.loadEvents(this, t.first, t.second, t.third).toMutableList()

        if (isTimed(base)) {
            val p = base.split("|")
            val h = p[0].trim().toInt()
            val mi = p[1].trim().toInt()
            if (p.size > 3) {
                for (cd in p[3].split(",")) {
                    val off = cd.toIntOrNull() ?: continue
                    try {
                        Scheduler.cancel(this, y, m, d, h, mi, off)
                        Scheduler.schedule(this, t.first, t.second, t.third, h, mi, off, p[2])
                    } catch (_: Exception) {
                    }
                }
            }
        }
        target.add(base)

        Scheduler.saveEvents(this, y, m, d, list)
        Scheduler.saveEvents(this, t.first, t.second, t.third, target)
        return true
    }

    // 어제 못 끝낸 일정을 오늘로 가져옴
    private fun carryOverYesterday() {
        val now = Calendar.getInstance()
        val y = now.get(Calendar.YEAR)
        val m = now.get(Calendar.MONTH) + 1
        val d = now.get(Calendar.DAY_OF_MONTH)
        val yd = shiftDay(y, m, d, -1)

        val yesterdayList = Scheduler.loadEvents(this, yd.first, yd.second, yd.third)
        val todayList = Scheduler.loadEvents(this, y, m, d).toMutableList()
        val keep = mutableListOf<String>()
        var moved = 0

        for (e in yesterdayList) {
            if (isDone(e)) {
                keep.add(e)
            } else {
                todayList.add(e)
                moved++
            }
        }

        Scheduler.saveEvents(this, yd.first, yd.second, yd.third, keep)
        Scheduler.saveEvents(this, y, m, d, todayList)

        Toast.makeText(this, "${moved}건을 오늘로 가져왔어요", Toast.LENGTH_SHORT).show()
        WidgetProvider.refresh(this)
        show(0)
    }

    private fun showScrollDateDialog(
        title: String,
        initYear: Int,
        initMonth: Int,
        initDay: Int,
        onPicked: (yy: Int, mm: Int, dd: Int) -> Unit
    ) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER
        row.setPadding(dp(12), dp(12), dp(12), dp(4))

        val yearPicker = NumberPicker(this)
        yearPicker.minValue = 1920
        yearPicker.maxValue = 2100
        yearPicker.value = initYear
        yearPicker.wrapSelectorWheel = false

        val monthPicker = NumberPicker(this)
        monthPicker.minValue = 1
        monthPicker.maxValue = 12
        monthPicker.value = initMonth
        monthPicker.wrapSelectorWheel = true

        val dayPicker = NumberPicker(this)
        dayPicker.minValue = 1
        dayPicker.maxValue = daysInMonthOf(initYear, initMonth)
        dayPicker.value = initDay.coerceIn(1, daysInMonthOf(initYear, initMonth))
        dayPicker.wrapSelectorWheel = true

        fun syncDays() {
            val maxD = daysInMonthOf(yearPicker.value, monthPicker.value)
            dayPicker.maxValue = maxD
            if (dayPicker.value > maxD) {
                dayPicker.value = maxD
            }
        }
        yearPicker.setOnValueChangedListener { _, _, _ -> syncDays() }
        monthPicker.setOnValueChangedListener { _, _, _ -> syncDays() }

        val yl = label("년", 15f, true)
        yl.setTextColor(Color.parseColor("#222222"))
        yl.setPadding(dp(2), 0, dp(8), 0)
        val ml = label("월", 15f, true)
        ml.setTextColor(Color.parseColor("#222222"))
        ml.setPadding(dp(2), 0, dp(8), 0)
        val dl = label("일", 15f, true)
        dl.setTextColor(Color.parseColor("#222222"))
        dl.setPadding(dp(2), 0, 0, 0)

        row.addView(yearPicker)
        row.addView(yl)
        row.addView(monthPicker)
        row.addView(ml)
        row.addView(dayPicker)
        row.addView(dl)

        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(row)
            .setPositiveButton("확인") { _, _ ->
                onPicked(yearPicker.value, monthPicker.value, dayPicker.value)
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun pickYearMonth() {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER
        row.setPadding(dp(16), dp(12), dp(16), dp(4))

        val yearPicker = NumberPicker(this)
        yearPicker.minValue = 1970
        yearPicker.maxValue = 2100
        yearPicker.value = year
        yearPicker.wrapSelectorWheel = false

        val monthPicker = NumberPicker(this)
        monthPicker.minValue = 1
        monthPicker.maxValue = 12
        monthPicker.value = month
        monthPicker.wrapSelectorWheel = true

        val yl = label("년", 16f, true)
        yl.setTextColor(Color.parseColor("#222222"))
        yl.setPadding(dp(4), 0, dp(16), 0)
        val ml = label("월", 16f, true)
        ml.setTextColor(Color.parseColor("#222222"))
        ml.setPadding(dp(4), 0, 0, 0)

        row.addView(yearPicker)
        row.addView(yl)
        row.addView(monthPicker)
        row.addView(ml)

        AlertDialog.Builder(this)
            .setTitle("연·월 선택")
            .setView(row)
            .setPositiveButton("이동") { _, _ ->
                year = yearPicker.value
                month = monthPicker.value
                drawMonth()
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun quickAddEventForDay(y: Int, m: Int, d: Int) {
        val input = EditText(this)
        input.hint = "${m}월 ${d}일 할 일 또는 메모 입력"
        val container = FrameLayout(this)
        container.setPadding(dp(20), dp(8), dp(20), 0)
        container.addView(input, FrameLayout.LayoutParams(-1, -2))

        AlertDialog.Builder(this)
            .setTitle("${y}년 ${m}월 ${d}일 빠른 추가")
            .setView(container)
            .setPositiveButton("저장") { _, _ ->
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
            .setNegativeButton("취소", null)
            .show()
    }

    private fun handleEventTap(y: Int, m: Int, d: Int, index: Int, rawText: String) {
        val done = isDone(rawText)
        val toggleLabel = if (done) "미완료로 되돌리기" else "완료 표시하기"
        val items = arrayOf<CharSequence>(toggleLabel, "내일로 미루기", "삭제하기")

        AlertDialog.Builder(this)
            .setTitle(eventText(rawText))
            .setItems(items) { _, which ->
                val list = Scheduler.loadEvents(this, y, m, d).toMutableList()
                if (index in list.indices) {
                    if (which == 0) {
                        list[index] = if (done) undone(rawText) else markDone(rawText)
                        Scheduler.saveEvents(this, y, m, d, list)
                        Toast.makeText(
                            this,
                            if (done) "완료 해제했어요" else "완료 처리했어요",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else if (which == 1) {
                        if (moveEvent(y, m, d, index, 1)) {
                            Toast.makeText(this, "내일로 미뤘어요", Toast.LENGTH_SHORT).show()
                        }
                    } else if (which == 2) {
                        cancelAlarmsOf(y, m, d, list[index])
                        list.removeAt(index)
                        Scheduler.saveEvents(this, y, m, d, list)
                        Toast.makeText(this, "일정을 삭제했어요", Toast.LENGTH_SHORT).show()
                    }
                    WidgetProvider.refresh(this)
                    show(0)
                }
            }
            .setNegativeButton("닫기", null)
            .show()
    }

    @Suppress("DEPRECATION")
    private fun pickedRingtoneUri(data: Intent): Uri? {
        return data.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        keepNested = true

        if (requestCode == REQ_RESTORE) {
            val picked: Uri? = data?.data
            if (resultCode == RESULT_OK && picked != null) {
                val text = DataMirror.readFromUri(this, picked)
                if (text != null && applyRestore(text)) {
                    Toast.makeText(this, "이전 데이터를 복구했어요", Toast.LENGTH_LONG).show()
                    recreate()
                } else {
                    showBackupDiagnosis(picked)
                }
            }
            return
        }
        if (requestCode == REQ_PICK_BANNER && resultCode == RESULT_OK && data != null) {
            val u: Uri? = data.data
            if (u != null && BgImage.save(this, u)) {
                recreate()
            } else {
                Toast.makeText(this, "사진을 불러오지 못했어요", Toast.LENGTH_SHORT).show()
            }
        }
        if (requestCode == REQ_VOICE && resultCode == RESULT_OK && data != null) {
            val r = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            if (r != null && r.isNotEmpty()) {
                val said = r[0]
                Toast.makeText(this, Voice.add(this, said), Toast.LENGTH_LONG).show()
                val alarmMsg = VoiceAlarm.schedule(this, said)
                if (alarmMsg != null) {
                    Toast.makeText(this, alarmMsg, Toast.LENGTH_LONG).show()
                }
                WidgetProvider.refresh(this)
                show(cur)
            }
        }
        if (requestCode == REQ_RINGTONE && resultCode == RESULT_OK && data != null) {
            val u: Uri? = pickedRingtoneUri(data)
            AlarmRinger.setUri(this, u)
            show(cur)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        keepNested = true
        if (requestCode == REQ_NOTIFICATION) {
            return
        }
        LocalMusic.onResult(requestCode, grantResults)
    }

    override fun onResume() {
        super.onResume()

        // 앱 잠금: 처음 열 때, 또는 30초 넘게 나갔다 오면 PIN을 다시 물음
        if (ready && lockEnabled()) {
            val away = leftAt > 0L && System.currentTimeMillis() - leftAt > 30000L
            if (!unlocked || away) {
                unlocked = false
                showLockDialog()
            }
        }

        // 앱을 잠시라도 나갔다 돌아오면 달력 화면으로 (사진·알람음 선택 등에서 돌아올 때는 유지)
        if (!keepNested && nestedDay != null && leftAt > 0L &&
            System.currentTimeMillis() - leftAt > 2000L
        ) {
            nestedDay = null
            nestedSection = null
            nestedSubAction = null
        }
        val comingBack = keepNested
        keepNested = false

        if (AlarmRinger.ringing) showRingingDialog()
        if (ready) {
            if (cur == 0 && (!isEmbeddedActive() || comingBack)) {
                show(0)
            }
            WidgetProvider.refresh(this)
            Weather.refresh(this) {
                runOnUiThread {
                    if (cur == 0 && !isFinishing && !isEmbeddedActive()) show(0)
                }
            }
        }
    }

    private fun showRingingDialog() {
        if (ringDialog?.isShowing == true) return
        ringDialog = AlertDialog.Builder(this)
            .setTitle("⏰ 알람이 울리고 있어요")
            .setCancelable(false)
            .setPositiveButton("끄기") { _, _ -> AlarmRinger.stopAll(this) }
            .setNeutralButton("5분 뒤 다시") { _, _ ->
                AlarmScheduler.snooze(this, "알람", 5)
                AlarmRinger.stopAll(this)
            }
            .show()
    }

    private fun startVoice() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ko-KR")
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "예: 1분 후 약속 알람 울려줘")
        try {
            startActivityForResult(i, REQ_VOICE)
        } catch (_: Exception) {
            Toast.makeText(this, "이 폰에서 음성 인식을 쓸 수 없어요", Toast.LENGTH_SHORT).show()
        }
    }

    private fun pickRingtone() {
        val i = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
        i.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
        i.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "알람음 선택")
        i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
        i.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, AlarmRinger.uri(this))
        startActivityForResult(i, REQ_RINGTONE)
    }

    // ───────── 목업 디자인: 상단 헤더 ─────────

    private fun quoteOfDay(): String {
        val quotes = arrayOf(
            "오늘도, 좋은 하루가 되세요.",
            "작은 하루가 모여 큰 흐름이 돼요.",
            "천천히, 그러나 멈추지 않고.",
            "오늘의 나에게 수고했다고 말해 주세요.",
            "좋은 일은 가까이에 있어요.",
            "한 걸음이면 충분해요.",
            "당신의 하루를 응원해요."
        )
        val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1
        return quotes[dow]
    }

    private fun buildHeader(): View {
        val box = FrameLayout(this)
        val bgd = BgImage.drawable(this)
        if (bgd != null) {
            val iv = ImageView(this)
            iv.scaleType = ImageView.ScaleType.CENTER_CROP
            iv.setImageDrawable(bgd)
            box.addView(iv, FrameLayout.LayoutParams(-1, -1))
        } else {
            DailyBanner.attach(box)
        }

        // 위쪽을 살짝 밝게 해서 진한 제목이 잘 보이게 함
        val scrim = View(this)
        scrim.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#A6FFF6D6"), Color.parseColor("#00FFF6D6"))
        )
        box.addView(scrim, FrameLayout.LayoutParams(-1, dp(170), Gravity.TOP))

        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.gravity = Gravity.CENTER_HORIZONTAL
        col.setPadding(0, dp(34), 0, 0)
        val t1 = serif("DAYFLOW", 40f, true, "#4A4A1E")
        t1.setShadowLayer(12f, 0f, 0f, Color.parseColor("#CCFFF3CF"))
        t1.letterSpacing = 0.05f
        val t2 = serif("Live the Day, Flow the Life", 14f, false, "#3A391B")
        t2.typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        t2.setShadowLayer(8f, 0f, 0f, Color.parseColor("#AAFFF3CF"))
        col.addView(t1)
        col.addView(t2)
        box.addView(col, FrameLayout.LayoutParams(-1, -2))

        val menuBtn = label("☰", 26f, true)
        menuBtn.setTextColor(Color.parseColor("#4A4A1E"))
        menuBtn.setPadding(dp(14), dp(8), dp(14), dp(8))
        menuBtn.setOnClickListener { showMainMenu() }
        val mlp = FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START)
        mlp.topMargin = dp(34)
        box.addView(menuBtn, mlp)

        val gearBtn = label("⚙", 26f, true)
        gearBtn.setTextColor(Color.parseColor("#4A4A1E"))
        gearBtn.setPadding(dp(14), dp(8), dp(14), dp(8))
        gearBtn.setOnClickListener {
            val n = Calendar.getInstance()
            openNestedDay(n.get(Calendar.YEAR), n.get(Calendar.MONTH) + 1, n.get(Calendar.DAY_OF_MONTH), "my", null)
        }
        val glp = FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END)
        glp.topMargin = dp(34)
        box.addView(gearBtn, glp)

        val quote = label("“" + quoteOfDay() + "”", 14f, false)
        quote.setTextColor(Color.parseColor("#F6F0D2"))
        quote.setShadowLayer(2f, 0f, 1f, Color.parseColor("#66000000"))
        quote.gravity = Gravity.CENTER
        quote.setPadding(dp(26), dp(10), dp(26), dp(10))
        quote.background = softGradient(22, pal().dark1, pal().dark2, pal().edge)
        val qlp = FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
        qlp.bottomMargin = dp(22)
        box.addView(quote, qlp)

        return box
    }

    private fun showMainMenu() {
        val items = arrayOf<CharSequence>("오늘로 이동", "🔍 일정·메모 검색", "🎨 테마 바꾸기", "MY 설정")
        AlertDialog.Builder(this)
            .setItems(items) { _, which ->
                val n = Calendar.getInstance()
                val y = n.get(Calendar.YEAR)
                val m = n.get(Calendar.MONTH) + 1
                val d = n.get(Calendar.DAY_OF_MONTH)
                if (which == 0) {
                    resetToday()
                    closeNestedDay()
                } else if (which == 1) {
                    showSearchDialog()
                } else if (which == 2) {
                    pickTheme()
                } else {
                    openNestedDay(y, m, d, "my", null)
                }
            }
            .show()
    }

    // ───────── 목업 디자인: 하단 탭 ─────────

    private fun updateNav() {
        navBox.removeAllViews()

        val active = when {
            nestedDay == null -> 0
            nestedSection == "memo" -> 1
            nestedSection == "music" -> 2
            nestedSection == "my" -> 4
            else -> 0
        }
        val icons = arrayOf("🏠", "📝", "🎵", "📖", "👤")
        val names = arrayOf("홈", "메모", "음악", "다이어리", "MY")

        for (idx in 0..4) {
            val item = LinearLayout(this)
            item.orientation = LinearLayout.VERTICAL
            item.gravity = Gravity.CENTER
            if (idx == active) {
                item.background = softGradient(24, pal().dark1, pal().dark2, pal().edge)
            }
            val ic = label(icons[idx], 19f, false)
            ic.gravity = Gravity.CENTER
            val tx = label(names[idx], 11f, true)
            tx.setTextColor(Color.parseColor("#F3ECC8"))
            tx.gravity = Gravity.CENTER
            tx.setPadding(0, dp(1), 0, 0)
            item.addView(ic)
            item.addView(tx)
            item.setOnClickListener { onNavTap(idx) }

            val lp = LinearLayout.LayoutParams(0, dp(56), 1f)
            lp.setMargins(dp(2), 0, dp(2), 0)
            navBox.addView(item, lp)
        }

        // 메모 입력 화면에서는 키보드와 겹치지 않게 숨김
        navBox.visibility =
            if (nestedDay != null && nestedSubAction == "memo_view") View.GONE else View.VISIBLE
    }

    private fun onNavTap(idx: Int) {
        val n = Calendar.getInstance()
        val y = n.get(Calendar.YEAR)
        val m = n.get(Calendar.MONTH) + 1
        val d = n.get(Calendar.DAY_OF_MONTH)
        if (idx == 0) {
            closeNestedDay()
        } else if (idx == 1) {
            openNestedDay(y, m, d, "memo", null)
        } else if (idx == 2) {
            openNestedDay(y, m, d, "music", null)
        } else if (idx == 3) {
            openDayEditor(y, m, d)
        } else {
            openNestedDay(y, m, d, "my", null)
        }
    }

    @Suppress("DEPRECATION")
    private fun installInsets(outer: View) {
        outer.setOnApplyWindowInsetsListener { _, insets ->
            val lp = navBox.layoutParams as LinearLayout.LayoutParams
            lp.bottomMargin = dp(10) + insets.systemWindowInsetBottom
            navBox.layoutParams = lp
            insets
        }
    }

    // ───────── 카드 ─────────

    private fun card(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = softGradient(22, "#FCF8E8", "#EDE5C6", "#F0E8C4")
        c.elevation = dp(5).toFloat()
        c.setPadding(dp(16), dp(14), dp(16), dp(14))
        return c
    }

    private fun addCard(root: LinearLayout, v: View, bottom: Int) {
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.setMargins(dp(12), 0, dp(12), dp(bottom))
        root.addView(v, lp)
    }

    private fun weatherIcon(text: String): String {
        return when {
            text.contains("눈") -> "❄️"
            text.contains("비") || text.contains("소나기") -> "🌧️"
            text.contains("안개") -> "🌫️"
            text.contains("흐림") -> "☁️"
            text.contains("구름") -> "⛅"
            else -> "☀️"
        }
    }

    // 목업: 해 아이콘 + 큰 기온 + 최고/최저
    private fun weatherCard(): View {
        val c = card()
        c.orientation = LinearLayout.HORIZONTAL
        c.gravity = Gravity.CENTER_VERTICAL

        val info = Weather.getSaved(this)
        val desc = info?.description ?: "날씨 확인 중"
        val temp = (info?.temperature ?: "--°") + "C"
        val cityName = Weather.cityName(this)
        val high = info?.high ?: "--°"
        val low = info?.low ?: "--°"
        val humidity = info?.humidity ?: "--%"
        val wind = info?.wind ?: "--"

        val icon = label(weatherIcon(desc), 44f, false)
        icon.gravity = Gravity.CENTER
        c.addView(icon, LinearLayout.LayoutParams(dp(70), -2))

        val mid = LinearLayout(this)
        mid.orientation = LinearLayout.VERTICAL
        mid.addView(serif(temp, 34f, true, "#2B2A1C"))
        val sub = label("$desc · $cityName", 13f, false)
        sub.setTextColor(Color.parseColor("#3F3E26"))
        mid.addView(sub)
        c.addView(mid, LinearLayout.LayoutParams(-2, -2))

        val divider = View(this)
        divider.setBackgroundColor(Color.parseColor("#C9BF9A"))
        val dlp = LinearLayout.LayoutParams(dp(1), dp(58))
        dlp.setMargins(dp(14), 0, dp(14), 0)
        c.addView(divider, dlp)

        val right = LinearLayout(this)
        right.orientation = LinearLayout.VERTICAL
        val hl = label("최고 $high / 최저 $low", 14f, true)
        hl.setTextColor(Color.parseColor("#2B2A1C"))
        val dust = label("습도 $humidity · 바람 $wind", 12f, false)
        dust.setTextColor(Color.parseColor("#4A4930"))
        dust.setPadding(0, dp(6), 0, 0)
        right.addView(hl)
        right.addView(dust)
        c.addView(right, wrap())

        c.setOnClickListener {
            Toast.makeText(this, "날씨를 새로 불러와요", Toast.LENGTH_SHORT).show()
            Weather.refresh(this) {
                runOnUiThread {
                    if (cur == 0 && !isFinishing && !isEmbeddedActive()) show(0)
                }
            }
        }
        return c
    }

    // 목업: 수정구슬 + 오늘의 운세 + 점수 버튼
    private fun fortuneHeroCard(): View {
        val now = Calendar.getInstance()
        val y = now.get(Calendar.YEAR)
        val m = now.get(Calendar.MONTH) + 1
        val d = now.get(Calendar.DAY_OF_MONTH)

        val c = LinearLayout(this)
        c.orientation = LinearLayout.HORIZONTAL
        c.gravity = Gravity.CENTER_VERTICAL
        c.background = softGradient(22, pal().dark1, pal().dark2, pal().edge)
        c.elevation = dp(4).toFloat()
        c.setPadding(dp(16), dp(14), dp(16), dp(14))

        val ball = label("🔮", 38f, false)
        ball.gravity = Gravity.CENTER
        c.addView(ball, LinearLayout.LayoutParams(dp(60), -2))

        val fortuneText = Fortune.today(y, m, d)

        val mid = LinearLayout(this)
        mid.orientation = LinearLayout.VERTICAL
        val title = label("오늘의 운세", 16f, true)
        title.setTextColor(Color.parseColor("#F6F0D2"))
        val body = label(fortuneText, 12.5f, false)
        body.setTextColor(Color.parseColor("#EDE6C4"))
        body.maxLines = 2
        body.ellipsize = TextUtils.TruncateAt.END
        body.setPadding(0, dp(3), 0, 0)
        mid.addView(title)
        mid.addView(body)
        c.addView(mid, wrap())

        val pill = label(Fortune.score(y, m, d, 0).toString() + "점 ›", 15f, true)
        pill.gravity = Gravity.CENTER
        pill.setTextColor(Color.parseColor("#3B3A1C"))
        pill.setPadding(dp(14), dp(8), dp(14), dp(8))
        pill.background = softGradient(20, "#F0E4B0", "#C9B96F", "#F5EDC0")
        val plp = LinearLayout.LayoutParams(-2, -2)
        plp.leftMargin = dp(8)
        c.addView(pill, plp)

        c.setOnClickListener {
            var msg = fortuneText
            if (Fortune.label.isEmpty()) {
                msg = msg + "\n\n날짜 → MY 메뉴에서 생일을 넣으면 띠·별자리 운세로 바뀌어요"
            }
            AlertDialog.Builder(this)
                .setTitle("🔮 오늘의 운세 (재미용)")
                .setMessage(msg)
                .setPositiveButton("확인", null)
                .show()
        }
        return c
    }

    private fun todayFocusCard(): View {
        val now = Calendar.getInstance()
        val y = now.get(Calendar.YEAR)
        val m = now.get(Calendar.MONTH) + 1
        val d = now.get(Calendar.DAY_OF_MONTH)

        val c = card()
        val h = label("📌 오늘 일정 & D-day", 15f, true)
        h.setTextColor(Color.parseColor("#555943"))
        c.addView(h)

        val ddayText = Extra.ddayNext(this) ?: Extra.ddayGet(this, y, m, d)
        if (ddayText != null) {
            val pinView = label("D-day · $ddayText", 13f, true)
            pinView.setTextColor(Color.parseColor("#9B865B"))
            pinView.setPadding(0, dp(6), 0, dp(2))
            c.addView(pinView)
        }

        // 어제 못 끝낸 일 이어받기
        val yd = shiftDay(y, m, d, -1)
        val undoneYesterday = Scheduler.loadEvents(this, yd.first, yd.second, yd.third)
            .count { !isDone(it) }
        if (undoneYesterday > 0) {
            val carry = label("↩ 어제 못 끝낸 일 ${undoneYesterday}건 · 눌러서 오늘로 가져오기", 12.5f, true)
            carry.setTextColor(Color.parseColor("#B26A00"))
            carry.setPadding(0, dp(8), 0, dp(2))
            carry.setOnClickListener { carryOverYesterday() }
            c.addView(carry)
        }

        val todayEvents = Scheduler.loadEvents(this, y, m, d)
        if (todayEvents.isEmpty()) {
            val emptyView = label("오늘 등록된 일정이 없어요. 눌러서 바로 추가해 보세요.", 13f, false)
            emptyView.setTextColor(Color.parseColor("#827D70"))
            emptyView.setPadding(0, dp(6), 0, 0)
            c.addView(emptyView)
        } else {
            val total = todayEvents.size
            val doneCount = todayEvents.count { isDone(it) }

            val progressText = if (doneCount == total) {
                "🎉 오늘 일정을 모두 끝냈어요! ($doneCount/$total)"
            } else {
                "✅ 진행 $doneCount/$total"
            }
            val progressLabel = label(progressText, 12.5f, true)
            progressLabel.setTextColor(Color.parseColor("#777365"))
            progressLabel.setPadding(0, dp(8), 0, dp(4))
            c.addView(progressLabel)

            val bar = LinearLayout(this)
            bar.orientation = LinearLayout.HORIZONTAL
            bar.background = round("#E8E2D4", 4)
            val fill = View(this)
            fill.background = round("#8B8D68", 4)
            bar.addView(fill, LinearLayout.LayoutParams(0, dp(8), doneCount.toFloat()))
            bar.addView(View(this), LinearLayout.LayoutParams(0, dp(8), (total - doneCount).toFloat()))
            c.addView(bar, LinearLayout.LayoutParams(-1, dp(8)))

            todayEvents.take(3).forEach { ev ->
                val done = isDone(ev)
                val itemView = label(
                    if (done) "✓ ${eventText(ev)}" else "• ${eventText(ev)}",
                    13.5f,
                    !done
                )
                itemView.setTextColor(Color.parseColor(if (done) "#A7A092" else "#454438"))
                itemView.setPadding(0, dp(5), 0, 0)
                c.addView(itemView)
            }
            if (todayEvents.size > 3) {
                val moreView = label("외 ${todayEvents.size - 3}건 더 보기", 12f, false)
                moreView.setTextColor(Color.parseColor("#827D70"))
                moreView.setPadding(0, dp(4), 0, 0)
                c.addView(moreView)
            }
        }

        c.setOnClickListener {
            openNestedDay(y, m, d, null)
        }
        return c
    }

    private fun upcomingCard(): View {
        val now = Calendar.getInstance()
        val y = now.get(Calendar.YEAR)
        val m = now.get(Calendar.MONTH) + 1
        val d = now.get(Calendar.DAY_OF_MONTH)

        val c = card()
        val h = label("🗓 앞으로 7일", 15f, true)
        h.setTextColor(Color.parseColor("#555943"))
        c.addView(h)

        var any = false
        for (i in 1..7) {
            val t = shiftDay(y, m, d, i)
            val ev = Scheduler.loadEvents(this, t.first, t.second, t.third)
                .filter { !isDone(it) }
            if (ev.isEmpty()) continue
            any = true

            val extra = if (ev.size > 1) " 외 ${ev.size - 1}건" else ""
            val line = label(
                "${t.second}/${t.third}(${weekdayKo(t.first, t.second, t.third)})  ${eventText(ev[0])}$extra",
                13.5f,
                false
            )
            line.setTextColor(Color.parseColor("#454438"))
            line.setPadding(0, dp(8), 0, 0)
            line.setOnClickListener {
                openNestedDay(t.first, t.second, t.third, null)
            }
            c.addView(line)
        }

        if (!any) {
            val empty = label("앞으로 7일 동안 예정된 일정이 없어요", 13f, false)
            empty.setTextColor(Color.parseColor("#827D70"))
            empty.setPadding(0, dp(6), 0, 0)
            c.addView(empty)
        }
        return c
    }

    private fun briefCard(): View {
        val c = card()
        val h = label("📋 오늘의 브리핑", 15f, true)
        h.setTextColor(Color.parseColor("#454438"))
        c.addView(h)
        var text = Extra.brief(this)
        val tl = Terms.line()
        if (tl != null) text = text + "\n" + tl
        val b = label(text, 14f, false)
        b.setTextColor(Color.parseColor("#333333"))
        b.setLineSpacing(0f, 1.2f)
        b.setPadding(0, dp(6), 0, 0)
        c.addView(b)
        return c
    }

    private fun openNestedDay(y: Int, m: Int, d: Int, section: String? = null, subAction: String? = null) {
        nestedDay = Triple(y, m, d)
        nestedSection = section
        nestedSubAction = subAction
        show(0)
    }

    private fun closeNestedDay() {
        nestedDay = null
        nestedSection = null
        nestedSubAction = null
        show(0)
    }

    private fun nestedActionButton(title: String, subtitle: String, tint: Int, onClick: () -> Unit): LinearLayout {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.background = engraved(tint, 14)
        box.setPadding(dp(14), dp(12), dp(14), dp(12))
        box.elevation = 0f
        box.stateListAnimator = null

        val t = label(title, 14f, true)
        t.setTextColor(Color.parseColor("#555943"))
        box.addView(t)

        if (subtitle.isNotEmpty()) {
            val s = label(subtitle, 11.5f, false)
            s.setTextColor(Color.parseColor("#777365"))
            s.setPadding(0, dp(3), 0, 0)
            box.addView(s)
        }
        box.setOnClickListener { onClick() }
        return box
    }

    private fun buildNestedFrame(y: Int, m: Int, d: Int): View {
        val sv = ScrollView(this)
        sv.setBackgroundColor(Color.TRANSPARENT)

        val outerCard = LinearLayout(this)
        outerCard.orientation = LinearLayout.VERTICAL
        outerCard.background = softGradient(22, "#FBF8F0", "#F0EBDD", "#D5C9AE")
        outerCard.elevation = dp(6).toFloat()
        outerCard.setPadding(dp(14), dp(14), dp(14), dp(20))

        val olp = FrameLayout.LayoutParams(-1, -2)
        olp.setMargins(dp(10), dp(24), dp(10), dp(24))
        sv.addView(outerCard, olp)

        val topBar = LinearLayout(this)
        topBar.orientation = LinearLayout.HORIZONTAL
        topBar.gravity = Gravity.CENTER_VERTICAL

        val backText = when {
            nestedSubAction != null -> "‹ 메뉴로"
            nestedSection != null -> "‹ ${m}/${d}"
            else -> "‹ 달력"
        }
        val backBtn = label(backText, 13f, true)
        styleButton(backBtn, 0, 12)
        backBtn.setPadding(dp(12), dp(6), dp(12), dp(6))
        backBtn.setOnClickListener {
            if (nestedSubAction != null) {
                nestedSubAction = null
                show(0)
            } else if (nestedSection != null) {
                nestedSection = null
                show(0)
            } else {
                closeNestedDay()
            }
        }
        topBar.addView(backBtn)

        val titleText = when (nestedSection) {
            "memo" -> "${y}년 ${m}월 ${d}일 · 메모"
            "music" -> "${y}년 ${m}월 ${d}일 · 음악"
            "my" -> "${y}년 ${m}월 ${d}일 · MY"
            else -> "${y}년 ${m}월 ${d}일"
        }
        val header = label(titleText, 16f, true)
        header.setTextColor(Color.parseColor("#555943"))
        header.setPadding(dp(10), 0, dp(8), 0)
        topBar.addView(header, wrap())

        val closeBtn = label("✕", 14f, true)
        styleButton(closeBtn, 1, 12)
        closeBtn.setPadding(dp(10), dp(5), dp(10), dp(5))
        closeBtn.setOnClickListener { closeNestedDay() }
        topBar.addView(closeBtn)

        outerCard.addView(topBar)

        val sectionKo: String? = when (nestedSection) {
            "memo" -> "메모"
            "music" -> "음악"
            "my" -> "MY"
            else -> null
        }
        val subKo: String? = when (nestedSubAction) {
            "memo_view" -> "메모장"
            "player" -> "음악 플레이어"
            else -> nestedSubAction
        }
        val pathStr = if (sectionKo == null) {
            "달력 > ${m}/${d}"
        } else if (subKo == null) {
            "달력 > ${m}/${d} > $sectionKo"
        } else {
            "달력 > ${m}/${d} > $sectionKo > $subKo"
        }
        val pathLabel = label(pathStr, 11.5f, false)
        pathLabel.setTextColor(Color.parseColor("#827D70"))
        pathLabel.setPadding(dp(2), dp(8), 0, dp(10))
        outerCard.addView(pathLabel)

        val innerFrame = LinearLayout(this)
        innerFrame.orientation = LinearLayout.VERTICAL
        innerFrame.background = round("#FBF8F0", 18)
        innerFrame.elevation = dp(3).toFloat()
        innerFrame.setPadding(dp(14), dp(14), dp(14), dp(14))
        outerCard.addView(innerFrame, LinearLayout.LayoutParams(-1, -2))

        val section = nestedSection
        if (section == null) {
            buildDayHubContent(innerFrame, y, m, d)
        } else if (section == "memo") {
            buildMemoFrameContent(innerFrame, y, m, d)
        } else if (section == "music") {
            buildMusicFrameContent(innerFrame)
        } else if (section == "my") {
            buildMyFrameContent(innerFrame)
        }

        return sv
    }

    private fun buildDayHubContent(box: LinearLayout, y: Int, m: Int, d: Int) {
        val holiday = CalData.holidayOf(y, m, d)
        val dday = Extra.ddayGet(this, y, m, d)
        val events = Scheduler.loadEvents(this, y, m, d)
        val wText = Weather.detail(this, y, m, d)
        val fScore = Fortune.score(y, m, d, 0)
        val lText = lunarText(y, m, d)

        val meta = StringBuilder()
        meta.append("🌙 $lText")
        meta.append("\n${weatherIcon(wText)} $wText · 운세 ${fScore}점")
        if (holiday != null) meta.append("\n🎉 공휴일: $holiday")
        if (dday != null) meta.append("\n📌 D-day: $dday")

        val metaView = label(meta.toString(), 13.5f, false)
        metaView.setTextColor(Color.parseColor("#454438"))
        metaView.setLineSpacing(0f, 1.25f)
        metaView.setPadding(0, 0, 0, dp(10))
        box.addView(metaView)

        // 하루 기분 기록
        box.addView(buildMoodRow(y, m, d))

        // 일정
        val evTitleText = if (events.isEmpty()) {
            "🗓 등록된 일정이 없어요"
        } else {
            "🗓 일정 ${events.size}건 (탭해서 완료/미루기/삭제)"
        }
        val evTitle = label(evTitleText, 12.5f, true)
        evTitle.setTextColor(Color.parseColor("#555943"))
        evTitle.setPadding(0, 0, 0, dp(6))
        box.addView(evTitle)

        if (events.isNotEmpty()) {
            val evListBox = LinearLayout(this)
            evListBox.orientation = LinearLayout.VERTICAL
            evListBox.background = round("#F8F5ED", 12)
            evListBox.setPadding(dp(10), dp(8), dp(10), dp(8))

            events.forEachIndexed { idx, raw ->
                val done = isDone(raw)
                val rowTv = label(
                    if (done) "✓ ${eventText(raw)}" else "• ${eventText(raw)}",
                    13f,
                    !done
                )
                rowTv.setTextColor(Color.parseColor(if (done) "#A7A092" else "#454438"))
                rowTv.setPadding(dp(4), dp(6), dp(4), dp(6))
                rowTv.setOnClickListener {
                    handleEventTap(y, m, d, idx, raw)
                }
                evListBox.addView(rowTv, LinearLayout.LayoutParams(-1, -2))
            }
            val evBoxLp = LinearLayout.LayoutParams(-1, -2)
            evBoxLp.bottomMargin = dp(10)
            box.addView(evListBox, evBoxLp)
        }

        val quickAddBtn = nestedActionButton(
            "＋ 이 날짜에 바로 추가",
            "메모·일정을 한 줄로 빠르게 기록",
            3
        ) {
            quickAddEventForDay(y, m, d)
        }
        box.addView(quickAddBtn, LinearLayout.LayoutParams(-1, -2))

        // 메모 미리보기 (탭하면 바로 편집)
        val memo = Scheduler.getMemo(this, y, m, d)
        val memoTitle = label("📝 이 날의 메모", 12.5f, true)
        memoTitle.setTextColor(Color.parseColor("#555943"))
        memoTitle.setPadding(0, dp(14), 0, dp(6))
        box.addView(memoTitle)

        val memoBox = LinearLayout(this)
        memoBox.orientation = LinearLayout.VERTICAL
        memoBox.background = round("#F8F5ED", 12)
        memoBox.setPadding(dp(12), dp(10), dp(12), dp(10))
        val memoText = label(
            if (memo.isBlank()) "작성된 메모가 없어요. 눌러서 바로 써 보세요." else memo.trim(),
            13f,
            false
        )
        memoText.setTextColor(Color.parseColor(if (memo.isBlank()) "#A7A092" else "#454438"))
        memoText.setLineSpacing(0f, 1.2f)
        memoText.maxLines = 6
        memoText.ellipsize = TextUtils.TruncateAt.END
        memoBox.addView(memoText)
        memoBox.setOnClickListener { editMemoDialog(y, m, d) }
        box.addView(memoBox, LinearLayout.LayoutParams(-1, -2))

        // 공유 · 상세
        val shareBtn = nestedActionButton(
            "📤 이 날 공유하기",
            "일정·메모·기분을 문자나 메신저로 보내기",
            1
        ) {
            shareDay(y, m, d)
        }
        val slp = LinearLayout.LayoutParams(-1, -2)
        slp.topMargin = dp(14)
        box.addView(shareBtn, slp)

        val detailBtn = nestedActionButton(
            "📋 날짜 상세 화면",
            "알림 시간 설정 등 자세한 일정 관리",
            2
        ) {
            openDayEditor(y, m, d)
        }
        val dlp = LinearLayout.LayoutParams(-1, -2)
        dlp.topMargin = dp(10)
        box.addView(detailBtn, dlp)
    }

    private fun buildMemoFrameContent(box: LinearLayout, y: Int, m: Int, d: Int) {
        val isSubActive = nestedSubAction == "memo_view"

        if (!isSubActive) {
            val h = label("메모 메뉴", 14f, true)
            h.setTextColor(Color.parseColor("#555943"))
            h.setPadding(0, 0, 0, dp(10))
            box.addView(h)

            val b2 = nestedActionButton("📝 메모장", "메모 작성 및 목록 보기", 1) {
                nestedSubAction = "memo_view"
                show(0)
            }
            box.addView(b2, LinearLayout.LayoutParams(-1, -2))

            val b1 = nestedActionButton("📌 이 날짜 상세 보기 (DayActivity)", "${y}년 ${m}월 ${d}일 일정과 기록 열기", 0) {
                val i = Intent(this, DayActivity::class.java)
                i.putExtra("y", y)
                i.putExtra("m", m)
                i.putExtra("d", d)
                keepNested = true
                startActivity(i)
            }
            val lp1 = LinearLayout.LayoutParams(-1, -2)
            lp1.topMargin = dp(8)
            box.addView(b1, lp1)

            val b4 = nestedActionButton("🎤 말로 일정/메모 추가", "음성으로 일정 및 알람 등록", 3) {
                startVoice()
            }
            val lp4 = LinearLayout.LayoutParams(-1, -2)
            lp4.topMargin = dp(8)
            box.addView(b4, lp4)
        } else {
            val switchBar = LinearLayout(this)
            switchBar.orientation = LinearLayout.HORIZONTAL
            switchBar.gravity = Gravity.CENTER_VERTICAL
            switchBar.setPadding(0, 0, 0, dp(8))

            val infoTv = label("📝 메모장", 14f, true)
            infoTv.setTextColor(Color.parseColor("#555943"))
            switchBar.addView(infoTv, wrap())

            val toggleBtn = label("메모 메뉴", 12f, true)
            styleButton(toggleBtn, 1, 12)
            toggleBtn.setPadding(dp(10), dp(5), dp(10), dp(5))
            toggleBtn.setOnClickListener {
                nestedSubAction = null
                show(0)
            }
            switchBar.addView(toggleBtn)
            box.addView(switchBar)

            val subContainer = LinearLayout(this)
            subContainer.orientation = LinearLayout.VERTICAL
            subContainer.setPadding(0, dp(6), 0, dp(8))
            val memoView = MemoView.build(this)
            memoView.minimumHeight = dp(480)
            subContainer.addView(memoView, LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT))
            box.addView(subContainer)
        }
    }

    private fun buildMusicFrameContent(box: LinearLayout) {
        val h = label("음악 메뉴", 14f, true)
        h.setTextColor(Color.parseColor("#555943"))
        h.setPadding(0, 0, 0, dp(10))
        box.addView(h)

        val b1 = nestedActionButton("🎵 음악 플레이어", "재생 목록 및 음악 제어", 1) {
            nestedSubAction = if (nestedSubAction == "player") null else "player"
            show(0)
        }
        box.addView(b1, LinearLayout.LayoutParams(-1, -2))

        if (nestedSubAction == "player") {
            val subContainer = LinearLayout(this)
            subContainer.orientation = LinearLayout.VERTICAL
            subContainer.setPadding(0, dp(14), 0, 0)
            val musicView = MusicView.build(this)
            musicView.minimumHeight = dp(380)
            subContainer.addView(musicView, LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT))
            box.addView(subContainer)
        }
    }

    private fun buildMyFrameContent(box: LinearLayout) {
        val h = label("MY 메뉴", 14f, true)
        h.setTextColor(Color.parseColor("#555943"))
        h.setPadding(0, 0, 0, dp(10))
        box.addView(h)

        val menus = arrayOf(
            Pair("🔔 알림 · 알람음 · 진동", "alarm"),
            Pair("🎂 생일 · 날씨 지역", "info"),
            Pair("📌 D-day 관리", "dday"),
            Pair("💾 백업 · 홈 배너", "data"),
            Pair("🎨 테마 · 🔒 잠금", "style")
        )

        menus.forEachIndexed { idx, pair ->
            val title = pair.first
            val key = pair.second
            val sub = if (nestedSubAction == key) "접기" else "세부 메뉴 펼치기"
            val btn = nestedActionButton(title, sub, idx % 4) {
                nestedSubAction = if (nestedSubAction == key) null else key
                show(0)
            }
            val lp = LinearLayout.LayoutParams(-1, -2)
            if (idx > 0) lp.topMargin = dp(8)
            box.addView(btn, lp)

            if (nestedSubAction == key) {
                val panel = LinearLayout(this)
                panel.orientation = LinearLayout.VERTICAL
                panel.background = round("#F8F5ED", 14)
                panel.setPadding(dp(12), dp(10), dp(12), dp(10))
                val plp = LinearLayout.LayoutParams(-1, -2)
                plp.topMargin = dp(6)
                panel.layoutParams = plp

                if (key == "alarm") {
                    addPanelItem(panel, "🔔 알람음 선택 (${AlarmRinger.name(this)})") { pickRingtone() }
                    val vibText = if (AlarmRinger.vibrate(this)) "켜짐" else "꺼짐"
                    addPanelItem(panel, "📳 진동: $vibText") {
                        AlarmRinger.setVibrate(this, !AlarmRinger.vibrate(this))
                        show(0)
                    }
                    addPanelItem(panel, "⏰ 10초 뒤 알람 테스트") {
                        AlarmScheduler.set(this, 1, System.currentTimeMillis() + 10_000L, "알람 테스트")
                        Toast.makeText(this, "10초 뒤에 알람이 울려요", Toast.LENGTH_SHORT).show()
                    }
                    addPanelItem(panel, "🔕 울리는 알람 끄기") {
                        AlarmRinger.stopAll(this)
                        Toast.makeText(this, "알람을 껐어요", Toast.LENGTH_SHORT).show()
                    }
                } else if (key == "info") {
                    val hasBirth = Fortune.label.isNotEmpty()
                    val birthText = if (hasBirth) Fortune.label else "미등록"
                    addPanelItem(panel, "🎂 생일 설정 ($birthText)") { pickBirth() }
                    if (hasBirth) {
                        addPanelItem(panel, "✕ 생일 지우기") {
                            Fortune.clearBirth(this)
                            WidgetProvider.refresh(this)
                            show(0)
                        }
                    }
                    addPanelItem(panel, "📍 날씨 지역 (${Weather.names[Weather.city(this)]})") {
                        AlertDialog.Builder(this)
                            .setTitle("날씨 지역 선택")
                            .setItems(Weather.names) { _, which ->
                                Weather.setCity(this, which)
                                Weather.refresh(this) {
                                    runOnUiThread {
                                        if (cur == 0 && !isFinishing && !isEmbeddedActive()) show(0)
                                    }
                                }
                                show(0)
                            }
                            .show()
                    }
                } else if (key == "dday") {
                    val nx = Extra.ddayNext(this)
                    val nxText = nx ?: "없음"
                    addPanelItem(panel, "📌 D-day 등록 ($nxText)") { addDday() }
                    addPanelItem(panel, "🗑 D-day 모두 지우기") { clearAllDdays() }
                } else if (key == "style") {
                    addPanelItem(panel, "🎨 테마: ${themeNames[themeIndex()]}") { pickTheme() }
                    val lockText = if (lockEnabled()) "켜짐" else "꺼짐"
                    addPanelItem(panel, "🔒 앱 잠금(PIN): $lockText") { toggleLock() }
                } else if (key == "data") {
                    addPanelItem(panel, "💾 백업 내보내기") {
                        if (!DataMirror.isReady(this)) {
                            Toast.makeText(this, "먼저 이전 데이터 복구 여부를 정해 주세요", Toast.LENGTH_LONG).show()
                        } else if (DataMirror.save(this)) {
                            Toast.makeText(this, "문서/DAYFLOW 폴더에 백업했어요", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(this, "백업하지 못했어요", Toast.LENGTH_SHORT).show()
                        }
                    }
                    addPanelItem(panel, "📥 백업 파일 골라서 불러오기") {
                        pickBackupFile()
                    }
                    addPanelItem(panel, "🖼 홈 배너 사진 선택") {
                        val i = Intent(Intent.ACTION_GET_CONTENT)
                        i.type = "image/*"
                        startActivityForResult(i, REQ_PICK_BANNER)
                    }
                    addPanelItem(panel, "↺ 배너 기본값 (매일 랜덤)") {
                        BgImage.clear(this)
                        show(0)
                    }
                }
                box.addView(panel)
            }
        }
    }

    private fun addPanelItem(parent: LinearLayout, text: String, onClick: () -> Unit) {
        val tv = label(text, 13f, true)
        tv.setTextColor(Color.parseColor("#454438"))
        tv.setPadding(dp(6), dp(9), dp(6), dp(9))
        tv.setOnClickListener { onClick() }
        parent.addView(tv, LinearLayout.LayoutParams(-1, -2))
    }

    // MemoView 등 다른 곳에서 화면을 열어도 메뉴 상태를 유지하기 위해
    override fun startActivity(intent: Intent?, options: Bundle?) {
        keepNested = true
        super.startActivity(intent, options)
    }

    // 메모장 맨 위에 바로 글을 쓰는 입력칸
    private fun buildMemoEditor(y: Int, m: Int, d: Int): View {
        val c = card()
        c.setPadding(dp(14), dp(12), dp(14), dp(12))

        val titleRow = LinearLayout(this)
        titleRow.orientation = LinearLayout.HORIZONTAL
        titleRow.gravity = Gravity.CENTER_VERTICAL

        val dateLabel = label("✏️ ${y}년 ${m}월 ${d}일 메모", 14f, true)
        dateLabel.setTextColor(Color.parseColor("#555943"))
        titleRow.addView(dateLabel, wrap())

        val dateBtn = label("날짜 변경", 12f, true)
        styleButton(dateBtn, 1, 12)
        dateBtn.setPadding(dp(10), dp(5), dp(10), dp(5))
        dateBtn.setOnClickListener {
            showScrollDateDialog("메모 날짜 선택", y, m, d) { yy, mm, dd ->
                nestedDay = Triple(yy, mm, dd)
                show(0)
            }
        }
        titleRow.addView(dateBtn)
        c.addView(titleRow)

        val existing = Scheduler.getMemo(this, y, m, d)
        if (existing.isNotBlank()) {
            val note = label("이 날짜에 이미 메모가 있어요. 저장하면 아래에 이어서 붙어요.", 11.5f, false)
            note.setTextColor(Color.parseColor("#8895A7"))
            note.setPadding(0, dp(4), 0, 0)
            c.addView(note)
        }

        val input = EditText(this)
        input.hint = "여기에 바로 적어 보세요"
        input.minLines = 5
        input.gravity = Gravity.TOP or Gravity.START
        input.textSize = 15f
        input.setTextColor(Color.parseColor("#222222"))
        input.setHintTextColor(Color.parseColor("#A7A092"))
        input.background = round("#F8F5ED", 12)
        input.setPadding(dp(12), dp(10), dp(12), dp(10))
        val ilp = LinearLayout.LayoutParams(-1, -2)
        ilp.topMargin = dp(8)
        c.addView(input, ilp)

        val save = label("저장", 14f, true)
        save.gravity = Gravity.CENTER
        styleButton(save, 0, 12)
        save.setPadding(0, dp(10), 0, dp(10))
        save.setOnClickListener {
            val text = input.text.toString().trim()
            if (text.isEmpty()) {
                Toast.makeText(this, "내용을 입력해 주세요", Toast.LENGTH_SHORT).show()
            } else {
                val old = Scheduler.getMemo(this, y, m, d)
                val merged = if (old.isBlank()) text else old.trimEnd() + "\n" + text
                Scheduler.setMemo(this, y, m, d, merged)
                Toast.makeText(this, "저장했어요", Toast.LENGTH_SHORT).show()
                WidgetProvider.refresh(this)
                show(0)
            }
        }
        val slp = LinearLayout.LayoutParams(-1, -2)
        slp.topMargin = dp(8)
        c.addView(save, slp)

        return c
    }

    // 날짜 상세 화면(DayActivity) 열기 (하단 '다이어리' 탭에서도 사용)
    private fun openDayEditor(y: Int, m: Int, d: Int) {
        val i = Intent(this, DayActivity::class.java)
        i.putExtra("y", y)
        i.putExtra("m", m)
        i.putExtra("d", d)
        keepNested = true
        startActivity(i)
    }

    // ───────── 재설치 후 데이터 복구 ─────────

    private fun applyRestore(text: String): Boolean {
        val n = DataMirror.restore(this, text)
        if (n < 0) return false
        DataMirror.markReady(this)
        Fortune.load(this)
        rescheduleAlarmsAfterRestore()
        return true
    }

    // 처음 실행할 때 이전 백업이 있으면 자동으로 복구, 못 읽으면 안내창을 띄움
    private fun autoRestoreIfNeeded() {
        if (DataMirror.isReady(this)) return

        val text = DataMirror.readLatest(this)
        if (text != null && applyRestore(text)) {
            Toast.makeText(this, "이전 데이터를 자동으로 복구했어요", Toast.LENGTH_LONG).show()
            return
        }

        if (DataMirror.backupFolderExists()) {
            needRestorePrompt = true
        } else {
            DataMirror.markReady(this)
        }
    }

    private fun promptRestore() {
        AlertDialog.Builder(this)
            .setTitle("이전 데이터 복구")
            .setMessage(
                "이전에 쓰던 일정·메모·D-day 백업 파일이 휴대폰에 남아 있어요.\n\n" +
                    "재설치 직후에는 안드로이드 보안 때문에 파일을 한 번 직접 골라야 복구돼요."
            )
            .setPositiveButton("파일 선택해서 복구") { _, _ -> pickBackupFile() }
            .setNeutralButton("나중에", null)
            .setNegativeButton("새로 시작") { _, _ ->
                AlertDialog.Builder(this)
                    .setMessage("이전 백업이 새 데이터로 덮어써져요. 정말 새로 시작할까요?")
                    .setPositiveButton("새로 시작") { _, _ -> DataMirror.markReady(this) }
                    .setNegativeButton("취소", null)
                    .show()
            }
            .show()
    }

    private fun pickBackupFile() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT)
        i.addCategory(Intent.CATEGORY_OPENABLE)
        i.type = "*/*"
        i.putExtra(
            Intent.EXTRA_MIME_TYPES,
            arrayOf("application/json", "text/plain", "application/octet-stream")
        )
        if (Build.VERSION.SDK_INT >= 26) {
            i.putExtra(
                "android.provider.extra.INITIAL_URI",
                Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADocuments%2FDAYFLOW")
            )
        }
        try {
            startActivityForResult(i, REQ_RESTORE)
        } catch (_: Exception) {
            Toast.makeText(this, "파일 선택 화면을 열 수 없어요", Toast.LENGTH_SHORT).show()
        }
    }

    // 재설치하면 예약된 알림이 사라지므로, 복구한 일정의 알림을 다시 예약
    private fun rescheduleAlarmsAfterRestore() {
        try {
            val now = System.currentTimeMillis()
            for (i in 0..400) {
                val day = Calendar.getInstance()
                day.add(Calendar.DAY_OF_MONTH, i)
                val y = day.get(Calendar.YEAR)
                val m = day.get(Calendar.MONTH) + 1
                val d = day.get(Calendar.DAY_OF_MONTH)

                for (raw in Scheduler.loadEvents(this, y, m, d)) {
                    if (isDone(raw)) continue
                    val core = undone(raw)
                    if (!isTimed(core)) continue
                    val p = core.split("|")
                    if (p.size <= 3) continue

                    val h = p[0].trim().toInt()
                    val mi = p[1].trim().toInt()
                    for (cd in p[3].split(",")) {
                        val off = cd.toIntOrNull() ?: continue
                        val t = Calendar.getInstance()
                        t.set(y, m - 1, d, h, mi, 0)
                        t.add(Calendar.DAY_OF_MONTH, -off)
                        if (t.timeInMillis > now) {
                            try {
                                Scheduler.schedule(this, y, m, d, h, mi, off, p[2])
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    // 고른 파일이 새 앱 형식이 아닐 때, 파일 앞부분을 화면에 보여줌 (캡처해서 보내면 형식을 알 수 있음)
    private fun showBackupDiagnosis(uri: Uri) {
        var info = "파일을 읽지 못했어요."
        try {
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) {
                val isZip = bytes.size >= 2 && bytes[0].toInt() == 0x50 && bytes[1].toInt() == 0x4B
                info = if (isZip) {
                    "압축(ZIP) 파일이에요.\n크기: ${bytes.size}바이트"
                } else {
                    "크기: ${bytes.size}바이트\n\n" + String(bytes, Charsets.UTF_8).take(600)
                }
            }
        } catch (_: Exception) {
        }

        val name = uri.lastPathSegment ?: "알 수 없음"
        val tv = TextView(this)
        tv.text = "파일 이름: $name\n\n$info"
        tv.textSize = 12f
        tv.setTextIsSelectable(true)
        tv.setPadding(dp(18), dp(12), dp(18), dp(12))
        val sv = ScrollView(this)
        sv.addView(tv)

        AlertDialog.Builder(this)
            .setTitle("새 앱 형식이 아니에요")
            .setView(sv)
            .setPositiveButton("확인", null)
            .show()
    }

    // 메모장·음악 플레이어가 열려 있는 동안은 화면을 다시 그리지 않음 (입력 중 글자 보호)
    private fun isEmbeddedActive(): Boolean {
        return nestedDay != null &&
            (nestedSubAction == "memo_view" || nestedSubAction == "player")
    }

    override fun onStop() {
        super.onStop()
        leftAt = System.currentTimeMillis()
        // 앱을 나갈 때마다 데이터를 문서/DAYFLOW 폴더에 복사해 둠
        try {
            DataMirror.saveIfReady(this)
        } catch (_: Throwable) {
        }
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        if (nestedSubAction != null) {
            nestedSubAction = null
            show(0)
        } else if (nestedSection != null) {
            nestedSection = null
            show(0)
        } else if (nestedDay != null) {
            closeNestedDay()
        } else {
            super.onBackPressed()
        }
    }

    // 메모장·플레이어를 스크롤 안에 넣지 않고 화면 전체로 보여줌
    private fun buildEmbeddedScreen(
        title: String,
        backLabel: String,
        extra: View?,
        content: () -> View
    ): View {
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(0, dp(24), 0, 0)

        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.setPadding(dp(12), dp(4), dp(12), dp(8))

        val back = label(backLabel, 13f, true)
        styleButton(back, 0, 12)
        back.setPadding(dp(12), dp(6), dp(12), dp(6))
        back.setOnClickListener {
            nestedSubAction = null
            show(0)
        }
        bar.addView(back)

        val titleView = label(title, 16f, true)
        titleView.setTextColor(Color.parseColor("#F6F0D2"))
        titleView.setPadding(dp(10), 0, dp(8), 0)
        bar.addView(titleView, wrap())

        val close = label("✕", 14f, true)
        styleButton(close, 1, 12)
        close.setPadding(dp(10), dp(5), dp(10), dp(5))
        close.setOnClickListener { closeNestedDay() }
        bar.addView(close)

        col.addView(bar, LinearLayout.LayoutParams(-1, -2))

        if (extra != null) {
            val elp = LinearLayout.LayoutParams(-1, -2)
            elp.setMargins(dp(12), 0, dp(12), dp(8))
            col.addView(extra, elp)
        }

        val holder = FrameLayout(this)
        holder.addView(content(), FrameLayout.LayoutParams(-1, -1))
        col.addView(holder, LinearLayout.LayoutParams(-1, 0, 1f))
        return col
    }

    private fun circleButton(text: String): TextView {
        val t = label(text, 22f, true)
        t.gravity = Gravity.CENTER
        t.setTextColor(Color.parseColor("#F6F0D2"))
        t.background = goldBorder(softGradient(18, pal().dark1, pal().dark2, null), 18, 2f, 3600L)
        return t
    }

    private fun buildHome(): View {
        val currentNested = nestedDay
        if (currentNested != null) {
            if (nestedSection == "memo" && nestedSubAction == "memo_view") {
                val editor = buildMemoEditor(
                    currentNested.first,
                    currentNested.second,
                    currentNested.third
                )
                return buildEmbeddedScreen("📝 메모장", "‹ 메모 메뉴", editor) { MemoView.build(this) }
            }
            if (nestedSection == "music" && nestedSubAction == "player") {
                return buildEmbeddedScreen("🎵 음악 플레이어", "‹ 음악 메뉴", null) { MusicView.build(this) }
            }
            return buildNestedFrame(currentNested.first, currentNested.second, currentNested.third)
        }

        val sv = ScrollView(this)
        sv.setBackgroundColor(Color.TRANSPARENT)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(0, 0, 0, dp(16))
        sv.addView(root)

        root.addView(buildHeader(), LinearLayout.LayoutParams(-1, dp(250)))

        // 달력 카드 (유리 느낌의 크림색)
        val cal = LinearLayout(this)
        cal.orientation = LinearLayout.VERTICAL
        cal.background = goldBorder(softGradient(28, "#FCF8E8", "#E9E0BE", null), 28, 2.5f, 6000L)
        cal.elevation = dp(6).toFloat()
        cal.setPadding(dp(6), dp(4), dp(6), dp(12))

        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.setPadding(dp(6), dp(10), dp(6), dp(10))

        val prev = circleButton("‹")
        head.addView(prev, LinearLayout.LayoutParams(dp(36), dp(36)))

        monthTitle = serif("", 23f, true, "#2B2A1C")
        monthTitle.gravity = Gravity.CENTER
        monthTitle.setOnClickListener { pickYearMonth() }
        head.addView(monthTitle, wrap())

        todayBtn = label("오늘", 12f, true)
        todayBtn.gravity = Gravity.CENTER
        styleButton(todayBtn, 0, 12)
        todayBtn.background = goldBorder(engraved(0, 12), 12, 1.8f, 3200L)
        todayBtn.setPadding(dp(10), dp(5), dp(10), dp(5))
        todayBtn.setOnClickListener { goToday() }
        val tlp = LinearLayout.LayoutParams(-2, -2)
        tlp.setMargins(0, 0, dp(8), 0)
        head.addView(todayBtn, tlp)

        val next = circleButton("›")
        head.addView(next, LinearLayout.LayoutParams(dp(36), dp(36)))
        cal.addView(head)

        val week = LinearLayout(this)
        week.orientation = LinearLayout.HORIZONTAL
        week.setBackgroundColor(Color.parseColor("#EFE6C6"))
        val dayNames = arrayOf("일", "월", "화", "수", "목", "금", "토")
        for (i in 0..6) {
            var color = "#3A3920"
            if (i == 0) color = "#C62828"
            if (i == 6) color = "#2E6B2E"
            val w = serif(dayNames[i], 15f, true, color)
            w.gravity = Gravity.CENTER
            w.setPadding(0, dp(9), 0, dp(9))
            week.addView(w, wrap())
        }
        cal.addView(week)

        gridBox = LinearLayout(this)
        gridBox.orientation = LinearLayout.VERTICAL
        cal.addView(gridBox)

        prev.setOnClickListener {
            month -= 1
            if (month < 1) {
                month = 12
                year -= 1
            }
            drawMonth()
        }
        next.setOnClickListener {
            month += 1
            if (month > 12) {
                month = 1
                year += 1
            }
            drawMonth()
        }

        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.setMargins(dp(12), dp(-6), dp(12), dp(12))
        root.addView(cal, lp)

        addCard(root, weatherCard(), 12)
        addCard(root, fortuneHeroCard(), 12)
        addCard(root, reportCard(), 12)
        addCard(root, todayFocusCard(), 12)
        addCard(root, upcomingCard(), 12)
        addCard(root, briefCard(), 20)

        drawMonth()
        return sv
    }

    private fun addDday() {
        val n = Calendar.getInstance()
        showScrollDateDialog(
            "D-day 날짜 선택",
            n.get(Calendar.YEAR),
            n.get(Calendar.MONTH) + 1,
            n.get(Calendar.DAY_OF_MONTH)
        ) { yy, mm, dd ->
            val e = EditText(this)
            e.hint = "이름 (예: 여행, 시험)"
            val container = FrameLayout(this)
            container.setPadding(dp(20), dp(8), dp(20), 0)
            container.addView(e, FrameLayout.LayoutParams(-1, -2))
            AlertDialog.Builder(this)
                .setTitle("D-day 이름")
                .setView(container)
                .setPositiveButton("저장") { _, _ ->
                    val t = e.text.toString().trim()
                    if (t.isNotEmpty()) {
                        Extra.ddaySet(this, yy, mm, dd, t)
                        WidgetProvider.refresh(this)
                        show(cur)
                    } else {
                        Toast.makeText(this, "D-day 이름을 입력해 주세요", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("취소", null)
                .show()
        }
    }

    private fun clearAllDdays() {
        getSharedPreferences("dayflow_dday", Context.MODE_PRIVATE).edit().clear().apply()
        WidgetProvider.refresh(this)
        show(cur)
    }

    private fun pickBirth() {
        showScrollDateDialog("생일 선택 (위아래로 스크롤)", 1990, 1, 1) { yy, mm, dd ->
            Fortune.setBirth(this, yy, mm, dd)
            WidgetProvider.refresh(this)
            show(cur)
        }
    }

    private fun show(i: Int) {
        cur = i
        if (i != 0) {
            nestedDay = null
            nestedSection = null
            nestedSubAction = null
        }
        pages.removeAllViews()
        val v: View = when (i) {
            0 -> buildHome()
            1 -> MemoView.build(this)
            2 -> MusicView.build(this)
            else -> buildHome()
        }
        pages.addView(v, FrameLayout.LayoutParams(-1, -1))
        if (::navBox.isInitialized) updateNav()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val crashPrefs = getSharedPreferences("crash", MODE_PRIVATE)
        val crash = crashPrefs.getString("msg", null)
        if (crash != null) {
            crashPrefs.edit().clear().apply()
            val tv = TextView(this)
            tv.text = crash
            tv.setPadding(40, 100, 40, 40)
            setContentView(tv)
            return
        }
        Thread.setDefaultUncaughtExceptionHandler { _, e ->
            val st = e.stackTrace.take(8).joinToString("\n")
            getSharedPreferences("crash", MODE_PRIVATE).edit()
                .putString("msg", e.toString() + "\n" + st).apply()
            android.os.Process.killProcess(android.os.Process.myPid())
        }

        autoRestoreIfNeeded()

        Fortune.load(this)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), REQ_NOTIFICATION)
        }

        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        resetToday()

        pages = FrameLayout(this)

        // 하단 탭 (목업: 짙은 올리브색 둥근 막대)
        navBox = LinearLayout(this)
        navBox.orientation = LinearLayout.HORIZONTAL
        navBox.gravity = Gravity.CENTER
        navBox.background = softGradient(30, pal().navTop, pal().navBot, pal().navEdge)
        navBox.elevation = dp(8).toFloat()
        navBox.setPadding(dp(6), dp(6), dp(6), dp(6))

        val outer = LinearLayout(this)
        outer.orientation = LinearLayout.VERTICAL
        outer.background = pageBackground()
        outerRoot = outer
        outer.addView(pages, LinearLayout.LayoutParams(-1, 0, 1f))
        val nlp = LinearLayout.LayoutParams(-1, -2)
        nlp.setMargins(dp(10), dp(4), dp(10), dp(10))
        outer.addView(navBox, nlp)
        installInsets(outer)
        setContentView(outer)

        ready = true
        show(0)
        if (needRestorePrompt) {
            needRestorePrompt = false
            promptRestore()
        }
        WidgetProvider.refresh(this)
        Weather.refresh(this) {
            runOnUiThread {
                if (cur == 0 && !isFinishing && !isEmbeddedActive()) show(0)
            }
        }
    }

    // 날짜 아래 작은 점: 빨강=일정·알림, 초록=메모
    private fun dotRow(event: Boolean, memo: Boolean): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER

        val colors = ArrayList<String>()
        if (event) colors.add("#E53935")
        if (memo) colors.add("#6F8A3A")

        for (c in colors) {
            val dot = View(this)
            val g = GradientDrawable()
            g.shape = GradientDrawable.OVAL
            g.setColor(Color.parseColor(c))
            dot.background = g
            val lp = LinearLayout.LayoutParams(dp(6), dp(6))
            lp.setMargins(dp(1), 0, dp(1), 0)
            row.addView(dot, lp)
        }
        return row
    }

    // 목업의 '● 생일', '● 크리스마스', '● 오늘' 표시
    private fun cellTag(text: String, color: String, dotColor: String): View {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER

        val dot = View(this)
        val g = GradientDrawable()
        g.shape = GradientDrawable.OVAL
        g.setColor(Color.parseColor(dotColor))
        dot.background = g
        val dlp = LinearLayout.LayoutParams(dp(6), dp(6))
        dlp.setMargins(0, 0, dp(2), 0)
        row.addView(dot, dlp)

        val tv = label(text, 8.5f, false)
        tv.setTextColor(Color.parseColor(color))
        tv.maxLines = 1
        tv.ellipsize = TextUtils.TruncateAt.END
        tv.maxWidth = dp(44)
        row.addView(tv)
        return row
    }

    private fun gridLine(): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(Color.TRANSPARENT)
        g.setStroke(1, Color.parseColor("#E2D8B6"))
        return g
    }

    private fun drawMonth() {
        if (!::gridBox.isInitialized || !::monthTitle.isInitialized) return
        monthTitle.text = year.toString() + "년 " + month + "월"
        gridBox.removeAllViews()

        val first = Calendar.getInstance()
        first.set(year, month - 1, 1, 12, 0, 0)
        val startOffset = first.get(Calendar.DAY_OF_WEEK) - 1
        val daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH)

        val today = Calendar.getInstance()
        val ty = today.get(Calendar.YEAR)
        val tm = today.get(Calendar.MONTH) + 1
        val td = today.get(Calendar.DAY_OF_MONTH)

        todayBtn.visibility = if (year == ty && month == tm) View.INVISIBLE else View.VISIBLE

        var day = 1 - startOffset
        while (day <= daysInMonth) {
            val weekRow = LinearLayout(this)
            weekRow.orientation = LinearLayout.HORIZONTAL
            for (col in 0..6) {
                val inMonth = day in 1..daysInMonth
                // 이번 달이 아닌 칸은 앞뒤 달 날짜를 연하게 보여줌
                val dt: Triple<Int, Int, Int> = if (inMonth) {
                    Triple(year, month, day)
                } else if (day < 1) {
                    shiftDay(year, month, 1, day - 1)
                } else {
                    shiftDay(year, month, daysInMonth, day - daysInMonth)
                }
                val cy = dt.first
                val cm = dt.second
                val cd = dt.third

                val cell = LinearLayout(this)
                cell.orientation = LinearLayout.VERTICAL
                cell.gravity = Gravity.CENTER
                cell.background = gridLine()

                val isToday = cy == ty && cm == tm && cd == td
                val holiday = if (inMonth) CalData.holidayOf(cy, cm, cd) else null

                var numColor = "#2B2A1C"
                if (col == 0 || holiday != null) {
                    numColor = "#B71C1C"
                } else if (col == 6) {
                    numColor = "#2F6B2F"
                }
                if (!inMonth) numColor = "#ADA891"
                if (isToday) numColor = "#F7F1D2"

                val numView = serif(cd.toString(), 20f, true, numColor)
                numView.gravity = Gravity.CENTER
                val mood = if (inMonth) getMood(cy, cm, cd) else 0
                if (mood in 1..5) {
                    val numR