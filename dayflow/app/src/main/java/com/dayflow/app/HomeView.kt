
package com.dayflow.app

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Calendar

object HomeView {

    private fun dp(c: Context, value: Int): Int =
        (value * c.resources.displayMetrics.density).toInt()

    private fun tv(
        c: Context,
        text: String,
        size: Float,
        color: String,
        bold: Boolean = false
    ): TextView {
        return TextView(c).apply {
            this.text = text
            textSize = size
            setTextColor(Color.parseColor(color))
            if (bold) setTypeface(null, Typeface.BOLD)
            setLineSpacing(dp(c, 3).toFloat(), 1f)
        }
    }

    private fun rounded(
        c: Context,
        color: String,
        stroke: String = "#E2DDCF"
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(color))
            cornerRadius = dp(c, 20).toFloat()
            setStroke(dp(c, 1), Color.parseColor(stroke))
        }
    }

    private fun card(c: Context): LinearLayout {
        return LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                dp(c, 18),
                dp(c, 17),
                dp(c, 18),
                dp(c, 17)
            )
            background = rounded(c, "#FFFEFA")
            elevation = dp(c, 2).toFloat()
        }
    }

    private fun add(parent: LinearLayout, child: LinearLayout) {
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.bottomMargin = dp(parent.context, 14)
        parent.addView(child, params)
    }

    private fun sectionTitle(c: Context, text: String): TextView =
        tv(c, text, 16f, "#394234", true).apply {
            setPadding(0, 0, 0, dp(c, 10))
        }

    fun build(c: Context): ScrollView {
        val now = Calendar.getInstance()
        val year = now.get(Calendar.YEAR)
        val month = now.get(Calendar.MONTH) + 1
        val day = now.get(Calendar.DAY_OF_MONTH)

        val scroll = ScrollView(c).apply {
            setBackgroundColor(Color.parseColor("#F3F0E6"))
            isFillViewport = true
        }

        val root = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                dp(c, 20),
                dp(c, 28),
                dp(c, 20),
                dp(c, 24)
            )
        }

        scroll.addView(root)

        // Header
        root.addView(
            tv(c, "DAYFLOW", 13f, "#8C805F", true).apply {
                letterSpacing = 0.18f
            }
        )

        root.addView(
            tv(c, "Good Day.", 32f, "#303A30", true).apply {
                setPadding(0, dp(c, 5), 0, dp(c, 3))
            }
        )

        root.addView(
            tv(
                c,
                "${year}년 ${month}월 ${day}일",
                14f,
                "#858477"
            ).apply {
                setPadding(0, 0, 0, dp(c, 22))
            }
        )

        // Weather card
        val weather = card(c)
        weather.addView(sectionTitle(c, "TODAY'S WEATHER"))
        weather.addView(
            tv(c, "오늘의 날씨", 19f, "#343A30", true)
        )
        weather.addView(
            tv(
                c,
                Weather.detail(c, year, month, day),
                14f,
                "#77786D"
            ).apply {
                setPadding(0, dp(c, 8), 0, 0)
            }
        )
        add(root, weather)

        // Fortune card
        val fortune = card(c)
        fortune.addView(sectionTitle(c, "TODAY'S FORTUNE"))

        fortune.addView(
            tv(c, "오늘의 운세", 19f, "#343A30", true)
        )

        fortune.addView(
            tv(
                c,
                Fortune.score(year, month, day, 0).toString() + "점",
                36f,
                "#A58A50",
                true
            ).apply {
                setPadding(0, dp(c, 5), 0, dp(c, 3))
            }
        )

        fortune.addView(
            tv(
                c,
                Fortune.message(year, month, day),
                14f,
                "#77786D"
            ).apply {
                setPadding(0, 0, 0, dp(c, 12))
            }
        )

        fortune.addView(
            tv(
                c,
                "금전  ${Fortune.score(year, month, day, 1)}점   " +
                    "사업  ${Fortune.score(year, month, day, 2)}점\n" +
                    "애정  ${Fortune.score(year, month, day, 3)}점   " +
                    "건강  ${Fortune.score(year, month, day, 4)}점\n" +
                    "행운의 숫자  ${Fortune.lucky(year, month, day)}",
                13f,
                "#66685D"
            )
        )
        add(root, fortune)

        // Schedule card
        val schedule = card(c)
        schedule.addView(sectionTitle(c, "TODAY'S SCHEDULE"))
        schedule.addView(
            tv(c, "오늘 일정", 19f, "#343A30", true).apply {
                setPadding(0, 0, 0, dp(c, 10))
            }
        )

        val events = Scheduler.loadEvents(c, year, month, day)

        if (events.isEmpty()) {
            schedule.addView(
                tv(c, "오늘 등록된 일정이 없습니다.", 14f, "#89897D")
            )
        }

        for (line in events) {
            val parts = line.split("|")
            if (parts.size < 3) continue

            val hour = parts[0].toIntOrNull() ?: 0
            val minute = parts[1].toIntOrNull() ?: 0

            val row = LinearLayout(c).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(c, 7), 0, dp(c, 7))
            }

            val time = tv(
                c,
                String.format("%02d:%02d", hour, minute),
                14f,
                "#A18752",
                true
            )

            val title = tv(
                c,
                parts[2],
                14f,
                "#45483F"
            ).apply {
                setPadding(dp(c, 14), 0, 0, 0)
            }

            row.addView(time)
            row.addView(
                title,
                LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1f
                )
            )
            schedule.addView(row)
        }

        add(root, schedule)

        root.addView(
            tv(
                c,
                "하루를 흘려보내지 않고, 차분하게 정리하는 시간.",
                12f,
                "#929080"
            ).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(c, 12), 0, dp(c, 18))
            }
        )

        return scroll
    }

    fun placeholder(c: Context, title: String): LinearLayout {
        return LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#F3F0E6"))
            setPadding(dp(c, 24), dp(c, 24), dp(c, 24), dp(c, 24))

            addView(
                tv(c, title, 24f, "#343A30", true).apply {
                    gravity = Gravity.CENTER
                }
            )

            addView(
                tv(c, "차분하게 정리하는 공간", 14f, "#858477").apply {
                    gravity = Gravity.CENTER
                    setPadding(0, dp(c, 10), 0, 0)
                }
            )
        }
    }
}


