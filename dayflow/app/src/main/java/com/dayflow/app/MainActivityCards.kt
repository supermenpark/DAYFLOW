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

// ───────── 카드 ─────────

internal fun MainActivity.card(): LinearLayout {
    val c = LinearLayout(this)
    c.orientation = LinearLayout.VERTICAL
    c.background = softGradient(22, "#FCF8E8", "#EDE5C6", "#F0E8C4")
    c.elevation = dp(5).toFloat()
    c.setPadding(dp(16), dp(14), dp(16), dp(14))
    return c
}

internal fun MainActivity.addCard(root: LinearLayout, v: View, bottom: Int) {
    val lp = LinearLayout.LayoutParams(-1, -2)
    lp.setMargins(dp(12), 0, dp(12), dp(bottom))
    root.addView(v, lp)
}

internal fun MainActivity.weatherIcon(text: String): String {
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
internal fun MainActivity.weatherCard(): View {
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
internal fun MainActivity.fortuneHeroCard(): View {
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

internal fun MainActivity.todayFocusCard(): View {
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

internal fun MainActivity.upcomingCard(): View {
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

internal fun MainActivity.briefCard(): View {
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
