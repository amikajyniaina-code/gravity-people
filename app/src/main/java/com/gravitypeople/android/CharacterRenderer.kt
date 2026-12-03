package com.gravitypeople.android

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import com.gravitypeople.core.CState
import com.gravitypeople.core.Character
import com.gravitypeople.core.CharacterAnimator
import com.gravitypeople.core.Dim
import com.gravitypeople.core.Eyes
import com.gravitypeople.core.Mouth
import com.gravitypeople.core.Rig
import kotlin.math.cos
import kotlin.math.sin

/** Dessine un personnage (vecteur pur, Canvas/Path) à partir du [Rig] calculé par [CharacterAnimator]. Unités monde. */
class CharacterRenderer {
    private val animator = CharacterAnimator()
    private val ink = Color.parseColor("#2D2A3E")
    private val bodyColors = intArrayOf(
        Color.parseColor("#FF7A6B"), Color.parseColor("#3CCFA9"), Color.parseColor("#FFC83D"), Color.parseColor("#4FA8FF"),
        Color.parseColor("#A07BFF"), Color.parseColor("#FF8FC7"), Color.parseColor("#FF9F43"), Color.parseColor("#9BD93C"))
    private val skins = intArrayOf(Color.parseColor("#FFE1CC"), Color.parseColor("#F6D2B0"), Color.parseColor("#FFE8D2"), Color.parseColor("#F2C9A5"), Color.parseColor("#FFD9BD"))
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val path = Path()
    private val mat = Matrix()
    private val mv = FloatArray(9)

    private fun shade(c: Int, f: Float): Int = Color.rgb((Color.red(c) * f).toInt(), (Color.green(c) * f).toInt(), (Color.blue(c) * f).toInt())

    private fun limb(canvas: Canvas, x0: Float, y0: Float, x1: Float, y1: Float, x2: Float, y2: Float, w: Float, col: Int) {
        path.reset(); path.moveTo(x0, y0); path.lineTo(x1, y1); if (x2 != x1 || y2 != y1) path.lineTo(x2, y2)
        line.color = ink; line.strokeWidth = w + 0.05f; canvas.drawPath(path, line)
        line.color = col; line.strokeWidth = w; canvas.drawPath(path, line)
    }

    fun draw(canvas: Canvas, c: Character, t: Float) {
        val r = animator.build(c, t)
        val body = bodyColors[c.p.colorIndex % bodyColors.size]
        val dark = shade(body, 0.78f)
        val skin = skins[c.id % skins.size]

        // Tache de contact au sol
        if (c.hasGround) {
            val d = (c.x - c.gqx) * c.gnx + (c.y - c.gqy) * c.gny
            val px = c.x - c.gnx * d; val py = c.y - c.gny * d
            canvas.save(); canvas.rotate(Math.toDegrees(Math.atan2(c.gnx.toDouble(), -c.gny.toDouble())).toFloat(), px, py)
            fill.color = Color.argb(28, 40, 30, 60)
            canvas.drawOval(px - 0.28f, py - 0.04f, px + 0.28f, py + 0.04f, fill)
            canvas.restore()
        }

        // Membres lointains, torse, jambe proche
        limb(canvas, r.hipX, r.hipY, r.kneeX[1], r.kneeY[1], r.footX[1], r.footY[1], 0.085f, shade(dark, 0.85f))
        foot(canvas, r, 1, shade(dark, 0.7f))
        limb(canvas, r.shX, r.shY, r.elbX[1], r.elbY[1], r.handX[1], r.handY[1], 0.07f, shade(body, 0.9f))
        hand(canvas, r, 1, skin)
        limb(canvas, r.hipX, r.hipY, r.shX, r.shY, r.shX, r.shY, 0.27f, body)
        limb(canvas, r.hipX, r.hipY, r.kneeX[0], r.kneeY[0], r.footX[0], r.footY[0], 0.085f, dark)
        foot(canvas, r, 0, shade(dark, 0.7f))

        head(canvas, r, c, body, skin)

        limb(canvas, r.shX, r.shY, r.elbX[0], r.elbY[0], r.handX[0], r.handY[0], 0.07f, body)
        hand(canvas, r, 0, skin)

        if (c.state == CState.LYING && c.lyingTime < 1.4f) stars(canvas, r, t)
    }

    private fun foot(canvas: Canvas, r: Rig, i: Int, col: Int) {
        // semelle : petit segment vers l'avant de la tête (approximation de la direction d'avant du corps)
        val fx = r.headFX * 0.07f; val fy = r.headFY * 0.07f
        limb(canvas, r.footX[i], r.footY[i], r.footX[i] + fx, r.footY[i] + fy, r.footX[i] + fx, r.footY[i] + fy, 0.075f, col)
    }

    private fun hand(canvas: Canvas, r: Rig, i: Int, skin: Int) {
        line.color = ink; line.strokeWidth = 0.02f; fill.color = skin
        canvas.drawCircle(r.handX[i], r.handY[i], 0.05f, fill); canvas.drawCircle(r.handX[i], r.handY[i], 0.05f, line)
    }

    private fun head(canvas: Canvas, r: Rig, c: Character, body: Int, skin: Int) {
        val hr = Dim.HEAD_R
        fill.color = skin; canvas.drawCircle(r.headX, r.headY, hr, fill)
        line.color = ink; line.strokeWidth = 0.04f; canvas.drawCircle(r.headX, r.headY, hr, line)
        // repère local de la tête : x = avant, y = haut
        mv[0] = r.headFX; mv[1] = r.headUX; mv[2] = r.headX
        mv[3] = r.headFY; mv[4] = r.headUY; mv[5] = r.headY
        mv[6] = 0f; mv[7] = 0f; mv[8] = 1f
        mat.setValues(mv)
        canvas.save(); canvas.concat(mat)
        accessory(canvas, c.p.accessory, body)
        face(canvas, r)
        canvas.restore()
    }

    private fun accessory(canvas: Canvas, kind: Int, body: Int) {
        line.color = ink; line.strokeWidth = 0.035f; fill.color = body
        path.reset()
        when (kind) {
            0 -> { // épis
                path.moveTo(-0.04f, 0.14f); path.quadTo(-0.07f, 0.24f, -0.02f, 0.27f)
                path.moveTo(0.02f, 0.15f); path.quadTo(0.03f, 0.26f, 0.08f, 0.26f)
                path.moveTo(0.08f, 0.13f); path.quadTo(0.13f, 0.2f, 0.16f, 0.2f)
                canvas.drawPath(path, line)
            }
            1 -> { // bonnet
                path.moveTo(-0.15f, 0.04f); path.cubicTo(-0.17f, 0.27f, 0.17f, 0.27f, 0.15f, 0.04f); path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, line)
                canvas.drawCircle(0f, 0.2f, 0.035f, fill); canvas.drawCircle(0f, 0.2f, 0.035f, line)
            }
            2 -> { // antenne
                path.moveTo(0f, 0.14f); path.quadTo(-0.04f, 0.22f, 0.02f, 0.29f); canvas.drawPath(path, line)
                canvas.drawCircle(0.02f, 0.31f, 0.04f, fill); canvas.drawCircle(0.02f, 0.31f, 0.04f, line)
            }
            3 -> { // nœud
                path.moveTo(-0.08f, 0.15f); path.lineTo(-0.17f, 0.22f); path.lineTo(-0.17f, 0.09f); path.close()
                path.moveTo(-0.08f, 0.15f); path.lineTo(0.01f, 0.22f); path.lineTo(0.01f, 0.09f); path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, line)
            }
            else -> { // oreilles de chat
                path.moveTo(-0.13f, 0.08f); path.lineTo(-0.11f, 0.24f); path.lineTo(0f, 0.14f); path.close()
                path.moveTo(0.03f, 0.14f); path.lineTo(0.11f, 0.24f); path.lineTo(0.14f, 0.08f); path.close()
                canvas.drawPath(path, fill); canvas.drawPath(path, line)
            }
        }
    }

    private fun face(canvas: Canvas, r: Rig) {
        line.color = ink; line.strokeWidth = 0.025f; fill.color = ink
        val ex = floatArrayOf(0.035f, 0.105f); val ey = 0.03f
        val look = r.lookX * 0.012f
        for (k in 0..1) {
            val x = ex[k]
            when (r.eyes) {
                Eyes.WIDE -> {
                    fill.color = Color.WHITE; canvas.drawCircle(x, ey, 0.037f, fill); canvas.drawCircle(x, ey, 0.037f, line)
                    fill.color = ink; canvas.drawCircle(x + look, ey, 0.018f, fill)
                }
                Eyes.CLOSED -> { path.reset(); path.moveTo(x - 0.03f, ey); path.quadTo(x, ey - 0.025f, x + 0.03f, ey); canvas.drawPath(path, line) }
                Eyes.DIZZY -> {
                    path.reset(); path.moveTo(x - 0.027f, ey - 0.027f); path.lineTo(x + 0.027f, ey + 0.027f)
                    path.moveTo(x - 0.027f, ey + 0.027f); path.lineTo(x + 0.027f, ey - 0.027f); canvas.drawPath(path, line)
                }
                else -> if (r.blink) { path.reset(); path.moveTo(x - 0.025f, ey); path.lineTo(x + 0.025f, ey); canvas.drawPath(path, line) }
                else { fill.color = ink; canvas.drawCircle(x + look, ey, 0.022f, fill) }
            }
        }
        path.reset()
        when (r.mouth) {
            Mouth.SMILE -> { path.moveTo(0.05f, -0.055f); path.quadTo(0.085f, -0.095f, 0.125f, -0.05f); canvas.drawPath(path, line) }
            Mouth.O -> { fill.color = ink; canvas.drawCircle(0.09f, -0.07f, 0.026f, fill) }
            Mouth.FLAT -> { path.moveTo(0.05f, -0.07f); path.lineTo(0.125f, -0.07f); canvas.drawPath(path, line) }
            Mouth.WAVY -> { path.moveTo(0.04f, -0.07f); path.lineTo(0.07f, -0.05f); path.lineTo(0.1f, -0.08f); path.lineTo(0.13f, -0.06f); canvas.drawPath(path, line) }
            Mouth.OPEN -> { path.moveTo(0.05f, -0.05f); path.quadTo(0.09f, -0.13f, 0.13f, -0.05f); path.close(); fill.color = ink; canvas.drawPath(path, fill) }
            else -> { path.moveTo(0.05f, -0.07f); path.lineTo(0.125f, -0.07f); line.strokeWidth = 0.04f; canvas.drawPath(path, line); line.strokeWidth = 0.025f }
        }
    }

    private fun stars(canvas: Canvas, r: Rig, t: Float) {
        line.color = Color.parseColor("#FFB300"); line.strokeWidth = 0.03f
        for (k in 0..2) {
            val a = t * 6f + k * 2.094f
            val sx = r.headX + r.headUX * 0.30f + cos(a) * 0.17f
            val sy = r.headY + r.headUY * 0.30f + sin(a) * 0.06f
            canvas.drawLine(sx - 0.035f, sy, sx + 0.035f, sy, line); canvas.drawLine(sx, sy - 0.035f, sx, sy + 0.035f, line)
        }
    }
}
