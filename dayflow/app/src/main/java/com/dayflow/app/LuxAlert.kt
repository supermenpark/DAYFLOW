package com.dayflow.app

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

// AlertDialog와 같은 방식으로 쓰는 DAYFLOW 금빛 팝업
class LuxAlert {

    class Builder(private val activity: Activity) {
        private var title = ""
        private var message: String? = null
        private var view: View? = null
        private var items: Array<out CharSequence>? = null
        private var onItem: ((Any?, Int) -> Unit)? = null
        private var okText: String? = null
        private var onOk: ((Any?, Int) -> Unit)? = null
        private var noText: String? = null
        private var onNo: ((Any?, Int) -> Unit)? = null

        fun setTitle(t: String) = apply { title = t }
        fun setMessage(m: String) = apply { message = m }
        fun setView(v: View) = apply { view = v }

        fun setItems(list: Array<out CharSequence>, on: (Any?, Int) -> Unit) = apply {
            items = list
            onItem = on
        }

        fun setPositiveButton(t: String, on: ((Any?, Int) -> Unit)?) = apply {
            okText = t
            onOk = on
        }

        fun setNegativeButton(t: String, on: ((Any?, Int) -> Unit)?) = apply {
            noText = t
            onNo = on
        }

        private fun dp(v: Int) = (v * activity.resources.displayMetrics.density).toInt()

        private fun gradient(top: String, bottom: String, radius: Int) =
            GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor(top), Color.parseColor(bottom))
            ).apply { cornerRadius = dp(radius).toFloat() }

        // 금빛 테두리 + 크림색 면
        private fun panel(radius: Int): Drawable {
            val layers = LayerDrawable(
                arrayOf<Drawable>(
                    gradient("#EBD38E", "#A98332", radius),
                    gradient("#FFFDF6", "#F3EAD3", radius - 1)
                )
            )
            val i = dp(2)
            layers.setLayerInset(1, i, i, i, i)
            return layers
        }

        private fun text(s: CharSequence, size: Float, color: String) =
            TextView(activity).apply {
                text = s
                textSize = size
                setTextColor(Color.parseColor(color))
                gravity = Gravity.CENTER
            }

        private fun line() = View(activity).apply {
            setBackgroundColor(Color.parseColor("#DCC98F"))
        }

        fun show(): AlertDialog {
            val box = LinearLayout(activity)
            box.orientation = LinearLayout.VERTICAL
            box.background = panel(22)
            box.setPadding(dp(14), dp(18), dp(14), dp(16))

            // 머리: 돌아가는 금빛 아이콘 + 명조 제목 + 장식선
            val icon = when {
                title.contains("삭제") -> "🗑"
                title.contains("날짜") -> "📅"
                title.contains("음악") -> "🎵"
                else -> "✨"
            }
            val oval = gradient("#FFFBEA", "#F1E3BC", 28)
            oval.shape = GradientDrawable.OVAL
            val badge = text(icon, 23f, "#5A5430")
            badge.background = GoldBorderDrawable(
                oval, dp(28).toFloat(), dp(2).toFloat(), 3000L, false
            )
            val badgeLp = LinearLayout.LayoutParams(dp(56), dp(56))
            badgeLp.gravity = Gravity.CENTER_HORIZONTAL
            box.addView(badge, badgeLp)

            val head = text(title, 19f, "#3F4128")
            head.typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            head.setPadding(0, dp(10), 0, dp(6))
            box.addView(head)

            val ornament = LinearLayout(activity)
            ornament.gravity = Gravity.CENTER_VERTICAL
            ornament.addView(line(), LinearLayout.LayoutParams(0, dp(1), 1f))
            val diamond = text("◆", 8f, "#B08A3C")
            diamond.setPadding(dp(10), 0, dp(10), 0)
            ornament.addView(diamond)
            ornament.addView(line(), LinearLayout.LayoutParams(0, dp(1), 1f))
            box.addView(ornament)

            val scroll = ScrollView(activity)
            scroll.addView(box)
            val dialog = AlertDialog.Builder(activity).setView(scroll).create()
            dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

            fun add(v: View, top: Int) {
                val lp = LinearLayout.LayoutParams(-1, -2)
                lp.topMargin = dp(top)
                box.addView(v, lp)
            }

            message?.let {
                val m = text(it, 14f, "#454438")
                m.setPadding(dp(6), dp(6), dp(6), dp(6))
                add(m, 8)
            }
            view?.let { add(it, 8) }

            items?.forEachIndexed { i, name ->
                val row = text("♪  $name", 14.5f, "#3F4128")
                row.gravity = Gravity.START
                row.background = panel(14)
                row.setPadding(dp(14), dp(14), dp(14), dp(14))
                row.setOnClickListener {
                    dialog.dismiss()
                    onItem?.invoke(dialog, i)
                }
                add(row, 8)
            }

            val buttons = LinearLayout(activity)
            fun button(label: String, on: ((Any?, Int) -> Unit)?) {
                val b = text(label, 15f, "#4A4D2E")
                b.setTypeface(null, Typeface.BOLD)
                b.background = panel(14)
                b.setPadding(0, dp(12), 0, dp(12))
                b.setOnClickListener {
                    box.clearFocus()
                    dialog.dismiss()
                    on?.invoke(dialog, 0)
                }
                val lp = LinearLayout.LayoutParams(0, -2, 1f)
                lp.setMargins(dp(4), 0, dp(4), 0)
                buttons.addView(b, lp)
            }
            noText?.let { button(it, onNo) }
            okText?.let { button(it, onOk) }
            add(buttons, 14)

            dialog.show()
            return dialog
        }
    }
}
