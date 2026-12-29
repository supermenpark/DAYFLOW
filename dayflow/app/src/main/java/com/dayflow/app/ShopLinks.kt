package com.dayflow.app

import android.app.AlertDialog
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.SystemClock
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

// 날짜별 쇼핑 링크 + 구매 후 도착일 알림
object ShopLinks {
    private const val PREF = "dayflow_shop"
    private const val KEY_H = "alert_h"
    private const val KEY_M = "alert_m"
    private const val KEY_MALLS = "malls"

    // 저장·삭제할 때마다 호출돼요 (화면 표시를 새로 그리는 데 씀)
    var onChanged: (() -> Unit)? = null

    // done: 구매 완료, ay/am/ad: 도착 예정일, ev: 도착일에 등록한 일정(지울 때 찾는 용도)
    class Item(
        val name: String,
        val url: String,
        val price: Long,
        val done: Boolean = false,
        val ay: Int = 0,
        val am: Int = 0,
        val ad: Int = 0,
        val ev: String = ""
    )

    class Mall(val name: String, val url: String)

    // 쇼핑앱을 열고 나간 기록 (돌아오면 "구매하셨나요?"를 물어요)
    private class Pending(
        val name: String,
        val url: String,
        val y: Int,
        val m: Int,
        val d: Int,
        val at: Long
    )

    private var pending: Pending? = null

    // DAYFLOW에서 쇼핑몰을 둘러보러 나간 기록 (돌아와서 복사한 링크를 확인해요)
    private class Browse(val y: Int, val m: Int, val d: Int, val before: String, val at: Long)

    private var browsing: Browse? = null

    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    private fun key(y: Int, m: Int, d: Int) = "$y-$m-$d"

    private fun isKorean() = Locale.getDefault().language == "ko"

    // ───────── 저장 / 불러오기 ─────────

    fun load(c: Context, y: Int, m: Int, d: Int): MutableList<Item> {
        val out = mutableListOf<Item>()
        val raw = prefs(c).getString(key(y, m, d), null) ?: return out
        try {
            val a = JSONArray(raw)
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                out.add(
                    Item(
                        o.optString("name"),
                        o.optString("url"),
                        o.optLong("price", 0L),
                        o.optBoolean("done", false),
                        o.optInt("ay", 0),
                        o.optInt("am", 0),
                        o.optInt("ad", 0),
                        o.optString("ev", "")
                    )
                )
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun save(c: Context, y: Int, m: Int, d: Int, list: List<Item>) {
        val a = JSONArray()
        list.forEach {
            a.put(
                JSONObject()
                    .put("name", it.name)
                    .put("url", it.url)
                    .put("price", it.price)
                    .put("done", it.done)
                    .put("ay", it.ay)
                    .put("am", it.am)
                    .put("ad", it.ad)
                    .put("ev", it.ev)
            )
        }
        val e = prefs(c).edit()
        if (list.isEmpty()) e.remove(key(y, m, d)) else e.putString(key(y, m, d), a.toString())
        e.apply()
        onChanged?.invoke()
    }

    // 아직 사지 않은 품목 수 (달력의 🛒 표시와 버튼 문구에 사용)
    fun count(c: Context, y: Int, m: Int, d: Int): Int =
        load(c, y, m, d).count { !it.done }

    // ───────── 자주 가는 쇼핑몰 ─────────

    private fun malls(c: Context): MutableList<Mall> {
        val raw = prefs(c).getString(KEY_MALLS, null)
        if (raw == null) {
            // 처음에는 한국어 환경에서만 기본 쇼핑몰을 보여줘요
            return if (isKorean()) {
                mutableListOf(
                    Mall("쿠팡", "https://www.coupang.com"),
                    Mall("네이버쇼핑", "https://shopping.naver.com")
                )
            } else {
                mutableListOf()
            }
        }
        val out = mutableListOf<Mall>()
        try {
            val a = JSONArray(raw)
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                out.add(Mall(o.optString("n"), o.optString("u")))
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun saveMalls(c: Context, list: List<Mall>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("n", it.name).put("u", it.url)) }
        prefs(c).edit().putString(KEY_MALLS, a.toString()).apply()
    }

    // ───────── 주소 다루기 ─────────

    // 공유받은 글이나 붙여넣은 글에서 주소만 골라내요
    fun findUrl(text: String): String {
        val t = text.trim()
        val full = Regex("https?://\\S+", RegexOption.IGNORE_CASE).find(t)
        if (full != null) return full.value
        // http 없이 적은 주소 (예: shop.example.com/item)
        val bare = Regex("^[\\w-]+(\\.[\\w-]+)+(/\\S*)?$")
        return if (bare.matches(t)) "https://$t" else ""
    }

    private fun clipboardUrl(c: Context): String {
        val cm = c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return ""
        if (clip.itemCount == 0) return ""
        return findUrl(clip.getItemAt(0).coerceToText(c).toString())
    }

    private fun searchUrl(word: String): String {
        val q = URLEncoder.encode(word, "UTF-8")
        return if (isKorean()) {
            "https://search.shopping.naver.com/search/all?query=$q"
        } else {
            "https://www.google.com/search?tbm=shop&q=$q"
        }
    }

    private fun money(v: Long): String {
        if (v <= 0) return ""
        val n = NumberFormat.getInstance().format(v)
        return if (isKorean()) n + "원" else n
    }

    // 링크를 열면 지원하는 앱이 있으면 앱으로, 없으면 브라우저로 열림.
    // 이름을 함께 주면, 다녀온 뒤 "구매하셨나요?"를 물어요.
    fun openUrl(
        a: MainActivity,
        url: String,
        name: String = "",
        y: Int = 0,
        m: Int = 0,
        d: Int = 0
    ) {
        browsing = null
        try {
            val u = if (url.startsWith("http", true)) url else "https://$url"
            if (name.isNotEmpty()) {
                pending = Pending(name, url, y, m, d, SystemClock.elapsedRealtime())
            }
            a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
        } catch (_: Exception) {
            pending = null
            Toast.makeText(a, "링크를 열 수 없어요", Toast.LENGTH_SHORT).show()
        }
    }

    // 앱으로 돌아왔을 때 호출 (MainActivity.onResume)
    fun checkReturn(a: MainActivity) {
        val b = browsing
        if (b != null) {
            browsing = null
            // 화면이 완전히 돌아온 뒤에야 복사한 글을 읽을 수 있어요
            a.window.decorView.postDelayed({ askCopied(a, b) }, 500L)
            return
        }
        val p = pending ?: return
        pending = null

        val away = SystemClock.elapsedRealtime() - p.at
        if (away < 8000L || away > 6L * 60L * 60L * 1000L) return
        if (a.isFinishing || a.isDestroyed) return

        val msg = a.label(
            "방금 보신 '${p.name}'을(를) 구매하셨다면, 도착일만 고르세요. 그날 알림이 자동으로 예약돼요.",
            14f, false
        )
        msg.setTextColor(Color.parseColor("#4A4D2E"))
        msg.gravity = Gravity.CENTER
        luxDialog(a, "🛒 구매하셨나요?", listOf(msg), "구매했어요", "아직이에요") {
            purchaseFlow(a, p)
        }
    }

    private fun purchaseFlow(a: MainActivity, p: Pending) {
        val list = load(a, p.y, p.m, p.d)
        var index = list.indexOfFirst { it.name == p.name && it.url == p.url }
        if (index < 0) {
            list.add(Item(p.name, p.url, 0L, false))
            save(a, p.y, p.m, p.d, list)
            index = list.size - 1
        }
        arrivalDialog(a, p.y, p.m, p.d, index, false)
    }

    private fun askCopied(a: MainActivity, b: Browse) {
        if (a.isFinishing || a.isDestroyed) return
        if (SystemClock.elapsedRealtime() - b.at > 6L * 60L * 60L * 1000L) return
        val u = clipboardUrl(a)
        if (u.isEmpty() || u == b.before) return
        addDialog(a, b.y, b.m, b.d, u, clipboardName(a, u), false)
    }

    // 링크와 함께 복사된 글이 있으면 품목 이름으로 미리 넣어요
    private fun clipboardName(c: Context, url: String): String {
        val cm = c.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip ?: return ""
        if (clip.itemCount == 0) return ""
        return clip.getItemAt(0).coerceToText(c).toString()
            .replace(url, "").trim()
            .lineSequence().firstOrNull().orEmpty().take(40)
    }

    // ───────── 다시 담기 ─────────

    // 모든 날짜의 품목을 모아, 자주 담은 순서로 20개까지
    private fun history(c: Context): List<Item> {
        val all = mutableListOf<Item>()
        for (k in prefs(c).all.keys) {
            val p = k.split("-").mapNotNull { it.toIntOrNull() }
            if (p.size == 3) all.addAll(load(c, p[0], p[1], p[2]))
        }
        return all.groupBy { it.name to it.url }.values
            .sortedByDescending { it.size }
            .take(20)
            .map { it.last() }
    }

    private fun againDialog(a: MainActivity, y: Int, m: Int, d: Int) {
        val past = history(a)
        if (past.isEmpty()) {
            Toast.makeText(a, "아직 저장한 품목이 없어요", Toast.LENGTH_SHORT).show()
            show(a, y, m, d)
            return
        }
        val items = ArrayList<LuxItem>()
        for (i in past.indices) {
            items.add(LuxItem(i, "🔁", past[i].name, "눌러서 ${m}월 ${d}일에 담기", i % 3))
        }
        val back: () -> Unit = { show(a, y, m, d) }
        a.showLuxMenu("🔁 다시 담기", items, "닫기", back) { i ->
            past.getOrNull(i)?.let {
                val list = load(a, y, m, d)
                list.add(Item(it.name, it.url, it.price))
                save(a, y, m, d, list)
                WidgetProvider.refresh(a)
                Toast.makeText(a, "담았어요", Toast.LENGTH_SHORT).show()
            }
            show(a, y, m, d)
        }
    }

    // ───────── 도착 알림 시각 ─────────

    fun alertHour(c: Context): Int = prefs(c).getInt(KEY_H, 8)

    fun alertMin(c: Context): Int = prefs(c).getInt(KEY_M, 30)

    private fun timeLabel(h: Int, mi: Int): String {
        val ap = if (h < 12) "오전" else "오후"
        val hh = if (h % 12 == 0) 12 else h % 12
        return String.format(Locale.KOREA, "%s %d:%02d", ap, hh, mi)
    }

    private fun timeDialog(a: MainActivity, onDone: () -> Unit) {
        val hp = NumberPicker(a)
        hp.minValue = 0
        hp.maxValue = 23
        hp.value = alertHour(a)
        hp.setFormatter { String.format(Locale.KOREA, "%02d시", it) }

        val mp = NumberPicker(a)
        mp.minValue = 0
        mp.maxValue = 59
        mp.value = alertMin(a)
        mp.setFormatter { String.format(Locale.KOREA, "%02d분", it) }

        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER
        row.setPadding(a.dp(16), a.dp(12), a.dp(16), a.dp(4))
        row.addView(hp, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(mp, LinearLayout.LayoutParams(0, -2, 1f))

        luxDialog(a, "⏰ 도착 알림 시간", listOf(row), "저장", "취소", { onDone() }) {
            prefs(a).edit().putInt(KEY_H, hp.value).putInt(KEY_M, mp.value).apply()
            Toast.makeText(
                a,
                "앞으로 ${timeLabel(hp.value, mp.value)}에 알려드릴게요",
                Toast.LENGTH_SHORT
            ).show()
            onDone()
        }
    }

    // ───────── 목록 화면 (금빛 카드 버튼) ─────────

    fun show(a: MainActivity, y: Int, m: Int, d: Int) {
        val list = load(a, y, m, d)
        val mallList = malls(a)

        val items = ArrayList<LuxItem>()
        items.add(LuxItem(0, "📋", "복사한 링크 붙여넣기", "상품 주소를 복사한 뒤 눌러요", 0))
        items.add(LuxItem(1, "➕", "품목 직접 추가", "이름·링크·목표 금액을 저장해요", 1))
        items.add(LuxItem(2, "📦", "산 물건 도착 알림 추가", "도착일에 알림이 와요", 2))
        items.add(
            LuxItem(
                3, "⏰", "도착 알림 시간",
                timeLabel(alertHour(a), alertMin(a)) + "에 알려드려요", 0
            )
        )

        items.add(LuxItem(6, "🔁", "자주 사는 물건 다시 담기", "저장했던 품목을 한 번에 담아요", 1))

        if (list.isNotEmpty()) {
            items.add(LuxItem(-1, "", "", "", 0, "내 품목 ${list.size}개"))
            for (i in list.indices) {
                val item = list[i]
                val parts = ArrayList<String>()
                if (item.price > 0) parts.add(money(item.price))
                if (item.done && item.ay > 0) parts.add("📦 ${item.am}/${item.ad} 도착")
                if (!item.done) parts.add("눌러서 열기·구매 표시")
                items.add(
                    LuxItem(
                        1000 + i,
                        if (item.done) "✓" else "🛍",
                        item.name,
                        parts.joinToString("  ·  "),
                        i % 3
                    )
                )
            }
        }

        items.add(LuxItem(-1, "", "", "", 0, "자주 가는 쇼핑몰"))
        for (i in mallList.indices) {
            items.add(LuxItem(100 + i, "🏬", mallList[i].name, "눌러서 둘러보기", i % 3))
        }
        items.add(LuxItem(4, "⭐", "쇼핑몰 등록", "내가 쓰는 쇼핑몰 주소를 저장해요", 1))
        if (mallList.isNotEmpty()) {
            items.add(LuxItem(5, "🧹", "쇼핑몰 빼기", "목록에서 지워요", 2))
        }

        a.showLuxMenu("🛒 ${m}월 ${d}일 쇼핑", items) { id ->
            when {
                id == 0 -> {
                    val u = clipboardUrl(a)
                    if (u.isEmpty()) {
                        Toast.makeText(a, "복사한 링크가 없어요", Toast.LENGTH_SHORT).show()
                        show(a, y, m, d)
                    } else {
                        addDialog(a, y, m, d, u)
                    }
                }
                id == 1 -> addDialog(a, y, m, d, "")
                id == 2 -> purchasedDialog(a, y, m, d)
                id == 3 -> timeDialog(a) { show(a, y, m, d) }
                id == 4 -> addMallDialog(a, y, m, d)
                id == 5 -> removeMallDialog(a, y, m, d)
                id == 6 -> againDialog(a, y, m, d)
                id >= 1000 -> itemDialog(a, y, m, d, id - 1000)
                id >= 100 -> mallList.getOrNull(id - 100)?.let {
                    val before = clipboardUrl(a)
                    openUrl(a, it.url)
                    browsing = Browse(y, m, d, before, SystemClock.elapsedRealtime())
                }
                else -> {
                }
            }
        }
    }

    private fun field(a: MainActivity, hint: String, number: Boolean): EditText {
        val e = EditText(a)
        e.hint = hint
        e.setSingleLine(true)
        if (number) e.inputType = InputType.TYPE_CLASS_NUMBER
        e.textSize = 15f
        e.setTextColor(Color.parseColor("#2B2A1C"))
        e.setHintTextColor(Color.parseColor("#A7A092"))
        e.background = a.goldBorder(a.round("#FBF8F0", 14), 14, 1.5f, 6000L)
        e.setPadding(a.dp(14), a.dp(12), a.dp(14), a.dp(12))
        return e
    }

    // 달력과 같은 크림색 카드 + 금빛 버튼 팝업
    private fun luxDialog(
        a: MainActivity,
        title: String,
        views: List<View>,
        ok: String,
        no: String,
        onNo: () -> Unit = {},
        onOk: () -> Unit
    ) {
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        box.background = a.luxBackground(22, 0)
        box.setPadding(a.dp(16), a.dp(8), a.dp(16), a.dp(16))
        box.addView(a.luxSectionTitle(title))
        views.forEach {
            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.topMargin = a.dp(10)
            box.addView(it, lp)
        }

        val scroll = ScrollView(a)
        scroll.addView(box)
        val dialog = AlertDialog.Builder(a).setView(scroll).create()
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        fun button(text: String, tint: Int, action: () -> Unit): TextView {
            val b = a.label(text, 14f, true)
            b.gravity = Gravity.CENTER
            a.styleButton(b, tint, 14)
            b.setPadding(0, a.dp(12), 0, a.dp(12))
            b.setOnClickListener {
                dialog.dismiss()
                action()
            }
            return b
        }

        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        val left = LinearLayout.LayoutParams(0, -2, 1f)
        left.rightMargin = a.dp(8)
        row.addView(button(no, 2, onNo), left)
        row.addView(button(ok, 0, onOk), LinearLayout.LayoutParams(0, -2, 1f))
        val rlp = LinearLayout.LayoutParams(-1, -2)
        rlp.topMargin = a.dp(16)
        box.addView(row, rlp)

        dialog.setOnCancelListener { onNo() }
        dialog.show()
    }

    private fun addMallDialog(a: MainActivity, y: Int, m: Int, d: Int) {
        val name = field(a, "쇼핑몰 이름", false)
        val url = field(a, "쇼핑몰 주소", false)
        url.setText(clipboardUrl(a))
        luxDialog(a, "⭐ 쇼핑몰 등록", listOf(name, url), "저장", "취소", { show(a, y, m, d) }) {
            val n = name.text.toString().trim()
            val u = findUrl(url.text.toString())
            if (n.isEmpty() || u.isEmpty()) {
                Toast.makeText(a, "이름과 주소를 확인해 주세요", Toast.LENGTH_SHORT).show()
            } else {
                val list = malls(a)
                list.add(Mall(n, u))
                saveMalls(a, list)
            }
            show(a, y, m, d)
        }
    }

    private fun removeMallDialog(a: MainActivity, y: Int, m: Int, d: Int) {
        val list = malls(a)
        val items = ArrayList<LuxItem>()
        for (i in list.indices) {
            items.add(LuxItem(i, "🗑", list[i].name, "눌러서 목록에서 빼기", i % 3))
        }
        val back: () -> Unit = { show(a, y, m, d) }
        a.showLuxMenu("🧹 쇼핑몰 빼기", items, "닫기", back) { i ->
            if (i in list.indices) {
                list.removeAt(i)
                saveMalls(a, list)
            }
            show(a, y, m, d)
        }
    }

    private fun addDialog(
        a: MainActivity,
        y: Int,
        m: Int,
        d: Int,
        link: String,
        guess: String = "",
        reopen: Boolean = true
    ) {
        val name = field(a, "품목 이름 (예: 물티슈)", false)
        name.setText(guess)
        val url = field(a, "상품 링크 (비우면 쇼핑 검색)", false)
        url.setText(link)
        val price = field(a, "목표 금액 (선택)", true)

        luxDialog(a, if (reopen) "➕ 품목 추가" else "📋 복사한 링크를 담을까요?",
            listOf(name, url, price), "저장", "취소", { if (reopen) show(a, y, m, d) }) {
            val n = name.text.toString().trim()
            val typed = url.text.toString().trim()
            val u = if (typed.isEmpty()) searchUrl(n) else findUrl(typed)
            if (n.isEmpty() || u.isEmpty()) {
                Toast.makeText(a, "이름과 링크를 확인해 주세요", Toast.LENGTH_SHORT).show()
            } else {
                val p = price.text.toString().trim().toLongOrNull() ?: 0L
                val list = load(a, y, m, d)
                list.add(Item(n, u, p, false))
                save(a, y, m, d, list)
                Toast.makeText(a, "저장했어요", Toast.LENGTH_SHORT).show()
            }
            if (reopen) show(a, y, m, d)
        }
    }

    // 앱 밖에서 산 물건: 이름만 넣고 도착일을 고르면 끝
    private fun purchasedDialog(a: MainActivity, y: Int, m: Int, d: Int) {
        val name = field(a, "산 물건 이름 (예: 물티슈)", false)
        luxDialog(a, "📦 산 물건 도착 알림", listOf(name), "도착일 고르기", "취소", { show(a, y, m, d) }) {
            val n = name.text.toString().trim()
            if (n.isEmpty()) {
                Toast.makeText(a, "물건 이름을 입력해 주세요", Toast.LENGTH_SHORT).show()
                show(a, y, m, d)
            } else {
                val list = load(a, y, m, d)
                list.add(Item(n, searchUrl(n), 0L, false))
                save(a, y, m, d, list)
                arrivalDialog(a, y, m, d, list.size - 1, true)
            }
        }
    }

    private fun itemDialog(a: MainActivity, y: Int, m: Int, d: Int, index: Int) {
        val list = load(a, y, m, d)
        if (index !in list.indices) return
        val item = list[index]

        val items = ArrayList<LuxItem>()
        items.add(LuxItem(0, "🔗", "앱·웹으로 열기", "쇼핑 화면으로 이동해요", 0))
        if (!item.done) {
            items.add(LuxItem(1, "📦", "구매했어요 · 도착일 알림", "도착일에 알려드려요", 1))
        } else {
            items.add(LuxItem(1, "📅", "도착일 바꾸기", "알림 날짜를 다시 골라요", 1))
            items.add(LuxItem(2, "↩️", "구매 전으로 되돌리기", "도착 알림도 함께 지워요", 2))
        }
        items.add(LuxItem(3, "🗑", "삭제하기", "품목과 도착 알림을 지워요", 2))

        val back: () -> Unit = { show(a, y, m, d) }

        a.showLuxMenu("🛍 ${item.name}", items, "닫기", back) { id ->
            if (id == 0) {
                openUrl(a, item.url, item.name, y, m, d)
            } else if (id == 1) {
                arrivalDialog(a, y, m, d, index, true)
            } else {
                removeArrivalEvent(a, item)
                if (id == 2) {
                    list[index] = Item(item.name, item.url, item.price, false)
                } else {
                    list.removeAt(index)
                }
                save(a, y, m, d, list)
                WidgetProvider.refresh(a)
                Toast.makeText(
                    a,
                    if (id == 2) "구매 전으로 되돌렸어요" else "삭제했어요",
                    Toast.LENGTH_SHORT
                ).show()
                show(a, y, m, d)
            }
        }
    }

    // ───────── 도착일 고르기 → 일정 + 알림 자동 등록 ─────────

    private fun arrivalDialog(
        a: MainActivity,
        y: Int,
        m: Int,
        d: Int,
        index: Int,
        reopen: Boolean
    ) {
        val list = load(a, y, m, d)
        if (index !in list.indices) return
        val item = list[index]

        val items = ArrayList<LuxItem>()
        items.add(LuxItem(0, "🚚", "오늘 도착", "당일배송이에요", 0))
        items.add(LuxItem(1, "📅", "내일 도착", "", 1))
        items.add(LuxItem(2, "📅", "모레 도착", "", 2))
        items.add(LuxItem(3, "📅", "3일 뒤 도착", "", 0))
        items.add(LuxItem(4, "🗓", "날짜 직접 선택", "달력처럼 돌려서 골라요", 1))

        val onCloseBack: () -> Unit = {
            if (reopen) show(a, y, m, d)
        }

        a.showLuxMenu("📦 ${item.name} 도착일", items, "닫기", onCloseBack) { id ->
            val c = Calendar.getInstance()
            c.add(Calendar.DAY_OF_MONTH, if (id == 4) 2 else id)
            val cy = c.get(Calendar.YEAR)
            val cm = c.get(Calendar.MONTH) + 1
            val cd = c.get(Calendar.DAY_OF_MONTH)
            if (id == 4) {
                a.showScrollDateDialog("도착 예정일", cy, cm, cd) { yy, mm, dd ->
                    applyArrival(a, y, m, d, index, yy, mm, dd, reopen)
                }
            } else {
                applyArrival(a, y, m, d, index, cy, cm, cd, reopen)
            }
        }
    }

    private fun applyArrival(
        a: MainActivity,
        y: Int,
        m: Int,
        d: Int,
        index: Int,
        ty: Int,
        tm: Int,
        td: Int,
        reopen: Boolean
    ) {
        val list = load(a, y, m, d)
        if (index !in list.indices) return
        val old = list[index]

        // 예전에 등록한 도착 일정이 있으면 먼저 지워요
        removeArrivalEvent(a, old)

        val h = alertHour(a)
        val mi = alertMin(a)
        val title = "📦 " + old.name.replace("|", " ") + " 도착 예정"
        val raw = "$h|$mi|$title|0"

        val events = Scheduler.loadEvents(a, ty, tm, td).toMutableList()
        events.add(raw)
        Scheduler.saveEvents(a, ty, tm, td, events)

        // 알림 예약 (알림 시각이 이미 지났으면 일정만 등록)
        var scheduled = false
        val t = Calendar.getInstance()
        t.set(ty, tm - 1, td, h, mi, 0)
        if (t.timeInMillis > System.currentTimeMillis()) {
            try {
                Scheduler.schedule(a, ty, tm, td, h, mi, 0, title)
                scheduled = true
            } catch (_: Exception) {
            }
        }

        list[index] = Item(old.name, old.url, old.price, true, ty, tm, td, raw)
        save(a, y, m, d, list)
        WidgetProvider.refresh(a)

        Toast.makeText(
            a,
            if (scheduled) {
                "📦 ${tm}월 ${td}일 ${timeLabel(h, mi)}에 알려드릴게요"
            } else {
                "도착 일정으로 추가했어요 (알림 시각이 이미 지났어요)"
            },
            Toast.LENGTH_LONG
        ).show()

        if (reopen) show(a, y, m, d)
    }

    // 품목에 연결된 도착 일정과 알림을 지움
    private fun removeArrivalEvent(a: MainActivity, item: Item) {
        if (item.ev.isEmpty() || item.ay <= 0) return
        try {
            val events = Scheduler.loadEvents(a, item.ay, item.am, item.ad).toMutableList()
            val idx = events.indexOfFirst { it == item.ev || it == item.ev + "|done" }
            if (idx >= 0) {
                events.removeAt(idx)
                Scheduler.saveEvents(a, item.ay, item.am, item.ad, events)
            }

            val p = item.ev.split("|")
            val h = p[0].trim().toInt()
            val mi = p[1].trim().toInt()
            Scheduler.cancel(a, item.ay, item.am, item.ad, h, mi, 0)
        } catch (_: Exception) {
        }
    }
}
