package com.dayflow.app

import android.app.AlertDialog
import android.content.DialogInterface
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.TextView

// DAYFLOW 하위 메뉴 공통 크림색 · 금빛 팝업 디자인
internal fun AlertDialog.Builder.showLuxPopup(): AlertDialog {

    val dialog = create()

    dialog.setOnShowListener {

        val density = dialog.context.resources
            .displayMetrics.density

        // 크림색 배경과 금빛 테두리
        val background = GradientDrawable().apply {
            setColor(Color.rgb(250, 247, 235))
            cornerRadius = 22f * density
            setStroke(
                (1.5f * density).toInt().coerceAtLeast(1),
                Color.rgb(190, 151, 72)
            )
        }

        dialog.window?.setBackgroundDrawable(background)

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

        // 본문 글자 색상
        dialog.findViewById<TextView>(android.R.id.message)
            ?.setTextColor(Color.rgb(65, 59, 43))

        // 확인 · 취소 · 닫기 버튼 색상
        val goldColor = Color.rgb(145, 108, 43)

        dialog.getButton(DialogInterface.BUTTON_POSITIVE)
            ?.setTextColor(goldColor)

        dialog.getButton(DialogInterface.BUTTON_NEGATIVE)
            ?.setTextColor(goldColor)

        dialog.getButton(DialogInterface.BUTTON_NEUTRAL)
            ?.setTextColor(goldColor)
    }

    dialog.show()

    return dialog
}