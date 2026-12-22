package com.dayflow.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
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
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.speech.RecognizerIntent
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
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.Executors

class MainActivity : Activity() {

    companion object {
        internal const val REQ_PICK_BANNER = 1001
        internal const val REQ_VOICE = 1002
        internal const val REQ_RINGTONE = 1003
        internal const val REQ_NOTIFICATION = 1004
        internal const val REQ_RESTORE = 1005
        private const val LOCK_AWAY_MS = 30_000L
        private const val NESTED_AWAY_MS = 2_000L
        private const val RESTORE_SCAN_DAYS = 400
    }

    internal data class NestedState(
        val day: Triple<Int, Int, Int>,
        val section: String? = null,
        val subAction: String? = null
    )

    internal data class TimedEvent(
        val hour: Int,
        val minute: Int,
        val title: String,
        val alarmCodes: List<Int>,
        val done: Boolean
    )

    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    internal var year = 0
    internal var month = 0
    internal lateinit var monthTitle: TextView
    internal lateinit var todayBtn: TextView
    internal lateinit var gridBox: LinearLayout
    internal lateinit var pages: FrameLayout
    internal lateinit var navBox: LinearLayout
    internal var ready = false
    internal var cur = 0
    internal var ringDialog: AlertDialog? = null

    internal var nestedState: NestedState? = null
        private set

    internal var nestedDay: Triple<Int, Int, Int>?
        get() = nestedState?.day
        set(value) {
            nestedState = value?.let {
                NestedState(it, nestedState?.section, nestedState?.subAction)
            }
        }

    internal var nestedSection: String?
        get() = nestedState?.section
        set(value) {
            val day = nestedState?.day ?: return
            nestedState = NestedState(day, value, nestedState?.subAction)
        }

    internal var nestedSubAction: String?
        get() = nestedState?.subAction
        set(value) {
            val day = nestedState?.day ?: return
            nestedState = NestedState(day, nestedState?.section, value)
        }

    internal var leftAt = 0L
    internal var keepNested = false
    internal var needRestorePrompt = false

    internal var outerRoot: LinearLayout? = null
    internal var reportBox: LinearLayout? = null
    internal var lockDialog: AlertDialog? = null
    internal var unlocked = false
    internal var appliedTheme = -1

    internal fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    internal fun heavyTypeface(bold: Boolean): Typeface {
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

    internal fun label(s: String, size: Float, bold: Boolean): TextView = TextView(this).apply {
        text = s
        textSize = size
        typeface = heavyTypeface(bold)
    }

    internal fun serif(s: String, size: Float, bold: Boolean, color: String): TextView = TextView(this).apply {
        text = s
        textSize = size
        typeface = Typeface.create(Typeface.SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        setTextColor(Color.parseColor(color))
    }

    internal fun cellText(s: String, size: Float, color: String, bold: Boolean): TextView =
        label(s, size, bold).apply {
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(color))
        }

    internal fun wrap(): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)

    internal fun round(color: String, r: Int): GradientDrawable = GradientDrawable().apply {
        setColor(Color.parseColor(color))
        cornerRadius = dp(r).toFloat()
    }

    internal fun softGradient(
        radiusDp: Int,
        top: String,
        bottom: String,
        edge: String? = null
    ): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(Color.parseColor(top), Color.parseColor(bottom))
    ).apply {
        cornerRadius = dp(radiusDp).toFloat()
        if (edge != null) setStroke(dp(1), Color.parseColor(edge))
    }

    internal fun pageBackground(): GradientDrawable = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(
            Color.parseColor(pal().bg1),
            Color.parseColor(pal().bg2),
            Color.parseColor(pal().bg3)
        )
    )

    internal fun applyTheme() {
        appliedTheme = themeIndex()
        outerRoot?.background = pageBackground()
        if (::navBox.isInitialized) {
            val p = pal()
            navBox.background = softGradient(30, p.navTop, p.navBot, p.navEdge)
        }
        show(cur)
    }

    internal fun engraved(tint: Int, radiusDp: Int = 14): Drawable {
        val (top, bottom, edge) = when (tint) {
            0 -> Triple("#F1EBDD", "#FBF8F0", "#D8CCB4")
            1 -> Triple("#EEE7D8", "#FAF7EF", "#D7CBB3")
            2 -> Triple("#E8E3D5", "#F8F5ED", "#D2C7AE")
            3 -> Triple("#E9E5D8", "#F8F5ED", "#D5CBB6")
            else -> Triple("#E7E2D6", "#F7F4EC", "#D4CBB8")
        }
        val r = dp(radiusDp).toFloat()

        val highlight = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = r
        }
        val body = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor(top), Color.parseColor(bottom))
        ).apply {
            cornerRadius = r
            setStroke(dp(1), Color.parseColor(edge))
        }
        val innerShadow = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.argb(32, 100, 91, 65), Color.TRANSPARENT)
        ).apply {
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
        }

        return LayerDrawable(arrayOf(highlight, body, innerShadow)).apply {
            setLayerInset(0, 0, dp(1), 0, 0)
            setLayerInset(1, 0, 0, 0, dp(1))
            setLayerInset(2, dp(1), dp(1), dp(1), 0)
            if (Build.VERSION.SDK_INT >= 23) {
                setLayerHeight(2, dp(7))
                setLayerGravity(2, Gravity.TOP)
            }
        }
    }

    internal fun goldBorder(
        base: Drawable?,
        radiusDp: Int,
        strokeDp: Float,
        periodMs: Long,
        strong: Boolean = false
    ): Drawable = GoldBorderDrawable(
        base,
        dp(radiusDp).toFloat(),
        strokeDp * resources.displayMetrics.density,
        periodMs,
        strong
    )

    internal fun styleButton(v: TextView, tint: Int, radiusDp: Int = 14) {
        v.background = engraved(tint, radiusDp)
        v.setTextColor(Color.parseColor("#555943"))
        v.setShadowLayer(1f, 0f, 1f, Color.WHITE)
        v.setAllCaps(false)
        v.elevation = 0f
        v.stateListAnimator = null
    }

    internal fun lunarText(y: Int, m: Int, d: Int): String {
        if (Build.VERSION.SDK_INT < 24) return "음력 정보 없음"
        return try {
            val tz = TimeZone.getDefault()
            val greg = GregorianCalendar(tz).apply {
                clear()
                set(y, m - 1, d, 12, 0, 0)
            }
            val cc = ChineseCalendar(tz).apply {
                timeInMillis = greg.timeInMillis
            }
            val lMonth = cc.get(ChineseCalendar.MONTH) + 1
            val lDay = cc.get(ChineseCalendar.DAY_OF_MONTH)
            val isLeap = cc.get(ChineseCalendar.IS_LEAP_MONTH) != 0
            val prefix = if (isLeap) "윤" else ""
            "음력 ${prefix}${lMonth}월 ${lDay}일"
        } catch (_: Exception) {
            "음력 정보 없음"
        }
    }

    internal fun resetToday() {
        val n = Calendar.getInstance()
        year = n.get(Calendar.YEAR)
        month = n.get(Calendar.MONTH) + 1
    }

    internal fun goToday() {
        resetToday()
        drawMonth()
    }

    internal fun daysInMonthOf(y: Int, m: Int): Int {
        val c = Calendar.getInstance()
        c.set(y, m - 1, 1, 12, 0, 0)
        return c.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    // ───────── 일정 도우미 ─────────

    internal fun isDone(raw: String): Boolean =
        raw.startsWith("[완료] ") || raw.endsWith("|done")

    internal fun undone(raw: String): String =
        raw.removePrefix("[완료] ").removeSuffix("|done")

    internal fun parseTimedEvent(raw: String): TimedEvent? {
        val done = isDone(raw)
        val core = undone(raw)
        val p = core.split("|")
        if (p.size < 3) return null
        val h = p[0].trim().toIntOrNull() ?: return null
        val m = p[1].trim().toIntOrNull() ?: return null
        val codes = if (p.size > 3) {
            p[3].split(",").mapNotNull { it.trim().toIntOrNull() }
        } else {
            emptyList()
        }
        return TimedEvent(h, m, p[2], codes, done)
    }

    internal fun isTimed(raw: String): Boolean = parseTimedEvent(raw) != null

    internal fun markDone(raw: String): String {
        val base = undone(raw)
        return if (isTimed(base)) {
            if (base.split("|").size >= 4) "$base|done" else "$base||done"
        } else {
            "[완료] $base"
        }
    }

    internal fun eventText(raw: String): String {
        val timed = parseTimedEvent(raw) ?: return undone(raw)
        return String.format(Locale.getDefault(), "%02d:%02d  %s", timed.hour, timed.minute, timed.title)
    }

    internal fun cancelAlarmsOf(y: Int, m: Int, d: Int, raw: String) {
        val timed = parseTimedEvent(raw) ?: return
        for (off in timed.alarmCodes) {
            runCatching { Scheduler.cancel(this, y, m, d, timed.hour, timed.minute, off) }
        }
    }

    internal fun shiftDay(y: Int, m: Int, d: Int, delta: Int): Triple<Int, Int, Int> {
        val c = Calendar.getInstance()
        c.set(y, m - 1, d, 12, 0, 0)
        c.add(Calendar.DAY_OF_MONTH, delta)
        return Triple(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    internal fun weekdayKo(y: Int, m: Int, d: Int): String {
        val c = Calendar.getInstance()
        c.set(y, m - 1, d, 12, 0, 0)
        val names = arrayOf("일", "월", "화", "수", "목", "금", "토")
        return names[c.get(Calendar.DAY_OF_WEEK) - 1]
    }

    internal fun moveEvent(y: Int, m: Int, d: Int, index: Int, delta: Int): Boolean {
        val list = Scheduler.loadEvents(this, y, m, d).toMutableList()
        if (index !in list.indices) return false

        val item = list.removeAt(index)
        val base = undone(item)
        val t = shiftDay(y, m, d, delta)
        val target = Scheduler.loadEvents(this, t.first, t.second, t.third).toMutableList()

        parseTimedEvent(base)?.let { timed ->
            for (off in timed.alarmCodes) {
                runCatching {
                    Scheduler.cancel(this, y, m, d, timed.hour, timed.minute, off)
                    Scheduler.schedule(this, t.first, t.second, t.third, timed.hour, timed.minute, off, timed.title)
                }
            }
        }
        target.add(base)

        Scheduler.saveEvents(this, y, m, d, list)
        Scheduler.saveEvents(this, t.first, t.second, t.third, target)
        return true
    }

    internal fun carryOverYesterday() {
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

        if (moved > 0) {
            Scheduler.saveEvents(this, yd.first, yd.second, yd.third, keep)
            Scheduler.saveEvents(this, y, m, d, todayList)
            WidgetProvider.refresh(this)
        }

        Toast.makeText(this, "${moved}건을 오늘로 가져왔어요", Toast.LENGTH_SHORT).show()
        show(0)
    }

    internal fun showScrollDateDialog(
        title: String,
        initYear: Int,
        initMonth: Int,
        initDay: Int,
        onPicked: (yy: Int, mm: Int, dd: Int) -> Unit
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(12), dp(12), dp(4))
        }

        val yearPicker = NumberPicker(this).apply {
            minValue = 1920
            maxValue = 2100
            value = initYear
            wrapSelectorWheel = false
        }
        val monthPicker = NumberPicker(this).apply {
            minValue = 1
            maxValue = 12
            value = initMonth
            wrapSelectorWheel = true
        }
        val dayPicker = NumberPicker(this).apply {
            minValue = 1
            maxValue = daysInMonthOf(initYear, initMonth)
            value = initDay.coerceIn(1, daysInMonthOf(initYear, initMonth))
            wrapSelectorWheel = true
        }

        fun syncDays() {
            val maxD = daysInMonthOf(yearPicker.value, monthPicker.value)
            dayPicker.maxValue = maxD
            if (dayPicker.value > maxD) dayPicker.value = maxD
        }
        yearPicker.setOnValueChangedListener { _, _, _ -> syncDays() }
        monthPicker.setOnValueChangedListener { _, _, _ -> syncDays() }

        fun unitLabel(text: String, rightPadDp: Int) = label(text, 15f, true).apply {
            setTextColor(Color.parseColor("#222222"))
            setPadding(dp(2), 0, dp(rightPadDp), 0)
        }

        row.addView(yearPicker)
        row.addView(unitLabel("년", 8))
        row.addView(monthPicker)
        row.addView(unitLabel("월", 8))
        row.addView(dayPicker)
        row.addView(unitLabel("일", 0))

        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(row)
            .setPositiveButton("확인") { _, _ -> onPicked(yearPicker.value, monthPicker.value, dayPicker.value) }
            .setNegativeButton("취소", null)
            .show()
    }

    internal fun pickYearMonth() {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(12), dp(16), dp(4))
        }
        val yearPicker = NumberPicker(this).apply {
            minValue = 1970
            maxValue = 2100
            value = year
            wrapSelectorWheel = false
        }
        val monthPicker = NumberPicker(this).apply {
            minValue = 1
            maxValue = 12
            value = month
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

    internal fun quickAddEventForDay(y: Int, m: Int, d: Int) {
        val input = EditText(this).apply { hint = "${m}월 ${d}일 할 일 또는 메모 입력" }
        val container = FrameLayout(this).apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(input, FrameLayout.LayoutParams(-1, -2))
        }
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

    internal fun handleEventTap(y: Int, m: Int, d: Int, index: Int, rawText: String) {
        val done = isDone(rawText)
        val toggleLabel = if (done) "미완료로 되돌리기" else "완료 표시하기"
        val items = arrayOf<CharSequence>(toggleLabel, "내일로 미루기", "삭제하기")

        AlertDialog.Builder(this)
            .setTitle(eventText(rawText))
            .setItems(items) { _, which ->
                val list = Scheduler.loadEvents(this, y, m, d).toMutableList()
                if (index !in list.indices) return@setItems
                when (which) {
                    0 -> {
                        list[index] = if (done) undone(rawText) else markDone(rawText)
                        Scheduler.saveEvents(this, y, m, d, list)
                        Toast.makeText(
                            this,
                            if (done) "완료 해제했어요" else "완료 처리했어요",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    1 -> if (moveEvent(y, m, d, index, 1)) {
                        Toast.makeText(this, "내일로 미뤘어요", Toast.LENGTH_SHORT).show()
                    }
                    2 -> {
                        cancelAlarmsOf(y, m, d, list[index])
                        list.removeAt(index)
                        Scheduler.saveEvents(this, y, m, d, list)
                        Toast.makeText(this, "일정을 삭제했어요", Toast.LENGTH_SHORT).show()
                    }
                }
                WidgetProvider.refresh(this)
                show(0)
            }
            .setNegativeButton("닫기", null)
            .show()
    }

    @Suppress("DEPRECATION")
    internal fun pickedRingtoneUri(data: Intent): Uri? =
        data.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        keepNested = true

        when (requestCode) {
            REQ_RESTORE -> {
                val picked: Uri? = data?.data
                if (resultCode == RESULT_OK && picked != null) {
                    val text = DataMirror.readFromUri(this, picked)
                    if (text != null && applyRestore(text)) {
                        Toast.makeText(this, "이전 데이터를 복구했어요", Toast.LENGTH_LONG).show()
                        recreate()
                        return
                    }
                    showBackupDiagnosis(picked)
                }
                if (!DataMirror.isReady(this)) DataMirror.markReady(this)
            }
            REQ_PICK_BANNER -> if (resultCode == RESULT_OK && data != null) {
                val u: Uri? = data.data
                if (u != null && BgImage.save(this, u)) {
                    recreate()
                } else {
                    Toast.makeText(this, "사진을 불러오지 못했어요", Toast.LENGTH_SHORT).show()
                }
            }
            REQ_VOICE -> if (resultCode == RESULT_OK && data != null) {
                val r = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                if (!r.isNullOrEmpty()) {
                    val said = r[0]
                    Toast.makeText(this, Voice.add(this, said), Toast.LENGTH_LONG).show()
                    VoiceAlarm.schedule(this, said)?.let {
                        Toast.makeText(this, it, Toast.LENGTH_LONG).show()
                    }
                    WidgetProvider.refresh(this)
                    show(cur)
                }
            }
            REQ_RINGTONE -> if (resultCode == RESULT_OK && data != null) {
                AlarmRinger.setUri(this, pickedRingtoneUri(data))
                show(cur)
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        keepNested = true
        if (requestCode == REQ_NOTIFICATION) return
        LocalMusic.onResult(requestCode, grantResults)
    }

    override fun onResume() {
        super.onResume()
        val now = System.currentTimeMillis()
        val awayMs = if (leftAt > 0L) now - leftAt else 0L

        if (ready && lockEnabled()) {
            val away = awayMs > LOCK_AWAY_MS
            if (!unlocked || away) {
                unlocked = false
                showLockDialog()
            }
        }

        if (!keepNested && nestedState != null && awayMs > NESTED_AWAY_MS) {
            nestedState = null
        }
        val comingBack = keepNested
        keepNested = false

        if (AlarmRinger.ringing) showRingingDialog()
        if (ready) {
            if (themeIndex() != appliedTheme && !isEmbeddedActive()) {
                applyTheme()
            }
            if (cur == 0 && (!isEmbeddedActive() || comingBack)) {
                show(0)
            }
            WidgetProvider.refresh(this)
            Weather.refresh(this) {
                mainHandler.post {
                    if (cur == 0 && !isFinishing && !isEmbeddedActive()) show(0)
                }
            }
        }
    }

    override fun onDestroy() {
        ioExecutor.shutdownNow()
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    internal fun showRingingDialog() {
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

    internal fun startVoice() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ko-KR")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "예: 1분 후 약속 알람 울려줘")
        }
        try {
            startActivityForResult(i, REQ_VOICE)
        } catch (_: Exception) {
            Toast.makeText(this, "이 폰에서 음성 인식을 쓸 수 없어요", Toast.LENGTH_SHORT).show()
        }
    }

    internal fun pickRingtone() {
        val i = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "알람음 선택")
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, AlarmRinger.uri(this@MainActivity))
        }
        startActivityForResult(i, REQ_RINGTONE)
    }

    internal fun quoteOfDay(): String {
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
        return quotes[dow.coerceIn(0, quotes.lastIndex)]
    }

    internal fun buildHeader(): View {
        val box = FrameLayout(this)
        val bgd = BgImage.drawable(this)
        if (bgd != null) {
            val iv = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageDrawable(bgd)
            }
            box.addView(iv, FrameLayout.LayoutParams(-1, -1))
        } else {
            DailyBanner.attach(box)
        }

        val scrim = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#A6FFF6D6"), Color.parseColor("#00FFF6D6"))
            )
        }
        box.addView(scrim, FrameLayout.LayoutParams(-1, dp(170), Gravity.TOP))

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(34), 0, 0)
        }
        val t1 = serif("DAYFLOW", 40f, true, "#FFE9A6").apply {
            setShadowLayer(8f, 0f, 2f, Color.parseColor("#99000000"))
            letterSpacing = 0.05f
            gravity = Gravity.CENTER
        }
        val t2 = serif("Live the Day, Flow the Life", 14f, false, "#F6EFD0").apply {
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            setShadowLayer(6f, 0f, 1f, Color.parseColor("#99000000"))
            gravity = Gravity.CENTER
        }
        val plate = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(8), dp(24), dp(10))
            background = goldBorder(round("#B3202414", 22), 22, 3.5f, 3600L, true)
            addView(t1)
            addView(t2)
        }
        col.addView(plate, LinearLayout.LayoutParams(-2, -2))
        box.addView(col, FrameLayout.LayoutParams(-1, -2))

        val menuBtn = label("☰", 26f, true).apply {
            setTextColor(Color.parseColor("#4A4A1E"))
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setOnClickListener { showMainMenu() }
        }
        box.addView(menuBtn, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply {
            topMargin = dp(34)
        })

        val gearBtn = label("⚙", 26f, true).apply {
            setTextColor(Color.parseColor("#4A4A1E"))
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setOnClickListener {
                val n = Calendar.getInstance()
                openNestedDay(n.get(Calendar.YEAR), n.get(Calendar.MONTH) + 1, n.get(Calendar.DAY_OF_MONTH), "my", null)
            }
        }
        box.addView(gearBtn, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.END).apply {
            topMargin = dp(34)
        })

        val quote = label("“" + quoteOfDay() + "”", 14f, false).apply {
            setTextColor(Color.parseColor("#F6F0D2"))
            setShadowLayer(2f, 0f, 1f, Color.parseColor("#66000000"))
            gravity = Gravity.CENTER
            setPadding(dp(26), dp(10), dp(26), dp(10))
            background = softGradient(22, pal().dark1, pal().dark2, pal().edge)
        }
        box.addView(quote, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = dp(22)
        })

        return box
    }

    internal fun showMainMenu() {
        val items = arrayOf<CharSequence>("오늘로 이동", "🔍 일정·메모 검색", "🎨 테마 바꾸기", "MY 설정")
        AlertDialog.Builder(this)
            .setItems(items) { _, which ->
                val n = Calendar.getInstance()
                val y = n.get(Calendar.YEAR)
                val m = n.get(Calendar.MONTH) + 1
                val d = n.get(Calendar.DAY_OF_MONTH)
                when (which) {
                    0 -> {
                        resetToday()
                        closeNestedDay()
                    }
                    1 -> showSearchDialog()
                    2 -> pickTheme()
                    else -> openNestedDay(y, m, d, "my", null)
                }
            }
            .show()
    }

    internal fun updateNav() {
        navBox.removeAllViews()
        val state = nestedState
        val active = when (state?.section) {
            null -> 0
            "memo" -> 1
            "music" -> 2
            "my" -> 3
            else -> 0
        }
        val icons = arrayOf("🏠", "📝", "🎵", "👤")
        val names = arrayOf("홈", "메모", "음악", "MY")

        for (idx in 0..3) {
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                if (idx == active) {
                    background = softGradient(24, pal().dark1, pal().dark2, pal().edge)
                }
                setOnClickListener { onNavTap(idx) }
            }
            item.addView(label(icons[idx], 19f, false).apply { gravity = Gravity.CENTER })
            item.addView(label(names[idx], 11f, true).apply {
                setTextColor(Color.parseColor("#F3ECC8"))
                gravity = Gravity.CENTER
                setPadding(0, dp(1), 0, 0)
            })
            navBox.addView(item, LinearLayout.LayoutParams(0, dp(56), 1f).apply {
                setMargins(dp(2), 0, dp(2), 0)
            })
        }

        navBox.visibility =
            if (state != null && state.subAction == "memo_view") View.GONE else View.VISIBLE
    }

    internal fun onNavTap(idx: Int) {
        val n = Calendar.getInstance()
        val y = n.get(Calendar.YEAR)
        val m = n.get(Calendar.MONTH) + 1
        val d = n.get(Calendar.DAY_OF_MONTH)
        when (idx) {
            0 -> closeNestedDay()
            1 -> openNestedDay(y, m, d, "memo", null)
            2 -> openNestedDay(y, m, d, "music", null)
            else -> openNestedDay(y, m, d, "my", null)
        }
    }

    @Suppress("DEPRECATION")
    internal fun installInsets(outer: View) {
        outer.setOnApplyWindowInsetsListener { _, insets ->
            val lp = navBox.layoutParams as LinearLayout.LayoutParams
            lp.bottomMargin = dp(10) + insets.systemWindowInsetBottom
            navBox.layoutParams = lp
            insets
        }
    }

    internal fun openNestedDay(y: Int, m: Int, d: Int, section: String? = null, subAction: String? = null) {
        nestedState = NestedState(Triple(y, m, d), section, subAction)
        show(0)
    }

    internal fun closeNestedDay() {
        nestedState = null
        show(0)
    }

    override fun startActivity(intent: Intent?, options: Bundle?) {
        keepNested = true
        try {
            super.startActivity(intent, options)
        } catch (t: Throwable) {
            keepNested = false
            throw t
        }
    }

    internal fun buildMemoEditor(y: Int, m: Int, d: Int): View {
        val c = card().apply { setPadding(dp(14), dp(12), dp(14), dp(12)) }

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(label("✏️ ${y}년 ${m}월 ${d}일 메모", 14f, true).apply {
            setTextColor(Color.parseColor("#555943"))
        }, wrap())

        val dateBtn = label("날짜 변경", 12f, true).apply {
            styleButton(this, 1, 12)
            setPadding(dp(10), dp(5), dp(10), dp(5))
            setOnClickListener {
                showScrollDateDialog("메모 날짜 선택", y, m, d) { yy, mm, dd ->
                    nestedDay = Triple(yy, mm, dd)
                    show(0)
                }
            }
        }
        titleRow.addView(dateBtn)
        c.addView(titleRow)

        if (Scheduler.getMemo(this, y, m, d).isNotBlank()) {
            c.addView(label("이 날짜에 이미 메모가 있어요. 저장하면 아래에 이어서 붙어요.", 11.5f, false).apply {
                setTextColor(Color.parseColor("#8895A7"))
                setPadding(0, dp(4), 0, 0)
            })
        }

        val input = EditText(this).apply {
            hint = "여기에 바로 적어 보세요"
            minLines = 5
            gravity = Gravity.TOP or Gravity.START
            textSize = 15f
            setTextColor(Color.parseColor("#222222"))
            setHintTextColor(Color.parseColor("#A7A092"))
            background = round("#F8F5ED", 12)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        c.addView(input, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        val save = label("저장", 14f, true).apply {
            gravity = Gravity.CENTER
            styleButton(this, 0, 12)
            setPadding(0, dp(10), 0, dp(10))
            setOnClickListener {
                val text = input.text.toString().trim()
                if (text.isEmpty()) {
                    Toast.makeText(this@MainActivity, "내용을 입력해 주세요", Toast.LENGTH_SHORT).show()
                } else {
                    val old = Scheduler.getMemo(this@MainActivity, y, m, d)
                    val merged = if (old.isBlank()) text else old.trimEnd() + "\n" + text
                    Scheduler.setMemo(this@MainActivity, y, m, d, merged)
                    Toast.makeText(this@MainActivity, "저장했어요", Toast.LENGTH_SHORT).show()
                    WidgetProvider.refresh(this@MainActivity)
                    show(0)
                }
            }
        }
        c.addView(save, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        return c
    }

    internal fun openDayEditor(y: Int, m: Int, d: Int) {
        val i = Intent(this, DayActivity::class.java).apply {
            putExtra("y", y)
            putExtra("m", m)
            putExtra("d", d)
        }
        keepNested = true
        startActivity(i)
    }

    // ───────── 재설치 후 데이터 복구 ─────────

    internal fun applyRestore(text: String): Boolean {
        val n = DataMirror.restore(this, text)
        if (n < 0) return false
        DataMirror.markReady(this)
        Fortune.load(this)
        rescheduleAlarmsAfterRestore()
        return true
    }

    internal fun autoRestoreIfNeeded() {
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

    internal fun promptRestore() {
        AlertDialog.Builder(this)
            .setTitle("이전 데이터 복구")
            .setMessage(
                "이전에 쓰던 일정·메모·D-day 백업 파일이 휴대폰에 남아 있어요.\n\n" +
                    "이번 한 번만 파일을 골라 주세요. 그 뒤로는 자동으로 저장되고, 다시 설치해도 자동으로 복구돼요.\n\n" +
                    "'나중에'를 누르면 MY → 백업·홈 배너에서 언제든 불러올 수 있어요."
            )
            .setPositiveButton("파일 선택해서 복구") { _, _ -> pickBackupFile() }
            .setNeutralButton("나중에") { _, _ -> DataMirror.markReady(this) }
            .setNegativeButton("새로 시작") { _, _ ->
                AlertDialog.Builder(this)
                    .setMessage("이전 기록 없이 새로 시작할까요? (이전 백업 파일은 그대로 남아 있어요)")
                    .setPositiveButton("새로 시작") { _, _ -> DataMirror.markReady(this) }
                    .setNegativeButton("취소") { _, _ -> promptRestore() }
                    .setCancelable(false)
                    .show()
            }
            .setOnCancelListener { DataMirror.markReady(this) }
            .show()
    }

    internal fun pickBackupFile() {
        val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(
                Intent.EXTRA_MIME_TYPES,
                arrayOf("application/json", "text/plain", "application/octet-stream")
            )
            if (Build.VERSION.SDK_INT >= 26) {
                putExtra(
                    "android.provider.extra.INITIAL_URI",
                    Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADocuments%2FDAYFLOW")
                )
            }
        }
        try {
            startActivityForResult(i, REQ_RESTORE)
        } catch (_: Exception) {
            Toast.makeText(this, "파일 선택 화면을 열 수 없어요", Toast.LENGTH_SHORT).show()
        }
    }

    internal fun rescheduleAlarmsAfterRestore() {
        val appContext = applicationContext
        ioExecutor.execute {
            runCatching {
                val now = System.currentTimeMillis()
                val day = Calendar.getInstance()
                for (i in 0..RESTORE_SCAN_DAYS) {
                    val y = day.get(Calendar.YEAR)
                    val m = day.get(Calendar.MONTH) + 1
                    val d = day.get(Calendar.DAY_OF_MONTH)

                    for (raw in Scheduler.loadEvents(appContext, y, m, d)) {
                        val timed = parseTimedEvent(raw) ?: continue
                        if (timed.done) continue
                        for (off in timed.alarmCodes) {
                            val t = Calendar.getInstance().apply {
                                set(y, m - 1, d, timed.hour, timed.minute, 0)
                                add(Calendar.DAY_OF_MONTH, -off)
                            }
                            if (t.timeInMillis > now) {
                                runCatching {
                                    Scheduler.schedule(
                                        appContext, y, m, d, timed.hour, timed.minute, off, timed.title
                                    )
                                }
                            }
                        }
                    }
                    day.add(Calendar.DAY_OF_MONTH, 1)
                }
            }
        }
    }

    internal fun showBackupDiagnosis(uri: Uri) {
        var info = "파일을 읽지 못했어요."
        runCatching {
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) {
                val isZip = bytes.size >= 2 && bytes[0].toInt() == 0x50 && bytes[1].toInt() == 0x4B
                info = if (isZip) {
                    "압축(ZIP) 파일이에요.\n크기: ${bytes.size}바이트"
                } else {
                    "크기: ${bytes.size}바이트\n\n" + String(bytes, Charsets.UTF_8).take(600)
                }
            }
        }

        val name = uri.lastPathSegment ?: "알 수 없음"
        val tv = TextView(this).apply {
            text = "파일 이름: $name\n\n$info"
            textSize = 12f
            setTextIsSelectable(true)
            setPadding(dp(18), dp(12), dp(18), dp(12))
        }
        val sv = ScrollView(this).apply { addView(tv) }

        AlertDialog.Builder(this)
            .setTitle("새 앱 형식이 아니에요")
            .setView(sv)
            .setPositiveButton("확인", null)
            .show()
    }

    internal fun isEmbeddedActive(): Boolean {
        val state = nestedState ?: return false
        return state.subAction == "memo_view" || state.subAction == "player"
    }

    override fun onStop() {
        super.onStop()
        leftAt = System.currentTimeMillis()
        runCatching { DataMirror.saveIfReady(this) }
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        val state = nestedState
        when {
            state?.subAction != null -> {
                nestedState = state.copy(subAction = null)
                show(0)
            }
            state?.section != null -> {
                nestedState = state.copy(section = null)
                show(0)
            }
            state != null -> closeNestedDay()
            else -> super.onBackPressed()
        }
    }

    internal fun buildEmbeddedScreen(
        title: String,
        backLabel: String,
        extra: View?,
        content: () -> View
    ): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(24), 0, 0)
        }

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(4), dp(12), dp(8))
        }

        val back = label(backLabel, 13f, true).apply {
            styleButton(this, 0, 12)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setOnClickListener {
                nestedState = nestedState?.copy(subAction = null)
                show(0)
            }
        }
        bar.addView(back)

        bar.addView(label(title, 16f, true).apply {
            setTextColor(Color.parseColor("#F6F0D2"))
            setPadding(dp(10), 0, dp(8), 0)
        }, wrap())

        val close = label("✕", 14f, true).apply {
            styleButton(this, 1, 12)
            setPadding(dp(10), dp(5), dp(10), dp(5))
            setOnClickListener { closeNestedDay() }
        }
        bar.addView(close)
        col.addView(bar, LinearLayout.LayoutParams(-1, -2))

        if (extra != null) {
            col.addView(extra, LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(dp(12), 0, dp(12), dp(8))
            })
        }

        val holder = FrameLayout(this).apply {
            addView(content(), FrameLayout.LayoutParams(-1, -1))
        }
        col.addView(holder, LinearLayout.LayoutParams(-1, 0, 1f))
        return col
    }

    internal fun circleButton(text: String): TextView = label(text, 22f, true).apply {
        gravity = Gravity.CENTER
        setTextColor(Color.parseColor("#F6F0D2"))
        background = goldBorder(softGradient(18, pal().dark1, pal().dark2, null), 18, 2f, 3600L)
    }

    internal fun buildHome(): View {
        val currentNested = nestedState
        if (currentNested != null) {
            val (y, m, d) = currentNested.day
            if (currentNested.section == "memo" && currentNested.subAction == "memo_view") {
                return buildEmbeddedScreen("📝 메모장", "‹ 메모 메뉴", buildMemoEditor(y, m, d)) {
                    MemoView.build(this)
                }
            }
            if (currentNested.section == "music" && currentNested.subAction == "player") {
                return buildEmbeddedScreen("🎵 음악 플레이어", "‹ 음악 메뉴", null) {
                    MusicView.build(this)
                }
            }
            return buildNestedFrame(y, m, d)
        }

        val sv = ScrollView(this).apply { setBackgroundColor(Color.TRANSPARENT) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(16))
        }
        sv.addView(root)

        root.addView(buildHeader(), LinearLayout.LayoutParams(-1, dp(250)))

        val cal = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = goldBorder(softGradient(28, "#FCF8E8", "#E9E0BE", null), 28, 2.5f, 6000L)
            elevation = dp(6).toFloat()
            setPadding(dp(6), dp(4), dp(6), dp(12))
        }

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(10), dp(6), dp(10))
        }
        val prev = circleButton("‹")
        head.addView(prev, LinearLayout.LayoutParams(dp(36), dp(36)))

        monthTitle = serif("", 23f, true, "#2B2A1C").apply {
            gravity = Gravity.CENTER
            setOnClickListener { pickYearMonth() }
        }
        head.addView(monthTitle, wrap())

        todayBtn = label("오늘", 12f, true).apply {
            gravity = Gravity.CENTER
            styleButton(this, 0, 12)
            background = goldBorder(engraved(0, 12), 12, 1.8f, 3200L)
            setPadding(dp(10), dp(5), dp(10), dp(5))
            setOnClickListener { goToday() }
        }
        head.addView(todayBtn, LinearLayout.LayoutParams(-2, -2).apply { setMargins(0, 0, dp(8), 0) })

        val next = circleButton("›")
        head.addView(next, LinearLayout.LayoutParams(dp(36), dp(36)))
        cal.addView(head)

        val week = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(Color.parseColor("#EFE6C6"))
        }
        val dayNames = arrayOf("일", "월", "화", "수", "목", "금", "토")
        for (i in 0..6) {
            val color = when (i) {
                0 -> "#C62828"
                6 -> "#2E6B2E"
                else -> "#3A3920"
            }
            week.addView(serif(dayNames[i], 15f, true, color).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(9), 0, dp(9))
            }, wrap())
        }
        cal.addView(week)

        gridBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        cal.addView(gridBox)

        prev.setOnClickListener {
            if (--month < 1) {
                month = 12
                year -= 1
            }
            drawMonth()
        }
        next.setOnClickListener {
            if (++month > 12) {
                month = 1
                year += 1
            }
            drawMonth()
        }

        root.addView(cal, LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(dp(12), dp(-6), dp(12), dp(12))
        })

        addCard(root, weatherCard(), 12)
        addCard(root, fortuneHeroCard(), 12)
        addCard(root, reportCard(), 12)
        addCard(root, todayFocusCard(), 12)
        addCard(root, upcomingCard(), 12)
        addCard(root, briefCard(), 20)

        drawMonth()
        return sv
    }

    internal fun addDday() {
        val n = Calendar.getInstance()
        showScrollDateDialog(
            "D-day 날짜 선택",
            n.get(Calendar.YEAR),
            n.get(Calendar.MONTH) + 1,
            n.get(Calendar.DAY_OF_MONTH)
        ) { yy, mm, dd ->
            val e = EditText(this).apply { hint = "이름 (예: 여행, 시험)" }
            val container = FrameLayout(this).apply {
                setPadding(dp(20), dp(8), dp(20), 0)
                addView(e, FrameLayout.LayoutParams(-1, -2))
            }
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

    internal fun clearAllDdays() {
        getSharedPreferences("dayflow_dday", Context.MODE_PRIVATE).edit().clear().apply()
        WidgetProvider.refresh(this)
        show(cur)
    }

    internal fun pickBirth() {
        showScrollDateDialog("생일 선택 (위아래로 스크롤)", 1990, 1, 1) { yy, mm, dd ->
            Fortune.setBirth(this, yy, mm, dd)
            WidgetProvider.refresh(this)
            show(cur)
        }
    }

    internal fun show(i: Int) {
        cur = i
        if (i != 0) nestedState = null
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
            setContentView(TextView(this).apply {
                text = crash
                setPadding(40, 100, 40, 40)
            })
            return
        }

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            val st = e.stackTrace.take(8).joinToString("\n")
            getSharedPreferences("crash", MODE_PRIVATE).edit()
                .putString("msg", "${e}\n$st").apply()
            if (BuildConfig.DEBUG) {
                previousHandler?.uncaughtException(thread, e)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }

        autoRestoreIfNeeded()
        Fortune.load(this)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), REQ_NOTIFICATION)
        }

        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        resetToday()

        pages = FrameLayout(this)
        navBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = softGradient(30, pal().navTop, pal().navBot, pal().navEdge)
            elevation = dp(8).toFloat()
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }

        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = pageBackground()
            addView(pages, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(navBox, LinearLayout.LayoutParams(-1, -2).apply {
                setMargins(dp(10), dp(4), dp(10), dp(10))
            })
        }
        outerRoot = outer
        appliedTheme = themeIndex()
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
            mainHandler.post {
                if (cur == 0 && !isFinishing && !isEmbeddedActive()) show(0)
            }
        }
    }

    internal fun dotRow(event: Boolean, memo: Boolean): View = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        val colors = buildList {
            if (event) add("#E53935")
            if (memo) add("#6F8A3A")
        }
        for (c in colors) {
            addView(View(this@MainActivity).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(c))
                }
            }, LinearLayout.LayoutParams(dp(6), dp(6)).apply { setMargins(dp(1), 0, dp(1), 0) })
        }
    }

    internal fun cellTag(text: String, color: String, dotColor: String): View = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        addView(View(this@MainActivity).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(dotColor))
            }
        }, LinearLayout.LayoutParams(dp(6), dp(6)).apply { setMargins(0, 0, dp(2), 0) })
        addView(label(text, 8.5f, false).apply {
            setTextColor(Color.parseColor(color))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = dp(44)
        })
    }

    internal fun gridLine(): GradientDrawable = GradientDrawable().apply {
        setColor(Color.TRANSPARENT)
        setStroke(1, Color.parseColor("#E2D8B6"))
    }

    internal fun drawMonth() {
        if (!::gridBox.isInitialized || !::monthTitle.isInitialized) return
        monthTitle.text = "${year}년 ${month}월"
        gridBox.removeAllViews()

        val first = Calendar.getInstance().apply { set(year, month - 1, 1, 12, 0, 0) }
        val startOffset = first.get(Calendar.DAY_OF_WEEK) - 1
        val daysInMonth = first.getActualMaximum(Calendar.DAY_OF_MONTH)

        val today = Calendar.getInstance()
        val ty = today.get(Calendar.YEAR)
        val tm = today.get(Calendar.MONTH) + 1
        val td = today.get(Calendar.DAY_OF_MONTH)

        todayBtn.visibility = if (year == ty && month == tm) View.INVISIBLE else View.VISIBLE

        var day = 1 - startOffset
        while (day <= daysInMonth) {
            val weekRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (col in 0..6) {
                val inMonth = day in 1..daysInMonth
                val dt = when {
                    inMonth -> Triple(year, month, day)
                    day < 1 -> shiftDay(year, month, 1, day - 1)
                    else -> shiftDay(year, month, daysInMonth, day - daysInMonth)
                }
                val (cy, cm, cd) = dt

                val isToday = cy == ty && cm == tm && cd == td
                val holiday = if (inMonth) CalData.holidayOf(cy, cm, cd) else null

                val numColor = when {
                    isToday -> "#F7F1D2"
                    !inMonth -> "#ADA891"
                    col == 0 || holiday != null -> "#B71C1C"
                    col == 6 -> "#2F6B2F"
                    else -> "#2B2A1C"
                }

                val cell = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = gridLine()
                }

                val numView = serif(cd.toString(), 20f, true, numColor).apply { gravity = Gravity.CENTER }
                val mood = if (inMonth) getMood(cy, cm, cd) else 0
                if (mood in 1..5) {
                    cell.addView(LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER
                        addView(numView)
                        addView(label(moodEmojis[mood - 1], 10f, false).apply {
                            setPadding(dp(1), 0, 0, 0)
                        })
                    })
                } else {
                    cell.addView(numView)
                }

                val tagText: String? = if (inMonth) holiday ?: Extra.ddayGet(this, cy, cm, cd) else null
                when {
                    isToday -> {
                        cell.addView(cellTag("오늘", "#F7F1D2", "#FFF3B0"))
                        cell.background = InsetDrawable(
                            goldBorder(softGradient(12, pal().dark1, pal().dark2, null), 12, 2f, 2800L),
                            dp(3)
                        )
                    }
                    tagText != null -> cell.addView(cellTag(tagText, "#3B3A1C", "#FB8C00"))
                    inMonth -> {
                        val hasEvent = Scheduler.loadEvents(this, cy, cm, cd).isNotEmpty()
                        val hasMemo = Scheduler.getMemo(this, cy, cm, cd).isNotBlank()
                        if (hasEvent || hasMemo) cell.addView(dotRow(hasEvent, hasMemo))
                    }
                }

                if (inMonth) {
                    val wl = Weather.label(this, cy, cm, cd)
                    if (wl.isNotEmpty()) {
                        val wcolor = if (isToday) "#F7F1D2" else "#5A5C34"
                        cell.addView(cellText(wl, 9f, wcolor, false))
                    }
                }

                cell.setOnClickListener { openNestedDay(cy, cm, cd, null, null) }
                weekRow.addView(cell, LinearLayout.LayoutParams(0, dp(68), 1f))
                day += 1
            }
            gridBox.addView(weekRow)
        }
        fillReport()
    }
}
