package com.dayflow.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Calendar

class DayActivity : Activity() {

    private var y = 0
    private var m = 0
    private var d = 0

    private var eventYear = 0
    private var eventMonth = 0
    private var eventDay = 0

    // 방금 추가한 일정 위치
    private var highlightIdx = -1

    private lateinit var eventBox: LinearLayout
    private lateinit var eventDateLabel: TextView
    private lateinit var titleInput: EditText
    private lateinit var hourInput: EditText
    private lateinit var minInput: EditText
    private lateinit var memoInput: EditText
    private lateinit var chkSame: CheckBox
    private lateinit var chkDay1: CheckBox
    private lateinit var chkDay2: CheckBox
    private lateinit var musicInfo: TextView

    private val ink = "#413D35"
    private val sub = "#77735F"
    private val olive = "#696548"
    private val gold = "#B69A54"
    private val paper = "#FFFDF6"
    private val page = "#EFE6BE"

    private fun dp(v: Int): Int {
        return (v * resources.displayMetrics.density).toInt()
    }

    private fun label(
        s: String,
        size: Float,
        bold: Boolean,
        color: String
    ): TextView {
        return TextView(this).apply {
            text = s
            textSize = size
            setTextColor(Color.parseColor(color))
            if (bold) setTypeface(null, Typeface.BOLD)
        }
    }

    private fun round(
        color: String,
        radius: Int
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(color))
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun frame(
        color: String,
        stroke: String,
        radius: Int
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(color))
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), Color.parseColor(stroke))
        }
    }

    private fun card(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = frame(paper, "#D8CEAA", 18)
            elevation = dp(3).toFloat()
            setPadding(
                dp(16),
                dp(14),
                dp(16),
                dp(14)
            )
        }
    }

    private fun addCard(
        root: LinearLayout,
        view: View
    ) {
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.setMargins(
            dp(14),
            0,
            dp(14),
            dp(12)
        )
        root.addView(view, lp)
    }

    private fun cardTitle(
        symbol: String,
        title: String
    ): LinearLayout {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.gravity = Gravity.CENTER_VERTICAL

        val icon = label(
            symbol,
            19f,
            false,
            gold
        )

        val text = label(
            title,
            17f,
            true,
            ink
        )

        val lp = LinearLayout.LayoutParams(-2, -2)
        lp.leftMargin = dp(8)

        row.addView(icon)
        row.addView(text, lp)

        return row
    }

    private fun serif(
        text: String,
        size: Float,
        bold: Boolean,
        color: String
    ): TextView {
        return label(
            text,
            size,
            bold,
            color
        ).apply {
            typeface = Typeface.create(
                "serif",
                if (bold) Typeface.BOLD else Typeface.NORMAL
            )
        }
    }

    private fun lux(
        radius: Int,
        unused: Int
    ): GradientDrawable {
        return GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(
                Color.parseColor("#F8F0D9"),
                Color.parseColor("#D8C38A")
            )
        ).apply {
            cornerRadius = dp(radius).toFloat()
            setStroke(dp(1), Color.parseColor("#B69A54"))
        }
    }

    private fun styleInput(
        edit: EditText,
        hint: String
    ) {
        edit.hint = hint
        edit.textSize = 14f
        edit.setTextColor(Color.parseColor(ink))
        edit.setHintTextColor(Color.parseColor("#AAA38E"))
        edit.background = frame(
            "#FFFEF9",
            "#D8CBA6",
            10
        )
        edit.setPadding(
            dp(10),
            dp(9),
            dp(10),
            dp(9)
        )
    }

    private fun styleCheck(
        check: CheckBox,
        text: String
    ) {
        check.text = text
        check.textSize = 12f
        check.setTextColor(Color.parseColor(ink))
        check.buttonTintList =
            android.content.res.ColorStateList.valueOf(
                Color.parseColor(olive)
            )
    }

    private fun button(
        text: String,
        style: Int
    ): TextView {
        val colors = when (style) {
            1 -> intArrayOf(
                Color.parseColor("#777A51"),
                Color.parseColor("#55583A")
            )
            2 -> intArrayOf(
                Color.parseColor("#B8AE91"),
                Color.parseColor("#81775D")
            )
            else -> intArrayOf(
                Color.parseColor("#A99A68"),
                Color.parseColor("#74653F")
            )
        }

        return TextView(this).apply {
            this.text = text
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                colors
            ).apply {
                cornerRadius = dp(12).toFloat()
                setStroke(
                    dp(1),
                    Color.parseColor("#C8B47C")
                )
            }
            elevation = dp(2).toFloat()
            setPadding(
                dp(10),
                dp(13),
                dp(10),
                dp(13)
            )
        }
    }

    // 날짜별 음악 저장 위치
    private fun musicPrefs() =
        getSharedPreferences(
            "dayflow_memo_music",
            Context.MODE_PRIVATE
        )

    private fun musicKey(): String {
        return "${y}_${m}_${d}"
    }

    // 저장된 음악 불러오기
    private fun loadMemoMusic(): Pair<String, String>? {
        val raw = musicPrefs().getString(
            musicKey(),
            null
        ) ?: return null

        val parts = raw.split("\n", limit = 2)

        if (parts.size < 2 || parts[1].isBlank()) {
            return null
        }

        return Pair(parts[0], parts[1])
    }

    // 음악 저장
    private fun saveMemoMusic(
        title: String,
        uri: String
    ) {
        musicPrefs().edit()
            .putString(
                musicKey(),
                title + "\n" + uri
            )
            .apply()

        showMemoMusic()
    }

    // 음악 표시 갱신
    private fun showMemoMusic() {
        val selected = loadMemoMusic()

        musicInfo.text = if (selected == null) {
            "아직 연결된 음악이 없어요."
        } else {
            "🎵 ${selected.first}"
        }
    }

    // 기존 플레이리스트에서 휴대폰 음악 선택
    private fun selectMemoMusic() {
        val raw = getSharedPreferences(
            "dayflow_music",
            Context.MODE_PRIVATE
        ).getString("list", "") ?: ""

        val titles = ArrayList<String>()
        val uris = ArrayList<String>()

        for (line in raw.split("\n")) {
            if (line.isBlank()) continue

            val p = line.split("|")
            if (p.size < 2) continue

            val title = p[0].trim()
            val uri = p[1].trim()

            if (uri.startsWith("content://")) {
                titles.add(title)
                uris.add(uri.replace("%7C", "|"))
            }
        }

        if (titles.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("내 음악")
                .setMessage(
                    "저장된 휴대폰 음악이 없어요.\n\n" +
                    "음악 메뉴에서 '폰 음악 파일 담기'를 눌러 " +
                    "먼저 음악을 추가해 주세요."
                )
                .setPositiveButton("확인", null)
                .show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle("메모에 연결할 음악 선택")
            .setItems(titles.toTypedArray()) { _, which ->
                saveMemoMusic(
                    titles[which],
                    uris[which]
                )

                Toast.makeText(
                    this,
                    "메모에 음악이 연결됐어요.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton("취소", null)
            .show()
    }

    // 날짜별 음악 카드
    private fun buildMusicCard(root: LinearLayout) {
        val mc = card()

        mc.addView(
            cardTitle("🎵", "메모 음악")
        )

        musicInfo = label(
            "아직 연결된 음악이 없어요.",
            14f,
            false,
            sub
        )

        musicInfo.setPadding(
            0,
            dp(4),
            0,
            dp(12)
        )

        mc.addView(musicInfo)

        val pick = button(
            "내 음악 목록에서 선택",
            0
        )

        pick.setOnClickListener {
            selectMemoMusic()
        }

        mc.addView(pick)

        val play = button(
            "▶  연결된 음악 재생",
            1
        )

        val plp = LinearLayout.LayoutParams(-1, -2)
        plp.setMargins(0, dp(8), 0, 0)

        mc.addView(play, plp)

        play.setOnClickListener {
            val selected = loadMemoMusic()

            if (selected == null) {
                Toast.makeText(
                    this,
                    "먼저 음악을 연결해 주세요.",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                val ok = LocalMusic.play(
                    this,
                    selected.second
                )

                if (!ok) {
                    Toast.makeText(
                        this,
                        "음악을 재생할 앱이 없어요.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        val unlink = button(
            "음악 연결 해제",
            2
        )

        val ulp = LinearLayout.LayoutParams(-1, -2)
        ulp.setMargins(0, dp(8), 0, 0)

        mc.addView(unlink, ulp)

        unlink.setOnClickListener {
            musicPrefs().edit()
                .remove(musicKey())
                .apply()

            showMemoMusic()

            Toast.makeText(
                this,
                "음악 연결을 해제했어요.",
                Toast.LENGTH_SHORT
            ).show()
        }

        showMemoMusic()
        addCard(root, mc)
    }