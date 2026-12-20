package com.dayflow.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object Scheduler {

    private const val PREF = "dayflow_cal"

    private fun prefs(context: Context) =
        context.getSharedPreferences(
            PREF,
            Context.MODE_PRIVATE
        )

    private fun eventKey(
        y: Int,
        m: Int,
        d: Int
    ) = "e_${y}_${m}_${d}"

    private fun memoKey(
        y: Int,
        m: Int,
        d: Int
    ) = "memo_${y}_${m}_${d}"

    fun loadEvents(
        context: Context,
        y: Int,
        m: Int,
        d: Int
    ): MutableList<String> {

        val raw = prefs(context).getString(
            eventKey(y, m, d),
            ""
        ) ?: ""

        return raw.split("\n")
            .filter { it.isNotBlank() }
            .toMutableList()
    }

    fun saveEvents(
        context: Context,
        y: Int,
        m: Int,
        d: Int,
        events: List<String>
    ) {

        prefs(context).edit()
            .putString(
                eventKey(y, m, d),
                events.joinToString("\n")
            )
            .apply()
    }

    fun getMemo(
        context: Context,
        y: Int,
        m: Int,
        d: Int
    ): String {

        return prefs(context).getString(
            memoKey(y, m, d),
            ""
        ) ?: ""
    }

    fun setMemo(
        context: Context,
        y: Int,
        m: Int,
        d: Int,
        memo: String
    ) {

        prefs(context).edit()
            .putString(
                memoKey(y, m, d),
                memo
            )
            .apply()
    }

    private fun alarmId(
        y: Int,
        m: Int,
        d: Int,
        h: Int,
        mi: Int,
        offset: Int
    ): Int {

        var result = 17

        val values = intArrayOf(
            y,
            m,
            d,
            h,
            mi,
            offset
        )

        for (value in values) {
            result = result * 31 + value
        }

        return result and 0x7fffffff
    }

    private fun alarmIntent(
        context: Context,
        y: Int,
        m: Int,
        d: Int,
        h: Int,
        mi: Int,
        offset: Int,
        title: String
    ): PendingIntent {

        val intent = Intent(
            context,
            AlarmReceiver::class.java
        ).apply {
            putExtra("year", y)
            putExtra("month", m)
            putExtra("day", d)
            putExtra("hour", h)
            putExtra("minute", mi)
            putExtra("offset", offset)
            putExtra("title", title)
        }

        return PendingIntent.getBroadcast(
            context,
            alarmId(y, m, d, h, mi, offset),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun schedule(
        context: Context,
        y: Int,
        m: Int,
        d: Int,
        h: Int,
        mi: Int,
        offset: Int,
        title: String
    ): Boolean {

        if (
            y !in 1920..2100 ||
            m !in 1..12 ||
            h !in 0..23 ||
            mi !in 0..59 ||
            offset !in 0..2 ||
            d !in 1..31
        ) {
            return false
        }

        val calendar = Calendar.getInstance().apply {
            isLenient = false
            clear()
        }

        try {

            calendar.set(
                y,
                m - 1,
                d,
                h,
                mi,
                0
            )

            calendar.set(
                Calendar.MILLISECOND,
                0
            )

            // 잘못된 날짜인지 확인
            calendar.timeInMillis

        } catch (_: Exception) {
            return false
        }

        // 알림 날짜 계산
        calendar.add(
            Calendar.DAY_OF_MONTH,
            -offset
        )

        val triggerAt = calendar.timeInMillis

        // 이미 지난 시간은 예약하지 않음
        if (triggerAt <= System.currentTimeMillis()) {
            return false
        }

        val manager = context.getSystemService(
            Context.ALARM_SERVICE
        ) as AlarmManager

        val pending = alarmIntent(
            context,
            y,
            m,
            d,
            h,
            mi,
            offset,
            title
        )

        return try {

            if (
                Build.VERSION.SDK_INT >=
                Build.VERSION_CODES.S
            ) {

                if (manager.canScheduleExactAlarms()) {

                    manager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAt,
                        pending
                    )

                } else {

                    manager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        triggerAt,
                        pending
                    )
                }

            } else if (
                Build.VERSION.SDK_INT >=
                Build.VERSION_CODES.M
            ) {

                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pending
                )

            } else {

                manager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pending
                )
            }

            true

        } catch (_: SecurityException) {

            try {

                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pending
                )

                true

            } catch (_: Exception) {
                false
            }

        } catch (_: Exception) {
            false
        }
    }

    fun cancel(
        context: Context,
        y: Int,
        m: Int,
        d: Int,
        h: Int,
        mi: Int,
        offset: Int
    ) {

        val manager = context.getSystemService(
            Context.ALARM_SERVICE
        ) as AlarmManager

        val pending = alarmIntent(
            context,
            y,
            m,
            d,
            h,
            mi,
            offset,
            ""
        )

        manager.cancel(pending)
        pending.cancel()
    }
}