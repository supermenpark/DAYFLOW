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
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

class DayActivity : Activity() {

    private var y = 0
    private var m = 0
    private var d = 0
    private var mode = 0

    private lateinit var holder: FrameLayout
    private lateinit var eventBox: LinearLayout
    private lateinit var titleInput: EditText
    private lateinit var hourInput: EditText
    private lateinit var minInput: EditText
    private lateinit var memoInput: EditText
    private lateinit var chkSame: CheckBox
    private lateinit var chkDay1: CheckBox
    private lateinit var chkDay2: CheckBox
    private lateinit var chkRing: CheckBox
    private lateinit var musicInfo: TextView

    private fun dp(v: Int): Int {
        return (v * resources.displayMetrics.density).toInt()
    }

    private fun label(s: String, size: Float, bold: Boolean, color: String): TextView {
        val t = TextView(this)
        t.text = s
        t.textSize = size
        t.setTextColor(Color.parseColor(color))
        if (bold) t.setTypeface(null, Typeface.BOLD)
        return t
    }

    private fun round(color: String, r: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(Color.parseColor(color))
        g.cornerRadius = dp(r).toFloat()
        return g
    }

    private fun softGradient(radiusDp: Int, top: String, bottom: String): GradientDrawable {
        val g = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor(top), Color.parseColor(bottom))
        )
        g.cornerRadius = dp(radiusDp).toFloat()
        return g
    }

    // 음각 그라데이션 (main=true 진한 쪽, false 더 연한 쪽)
    private fun engraved(main: Boolean, radiusDp: Int): Drawable {
        val top = if (main) "#D3E2F8" else "#E6EEFA"
        val bottom = if (main) "#EAF2FD" else "#F7FAFE"
        val edge = if (main) "#B7CBEA" else "#CFDAEC"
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

    private fun card(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.background = softGradient(18, "#FFFFFF", "#F6F3EC")
        c.elevation = dp(3).toFloat()
        c.setPadding(dp(16), dp(14), dp(16), dp(14))
        return c
    }

    private fun addCard(root: LinearLayout, c: View) {
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.setMargins(dp(14), 0, dp(14), dp(12))
        root.addView(c, lp)
    }

    private fun addTo(parent: LinearLayout, v: View, top: Int) {
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.setMargins(0, dp(top), 0, 0)
        parent.addView(v, lp)
    }

    private fun button(text: String, main: Boolean): TextView {
        val b = label(text, 15f, true, if (main) "#1F3A68" else "#4A6A99")
        b.gravity = Gravity.CENTER
        b.background = engraved(main, 16)
        b.setShadowLayer(1f, 0f, 1f, Color.WHITE)
        b.setPadding(0, dp(13), 0, dp(13))
        return b
    }

    private fun header(title: String, sub: String?, backText: String, onBack: () -> Unit): LinearLayout {
        val h = LinearLayout(this)
        h.orientation = LinearLayout.VERTICAL
        val r = dp(26).toFloat()
        val g = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#27456F"), Color.parseColor("#4B6A98"))
        )
        g.cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, r, r, r, r)
        h.background = g
        h.elevation = dp(4).toFloat()
        h.setPadding(dp(18), dp(36), dp(18), dp(26))

        val back = label(backText, 15f, true, "#FFFFFF")
        back.setPadding(0, 0, 0, dp(10))
        back.setOnClickListener { onBack() }
        h.addView(back)
        h.addView(label(title, 26f, true, "#FFFFFF"))
        if (sub != null) h.addView(label(sub, 13f, false, "#DCE6F5"))
        return h
    }

    private fun dateTitle(): String {
        val c = Calendar.getInstance()
        c.set(y, m - 1, d, 12, 0, 0)
        val names = arrayOf("일", "월", "화", "수", "목", "금", "토")
        return m.toString() + "월 " + d + "일 " + names[c.get(Calendar.DAY_OF_WEEK) - 1] + "요일"
    }

    private fun lunarLine(): String {
        val l = CalData.lunarOf(y, m, d)
        val sb = StringBuilder(y.toString() + "년  ·  음력 ")
        if (l[2] == 1) sb.append("윤")
        sb.append(l[0]).append("월 ").append(l[1]).append("일")
        val h = CalData.holidayOf(y, m, d)
        if (h != null) sb.append("  ·  ").append(h)
        val t = CalData.termOf(m, d)
        if (t != null) sb.append("  ·  ").append(t)
        return sb.toString()
    }

    // ===== 날짜별 음악 저장 =====
    private fun musicPrefs() =
        getSharedPreferences("dayflow_memo_music", Context.MODE_PRIVATE)

    private fun musicKey(): String {
        return "${y}_${m}_${d}"
    }

    private fun loadMemoMusic(): Pair<String, String>? {
        val raw = musicPrefs().getString(musicKey(), null) ?: return null
        val parts = raw.split("\n", limit = 2)
        if (parts.size < 2) return null
        if (parts[1].isBlank()) return null
        return Pair(parts[0], parts[1])
    }

    private fun saveMemoMusic(title: String, uri: String) {
        musicPrefs().edit().putString(musicKey(), title + "\n" + uri).apply()
        showMemoMusic()
    }

    private fun showMemoMusic() {
        val selected = loadMemoMusic()
        if (selected == null) {
            musicInfo.text = "아직 연결된 음악이 없어요."
        } else {
            musicInfo.text = "🎵 ${selected.first}"
        }
    }

    private fun selectMemoMusic() {
        val raw = getSharedPreferences("dayflow_music", Context.MODE_PRIVATE)
            .getString("list", "") ?: ""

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
                .setMessage("저장된 휴대폰 음악이 없어요.\n\n뮤직 메뉴에서 '폰 음악에서 담기'를 눌러 먼저 음악을 추가해 주세요.")
                .setPositiveButton("확인", null)
                .show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle("이 날에 연결할 음악 선택")
            .setItems(titles.toTypedArray()) { _, which ->
                saveMemoMusic(titles[which], uris[which])
                Toast.makeText(this, "음악이 연결됐어요.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun buildMusicCard(root: LinearLayout) {
        val mc = card()
        mc.addView(label("🎵 이 날의 음악", 17f, true, "#26364A"))

        musicInfo = label("아직 연결된 음악이 없어요.", 14f, false, "#667085")
        musicInfo.setPadding(0, dp(10), 0, dp(12))
        mc.addView(musicInfo)

        val pick = button("내 음악 목록에서 선택", true)
        pick.setOnClickListener { selectMemoMusic() }
        addTo(mc, pick, 0)

        val play = button("▶  연결된 음악 재생", true)
        play.setOnClickListener {
            val selected = loadMemoMusic()
            if (selected == null) {
                Toast.makeText(this, "먼저 음악을 연결해 주세요.", Toast.LENGTH_SHORT).show()
            } else {
                val ok = LocalMusic.play(this, selected.second)
                if (!ok) {
                    Toast.makeText(this, "음악을 재생할 앱이 없어요.", Toast.LENGTH_SHORT).show()
                }
            }
        }
        addTo(mc, play, 8)

        val unlink = button("음악 연결 해제", false)
        unlink.setOnClickListener {
            musicPrefs().edit().remove(musicKey()).apply()
            showMemoMusic()
            Toast.makeText(this, "음악 연결을 해제했어요.", Toast.LENGTH_SHORT).show()
        }
        addTo(mc, unlink, 8)

        showMemoMusic()
        addCard(root, mc)
    }

    private fun tile(icon: String, name: String, action: () -> Unit): LinearLayout {
        val t = LinearLayout(this)
        t.orientation = LinearLayout.VERTICAL
        t.gravity = Gravity.CENTER
        t.background = engraved(true, 20)
        t.setPadding(0, dp(18), 0, dp(16))
        t.addView(label(icon, 30f, false, "#000000"))
        val n = label(name, 14f, true, "#1F3A68")
        n.setPadding(0, dp(6), 0, 0)
        t.addView(n)
        t.setOnClickListener { action() }
        return t
    }

    // ===== 날짜 허브 =====
    private fun buildHub(): View {
        val scroll = ScrollView(this)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        scroll.addView(root)

        root.addView(
            header(dateTitle(), lunarLine(), "‹ 달력으로") { finish() },
            LinearLayout.LayoutParams(-1, -2)
        )
        root.addView(View(this), LinearLayout.LayoutParams(-1, dp(14)))

        // 날씨 · 운세
        val fc = card()
        val fr = LinearLayout(this)
        fr.orientation = LinearLayout.HORIZONTAL
        fr.gravity = Gravity.CENTER_VERTICAL

        val fl = LinearLayout(this)
        fl.orientation = LinearLayout.VERTICAL
        fl.addView(label("오늘의 운세 (샘플)", 13f, false, "#777777"))
        fl.addView(label(Fortune.message(y, m, d), 14f, false, "#333333"))
        fr.addView(fl, LinearLayout.LayoutParams(0, -2, 1f))
        fr.addView(label(Fortune.score(y, m, d, 0).toString() + "점", 28f, true, "#6A3DE8"))
        fc.addView(fr)

        val wl = label("☀ " + Weather.detail(this, y, m, d), 14f, false, "#1F3A68")
        wl.setPadding(0, dp(8), 0, 0)
        fc.addView(wl)
        addCard(root, fc)

        // 메모 · 뮤직 · MY
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(dp(8), 0, dp(8), 0)
        val tiles = arrayOf(
            tile("📝", "메모") { go(1) },
            tile("🎵", "뮤직") { go(2) },
            tile("👤", "MY") { openMain(4) }
        )
        for (t in tiles) {
            val lp = LinearLayout.LayoutParams(0, -2, 1f)
            lp.setMargins(dp(6), 0, dp(6), 0)
            row.addView(t, lp)
        }
        val rlp = LinearLayout.LayoutParams(-1, -2)
        rlp.setMargins(0, 0, 0, dp(14))
        root.addView(row, rlp)

        // 이 날의 기록 요약
        val rc = card()
        rc.addView(label("이 날의 기록", 15f, true, "#26364A"))
        val evCount = Scheduler.loadEvents(this, y, m, d).size
        val memo = Scheduler.getMemo(this, y, m, d).trim()
        val music = loadMemoMusic()
        val sum = StringBuilder()
        sum.append("일정 ").append(evCount).append("개")
        if (memo.isNotEmpty()) {
            val first = memo.lines().firstOrNull() ?: ""
            sum.append("\n메모  ").append(if (first.length > 28) first.substring(0, 28) + "…" else first)
        } else {
            sum.append("\n메모  아직 없어요")
        }
        if (music != null) sum.append("\n음악  ").append(music.first)
        val st = label(sum.toString(), 14f, false, "#444444")
        st.setLineSpacing(0f, 1.2f)
        st.setPadding(0, dp(8), 0, 0)
        rc.addView(st)
        addCard(root, rc)

        val back = button("‹  달력으로 돌아가기", false)
        val blp = LinearLayout.LayoutParams(-1, -2)
        blp.setMargins(dp(14), dp(4), dp(14), dp(28))
        root.addView(back, blp)
        back.setOnClickListener { finish() }

        return scroll
    }

    // ===== 메모 화면 (일정 + 메모) =====
    private fun buildMemo(): View {
        val scroll = ScrollView(this)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        scroll.addView(root)

        root.addView(
            header("📝 메모", dateTitle(), "‹ 뒤로 가기") { go(0) },
            LinearLayout.LayoutParams(-1, -2)
        )
        root.addView(View(this), LinearLayout.LayoutParams(-1, dp(14)))

        // 일정 카드
        val ec = card()
        ec.addView(label("일정과 알람", 16f, true, "#26364A"))

        eventBox = LinearLayout(this)
        eventBox.orientation = LinearLayout.VERTICAL
        ec.addView(eventBox)

        val timeRow = LinearLayout(this)
        timeRow.orientation = LinearLayout.HORIZONTAL
        timeRow.gravity = Gravity.CENTER_VERTICAL

        hourInput = EditText(this)
        hourInput.hint = "시"
        hourInput.inputType = InputType.TYPE_CLASS_NUMBER
        timeRow.addView(hourInput, LinearLayout.LayoutParams(dp(56), -2))
        timeRow.addView(label(" : ", 16f, false, "#333333"))

        minInput = EditText(this)
        minInput.hint = "분"
        minInput.inputType = InputType.TYPE_CLASS_NUMBER
        timeRow.addView(minInput, LinearLayout.LayoutParams(dp(56), -2))

        titleInput = EditText(this)
        titleInput.hint = "일정 제목"
        titleInput.setSingleLine(true)
        timeRow.addView(titleInput, LinearLayout.LayoutParams(0, -2, 1f))
        ec.addView(timeRow)

        val chkRow = LinearLayout(this)
        chkRow.orientation = LinearLayout.HORIZONTAL
        chkSame = CheckBox(this)
        chkSame.text = "당일"
        chkSame.isChecked = true
        chkRow.addView(chkSame)
        chkDay1 = CheckBox(this)
        chkDay1.text = "하루 전"
        chkRow.addView(chkDay1)
        chkDay2 = CheckBox(this)
        chkDay2.text = "이틀 전"
        chkRow.addView(chkDay2)
        ec.addView(chkRow)

        chkRing = CheckBox(this)
        chkRing.text = "알람으로 울리기 (끌 때까지)"
        chkRing.isChecked = true
        ec.addView(chkRing)

        val addEv = button("일정 추가 + 알림 예약", true)
        addEv.setOnClickListener { addEvent() }
        addTo(ec, addEv, 8)
        addCard(root, ec)

        // 메모 카드
        val mc = card()
        mc.addView(label("이 날의 메모", 16f, true, "#26364A"))

        memoInput = EditText(this)
        memoInput.hint = "이 날의 메모"
        memoInput.minLines = 5
        memoInput.gravity = Gravity.TOP
        memoInput.background = round("#FFF8E1", 12)
        memoInput.setPadding(dp(12), dp(12), dp(12), dp(12))
        memoInput.setText(Scheduler.getMemo(this, y, m, d))
        addTo(mc, memoInput, 8)

        val save = button("메모 저장", true)
        save.setOnClickListener {
            Scheduler.setMemo(this, y, m, d, memoInput.text.toString().trim())
            Toast.makeText(this, "메모 저장됨", Toast.LENGTH_SHORT).show()
        }
        addTo(mc, save, 10)
        addCard(root, mc)

        val all = button("전체 메모 모아보기", false)
        all.setOnClickListener { openMain(1) }
        val alp = LinearLayout.LayoutParams(-1, -2)
        alp.setMargins(dp(14), 0, dp(14), dp(10))
        root.addView(all, alp)

        val back = button("‹  뒤로 가기", false)
        back.setOnClickListener { go(0) }
        val blp = LinearLayout.LayoutParams(-1, -2)
        blp.setMargins(dp(14), 0, dp(14), dp(28))
        root.addView(back, blp)

        showEvents()
        return scroll
    }

    // ===== 뮤직 화면 =====
    private fun buildMusic(): View {
        val scroll = ScrollView(this)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        scroll.addView(root)

        root.addView(
            header("🎵 뮤직", dateTitle(), "‹ 뒤로 가기") { go(0) },
            LinearLayout.LayoutParams(-1, -2)
        )
        root.addView(View(this), LinearLayout.LayoutParams(-1, dp(14)))

        buildMusicCard(root)

        val list = button("나의 플레이리스트 열기", true)
        list.setOnClickListener { openMain(2) }
        val llp = LinearLayout.LayoutParams(-1, -2)
        llp.setMargins(dp(14), 0, dp(14), dp(10))
        root.addView(list, llp)

        val back = button("‹  뒤로 가기", false)
        back.setOnClickListener { go(0) }
        val blp = LinearLayout.LayoutParams(-1, -2)
        blp.setMargins(dp(14), 0, dp(14), dp(28))
        root.addView(back, blp)

        return scroll
    }

    private fun saveMemoIfOpen() {
        if (mode == 1 && ::memoInput.isInitialized) {
            Scheduler.setMemo(this, y, m, d, memoInput.text.toString().trim())
        }
    }

    private fun go(next: Int) {
        saveMemoIfOpen()
        mode = next
        holder.removeAllViews()
        val v: View = when (next) {
            1 -> buildMemo()
            2 -> buildMusic()
            else -> buildHub()
        }
        holder.addView(v, FrameLayout.LayoutParams(-1, -1))
    }

    // 메인 화면의 탭으로 이동 (1 메모, 2 음악, 4 MY)
    private fun openMain(tab: Int) {
        saveMemoIfOpen()
        val i = Intent(this, MainActivity::class.java)
        i.putExtra("tab", tab)
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        startActivity(i)
        finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (mode != 0) {
            go(0)
        } else {
            super.onBackPressed()
        }
    }

    override fun onPause() {
        saveMemoIfOpen()
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        y = intent.getIntExtra("y", 2026)
        m = intent.getIntExtra("m", 1)
        d = intent.getIntExtra("d", 1)

        val frame = FrameLayout(this)
        frame.background = softGradient(0, "#F6F3EC", "#E3E7EE")
        holder = frame
        setContentView(frame)
        go(0)
    }

    // ===== 일정 · 알람 =====
    private fun alarmId(h: Int, mi: Int, off: Int): Int {
        val key = "$y-$m-$d-$h-$mi-$off"
        return Math.abs(key.hashCode() % 800000) + 1000
    }

    private fun triggerTime(h: Int, mi: Int, off: Int): Long {
        val c = Calendar.getInstance()
        c.set(y, m - 1, d, h, mi, 0)
        c.set(Calendar.MILLISECOND, 0)
        c.add(Calendar.DAY_OF_YEAR, -off)
        return c.timeInMillis
    }

    private fun addEvent() {
        val h = hourInput.text.toString().trim().toIntOrNull()
        val mi = minInput.text.toString().trim().toIntOrNull()

        val title = titleInput.text.toString()
            .trim()
            .replace("|", " ")
            .replace("\n", " ")

        if (h == null || mi == null || h < 0 || h > 23 || mi < 0 || mi > 59) {
            Toast.makeText(this, "시(0-23)와 분(0-59)을 입력하세요", Toast.LENGTH_SHORT).show()
            return
        }

        if (title.isEmpty()) {
            Toast.makeText(this, "일정 제목을 입력하세요", Toast.LENGTH_SHORT).show()
            return
        }

        val codes = ArrayList<String>()
        if (chkSame.isChecked) codes.add("0")
        if (chkDay1.isChecked) codes.add("1")
        if (chkDay2.isChecked) codes.add("2")

        val ring = chkRing.isChecked
        var armed = 0
        for (code in codes) {
            val off = code.toInt()
            if (ring) {
                val at = triggerTime(h, mi, off)
                if (at > System.currentTimeMillis()) {
                    AlarmScheduler.set(this, alarmId(h, mi, off), at, title)
                    armed++
                }
            } else {
                Scheduler.schedule(this, y, m, d, h, mi, off, title)
            }
        }

        val list = Scheduler.loadEvents(this, y, m, d)
        list.add(h.toString() + "|" + mi + "|" + title + "|" + codes.joinToString(","))
        Scheduler.saveEvents(this, y, m, d, list)

        hourInput.setText("")
        minInput.setText("")
        titleInput.setText("")

        showEvents()

        val msg = if (ring) {
            if (armed > 0) "일정 저장 + 알람 " + armed + "개 예약됨" else "일정 저장됨 (지난 시각이라 알람은 없어요)"
        } else {
            "일정과 알림이 저장됨"
        }
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun showEvents() {
        eventBox.removeAllViews()

        val events = Scheduler.loadEvents(this, y, m, d)

        if (events.isEmpty()) {
            val none = label("등록된 일정이 없어요", 14f, false, "#999999")
            none.setPadding(0, dp(6), 0, dp(6))
            eventBox.addView(none)
        }

        for (i in events.indices) {
            val parts = events[i].split("|")
            if (parts.size < 3) continue

            val hh = parts[0].toIntOrNull() ?: 0
            val mm = parts[1].toIntOrNull() ?: 0
            val codes = if (parts.size > 3) parts[3] else ""

            val an = ArrayList<String>()
            for (cd in codes.split(",")) {
                if (cd == "0") an.add("당일")
                if (cd == "1") an.add("하루 전")
                if (cd == "2") an.add("이틀 전")
            }

            var line = "● " + String.format("%02d:%02d", hh, mm) + "  " + parts[2]
            if (an.isNotEmpty()) {
                line += "\n    알림 " + an.joinToString(", ") + "  (길게 누르면 삭제)"
            }

            val tv = label(line, 15f, false, "#222222")
            tv.background = engraved(false, 10)
            tv.setPadding(dp(12), dp(10), dp(12), dp(10))

            val idx = i
            tv.setOnLongClickListener {
                removeEvent(idx)
                true
            }

            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.setMargins(0, dp(4), 0, dp(4))
            eventBox.addView(tv, lp)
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
                        AlarmScheduler.cancel(this, alarmId(h, mi, off))
                    }
                }
            }

            cur.removeAt(idx)
            Scheduler.saveEvents(this, y, m, d, cur)
        }

        showEvents()
    }
}
