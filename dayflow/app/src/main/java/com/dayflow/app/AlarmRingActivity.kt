package com.dayflow.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class AlarmRingActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )
        val title = intent.getStringExtra("title") ?: "알림"
        val d = resources.displayMetrics.density

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.gravity = Gravity.CENTER
        root.setBackgroundColor(Color.parseColor("#F4F7FB"))
        root.setPadding((24 * d).toInt(), 0, (24 * d).toInt(), 0)

        val icon = TextView(this)
        icon.text = "⏰"
        icon.textSize = 56f
        icon.gravity = Gravity.CENTER
        root.addView(icon)

        val t = TextView(this)
        t.text = title
        t.textSize = 24f
        t.setTextColor(Color.parseColor("#26364A"))
        t.gravity = Gravity.CENTER
        t.setPadding(0, (16 * d).toInt(), 0, (40 * d).toInt())
        root.addView(t)

        fun pill(text: String, bg: String, fg: String): Button {
            val b = Button(this)
            b.text = text
            b.textSize = 17f
            b.setTextColor(Color.parseColor(fg))
            b.stateListAnimator = null
            val g = GradientDrawable()
            g.setColor(Color.parseColor(bg))
            g.cornerRadius = 30 * d
            b.background = g
            val lp = LinearLayout.LayoutParams(-1, (56 * d).toInt())
            lp.setMargins(0, (6 * d).toInt(), 0, (6 * d).toInt())
            root.addView(b, lp)
            return b
        }

        pill("5분 뒤 다시", "#DDE6F5", "#25477D").setOnClickListener {
            AlarmScheduler.snooze(this, title, 5)
            stopAlarm()
        }
        pill("끄기", "#2F7BE8", "#FFFFFF").setOnClickListener { stopAlarm() }

        setContentView(root)
    }

    private fun stopAlarm() {
        val s = Intent(this, AlarmService::class.java)
        s.action = "STOP"
        startService(s)
        finish()
    }
}