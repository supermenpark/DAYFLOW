package com.dayflow.app

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

// 앱 데이터(일정·메모·D-day·생일 등)를 휴대폰 "문서/DAYFLOW" 폴더에 자동으로 복사해 두고,
// 재설치 후 다시 불러오는 도구
object DataMirror {

    private const val FILE_NAME = "dayflow_backup.json"
    private const val DIR_NAME = "DAYFLOW"

    // 백업에 넣지 않는 설정 파일
    private val EXCLUDED = setOf("crash", "dayflow_autobackup")

    fun prefs(ctx: Context) =
        ctx.getSharedPreferences("dayflow_autobackup", Context.MODE_PRIVATE)

    // 복구 여부 확인이 끝난 뒤에만 백업을 저장함 (재설치 직후 빈 데이터로 덮어쓰지 않기 위해)
    fun isReady(ctx: Context): Boolean {
        return prefs(ctx).getBoolean("decided", false)
    }

    fun markReady(ctx: Context) {
        prefs(ctx).edit().putBoolean("decided", true).apply()
    }

    fun saveIfReady(ctx: Context) {
        if (isReady(ctx)) save(ctx)
    }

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
    fun save(ctx: Context): Boolean {
        val text = try {
            dump(ctx)
        } catch (_: Exception) {
            return false
        }

        if (Build.VERSION.SDK_INT >= 29) {
            return try {
                val rel = Environment.DIRECTORY_DOCUMENTS + "/" + DIR_NAME + "/"
                val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

                var existing: Uri? = null
                ctx.contentResolver.query(
                    collection,
                    arrayOf(MediaStore.Files.FileColumns._ID),
                    MediaStore.Files.FileColumns.DISPLAY_NAME + " = ? AND " +
                        MediaStore.Files.FileColumns.RELATIVE_PATH + " = ?",
                    arrayOf(FILE_NAME, rel),
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        existing = Uri.withAppendedPath(collection, cursor.getLong(0).toString())
                    }
                }

                val target = existing ?: ctx.contentResolver.insert(
                    collection,
                    ContentValues().apply {
                        put(MediaStore.Files.FileColumns.DISPLAY_NAME, FILE_NAME)
                        put(MediaStore.Files.FileColumns.MIME_TYPE, "application/json")
                        put(MediaStore.Files.FileColumns.RELATIVE_PATH, rel)
                    }
                )

                if (target == null) {
                    false
                } else {
                    ctx.contentResolver.openOutputStream(target, "wt")?.use { out ->
                        out.write(text.toByteArray(Charsets.UTF_8))
                    }
                    true
                }
            } catch (_: Exception) {
                false
            }
        }

        return try {
            val dir = docsDir()
            if (!dir.exists()) dir.mkdirs()
            File(dir, FILE_NAME).writeText(text, Charsets.UTF_8)
            true
        } catch (_: Exception) {
            false
        }
    }

    // 자동으로 읽을 수 있는 가장 최근 백업을 찾음 (재설치 후 접근이 막혀 있으면 null)
    fun readLatest(ctx: Context): String? {
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                val rel = Environment.DIRECTORY_DOCUMENTS + "/" + DIR_NAME + "/"
                val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

                ctx.contentResolver.query(
                    collection,
                    arrayOf(MediaStore.Files.FileColumns._ID),
                    MediaStore.Files.FileColumns.DISPLAY_NAME + " LIKE ? AND " +
                        MediaStore.Files.FileColumns.RELATIVE_PATH + " = ?",
                    arrayOf("dayflow_backup%", rel),
                    MediaStore.Files.FileColumns.DATE_MODIFIED + " DESC"
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val uri = Uri.withAppendedPath(collection, cursor.getLong(0).toString())
                        val text = readFromUri(ctx, uri)
                        if (text != null && text.contains("\"prefs\"")) return text
                    }
                }
            } catch (_: Exception) {
            }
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

    // 사용자가 직접 고른 파일 읽기
    fun readFromUri(ctx: Context, uri: Uri): String? {
        return try {
            ctx.contentResolver.openInputStream(uri)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
        } catch (_: Exception) {
            null
        }
    }
}
