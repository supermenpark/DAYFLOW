package com.dayflow.app

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

// 금빛 카드 버튼 목록 팝업의 한 칸 (header가 있으면 구분 제목이에요)
internal class LuxItem(
    val id: Int,
    val icon: String,
    val title: String,
    val sub: String = "",
    val tint: Int = 0,
    val header: String? = null
)

// DAYFLOW 스타일 팝업: 금빛 머리 + 금빛 카드 버튼 목록
// onPick: 고른 칸의 id / onClose: 아무것도 고르지 않고 닫았을 때
internal fun MainActivity.showLuxMenu(
    title: String,
    items: List<LuxItem>,
    closeLabel: String = "닫기",
    onClose: (() -> Unit)? = null,
    onPick: (Int) -> Unit
): AlertDialog {
    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    box.background = luxBackground(22, 0)
    box.setPadding(dp(14), dp(18), dp(14), dp(16))

    // ── 머리: 돌아가는 금빛 아이콘 + 제목 + 장식선 ──
    val parts = splitIcon(title)

    val head = LinearLayout(this)
    head.orientation = LinearLayout.VERTICAL
    head.gravity = Gravity.CENTER_HORIZONTAL

    if (parts.first.isNotEmpty()) {
        head.addView(
            luxBadge(parts.first, 56, 0),
            LinearLayout.LayoutParams(dp(56), dp(56))
        )
    }

    val titleView = serif(parts.second, 19f, true, "#3F4128")
    titleView.gravity = Gravity.CENTER
    titleView.setPadding(0, dp(10), 0, dp(6))
    head.addView(titleView)

    fun hairline(): View {
        val v = View(this)
        v.setBackgroundColor(Color.parseColor("#DCC98F"))
        return v
    }

    val ornament = LinearLayout(this)
    ornament.orientation = LinearLayout.HORIZONTAL
    ornament.gravity = Gravity.CENTER_VERTICAL
    ornament.addView(hairline(), LinearLayout.LayoutParams(0, dp(1), 1f))

    val diamond = TextView(this)
    diamond.text = "◆"
    diamond.textSize = 8f
    diamond.setTextColor(Color.parseColor("#B08A3C"))
    diamond.setPadding(dp(10), 0, dp(10), 0)
    ornament.addView(diamond)

    ornament.addView(hairline(), LinearLayout.LayoutParams(0, dp(1), 1f))

    val olp = LinearLayout.LayoutParams(-1, -2)
    olp.setMargins(dp(20), 0, dp(20), dp(4))
    head.addView(ornament, olp)

    box.addView(head, LinearLayout.LayoutParams(-1, -2))

    // ── 목록 ──
    var dlg: AlertDialog? = null
    var picked = false

    for (item in items) {
        val h = item.header
        if (h != null) {
            box.addView(luxSectionTitle(h))
        } else {
            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.topMargin = dp(8)

            // 아이콘이 없으면 작은 점을 붙여서, 한글 제목이 아이콘으로 잘못 나뉘지 않게 해요
            val text = if (item.icon.isEmpty()) "• " + item.title else item.icon + " " + item.title

            box.addView(
                nestedActionButton(text, item.sub, item.tint) {
                    picked = true
                    dlg?.dismiss()
                    onPick(item.id)
                },
                lp
            )
        }
    }

    val close = label(closeLabel, 14f, true)
    close.gravity = Gravity.CENTER
    styleButton(close, 0, 14)
    close.setPadding(0, dp(12), 0, dp(12))
    val cLp = LinearLayout.LayoutParams(-1, -2)
    cLp.topMargin = dp(14)
    close.setOnClickListener { dlg?.dismiss() }
    box.addView(close, cLp)

    val scroll = ScrollView(this)
    scroll.addView(box)

    val dialog = AlertDialog.Builder(this).setView(scroll).create()
    dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    dialog.setOnDismissListener {
        if (!picked) {
            val cb = onClose
            if (cb != null) cb()
        }
    }
    dlg = dialog
    dialog.show()
    return dialog
}
