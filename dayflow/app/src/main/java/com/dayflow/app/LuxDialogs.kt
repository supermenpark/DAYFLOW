package com.dayflow.app

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView

// 금빛 카드 버튼 목록 팝업의 한 칸 (header가 있으면 구분 제목이에요)
internal class LuxItem(
    val id: Int,
    val icon: String,
    val title: String,
    val sub: String = "",
    val tint: Int = 0,
    val header: String? = null
)

// ☰ 메뉴처럼 금빛 카드 버튼으로 된 목록 팝업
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
    box.setPadding(dp(14), dp(6), dp(14), dp(16))

    box.addView(luxSectionTitle(title))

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