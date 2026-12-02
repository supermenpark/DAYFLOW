package com.dayflow.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

object AlarmScheduler {
    private fun flags(): Int =
        PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)

    // 리시버를 거치지 않고 알람 서비스로 바로 연결
    private fun pending(c: Context, id: Int, title: String): PendingIntent {
        val i = Intent(c, AlarmService::class.java)
        i.putExtra("title", title)
        return if (Build.VERSION.SDK_INT >= 26) {
            PendingIntent.getForegroundService(c, id, i, flags())
        } else {
            PendingIntent.getService(c, id, i, flags())
        }
    }

    /** triggerAt: 울릴 시각(밀리초). 같은 id로 다시 부르면 덮어씀 */
    fun set(c: Context, id: Int, triggerAt: Long, title: String) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val show = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), flags())
        am.setAlarmClock(AlarmManager.AlarmClockInfo(triggerAt, show), pending(c, id, title))
    }

    fun cancel(c: Context, id: Int) {
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pending(c, id, ""))
    }

    fun snooze(c: Context, title: String, minutes: Int = 5) {
        set(c, 99999, System.currentTimeMillis() + minutes * 60_000L, title)
    }
}
