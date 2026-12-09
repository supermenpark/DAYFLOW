package com.dayflow.app

import android.app.Activity
import android.app.AlertDialog
import android.content.ContentValues
import android.content.Context
import android.content.DialogInterface
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.icu.util.ChineseCalendar
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.os.Environment
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.text.InputFilter
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale

// 앱 데이터(일정·메모·D-day·기분·생일 등)를 휴대폰에 자동으로 복사해 두고,
// 재설치 후 다시 불러오는 도구 (앱을 지워도 남는 전용 폴더 + 문서/DAYFLOW 폴더)
object DataMirror {

    private const val FILE_NAME = "dayflow_backup.json"
    private const val DIR_NAME = "DAYFLOW"

    // 백업에 넣지 않는 설정 파일
    private val EXCLUDED = setOf("crash", "dayflow_autobackup", "dayflow_lock")

    fun prefs(ctx: Context): android.content.SharedPreferences {
        return ctx.getSharedPreferences("dayflow_autobackup", Context.MODE_PRIVATE)
    }

    // 복구 여부 확인이 끝난 뒤에만 백업을 저장함 (재설치 직후 빈 데이터로 덮어쓰지 않기 위해)
    fun isReady(ctx: Context): Boolean {
        return prefs(ctx).getBoolean("decided", false)
    }

    fun markReady(ctx: Context) {
        prefs(ctx).edit().putBoolean("decided", true).apply()
    }

    // 자동 저장: 앱을 나갈 때마다 조용히 실행.
    // 앱을 지워도 남는 전용 폴더에 저장하고, 그게 안 되는 폰에서만 문서 폴더에도 저장함
    // (문서/DAYFLOW의 예전 백업 파일을 덮어쓰지 않도록 평소에는 건드리지 않음)
    fun saveAuto(ctx: Context): Boolean {
        val text: String
        try {
            text = dump(ctx)
        } catch (_: Exception) {
            return false
        }
        if (saveToMediaDir(ctx, text)) return true
        return if (Build.VERSION.SDK_INT >= 29) {
            saveWithMediaStore(ctx, text)
        } else {
            saveLegacyDocs(text)
        }
    }

    fun saveIfReady(ctx: Context) {
        if (isReady(ctx)) saveAuto(ctx)
    }

    @Suppress("DEPRECATION")
    private fun docsDir(): File {
        val docs = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        return File(docs, DIR_NAME)
    }

    fun backupFolderExists(): Boolean {
        return try {
            docsDir().exists()
        } catch (_: Exception) {
            false
        }
    }

    // 앱의 모든 설정 저장소를 글자(JSON)로 만듦
    fun dump(ctx: Context): String {
        val root = JSONObject()
        root.put("app", "dayflow")
        root.put("version", 1)
        root.put("savedAt", System.currentTimeMillis())

        val data = JSONObject()
        val dir = File(ctx.applicationInfo.dataDir, "shared_prefs")
        val files = dir.listFiles()

        if (files != null) {
            for (f in files) {
                if (!f.name.endsWith(".xml")) continue
                val name = f.name.removeSuffix(".xml")
                if (EXCLUDED.contains(name)) continue

                val all = ctx.getSharedPreferences(name, Context.MODE_PRIVATE).all
                if (all.isEmpty()) continue

                val p = JSONObject()
                for (entry in all.entries) {
                    val k = entry.key
                    val v = entry.value
                    val item = JSONObject()
                    if (v is String) {
                        item.put("t", "s")
                        item.put("v", v)
                    } else if (v is Int) {
                        item.put("t", "i")
                        item.put("v", v)
                    } else if (v is Long) {
                        item.put("t", "l")
                        item.put("v", v)
                    } else if (v is Boolean) {
                        item.put("t", "b")
                        item.put("v", v)
                    } else if (v is Float) {
                        item.put("t", "f")
                        item.put("v", v.toDouble())
                    } else if (v is Set<*>) {
                        val arr = JSONArray()
                        for (x in v) arr.put(x.toString())
                        item.put("t", "set")
                        item.put("v", arr)
                    } else {
                        continue
                    }
                    p.put(k, item)
                }
                data.put(name, p)
            }
        }

        root.put("prefs", data)
        return root.toString()
    }

    // 글자(JSON)로 저장된 데이터를 앱에 다시 넣음. 성공하면 복구한 설정 파일 수, 실패하면 -1
    fun restore(ctx: Context, text: String): Int {
        return try {
            val root = JSONObject(text)
            val data = root.getJSONObject("prefs")
            var count = 0

            val names = data.keys()
            while (names.hasNext()) {
                val name = names.next()
                if (EXCLUDED.contains(name)) continue

                val p = data.getJSONObject(name)
                val ed = ctx.getSharedPreferences(name, Context.MODE_PRIVATE).edit()

                val keys = p.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val item = p.getJSONObject(k)
                    val t = item.getString("t")
                    if (t == "s") {
                        ed.putString(k, item.getString("v"))
                    } else if (t == "i") {
                        ed.putInt(k, item.getInt("v"))
                    } else if (t == "l") {
                        ed.putLong(k, item.getLong("v"))
                    } else if (t == "b") {
                        ed.putBoolean(k, item.getBoolean("v"))
                    } else if (t == "f") {
                        ed.putFloat(k, item.getDouble("v").toFloat())
                    } else if (t == "set") {
                        val arr = item.getJSONArray("v")
                        val set = HashSet<String>()
                        for (i in 0 until arr.length()) set.add(arr.getString(i))
                        ed.putStringSet(k, set)
                    }
                }
                ed.commit()
                count++
            }
            count
        } catch (_: Exception) {
            -1
        }
    }

    // 문서/DAYFLOW 폴더에 저장
    // ───────── 앱을 지워도 남는 전용 폴더 (재설치 후 자동 복구용) ─────────
    // 휴대폰 저장공간/Android/media/<앱 패키지>/DAYFLOW 폴더는 별도 권한 없이 쓸 수 있고,
    // 앱을 삭제해도 남아 있어서 다시 설치하면 새 앱이 그대로 읽을 수 있음

    @Suppress("DEPRECATION")
    private fun mediaBackupFile(ctx: Context): File? {
        return try {
            var base: File? = null
            for (d in ctx.externalMediaDirs) {
                if (d != null) {
                    base = d
                    break
                }
            }
            if (base == null) null else File(File(base, DIR_NAME), FILE_NAME)
        } catch (_: Exception) {
            null
        }
    }

    private fun saveToMediaDir(ctx: Context, text: String): Boolean {
        return try {
            val f = mediaBackupFile(ctx)
            if (f == null) {
                false
            } else {
                val dir = f.parentFile
                if (dir != null && !dir.exists()) dir.mkdirs()
                // 임시 파일에 먼저 쓴 뒤 바꿔서, 저장 도중 꺼져도 기존 백업이 망가지지 않게 함
                val tmp = File(dir, FILE_NAME + ".tmp")
                tmp.writeText(text, Charsets.UTF_8)
                if (!tmp.renameTo(f)) {
                    f.writeText(text, Charsets.UTF_8)
                    tmp.delete()
                }
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun readFromMediaDir(ctx: Context): String? {
        return try {
            val f = mediaBackupFile(ctx)
            if (f != null && f.exists() && f.length() > 0L) {
                val text = f.readText(Charsets.UTF_8)
                if (text.contains("\"prefs\"")) text else null
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun saveLegacyDocs(text: String): Boolean {
        return try {
            val dir = docsDir()
            if (!dir.exists()) dir.mkdirs()
            File(dir, FILE_NAME).writeText(text, Charsets.UTF_8)
            true
        } catch (_: Exception) {
            false
        }
    }

    // 전용 폴더(자동 복구용)와 문서/DAYFLOW 폴더(눈에 보이는 사본) 두 곳에 저장
    fun save(ctx: Context): Boolean {
        val text: String
        try {
            text = dump(ctx)
        } catch (_: Exception) {
            return false
        }

        val okMedia = saveToMediaDir(ctx, text)
        val okDocs = if (Build.VERSION.SDK_INT >= 29) {
            saveWithMediaStore(ctx, text)
        } else {
            saveLegacyDocs(text)
        }
        return okMedia || okDocs
    }

    private fun saveWithMediaStore(ctx: Context, text: String): Boolean {
        return try {
            val rel = Environment.DIRECTORY_DOCUMENTS + "/" + DIR_NAME + "/"
            val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

            var existing: Uri? = null
            val cursor = ctx.contentResolver.query(
                collection,
                arrayOf(MediaStore.Files.FileColumns._ID),
                MediaStore.Files.FileColumns.DISPLAY_NAME + " = ? AND " +
                    MediaStore.Files.FileColumns.RELATIVE_PATH + " = ?",
                arrayOf(FILE_NAME, rel),
                null
            )
            if (cursor != null) {
                try {
                    if (cursor.moveToFirst()) {
                        existing = Uri.withAppendedPath(collection, cursor.getLong(0).toString())
                    }
                } finally {
                    cursor.close()
                }
            }

            var target: Uri? = existing
            if (target == null) {
                val values = ContentValues()
                values.put(MediaStore.Files.FileColumns.DISPLAY_NAME, FILE_NAME)
                values.put(MediaStore.Files.FileColumns.MIME_TYPE, "application/json")
                values.put(MediaStore.Files.FileColumns.RELATIVE_PATH, rel)
                target = ctx.contentResolver.insert(collection, values)
            }

            if (target == null) {
                false
            } else {
                val out = ctx.contentResolver.openOutputStream(target, "wt")
                if (out == null) {
                    false
                } else {
                    out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                    true
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    // 자동으로 읽을 수 있는 가장 최근 백업을 찾음 (재설치 후 접근이 막혀 있으면 null)
    fun readLatest(ctx: Context): String? {
        // 1순위: 앱을 지워도 남는 전용 폴더 (권한·파일 선택 없이 자동 복구)
        val fromMedia = readFromMediaDir(ctx)
        if (fromMedia != null) return fromMedia

        if (Build.VERSION.SDK_INT >= 29) {
            val found = readLatestFromMediaStore(ctx)
            if (found != null) return found
        }

        try {
            val f = File(docsDir(), FILE_NAME)
            if (f.exists() && f.canRead() && f.length() > 0L) {
                val text = f.readText(Charsets.UTF_8)
                if (text.contains("\"prefs\"")) return text
            }
        } catch (_: Exception) {
        }
        return null
    }

    private fun readLatestFromMediaStore(ctx: Context): String? {
        try {
            val rel = Environment.DIRECTORY_DOCUMENTS + "/" + DIR_NAME + "/"
            val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

            val cursor = ctx.contentResolver.query(
                collection,
                arrayOf(MediaStore.Files.FileColumns._ID),
                MediaStore.Files.FileColumns.DISPLAY_NAME + " LIKE ? AND " +
                    MediaStore.Files.FileColumns.RELATIVE_PATH + " = ?",
                arrayOf("dayflow_backup%", rel),
                MediaStore.Files.FileColumns.DATE_MODIFIED + " DESC"
            )
            if (cursor != null) {
                try {
                    while (cursor.moveToNext()) {
                        val uri = Uri.withAppendedPath(collection, cursor.getLong(0).toString())
                        val text = readFromUri(ctx, uri)
                        if (text != null && text.contains("\"prefs\"")) return text
                    }
                } finally {
                    cursor.close()
                }
            }
        } catch (_: Exception) {
        }
        return null
    }

    // 사용자가 직접 고른 파일 읽기
    fun readFromUri(ctx: Context, uri: Uri): String? {
        return try {
            val stream = ctx.contentResolver.openInputStream(uri)
            if (stream == null) {
                null
            } else {
                stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
        } catch (_: Exception) {
            null
        }
    }
}
