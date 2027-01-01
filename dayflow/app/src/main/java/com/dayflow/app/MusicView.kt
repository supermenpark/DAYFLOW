package com.dayflow.app

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.provider.MediaStore
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.Collator
import java.util.Locale

object MusicView {

    private var current = "전체"

    // 달력과 같은 색
    private const val INK = "#2B2A1C"
    private const val SUB = "#77735A"
    private const val LIGHT = "#F6F0D2"
    private const val OLIVE = "#4A4D2E"

    private const val CHO = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ"

    private class Song(
        val label: String,
        val title: String,
        val artist: String,
        val uri: String,
        val added: Long
    )

    // ───────── 디자인 도우미 ─────────

    private fun dp(c: Context, v: Int): Int {
        return (v * c.resources.displayMetrics.density).toInt()
    }

    private fun tv(c: Context, s: String, size: Float, bold: Boolean, color: String): TextView {
        val t = TextView(c)
        t.text = s
        t.textSize = size
        t.setTextColor(Color.parseColor(color))
        if (bold) t.setTypeface(null, Typeface.BOLD)
        return t
    }

    private fun gradient(c: Context, r: Int, top: String, bottom: String, edge: String?): GradientDrawable {
        val g = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor(top), Color.parseColor(bottom))
        )
        g.cornerRadius = dp(c, r).toFloat()
        if (edge != null) g.setStroke(dp(c, 1), Color.parseColor(edge))
        return g
    }

    // 움직이는 금빛 테두리
    private fun gold(c: Context, base: Drawable, r: Int, stroke: Float): Drawable {
        val m = c as? MainActivity ?: return base
        return m.goldBorder(base, r, stroke, 5000L)
    }

    // 크림색 카드
    private fun cream(c: Context, r: Int): Drawable {
        return gold(c, gradient(c, r, "#FCF8E8", "#E9E0BE", null), r, 2.5f)
    }

    // 짙은 올리브 (달력의 '오늘' 칸)
    private fun olive(c: Context, r: Int): Drawable {
        val m = c as? MainActivity
        val top = m?.pal()?.dark1 ?: "#5C6138"
        val bottom = m?.pal()?.dark2 ?: "#3F4326"
        return gold(c, gradient(c, r, top, bottom, null), r, 2f)
    }

    private fun soft(c: Context, r: Int): Drawable {
        return gradient(c, r, "#FBF8F0", "#EFE6C6", "#D8CCB4")
    }

    private fun button(c: Context, text: String, main: Boolean, size: Float = 15f): TextView {
        val b = tv(c, text, size, true, if (main) LIGHT else OLIVE)
        b.gravity = Gravity.CENTER
        b.background = if (main) olive(c, 22) else soft(c, 22)
        b.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12))
        return b
    }

    private fun input(c: Context, hint: String): EditText {
        val e = EditText(c)
        e.hint = hint
        e.setSingleLine(true)
        e.inputType = InputType.TYPE_CLASS_TEXT
        e.textSize = 15f
        e.setTextColor(Color.parseColor(INK))
        e.setHintTextColor(Color.parseColor("#A7A092"))
        e.background = gradient(c, 14, "#FFFFFF", "#FBF8F0", "#D8CCB4")
        e.setPadding(dp(c, 14), dp(c, 11), dp(c, 14), dp(c, 11))
        return e
    }

    private fun margins(w: Int, h: Int, l: Int, t: Int, r: Int, b: Int): LinearLayout.LayoutParams {
        val p = LinearLayout.LayoutParams(w, h)
        p.setMargins(l, t, r, b)
        return p
    }

    // ───────── 저장 ─────────

    private fun prefs(c: Context) =
        c.getSharedPreferences("dayflow_music", Context.MODE_PRIVATE)

    private fun load(c: Context): MutableList<String> {
        val raw = prefs(c).getString("list", "") ?: ""
        return raw.split("\n").filter { it.isNotEmpty() }.toMutableList()
    }

    private fun save(c: Context, l: List<String>) {
        prefs(c).edit().putString("list", l.joinToString("\n")).apply()
    }

    private fun lists(c: Context): MutableList<String> {
        val raw = prefs(c).getString("names", "") ?: ""
        return raw.split("\n").filter { it.isNotEmpty() }.toMutableList()
    }

    private fun saveLists(c: Context, l: List<String>) {
        prefs(c).edit().putString("names", l.joinToString("\n")).apply()
    }

    private fun clean(s: String): String {
        return s.trim().replace("|", " ").replace("\n", " ")
    }

    private fun open(c: Context, title: String, link: String) {
        if (link.startsWith("content://")) {
            if (!LocalMusic.play(c, link.replace("%7C", "|"))) {
                Toast.makeText(c, "재생할 앱이 없어요", Toast.LENGTH_SHORT).show()
            }
            return
        }
        val u = if (link.isNotEmpty()) {
            val k = link.replace("%7C", "|")
            if (k.startsWith("http")) k else "https://" + k
        } else {
            "https://www.youtube.com/results?search_query=" + Uri.encode(title)
        }
        try {
            val i = Intent(Intent.ACTION_VIEW, Uri.parse(u))
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            c.startActivity(i)
        } catch (e: Exception) {
            Toast.makeText(c, "열 수 있는 앱이 없어요", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refresh(c: Context, sv: ScrollView) {
        val p = sv.parent
        if (p is ViewGroup) {
            val k = p.indexOfChild(sv)
            p.removeViewAt(k)
            p.addView(build(c), k, FrameLayout.LayoutParams(-1, -1))
        }
    }

    private fun addPicked(c: Context, sv: ScrollView, picked: List<String>) {
        val l2 = load(c)
        val target = if (current == "전체") "" else current
        for (s in picked.reversed()) {
            val name = s.substringBefore("|")
            val uri = s.substringAfter("|").replace("|", "%7C")
            l2.add(0, name + "|" + uri + "|" + target)
        }
        save(c, l2)
        Toast.makeText(c, picked.size.toString() + "곡 저장됨", Toast.LENGTH_SHORT).show()
        refresh(c, sv)
    }

    // ───────── 검색·정렬 ─────────

    private fun isHangul(ch: Char): Boolean = ch in '가'..'힣'

    // 첫 글자의 묶음: ㄱ~ㅎ, A(영어), #(숫자·기타)
    private fun groupOf(s: String): String {
        val ch = s.firstOrNull { it.isLetterOrDigit() } ?: return "#"
        if (isHangul(ch)) {
            return when (val x = CHO[(ch - '가') / 588]) {
                'ㄲ' -> "ㄱ"
                'ㄸ' -> "ㄷ"
                'ㅃ' -> "ㅂ"
                'ㅆ' -> "ㅅ"
                'ㅉ' -> "ㅈ"
                else -> x.toString()
            }
        }
        if (ch in 'a'..'z' || ch in 'A'..'Z') return "A"
        return "#"
    }

    // 한글 → 영어 → 숫자·기타 순
    private fun rank(s: String): Int {
        return when (groupOf(s)) {
            "#" -> 2
            "A" -> 1
            else -> 0
        }
    }

    private fun squash(s: String): String {
        return s.lowercase(Locale.getDefault()).filter { !it.isWhitespace() }
    }

    // 일반 검색 + 초성 검색 (ㅈㄱㅇ → 장국영)
    private fun matches(text: String, query: String): Boolean {
        val q = squash(query)
        if (q.isEmpty()) return true
        val t = squash(text)
        for (start in 0..t.length - q.length) {
            var ok = true
            for (i in q.indices) {
                val a = t[start + i]
                val b = q[i]
                val same = a == b || (b in CHO && isHangul(a) && CHO[(a - '가') / 588] == b)
                if (!same) {
                    ok = false
                    break
                }
            }
            if (ok) return true
        }
        return false
    }

    private fun readSongs(c: Context): List<Song> {
        val out = ArrayList<Song>()
        val base = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val cols = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.DATE_ADDED
        )
        try {
            c.contentResolver.query(
                base, cols, MediaStore.Audio.Media.IS_MUSIC + " != 0", null, null
            )?.use { cur ->
                while (cur.moveToNext()) {
                    val title = clean(cur.getString(1) ?: "")
                    if (title.isEmpty()) continue
                    var artist = clean(cur.getString(2) ?: "")
                    if (artist == "<unknown>") artist = ""
                    val name = if (artist.isEmpty()) title else "$title - $artist"
                    val uri = ContentUris.withAppendedId(base, cur.getLong(0)).toString()
                    out.add(Song(name, title, artist, uri, cur.getLong(3)))
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    // ───────── 곡 선택 창 ─────────

    private fun showPicker(a: Activity, onSave: (List<String>) -> Unit) {
        val d = Dialog(a)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val all = ArrayList<Song>()
        val shown = ArrayList<Song>()
        val checked = LinkedHashSet<String>()
        val saved = load(a).mapNotNull { it.split("|").getOrNull(1) }.toHashSet()
        var query = ""
        var sort = 0          // 0: 제목, 1: 가수, 2: 최신
        var group = "전체"
        var loading = true

        val collator = Collator.getInstance(Locale.KOREAN)

        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        box.background = cream(a, 24)
        box.setPadding(dp(a, 14), dp(a, 14), dp(a, 14), dp(a, 12))
        box.isFocusableInTouchMode = true

        val title = tv(a, "🎵 담을 곡을 고르세요", 18f, true, LIGHT)
        title.gravity = Gravity.CENTER
        title.background = olive(a, 18)
        title.setPadding(dp(a, 8), dp(a, 10), dp(a, 8), dp(a, 10))
        box.addView(title, margins(-1, -2, 0, 0, 0, dp(a, 10)))

        val search = input(a, "🔍 제목·가수·초성 검색")
        box.addView(search, margins(-1, -2, 0, 0, 0, dp(a, 8)))

        val sortRow = LinearLayout(a)
        box.addView(sortRow, margins(-1, -2, 0, 0, 0, dp(a, 6)))

        val groupRow = LinearLayout(a)
        val groupScroll = HorizontalScrollView(a)
        groupScroll.isHorizontalScrollBarEnabled = false
        groupScroll.addView(groupRow)
        box.addView(groupScroll, margins(-1, -2, 0, 0, 0, dp(a, 6)))

        val info = tv(a, "곡을 불러오는 중…", 12.5f, true, SUB)
        val allBtn = tv(a, "전체 선택", 12.5f, true, OLIVE)
        allBtn.background = soft(a, 12)
        allBtn.setPadding(dp(a, 10), dp(a, 5), dp(a, 10), dp(a, 5))
        val infoRow = LinearLayout(a)
        infoRow.gravity = Gravity.CENTER_VERTICAL
        infoRow.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        infoRow.addView(allBtn)
        box.addView(infoRow, margins(-1, -2, dp(a, 2), 0, dp(a, 2), dp(a, 6)))

        fun updateInfo() {
            info.text = when {
                loading -> "곡을 불러오는 중…"
                all.isEmpty() -> "폰에서 음악을 찾지 못했어요"
                else -> "${shown.size} / ${all.size}곡 · ${checked.size}곡 선택"
            }
            val every = shown.isNotEmpty() && shown.all { it.uri in checked }
            allBtn.text = if (every) "선택 해제" else "전체 선택"
        }

        val adapter = object : BaseAdapter() {
            override fun getCount() = shown.size
            override fun getItem(position: Int): Any = shown[position]
            override fun getItemId(position: Int) = position.toLong()

            override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
                val row: LinearLayout
                if (convertView is LinearLayout) {
                    row = convertView
                } else {
                    row = LinearLayout(a)
                    row.gravity = Gravity.CENTER_VERTICAL
                    row.setPadding(dp(a, 4), dp(a, 9), dp(a, 4), dp(a, 9))

                    val cb = CheckBox(a)
                    cb.isClickable = false
                    cb.isFocusable = false
                    cb.buttonTintList = ColorStateList.valueOf(Color.parseColor(OLIVE))
                    row.addView(cb)

                    val col = LinearLayout(a)
                    col.orientation = LinearLayout.VERTICAL
                    col.setPadding(dp(a, 8), 0, 0, 0)
                    val t1 = tv(a, "", 15f, true, INK)
                    t1.maxLines = 2
                    t1.ellipsize = TextUtils.TruncateAt.END
                    val t2 = tv(a, "", 12f, false, SUB)
                    t2.maxLines = 1
                    t2.ellipsize = TextUtils.TruncateAt.END
                    col.addView(t1)
                    col.addView(t2)
                    row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
                }

                val s = shown[position]
                val cb = row.getChildAt(0) as CheckBox
                val col = row.getChildAt(1) as LinearLayout
                cb.isChecked = s.uri in checked
                (col.getChildAt(0) as TextView).text = s.title
                val who = if (s.artist.isEmpty()) "가수 정보 없음" else s.artist
                (col.getChildAt(1) as TextView).text =
                    if (s.uri in saved) "$who · 이미 담긴 곡" else who
                return row
            }
        }

        val list = ListView(a)
        list.adapter = adapter
        list.divider = ColorDrawable(Color.parseColor("#E2D8B6"))
        list.dividerHeight = 1
        list.cacheColorHint = Color.TRANSPARENT
        list.isFastScrollEnabled = true
        box.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))

        fun apply() {
            shown.clear()
            shown.addAll(all.filter {
                matches(it.label, query) &&
                    (group == "전체" || groupOf(if (sort == 1) it.artist else it.title) == group)
            })
            when (sort) {
                2 -> shown.sortByDescending { it.added }
                else -> shown.sortWith(Comparator { x, y ->
                    val kx = if (sort == 1) x.artist else x.title
                    val ky = if (sort == 1) y.artist else y.title
                    var r = rank(kx).compareTo(rank(ky))
                    if (r == 0) r = collator.compare(kx, ky)
                    if (r == 0) r = collator.compare(x.title, y.title)
                    r
                })
            }
            adapter.notifyDataSetChanged()
            list.setSelection(0)
            updateInfo()
        }

        fun chip(text: String, selected: Boolean, action: () -> Unit): TextView {
            val t = tv(a, text, 13f, true, if (selected) LIGHT else OLIVE)
            t.gravity = Gravity.CENTER
            t.background = if (selected) olive(a, 14) else soft(a, 14)
            t.setPadding(dp(a, 12), dp(a, 7), dp(a, 12), dp(a, 7))
            t.setOnClickListener { action() }
            return t
        }

        fun drawChips() {
            sortRow.removeAllViews()
            listOf("ㄱㄴㄷ순", "가수순", "최신순").forEachIndexed { i, name ->
                val v = chip(name, sort == i) {
                    sort = i
                    drawChips()
                    apply()
                }
                sortRow.addView(v, margins(0, -2, dp(a, 2), 0, dp(a, 2), 0).apply { weight = 1f })
            }
            groupRow.removeAllViews()
            val groups = listOf(
                "전체", "ㄱ", "ㄴ", "ㄷ", "ㄹ", "ㅁ", "ㅂ", "ㅅ", "ㅇ",
                "ㅈ", "ㅊ", "ㅋ", "ㅌ", "ㅍ", "ㅎ", "A", "#"
            )
            for (g in groups) {
                val name = if (g == "A") "ABC" else g
                val v = chip(name, group == g) {
                    group = g
                    val x = groupScroll.scrollX
                    drawChips()
                    apply()
                    groupScroll.post { groupScroll.scrollTo(x, 0) }
                }
                groupRow.addView(v, margins(-2, -2, 0, 0, dp(a, 5), 0))
            }
        }

        list.setOnItemClickListener { _, _, position, _ ->
            val s = shown[position]
            if (!checked.remove(s.uri)) checked.add(s.uri)
            adapter.notifyDataSetChanged()
            updateInfo()
        }

        allBtn.setOnClickListener {
            if (shown.isNotEmpty()) {
                if (shown.all { it.uri in checked }) {
                    for (s in shown) checked.remove(s.uri)
                } else {
                    for (s in shown) checked.add(s.uri)
                }
                adapter.notifyDataSetChanged()
                updateInfo()
            }
        }

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                query = s?.toString() ?: ""
                apply()
            }
        })

        val bottom = LinearLayout(a)
        val close = button(a, "닫기", false)
        close.setOnClickListener { d.dismiss() }
        val ok = button(a, "저장", true)
        ok.setOnClickListener {
            if (checked.isEmpty()) {
                Toast.makeText(a, "곡을 선택해 주세요", Toast.LENGTH_SHORT).show()
            } else {
                // 화면 정렬과 상관없이 선택한 순서대로 저장
                val byUri = all.associateBy { it.uri }
                val picked = checked.mapNotNull { u -> byUri[u]?.let { it.label + "|" + it.uri } }
                d.dismiss()
                onSave(picked)
            }
        }
        bottom.addView(close, margins(0, -2, 0, 0, dp(a, 5), 0).apply { weight = 1f })
        bottom.addView(ok, margins(0, -2, dp(a, 5), 0, 0, 0).apply { weight = 1f })
        box.addView(bottom, margins(-1, -2, 0, dp(a, 10), 0, 0))

        drawChips()
        d.setContentView(box)
        d.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        d.show()
        val dm = a.resources.displayMetrics
        d.window?.setLayout((dm.widthPixels * 0.95f).toInt(), (dm.heightPixels * 0.9f).toInt())
        box.requestFocus()

        Thread {
            val songs = readSongs(a)
            a.runOnUiThread {
                if (!a.isFinishing && d.isShowing) {
                    all.addAll(songs)
                    loading = false
                    apply()
                }
            }
        }.start()
    }

    // ───────── 음악 화면 ─────────

    private fun item(c: Context, sv: ScrollView, pos: Int, all: MutableList<String>): View {
        val p = all[pos].split("|")
        val title = p[0].trim()
        val link = if (p.size > 1) p[1] else ""

        val outer = LinearLayout(c)
        outer.gravity = Gravity.CENTER_VERTICAL
        outer.background = cream(c, 18)
        outer.setPadding(dp(c, 14), dp(c, 10), dp(c, 10), dp(c, 10))

        val col = LinearLayout(c)
        col.orientation = LinearLayout.VERTICAL
        col.addView(tv(c, "🎵 " + title, 15f, true, INK))
        val sub = if (link.startsWith("content://")) "내 폰 음악" else if (link.isEmpty()) "유튜브에서 검색" else "저장된 링크"
        col.addView(tv(c, sub, 12f, false, SUB))
        outer.addView(col, LinearLayout.LayoutParams(0, -2, 1f))

        val play = tv(c, "▶", 15f, true, LIGHT)
        play.gravity = Gravity.CENTER
        play.background = olive(c, 20)
        outer.addView(play, margins(dp(c, 40), dp(c, 40), dp(c, 8), 0, dp(c, 8), 0))

        val del = tv(c, "✕", 14f, true, OLIVE)
        del.gravity = Gravity.CENTER
        del.background = soft(c, 17)
        outer.addView(del, LinearLayout.LayoutParams(dp(c, 34), dp(c, 34)))

        val go = View.OnClickListener { open(c, title, link) }
        outer.setOnClickListener(go)
        play.setOnClickListener(go)
        del.setOnClickListener {
            all.removeAt(pos)
            save(c, all)
            refresh(c, sv)
        }
        return outer
    }

    fun build(c: Context): ScrollView {
        val sv = ScrollView(c)
        sv.setBackgroundColor(Color.TRANSPARENT)   // 달력 배경이 그대로 보이게
        val root = LinearLayout(c)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(c, 12), dp(c, 36), dp(c, 12), dp(c, 24))
        sv.addView(root)

        val head = tv(c, "🎵 음악", 24f, true, "#FFE9A6")
        head.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        head.gravity = Gravity.CENTER
        head.background = olive(c, 20)
        head.setPadding(0, dp(c, 10), 0, dp(c, 10))
        root.addView(head, margins(-1, -2, 0, 0, 0, dp(c, 12)))

        val all = load(c)
        val names = lists(c)

        val pickBtn = button(c, "📂  폰 음악에서 담기", true)
        pickBtn.setOnClickListener {
            val a = c as Activity
            val openList = {
                showPicker(a) { picked -> addPicked(c, sv, picked) }
            }
            if (!LocalMusic.granted(a)) {
                Toast.makeText(c, "음악 접근을 '허용'해 주세요", Toast.LENGTH_LONG).show()
                LocalMusic.ask(a) { openList() }
            } else {
                openList()
            }
        }
        root.addView(pickBtn, margins(-1, -2, 0, 0, 0, dp(c, 10)))

        val yt = button(c, "유튜브 뮤직 열기", false)
        yt.setOnClickListener { open(c, "", "https://music.youtube.com") }
        root.addView(yt, margins(-1, -2, 0, 0, 0, dp(c, 12)))

        val chipRow = LinearLayout(c)
        val hs = HorizontalScrollView(c)
        hs.isHorizontalScrollBarEnabled = false
        hs.addView(chipRow)
        val tabs = ArrayList<String>()
        tabs.add("전체")
        tabs.addAll(names)
        for (n in tabs) {
            val sel = n == current
            val chip = button(c, n, sel, 13f)
            chip.setOnClickListener {
                current = n
                refresh(c, sv)
            }
            chipRow.addView(chip, margins(-2, -2, 0, 0, dp(c, 8), 0))
        }
        val newChip = button(c, "＋ 새 리스트", false, 13f)
        newChip.setOnClickListener {
            val e = EditText(c)
            e.hint = "리스트 이름 (예: 운동, 출근길)"
            AlertDialog.Builder(c)
                .setTitle("새 플레이리스트")
                .setView(e)
                .setPositiveButton("만들기") { _, _ ->
                    val nm = clean(e.text.toString())
                    if (nm.isNotEmpty() && nm != "전체" && !names.contains(nm)) {
                        names.add(nm)
                        saveLists(c, names)
                        current = nm
                    }
                    refresh(c, sv)
                }
                .setNegativeButton("취소", null)
                .show()
        }
        chipRow.addView(newChip)
        root.addView(hs, margins(-1, -2, 0, 0, 0, dp(c, 12)))

        if (current != "전체") {
            val delList = button(c, "이 리스트 삭제 (곡은 전체로 이동)", false, 12f)
            delList.setOnClickListener {
                names.remove(current)
                saveLists(c, names)
                val moved = ArrayList<String>()
                for (s in all) {
                    val q = s.split("|")
                    if (q.size > 2 && q[2] == current) {
                        moved.add(q[0] + "|" + q[1] + "|")
                    } else {
                        moved.add(s)
                    }
                }
                save(c, moved)
                current = "전체"
                refresh(c, sv)
            }
            root.addView(delList, margins(-1, -2, 0, 0, 0, dp(c, 10)))
        }

        val form = LinearLayout(c)
        form.orientation = LinearLayout.VERTICAL
        form.background = cream(c, 22)
        form.setPadding(dp(c, 14), dp(c, 14), dp(c, 14), dp(c, 14))
        form.addView(tv(c, "직접 추가 (" + current + ")", 15f, true, INK))
        val tIn = input(c, "곡 제목 / 가수")
        val lIn = input(c, "링크 (선택, 없으면 유튜브 검색)")
        form.addView(tIn, margins(-1, -2, 0, dp(c, 8), 0, 0))
        form.addView(lIn, margins(-1, -2, 0, dp(c, 8), 0, 0))
        val add = button(c, "＋  저장", true)
        form.addView(add, margins(-1, -2, 0, dp(c, 12), 0, 0))
        root.addView(form, margins(-1, -2, 0, 0, 0, dp(c, 14)))

        add.setOnClickListener {
            val t = clean(tIn.text.toString())
            val l = clean(lIn.text.toString()).replace("|", "%7C")
            if (t.isEmpty()) {
                Toast.makeText(c, "곡 제목을 입력하세요", Toast.LENGTH_SHORT).show()
            } else {
                val l2 = load(c)
                l2.add(0, t + "|" + l + "|" + (if (current == "전체") "" else current))
                save(c, l2)
                refresh(c, sv)
            }
        }

        var shown = 0
        for (i in all.indices) {
            val q = all[i].split("|")
            val group = if (q.size > 2) q[2] else ""
            if (current == "전체" || group == current) {
                root.addView(item(c, sv, i, all), margins(-1, -2, 0, dp(c, 5), 0, dp(c, 5)))
                shown++
            }
        }
        if (shown == 0) {
            val none = tv(c, "이 리스트에 곡이 없어요.\n'폰 음악에서 담기'를 눌러 보세요.", 14f, false, INK)
            none.gravity = Gravity.CENTER
            none.background = soft(c, 18)
            none.setPadding(dp(c, 12), dp(c, 18), dp(c, 12), dp(c, 18))
            root.addView(none, margins(-1, -2, 0, dp(c, 6), 0, 0))
        }
        return sv
    }
}
