package com.dayflow.app

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.NumberPicker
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

    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    private fun key(y: Int, m: Int, d: Int) = "$y-$m-$d"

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
        hp.wrapSelectorWheel = true
        hp.setFormatter { String.format(Locale.KOREA, "%02d시", it) }

        val mp = NumberPicker(a)
        mp.minValue = 0
        mp.maxValue = 59
        mp.value = alertMin(a)
        mp.wrapSelectorWheel = true
        mp.setFormatter { String.format(Locale.KOREA, "%02d분", it) }

        val row = LinearLayout(a)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER
        row.setPadding(a.dp(16), a.dp(12), a.dp(16), a.dp(4))
        row.addView(hp, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(mp, LinearLayout.LayoutParams(0, -2, 1f))

        AlertDialog.Builder(a)
            .setTitle("도착 알림 시간")
            .setView(row)
            .setPositiveButton("저장") { _, _ ->
                prefs(a).edit()
                    .putInt(KEY_H, hp.value)
                    .putInt(KEY_M, mp.value)
                    .apply()
                Toast.makeText(
                    a,
                    "앞으로 ${timeLabel(hp.value, mp.value)}에 알려드릴게요",
                    Toast.LENGTH_SHORT
                ).show()
                onDone()
            }
            .setNegativeButton("취소") { _, _ -> onDone() }
            .show()
    }

    // ───────── 주소 만들기 / 열기 ─────────

    private fun money(v: Long): String =
        if (v > 0) NumberFormat.getInstance(Locale.KOREA).format(v) + "원" else ""

    private fun searchUrl(coupang: Boolean, word: String): String {
        val q = URLEncoder.encode(word, "UTF-8")
        return if (coupang) {
            "https://www.coupang.com/np/search?q=$q"
        } else {
            "https://search.shopping.naver.com/search/all?query=$q"
        }
    }

    // 링크를 열면 설치된 쇼핑앱이 있으면 앱으로, 없으면 브라우저로 열림.
    // 이름을 함께 주면, 쇼핑앱에 다녀온 뒤 "구매하셨나요?"를 물어요.
    fun openUrl(
        a: MainActivity,
        url: String,
        name: String = "",
        y: Int = 0,
        m: Int = 0,
        d: Int = 0
    ) {
        try {
            val u = if (url.startsWith("http")) url else "https://$url"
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
        val p = pending ?: return
        pending = null

        val away = SystemClock.elapsedRealtime() - p.at
        // 너무 빨리 돌아왔거나(열기 실패), 너무 오래됐으면 묻지 않아요
        if (away < 8000L || away > 6L * 60L * 60L * 1000L) return
        if (a.isFinishing || a.isDestroyed) return

        AlertDialog.Builder(a)
            .setTitle("🛒 구매하셨나요?")
            .setMessage(
                "방금 보신 '${p.name}'을(를) 구매하셨다면, " +
                    "도착일만 고르세요. 그날 알림이 자동으로 예약돼요."
            )
            .setPositiveButton("구매했어요") { _, _ -> purchaseFlow(a, p) }
            .setNegativeButton("아직이에요", null)
            .show()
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

    // ───────── 목록 화면 (금빛 카드 버튼) ─────────

    fun show(a: MainActivity, y: Int, m: Int, d: Int) {
        val list = load(a, y, m, d)

        val items = ArrayList<LuxItem>()
        items.add(LuxItem(0, "➕", "품목 추가", "이름·링크·목표 금액을 저장해요", 0))
        items.add(LuxItem(1, "🔍", "쿠팡에서 찾기", "쿠팡 검색 화면으로 이동해요", 1))
        items.add(LuxItem(2, "🔍", "네이버쇼핑에서 찾기", "네이버쇼핑 검색 화면으로 이동해요", 2))
        items.add(LuxItem(3, "📦", "산 물건 도착 알림 추가", "도착일에 알림이 와요", 0))
        items.add(
            LuxItem(
                4, "⏰", "도착 알림 시간",
                timeLabel(alertHour(a), alertMin(a)) + "에 알려드려요", 1
            )
        )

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
                        10 + i,
                        if (item.done) "✓" else "🛍",
                        item.name,
                        parts.joinToString("  ·  "),
                        i % 3
                    )
                )
            }
        }

        a.showLuxMenu("🛒 ${m}월 ${d}일 쇼핑", items) { id ->
            when {
                id == 0 -> addDialog(a, y, m, d)
                id == 1 -> searchDialog(a, y, m, d, true)
                id == 2 -> searchDialog(a, y, m, d, false)
                id == 3 -> purchasedDialog(a, y, m, d)
                id == 4 -> timeDialog(a) { show(a, y, m, d) }
                id >= 10 -> itemDialog(a, y, m, d, id - 10)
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
        return e
    }

    private fun addDialog(a: MainActivity, y: Int, m: Int, d: Int) {
        val box = LinearLayout(a)
        box.orientation = LinearLayout.VERTICAL
        box.setPadding(a.dp(20), a.dp(10), a.dp(20), 0)
        val name = field(a, "품목 이름 (예: 물티슈)", false)
        val url = field(a, "상품 링크 (비우면 네이버쇼핑 검색)", false)
        val price = field(a, "목표 금액 (원, 선택)", true)
        box.addView(name)
        box.addView(url)
        box.addView(price)

        AlertDialog.Builder(a)
            .setTitle("품목 추가")
            .setView(box)
            .setPositiveButton("저장") { _, _ ->
                val n = name.text.toString().trim()
                if (n.isEmpty()) {
                    Toast.makeText(a, "품목 이름을 입력해 주세요", Toast.LENGTH_SHORT).show()
                } else {
                    var u = url.text.toString().trim()
                    if (u.isEmpty()) u = searchUrl(false, n)
                    val p = price.text.toString().trim().toLongOrNull() ?: 0L
                    val list = load(a, y, m, d)
                    list.add(Item(n, u, p, false))
                    save(a, y, m, d, list)
                    Toast.makeText(a, "저장했어요", Toast.LENGTH_SHORT).show()
                    show(a, y, m, d)
                }
            }
            .setNegativeButton("취소", null)
            .show()
    }

    private fun searchDialog(a: MainActivity, y: Int, m: Int, d: Int, coupang: Boolean) {
        val word = field(a, "찾을 품목", false)
        val box = LinearLayout(a)
        box.setPadding(a.dp(20), a.dp(10), a.dp(20), 0)
        box.addView(word, LinearLayout.LayoutParams(-1, -2))
        AlertDialog.Builder(a)
            .setTitle(if (coupang) "쿠팡에서 찾기" else "네이버쇼핑에서 찾기")
            .setView(box)
            .setPositiveButton("열기") { _, _ ->
                val w = word.text.toString().trim()
                if (w.isNotEmpty()) openUrl(a, searchUrl(coupang, w), w, y, m, d)
            }
            .setNegativeButton("취소") { _, _ -> show(a, y, m, d) }
            .show()
    }

    // 앱 밖에서 산 물건: 이름만 넣고 도착일을 고르면 끝
    private fun purchasedDialog(a: MainActivity, y: Int, m: Int, d: Int) {
        val name = field(a, "산 물건 이름 (예: 물티슈)", false)
        val box = LinearLayout(a)
        box.setPadding(a.dp(20), a.dp(10), a.dp(20), 0)
        box.addView(name, LinearLayout.LayoutParams(-1, -2))
        AlertDialog.Builder(a)
            .setTitle("📦 산 물건 도착 알림")
            .setView(box)
            .setPositiveButton("도착일 고르기") { _, _ ->
                val n = name.text.toString().trim()
                if (n.isEmpty()) {
                    Toast.makeText(a, "물건 이름을 입력해 주세요", Toast.LENGTH_SHORT).show()
                } else {
                    val list = load(a, y, m, d)
                    list.add(Item(n, searchUrl(false, n), 0L, false))
                    save(a, y, m, d, list)
                    arrivalDialog(a, y, m, d, list.size - 1, true)
                }
            }
            .setNegativeButton("취소") { _, _ -> show(a, y, m, d) }
            .show()
    }

    // 품목을 눌렀을 때 (금빛 카드 버튼)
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
            } else if (id == 2) {
                removeArrivalEvent(a, item)
                list[index] = Item(item.name, item.url, item.price, false)
                save(a, y, m, d, list)
                WidgetProvider.refresh(a)
                Toast.makeText(a, "구매 전으로 되돌렸어요", Toast.LENGTH_SHORT).show()
                show(a, y, m, d)
            } else {
                removeArrivalEvent(a, item)
                list.removeAt(index)
                save(a, y, m, d, list)
                WidgetProvider.refresh(a)
                Toast.makeText(a, "삭제했어요", Toast.LENGTH_SHORT).show()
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
            if (id == 4) {
                val n = Calendar.getInstance()
                n.add(Calendar.DAY_OF_MONTH, 2)
                a.showScrollDateDialog(
                    "도착 예정일",
                    n.get(Calendar.YEAR),
                    n.get(Calendar.MONTH) + 1,
                    n.get(Calendar.DAY_OF_MONTH)
                ) { yy, mm, dd ->
                    applyArrival(a, y, m, d, index, yy, mm, dd, reopen)
                }
            } else {
                val c = Calendar.getInstance()
                c.add(Calendar.DAY_OF_MONTH, id)
                applyArrival(
                    a, y, m, d, index,
                    c.get(Calendar.YEAR),
                    c.get(Calendar.MONTH) + 1,
                    c.get(Calendar.DAY_OF_MONTH),
                    reopen
                )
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

        // 도착일 일정으로 등록 (달력 점·위젯·완료/미루기가 그대로 동작해요)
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