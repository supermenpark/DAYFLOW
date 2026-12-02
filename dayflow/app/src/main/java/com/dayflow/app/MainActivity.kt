package com.dayflow.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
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
import java.util.Calendar

class MainActivity : Activity() {

    private var year = 0
    private var month = 0
    private lateinit var monthTitle: TextView
    private lateinit var todayBtn: TextView
    private lateinit var gridBox: LinearLayout
    private lateinit var pages: FrameLayout
    private lateinit var tabs: ArrayList<TextView>
    private lateinit var rail: LinearLayout
    private lateinit var openBtn: TextView
    private var ready = false
    private var cur = 0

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

    private fun engraved(tint: Int, radiusDp: Int = 14): Drawable {
        val top: String
        val bottom: String
        val edge: String
        when (tint) {
            0 -> { top = "#D3E2F8"; bottom = "#EAF2FD"; edge = "#B7CBEA" }
            1 -> { top = "#D8E6F7"; bottom = "#EEF5FC"; edge = "#BCD0E8" }
            2 -> { top = "#DCE3F3"; bottom = "#F0F3FB"; edge = "#C2CBE3" }
            3 -> { top = "#D5E4EE"; bottom = "#ECF4F8"; edge = "#B9CCDA" }
            else -> { top = "#DDE3EC"; bottom = "#F2F5F9"; edge = "#C5CED9" }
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
            intArrayOf(Color.argb(38, 70, 100, 150), Color.TRANSPARENT)
        )
        innerShadow.cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)

        val layers = LayerDrawable(arrayOf<Drawable>(highlight, body, innerShadow))
        layers.setLayerInset(0, 0, dp(1), 0, 0)
        layers.setLayerInset(1, 0, 0, 0, dp(1))
        layers.setLayerInset(2, dp(1), dp(1), dp(1), 0)
        layers.setLayerHeight(2, dp(7))
        layers.setLayerGravity(2, Gravity.TOP)
        return layers
    }

    private fun styleButton(v: TextView, tint: Int, radiusDp: Int = 14) {
        v.background = engraved(tint, radiusDp)
        v.setTextColor(Color.parseColor("#25477D"))
        v.setShadowLayer(1f, 0f, 1f, Color.WHITE)
        v.isAllCaps = false
        v.elevation = 0f
        v.stateListAnimator = null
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
        c.set(Calendar.YEAR, y)
        c.set(Calendar.MONTH, m - 1)
        c.set(Calendar.DAY_OF_MONTH, 1)
        return c.getActualMaximum(Calendar.DAY_OF_MONTH)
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

        val yearPicker = NumberPicker(this).apply {
            minValue = 1920
            maxValue = 2100
            value = initYear.coerceIn(1920, 2100)
            wrapSelectorWheel = false
        }
        val monthPicker = NumberPicker(this).apply {
            minValue = 1
            maxValue = 12
            value = initMonth.coerceIn(1, 12)
            wrapSelectorWheel = true
        }
        val initialMaxDay = daysInMonthOf(yearPicker.value, monthPicker.value)
        val dayPicker = NumberPicker(this).apply {
            minValue = 1
            maxValue = initialMaxDay
            value = initDay.coerceIn(1, initialMaxDay)
            wrapSelectorWheel = true
        }

        val syncDays = {
            val maxD = daysInMonthOf(yearPicker.value, monthPicker.value)
            dayPicker.maxValue = maxD
            if (dayPicker.value > maxD) {
                dayPicker.value = maxD
            }
        }
        yearPicker.setOnValueChangedListener { _, _, _ -> syncDays() }
        monthPicker.setOnValueChangedListener { _, _, _ -> syncDays() }

        row.addView(yearPicker)
        row.addView(label("년", 15f, true).apply {
            setTextColor(Color.parseColor("#222222"))
            setPadding(dp(2), 0, dp(8), 0)
        })
        row.addView(monthPicker)
        row.addView(label("월", 15f, true).apply {
            setTextColor(Color.parseColor("#222222"))
            setPadding(dp(2), 0, dp(8), 0)
        })
        row.addView(dayPicker)
        row.addView(label("일", 15f, true).apply {
            setTextColor(Color.parseColor("#222222"))
            setPadding(dp(2), 0, 0, 0)
        })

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

        val yearPicker = NumberPicker(this).apply {
            minValue = 1970
            maxValue = 2100
            value = year.coerceIn(1970, 2100)
            wrapSelectorWheel = false
        }
        val monthPicker = NumberPicker(this).apply {
            minValue = 1
            maxValue = 12
            value = month.coerceIn(1, 12)
            wrapSelectorWheel = true
        }

        row.addView(yearPicker)
        row.addView(label("년", 16f, true).apply {
            setTextColor(Color.parseColor("#222222"))
            setPadding(dp(4), 0, dp(16), 0)
        })
        row.addView(monthPicker)
        row.addView(label("월", 16f, true).apply {
            setTextColor(Color.parseColor("#222222"))
            setPadding(dp(4), 0, 0, 0)
        })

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

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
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
            val u: Uri? = if (Build.VERSION.SDK_INT >= 33) {
                data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            AlarmRinger.setUri(this, u)
            show(4)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_NOTIFICATION) {
            return
        }
        LocalMusic.onResult(requestCode, grantResults)
    }

    override fun onResume() {
        super.onResume()
        if (ready) {
            if (cur == 0) {
                show(0)
            } else {
                WidgetProvider.refresh(this)
                Weather.refresh(this) {
                    runOnUiThread {
                        if (cur == 0 && !isFinishing) show(0)
                    }
                }
            }
        }
    }

    private fun startVoice() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ko-KR")
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "예: 1분 후 약속 알람 울려줘")
        try {
            @Suppress("DEPRECATION")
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
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(i, REQ_RINGTONE)
        } catch (_: Exception) {
            Toast.makeText(this, "알람음 선택 화면을 열 수 없어요", Toast.LENGTH_SHORT).show()
        }
    }

    private fun banner(): View {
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
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(20), dp(36), dp(20), dp(28))
        val t1 = label("DAYFLOW", 28f, true)
        t1.setTextColor(Color.WHITE)
        t1.setShadowLayer(6f, 0f, 2f, Color.parseColor("#66000000"))
        val t2 = label("오늘도, 더 나은 하루를 위해", 14f, false)
        t2.setTextColor(Color.WHITE)
        t2.setShadowLayer(6f, 0f, 2f, Color.parseColor("#66000000"))
        t2.setPadding(0, dp(2), 0, 0)
        col.addView(t1)
        col.addView(t2)
        box.addView(col, FrameLayout.LayoutParams(-1, -2))
        return box
    }

    private fun card(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = round("#FFFFFF", 18)
        c.elevation = dp(4).toFloat()
        c.setPadding(dp(16), dp(14), dp(16), dp(14))
        return c
    }

    private fun addCard(root: LinearLayout, v: View, bottom: Int) {
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.setMargins(dp(12), 0, dp(12), dp(bottom))
        root.addView(v, lp)
    }

    private fun summaryCard(): View {
        val now = Calendar.getInstance()
        val y = now.get(Calendar.YEAR)
        val m = now.get(Calendar.MONTH) + 1
        val d = now.get(Calendar.DAY_OF_MONTH)
        val c = card()
        c.orientation = LinearLayout.HORIZONTAL
        c.gravity = Gravity.CENTER_VERTICAL

        val w = label("☀ 오늘 날씨\n" + Weather.detail(this, y, m, d), 14f, false)
        w.setTextColor(Color.parseColor("#333333"))
        w.setLineSpacing(0f, 1.2f)
        c.addView(w, wrap())

        val f = LinearLayout(this)
        f.orientation = LinearLayout.VERTICAL
        f.gravity = Gravity.END
        f.setPadding(dp(10), 0, 0, 0)
        val a = label(if (Fortune.label.isEmpty()) "오늘의 운세(재미용)" else Fortune.label, 13f, false)
        a.setTextColor(Color.parseColor("#666666"))
        val b = label(Fortune.score(y, m, d, 0).toString() + "점", 24f, true)
        b.setTextColor(Color.parseColor("#6A3DE8"))
        f.addView(a)
        f.addView(b)
        c.addView(f, LinearLayout.LayoutParams(-2, -2))
        return c
    }

    private fun fortuneCard(): View {
        val now = Calendar.getInstance()
        val y = now.get(Calendar.YEAR)
        val m = now.get(Calendar.MONTH) + 1
        val d = now.get(Calendar.DAY_OF_MONTH)
        val c = card()
        val h = label("🔮 오늘의 운세 한마디 (재미용)", 15f, true)
        h.setTextColor(Color.parseColor("#26364A"))
        c.addView(h)
        val b = label(Fortune.today(y, m, d), 14f, false)
        b.setTextColor(Color.parseColor("#333333"))
        b.setLineSpacing(0f, 1.25f)
        b.setPadding(0, dp(6), 0, 0)
        c.addView(b)
        if (Fortune.label.isEmpty()) {
            val t = label("MY 탭에서 생일을 넣으면 띠·별자리 운세로 바뀌어요", 12f, false)
            t.setTextColor(Color.parseColor("#8895A7"))
            t.setPadding(0, dp(6), 0, 0)
            c.addView(t)
        }
        return c
    }

    private fun briefCard(): View {
        val c = card()
        val h = label("📋 오늘의 브리핑", 15f, true)
        h.setTextColor(Color.parseColor("#26364A"))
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

    private fun buildHome(): View {
        val sv = ScrollView(this)
        sv.setBackgroundColor(Color.parseColor("#F4F7FB"))
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        sv.addView(root)

        root.addView(banner(), LinearLayout.LayoutParams(-1, dp(170)))

        val cal = LinearLayout(this)
        cal.orientation = LinearLayout.VERTICAL
        cal.background = round("#FFFFFF", 22)
        cal.elevation = dp(4).toFloat()
        cal.setPadding(dp(6), dp(10), dp(6), dp(10))

        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val prev = label("‹", 28f, true)
        prev.gravity = Gravity.CENTER
        prev.setTextColor(Color.parseColor("#26364A"))
        prev.setPadding(dp(14), 0, dp(14), 0)
        head.addView(prev)

        monthTitle = label("", 20f, true)
        monthTitle.gravity = Gravity.CENTER
        monthTitle.setTextColor(Color.parseColor("#222222"))
        monthTitle.setOnClickListener { pickYearMonth() }
        head.addView(monthTitle, wrap())

        todayBtn = label("오늘", 12f, true)
        todayBtn.gravity = Gravity.CENTER
        styleButton(todayBtn, 0, 12)
        todayBtn.setPadding(dp(12), dp(5), dp(12), dp(5))
        todayBtn.setOnClickListener { goToday() }
        val tlp = LinearLayout.LayoutParams(-2, -2)
        tlp.setMargins(0, 0, dp(4), 0)
        head.addView(todayBtn, tlp)

        val next = label("›", 28f, true)
        next.gravity = Gravity.CENTER
        next.setTextColor(Color.parseColor("#26364A"))
        next.setPadding(dp(14), 0, dp(14), 0)
        head.addView(next)
        cal.addView(head)

        val week = LinearLayout(this)
        week.orientation = LinearLayout.HORIZONTAL
        val names = arrayOf("일", "월", "화", "수", "목", "금", "토")
        for (i in 0..6) {
            var color = "#444444"
            if (i == 0) color = "#E53935"
            if (i == 6) color = "#1976D2"
            val w = cellText(names[i], 13f, color, true)
            w.setPadding(0, dp(10), 0, dp(10))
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
        lp.setMargins(dp(8), dp(-24), dp(8), dp(12))
        root.addView(cal, lp)

        addCard(root, summaryCard(), 12)
        addCard(root, fortuneCard(), 12)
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
                        show(4)
                    } else {
                        Toast.makeText(this, "D-day 이름을 입력해 주세요", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("취소", null)
                .show()
        }
    }
    private fun drawMonth() {
        if (!::gridBox.isInitialized || !::monthTitle.isInitialized) return
        monthTitle.text = "${year}년 ${month}월"
        gridBox.removeAllViews()

        val firstCal = Calendar.getInstance()
        firstCal.set(Calendar.YEAR, year)
        firstCal.set(Calendar.MONTH, month - 1)
        firstCal.set(Calendar.DAY_OF_MONTH, 1)

        val startDow = firstCal.get(Calendar.DAY_OF_WEEK) - 1
        val maxDay = daysInMonthOf(year, month)

        val todayCal = Calendar.getInstance()
        val isCurMonth = todayCal.get(Calendar.YEAR) == year &&
            (todayCal.get(Calendar.MONTH) + 1) == month
        val todayDay = todayCal.get(Calendar.DAY_OF_MONTH)

        var day = 1
        for (weekIdx in 0..5) {
            if (day > maxDay) break
            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.setPadding(0, dp(3), 0, dp(3))

            for (col in 0..6) {
                if ((weekIdx == 0 && col < startDow) || day > maxDay) {
                    row.addView(cellText("", 14f, "#000000", false), wrap())
                } else {
                    val d = day
                    val textColor = when {
                        isCurMonth && d == todayDay -> "#FFFFFF"
                        col == 0 -> "#E53935"
                        col == 6 -> "#1976D2"
                        else -> "#222222"
                    }
                    val tvDay = cellText(d.toString(), 14f, textColor, isCurMonth && d == todayDay)
                    tvDay.setPadding(0, dp(8), 0, dp(8))
                    if (isCurMonth && d == todayDay) {
                        tvDay.background = round("#2F7BE8", 12)
                    }
                    tvDay.setOnClickListener {
                        Toast.makeText(this, "${year}년 ${month}월 ${d}일", Toast.LENGTH_SHORT).show()
                    }
                    row.addView(tvDay, wrap())
                    day++
                }
            }
            gridBox.addView(row)
        }
    }

    private fun show(index: Int) {
        cur = index
        if (!::pages.isInitialized) return
        pages.removeAllViews()
        when (index) {
            0 -> pages.addView(buildHome(), FrameLayout.LayoutParams(-1, -1))
            1 -> pages.addView(DiaryView.build(this), FrameLayout.LayoutParams(-1, -1))
            else -> pages.addView(buildHome(), FrameLayout.LayoutParams(-1, -1))
        }
        if (::tabs.isInitialized) {
            for (i in tabs.indices) {
                tabs[i].alpha = if (i == index) 1f else 0.55f
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        resetToday()

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Color.parseColor("#F4F7FB"))

        pages = FrameLayout(this)
        root.addView(pages, LinearLayout.LayoutParams(-1, 0, 1f))

        rail = LinearLayout(this)
        rail.orientation = LinearLayout.HORIZONTAL
        rail.setPadding(dp(12), dp(8), dp(12), dp(12))
        rail.setBackgroundColor(Color.WHITE)

        val tabNames = arrayOf("홈", "일기", "음성", "알람", "MY")
        tabs = ArrayList()
        for (i in tabNames.indices) {
            val btn = label(tabNames[i], 13f, true)
            btn.gravity = Gravity.CENTER
            styleButton(btn, i, 12)
            btn.setPadding(0, dp(10), 0, dp(10))
            btn.setOnClickListener {
                when (i) {
                    2 -> startVoice()
                    3 -> pickRingtone()
                    else -> show(i)
                }
            }
            tabs.add(btn)
            val lp = wrap()
            lp.setMargins(dp(3), 0, dp(3), 0)
            rail.addView(btn, lp)
        }

        openBtn = label("열기", 12f, true)
        root.addView(rail, LinearLayout.LayoutParams(-1, -2))

        setContentView(root)
        ready = true
        show(0)
    }

    companion object {
        private const val REQ_PICK_BANNER = 1001
        private const val REQ_VOICE = 1002
        private const val REQ_RINGTONE = 1003
        private const val REQ_NOTIFICATION = 1004
    }
}


