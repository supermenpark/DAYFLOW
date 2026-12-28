package com.dayflow.app

import android.app.Activity
import com.dayflow.app.LuxAlert as AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

class DayActivity : Activity() {

    private var y = 0
    private var m = 0
    private var d = 0

    private var eventYear = 0
    private var eventMonth = 0
    private var eventDay = 0

    // 방금 추가한 일정 위치
    private var highlightIdx = -1

    private lateinit var eventBox: LinearLayout
    private lateinit var eventDateLabel: TextView
    private lateinit var titleInput: EditText
    private lateinit var hourInput: EditText
    private lateinit var minInput: EditText
    private lateinit var memoInput: EditText
    private lateinit var chkSame: CheckBox
    private lateinit var chkDay1: CheckBox
    private lateinit var chkDay2: CheckBox
    private lateinit var musicInfo: TextView

    private val ink = "#413D35"
    private val sub = "#77735F"
    private val olive = "#696548"
    private val gold = "#B69A54"
    private val paper = "#FFFDF6"
    private val page = "#EFE6BE"

    private fun dp(v: Int): Int {
        return (v * resources.displayMetrics.density).toInt()
    }

    private fun label(
        s: String,
        size: Float,
        bold: Boolean,
        color: String
    ): TextView {
        return TextView(this).apply {
            text = s
            textSize = size
            setTextColor(Color.parseColor(color))
            if (bold) setTypeface(null, Typeface.BOLD)
        }
    }

    private fun round(
        color: String,
        radius: Int
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(color))
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun frame(
        color: String,
        stroke: String,
        radius: Int
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(color))
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), Color.parseColor(stroke))
        }
    }

    private fun card(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = frame(paper, "#D8CEAA", 18)
            elevation = dp(3).toFloat()
            setPadding(
                dp(16),
                dp(14),
                dp(16),
                dp(14)
            )
        }
    }

    private fun addCard(
        root: LinearLayout,
        view: View
    ) {
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.setMargins(
            dp(14),
            0,
            dp(14),
            dp(12)
        )
        root.addView(view, lp)
    }

    private fun cardTitle(
        symbol: String,
        title: String
    ): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL

        val icon = label(
            symbol,
            19f,
            false,
            gold
        )

        val text = label(
            title,
            17f,
            true,
            ink
        )

        val lp = LinearLayout.LayoutParams(-2, -2)
        lp.leftMargin = dp(8)

        row.addView(icon)
        row.addView(text, lp)

        return row
    }

    private fun serif(
        text: String,
        size: Float,
        bold: Boolean,
        color: String
    ): TextView {
        return label(
            text,
            size,
            bold,
            color
        ).apply {
            typeface = Typeface.create(
                "serif",
                if (bold) Typeface.BOLD else Typeface.NORMAL
            )
        }
    }

    private fun lux(
        radius: Int,
        unused: Int
    ): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#F8F0D9"),
                Color.parseColor("#D8C38A")
            )
        ).apply {
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), Color.parseColor("#B69A54"))
        }
    }

    private fun styleInput(
        edit: EditText,
        hint: String
    ) {
        edit.hint = hint
        edit.textSize = 14f
        edit.setTextColor(Color.parseColor(ink))
        edit.setHintTextColor(Color.parseColor("#AAA38E"))
        edit.background = frame(
            "#FFFEF9",
            "#D8CBA6",
            10
        )
        edit.setPadding(
            dp(10),
            dp(9),
            dp(10),
            dp(9)
        )
    }

    private fun styleCheck(
        check: CheckBox,
        text: String
    ) {
        check.text = text
        check.textSize = 12f
        check.setTextColor(Color.parseColor(ink))
        check.buttonTintList =
            android.content.res.ColorStateList.valueOf(
                Color.parseColor(olive)
            )
    }

    private fun button(
        text: String,
        style: Int
    ): TextView {
        val colors = when (style) {
            1 -> intArrayOf(
                Color.parseColor("#777A51"),
                Color.parseColor("#55583A")
            )
            2 -> intArrayOf(
                Color.parseColor("#B8AE91"),
                Color.parseColor("#81775D")
            )
            else -> intArrayOf(
                Color.parseColor("#A99A68"),
                Color.parseColor("#74653F")
            )
        }

        return TextView(this).apply {
            this.text = text
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                colors
            ).apply {
                cornerRadius = dp(12).toFloat()
                setStroke(
                    dp(1),
                    Color.parseColor("#C8B47C")
                )
            }
            elevation = dp(2).toFloat()
            setPadding(
                dp(10),
                dp(13),
                dp(10),
                dp(13)
            )
        }
    }

    // 날짜별 음악 저장 위치
    private fun musicPrefs() =
        getSharedPreferences(
            "dayflow_memo_music",
            Context.MODE_PRIVATE
        )

    private fun musicKey(): String {
        return "${y}_${m}_${d}"
    }

    // 저장된 음악 불러오기
    private fun loadMemoMusic(): Pair<String, String>? {
        val raw = musicPrefs().getString(
            musicKey(),
            null
        ) ?: return null

        val parts = raw.split("\n", limit = 2)

        if (parts.size < 2 || parts[1].isBlank()) {
            return null
        }

        return Pair(parts[0], parts[1])
    }

    // 음악 저장
    private fun saveMemoMusic(
        title: String,
        uri: String
    ) {
        musicPrefs().edit()
            .putString(
                musicKey(),
                title + "\n" + uri
            )
            .apply()

        showMemoMusic()
    }

    // 음악 표시 갱신
    private fun showMemoMusic() {
        val selected = loadMemoMusic()

        musicInfo.text = if (selected == null) {
            "아직 연결된 음악이 없어요."
        } else {
            "🎵 ${selected.first}"
        }
    }

    // 기존 플레이리스트에서 휴대폰 음악 선택
    private fun selectMemoMusic() {
        val raw = getSharedPreferences(
            "dayflow_music",
            Context.MODE_PRIVATE
        ).getString("list", "") ?: ""

        val titles = ArrayList<String>()
        val uris = ArrayList<String>()

        for (line in raw.split("\n")) {
            if (line.isBlank()) continue

            val p = line.split("|")
            if (p.size < 2) continue

            val title = p[0].trim()
            val uri = p[1].trim()

            if (uri.startsWith("content://")) {
                titles.add(title)
                uris.add(uri.replace("%7C", "|"))
            }
        }

        if (titles.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("내 음악")
                .setMessage(
                    "저장된 휴대폰 음악이 없어요.\n\n" +
                    "음악 메뉴에서 '폰 음악 파일 담기'를 눌러 " +
                    "먼저 음악을 추가해 주세요."
                )
                .setPositiveButton("확인", null)
                .show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle("메모에 연결할 음악 선택")
            .setItems(titles.toTypedArray()) { _, which ->
                saveMemoMusic(
                    titles[which],
                    uris[which]
                )

                Toast.makeText(
                    this,
                    "메모에 음악이 연결됐어요.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton("취소", null)
            .show()
    }

    // 날짜별 음악 카드
    private fun buildMusicCard(root: LinearLayout) {
        val mc = card()

        mc.addView(
            cardTitle("🎵", "메모 음악")
        )

        musicInfo = label(
            "아직 연결된 음악이 없어요.",
            14f,
            false,
            sub
        )

        musicInfo.setPadding(
            0,
            dp(4),
            0,
            dp(12)
        )

        mc.addView(musicInfo)

        val pick = button(
            "내 음악 목록에서 선택",
            0
        )

        pick.setOnClickListener {
            selectMemoMusic()
        }

        mc.addView(pick)

        val play = button(
            "▶  연결된 음악 재생",
            1
        )

        val plp = LinearLayout.LayoutParams(-1, -2)
        plp.setMargins(0, dp(8), 0, 0)

        mc.addView(play, plp)

        play.setOnClickListener {
            val selected = loadMemoMusic()

            if (selected == null) {
                Toast.makeText(
                    this,
                    "먼저 음악을 연결해 주세요.",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                val ok = LocalMusic.play(
                    this,
                    selected.second
                )

                if (!ok) {
                    Toast.makeText(
                        this,
                        "음악을 재생할 앱이 없어요.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        val unlink = button(
            "음악 연결 해제",
            2
        )

        val ulp = LinearLayout.LayoutParams(-1, -2)
        ulp.setMargins(0, dp(8), 0, 0)

        mc.addView(unlink, ulp)

        unlink.setOnClickListener {
            musicPrefs().edit()
                .remove(musicKey())
                .apply()

            showMemoMusic()

            Toast.makeText(
                this,
                "음악 연결을 해제했어요.",
                Toast.LENGTH_SHORT
            ).show()
        }

        showMemoMusic()
        addCard(root, mc)
    }    private fun daysInMonth(
        year: Int,
        month: Int
    ): Int {
        val calendar = Calendar.getInstance()
        calendar.clear()
        calendar.set(year, month - 1, 1)
        return calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    // 일정 날짜 표시
    private fun updateEventDateLabel() {
        eventDateLabel.text =
            "일정 날짜  ${eventYear}년 ${eventMonth}월 ${eventDay}일"
    }

    // 년·월·일 스크롤 날짜 선택
    private fun showEventDatePicker() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(12), dp(8), dp(12))
        }

        val yearPicker = NumberPicker(this).apply {
            minValue = 1920
            maxValue = 2100
            value = eventYear.coerceIn(1920, 2100)
            wrapSelectorWheel = false
        }

        val monthPicker = NumberPicker(this).apply {
            minValue = 1
            maxValue = 12
            value = eventMonth.coerceIn(1, 12)
            wrapSelectorWheel = true
        }

        val dayPicker = NumberPicker(this).apply {
            minValue = 1
            maxValue = daysInMonth(eventYear, eventMonth)
            value = eventDay.coerceIn(1, maxValue)
            wrapSelectorWheel = true
        }

        fun refreshDayRange() {
            val maxDay = daysInMonth(
                yearPicker.value,
                monthPicker.value
            )

            dayPicker.maxValue = maxDay

            if (dayPicker.value > maxDay) {
                dayPicker.value = maxDay
            }
        }

        yearPicker.setOnValueChangedListener { _, _, _ ->
            refreshDayRange()
        }

        monthPicker.setOnValueChangedListener { _, _, _ ->
            refreshDayRange()
        }

        container.addView(
            yearPicker,
            LinearLayout.LayoutParams(0, dp(150), 1.2f)
        )

        container.addView(
            label("년", 14f, true, ink)
        )

        container.addView(
            monthPicker,
            LinearLayout.LayoutParams(0, dp(150), 1f)
        )

        container.addView(
            label("월", 14f, true, ink)
        )

        container.addView(
            dayPicker,
            LinearLayout.LayoutParams(0, dp(150), 1f)
        )

        container.addView(
            label("일", 14f, true, ink)
        )

        AlertDialog.Builder(this)
            .setTitle("일정 날짜 선택")
            .setView(container)
            .setPositiveButton("선택") { _, _ ->

                eventYear = yearPicker.value
                eventMonth = monthPicker.value
                eventDay = dayPicker.value

                updateEventDateLabel()
                showEvents()
            }
            .setNegativeButton("취소", null)
            .show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        y = intent.getIntExtra("y", 2026)
        m = intent.getIntExtra("m", 1)
        d = intent.getIntExtra("d", 1)

        eventYear = y
        eventMonth = m
        eventDay = d

        window.statusBarColor =
            Color.parseColor("#6E7048")

        val scroll = ScrollView(this)

        scroll.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#EFE6BE"),
                Color.parseColor("#CFCB92"),
                Color.parseColor("#9A9C60")
            )
        )

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL

        scroll.addView(
            root,
            android.view.ViewGroup.LayoutParams(-1, -2)
        )

        val calendar = Calendar.getInstance()
        calendar.set(y, m - 1, d, 12, 0, 0)

        val names = arrayOf(
            "일", "월", "화", "수", "목", "금", "토"
        )

        val dow = names[
            calendar.get(Calendar.DAY_OF_WEEK) - 1
        ]

        val lunar = CalData.lunarOf(y, m, d)

        // 올리브 그라데이션 헤더
        val header = LinearLayout(this)
        header.orientation = LinearLayout.VERTICAL

        val headerBg = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#8E905A"),
                Color.parseColor("#55582F")
            )
        )

        val radius = dp(28).toFloat()

        headerBg.cornerRadii = floatArrayOf(
            0f, 0f,
            0f, 0f,
            radius, radius,
            radius, radius
        )

        header.background = headerBg

        header.setPadding(
            dp(18),
            dp(36),
            dp(18),
            dp(40)
        )

        val back = label(
            "‹ 달력으로",
            14f,
            true,
            ink
        )

        back.background = lux(12, 0)

        back.setPadding(
            dp(14),
            dp(7),
            dp(14),
            dp(7)
        )

        back.elevation = dp(2).toFloat()

        back.setOnClickListener {
            finish()
        }

        val backLp = LinearLayout.LayoutParams(-2, -2)
        backLp.bottomMargin = dp(14)

        header.addView(back, backLp)

        val sb = StringBuilder(
            y.toString() + "년  ·  음력 "
        )

        if (lunar[2] == 1) {
            sb.append("윤")
        }

        sb.append(lunar[0])
            .append("월 ")
            .append(lunar[1])
            .append("일")

        val holiday = CalData.holidayOf(y, m, d)

        if (holiday != null) {
            sb.append("  ·  ").append(holiday)
        }

        val term = CalData.termOf(m, d)

        if (term != null) {
            sb.append("  ·  ").append(term)
        }

        // 날짜 골드 프레임
        val plate = LinearLayout(this)
        plate.orientation = LinearLayout.VERTICAL

        plate.setPadding(
            dp(20),
            dp(10),
            dp(20),
            dp(12)
        )

        plate.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#B8A36B"),
                Color.parseColor("#6C603B")
            )
        ).apply {
            cornerRadius = dp(20).toFloat()
            setStroke(
                dp(2),
                Color.parseColor("#E8D39A")
            )
        }

        plate.addView(
            serif(
                "${m}월 ${d}일 ${dow}요일",
                26f,
                true,
                "#FFE9A6"
            )
        )

        plate.addView(
            label(
                sb.toString(),
                13f,
                false,
                "#F6EFD0"
            )
        )

        header.addView(plate)

        root.addView(
            header,
            LinearLayout.LayoutParams(-1, -2)
        )

        val spacer = View(this)

        root.addView(
            spacer,
            LinearLayout.LayoutParams(-1, dp(12))
        )

        // 운세 및 날씨 카드
        val fc = card()

        val fr = LinearLayout(this)
        fr.orientation = LinearLayout.HORIZONTAL
        fr.gravity = Gravity.CENTER_VERTICAL

        val fl = LinearLayout(this)
        fl.orientation = LinearLayout.VERTICAL

        fl.addView(
            label(
                "오늘의 운세",
                13f,
                false,
                sub
            )
        )

        fl.addView(
            label(
                Fortune.message(y, m, d),
                14f,
                false,
                ink
            )
        )

        fr.addView(
            fl,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        fr.addView(
            serif(
                Fortune.score(y, m, d, 0).toString() + "점",
                28f,
                true,
                "#9A7424"
            )
        )

        fc.addView(fr)

        val dt = label(
            "금전 " + Fortune.score(y, m, d, 1) +
                "   사업 " + Fortune.score(y, m, d, 2) +
                "   애정 " + Fortune.score(y, m, d, 3) +
                "   건강 " + Fortune.score(y, m, d, 4) +
                "\n행운의 숫자 " + Fortune.lucky(y, m, d),
            13f,
            false,
            sub
        )

        dt.setPadding(0, dp(8), 0, 0)
        fc.addView(dt)

        val wl = label(
            "☀ " + Weather.detail(this, y, m, d),
            14f,
            false,
            olive
        )

        wl.setPadding(0, dp(8), 0, 0)
        fc.addView(wl)

        addCard(root, fc)

        // 일정 카드
        val ec = card()

        ec.addView(
            cardTitle("🗓", "일정")
        )

        val eventDateRow = LinearLayout(this)
        eventDateRow.orientation = LinearLayout.HORIZONTAL
        eventDateRow.gravity = Gravity.CENTER_VERTICAL
        eventDateRow.setPadding(0, dp(10), 0, dp(8))

        eventDateLabel = label(
            "",
            14f,
            true,
            olive
        )

        eventDateRow.addView(
            eventDateLabel,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        val dateButton = button("날짜 변경", 2)

        dateButton.setOnClickListener {
            showEventDatePicker()
        }

        eventDateRow.addView(
            dateButton,
            LinearLayout.LayoutParams(dp(100), -2)
        )

        ec.addView(eventDateRow)
        updateEventDateLabel()

        eventBox = LinearLayout(this)
        eventBox.orientation = LinearLayout.VERTICAL

        ec.addView(eventBox)

        val timeRow = LinearLayout(this)
        timeRow.orientation = LinearLayout.HORIZONTAL
        timeRow.gravity = Gravity.CENTER_VERTICAL
        timeRow.setPadding(0, dp(8), 0, 0)

        hourInput = EditText(this)
        styleInput(hourInput, "시")
        hourInput.gravity = Gravity.CENTER
        hourInput.inputType =
            InputType.TYPE_CLASS_NUMBER

        timeRow.addView(
            hourInput,
            LinearLayout.LayoutParams(dp(60), -2)
        )

        timeRow.addView(
            label("  :  ", 16f, true, ink)
        )

        minInput = EditText(this)
        styleInput(minInput, "분")
        minInput.gravity = Gravity.CENTER
        minInput.inputType =
            InputType.TYPE_CLASS_NUMBER

        timeRow.addView(
            minInput,
            LinearLayout.LayoutParams(dp(60), -2)
        )

        titleInput = EditText(this)
        styleInput(titleInput, "일정 제목")
        titleInput.setSingleLine(true)

        val titleLp = LinearLayout.LayoutParams(0, -2, 1f)
        titleLp.leftMargin = dp(10)

        timeRow.addView(titleInput, titleLp)
        ec.addView(timeRow)

        val chkRow = LinearLayout(this)
        chkRow.orientation = LinearLayout.HORIZONTAL
        chkRow.setPadding(0, dp(6), 0, dp(6))

        chkSame = CheckBox(this)
        styleCheck(chkSame, "당일")
        chkSame.isChecked = true
        chkRow.addView(chkSame)

        chkDay1 = CheckBox(this)
        styleCheck(chkDay1, "하루 전")
        chkRow.addView(chkDay1)

        chkDay2 = CheckBox(this)
        styleCheck(chkDay2, "이틀 전")
        chkRow.addView(chkDay2)

        ec.addView(chkRow)

        val addEv = button(
            "일정 추가 + 알림 예약",
            0
        )

        addEv.setOnClickListener {
            addEvent()
        }

        ec.addView(addEv)
        addCard(root, ec)        // 메모 카드
        val mc = card()

        mc.addView(
            cardTitle("📝", "메모")
        )

        memoInput = EditText(this)
        styleInput(memoInput, "이 날의 메모")
        memoInput.minLines = 4
        memoInput.gravity = Gravity.TOP

        memoInput.background = frame(
            "#FFF8DC",
            "#DCC98F",
            12
        )

        memoInput.setPadding(
            dp(12),
            dp(12),
            dp(12),
            dp(12)
        )

        memoInput.setText(
            Scheduler.getMemo(this, y, m, d)
        )

        val memoLp = LinearLayout.LayoutParams(-1, -2)

        memoLp.setMargins(
            0,
            dp(2),
            0,
            dp(10)
        )

        mc.addView(memoInput, memoLp)

        val save = button("메모 저장", 1)

        save.setOnClickListener {
            Scheduler.setMemo(
                this,
                y,
                m,
                d,
                memoInput.text.toString().trim()
            )

            Toast.makeText(
                this,
                "메모 저장됨",
                Toast.LENGTH_SHORT
            ).show()

            finish()
        }

        mc.addView(save)
        addCard(root, mc)

        // 날짜별 음악 연결 카드
        buildMusicCard(root)

        val bottomSpace = View(this)

        root.addView(
            bottomSpace,
            LinearLayout.LayoutParams(-1, dp(24))
        )

        setContentView(scroll)

        showEvents()
    }

    // 일정 추가 및 알림 예약
    private fun addEvent() {

        val h = hourInput.text.toString()
            .trim()
            .toIntOrNull()

        val mi = minInput.text.toString()
            .trim()
            .toIntOrNull()

        val title = titleInput.text.toString()
            .trim()
            .replace("|", " ")
            .replace("\n", " ")

        if (
            h == null || mi == null ||
            h !in 0..23 ||
            mi !in 0..59
        ) {
            Toast.makeText(
                this,
                "시(0-23)와 분(0-59)을 입력하세요",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (title.isEmpty()) {
            Toast.makeText(
                this,
                "일정 제목을 입력하세요",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val codes = ArrayList<String>()

        if (chkSame.isChecked) codes.add("0")
        if (chkDay1.isChecked) codes.add("1")
        if (chkDay2.isChecked) codes.add("2")

        if (codes.isEmpty()) {
            Toast.makeText(
                this,
                "알림 날짜를 하나 이상 선택해 주세요.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        // 실제 날짜 유효성 검사
        val eventCalendar = Calendar.getInstance().apply {
            isLenient = false
        }

        try {
            eventCalendar.clear()
            eventCalendar.set(
                eventYear,
                eventMonth - 1,
                eventDay,
                h,
                mi,
                0
            )
            eventCalendar.getTimeInMillis()
        } catch (_: Exception) {
            Toast.makeText(
                this,
                "일정 날짜를 다시 확인해 주세요.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        // 같은 날짜·시간·제목의 중복 일정 방지
        val list = Scheduler.loadEvents(
            this,
            eventYear,
            eventMonth,
            eventDay
        )

        val duplicate = list.any { raw ->
            val p = raw.split("|")
            p.size >= 3 &&
                p[0] == h.toString() &&
                p[1] == mi.toString() &&
                p[2] == title
        }

        if (duplicate) {
            Toast.makeText(
                this,
                "이미 등록된 일정이에요.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val eventText = h.toString() +
            "|" + mi +
            "|" + title +
            "|" + codes.joinToString(",")

        // 먼저 일정 저장
        list.add(eventText)

        Scheduler.saveEvents(
            this,
            eventYear,
            eventMonth,
            eventDay,
            list
        )

        // 저장 후 선택한 알림 예약
        var scheduledCount = 0

        for (code in codes) {
            val off = code.toIntOrNull() ?: continue

            if (
                Scheduler.schedule(
                    this,
                    eventYear,
                    eventMonth,
                    eventDay,
                    h,
                    mi,
                    off,
                    title
                )
            ) {
                scheduledCount++
            }
        }

        hourInput.setText("")
        minInput.setText("")
        titleInput.setText("")

        showEvents()

        val message = when {
            scheduledCount == codes.size ->
                "일정 저장 및 알림 예약 완료"

            scheduledCount > 0 ->
                "일정은 저장됐고 일부 알림만 예약됐어요."

            else ->
                "일정은 저장됐지만 알림 예약 시간이 지났거나 권한을 확인해야 해요."
        }

        Toast.makeText(
            this,
            message,
            Toast.LENGTH_LONG
        ).show()
    }

    // 일정 목록 표시
    private fun showEvents() {

        eventBox.removeAllViews()

        val events = Scheduler.loadEvents(
            this,
            eventYear,
            eventMonth,
            eventDay
        )

        val countLabel = label(
            "등록된 일정 ${events.size}건",
            13f,
            true,
            olive
        )

        countLabel.setPadding(
            0,
            dp(6),
            0,
            dp(6)
        )

        eventBox.addView(countLabel)

        if (events.isEmpty()) {
            val none = label(
                "등록된 일정이 없어요",
                14f,
                false,
                sub
            )

            none.setPadding(
                0,
                dp(6),
                0,
                dp(6)
            )

            eventBox.addView(none)
        }

        for (i in events.indices) {

            val parts = events[i].split("|")

            if (parts.size < 3) continue

            val hh = parts[0].toIntOrNull() ?: 0
            val mm = parts[1].toIntOrNull() ?: 0

            val codes = if (parts.size > 3) {
                parts[3]
            } else {
                ""
            }

            val notifications = ArrayList<String>()

            for (cd in codes.split(",")) {
                when (cd.trim()) {
                    "0" -> notifications.add("당일")
                    "1" -> notifications.add("하루 전")
                    "2" -> notifications.add("이틀 전")
                }
            }

            var line = "● " +
                String.format("%02d:%02d", hh, mm) +
                "  " + parts[2]

            if (notifications.isNotEmpty()) {
                line += "\n    알림 " +
                    notifications.joinToString(", ")
            }

            line += "\n    길게 누르면 삭제"

            val tv = label(
                line,
                15f,
                false,
                ink
            )

            tv.background = frame(
                "#FBF5E2",
                "#E0CF9C",
                10
            )

            tv.setPadding(
                dp(12),
                dp(10),
                dp(12),
                dp(10)
            )

            val index = i

            tv.setOnLongClickListener {
                confirmRemoveEvent(index)
                true
            }

            val lp = LinearLayout.LayoutParams(-1, -2)

            lp.setMargins(
                0,
                dp(4),
                0,
                dp(4)
            )

            eventBox.addView(tv, lp)
        }
    }

    // 일정 삭제 확인
    private fun confirmRemoveEvent(idx: Int) {
        AlertDialog.Builder(this)
            .setTitle("일정 삭제")
            .setMessage("이 일정과 예약된 알림을 삭제할까요?")
            .setPositiveButton("삭제") { _, _ ->
                removeEvent(idx)
            }
            .setNegativeButton("취소", null)
            .show()
    }

    // 일정 삭제 및 예약 알림 취소
    private fun removeEvent(idx: Int) {

        val cur = Scheduler.loadEvents(
            this,
            eventYear,
            eventMonth,
            eventDay
        )

        if (idx !in cur.indices) return

        val parts = cur[idx].split("|")

        if (parts.size > 3) {

            val h = parts[0].toIntOrNull() ?: 0
            val mi = parts[1].toIntOrNull() ?: 0

            for (cd in parts[3].split(",")) {

                val off = cd.trim().toIntOrNull() ?: continue

                if (off !in 0..2) continue

                Scheduler.cancel(
                    this,
                    eventYear,
                    eventMonth,
                    eventDay,
                    h,
                    mi,
                    off
                )
            }
        }

        cur.removeAt(idx)

        Scheduler.saveEvents(
            this,
            eventYear,
            eventMonth,
            eventDay,
            cur
        )

        showEvents()

        Toast.makeText(
            this,
            "일정이 삭제됐어요.",
            Toast.LENGTH_SHORT
        ).show()
    }

    // 화면을 벗어날 때 데이터 백업 동기화
    override fun onStop() {
        try {
            DataMirror.saveIfReady(this)
        } catch (_: Throwable) {
        }

        super.onStop()
    }
}