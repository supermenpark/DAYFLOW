package com.dayflow.app

import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast

// 판매 전에 아래 두 값을 본인 정보로 바꾸세요
internal val APP_SUPPORT_EMAIL = "your-email@example.com"
internal val APP_PRIVACY_URL = ""   // 개인정보처리방침 웹 주소 (플레이 콘솔에 넣는 주소와 같게)

// 지난번 앱이 멈췄을 때의 내용 (있으면 앱을 연 뒤 안내창으로 보여줘요)
internal var lastCrashText: String? = null

internal fun MainActivity.showLastCrashNotice() {
    val text = lastCrashText ?: return
    lastCrashText = null
    AlertDialog.Builder(this)
        .setTitle("지난번에 앱이 예기치 않게 종료됐어요")
        .setMessage("불편을 드려 죄송해요. 문제가 계속되면 아래 '내용 복사'를 눌러 문의에 붙여넣어 주세요.")
        .setPositiveButton("확인", null)
        .setNeutralButton("내용 복사") { _, _ ->
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("dayflow-error", text))
            Toast.makeText(this, "복사했어요", Toast.LENGTH_SHORT).show()
        }
        .show()
}

// 처음 실행할 때 한 번만 보여주는 시작 가이드
internal fun MainActivity.showFirstRunGuideIfNeeded() {
    val p = getSharedPreferences("dayflow_onboard", Context.MODE_PRIVATE)
    if (p.getBoolean("done", false)) return
    p.edit().putBoolean("done", true).apply()
    showGuidePage(0)
}

private fun MainActivity.showGuidePage(index: Int) {
    val icons = arrayOf("📅", "🔔", "💾")
    val titles = arrayOf("날짜를 눌러 시작해요", "알림을 놓치지 마세요", "내 기록은 안전해요")
    val bodies = arrayOf(
        "달력의 날짜를 누르면 일정·메모·기분을 한곳에서 관리할 수 있어요.\n날짜를 길게 누르면 쇼핑 링크도 바로 열려요.",
        "일정을 만들 때 당일·하루 전·이틀 전 알림을 고를 수 있고, 매일·매주·매월·매년 반복도 돼요.\n알림 권한은 꼭 허용해 주세요.",
        "앱을 지웠다 다시 설치해도 일정과 메모가 자동으로 돌아와요.\n직접 백업하고 싶다면 아래 MY 탭을 이용하세요."
    )
    val last = index == icons.size - 1

    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    box.gravity = Gravity.CENTER_HORIZONTAL
    box.background = luxBackground(24, 0)
    box.setPadding(dp(22), dp(26), dp(22), dp(18))

    box.addView(luxBadge(icons[index], 64, index), LinearLayout.LayoutParams(dp(64), dp(64)))

    val title = serif(titles[index], 20f, true, "#3F4128")
    title.gravity = Gravity.CENTER
    title.setPadding(0, dp(14), 0, dp(8))
    box.addView(title)

    val body = label(bodies[index], 14f, false)
    body.setTextColor(Color.parseColor("#5A5740"))
    body.gravity = Gravity.CENTER
    body.setLineSpacing(0f, 1.3f)
    box.addView(body)

    val dots = StringBuilder()
    for (i in icons.indices) dots.append(if (i == index) "●  " else "○  ")
    val dotView = label(dots.toString().trim(), 13f, false)
    dotView.setTextColor(Color.parseColor("#B08A3C"))
    dotView.gravity = Gravity.CENTER
    dotView.setPadding(0, dp(16), 0, dp(14))
    box.addView(dotView)

    val btnRow = LinearLayout(this)
    btnRow.orientation = LinearLayout.HORIZONTAL

    val skip = label("건너뛰기", 14f, true)
    skip.gravity = Gravity.CENTER
    styleButton(skip, 1, 14)
    skip.setPadding(0, dp(12), 0, dp(12))
    val slp = LinearLayout.LayoutParams(0, -2, 1f)
    slp.rightMargin = dp(6)
    if (!last) btnRow.addView(skip, slp)

    val next = label(if (last) "시작하기" else "다음 ›", 14f, true)
    next.gravity = Gravity.CENTER
    styleButton(next, 0, 14)
    next.setPadding(0, dp(12), 0, dp(12))
    btnRow.addView(next, LinearLayout.LayoutParams(0, -2, 1.4f))
    box.addView(btnRow, LinearLayout.LayoutParams(-1, -2))

    val dialog = AlertDialog.Builder(this).setView(box).create()
    dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    skip.setOnClickListener { dialog.dismiss() }
    next.setOnClickListener {
        dialog.dismiss()
        if (!last) showGuidePage(index + 1)
    }
    dialog.show()
}

// 앱 정보: 버전, 개인정보 안내, 문의
internal fun MainActivity.showAppInfoDialog() {
    val version = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: ""
    } catch (_: Exception) {
        ""
    }

    val box = LinearLayout(this)
    box.orientation = LinearLayout.VERTICAL
    box.background = luxBackground(22, 0)
    box.setPadding(dp(18), dp(16), dp(18), dp(16))

    val name = serif("DAYFLOW", 24f, true, "#3F4128")
    name.gravity = Gravity.CENTER
    box.addView(name)

    val ver = label(if (version.isEmpty()) "" else "버전 $version", 12f, false)
    ver.setTextColor(Color.parseColor("#8A8470"))
    ver.gravity = Gravity.CENTER
    ver.setPadding(0, dp(2), 0, dp(10))
    box.addView(ver)

    box.addView(luxSectionTitle("개인정보 안내"))

    val info = label(
        "• 일정·메모·기분·쇼핑 링크·타임캡슐은 이 휴대폰에 저장돼요.\n" +
            "• 날씨를 보여주기 위해 인터넷을 사용해요.\n" +
            "• 자동 백업 파일은 휴대폰 안의 DAYFLOW 폴더에 저장돼요.\n" +
            "• 운세는 재미로 보는 콘텐츠예요.",
        13f,
        false
    )
    info.setTextColor(Color.parseColor("#5A5740"))
    info.setLineSpacing(0f, 1.3f)
    box.addView(info)

    var dlg: AlertDialog? = null

    val mailLp = LinearLayout.LayoutParams(-1, -2)
    mailLp.topMargin = dp(14)
    box.addView(
        nestedActionButton("✉️ 문의하기", APP_SUPPORT_EMAIL, 1) {
            val i = Intent(Intent.ACTION_SENDTO)
            i.data = Uri.parse("mailto:")
            i.putExtra(Intent.EXTRA_EMAIL, arrayOf(APP_SUPPORT_EMAIL))
            i.putExtra(Intent.EXTRA_SUBJECT, "DAYFLOW 문의")
            try {
                startActivity(i)
            } catch (_: Exception) {
                Toast.makeText(this, "메일 앱을 열 수 없어요", Toast.LENGTH_SHORT).show()
            }
        },
        mailLp
    )

    if (APP_PRIVACY_URL.isNotEmpty()) {
        val pLp = LinearLayout.LayoutParams(-1, -2)
        pLp.topMargin = dp(8)
        box.addView(
            nestedActionButton("🔒 개인정보처리방침", "웹에서 보기", 2) {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(APP_PRIVACY_URL)))
                } catch (_: Exception) {
                    Toast.makeText(this, "브라우저를 열 수 없어요", Toast.LENGTH_SHORT).show()
                }
            },
            pLp
        )
    }

    val close = label("닫기", 14f, true)
    close.gravity = Gravity.CENTER
    styleButton(close, 0, 14)
    close.setPadding(0, dp(12), 0, dp(12))
    val cLp = LinearLayout.LayoutParams(-1, -2)
    cLp.topMargin = dp(12)
    close.setOnClickListener { dlg?.dismiss() }
    box.addView(close, cLp)

    val scroll = ScrollView(this)
    scroll.addView(box)

    val dialog = AlertDialog.Builder(this).setView(scroll).create()
    dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    dlg = dialog
    dialog.show()
}