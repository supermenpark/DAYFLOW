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

internal fun MainActivity.nestedActionButton(title: String, subtitle: String, tint: Int, onClick: () -> Unit): LinearLayout {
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

internal fun MainActivity.buildDayHubContent(box: LinearLayout, y: Int, m: Int, d: Int) {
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

internal fun MainActivity.buildMemoFrameContent(box: LinearLayout, y: Int, m: Int, d: Int) {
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

internal fun MainActivity.buildMusicFrameContent(box: LinearLayout) {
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

internal fun MainActivity.buildMyFrameContent(box: LinearLayout) {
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

internal fun MainActivity.addPanelItem(parent: LinearLayout, text: String, onClick: () -> Unit) {
    val tv = label(text, 13f, true)
    tv.setTextColor(Color.parseColor("#454438"))
    tv.setPadding(dp(6), dp(9), dp(6), dp(9))
    tv.setOnClickListener { onClick() }
    parent.addView(tv, LinearLayout.LayoutParams(-1, -2))
}
