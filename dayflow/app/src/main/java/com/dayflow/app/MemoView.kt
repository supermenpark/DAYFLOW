package com.dayflow.app

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Calendar

object MemoView {

    private val accents = arrayOf(
        "#A58A4A", "#8E8056", "#B39A61",
        "#756B4C", "#C0A66B"
    )

    private var grid = false

    private fun dp(c: Context, v: Int): Int =
        (v * c.resources.displayMetrics.density).toInt()

    private fun tv(
        c: Context,
        s: String,
        size: Float,
        bold: Boolean,
        color: String
    ): TextView {
        val t = TextView(c)
        t.text = s
        t.textSize = size
        t.setTextColor(Color.parseColor(color))
        if (bold) t.setTypeface(null, Typeface.BOLD)
        return t
    }

    private fun shape(
        color: String,
        r: Int,
        c: Context
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(color))
            cornerRadius = dp(c, r).toFloat()
        }
    }

    // 올리브 골드 메탈 버튼
    private fun goldButton(
        c: Context,
        radiusDp: Int,
        main: Boolean = true
    ): Drawable {
        val r = dp(c, radiusDp).toFloat()

        val highlight = GradientDrawable().apply {
            setColor(Color.parseColor("#FFFFF8E8"))
            cornerRadius = r
        }

        val body = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (main) {
                intArrayOf(
                    Color.parseColor("#D8C58E"),
                    Color.parseColor("#A58A4A"),
                    Color.parseColor("#C4AD70")
                )
            } else {
                intArrayOf(
                    Color.parseColor("#F7F1DF"),
                    Color.parseColor("#E8DFC5"),
                    Color.parseColor("#F4ECD7")
                )
            }
        ).apply {
            cornerRadius = r
            setStroke(
                dp(c, 1),
                Color.parseColor(
                    if (main) "#A18A50" else "#D0C19B"
                )
            )
        }

        val shadow = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.argb(35, 255, 255, 255),
                Color.TRANSPARENT
            )
        ).apply {
            cornerRadii = floatArrayOf(
                r, r, r, r, 0f, 0f, 0f, 0f
            )
        }

        return LayerDrawable(
            arrayOf<Drawable>(highlight, body, shadow)
        ).apply {
            setLayerInset(0, 0, dp(c, 1), 0, 0)
            setLayerInset(1, 0, 0, 0, dp(c, 1))
            setLayerInset(
                2,
                dp(c, 1),
                dp(c, 1),
                dp(c, 1),
                0
            )
            setLayerHeight(2, dp(c, 7))
            setLayerGravity(2, Gravity.TOP)
        }
    }

    private fun card(
        c: Context,
        y: Int,
        m: Int,
        d: Int,
        text: String,
        idx: Int
    ): LinearLayout {

        val accent = accents[idx % accents.size]

        val outer = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL
            background = shape("#FFFEF9", 16, c)
            elevation = dp(c, 3).toFloat()
        }

        val bar = android.view.View(c).apply {
            background = shape(accent, 4, c)
        }

        outer.addView(
            bar,
            LinearLayout.LayoutParams(dp(c, 5), -1)
        )

        val col = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                dp(c, 14),
                dp(c, 12),
                dp(c, 8),
                dp(c, 14)
            )
        }

        col.addView(
            tv(
                c,
                "📅 ${m}월 ${d}일",
                14f,
                true,
                "#88713D"
            )
        )

        val body = tv(
            c,
            text,
            15f,
            false,
            "#413D35"
        ).apply {
            maxLines = if (grid) 4 else 8
            setPadding(0, dp(c, 6), 0, 0)
        }

        col.addView(body)

        outer.addView(
            col,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        val pen = tv(
            c,
            "✎",
            17f,
            true,
            "#756039"
        ).apply {
            gravity = Gravity.CENTER
            background = goldButton(c, 18, false)
        }

        val plp = LinearLayout.LayoutParams(
            dp(c, 36),
            dp(c, 36)
        ).apply {
            setMargins(0, dp(c, 10), dp(c, 10), 0)
        }

        outer.addView(pen, plp)

        outer.setOnClickListener {
            val intent = Intent(c, DayActivity::class.java)
            intent.putExtra("y", y)
            intent.putExtra("m", m)
            intent.putExtra("d", d)
            c.startActivity(intent)
        }

        return outer
    }

    fun build(c: Context): ScrollView {

        val sv = ScrollView(c).apply {
            setBackgroundColor(
                Color.parseColor("#F4F0E5")
            )
        }

        val root = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                dp(c, 16),
                dp(c, 40),
                dp(c, 16),
                dp(c, 24)
            )
        }

        sv.addView(root)

        root.addView(
            tv(
                c,
                "📝 메모",
                30f,
                true,
                "#514832"
            )
        )

        val toggle = tv(
            c,
            if (grid) "포스트잇 모양으로 보기"
            else "바둑판 모양으로 보기",
            15f,
            true,
            "#756039"
        ).apply {
            gravity = Gravity.CENTER
            background = goldButton(c, 16, true)
            setShadowLayer(
                1f,
                0f,
                1f,
                Color.parseColor("#FFFFF8E8")
            )
            setPadding(
                dp(c, 8),
                dp(c, 15),
                dp(c, 8),
                dp(c, 15)
            )
        }

        toggle.setOnClickListener {
            grid = !grid
            val parent = sv.parent
            if (parent is ViewGroup) {
                val index = parent.indexOfChild(sv)
                parent.removeViewAt(index)
                parent.addView(
                    build(c),
                    index,
                    FrameLayout.LayoutParams(-1, -1)
                )
            }
        }

        val tlp = LinearLayout.LayoutParams(-1, -2)
        tlp.setMargins(0, dp(c, 16), 0, dp(c, 12))
        root.addView(toggle, tlp)

        val now = Calendar.getInstance()
        val cur = Calendar.getInstance()

        cur.set(
            now.get(Calendar.YEAR) - 1,
            0,
            1,
            12,
            0,
            0
        )

        val items = ArrayList<IntArray>()
        val texts = ArrayList<String>()

        for (n in 0..1100) {
            val y = cur.get(Calendar.YEAR)
            val m = cur.get(Calendar.MONTH) + 1
            val d = cur.get(Calendar.DAY_OF_MONTH)

            val memo = Scheduler.getMemo(c, y, m, d)

            if (memo.isNotEmpty()) {
                items.add(intArrayOf(y, m, d))
                texts.add(memo)
            }

            cur.add(Calendar.DAY_OF_MONTH, 1)
        }

        if (items.isEmpty()) {
            val none = tv(
                c,
                "저장된 메모가 없어요.\n홈 달력에서 날짜를 눌러 메모를 남겨 보세요.",
                14f,
                false,
                "#89816F"
            ).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(c, 40), 0, 0)
            }

            root.addView(none)
            return sv
        }

        val cols = if (grid) 2 else 1
        var i = 0

        while (i < items.size) {

            val row = LinearLayout(c).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            for (k in 0 until cols) {
                val idx = i + k

                if (idx < items.size) {
                    val item = items[idx]

                    val cv = card(
                        c,
                        item[0],
                        item[1],
                        item[2],
                        texts[idx],
                        idx
                    )

                    val lp = LinearLayout.LayoutParams(
                        0,
                        -2,
                        1f
                    ).apply {
                        setMargins(
                            dp(c, 4),
                            dp(c, 6),
                            dp(c, 4),
                            dp(c, 6)
                        )
                    }

                    row.addView(cv, lp)

                } else {
                    row.addView(
                        TextView(c),
                        LinearLayout.LayoutParams(0, -2, 1f)
                    )
                }
            }

            root.addView(row)
            i += cols
        }

        return sv
    }
}

typealias View2 = LinearLayout