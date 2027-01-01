package com.dayflow.app

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

object MemoView {

    private const val REQ_CAMERA = 1101
    private const val INK = "#2B2A1C"
    private const val SUB = "#77735A"
    private const val LIGHT = "#F6F0D2"
    private const val OLIVE = "#4A4D2E"

    private var grid = false

    private fun dp(c: Context, v: Int): Int =
        (v * c.resources.displayMetrics.density).toInt()

    private fun tv(c: Context, s: String, size: Float, bold: Boolean, color: String): TextView {
        val t = TextView(c)
        t.text = s
        t.textSize = size
        t.setTextColor(Color.parseColor(color))
        if (bold) t.setTypeface(null, Typeface.BOLD)
        return t
    }

    // ───────── 디자인 ─────────

    private fun gradient(c: Context, r: Int, top: String, bottom: String, edge: String?): GradientDrawable {
        val g = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor(top), Color.parseColor(bottom))
        )
        g.cornerRadius = dp(c, r).toFloat()
        if (edge != null) g.setStroke(dp(c, 1), Color.parseColor(edge))
        return g
    }

    private fun cream(c: Context, r: Int): Drawable =
        gradient(c, r, "#FCF8E8", "#E9E0BE", "#C4AD70")

    private fun soft(c: Context, r: Int): Drawable =
        gradient(c, r, "#FBF8F0", "#EFE6C6", "#D8CCB4")

    private fun olive(c: Context, r: Int): Drawable {
        val m = c as? MainActivity
        val top = m?.pal()?.dark1 ?: "#5C6138"
        val bottom = m?.pal()?.dark2 ?: "#3F4326"
        val base = gradient(c, r, top, bottom, null)
        return m?.goldBorder(base, r, 2f, 5000L) ?: base
    }

    private fun button(c: Context, text: String, main: Boolean): TextView {
        val b = tv(c, text, 14f, true, if (main) LIGHT else OLIVE)
        b.gravity = Gravity.CENTER
        b.background = if (main) olive(c, 18) else soft(c, 18)
        b.setPadding(dp(c, 10), dp(c, 12), dp(c, 10), dp(c, 12))
        return b
    }

    private fun refresh(c: Context, sv: ScrollView) {
        val p = sv.parent
        if (p is ViewGroup) {
            val k = p.indexOfChild(sv)
            p.removeViewAt(k)
            p.addView(build(c), k, FrameLayout.LayoutParams(-1, -1))
        }
    }

    // ───────── 사진 저장 ─────────

    private fun prefs(c: Context) =
        c.getSharedPreferences("dayflow_photo", Context.MODE_PRIVATE)

    private fun key(y: Int, m: Int, d: Int) = "d_$y-$m-$d"

    private fun photos(c: Context, k: String): MutableList<String> =
        (prefs(c).getString(k, "") ?: "").split("\n").filter { it.isNotEmpty() }.toMutableList()

    private fun savePhotos(c: Context, k: String, list: List<String>) {
        prefs(c).edit().putString(k, list.joinToString("\n")).apply()
    }

    private fun remove(c: Context, uri: Uri) {
        try {
            c.contentResolver.delete(uri, null, null)
        } catch (_: Exception) {
        }
    }

    private fun takePhoto(c: Context, y: Int, m: Int, d: Int) {
        val a = c as? Activity ?: return
        var uri: Uri? = null
        try {
            val v = ContentValues()
            v.put(MediaStore.Images.Media.DISPLAY_NAME, "dayflow_" + System.currentTimeMillis() + ".jpg")
            v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= 29) {
                v.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/DAYFLOW")
            }
            uri = a.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v)
            if (uri == null) throw IllegalStateException()

            // 카메라에서 돌아왔을 때 붙일 수 있게 먼저 기억해 둠
            prefs(a).edit()
                .putString("pending_uri", uri.toString())
                .putString("pending_day", key(y, m, d))
                .commit()

            val i = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
            i.putExtra(MediaStore.EXTRA_OUTPUT, uri)
            i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            a.startActivityForResult(i, REQ_CAMERA)
        } catch (e: Exception) {
            uri?.let { remove(a, it) }
            prefs(a).edit().remove("pending_uri").remove("pending_day").apply()
            val msg = if (e is SecurityException) "설정에서 카메라 권한을 허용해 주세요" else "카메라를 열 수 없어요"
            Toast.makeText(a, msg, Toast.LENGTH_SHORT).show()
        }
    }

    // 찍었으면 메모 날짜에 붙이고, 취소했으면 빈 파일을 지움
    private fun finishPending(c: Context) {
        val p = prefs(c)
        val uriText = p.getString("pending_uri", null) ?: return
        val day = p.getString("pending_day", null)
        p.edit().remove("pending_uri").remove("pending_day").apply()

        val uri = Uri.parse(uriText)
        val taken = try {
            c.contentResolver.openInputStream(uri)?.use { it.read() != -1 } ?: false
        } catch (_: Exception) {
            false
        }

        if (taken && day != null) {
            val list = photos(c, day)
            list.add(uriText)
            savePhotos(c, day, list)
            Toast.makeText(c, "사진을 메모에 붙였어요", Toast.LENGTH_SHORT).show()
        } else {
            remove(c, uri)
        }
    }

    // ───────── 사진 보기 ─────────

    private fun decode(c: Context, uri: Uri, size: Int): Bitmap? {
        return try {
            val o = BitmapFactory.Options()
            o.inJustDecodeBounds = true
            c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
            var sample = 1
            while (maxOf(o.outWidth, o.outHeight) / sample > size) sample *= 2
            o.inJustDecodeBounds = false
            o.inSampleSize = sample
            val b = c.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
                ?: return null

            // 세로로 찍은 사진이 눕지 않게 방향 맞추기
            var degree = 0f
            if (Build.VERSION.SDK_INT >= 24) {
                c.contentResolver.openInputStream(uri)?.use {
                    degree = when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                }
            }
            if (degree == 0f) {
                b
            } else {
                val mx = Matrix()
                mx.postRotate(degree)
                Bitmap.createBitmap(b, 0, 0, b.width, b.height, mx, true)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun load(c: Context, iv: ImageView, uri: String, size: Int) {
        val a = c as? Activity ?: return
        Thread {
            val b = decode(a, Uri.parse(uri), size)
            a.runOnUiThread {
                if (b != null) iv.setImageBitmap(b)
                else iv.setImageResource(android.R.drawable.ic_menu_report_image)
            }
        }.start()
    }

    private fun showPhoto(c: Context, sv: ScrollView, k: String, uri: String) {
        val d = Dialog(c)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val box = LinearLayout(c)
        box.orientation = LinearLayout.VERTICAL
        box.background = cream(c, 22)
        box.setPadding(dp(c, 12), dp(c, 12), dp(c, 12), dp(c, 12))

        val iv = ImageView(c)
        iv.scaleType = ImageView.ScaleType.FIT_CENTER
        load(c, iv, uri, 1600)
        box.addView(iv, LinearLayout.LayoutParams(-1, (c.resources.displayMetrics.heightPixels * 0.65f).toInt()))

        val row = LinearLayout(c)
        val del = button(c, "🗑 삭제", false)
        val close = button(c, "닫기", true)
        val lp1 = LinearLayout.LayoutParams(0, -2, 1f)
        lp1.setMargins(0, 0, dp(c, 5), 0)
        val lp2 = LinearLayout.LayoutParams(0, -2, 1f)
        lp2.setMargins(dp(c, 5), 0, 0, 0)
        row.addView(del, lp1)
        row.addView(close, lp2)
        val rlp = LinearLayout.LayoutParams(-1, -2)
        rlp.topMargin = dp(c, 10)
        box.addView(row, rlp)

        close.setOnClickListener { d.dismiss() }
        del.setOnClickListener {
            AlertDialog.Builder(c)
                .setMessage("이 사진을 삭제할까요? 갤러리에서도 지워져요.")
                .setPositiveButton("삭제") { _, _ ->
                    val list = photos(c, k)
                    list.remove(uri)
                    savePhotos(c, k, list)
                    remove(c, Uri.parse(uri))
                    d.dismiss()
                    refresh(c, sv)
                }
                .setNegativeButton("취소", null)
                .show()
        }

        d.setContentView(box)
        d.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        d.show()
        d.window?.setLayout((c.resources.displayMetrics.widthPixels * 0.94f).toInt(), -2)
    }

    // ───────── 메모 카드 ─────────

    private fun card(c: Context, sv: ScrollView, y: Int, m: Int, d: Int, text: String): LinearLayout {
        val outer = LinearLayout(c)
        outer.orientation = LinearLayout.VERTICAL
        outer.background = cream(c, 18)
        outer.setPadding(dp(c, 12), dp(c, 10), dp(c, 10), dp(c, 12))

        val head = LinearLayout(c)
        head.gravity = Gravity.CENTER_VERTICAL
        head.addView(tv(c, "📅 ${m}월 ${d}일", 14f, true, "#88713D"), LinearLayout.LayoutParams(0, -2, 1f))

        val cam = tv(c, "📷", 15f, false, OLIVE)
        cam.gravity = Gravity.CENTER
        cam.background = soft(c, 17)
        cam.setOnClickListener { takePhoto(c, y, m, d) }
        head.addView(cam, LinearLayout.LayoutParams(dp(c, 34), dp(c, 34)))

        if (!grid) {
            val pen = tv(c, "✎", 16f, true, OLIVE)
            pen.gravity = Gravity.CENTER
            pen.background = soft(c, 17)
            val plp = LinearLayout.LayoutParams(dp(c, 34), dp(c, 34))
            plp.leftMargin = dp(c, 8)
            head.addView(pen, plp)
            pen.setOnClickListener { outer.performClick() }
        }
        outer.addView(head)

        if (text.isNotEmpty()) {
            val body = tv(c, text, 15f, false, INK)
            body.maxLines = if (grid) 4 else 8
            body.setPadding(0, dp(c, 6), 0, 0)
            outer.addView(body)
        }

        val k = key(y, m, d)
        val list = photos(c, k)
        if (list.isNotEmpty()) {
            val row = LinearLayout(c)
            for (uri in list) {
                val iv = ImageView(c)
                iv.scaleType = ImageView.ScaleType.CENTER_CROP
                iv.background = soft(c, 10)
                iv.clipToOutline = true
                load(c, iv, uri, 320)
                iv.setOnClickListener { showPhoto(c, sv, k, uri) }
                val lp = LinearLayout.LayoutParams(dp(c, 72), dp(c, 72))
                lp.rightMargin = dp(c, 6)
                row.addView(iv, lp)
            }
            val hs = HorizontalScrollView(c)
            hs.isHorizontalScrollBarEnabled = false
            hs.addView(row)
            val hlp = LinearLayout.LayoutParams(-1, -2)
            hlp.topMargin = dp(c, 8)
            outer.addView(hs, hlp)
        }

        outer.setOnClickListener {
            val intent = Intent(c, DayActivity::class.java)
            intent.putExtra("y", y)
            intent.putExtra("m", m)
            intent.putExtra("d", d)
            c.startActivity(intent)
        }
        return outer
    }

    // ───────── 메모 화면 ─────────

    fun build(c: Context): ScrollView {
        finishPending(c)

        val sv = ScrollView(c)
        sv.setBackgroundColor(Color.TRANSPARENT)
        val root = LinearLayout(c)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(c, 12), dp(c, 8), dp(c, 12), dp(c, 24))
        sv.addView(root)

        // 위 메모장에서 고른 날짜에 사진을 붙임 (없으면 오늘)
        val now = Calendar.getInstance()
        val day = (c as? MainActivity)?.nestedDay ?: Triple(
            now.get(Calendar.YEAR),
            now.get(Calendar.MONTH) + 1,
            now.get(Calendar.DAY_OF_MONTH)
        )

        val camera = button(c, "📷 ${day.second}월 ${day.third}일 사진 찍기", true)
        camera.setOnClickListener { takePhoto(c, day.first, day.second, day.third) }
        root.addView(camera, LinearLayout.LayoutParams(-1, -2))

        val toggle = button(c, if (grid) "포스트잇 모양으로 보기" else "바둑판 모양으로 보기", false)
        toggle.setOnClickListener {
            grid = !grid
            refresh(c, sv)
        }
        val tlp = LinearLayout.LayoutParams(-1, -2)
        tlp.setMargins(0, dp(c, 8), 0, dp(c, 6))
        root.addView(toggle, tlp)

        val cur = Calendar.getInstance()
        cur.set(now.get(Calendar.YEAR) - 1, 0, 1, 12, 0, 0)

        val items = ArrayList<IntArray>()
        val texts = ArrayList<String>()
        for (n in 0..1100) {
            val y = cur.get(Calendar.YEAR)
            val m = cur.get(Calendar.MONTH) + 1
            val d = cur.get(Calendar.DAY_OF_MONTH)
            val memo = Scheduler.getMemo(c, y, m, d)
            if (memo.isNotEmpty() || photos(c, key(y, m, d)).isNotEmpty()) {
                items.add(intArrayOf(y, m, d))
                texts.add(memo)
            }
            cur.add(Calendar.DAY_OF_MONTH, 1)
        }

        if (items.isEmpty()) {
            val none = tv(c, "저장된 메모가 없어요.\n메모를 남기거나 사진을 찍어 보세요.", 14f, false, SUB)
            none.gravity = Gravity.CENTER
            none.background = soft(c, 18)
            none.setPadding(dp(c, 12), dp(c, 20), dp(c, 12), dp(c, 20))
            root.addView(none)
            return sv
        }

        val cols = if (grid) 2 else 1
        var i = 0
        while (i < items.size) {
            val row = LinearLayout(c)
            for (k in 0 until cols) {
                val idx = i + k
                val lp = LinearLayout.LayoutParams(0, -2, 1f)
                lp.setMargins(dp(c, 4), dp(c, 6), dp(c, 4), dp(c, 6))
                if (idx < items.size) {
                    val item = items[idx]
                    row.addView(card(c, sv, item[0], item[1], item[2], texts[idx]), lp)
                } else {
                    row.addView(TextView(c), lp)
                }
            }
            root.addView(row)
            i += cols
        }
        return sv
    }
}

typealias View2 = LinearLayout
