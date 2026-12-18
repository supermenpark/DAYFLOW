
package com.dayflow.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object Scheduler {

    private fun prefs(c: Context) =
        c.getSharedPreferences("dayflow_cal", Context.MODE_PRIVATE)

    fun memoKey(y: Int, m: Int, d: Int) = "m_${y}_${m}_${d}"

    private fun evKey(y: Int, m: Int, d: Int) = "e_${y}_${m}_${d}"

    fun getMemo(c: Context, y: Int, m: Int, d: Int): String =
        prefs(c).getString(memoKey(y, m, d), "") ?: ""

    fun setMemo(c: Context, y: Int, m: Int, d: Int, text: String) {
        prefs(c).edit().apply {
            if (text.isEmpty()) remove(memoKey(y, m, d))
            else putString(memoKey(y, m, d), text)
        }.apply()
    }

    fun loadEvents(c: Context, y: Int, m: Int, d: Int): MutableList<String> {
        val raw = prefs(c).getString(evKey(y, m, d), "") ?: ""
        return raw.split("\n").filter { it.isNotEmpty() }.toMutableList()
    }

    fun saveEvents(c: Context, y: Int, m: Int, d: Int, list: List<String>) {
        prefs(c).edit().apply {
            if (list.isEmpty()) remove(evKey(y, m, d))
            else putString(evKey(y, m, d), list.joinToString("\n"))
        }.apply()
    }

    private fun alarmId(y: Int, m: Int, d: Int, h: Int, mi: Int, off: Int): Int {
        val date = ((y % 100) * 10000 + m * 100 + d).toLong()
        return (((date * 10000L + h * 100 + mi) * 3L + off) % 2000000000L).toInt()
    }

    private fun pending(c: Context, id: Int, intent: Intent): PendingIntent {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
        return PendingIntent.getBroadcast(c, id, intent, flags)
    }

    private fun makeAlarmTime(
        y: Int, m: Int, d: Int, h: Int, mi: Int, off: Int
    ): Calendar {
        return Calendar.getInstance().apply {
            clear()
            set(y, m - 1, d, h, mi, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_MONTH, -off)
        }
    }

    fun schedule(
        c: Context,
        y: Int,
        m: Int,
        d: Int,
        h: Int,
        mi: Int,
        off: Int,
        title: String
    ): Boolean {
        if (
            y !in 1920..2100 || m !in 1..12 ||
            h !in 0..23 || mi !in 0..59 ||
            off !in 0..2 || title.isBlank()
        ) return false

        val eventDate = Calendar.getInstance().apply {
            clear()
            setLenient(false)
            set(y, m - 1, d, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

        try {
            eventDate.timeInMillis
        } catch (_: Exception) {
            return false
        }

        val alarmTime = makeAlarmTime(y, m, d, h, mi, off)
        val trigger = alarmTime.timeInMillis

        if (trigger <= System.currentTimeMillis()) return false

        val id = alarmId(y, m, d, h, mi, off)
        val label = when (off) {
            0 -> "당일"
            1 -> "하루 전"
            else -> "이틀 전"
        }

        val text = String.format(
            "%s · %02d:%02d · %s",
            label, h, mi, title
        )

        val intent = Intent(c, AlarmReceiver::class.java).apply {
            action = "com.dayflow.app.EVENT_ALARM"
            putExtra("title", "DAYFLOW 일정")
            putExtra("text", text)
            putExtra("id", id)
            putExtra("eventYear", y)
            putExtra("eventMonth", m)
            putExtra("eventDay", d)
        }

        val pi = pending(c, id, intent)
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        return try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
            } else {
                try {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
                } catch (_: SecurityException) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun cancel(
        c: Context, y: Int, m: Int, d: Int,
        h: Int, mi: Int, off: Int
    ) {
        val id = alarmId(y, m, d, h, mi, off)
        val intent = Intent(c, AlarmReceiver::class.java).apply {
            action = "com.dayflow.app.EVENT_ALARM"
        }
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try {
            am.cancel(pending(c, id, intent))
        } catch (_: Exception) {
        }
    }
}
