package com.dayflow.app

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

// 바로가기 한 칸: 아이콘, 이름, 눌렀을 때 이동할 카드
internal class ShortcutItem(val icon: String, val title: String, val target: View)

// 기준 뷰 안에서 어떤 뷰의 세로 위치를 계산
private fun topIn(v: View, anchor: View): Int {
    var y = 0
    var cur: View? = v
    while (cur != null && cur !== anchor) {
        y += cur.top
        cur = cur.parent as? View
    }
    return y
}

// 스크롤 화면을 해당 카드 위치로 부드럽게 이동
internal fun MainActivity.scrollToView(scroll: ScrollView, target: View) {
    val content = scroll.getChildAt(0) ?: return
    scroll.post {
        scroll.smoothScrollTo(0, topIn(target, content) - dp(10))
    }
}

// 달력 바로 아래 '바로가기' 카드 (달력과 같은 크림색 + 움직이는 금빛 테두리)
internal fun MainActivity.homeShortcutCard(scroll: ScrollView, items: List<ShortcutItem>): View {
    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    box.background = goldBorder(softGradient(24, "#FCF8E8", "#E9E0BE", null), 24, 2f, 6000L)
    box.elevation = dp(4).toFloat()
    box.setPadding(dp(10), dp(12), dp(10), dp(12))

    val head = LinearLayout(this)
    head.orientation = LinearLayout.HORIZONTAL
    head.gravity = Gravity.CENTER_VERTICAL
    head.setPadding(dp(8), 0, dp(8), dp(8))
    head.addView(serif("바로가기", 16f, true, "#3F4128"))

    val sub = label("   누르면 그 카드로 이동해요", 11f, false)
    sub.setTextColor(Color.parseColor("#8A8470"))
    head.addView(sub)
    box.addView(head)

    var i = 0
    while (i < items.size) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL

        for (k in 0..3) {
            val idx = i + k
            val cell = LinearLayout(this)
            cell.orientation = LinearLayout.VERTICAL
            cell.gravity = Gravity.CENTER_HORIZONTAL

            if (idx < items.size) {
                val item = items[idx]
                cell.setPadding(0, dp(6), 0, dp(6))

                cell.addView(
                    luxBadge(item.icon, 46, idx),
                    LinearLayout.LayoutParams(dp(46), dp(46))
                )

                val name = label(item.title, 11.5f, true)
                name.setTextColor(Color.parseColor("#3F4128"))
                name.gravity = Gravity.CENTER
                name.maxLines = 1
                name.setPadding(0, dp(5), 0, 0)
                cell.addView(name)

                cell.setOnClickListener { scrollToView(scroll, item.target) }
            }

            row.addView(cell, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }

        box.addView(row, LinearLayout.LayoutParams(-1, -2))
        i += 4
    }

    return box
}

// 화면 아래에 떠 있는 안내 버튼 ("⌄ 아래에 더 있어요"). 위아래로 살짝 움직여요
internal fun MainActivity.scrollHintPill(scroll: ScrollView, jumpTo: View): View {
    val pill = TextView(this)
    pill.text = "⌄  아래에 바로가기·날씨·운세가 더 있어요"
    pill.textSize = 12f
    pill.typeface = heavyTypeface(true)
    pill.setTextColor(Color.parseColor("#F6F0D2"))
    pill.gravity = Gravity.CENTER
    pill.setPadding(dp(16), dp(9), dp(16), dp(9))
    pill.background = goldBorder(round("#E6343620", 18), 18, 1.8f, 3200L)
    pill.elevation = dp(6).toFloat()

    val bounce = ObjectAnimator.ofFloat(pill, "translationY", 0f, dp(5).toFloat())
    bounce.duration = 800
    bounce.repeatMode = ValueAnimator.REVERSE
    bounce.repeatCount = ValueAnimator.INFINITE
    bounce.start()

    // 화면에서 사라지면 움직임도 멈춰요
    pill.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) {}
        override fun onViewDetachedFromWindow(v: View) {
            bounce.cancel()
        }
    })

    pill.setOnClickListener { scrollToView(scroll, jumpTo) }
    return pill
}