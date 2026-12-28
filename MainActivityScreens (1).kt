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

// ───────── 고급스러운 금빛 테두리 스타일 ─────────

// 금빛 그라데이션 테두리 + 크림색 면 (움직이지 않아서 가볍고 선명해요)
internal fun MainActivity.luxBackground(radiusDp: Int, tone: Int = 0): Drawable {
    val r = dp(radiusDp).toFloat()

    val outer = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(Color.parseColor("#EBD38E"), Color.parseColor("#A98332"))
    )
    outer.cornerRadius = r

    val t = if (tone < 0) 0 else tone % 3
    val top = when (t) {
        0 -> "#FFFDF6"
        1 -> "#FFFBEF"
        else -> "#FDFAF0"
    }
    val bottom = when (t) {
        0 -> "#F3EAD3"
        1 -> "#F1E7CC"
        else -> "#EFE6D0"
    }

    val inner = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(Color.parseColor(top), Color.parseColor(bottom))
    )
    val inset = (1.5f * resources.displayMetrics.density).toInt()
    inner.cornerRadius = if (r - inset > 0f) r - inset else 0f

    val layers = LayerDrawable(arrayOf<Drawable>(outer, inner))
    layers.setLayerInset(1, inset, inset, inset, inset)
    return layers
}

// 밝은 샴페인색 동그라미 + 아이콘.
// 테두리는 가는 금빛이 한 바퀴씩 계속 돌아요 (칸마다 속도가 조금씩 달라요)
internal fun MainActivity.luxBadge(icon: String, sizeDp: Int, tone: Int = 0): TextView {
    val t = if (tone < 0) 0 else tone % 3
    val c1 = when (t) {
        0 -> "#FFFBEA"
        1 -> "#FFF8E2"
        else -> "#FDF7E4"
    }
    val c2 = when (t) {
        0 -> "#F1E3BC"
        1 -> "#EFDFB3"
        else -> "#EEE1BE"
    }
    val body = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(Color.parseColor(c1), Color.parseColor(c2))
    )
    body.shape = GradientDrawable.OVAL

    // 반지름을 크기의 절반으로 주면 테두리가 완전한 원이 돼요
    val period = 3000L + t * 450L

    val v = TextView(this)
    v.text = icon
    v.textSize = sizeDp * 0.42f
    v.gravity = Gravity.CENTER
    v.includeFontPadding = false
    v.setPadding(dp(2), dp(2), dp(2), dp(2))
    // 이모티콘은 자체 색으로 나오고, ＋ 같은 글자 아이콘은 진한 올리브색으로 나와요
    v.setTextColor(Color.parseColor("#5A5430"))
    v.background = goldBorder(body, sizeDp / 2, 1.8f, period, false)
    return v
}

// "📝 메모장" → ("📝", "메모장"), 아이콘이 없으면 ("", 원래 글)
internal fun splitIcon(title: String): Pair<String, String> {
    if (title.isEmpty()) return Pair("", title)
    val cp = title.codePointAt(0)
    if (cp < 0x2000) return Pair("", title)

    var end = Character.charCount(cp)
    while (end < title.length && title[end] == '\uFE0F') end++

    return Pair(title.substring(0, end), title.substring(end).trim())
}

// 제목 + 금빛 가는 선
internal fun MainActivity.luxSectionTitle(text: String): LinearLayout {
    val row = LinearLayout(this)
    row.orientation = LinearLayout.HORIZONTAL
    row.gravity = Gravity.CENTER_VERTICAL
    row.setPadding(dp(2), dp(16), dp(2), dp(8))

    row.addView(serif(text, 14f, true, "#5A5430"))

    val line = View(this)
    line.setBackgroundColor(Color.parseColor("#DCC98F"))
    val lp = LinearLayout.LayoutParams(0, 2, 1f)
    lp.leftMargin = dp(10)
    row.addView(line, lp)
    return row
}

internal fun MainActivity.nestedActionButton(title: String, subtitle: String, tint: Int, onClick: () -> Unit): LinearLayout {
    val row = LinearLayout(this)
    row.orientation = LinearLayout.HORIZONTAL
    row.gravity = Gravity.CENTER_VERTICAL
    row.background = luxBackground(14, tint)
    row.setPadding(dp(12), dp(11), dp(12), dp(11))
    row.stateListAnimator = null
    row.elevation = dp(2).toFloat()

    val parts = splitIcon(title)
    val icon = parts.first
    val text = parts.second

    if (icon.isNotEmpty()) {
        val blp = LinearLayout.LayoutParams(dp(40), dp(40))
        blp.rightMargin = dp(12)
        row.addView(luxBadge(icon, 40, tint), blp)
    }

    val col = LinearLayout(this)
    col.orientation = LinearLayout.VERTICAL

    val t = label(text, 14.5f, true)
    t.setTextColor(Color.parseColor("#3F4128"))
    col.addView(t)

    if (subtitle.isNotEmpty()) {
        val s = label(subtitle, 11.5f, false)
        s.setTextColor(Color.parseColor("#8A8470"))
        s.setPadding(0, dp(3), 0, 0)
        col.addView(s)
    }

    row.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

    val chevron = label("›", 22f, false)
    chevron.setTextColor(Color.parseColor("#B08A3C"))
    chevron.setPadding(dp(8), 0, dp(2), 0)
    row.addView(chevron)

    row.setOnClickListener { onClick() }
    return row
}

// 날짜 화면의 '전체 메뉴' 한 칸
internal class HubTile(
    val icon: String,
    val title: String,
    val sub: String,
    val tint: Int,
    val action: () -> Unit
)

internal fun MainActivity.luxTile(tile: HubTile): LinearLayout {
    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    box.gravity = Gravity.CENTER
    box.background = luxBackground(16, tile.tint)
    box.setPadding(dp(8), dp(12), dp(8), dp(10))
    box.stateListAnimator = null
    box.elevation = dp(2).toFloat()

    box.addView(luxBadge(tile.icon, 46, tile.tint), LinearLayout.LayoutParams(dp(46), dp(46)))

    val t = label(tile.title, 13.5f, true)
    t.setTextColor(Color.parseColor("#3F4128"))
    t.gravity = Gravity.CENTER
    t.setPadding(0, dp(7), 0, 0)
    box.addView(t)

    val s = label(tile.sub, 10.5f, false)
    s.setTextColor(Color.parseColor("#8A8470"))
    s.gravity = Gravity.CENTER
    s.setPadding(0, dp(2), 0, 0)
    s.maxLines = 1
    s.ellipsize = TextUtils.TruncateAt.END
    box.addView(s)

    box.setOnClickListener { tile.action() }
    return box
}

internal fun MainActivity.addTileGrid(box: LinearLayout, tiles: List<HubTile>) {
    var i = 0
    while (i < tiles.size) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL

        for (k in 0..1) {
            val idx = i + k
            val lp = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f)
            lp.setMargins(dp(4), dp(4), dp(4), dp(4))
            if (idx < tiles.size) {
                row.addView(luxTile(tiles[idx]), lp)
            } else {
                row.addView(View(this), lp)
            }
        }

        box.addView(row, LinearLayout.LayoutParams(-1, -2))
        i += 2
    }
}// ───────── 날짜 화면 틀 ─────────

internal fun MainActivity.buildNestedFrame(y: Int, m: Int, d: Int): View {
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

// ───────── 날짜를 눌렀을 때: 하루 요약 + 전체 메뉴 ─────────

internal fun MainActivity.buildDayHubContent(box: LinearLayout, y: Int, m: Int, d: Int) {
    val holiday = CalData.holidayOf(y, m, d)
    val dday = Extra.ddayGet(this, y, m, d)
    val events = Scheduler.loadEvents(this, y, m, d)
    val wText = Weather.detail(this, y, m, d)
    val fScore = Fortune.score(y, m, d, 0)
    val lText = lunarText(y, m, d)

    val shopCount = ShopLinks.count(this, y, m, d)
    val hasCapsule = (y * 10000 + m * 100 + d) in Capsule.dateKeys(this)
    val memo = Scheduler.getMemo(this, y, m, d)

    val meta = StringBuilder()
    meta.append("🌙 $lText")
    meta.append("\n${weatherIcon(wText)} $wText · 운세 ${fScore}점")
    if (holiday != null) meta.append("\n🎉 공휴일: $holiday")
    if (dday != null) meta.append("\n📌 D-day: $dday")
    if (hasCapsule) meta.append("\n💌 이 날 열리는 타임캡슐이 있어요")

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

    // ── 전체 메뉴: 메모·음악·MY·쇼핑·타임캡슐·공유·상세를 이 화면 안에서 바로 ──
    box.addView(luxSectionTitle("전체 메뉴"))

    val tiles = listOf(
        HubTile(
            "📝", "메모장",
            if (memo.isBlank()) "새 메모 쓰기" else "메모 있음",
            1
        ) { openNestedDay(y, m, d, "memo", "memo_view") },

        HubTile("🎤", "말로 추가", "음성 일정·알람", 2) { startVoice() },

        HubTile("🎵", "음악", "플레이어", 0) { openNestedDay(y, m, d, "music", "player") },

        HubTile("👤", "MY 설정", "알림·테마·백업", 1) { openNestedDay(y, m, d, "my", null) },

        HubTile(
            "🛒", "쇼핑",
            if (shopCount > 0) "품목 ${shopCount}개" else "링크·도착 알림",
            2
        ) {
            // 품목을 저장하거나 지우면 이 화면도 바로 바뀌어요
            ShopLinks.onChanged = { show(0) }
            ShopLinks.show(this, y, m, d)
        },

        HubTile(
            "💌", "타임캡슐",
            if (hasCapsule) "이 날 캡슐 있음" else "미래의 나에게",
            0
        ) { Capsule.list(this) },

        HubTile("📤", "공유", "이 날 기록 보내기", 1) { shareDay(y, m, d) },

        HubTile("📋", "상세", "알림 시간·자세히", 2) { openDayEditor(y, m, d) }
    )

    addTileGrid(box, tiles)
}internal fun MainActivity.buildMemoFrameContent(box: LinearLayout, y: Int, m: Int, d: Int) {
    val isSubActive = nestedSubAction == "memo_view"

    if (!isSubActive) {
        box.addView(luxSectionTitle("메모 메뉴"))

        val b2 = nestedActionButton("📝 메모장", "메모 작성 및 목록 보기", 1) {
            nestedSubAction = "memo_view"
            show(0)
        }
        box.addView(b2, LinearLayout.LayoutParams(-1, -2))

        val b1 = nestedActionButton("📌 이 날짜 상세 보기", "${y}년 ${m}월 ${d}일 일정과 기록 열기", 0) {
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

internal fun MainActivity.buildMusicFrameContent(box: LinearLayout) {
    box.addView(luxSectionTitle("음악 메뉴"))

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

internal fun MainActivity.buildMyFrameContent(box: LinearLayout) {
    box.addView(luxSectionTitle("MY 메뉴"))

    val menus = arrayOf(
        Pair("🔔 알림 · 알람음 · 진동", "alarm"),
        Pair("🎂 생일 · 날씨 지역", "info"),
        Pair("📌 D-day 관리", "dday"),
        Pair("💾 백업 · 홈 배너", "data"),
        Pair("🎨 테마", "style"),
        Pair("🔒 앱 잠금", "lock")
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
            panel.background = luxBackground(14, 1)
            panel.setPadding(dp(12), dp(6), dp(12), dp(6))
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
                addPanelItem(panel, "🎨 테마: ${themeSummary()}") { pickTheme() }

            } else if (key == "lock") {
                val lockText = if (lockEnabled()) "켜짐" else "꺼짐"
                addPanelItem(panel, "🔒 앱 잠금: $lockText") { toggleLock() }
                val fingerText = if (fingerAvailable()) "사용 가능" else "PIN만 사용"
                addPanelItem(panel, "👆 지문 해제: $fingerText") {
                    Toast.makeText(this, "지문은 휴대폰 설정에서 등록해요. 지문이 안 되면 PIN을 입력해요.", Toast.LENGTH_LONG).show()
                }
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
                addPanelItem(panel, "🔎 자동복구 상태 확인") {
                    AlertDialog.Builder(this)
                        .setTitle("자동복구 상태")
                        .setMessage(DataMirror.status(this))
                        .setPositiveButton("확인", null)
                        .show()
                }
                addPanelItem(panel, "📥 백업 파일 골라서 불러오기") {
                    pickBackupFile()
                }

                addPanelItem(panel, "🖼 홈 배너 사진 선택") {
                    val i = Intent(Intent.ACTION_GET_CONTENT)
                    i.type = "image/*"
                    startActivityForResult(i, MainActivity.REQ_PICK_BANNER)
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

// 펼친 메뉴 안의 한 줄 (금빛 구분선 + › 표시)
internal fun MainActivity.addPanelItem(parent: LinearLayout, text: String, onClick: () -> Unit) {
    val row = LinearLayout(this)
    row.orientation = LinearLayout.HORIZONTAL
    row.gravity = Gravity.CENTER_VERTICAL
    row.setPadding(dp(6), dp(11), dp(6), dp(11))

    val tv = label(text, 13.5f, true)
    tv.setTextColor(Color.parseColor("#3F4128"))
    row.addView(tv, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

    val chevron = label("›", 20f, false)
    chevron.setTextColor(Color.parseColor("#B08A3C"))
    row.addView(chevron)

    row.setOnClickListener { onClick() }
    parent.addView(row, LinearLayout.LayoutParams(-1, -2))

    val line = View(this)
    line.setBackgroundColor(Color.parseColor("#E6DAB4"))
    parent.addView(line, LinearLayout.LayoutParams(-1, 2))
}