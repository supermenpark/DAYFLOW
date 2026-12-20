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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// 앱 데이터(일정·메모·D-day·기분·쇼핑·타임캡슐 등)를 휴대폰에 자동으로 복사해 두고,
// 앱을 지웠다 다시 설치하면 자동으로 불러오는 도구
//
// 저장 위치 1: Android/media/<앱>/DAYFLOW  (앱을 지워도 남아요, 권한 필요 없음)
// 저장 위치 2: 문서/DAYFLOW                  (눈에 보이는 사본, 직접 고를 때 사용)
object DataMirror {

    private const val FILE_NAME = "dayflow_backup.json"
    private const val PREV_NAME = "dayflow_backup_prev.json"
    private const val DIR_NAME = "DAYFLOW"

    // 문서 폴더 사본은 이 간격마다만 갱신해요
    private const val DOCS_INTERVAL = 6L * 60L * 60L * 1000L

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

    // ───────── 자동 저장 ─────────

    // 앱을 나갈 때마다 조용히 실행
    fun saveAuto(ctx: Context): Boolean {
        val text: String
        try {
            text = dump(ctx)
        } catch (_: Exception) {
            return false
        }

        // 데이터가 갑자기 크게 줄었다면 덮어쓰지 않아요 (복구 실패로 빈 데이터가 된 경우 보호)
        if (looksLikeDataLoss(ctx, text)) return true

        val okMedia = saveToMediaDir(ctx, text)

        var okDocs = false
        val now = System.currentTimeMillis()
        val last = prefs(ctx).getLong("docs_saved_at", 0L)
        if (!okMedia || now - last > DOCS_INTERVAL) {
            okDocs = if (Build.VERSION.SDK_INT >= 29) {
                saveWithMediaStore(ctx, text)
            } else {
                saveLegacyDocs(text)
            }
            if (okDocs) prefs(ctx).edit().putLong("docs_saved_at", now).apply()
        }
        return okMedia || okDocs
    }

    fun saveIfReady(ctx: Context) {
        if (isReady(ctx)) saveAuto(ctx)
    }

    // 직접 누르는 '백업 내보내기': 두 곳 모두에 바로 저장 (덮어쓰기 방지 없이)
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
        if (okDocs) {
            prefs(ctx).edit().putLong("docs_saved_at", System.currentTimeMillis()).apply()
        }
        return okMedia || okDocs
    }

    // ───────── 데이터 ↔ 글자(JSON) ─────────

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

    // 백업에 들어 있는 항목 수 (데이터 양을 비교하는 용도)
    private fun weight(text: String?): Int {
        if (text == null) return 0
        var count = 0
        var i = text.indexOf("\"t\":")
        while (i >= 0) {
            count++
            i = text.indexOf("\"t\":", i + 4)
        }
        return count
    }

    // 지금 저장하려는 데이터가 기존 백업보다 70% 넘게 줄었는지
    private fun looksLikeDataLoss(ctx: Context, text: String): Boolean {
        val old = readValid(mediaBackupFile(ctx)) ?: return false
        val before = weight(old)
        val after = weight(text)
        return before >= 20 && after * 10 < before * 3
    }

    // ───────── 저장 위치 1: 앱을 지워도 남는 전용 폴더 ─────────

    @Suppress("DEPRECATION")
    private fun mediaFolder(ctx: Context): File? {
        return try {
            var base: File? = null
            for (d in ctx.externalMediaDirs) {
                if (d != null) {
                    base = d
                    break
                }
            }
            if (base == null) null else File(base, DIR_NAME)
        } catch (_: Exception) {
            null
        }
    }

    private fun mediaBackupFile(ctx: Context): File? {
        val dir = mediaFolder(ctx) ?: return null
        return File(dir, FILE_NAME)
    }

    private fun mediaPrevFile(ctx: Context): File? {
        val dir = mediaFolder(ctx) ?: return null
        return File(dir, PREV_NAME)
    }

    private fun saveToMediaDir(ctx: Context, text: String): Boolean {
        return try {
            val dir = mediaFolder(ctx)
            if (dir == null) {
                false
            } else {
                if (!dir.exists()) dir.mkdirs()
                val main = File(dir, FILE_NAME)

                // 바뀌었다면 직전 사본을 따로 남겨 둠
                val old = readValid(main)
                if (old != null && old != text) {
                    try {
                        File(dir, PREV_NAME).writeText(old, Charsets.UTF_8)
                    } catch (_: Exception) {
                    }
                }

                // 임시 파일에 먼저 쓴 뒤 바꿔서, 저장 도중 꺼져도 기존 백업이 망가지지 않게 함
                val tmp = File(dir, FILE_NAME + ".tmp")
                tmp.writeText(text, Charsets.UTF_8)
                if (!tmp.renameTo(main)) {
                    main.writeText(text, Charsets.UTF_8)
                    tmp.delete()
                }
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    // 읽을 수 있고 형식이 맞는 백업만 돌려줌
    private fun readValid(f: File?): String? {
        return try {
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

    // ───────── 저장 위치 2: 문서/DAYFLOW 폴더 ─────────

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

    // 전용 폴더나 문서 폴더 어디든 이전 백업이 남아 있는지
    fun backupExists(ctx: Context): Boolean {
        val a = mediaBackupFile(ctx)
        if (a != null && a.exists() && a.length() > 0L) return true
        val b = mediaPrevFile(ctx)
        if (b != null && b.exists() && b.length() > 0L) return true
        return backupFolderExists()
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

    // ───────── 불러오기 ─────────

    // 자동으로 읽을 수 있는 가장 온전한 백업을 찾음 (접근이 막혀 있으면 null)
    fun readLatest(ctx: Context): String? {
        // 1순위: 앱을 지워도 남는 전용 폴더 (현재 사본과 직전 사본 중 더 온전한 쪽)
        val a = readValid(mediaBackupFile(ctx))
        val b = readValid(mediaPrevFile(ctx))
        if (a != null && b != null) {
            return if (weight(b) > weight(a) * 3) b else a
        }
        if (a != null) return a
        if (b != null) return b

        if (Build.VERSION.SDK_INT >= 29) {
            val found = readLatestFromMediaStore(ctx)
            if (found != null) return found
        }

        try {
            val f = File(docsDir(), FILE_NAME)
            if (f.canRead()) {
                val text = readValid(f)
                if (text != null) return text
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

    // ───────── 상태 확인 (MY → 백업·홈 배너) ─────────

    fun status(ctx: Context): String {
        val fmt = SimpleDateFormat("M월 d일 HH:mm", Locale.KOREA)
        val sb = StringBuilder()

        val main = mediaBackupFile(ctx)
        if (main == null) {
            sb.append("❌ 전용 폴더를 쓸 수 없는 폰이에요\n")
        } else if (readValid(main) != null) {
            val text = readValid(main)
            sb.append("✅ 전용 폴더 백업: ")
                .append(main.length() / 1024).append("KB · 항목 ")
                .append(weight(text)).append("개 · ")
                .append(fmt.format(Date(main.lastModified()))).append("\n")
        } else {
            sb.append("❌ 전용 폴더에 백업이 아직 없어요\n")
        }

        val prev = mediaPrevFile(ctx)
        if (prev != null && readValid(prev) != null) {
            sb.append("✅ 직전 사본도 있어요 (항목 ")
                .append(weight(readValid(prev))).append("개)\n")
        }

        val docs = if (Build.VERSION.SDK_INT >= 29) readLatestFromMediaStore(ctx) else null
        if (docs != null) {
            sb.append("✅ 문서/DAYFLOW 사본: 항목 ").append(weight(docs)).append("개\n")
        } else {
            sb.append("· 문서/DAYFLOW 사본: 아직 없거나 읽을 수 없어요\n")
        }

        sb.append("\n")
        sb.append(
            if (isReady(ctx)) {
                "자동 저장: 켜짐 (앱을 나갈 때마다 저장돼요)"
            } else {
                "자동 저장: 이전 데이터 복구 여부를 정하면 시작돼요"
            }
        )
        if (main != null) sb.append("\n\n위치: ").append(main.absolutePath)

        return sb.toString()
    }
}
