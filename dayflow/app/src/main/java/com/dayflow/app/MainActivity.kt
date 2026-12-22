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
        internal const val REQ_PICK_BANNER = 1001
        internal const val REQ_VOICE = 1002
        internal const val REQ_RINGTONE = 1003
        internal const val REQ_NOTIFICATION = 1004
        internal const val REQ_RESTORE = 1005
    }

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

    // 날짜 선택 -> 메모/음악/MY -> 세부 메뉴 상태
    internal var nestedDay: Triple<Int, Int, Int>? = null
    internal var nestedSection: String? = null // null: 날짜, "memo": 메모, "music": 음악, "my": MY
    internal var nestedSubAction: String? = null

    // 앱을 나갔다 돌아왔을 때 메뉴 상태를 정리하기 위한 값
    internal var leftAt = 0L
    internal var keepNested = false
    internal var needRestorePrompt = false

    // 새 기능용 상태
    internal var outerRoot: LinearLayout? = null
    internal var reportBox: LinearLayout? = null
    internal var lockDialog: AlertDialog? = null
    internal var unlocked = false
    internal var appliedTheme = -1

    internal fun dp(v: Int): Int {
        return (v * resources.displayMetrics.density).toInt()
    }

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

    internal fun label(s: String, size: Float, bold: Boolean): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.typeface = heavyTypeface(bold)
        return t
    }

    // 목업의 명조(세리프) 글씨체
    internal fun serif(s: String, size: Float, bold: Boolean, color: String): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.typeface = Typeface.create(Typeface.SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        t.setTextColor(Color.parseColor(color))
        return t
    }

    internal fun cellText(s: String, size: Float, color: String, bold: Boolean): TextView {
        val t = label(s, size, bold)
        t.gravity = Gravity.CENTER
        t.setTextColor(Color.parseColor(color))
        return t
    }

    internal fun wrap(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    }

    internal fun round(color: String, r: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(Color.parseColor(color))
        g.cornerRadius = dp(r).toFloat()
        return g
    }

    internal fun softGradient(radiusDp: Int, top: String, bottom: String, edge: String? = null): GradientDrawable {
        val g = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor(top), Color.parseColor(bottom))
        )
        g.cornerRadius = dp(radiusDp).toFloat()
        if (edge != null) g.setStroke(dp(1), Color.parseColor(edge))
        return g
    }

    // 전체 배경: 위는 연한 금빛, 아래로 갈수록 짙은 올리브
    internal fun pageBackground(): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor(pal().bg1),
                Color.parseColor(pal().bg2),
                Color.parseColor(pal().bg3)
            )
        )
    }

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

    // 금빛이 테두리를 따라 계속 움직이는 배경
    internal fun goldBorder(
        base: Drawable?,
        radiusDp: Int,
        strokeDp: Float,
        periodMs: Long,
        strong: Boolean = false
    ): Drawable {
        return GoldBorderDrawable(
            base,
            dp(radiusDp).toFloat(),
            strokeDp * resources.displayMetrics.density,
            periodMs,
            strong
        )
    }

    // 작은 버튼(뒤로가기·닫기 등): 홈과 같은 금빛 테두리 스타일
    internal fun styleButton(v: TextView, tint: Int, radiusDp: Int = 14) {
        v.background = luxBackground(radiusDp, tint)
        v.setTextColor(Color.parseColor("#4A4D2E"))
        v.setShadowLayer(1f, 0f, 1f, Color.WHITE)
        v.setAllCaps(false)
        v.stateListAnimator = null
        v.elevation = dp(2).toFloat()
    }

    internal fun lunarText(y: Int, m: Int, d: Int): String {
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

    internal fun isDone(raw: String): Boolean {
        return raw.startsWith("[완료] ") || raw.endsWith("|done")
    }

    internal fun undone(raw: String): String {
        return raw.removePrefix("[완료] ").removeSuffix("|done")
    }

    // "시|분|제목|알림코드" 형태(일정 화면에서 만든 일정)인지 확인
    internal fun isTimed(raw: String): Boolean {
        val p = raw.split("|")
        return p.size >= 3 &&
            p[0].trim().toIntOrNull() != null &&
            p[1].trim().toIntOrNull() != null
    }

    internal fun markDone(raw: String): String {
        val base = undone(raw)
        return if (isTimed(base)) {
            if (base.split("|").size >= 4) "$base|done" else "$base||done"
        } else {
            "[완료] $base"
        }
    }

    // 09:30  제목 형태로 보기 좋게 바꿈
    internal fun eventText(raw: String): String {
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

    internal fun cancelAlarmsOf(y: Int, m: Int, d: Int, raw: String) {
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

    internal fun shiftDay(y: Int, m: Int, d: Int, delta: Int): Triple<Int, Int, Int> {
        val c = Calendar.getInstance()
        c.set(y, m - 1, d, 12, 0, 0)
        c.add(Calendar.DAY_OF_MONTH, delta)
        return Triple(
            c.get(Calendar.YEAR),
            c.get(Calendar.MONTH) + 1,
            c.get(Calendar.DAY_OF_MONTH)
        )
    }

    internal fun weekdayKo(y: Int, m: Int, d: Int): String {
        val c = Calendar.getInstance()
        c.set(y, m - 1, d, 12, 0, 0)
        val names = arrayOf("일", "월", "화", "수", "목", "금", "토")
        return names[c.get(Calendar.DAY_OF_WEEK) - 1]
    }

    // 일정 하나를 다른 날짜로 옮김 (알림도 새 날짜로 다시 예약, 미완료로 되돌림)
    internal fun moveEvent(y: Int, m: Int, d: Int, index: Int, delta: Int): Boolean {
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

        Scheduler.saveEvents(this, yd.first, yd.second, yd.third, keep)
        Scheduler.saveEvents(this, y, m, d, todayList)

        Toast.makeText(this, "${moved}건을 오늘로 가져왔어요", Toast.LENGTH_SHORT).show()
        WidgetProvider.refresh(this)
        show(0)
    }

    internal fun showScrollDateDialog(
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

    internal fun pickYearMonth() {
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

    internal fun quickAddEventForDay(y: Int, m: Int, d: Int) {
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

    internal fun handleEventTap(y: Int, m: Int, d: Int, index: Int, rawText: String) {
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
    internal fun pickedRingtoneUri(data: Intent): Uri? {
        return data.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
    }    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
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
            // 파일 선택을 취소하거나 실패해도 같은 창이 계속 뜨지 않게, 이 시점부터 자동 저장 시작
            if (!DataMirror.isReady(this)) DataMirror.markReady(this)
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
            // 낮·밤 자동 / 계절 자동 테마: 시간이 지나 바뀌었으면 다시 적용
            if (themeIndex() != appliedTheme && !isEmbeddedActive()) {
                applyTheme()
            }
            if (cur == 0 && (!isEmbeddedActive() || comingBack)) {
                show(0)
            }
            WidgetProvider.refresh(this)
            Weather.refresh(this) {
                runOnUiThread {
                    if (cur == 0 && !isFinishing && !isEmbeddedActive()) show(0)
                }
            }

            // 도착한 타임캡슐 보여주기 (앱 잠금이 풀린 상태에서만)
            if (!lockEnabled() || unlocked) {
                Capsule.showDue(this)
                // 쇼핑앱에 다녀왔다면 "구매하셨나요?"를 묻고 도착일 알림을 예약
                ShopLinks.checkReturn(this)
            }
        }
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

    internal fun pickRingtone() {
        val i = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
        i.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
        i.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "알람음 선택")
        i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
        i.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, AlarmRinger.uri(this))
        startActivityForResult(i, REQ_RINGTONE)
    }

    // ───────── 목업 디자인: 상단 헤더 ─────────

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
        return quotes[dow]
    }

    internal fun buildHeader(): View {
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

        // 제목 틀 크기: 세로는 약 2/3, 가로는 약 80%로 줄임
        val t1 = serif("DAYFLOW", 28f, true, "#FFE9A6")
        t1.setShadowLayer(6f, 0f, 2f, Color.parseColor("#99000000"))
        t1.letterSpacing = 0.05f
        t1.includeFontPadding = false
        t1.gravity = Gravity.CENTER
        val t2 = serif("Live the Day, Flow the Life", 10.5f, false, "#F6EFD0")
        t2.typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        t2.setShadowLayer(5f, 0f, 1f, Color.parseColor("#99000000"))
        t2.includeFontPadding = false
        t2.gravity = Gravity.CENTER
        // 제목 틀: 버튼처럼 금빛이 테두리를 따라 계속 움직임
        val plate = LinearLayout(this)
        plate.orientation = LinearLayout.VERTICAL
        plate.gravity = Gravity.CENTER_HORIZONTAL
        plate.setPadding(dp(18), dp(4), dp(18), dp(5))
        plate.background = goldBorder(round("#B3202414", 16), 16, 3f, 3600L, true)
        plate.addView(t1)
        plate.addView(t2)
        col.addView(plate, LinearLayout.LayoutParams(-2, -2))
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

    // ☰ 메뉴: 홈 전체 메뉴와 같은 금빛 버튼 목록
    internal fun showMainMenu() {
        val n = Calendar.getInstance()
        val y = n.get(Calendar.YEAR)
        val m = n.get(Calendar.MONTH) + 1
        val d = n.get(Calendar.DAY_OF_MONTH)

        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.background = luxBackground(22, 0)
        box.setPadding(dp(14), dp(6), dp(14), dp(16))

        box.addView(luxSectionTitle("메뉴"))

        var dlg: AlertDialog? = null

        fun addRow(title: String, subtitle: String, tint: Int, action: () -> Unit) {
            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.topMargin = dp(8)
            box.addView(
                nestedActionButton(title, subtitle, tint) {
                    dlg?.dismiss()
                    action()
                },
                lp
            )
        }

        addRow("📍 오늘로 이동", "이번 달 달력으로 돌아가기", 0) {
            resetToday()
            closeNestedDay()
        }
        addRow("🔍 일정·메모 검색", "찾고 싶은 글을 바로 찾기", 1) {
            showSearchDialog()
        }
        addRow("🎨 테마 바꾸기", "배경 색과 분위기", 2) {
            pickTheme()
        }
        addRow("🛒 오늘 쇼핑 링크", "링크 저장과 도착 알림", 0) {
            ShopLinks.onChanged = { drawMonth() }
            ShopLinks.show(this, y, m, d)
        }
        addRow("💌 타임캡슐", "미래의 나에게 쓰는 글", 1) {
            Capsule.list(this)
        }
        addRow("ℹ️ 앱 정보", "사용 안내·개인정보·문의", 2) {
            showAppInfoDialog()
        }

        val scroll = ScrollView(this)
        scroll.addView(box)

        val dialog = AlertDialog.Builder(this).setView(scroll).create()
        dialog.window?.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
        )
        dlg = dialog
        dialog.show()
    }

    // ───────── 목업 디자인: 하단 탭 ─────────

    internal fun updateNav() {
        navBox.removeAllViews()

        // 하단 탭: 달력 카드와 같은 크림색 + 움직이는 금빛 테두리
        navBox.background = goldBorder(softGradient(30, "#FCF8E8", "#E9E0BE", null), 30, 2.5f, 6000L)

        val active = when {
            nestedDay == null -> 0
            nestedSection == "memo" -> 1
            nestedSection == "music" -> 2
            nestedSection == "my" -> 3
            else -> 0
        }
        val icons = arrayOf("🏠", "📝", "🎵", "👤")
        val names = arrayOf("홈", "메모", "음악", "MY")

        for (idx in 0..3) {
            val item = LinearLayout(this)
            item.orientation = LinearLayout.VERTICAL
            item.gravity = Gravity.CENTER

            // 선택된 탭은 달력의 '오늘' 칸처럼 짙은 올리브색 + 금빛 테두리
            if (idx == active) {
                item.background = goldBorder(
                    softGradient(24, pal().dark1, pal().dark2, null),
                    24,
                    2f,
                    2800L
                )
            }

            val ic = label(icons[idx], 19f, false)
            ic.gravity = Gravity.CENTER
            val tx = label(names[idx], 11f, true)
            tx.setTextColor(Color.parseColor(if (idx == active) "#F6F0D2" else "#3F4128"))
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

    internal fun onNavTap(idx: Int) {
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
        } else {
            openNestedDay(y, m, d, "my", null)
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
        nestedDay = Triple(y, m, d)
        nestedSection = section
        nestedSubAction = subAction
        show(0)
    }

    internal fun closeNestedDay() {
        nestedDay = null
        nestedSection = null
        nestedSubAction = null
        show(0)
    }

    // MemoView 등 다른 곳에서 화면을 열어도 메뉴 상태를 유지하기 위해
    override fun startActivity(intent: Intent?, options: Bundle?) {
        keepNested = true
        super.startActivity(intent, options)
    }

    // 메모장 맨 위에 바로 글을 쓰는 입력칸
    internal fun buildMemoEditor(y: Int, m: Int, d: Int): View {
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

    // 날짜 상세 화면(DayActivity) 열기
    internal fun openDayEditor(y: Int, m: Int, d: Int) {
        val i = Intent(this, DayActivity::class.java)
        i.putExtra("y", y)
        i.putExtra("m", m)
        i.putExtra("d", d)
        keepNested = true
        startActivity(i)
    }