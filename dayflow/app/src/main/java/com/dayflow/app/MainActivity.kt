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
    private var ringDialog: AlertDialog? = null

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

    // 위에서 아래로 번지는 은은한 그라데이션 (edge가 있으면 가는 테두리)
    private fun softGradient(radiusDp: Int, top: String, bottom: String, edge: String? = null): GradientDrawable {
        val g = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor(top), Color.parseColor(bottom))
        )
        g.cornerRadius = dp(radiusDp).toFloat()
        if (edge != null) g.setStroke(dp(1), Color.parseColor(edge))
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
        v.setTextColor(Color.parseColor("#1F3A68"))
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

        val syncDays = {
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
        if (AlarmRinger.ringing) showRingingDialog()
        if (ready) {
            if (cur == 0) {
                show(0)
            }
            WidgetProvider.refresh(this)
            Weather.refresh(this) {
                runOnUiThread {
                    if (cur == 0 && !isFinishing) show(0)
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
        } catch (e: Exception) {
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
        col.setPadding(dp(20), dp(40), dp(20), 0)
        val t1 = label("DAYFLOW", 28f, true)
        t1.setTextColor(Color.WHITE)
        t1.setShadowLayer(6f, 0f, 2f, Color.parseColor("#66000000"))
        val t2 = label("오늘도, 더 나은 하루를 위해", 14f, false)
        t2.setTextColor(Color.WHITE)
        t2.setShadowLayer(6f, 0f, 2f, Color.parseColor("#66000000"))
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

    private fun summaryCard(): View {
        val now = Calendar.getInstance()
        val y = now.get(Calendar.YEAR)
        val m = now.get(Calendar.MONTH) + 1
        val d = now.get(Calendar.DAY_OF_MONTH)
        val c = card()
        c.orientation = LinearLayout.HORIZONTAL
        c.gravity = Gravity.CENTER_VERTICAL

        val detail = Weather.detail(this, y, m, d)
        val w = label(weatherIcon(detail) + " 오늘 날씨\n" + detail, 14f, false)
        w.setTextColor(Color.parseColor("#333333"))
        c.addView(w, wrap())

        val f = LinearLayout(this)
        f.orientation = LinearLayout.VERTICAL
        f.gravity = Gravity.END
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
        sv.setBackgroundColor(Color.TRANSPARENT)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(0, 0, 0, dp(48))
        sv.addView(root)

        root.addView(banner(), LinearLayout.LayoutParams(-1, dp(170)))

        val cal = LinearLayout(this)
        cal.orientation = LinearLayout.VERTICAL
        cal.background = softGradient(22, "#FFFFFF", "#F3F0E9", "#E6DECC")
        cal.elevation = dp(4).toFloat()
        cal.setPadding(dp(6), dp(10), dp(6), dp(10))

        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val prev = label("‹", 28f, true)
        prev.gravity = Gravity.CENTER
        prev.setPadding(dp(14), 0, dp(14), 0)
        head.addView(prev)
        monthTitle = label("", 20f, true)
        monthTitle.gravity = Gravity.CENTER
        monthTitle.setTextColor(Color.parseColor("#1F3A68"))
        monthTitle.setOnClickListener { pickYearMonth() }
        head.addView(monthTitle, wrap())

        todayBtn = label("오늘", 12f, true)
        todayBtn.gravity = Gravity.CENTER
        styleButton(todayBtn, 0, 12)
        todayBtn.setPadding(dp(12), dp(5), dp(12), dp(5))
        todayBtn.setOnClickListener { goToday() }
        val tlp = LinearLayout.LayoutParams(-2, -2)
        tlp.setMargins(0, 0, dp(2), 0)
        head.addView(todayBtn, tlp)

        val next = label("›", 28f, true)
        next.gravity = Gravity.CENTER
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

    private fun clearAllDdays() {
        getSharedPreferences("dayflow_dday", Context.MODE_PRIVATE).edit().clear().apply()
        WidgetProvider.refresh(this)
        show(4)
    }

    private fun pickBirth() {
        showScrollDateDialog("생일 선택 (위아래로 스크롤)", 1990, 1, 1) { yy, mm, dd ->
            Fortune.setBirth(this, yy, mm, dd)
            WidgetProvider.refresh(this)
            show(4)
        }
    }

    private fun group(root: LinearLayout, title: String): LinearLayout {
        val t = label(title, 12f, true)
        t.setTextColor(Color.parseColor("#8895A7"))
        val tlp = LinearLayout.LayoutParams(-1, -2)
        tlp.setMargins(dp(6), dp(20), 0, dp(6))
        root.addView(t, tlp)
        val c = card()
        c.setPadding(dp(4), dp(2), dp(4), dp(2))
        root.addView(c, LinearLayout.LayoutParams(-1, -2))
        return c
    }

    private fun row(card: LinearLayout, icon: String, title: String, value: String, last: Boolean, action: () -> Unit) {
        val r = LinearLayout(this)
        r.orientation = LinearLayout.HORIZONTAL
        r.gravity = Gravity.CENTER_VERTICAL
        r.setPadding(dp(12), dp(15), dp(12), dp(15))
        val i = label(icon, 16f, false)
        i.setPadding(0, 0, dp(12), 0)
        r.addView(i)
        val t = label(title, 14.5f, true)
        t.setTextColor(Color.parseColor("#26364A"))
        r.addView(t, wrap())
        if (value.isNotEmpty()) {
            val v = label(value, 1
