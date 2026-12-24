package com.dayflow.app

import android.app.AlertDialog
import android.content.DialogInterface
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.TextView

// DAYFLOW 하위 메뉴용 크림색 · 금빛 팝업 공통 디자인
internal fun AlertDialog.Builder.showLuxPopup(): AlertDialog {

    val dialog = create()

    dialog.setOnShowListener {

        // 크림색 바탕과 은은한 금빛 테두리
        val background = GradientDrawable().apply {
            setColor(Color.rgb(250, 247, 235))
            cornerRadius = 22f
            setStroke(2, Color.rgb(190, 151, 72))
        }

        dialog.window?.setBackgroundDrawable(background)

        // 팝업 버튼 금빛 계열
        val buttonColor = Color.rgb(145, 108, 43)

        dialog.getButton(DialogInterface.BUTTON_POSITIVE)
            ?.setTextColor(buttonColor)

        dialog.getButton(DialogInterface.BUTTON_NEGATIVE)
            ?.setTextColor(buttonColor)

        dialog.getButton(DialogInterface.BUTTON_NEUTRAL)
            ?.setTextColor(buttonColor)

        // 안내 문구 색상
        dialog.findViewById<TextView>(android.R.id.message)
            ?.setTextColor(Color.rgb(65, 59, 43))

        // 제목 색상
        val titleId = dialog.context.resources.getIdentifier(
            "alertTitle",
            "id",
            "android"
        )

        if (titleId != 0) {
            dialog.findViewById<TextView>(titleId)
                ?.setTextColor(Color.rgb(117, 86, 37))
        }
    }

    dialog.show()
    return dialog
}