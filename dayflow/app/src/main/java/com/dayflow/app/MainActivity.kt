package com.dayflow.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

class DayActivity : Activity() {

    private var y = 0
    private var m = 0
    private var d = 0

    private lateinit var eventBox: LinearLayout
    private lateinit var titleInput: EditText
    private lateinit var hourInput: EditText
    private lateinit var minInput: EditText
    private lateinit var memoInput: EditText
    private lateinit var chkSame: CheckBox
    private lateinit var chkDay1: CheckBox
    private lateinit var chkDay2: CheckBox
    private lateinit var musicInfo: TextView
    private lateinit var repeatHint: TextView

    // 홈과 같은 올리브 · 금빛 색
    private val ink = "#3F4128"
    private val sub = "#8A8470"
    private val gold = "#C9A24A"

    // 반복: 0 안 함, 1 매일, 2 매주, 3 매월, 4 매년
    private var repeatMode = 0
    private val repeatNames = arrayOf("안 함", "매일", "매주", "매월", "매년")
    private val repeatCounts = intArrayOf(1, 30, 26, 12, 5)
    private val repeatChips = ArrayList<TextView>()

    private fun repeatSummary(mode: Int): String {
        return when (mode) {
            1 -> "매일 · 30일간"
            2 -> "매주 · 26주간"
            3 -> "매월 · 12개월간"
            4 -> "매년 · 5년간"
            else -> ""
        }
    }

    private fun dp(v: Int): Int {
        return (v * resources.displayMetrics.density).toInt()
    }

    private fun label(
        s: String,
        size: Float,
        bold: Boolean,
        color: String
    ): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.setTextColor(Color.parseColor(color))
        if (bold) t.setTypeface(null, Typeface.BOLD)
        return t
    }

    private fun serif(
        s: String,
        size: Float,
        bold: Boolean,
        color: String
    ): TextView {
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

    private fun round(color: String, r: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(Color.parseColor(color))
        g.cornerRadius = dp(r).toFloat()
        return g
    }

    // 색 면 + 가는 테두리
    private fun frame(fill: String, stroke: String, r: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(Color.parseColor(fill))
        g.cornerRadius = dp(r).toFloat()
        g.setStroke(dp(1), Color.parseColor(stroke))
        return g
    }

    // 금빛 그라데이션 테두리 + 크림색 면
    private fun lux(radiusDp: Int, tone: Int = 0): Drawable {
        val r = dp(radiusDp).toFloat()

        val outer = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#EBD38E"), Color.parseColor("#A98332"))
        )
        outer.cornerRadius = r

        val top = if (tone == 0) "#FFFDF6" else "#FFFBEF"
        val bottom = if (tone == 0) "#F3EAD3" else "#F1E7CC"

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

    // 밝은 샴페인색 동그라미 + 아이콘, 금빛 테두리가 한 바퀴씩 돌아요
    private fun badge(icon: String, sizeDp: Int, period: Long): TextView {
        val body = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#FFFBEA"), Color.parseColor("#F1E3BC"))
        )
        body.shape = GradientDrawable.OVAL

        val v = TextView(this)
        v.text = icon
        v.textSize = sizeDp * 0.42f
        v.gravity = Gravity.CENTER
        v.includeFontPadding = false
        v.setPadding(dp(2), dp(2), dp(2), dp(2))
        v.setTextColor(Color.parseColor("#5A5430"))
        v.background = GoldBorderDrawable(
            body,
            dp(sizeDp / 2).toFloat(),
            1.8f * resources.displayMetrics.density,
            period,
            false
        )
        return v
    }

    private var badgeCount = 0

    // 방금 추가한 일정 위치 (목록에서 금빛으로 강조)
    private var highlightIdx = -1

    // 카드 제목 줄: 움직이는 금빛 뱃지 + 제목
    private fun cardTitle(icon: String, text: String): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL
        row.setPadding(0, 0, 0, dp(8))

        badgeCount++
        val period = 2800L + (badgeCount % 4) * 450L
        val lp = LinearLayout.LayoutParams(dp(36), dp(36))
        lp.rightMargin = dp(10)
        row.addView(badge(icon, 36, period), lp)

        row.addView(serif(text, 17f, true, ink))
        return row
    }

    private fun card(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = lux(18, 0)
        c.elevation = dp(3).toFloat()
        c.setPadding(dp(16), dp(14), dp(16), dp(14))
        return c
    }

    private fun addCard(root: LinearLayout, c: View) {
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.setMargins(dp(14), 0, dp(14), dp(12))
        root.addView(c, lp)
    }

    // kind 0: 올리브 금빛 버튼, 1: 크림색 버튼, 2: 연한 버튼
    private fun button(text: String, kind: Int = 0): TextView {
        val b = TextView(this)
        b.text = text
        b.textSize = 15f
        b.setTypeface(null, Typeface.BOLD)
        b.gravity = Gravity.CENTER
        b.setPadding(0, dp(13), 0, dp(13))
        b.elevation = dp(2).toFloat()

        if (kind == 0) {
            val g = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#8E905A"), Color.parseColor("#565832"))
            )
            g.cornerRadius = dp(14).toFloat()
            g.setStroke((1.5f * resources.displayMetrics.density).toInt(), Color.parseColor(gold))
            b.background = g
            b.setTextColor(Color.parseColor("#FFF1C2"))
        } else if (kind == 1) {
            b.background = lux(14, 0)
            b.setTextColor(Color.parseColor(ink))
        } else {
            b.background = frame("#F6F0DC", "#DCC98F", 14)
            b.setTextColor(Color.parseColor(sub))
        }
        return b
    }

    // 입력칸: 크림색 둥근 칸 + 금빛 가는 테두리
    private fun styleInput(e: EditText, hint: String) {
        e.hint = hint
        e.textSize = 15f
        e.setTextColor(Color.parseColor(ink))
        e.setHintTextColor(Color.parseColor("#A7A092"))
        e.background = frame("#FFFBEF", "#DCC98F", 10)
        e.setPadding(dp(10), dp(9), dp(10), dp(9))
    }

    private fun styleCheck(c: CheckBox, text: String) {
        c.text = text
        c.setTextColor(Color.parseColor(ink))
        c.buttonTintList = ColorStateList.valueOf(Color.parseColor("#6E7048"))
    }

    private fun alertName(code: String): String {
        return when (code) {
            "0" -> "당일"
            "1" -> "하루 전"
            "2" -> "이틀 전"
            else -> ""
        }
    }

    // 반복 선택 칩 색을 현재 선택에 맞게 다시 칠함
    private fun refreshRepeatChips() {
        for (i in repeatChips.indices) {
            val chip = repeatChips[i]
            if (i == repeatMode) {
                val g = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(Color.parseColor("#8E905A"), Color.parseColor("#565832"))
                )
                g.cornerRadius = dp(10).toFloat()
                g.setStroke(dp(1), Color.parseColor(gold))
                chip.background = g
                chip.setTextColor(Color.parseColor("#FFF1C2"))
            } else {
                chip.background = frame("#FBF5E2", "#DCC98F", 10)
                chip.setTextColor(Color.parseColor(ink))
            }
        }
        if (::repeatHint.isInitialized) {
            repeatHint.text = if (repeatMode == 0) {
                "한 번만 등록돼요"
            } else {
                "🔁 " + repeatSummary(repeatMode) + " 등록돼요"
            }
        }
    }

    // 반복할 때 i번째 날짜 (처음 날짜에서 매번 다시 계산해서, 31일 같은 날짜도 정확해요)
    private fun occurrence(i: Int): Triple<Int, Int, Int> {
        val c = Calendar.getInstance()
        c.set(y, m - 1, d, 12, 0, 0)
        when (repeatMode) {
            1 -> c.add(Calendar.DAY_OF_MONTH, i)
            2 -> c.add(Calendar.DAY_OF_MONTH, 7 * i)
            3 -> c.add(Calendar.MONTH, i)
            4 -> c.add(Calendar.YEAR, i)
        }
        return Triple(
            c.get(Calendar.YEAR),
            c.get(Calendar.MONTH) + 1,
            c.get(Calendar.DAY_OF_MONTH)
        )
    }

    // 알림 시각이 아직 오지 않았을 때만 예약해요 (지난 시각은 예약하지 않아요)
    private fun scheduleIfFuture(
        yy: Int,
        mm: Int,
        dd: Int,
        h: Int,
        mi: Int,
        code: Int,
        title: String
    ) {
        val t = Calendar.getInstance()
        t.set(yy, mm - 1, dd, h, mi, 0)
        t.add(Calendar.DAY_OF_MONTH, -code)
        if (t.timeInMillis > System.currentTimeMillis()) {
            try {
                Scheduler.schedule(this, yy, mm, dd, h, mi, code, title)
            } catch (_: Exception) {
            }
        }
    }

    // 알림 권한이 꺼져 있으면 알려주고 설정 화면으로 연결
    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) return
        if (checkSelfPermission("android.permission.POST_NOTIFICATIONS") ==
            PackageManager.PERMISSION_GRANTED
        ) return

        AlertDialog.Builder(this)
            .setTitle("🔔 알림이 꺼져 있어요")
            .setMessage(
                "알림을 허용해야 일정 시간에 알려드릴 수 있어요.\n" +
                    "설정에서 DAYFLOW 알림을 켜 주세요."
            )
            .setPositiveButton("설정 열기") { _, _ ->
                val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                i.putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                try {
                    startActivity(i)
                } catch (_: Exception) {
                }
            }
            .setNegativeButton("나중에", null)
            .show()
    }

    // 일정 등록 직후 가운데 뜨는 금빛 확인 팝업
    private fun showSaved(
        h: Int,
        mi: Int,
        title: String,
        codes: List<String>,
        mode: Int
    ) {
        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.gravity = Gravity.CENTER_HORIZONTAL
        box.background = lux(22, 0)
        box.setPadding(dp(20), dp(22), dp(20), dp(18))

        box.addView(badge("⏰", 64, 2600L), LinearLayout.LayoutParams(dp(64), dp(64)))

        val head = serif("일정이 등록됐어요", 19f, true, ink)
        head.setPadding(0, dp(12), 0, dp(4))
        head.gravity = Gravity.CENTER
        box.addView(head)

        val line = serif(
            String.format("%02d:%02d  %s", h, mi, title),
            22f,
            true,
            "#8A6A1E"
        )
        line.gravity = Gravity.CENTER
        box.addView(line)

        if (mode > 0) {
            val rep = label("🔁 " + repeatSummary(mode), 13.5f, true, "#6F6A52")
            rep.gravity = Gravity.CENTER
            rep.setPadding(0, dp(6), 0, 0)
            box.addView(rep)
        }

        val info = LinearLayout(this)
        info.orientation = LinearLayout.VERTICAL
        info.background = frame("#FFFBEF", "#DCC98F", 12)
        info.setPadding(dp(14), dp(10), dp(14), dp(10))

        if (codes.isEmpty()) {
            info.addView(label("알림 없이 일정만 저장했어요.", 13.5f, false, sub))
        } else {
            for (code in codes) {
                val off = code.toIntOrNull() ?: continue
                val c = Calendar.getInstance()
                c.set(y, m - 1, d, 12, 0, 0)
                c.add(Calendar.DAY_OF_MONTH, -off)
                val text = "🔔 " + (c.get(Calendar.MONTH) + 1) + "월 " +
                    c.get(Calendar.DAY_OF_MONTH) + "일 " +
                    String.format("%02d:%02d", h, mi) +
                    "  (" + alertName(code) + ")"
                val tv = label(text, 14f, true, ink)
                tv.setPadding(0, dp(3), 0, dp(3))
                info.addView(tv)
            }
        }

        val ilp = LinearLayout.LayoutParams(-1, -2)
        ilp.topMargin = dp(14)
        box.addView(info, ilp)

        val ok = button("확인", 0)
        val olp = LinearLayout.LayoutParams(-1, -2)
        olp.topMargin = dp(14)
        box.addView(ok, olp)

        val dlg = AlertDialog.Builder(this).setView(box).create()
        dlg.window?.setBackgroundDrawable(
            android.graphics.drawable.ColorDrawable(Color.TRANSPARENT)
        )
        ok.setOnClickListener {
            dlg.dismiss()
            if (codes.isNotEmpty()) checkNotificationPermission()
        }
        dlg.show()
    }

    // 날짜별 음악 저장 위치
    private fun musicPrefs() =
        getSharedPreferences("dayflow_memo_music", Context.MODE_PRIVATE)

    private fun musicKey(): String {
        return "${y}_${m}_${d}"
    }    // 저장된 음악 제목과 주소 불러오기
    private fun loadMemoMusic(): Pair<String, String>? {
        val raw = musicPrefs().getString(musicKey(), null) ?: return null
        val parts = raw.split("\n", limit = 2)
        if (parts.size < 2) return null
        if (parts[1].isBlank()) return null
        return Pair(parts[0], parts[1])
    }

    // 선택한 음악을 해당 날짜에 저장
    private fun saveMemoMusic(title: String, uri: String) {
        musicPrefs().edit()
            .putString(musicKey(), title + "\n" + uri)
            .apply()
        showMemoMusic()
    }

    // 메모 음악 표시 갱신
    private fun showMemoMusic() {
        val selected = loadMemoMusic()
        if (selected == null) {
            musicInfo.text = "아직 연결된 음악이 없어요."
        } else {
            musicInfo.text = "🎵 ${selected.first}"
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

            // 휴대폰에 저장된 음악만 선택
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
                saveMemoMusic(titles[which], uris[which])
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

        mc.addView(cardTitle("🎵", "메모 음악"))

        musicInfo = label(
            "아직 연결된 음악이 없어요.",
            14f,
            false,
            sub
        )
        musicInfo.setPadding(0, dp(2), 0, dp(12))
        mc.addView(musicInfo)

        val pick = button("내 음악 목록에서 선택", 0)
        pick.setOnClickListener {
            selectMemoMusic()
        }
        mc.addView(pick)

        val play = button("▶  연결된 음악 재생", 0)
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
                val ok = LocalMusic.play(this, selected.second)
                if (!ok) {
                    Toast.makeText(
                        this,
                        "음악을 재생할 앱이 없어요.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        val unlink = button("음악 연결 해제", 2)
        val ulp = LinearLayout.LayoutParams(-1, -2)
        ulp.setMargins(0, dp(8), 0, 0)
        mc.addView(unlink, ulp)

        unlink.setOnClickListener {
            musicPrefs().edit().remove(musicKey()).apply()
            showMemoMusic()
            Toast.makeText(
                this,
                "음악 연결을 해제했어요.",
                Toast.LENGTH_SHORT
            ).show()
        }

        showMemoMusic()
        addCard(root, mc)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        y = intent.getIntExtra("y", 2026)
        m = intent.getIntExtra("m", 1)
        d = intent.getIntExtra("d", 1)

        // 맨 위 상태 표시줄도 머리 색과 이어지게
        window.statusBarColor = Color.parseColor("#6E7048")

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
        scroll.addView(root)

        val c = Calendar.getInstance()
        c.set(y, m - 1, d, 12, 0, 0)

        val names = arrayOf("일", "월", "화", "수", "목", "금", "토")
        val dow = names[c.get(Calendar.DAY_OF_WEEK) - 1]
        val l = CalData.lunarOf(y, m, d)

        // ── 머리: 올리브 그라데이션 + 금빛이 도는 날짜 틀 ──
        val header = LinearLayout(this)
        header.orientation = LinearLayout.VERTICAL
        val hr = dp(28).toFloat()
        val hbg = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#8E905A"),
                Color.parseColor("#55582F")
            )
        )
        hbg.cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, hr, hr, hr, hr)
        header.background = hbg
        header.setPadding(dp(18), dp(36), dp(18), dp(40))

        val back = label("‹ 달력으로", 14f, true, ink)
        back.background = lux(12, 0)
        back.setPadding(dp(14), dp(7), dp(14), dp(7))
        back.elevation = dp(2).toFloat()
        back.setOnClickListener { finish() }
        val blp = LinearLayout.LayoutParams(-2, -2)
        blp.bottomMargin = dp(14)
        header.addView(back, blp)

        val sb = StringBuilder(y.toString() + "년  ·  음력 ")
        if (l[2] == 1) sb.append("윤")
        sb.append(l[0]).append("월 ").append(l[1]).append("일")

        val h = CalData.holidayOf(y, m, d)
        if (h != null) sb.append("  ·  ").append(h)

        val t = CalData.termOf(m, d)
        if (t != null) sb.append("  ·  ").append(t)

        val plate = LinearLayout(this)
        plate.orientation = LinearLayout.VERTICAL
        plate.setPadding(dp(20), dp(10), dp(20), dp(12))
        plate.background = GoldBorderDrawable(
            round("#B3202414", 20),
            dp(20).toFloat(),
            3f * resources.displayMetrics.density,
            3600L,
            true
        )
        plate.addView(
            serif(
                m.toString() + "월 " + d + "일 " + dow + "요일",
                26f,
                true,
                "#FFE9A6"
            )
        )
        plate.addView(label(sb.toString(), 13f, false, "#F6EFD0"))
        header.addView(plate, LinearLayout.LayoutParams(-2, -2))

        root.addView(header, LinearLayout.LayoutParams(-1, -2))

        val spacer = View(this)
        root.addView(spacer, LinearLayout.LayoutParams(-1, dp(-20)))

        // ── 운세 · 날씨 카드 ──
        val fc = card()
        val fr = LinearLayout(this)
        fr.orientation = LinearLayout.HORIZONTAL
        fr.gravity = Gravity.CENTER_VERTICAL

        val fl = LinearLayout(this)
        fl.orientation = LinearLayout.VERTICAL
        fl.addView(label("재미로 보는 오늘의 운세", 13f, false, sub))
        fl.addView(
            label(Fortune.message(y, m, d), 14f, false, ink)
        )

        fr.addView(fl, LinearLayout.LayoutParams(0, -2, 1f))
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
            "#6F6A52"
        )
        dt.setPadding(0, dp(8), 0, 0)
        fc.addView(dt)

        val wl = label(
            "☀ " + Weather.detail(this, y, m, d),
            14f,
            false,
            "#5F6B34"
        )
        wl.setPadding(0, dp(8), 0, 0)
        fc.addView(wl)
        addCard(root, fc)

        // ── 일정 카드 ──
        val ec = card()
        ec.addView(cardTitle("🗓", "일정"))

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
        hourInput.inputType = InputType.TYPE_CLASS_NUMBER
        timeRow.addView(hourInput, LinearLayout.LayoutParams(dp(60), -2))

        timeRow.addView(label("  :  ", 16f, true, ink))

        minInput = EditText(this)
        styleInput(minInput, "분")
        minInput.gravity = Gravity.CENTER
        minInput.inputType = InputType.TYPE_CLASS_NUMBER
        timeRow.addView(minInput, LinearLayout.LayoutParams(dp(60), -2))

        titleInput = EditText(this)
        styleInput(titleInput, "일정 제목")
        titleInput.setSingleLine(true)
        val tlp = LinearLayout.LayoutParams(0, -2, 1f)
        tlp.leftMargin = dp(10)
        timeRow.addView(titleInput, tlp)
        ec.addView(timeRow)

        val chkRow = LinearLayout(this)
        chkRow.orientation = LinearLayout.HORIZONTAL
        chkRow.setPadding(0, dp(6), 0, dp(2))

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

        // ── 반복 선택 ──
        val repTitle = label("🔁 반복", 12.5f, true, ink)
        repTitle.setPadding(dp(2), dp(4), 0, dp(6))
        ec.addView(repTitle)

        val repRow = LinearLayout(this)
        repRow.orientation = LinearLayout.HORIZONTAL

        repeatChips.clear()
        for (i in repeatNames.indices) {
            val chip = TextView(this)
            chip.text = repeatNames[i]
            chip.textSize = 12.5f
            chip.setTypeface(null, Typeface.BOLD)
            chip.gravity = Gravity.CENTER
            chip.setPadding(0, dp(9), 0, dp(9))
            chip.setOnClickListener {
                repeatMode = i
                refreshRepeatChips()
            }
            repeatChips.add(chip)

            val clp = LinearLayout.LayoutParams(0, -2, 1f)
            clp.setMargins(dp(2), 0, dp(2), 0)
            repRow.addView(chip, clp)
        }
        ec.addView(repRow)

        repeatHint = label("한 번만 등록돼요", 11.5f, false, sub)
        repeatHint.setPadding(dp(4), dp(6), 0, dp(10))
        ec.addView(repeatHint)
        refreshRepeatChips()

        val addEv = button("일정 추가 + 알림 예약", 0)
        addEv.setOnClickListener { addEvent() }
        ec.addView(addEv)

        addCard(root, ec)

        // ── 메모 카드 ──
        val mc = card()
        mc.addView(cardTitle("📝", "메모"))

        memoInput = EditText(this)
        styleInput(memoInput, "이 날의 메모")
        memoInput.minLines = 4
        memoInput.gravity = Gravity.TOP
        memoInput.background = frame("#FFF8DC", "#DCC98F", 12)
        memoInput.setPadding(
            dp(12), dp(12), dp(12), dp(12)
        )
        memoInput.setText(Scheduler.getMemo(this, y, m, d))

        val mlp = LinearLayout.LayoutParams(-1, -2)
        mlp.setMargins(0, dp(2), 0, dp(10))
        mc.addView(memoInput, mlp)

        val save = button("메모 저장", 0)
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
            // 저장하면 이전 화면(메모 목록)으로 돌아감
            finish()
        }
        mc.addView(save)
        addCard(root, mc)

        // 날짜별 음악 연결 카드
        buildMusicCard(root)

        val pad = View(this)
        root.addView(pad, LinearLayout.LayoutParams(-1, dp(20)))

        setContentView(scroll)
        showEvents()
    }    // ───────── 일정 추가 (반복 포함) ─────────

    private fun addEvent() {
        val h = hourInput.text.toString().trim().toIntOrNull()
        val mi = minInput.text.toString().trim().toIntOrNull()

        val title = titleInput.text.toString()
            .trim()
            .replace("|", " ")
            .replace("\n", " ")

        if (
            h == null || mi == null ||
            h < 0 || h > 23 ||
            mi < 0 || mi > 59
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

        val raw = h.toString() + "|" + mi + "|" + title + "|" + codes.joinToString(",")
        val count = repeatCounts[repeatMode]

        for (i in 0 until count) {
            val o = occurrence(i)
            val list = Scheduler.loadEvents(this, o.first, o.second, o.third).toMutableList()
            list.add(raw)
            Scheduler.saveEvents(this, o.first, o.second, o.third, list)

            for (code in codes) {
                scheduleIfFuture(o.first, o.second, o.third, h, mi, code.toInt(), title)
            }
        }

        // 방금 추가한 일정을 목록에서 강조
        val today = Scheduler.loadEvents(this, y, m, d)
        highlightIdx = today.size - 1

        val usedMode = repeatMode

        hourInput.setText("")
        minInput.setText("")
        titleInput.setText("")
        repeatMode = 0
        refreshRepeatChips()

        showEvents()
        showSaved(h, mi, title, codes, usedMode)
    }

    // ───────── 일정 목록 ─────────

    private fun showEvents() {
        eventBox.removeAllViews()

        val events = Scheduler.loadEvents(this, y, m, d)

        if (events.isEmpty()) {
            val none = label(
                "등록된 일정이 없어요",
                14f,
                false,
                "#A7A092"
            )
            none.setPadding(0, dp(6), 0, dp(6))
            eventBox.addView(none)
        }

        var shownCount = 0

        for (i in events.indices) {
            val parts = events[i].split("|")
            if (parts.size < 3) continue
            shownCount++

            val hh = parts[0].toIntOrNull() ?: 0
            val mm = parts[1].toIntOrNull() ?: 0
            val codes = if (parts.size > 3) parts[3] else ""
            val isDoneEvent = events[i].endsWith("|done")

            val an = ArrayList<String>()
            for (cd in codes.split(",")) {
                val nm = alertName(cd)
                if (nm.isNotEmpty()) an.add(nm)
            }

            val isNew = i == highlightIdx

            val row = LinearLayout(this)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.setPadding(dp(10), dp(10), dp(12), dp(10))
            row.elevation = dp(2).toFloat()

            if (isNew) {
                // 방금 추가한 일정은 금빛 테두리가 돌아요
                row.background = GoldBorderDrawable(
                    round("#FFFBEF", 14),
                    dp(14).toFloat(),
                    2f * resources.displayMetrics.density,
                    2600L,
                    false
                )
            } else {
                row.background = lux(14, 1)
            }

            val lp0 = LinearLayout.LayoutParams(dp(38), dp(38))
            lp0.rightMargin = dp(10)
            row.addView(badge(if (isDoneEvent) "✓" else "⏰", 38, 3000L + (i % 4) * 400L), lp0)

            val col = LinearLayout(this)
            col.orientation = LinearLayout.VERTICAL

            val top = LinearLayout(this)
            top.orientation = LinearLayout.HORIZONTAL
            top.gravity = Gravity.CENTER_VERTICAL

            top.addView(
                serif(
                    String.format("%02d:%02d", hh, mm),
                    17f,
                    true,
                    if (isDoneEvent) "#A7A092" else "#8A6A1E"
                )
            )

            val ttl = label("   " + parts[2], 15f, true, if (isDoneEvent) "#A7A092" else ink)
            ttl.maxLines = 2
            top.addView(ttl, LinearLayout.LayoutParams(0, -2, 1f))

            if (isNew) {
                val chip = label("NEW", 10.5f, true, "#FFF1C2")
                chip.background = round("#8E905A", 8)
                chip.setPadding(dp(7), dp(2), dp(7), dp(2))
                top.addView(chip)
            }
            col.addView(top)

            val alertLine = if (an.isNotEmpty()) {
                "🔔 알림  " + an.joinToString(" · ")
            } else {
                "알림 없음"
            }
            val al = label(alertLine, 12.5f, false, if (an.isNotEmpty()) "#8A6A1E" else sub)
            al.setPadding(0, dp(3), 0, 0)
            col.addView(al)

            row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))

            val idx = i
            row.setOnClickListener { eventMenu(idx) }
            row.setOnLongClickListener {
                eventMenu(idx)
                true
            }

            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.setMargins(0, dp(5), 0, dp(5))
            eventBox.addView(row, lp)
        }

        if (shownCount > 0) {
            val hint = label("일정을 누르면 수정·삭제할 수 있어요", 11.5f, false, sub)
            hint.setPadding(dp(4), dp(4), 0, 0)
            eventBox.addView(hint)
        }
    }

    // 일정을 누르면 나오는 메뉴
    private fun eventMenu(idx: Int) {
        val cur = Scheduler.loadEvents(this, y, m, d)
        if (idx !in cur.indices) return
        val p = cur[idx].split("|")
        val name = if (p.size > 2) p[2] else "일정"

        val items = arrayOf<CharSequence>("✏️ 수정하기", "🗑 삭제하기")
        AlertDialog.Builder(this)
            .setTitle(name)
            .setItems(items) { _, which ->
                if (which == 0) {
                    showEditDialog(idx)
                } else {
                    askDelete(idx)
                }
            }
            .setNegativeButton("닫기", null)
            .show()
    }

    // ───────── 일정 수정 ─────────

    private fun showEditDialog(idx: Int) {
        val cur = Scheduler.loadEvents(this, y, m, d).toMutableList()
        if (idx !in cur.indices) return
        val raw = cur[idx]
        val p = raw.split("|")
        if (p.size < 3) return

        val oldH = p[0].toIntOrNull() ?: 0
        val oldM = p[1].toIntOrNull() ?: 0
        val codes = if (p.size > 3) p[3] else ""
        val done = raw.endsWith("|done")

        val box = LinearLayout(this)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(dp(20), dp(12), dp(20), dp(4))

        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL

        val hEdit = EditText(this)
        styleInput(hEdit, "시")
        hEdit.gravity = Gravity.CENTER
        hEdit.inputType = InputType.TYPE_CLASS_NUMBER
        hEdit.setText(oldH.toString())
        row.addView(hEdit, LinearLayout.LayoutParams(dp(64), -2))

        row.addView(label("  :  ", 16f, true, ink))

        val mEdit = EditText(this)
        styleInput(mEdit, "분")
        mEdit.gravity = Gravity.CENTER
        mEdit.inputType = InputType.TYPE_CLASS_NUMBER
        mEdit.setText(oldM.toString())
        row.addView(mEdit, LinearLayout.LayoutParams(dp(64), -2))
        box.addView(row)

        val tEdit = EditText(this)
        styleInput(tEdit, "일정 제목")
        tEdit.setSingleLine(true)
        tEdit.setText(p[2])
        val tlp = LinearLayout.LayoutParams(-1, -2)
        tlp.topMargin = dp(10)
        box.addView(tEdit, tlp)

        val note = label("이 날의 이 일정만 바뀌어요", 11.5f, false, sub)
        note.setPadding(dp(4), dp(8), 0, 0)
        box.addView(note)

        AlertDialog.Builder(this)
            .setTitle("일정 수정")
            .setView(box)
            .setPositiveButton("저장") { _, _ ->
                val nh = hEdit.text.toString().trim().toIntOrNull()
                val nm = mEdit.text.toString().trim().toIntOrNull()
                val nt = tEdit.text.toString().trim()
                    .replace("|", " ")
                    .replace("\n", " ")

                if (nh == null || nm == null || nh < 0 || nh > 23 || nm < 0 || nm > 59) {
                    Toast.makeText(this, "시(0-23)와 분(0-59)을 입력하세요", Toast.LENGTH_SHORT).show()
                } else if (nt.isEmpty()) {
                    Toast.makeText(this, "일정 제목을 입력하세요", Toast.LENGTH_SHORT).show()
                } else {
                    // 옛 알림 취소
                    for (cd in codes.split(",")) {
                        val off = cd.toIntOrNull() ?: continue
                        try {
                            Scheduler.cancel(this, y, m, d, oldH, oldM, off)
                        } catch (_: Exception) {
                        }
                    }

                    val newRaw = nh.toString() + "|" + nm + "|" + nt + "|" + codes +
                        (if (done) "|done" else "")
                    val latest = Scheduler.loadEvents(this, y, m, d).toMutableList()
                    if (idx in latest.indices) {
                        latest[idx] = newRaw
                        Scheduler.saveEvents(this, y, m, d, latest)
                    }

                    // 새 알림 예약 (완료한 일정은 예약하지 않아요)
                    if (!done) {
                        for (cd in codes.split(",")) {
                            val off = cd.toIntOrNull() ?: continue
                            scheduleIfFuture(y, m, d, nh, nm, off, nt)
                        }
                    }

                    highlightIdx = idx
                    showEvents()
                    Toast.makeText(this, "일정을 수정했어요", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    // ───────── 일정 삭제 ─────────

    private fun sameEvent(raw: String, h: Int, mi: Int, title: String): Boolean {
        val p = raw.split("|")
        return p.size >= 3 &&
            p[0].toIntOrNull() == h &&
            p[1].toIntOrNull() == mi &&
            p[2] == title
    }

    // 이 날 이후에 같은 시각·제목의 일정이 있는 날짜들 (반복 일정 찾기)
    private fun laterSameDays(h: Int, mi: Int, title: String): List<Triple<Int, Int, Int>> {
        val out = ArrayList<Triple<Int, Int, Int>>()
        val c = Calendar.getInstance()
        c.set(y, m - 1, d, 12, 0, 0)

        for (i in 1..1830) {
            c.add(Calendar.DAY_OF_MONTH, 1)
            val yy = c.get(Calendar.YEAR)
            val mm = c.get(Calendar.MONTH) + 1
            val dd = c.get(Calendar.DAY_OF_MONTH)

            val list = Scheduler.loadEvents(this, yy, mm, dd)
            for (e in list) {
                if (sameEvent(e, h, mi, title)) {
                    out.add(Triple(yy, mm, dd))
                    break
                }
            }
        }
        return out
    }

    private fun askDelete(idx: Int) {
        val cur = Scheduler.loadEvents(this, y, m, d)
        if (idx !in cur.indices) return

        val p = cur[idx].split("|")
        val h = p.getOrNull(0)?.toIntOrNull() ?: 0
        val mi = p.getOrNull(1)?.toIntOrNull() ?: 0
        val title = p.getOrNull(2) ?: ""

        val later = laterSameDays(h, mi, title)

        if (later.isEmpty()) {
            removeEvent(idx)
            return
        }

        AlertDialog.Builder(this)
            .setTitle("반복 일정을 삭제할까요?")
            .setMessage("이 날 이후에도 같은 일정이 ${later.size}개 더 있어요.")
            .setPositiveButton("이 일정만") { _, _ -> removeEvent(idx) }
            .setNeutralButton("이후 것도 모두") { _, _ ->
                for (day in later) {
                    removeMatching(day.first, day.second, day.third, h, mi, title)
                }
                removeEvent(idx)
                Toast.makeText(this, "반복 일정을 함께 삭제했어요", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("취소", null)
            .show()
    }

    // 특정 날짜에서 같은 시각·제목의 일정을 모두 지우고 알림도 취소
    private fun removeMatching(yy: Int, mm: Int, dd: Int, h: Int, mi: Int, title: String) {
        val cur = Scheduler.loadEvents(this, yy, mm, dd).toMutableList()
        var changed = false

        for (i in cur.indices.reversed()) {
            if (sameEvent(cur[i], h, mi, title)) {
                val p = cur[i].split("|")
                if (p.size > 3) {
                    for (cd in p[3].split(",")) {
                        val off = cd.toIntOrNull() ?: continue
                        try {
                            Scheduler.cancel(this, yy, mm, dd, h, mi, off)
                        } catch (_: Exception) {
                        }
                    }
                }
                cur.removeAt(i)
                changed = true
            }
        }

        if (changed) Scheduler.saveEvents(this, yy, mm, dd, cur)
    }

    override fun onStop() {
        super.onStop()
        try {
            DataMirror.saveIfReady(this)
        } catch (_: Throwable) {
        }
    }

    private fun removeEvent(idx: Int) {
        val cur = Scheduler.loadEvents(this, y, m, d)

        if (idx < cur.size) {
            val p = cur[idx].split("|")

            if (p.size > 3) {
                val h = p[0].toIntOrNull() ?: 0
                val mi = p[1].toIntOrNull() ?: 0

                for (cd in p[3].split(",")) {
                    val off = cd.toIntOrNull()
                    if (off != null) {
                        Scheduler.cancel(this, y, m, d, h, mi, off)
                    }
                }
            }

            cur.removeAt(idx)
            Scheduler.saveEvents(this, y, m, d, cur)
        }

        // 지운 뒤에는 강조 번호가 어긋나지 않게 초기화
        highlightIdx = -1
        showEvents()
    }
}