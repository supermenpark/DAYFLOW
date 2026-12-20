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
import android.net.Uri
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

object MusicView {

    private val accents = arrayOf("#8A55D8", "#2F7BE8", "#E0526F", "#2FA866", "#E8772E")
    private var current = "전체"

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

    private fun shape(c: Context, color: String, r: Int): GradientDrawable {
        val g = GradientDrawable()
        g.setColor(Color.parseColor(color))
        g.cornerRadius = dp(c, r).toFloat()
        return g
    }

    // 음각 그라데이션 배경 (MY 화면과 같은 스타일)
    private fun engraved(c: Context, radiusDp: Int, top: String, bottom: String, edge: String): Drawable {
        val r = dp(c, radiusDp).toFloat()

        val highlight = GradientDrawable()
        highlight.setColor(Color.WHITE)
        highlight.cornerRadius = r

        val body = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor(top), Color.parseColor(bottom))
        )
        body.cornerRadius = r
        body.setStroke(dp(c, 1), Color.parseColor(edge))

        val innerShadow = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.argb(38, 70, 100, 150), Color.TRANSPARENT)
        )
        innerShadow.cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)

        val layers = LayerDrawable(arrayOf<Drawable>(highlight, body, innerShadow))
        layers.setLayerInset(0, 0, dp(c, 1), 0, 0)
        layers.setLayerInset(1, 0, 0, 0, dp(c, 1))
        layers.setLayerInset(2, dp(c, 1), dp(c, 1), dp(c, 1), 0)
        layers.setLayerHeight(2, dp(c, 7))
        layers.setLayerGravity(2, Gravity.TOP)
        return layers
    }

    // 주요 버튼용 음각
    private fun engravedMain(c: Context, radiusDp: Int): Drawable {
        return engraved(c, radiusDp, "#D3E2F8", "#EAF2FD", "#B7CBEA")
    }

    // 보조 버튼, 선택 안 된 칩용 더 연한 음각
    private fun engravedSoft(c: Context, radiusDp: Int): Drawable {
        return engraved(c, radiusDp, "#E6EEFA", "#F7FAFE", "#CFDAEC")
    }

    private fun prefs(c: Context) =
        c.getSharedPreferences("dayflow_music", Context.MODE_PRIVATE)

    private fun load(c: Context): MutableList<String> {
        val raw = prefs(c).getString("list", "") ?: ""
        val l = ArrayList<String>()
        for (line in raw.split("\n")) {
            if (line.isNotEmpty()) l.add(line)
        }
        return l
    }

    private fun save(c: Context, l: List<String>) {
        prefs(c).edit().putString("list", l.joinToString("\n")).apply()
    }

    private fun lists(c: Context): MutableList<String> {
        val raw = prefs(c).getString("names", "") ?: ""
        val l = ArrayList<String>()
        for (n in raw.split("\n")) {
            if (n.isNotEmpty()) l.add(n)
        }
        return l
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

    // 큰 알약 버튼 (main=true: 진한 글씨, false: 더 연한 보조 버튼)
    private fun pill(c: Context, text: String, main: Boolean): TextView {
        val b = tv(c, text, 15f, true, if (main) "#25477D" else "#4A6A99")
        b.gravity = Gravity.CENTER
        b.background = if (main) engravedMain(c, 26) else engravedSoft(c, 26)
        b.setShadowLayer(1f, 0f, 1f, Color.WHITE)
        b.setPadding(0, dp(c, 14), 0, dp(c, 14))
        return b
    }

    private fun input(c: Context, hint: String): EditText {
        val e = EditText(c)
        e.hint = hint
        e.setSingleLine(true)
        e.inputType = InputType.TYPE_CLASS_TEXT
        e.background = shape(c, "#F1F5FB", 12)
        e.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12))
        return e
    }

    private fun item(c: Context, sv: ScrollView, pos: Int, all: MutableList<String>): View {
        val p = all[pos].split("|")
        val title = p[0]
        val link = if (p.size > 1) p[1] else ""
        val accent = accents[pos % accents.size]

        val outer = LinearLayout(c)
        outer.orientation = LinearLayout.HORIZONTAL
        outer.gravity = Gravity.CENTER_VERTICAL
        outer.background = shape(c, "#FFFFFF", 16)
        outer.elevation = dp(c, 3).toFloat()

        val bar = View(c)
        bar.background = shape(c, accent, 4)
        outer.addView(bar, LinearLayout.LayoutParams(dp(c, 5), dp(c, 64)))

        val col = LinearLayout(c)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(c, 14), dp(c, 12), dp(c, 8), dp(c, 12))
        col.addView(tv(c, "🎵 " + title, 15f, true, "#222222"))
        val sub = if (link.startsWith("content://")) "내 폰 음악" else if (link.isEmpty()) "유튜브에서 검색" else "저장된 링크"
        col.addView(tv(c, sub, 12f, false, "#8895A7"))
        outer.addView(col, LinearLayout.LayoutParams(0, -2, 1f))

        // 재생 버튼 (음각)
        val play = tv(c, "▶", 15f, true, "#25477D")
        play.gravity = Gravity.CENTER
        play.background = engravedMain(c, 20)
        val plp = LinearLayout.LayoutParams(dp(c, 40), dp(c, 40))
        plp.setMargins(0, 0, dp(c, 8), 0)
        outer.addView(play, plp)

        // 삭제 버튼 (더 연한 음각)
        val del = tv(c, "✕", 14f, true, "#7C8DA6")
        del.gravity = Gravity.CENTER
        del.background = engravedSoft(c, 20)
        val dlp = LinearLayout.LayoutParams(dp(c, 34), dp(c, 34))
        dlp.setMargins(0, 0, dp(c, 10), 0)
        outer.addView(del, dlp)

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

    fun build(c: Context): ScrollView {
        val sv = ScrollView(c)
        sv.setBackgroundColor(Color.parseColor("#F4F7FB"))
        val root = LinearLayout(c)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(c, 16), dp(c, 40), dp(c, 16), dp(c, 24))
        sv.addView(root)

        root.addView(tv(c, "🎵 음악", 30f, true, "#0F2A55"))

        val all = load(c)
        val names = lists(c)

        val pickBtn = pill(c, "📂  폰 음악에서 담기", true)
        pickBtn.setOnClickListener {
            val a = c as Activity
            val openList = {
                LocalMusic.pick(a) { picked ->
                    if (picked.isNotEmpty()) addPicked(c, sv, picked)
                }
            }
            if (!LocalMusic.granted(a)) {
                Toast.makeText(c, "음악 접근을 '허용'해 주세요", Toast.LENGTH_LONG).show()
                LocalMusic.ask(a) { openList() }
            } else {
                openList()
            }
        }
        val plp2 = LinearLayout.LayoutParams(-1, -2)
        plp2.setMargins(0, dp(c, 16), 0, dp(c, 10))
        root.addView(pickBtn, plp2)

        val yt = pill(c, "유튜브 뮤직 열기", false)
        yt.setOnClickListener { open(c, "", "https://music.youtube.com") }
        val ylp = LinearLayout.LayoutParams(-1, -2)
        ylp.setMargins(0, 0, 0, dp(c, 12))
        root.addView(yt, ylp)

        val chipRow = LinearLayout(c)
        chipRow.orientation = LinearLayout.HORIZONTAL
        val hs = HorizontalScrollView(c)
        hs.isHorizontalScrollBarEnabled = false
        hs.addView(chipRow)
        val tabs = ArrayList<String>()
        tabs.add("전체")
        tabs.addAll(names)
        for (n in tabs) {
            val sel = n == current
            val chip = tv(c, n, 13f, true, if (sel) "#25477D" else "#6B7F9E")
            chip.background = if (sel) engravedMain(c, 18) else engravedSoft(c, 18)
            chip.setShadowLayer(1f, 0f, 1f, Color.WHITE)
            chip.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8))
            chip.setOnClickListener {
                current = n
                refresh(c, sv)
            }
            val clp = LinearLayout.LayoutParams(-2, -2)
            clp.setMargins(0, 0, dp(c, 8), 0)
            chipRow.addView(chip, clp)
        }
        val newChip = tv(c, "＋ 새 리스트", 13f, true, "#6B7F9E")
        newChip.background = engravedSoft(c, 18)
        newChip.setShadowLayer(1f, 0f, 1f, Color.WHITE)
        newChip.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8))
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
        val hlp = LinearLayout.LayoutParams(-1, -2)
        hlp.setMargins(0, 0, 0, dp(c, 12))
        root.addView(hs, hlp)

        if (current != "전체") {
            val delList = tv(c, "이 리스트 삭제 (곡은 전체로 이동)", 12f, false, "#E0526F")
            delList.setPadding(0, 0, 0, dp(c, 8))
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
            root.addView(delList)
        }

        val form = LinearLayout(c)
        form.orientation = LinearLayout.VERTICAL
        form.background = shape(c, "#FFFFFF", 18)
        form.elevation = dp(c, 3).toFloat()
        form.setPadding(dp(c, 14), dp(c, 14), dp(c, 14), dp(c, 14))
        form.addView(tv(c, "직접 추가 (" + current + ")", 15f, true, "#222222"))
        val tIn = input(c, "곡 제목 / 가수")
        val lIn = input(c, "링크 (선택, 없으면 유튜브 검색)")
        val ilp = LinearLayout.LayoutParams(-1, -2)
        ilp.setMargins(0, dp(c, 8), 0, 0)
        form.addView(tIn, ilp)
        form.addView(lIn, ilp)
        val add = pill(c, "＋  저장", true)
        val alp = LinearLayout.LayoutParams(-1, -2)
        alp.setMargins(0, dp(c, 12), 0, 0)
        form.addView(add, alp)
        val flp = LinearLayout.LayoutParams(-1, -2)
        flp.setMargins(0, 0, 0, dp(c, 14))
        root.addView(form, flp)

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
                val lp = LinearLayout.LayoutParams(-1, -2)
                lp.setMargins(0, dp(c, 6), 0, dp(c, 6))
                root.addView(item(c, sv, i, all), lp)
                shown++
            }
        }
        if (shown == 0) {
            val none = tv(c, "이 리스트에 곡이 없어요.\n'폰 음악에서 담기'를 눌러 보세요.", 14f, false, "#8895A7")
            none.gravity = Gravity.CENTER
            none.setPadding(0, dp(c, 24), 0, 0)
            root.addView(none)
        }
        return sv
    }
}

