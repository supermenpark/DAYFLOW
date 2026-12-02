package com.dayflow.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder

class AlarmService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") {
            AlarmRinger.stop(this)
            stopForeground(true)
            stopSelf()
            return START_NOT_STICKY
        }
        val title = intent?.getStringExtra("title") ?: "알림"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel("dayflow_alarm", "알람", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val imm = if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0

        val ring = Intent(this, AlarmRingActivity::class.java)
        ring.putExtra("title", title)
        ring.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val full = PendingIntent.getActivity(this, 1, ring, PendingIntent.FLAG_UPDATE_CURRENT or imm)

        val stop = Intent(this, AlarmService::class.java)
        stop.action = "STOP"
        val stopPi = PendingIntent.getService(this, 2, stop, PendingIntent.FLAG_UPDATE_CURRENT or imm)

        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "dayflow_alarm")
        else @Suppress("DEPRECATION") Notification.Builder(this)
        b.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("DAYFLOW 알람")
            .setContentText(title)
            .setCategory(Notification.CATEGORY_ALARM)
            .setOngoing(true)
            .setContentIntent(full)
            .setFullScreenIntent(full, true)

        if (Build.VERSION.SDK_INT >= 23) {
            val icon = Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel)
            b.addAction(Notification.Action.Builder(icon, "끄기", stopPi).build())
        }

        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(77, b.build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(77, b.build())
            }
        } catch (e: Exception) {
            // 알림 표시에 실패해도 소리는 울리게 계속 진행
        }

        // 알람 화면 직접 열기 (막히면 알림을 눌러서 열 수 있음)
        try {
            startActivity(ring)
        } catch (e: Exception) { }

        AlarmRinger.start(this)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        AlarmRinger.stop(this)
        super.onDestroy()
    }
}