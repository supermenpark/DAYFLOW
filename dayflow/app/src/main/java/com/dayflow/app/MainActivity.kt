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
    internal var nestedSection: String? = null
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
        t.typeface = Typeface.create(
            Typeface.SERIF,
            if (bold) Typeface.BOLD else Typeface.NORMAL
        )
        t.setTextColor(Color.parseColor(color))
        return t
    }

    internal fun cellText(
        s: String,
        size: Float,
        color: String,
        bold: Boolean
    ): TextView {
        val t = label(s, size, bold)
        t.gravity = Gravity.CENTER
        t.setTextColor(Color.parseColor(color))
        return t
    }

    internal fun wrap(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            0,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            1f
        )
    }

    internal fun round(color: String, r: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(Color.parseColor(color))
        g.cornerRadius = dp(r).toFloat()
        return g
    }

    internal fun softGradient(
        radiusDp: Int,
        top: String,
        bottom: String,
        edge: String? = null
    ): GradientDrawable {
        val g = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor(top),
                Color.parseColor(bottom)
            )
        )
        g.cornerRadius = dp(radiusDp).toFloat()
        if (edge != null) {
            g.setStroke(dp(1), Color.parseColor(edge))
        }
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
            navBox.background = softGradient(
                30,
                p.navTop,
                p.navBot,
                p.navEdge
            )
        }
        show(cur)
    }

    internal fun engraved(
        tint: Int,
        radiusDp: Int = 14
    ): Drawable {
        val top: String
        val bottom: String
        val edge: String

        when (tint) {
            0 -> {
                top = "#F1EBDD"
                bottom = "#FBF8F0"
                edge = "#D8CCB4"
            }
            1 -> {
                top = "#EEE7D8"
                bottom = "#FAF7EF"
                edge = "#D7CBB3"
            }
            2 -> {
                top = "#E8E3D5"
                bottom = "#F8F5ED"
                edge = "#D2C7AE"
            }
            3 -> {
                top = "#E9E5D8"
                bottom = "#F8F5ED"
                edge = "#D5CBB6"
            }
            else -> {
                top = "#E7E2D6"
                bottom = "#F7F4EC"
                edge = "#D4CBB8"
            }
        }

        val r = dp(radiusDp).toFloat()

        val highlight = GradientDrawable()
        highlight.setColor(Color.WHITE)
        highlight.cornerRadius = r

        val body = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor(top),
                Color.parseColor(bottom)
            )
        )
        body.cornerRadius = r
        body.setStroke(dp(1), Color.parseColor(edge))

        val innerShadow = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.argb(32, 100, 91, 65),
                Color.TRANSPARENT
            )
        )
        innerShadow.cornerRadii = floatArrayOf(
            r, r, r, r,
            0f, 0f, 0f, 0f
        )

        val layers = LayerDrawable(
            arrayOf<Drawable>(
                highlight,
                body,
                innerShadow
            )
        )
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

    internal fun styleButton(
        v: TextView,
        tint: Int,
        radiusDp: Int = 14
    ) {
        v.background = engraved(tint, radiusDp)
        v.setTextColor(Color.parseColor("#555943"))
        v.setShadowLayer(1f, 0f, 1f, Color.WHITE)
        v.setAllCaps(false)
        v.elevation = 0f
        v.stateListAnimator = null
    }

    internal fun lunarText(y: Int, m: Int, d: Int): String {
        if (Build.VERSION.SDK_INT < 24) {
            return "음력 정보 없음"
        }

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
        return raw
            .removePrefix("[완료] ")
            .removeSuffix("|done")
    }

    // "시|분|제목|알림코드" 형태인지 확인
    internal fun isTimed(raw: String): Boolean {
        val p = raw.split("|")
        return p.size >= 3 &&
            p[0].trim().toIntOrNull() != null &&
            p[1].trim().toIntOrNull() != null
    }

    internal fun markDone(raw: String): String {
        val base = undone(raw)

        return if (isTimed(base)) {
            if (base.split("|").size >= 4) {
                "$base|done"
            } else {
                "$base||done"
            }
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

    // 달력 칸에 표시할 일정 제목
    internal fun eventTitleForCalendar(raw: String): String {
        val core = undone(raw)

        if (isTimed(core)) {
            val p = core.split("|")
            return p.getOrNull(2)?.trim().orEmpty()
        }
        return core.trim()
    }

    // 달력 일정 제목 표시: 여러 개면 첫 제목 +N
    internal fun eventTitleTag(
        text: String,
        count: Int
    ): View {
        val displayText = if (count > 1) {
            "$text +${count - 1}"
        } else {
            text
        }

        val tv = label(displayText, 8f, true)
        tv.gravity = Gravity.CENTER
        tv.setTextColor(Color.parseColor("#555943"))
        tv.maxLines = 1
        tv.ellipsize = TextUtils.TruncateAt.END
        tv.background = round("#E9E5D2", 6)
        tv.setPadding(
            dp(3),
            dp(2),
            dp(3),
            dp(2)
        )
        tv.maxWidth = dp(64)
        return tv
    }

    internal fun cancelAlarmsOf(
        y: Int,
        m: Int,
        d: Int,
        raw: String
    ) {
        val core = undone(raw)
        if (!isTimed(core)) return

        val p = core.split("|")
        val h = p[0].trim().toInt()
        val mi = p[1].trim().toInt()

        if (p.size > 3) {
            for (cd in p[3].split(",")) {
                val off = cd.toIntOrNull() ?: continue
                try {
                    Scheduler.cancel(
                        this,
                        y,
                        m,
                        d,
                        h,
                        mi,
                        off
                    )
                } catch (_: Exception) {
                }
            }
        }
    }

    internal fun shiftDay(
        y: Int,
        m: Int,
        d: Int,
        delta: Int
    ): Triple<Int, Int, Int> {
        val c = Calendar.getInstance()
        c.set(y, m - 1, d, 12, 0, 0)
        c.add(Calendar.DAY_OF_MONTH, delta)

        return Triple(
            c.get(Calendar.YEAR),
            c.get(Calendar.MONTH) + 1,
            c.get(Calendar.DAY_OF_MONTH)
        )
    }

    internal fun weekdayKo(
        y: Int,
        m: Int,
        d: Int
    ): String {
        val c = Calendar.getInstance()
        c.set(y, m - 1, d, 12, 0, 0)

        val names = arrayOf(
            "일", "월", "화", "수", "목", "금", "토"
        )
        return names[c.get(Calendar.DAY_OF_WEEK) - 1]
    }

    // 일정 하나를 다른 날짜로 옮김
    // 알림도 새 날짜로 다시 예약하고 미완료로 되돌림
    internal fun moveEvent(
        y: Int,
        m: Int,
        d: Int,
        index: Int,
        delta: Int
    ): Boolean {
        val list = Scheduler.loadEvents(
            this, y, m, d
        ).toMutableList()

        if (index !in list.indices) return false

        val item = list.removeAt(index)
        val base = undone(item)
        val t = shiftDay(y, m, d, delta)

        val target = Scheduler.loadEvents(
            this,
            t.first,
            t.second,
            t.third
        ).toMutableList()

        if (isTimed(base)) {
            val p = base.split("|")
            val h = p[0].trim().
