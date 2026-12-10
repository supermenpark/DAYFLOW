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

// 금빛이 테두리를 따라 빙글빙글 움직이는 배경 (아래에 base 배경을 깔고 그 위에 테두리를 그림)
class GoldBorderDrawable(
    private val base: Drawable?,
    private val radiusPx: Float,
    private val strokePx: Float,
    private val periodMs: Long,
    private val strong: Boolean = false
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private val matrix = Matrix()
    private var shader: SweepGradient? = null
    private val tick = Runnable { invalidateSelf() }

    // strong=true: 어두운 사진 위에서도 보이도록 밝은 금색 위주로 반짝이는 색 구성
    private val colors = if (strong) {
        intArrayOf(
            Color.parseColor("#FFD54F"),
            Color.parseColor("#FFFFFF"),
            Color.parseColor("#FFC107"),
            Color.parseColor("#FFD54F"),
            Color.parseColor("#FFE082"),
            Color.parseColor("#FFD54F")
        )
    } else {
        intArrayOf(
            Color.parseColor("#A07C28"),
            Color.parseColor("#FFF1A0"),
            Color.parseColor("#D9B246"),
            Color.parseColor("#A07C28"),
            Color.parseColor("#7E5F1A"),
            Color.parseColor("#A07C28")
        )
    }
    private val positions = floatArrayOf(0f, 0.12f, 0.3f, 0.5f, 0.75f, 1f)

    init {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = strokePx
        glowPaint.style = Paint.Style.STROKE
        glowPaint.strokeWidth = if (strong) strokePx * 3.5f else strokePx * 3f
        glowPaint.alpha = if (strong) 110 else 45
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        base?.setBounds(bounds.left, bounds.top, bounds.right, bounds.bottom)
        shader = SweepGradient(bounds.exactCenterX(), bounds.exactCenterY(), colors, positions)
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return

        base?.draw(canvas)

        val half = strokePx / 2f
        rect.set(b.left + half, b.top + half, b.right - half, b.bottom - half)

        val sh = shader
        if (sh != null) {
            val t = (SystemClock.uptimeMillis() % periodMs).toFloat() / periodMs.toFloat()
            matrix.setRotate(t * 360f, b.exactCenterX(), b.exactCenterY())
            sh.setLocalMatrix(matrix)
            paint.shader = sh
            glowPaint.shader = sh
            canvas.drawRoundRect(rect, radiusPx, radiusPx, glowPaint)
            canvas.drawRoundRect(rect, radiusPx, radiusPx, paint)
        }

        // 다음 프레임 예약 (화면에 그려지는 동안에만 계속 움직임)
        unscheduleSelf(tick)
        scheduleSelf(tick, SystemClock.uptimeMillis() + 33L)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        glowPaint.colorFilter = colorFilter
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun getOpacity(): Int {
        return PixelFormat.TRANSLUCENT
    }
}
