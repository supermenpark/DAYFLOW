
package com.dayflow.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {

        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val appContext = context.applicationContext

        val pendingResult = goAsync()

        Thread {
            try {
                val day = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 12)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }

                // 오늘부터 400일간 저장된 일정 알림 복원
                for (n in 0..400) {

                    val y = day.get(Calendar.YEAR)
                    val m = day.get(Calendar.MONTH) + 1
                    val d = day.get(Calendar.DAY_OF_MONTH)

                    val events = Scheduler.loadEvents(
                        appContext, y, m, d
                    )

                    for (event in events) {

                        val parts = event.split("|")
                        if (parts.size < 4) continue

                        if (
                            event.startsWith("[완료] ") ||
                            event.endsWith("|done")
                        ) continue

                        val h = parts[0].trim().toIntOrNull() ?: continue
                        val mi = parts[1].trim().toIntOrNull() ?: continue
                        val title = parts[2].trim()

                        if (
                            h !in 0..23 ||
                            mi !in 0..59 ||
                            title.isBlank()
                        ) continue

                        for (code in parts[3].split(",")) {
                            val off = code.trim().toIntOrNull() ?: continue
                            if (off !in 0..2) continue

                            Scheduler.schedule(
                                appContext,
                                y, m, d, h, mi, off, title
                            )
                        }
                    }

                    day.add(Calendar.DAY_OF_MONTH, 1)
                }
            } finally {
                pendingResult.finish()
            }
        }.start()
    }
}
