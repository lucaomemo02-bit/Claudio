package com.lucaomemo.claudio

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/** Icones desenhados na propria tela (nada de emoji do Android nos botoes). */
class Ico(ctx: Context, private val kind: String, private val color: Int = Color.WHITE) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = this@Ico.color
        style = Paint.Style.STROKE
        strokeWidth = resources.displayMetrics.density * 1.8f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    override fun onDraw(c: Canvas) {
        val s = minOf(width, height).toFloat()
        if (s <= 0f) return
        c.save()
        c.translate((width - s) / 2f, (height - s) / 2f)
        val p = Path()
        fun r(l: Float, t: Float, rr: Float, b: Float) = RectF(s * l, s * t, s * rr, s * b)
        when (kind) {
            "menu" -> for (k in 0..2) {
                val y = s * (0.28f + k * 0.22f)
                c.drawLine(s * 0.15f, y, s * 0.85f, y, paint)
            }
            "plus" -> {
                c.drawLine(s * 0.5f, s * 0.18f, s * 0.5f, s * 0.82f, paint)
                c.drawLine(s * 0.18f, s * 0.5f, s * 0.82f, s * 0.5f, paint)
            }
            "close" -> {
                c.drawLine(s * 0.25f, s * 0.25f, s * 0.75f, s * 0.75f, paint)
                c.drawLine(s * 0.75f, s * 0.25f, s * 0.25f, s * 0.75f, paint)
            }
            "back" -> {
                p.moveTo(s * 0.62f, s * 0.2f); p.lineTo(s * 0.34f, s * 0.5f); p.lineTo(s * 0.62f, s * 0.8f)
                c.drawPath(p, paint)
            }
            "clip" -> {
                p.moveTo(s * 0.62f, s * 0.22f); p.lineTo(s * 0.62f, s * 0.68f)
                p.arcTo(r(0.42f, 0.6f, 0.62f, 0.8f), 0f, 180f, false)
                p.lineTo(s * 0.42f, s * 0.3f)
                p.arcTo(r(0.42f, 0.2f, 0.58f, 0.36f), 180f, 180f, false)
                c.drawPath(p, paint)
            }
            "speaker" -> {
                p.moveTo(s * 0.18f, s * 0.4f); p.lineTo(s * 0.34f, s * 0.4f); p.lineTo(s * 0.54f, s * 0.24f)
                p.lineTo(s * 0.54f, s * 0.76f); p.lineTo(s * 0.34f, s * 0.6f); p.lineTo(s * 0.18f, s * 0.6f); p.close()
                c.drawPath(p, paint)
                c.drawArc(r(0.58f, 0.34f, 0.84f, 0.66f), -50f, 100f, false, paint)
            }
            "up", "down" -> {
                if (kind == "down") c.rotate(180f, s / 2f, s / 2f)
                c.drawRect(r(0.12f, 0.46f, 0.32f, 0.84f), paint)
                p.moveTo(s * 0.32f, s * 0.5f); p.lineTo(s * 0.46f, s * 0.2f); p.lineTo(s * 0.54f, s * 0.24f)
                p.lineTo(s * 0.5f, s * 0.46f); p.lineTo(s * 0.84f, s * 0.46f); p.lineTo(s * 0.84f, s * 0.6f)
                p.lineTo(s * 0.76f, s * 0.82f); p.lineTo(s * 0.32f, s * 0.84f); p.close()
                c.drawPath(p, paint)
            }
            "reset" -> {
                c.drawArc(r(0.2f, 0.2f, 0.8f, 0.8f), 40f, 280f, false, paint)
                c.drawLine(s * 0.2f, s * 0.2f, s * 0.2f, s * 0.42f, paint)
                c.drawLine(s * 0.2f, s * 0.2f, s * 0.42f, s * 0.2f, paint)
            }
            "copy" -> {
                c.drawRoundRect(r(0.2f, 0.2f, 0.66f, 0.66f), s * 0.08f, s * 0.08f, paint)
                c.drawRoundRect(r(0.34f, 0.34f, 0.8f, 0.8f), s * 0.08f, s * 0.08f, paint)
            }
            "camera" -> {
                c.drawRoundRect(r(0.12f, 0.3f, 0.88f, 0.8f), s * 0.1f, s * 0.1f, paint)
                c.drawRect(r(0.34f, 0.2f, 0.62f, 0.3f), paint)
                c.drawCircle(s * 0.5f, s * 0.55f, s * 0.14f, paint)
            }
            "image" -> {
                c.drawRoundRect(r(0.14f, 0.2f, 0.86f, 0.8f), s * 0.1f, s * 0.1f, paint)
                c.drawCircle(s * 0.34f, s * 0.38f, s * 0.07f, paint)
                p.moveTo(s * 0.2f, s * 0.72f); p.lineTo(s * 0.42f, s * 0.5f); p.lineTo(s * 0.56f, s * 0.64f)
                p.lineTo(s * 0.66f, s * 0.54f); p.lineTo(s * 0.8f, s * 0.72f)
                c.drawPath(p, paint)
            }
            "file" -> {
                p.moveTo(s * 0.28f, s * 0.14f); p.lineTo(s * 0.6f, s * 0.14f); p.lineTo(s * 0.76f, s * 0.3f)
                p.lineTo(s * 0.76f, s * 0.86f); p.lineTo(s * 0.28f, s * 0.86f); p.close()
                c.drawPath(p, paint)
                c.drawLine(s * 0.38f, s * 0.5f, s * 0.66f, s * 0.5f, paint)
                c.drawLine(s * 0.38f, s * 0.66f, s * 0.66f, s * 0.66f, paint)
            }
            "bolt" -> {
                p.moveTo(s * 0.6f, s * 0.12f); p.lineTo(s * 0.28f, s * 0.56f); p.lineTo(s * 0.5f, s * 0.56f)
                p.lineTo(s * 0.4f, s * 0.88f); p.lineTo(s * 0.72f, s * 0.44f); p.lineTo(s * 0.5f, s * 0.44f); p.close()
                c.drawPath(p, paint)
            }
            "brain" -> {
                c.drawCircle(s * 0.36f, s * 0.5f, s * 0.22f, paint)
                c.drawCircle(s * 0.64f, s * 0.5f, s * 0.22f, paint)
            }
        }
        c.restore()
    }
}
