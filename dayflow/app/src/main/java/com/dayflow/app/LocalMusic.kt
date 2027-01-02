package com.dayflow.app

import android.app.Activity
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import java.lang.ref.WeakReference

object LocalMusic {

    const val REQ = 88
    private const val PLAY = "▶"
    private const val PAUSE = "❚❚"

    // 권한 허용 직후 이어서 실행할 동작
    var pending: (() -> Unit)? = null

    private var app: Context? = null
    private var screen: WeakReference<View>? = null
    private var player: MediaPlayer? = null
    private var session: MediaSession? = null
    private var queue: List<Pair<String, String>> = emptyList() // 제목, 주소
    private var index = 0
    private var ready = false
    private var wantPlay = false
    private var fails = 0

    fun permission(): String {
        return if (Build.VERSION.SDK_INT >= 33) {
            "android.permission.READ_MEDIA_AUDIO"
        } else {
            "android.permission.READ_EXTERNAL_STORAGE"
        }
    }

    fun granted(a: Activity): Boolean {
        return a.checkSelfPermission(permission()) == PackageManager.PERMISSION_GRANTED
    }

    fun ask(a: Activity, then: () -> Unit) {
        pending = then
        a.requestPermissions(arrayOf(permission()), REQ)
    }

    fun onResult(requestCode: Int, grantResults: IntArray) {
        if (requestCode == REQ) {
            val ok = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
            val p = pending
            pending = null
            if (ok && p != null) p()
        }
    }

    fun list(c: Context): List<String> {
        val out = ArrayList<String>()
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val cols = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST
        )
        val sel = MediaStore.Audio.Media.IS_MUSIC + " != 0"
        try {
            c.contentResolver.query(
                uri, cols, sel, null, MediaStore.Audio.Media.TITLE + " ASC"
            )?.use { cur ->
                while (cur.moveToNext() && out.size < 1000) {
                    val title = (cur.getString(1) ?: "").replace("|", " ")
                    val artist = (cur.getString(2) ?: "").replace("|", " ")
                    val u = ContentUris.withAppendedId(uri, cur.getLong(0))
                    val name = if (artist.isEmpty() || artist == "<unknown>") title else "$title - $artist"
                    out.add(name + "|" + u.toString())
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun pick(a: Activity, done: (List<String>) -> Unit) {
        val items = list(a)
        if (items.isEmpty()) {
            Toast.makeText(a, "폰에서 음악을 찾지 못했어요.", Toast.LENGTH_LONG).show()
            return
        }
        val names = Array(items.size) { items[it].substringBefore("|") }
        val checked = BooleanArray(items.size)
        AlertDialog.Builder(a)
            .setTitle("담을 곡을 고르세요 (" + items.size + "곡)")
            .setMultiChoiceItems(names, checked) { _, which, isChecked ->
                checked[which] = isChecked
            }
            .setPositiveButton("저장") { _, _ ->
                done(items.filterIndexed { i, _ -> checked[i] })
            }
            .setNegativeButton("닫기", null)
            .show()
    }

    // ───────── 앱 안에서 재생 ─────────

    // 곡을 누르면 재생, 같은 곡을 다시 누르면 일시정지/계속
    fun play(c: Context, uri: String): Boolean {
        val context = c.applicationContext
        app = context
        watch(c)

        if (player != null && queue.getOrNull(index)?.second == uri) {
            if (wantPlay) pause() else resume()
            return true
        }

        val raw = context.getSharedPreferences("dayflow_music", Context.MODE_PRIVATE)
            .getString("list", "") ?: ""
        val songs = raw.split("\n").mapNotNull {
            val p = it.split("|")
            if (p.size > 1 && p[1].startsWith("content://")) {
                p[0] to p[1].replace("%7C", "|")
            } else {
                null
            }
        }
        val found = songs.indexOfFirst { it.second == uri }
        queue = if (found >= 0) songs else listOf("음악" to uri)
        index = if (found >= 0) found else 0
        fails = 0

        setup(context)
        start()
        return true
    }

    // ───────── 버튼 모양 바꾸기 ─────────

    // 화면이 다시 그려질 때마다 버튼 모양을 맞춤
    private fun watch(c: Context) {
        val root = (c as? Activity)?.window?.decorView ?: return
        if (screen?.get() === root) return
        screen = WeakReference(root)
        root.viewTreeObserver.addOnGlobalLayoutListener { paint(root) }
    }

    private fun paint(v: View) {
        if (v !is ViewGroup) return
        if (v.childCount >= 2) {
            val column = v.getChildAt(0) as? ViewGroup
            val button = v.getChildAt(1) as? TextView
            val title = column?.getChildAt(0) as? TextView
            if (button != null && title != null) {
                val now = button.text.toString()
                val name = title.text.toString()
                if ((now == PLAY || now == PAUSE) && name.startsWith("🎵 ")) {
                    val current = queue.getOrNull(index)?.first?.trim()
                    val next = if (wantPlay && name.removePrefix("🎵 ") == current) PAUSE else PLAY
                    if (now != next) button.text = next
                }
            }
        }
        for (i in 0 until v.childCount) paint(v.getChildAt(i))
    }

    private fun setup(c: Context) {
        if (session != null) return

        val s = MediaSession(c, "DAYFLOW")
        @Suppress("DEPRECATION")
        s.setFlags(
            MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or
                MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS
        )
        s.setCallback(object : MediaSession.Callback() {
            override fun onPlay() = resume()
            override fun onPause() = pause()
            override fun onStop() = pause()
            override fun onSkipToNext() = move(1)
            override fun onSkipToPrevious() = move(-1)
        })
        session = s

        // 이어폰이 빠지면 일시정지
        c.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                pause()
            }
        }, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
    }

    private val focus = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS ||
            change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
        ) {
            pause()
        }
    }

    @Suppress("DEPRECATION")
    private fun requestFocus() {
        val am = app?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
    }

    private fun start() {
        val c = app ?: return
        val song = queue.getOrNull(index) ?: return
        player?.release()
        ready = false
        wantPlay = true
        requestFocus()

        val p = MediaPlayer()
        player = p
        try {
            p.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            p.setDataSource(c, Uri.parse(song.second))
            p.setOnPreparedListener {
                ready = true
                fails = 0
                if (wantPlay) it.start()
                update()
            }
            p.setOnCompletionListener { move(1) }
            p.setOnErrorListener { _, _, _ ->
                skipBroken()
                true
            }
            p.prepareAsync()
            session?.isActive = true
            session?.setMetadata(
                MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_TITLE, song.first)
                    .build()
            )
            update()
            Toast.makeText(c, "▶ " + song.first, Toast.LENGTH_SHORT).show()
        } catch (_: Exception) {
            skipBroken()
        }
    }

    // 재생할 수 없는 곡은 건너뜀
    private fun skipBroken() {
        fails++
        if (fails < queue.size) {
            move(1)
        } else {
            wantPlay = false
            update()
            app?.let { Toast.makeText(it, "재생할 수 없어요", Toast.LENGTH_SHORT).show() }
        }
    }

    private fun move(step: Int) {
        if (queue.isEmpty()) return
        index = (index + step + queue.size) % queue.size
        start()
    }

    private fun pause() {
        wantPlay = false
        if (ready) player?.pause()
        update()
    }

    private fun resume() {
        if (player == null) return
        wantPlay = true
        requestFocus()
        if (ready) player?.start()
        update()
    }

    private fun update() {
        screen?.get()?.let { paint(it) }
        val state = if (wantPlay) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        val position = if (ready) player?.currentPosition?.toLong() ?: 0L else 0L
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS
                )
                .setState(state, position, if (wantPlay) 1f else 0f)
                .build()
        )
    }
}