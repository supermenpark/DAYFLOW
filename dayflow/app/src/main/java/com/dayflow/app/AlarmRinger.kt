package com.dayflow.app

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Vibrator

object AlarmRinger {
    private var player: MediaPlayer? = null

    @Volatile
    var ringing = false

    private fun p(c: Context) = c.getSharedPreferences("dayflow_alarm", Context.MODE_PRIVATE)

    fun uri(c: Context): Uri {
        val s = p(c).getString("uri", null)
        return if (s != null) Uri.parse(s) else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
    }

    fun setUri(c: Context, u: Uri?) {
        p(c).edit().putString("uri", u?.toString()).apply()
    }

    fun name(c: Context): String {
        return try {
            RingtoneManager.getRingtone(c, uri(c)).getTitle(c)
        } catch (e: Exception) {
            "기본 알람음"
        }
    }

    fun vibrate(c: Context): Boolean = p(c).getBoolean("vibrate", true)
    fun setVibrate(c: Context, on: Boolean) = p(c).edit().putBoolean("vibrate", on).apply()

    /** 끌 때까지 계속 반복 재생 */
    fun start(c: Context) {
        stop(c)
        ringing = true
        try {
            val m = MediaPlayer()
            m.setDataSource(c, uri(c))
            m.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            m.isLooping = true
            m.prepare()
            m.start()
            player = m
        } catch (e: Exception) {
            // 소리 재생 실패 시 진동만 동작
        }
        if (vibrate(c)) {
            @Suppress("DEPRECATION")
            (c.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator)
                .vibrate(longArrayOf(0, 700, 500), 0)
        }
    }

    fun stop(c: Context) {
        ringing = false
        try {
            player?.stop()
            player?.release()
        } catch (e: Exception) { }
        player = null
        @Suppress("DEPRECATION")
        (c.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).cancel()
    }

    /** 소리, 진동, 알람 서비스까지 전부 끄기 */
    fun stopAll(c: Context) {
        stop(c)
        try {
            val s = Intent(c, AlarmService::class.java)
            s.action = "STOP"
            c.startService(s)
        } catch (e: Exception) { }
    }
}