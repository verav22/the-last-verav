package com.lastverav.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.lastverav.life.VeravState
import kotlin.math.min
import kotlin.random.Random

/**
 * The mess he leaves on the wallpaper: little charcoal piles of ash where he tapped his cigarette,
 * and a crushed butt when he finishes one. They stay a while, then fade away on their own
 * (or immediately via "clean up the ashes" in the app). Saved between restarts.
 */
class AshLayer(private val state: VeravState) {

    private class Bit(
        val worldX: Float, val y: Float,       // where it lands (world units / screen-height fraction)
        val fromX: Float, val fromY: Float,    // where it fell from (cigarette tip)
        val born: Long, val life: Long,        // wall-clock ms
        val butt: Boolean, val seed: Int,
    )

    private val bits = ArrayList<Bit>()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    fun load() {
        bits.clear()
        val now = System.currentTimeMillis()
        for (entry in state.ash.split(';')) {
            val f = entry.split(',')
            if (f.size != 8) continue
            runCatching {
                val b = Bit(f[0].toFloat(), f[1].toFloat(), f[2].toFloat(), f[3].toFloat(), f[4].toLong(), f[5].toLong(), f[6] == "1", f[7].toInt())
                if (now < b.born + b.life) bits.add(b)
            }
        }
    }

    private fun save() {
        state.ash = bits.joinToString(";") {
            "${it.worldX},${it.y},${it.fromX},${it.fromY},${it.born},${it.life},${if (it.butt) 1 else 0},${it.seed}"
        }
    }

    /** He tapped the cigarette (or finished it) with the tip at this world position. */
    fun drop(tipWorldX: Float, tipY: Float, butt: Boolean, rnd: Random = Random) {
        val landY = (tipY + 0.12f + rnd.nextFloat() * 0.12f).coerceIn(0.3f, 0.88f)
        val life = if (butt) rnd.nextLong(40, 70) * 60_000L else rnd.nextLong(20, 45) * 60_000L
        bits.add(Bit(tipWorldX + (rnd.nextFloat() - 0.5f) * 0.04f, landY, tipWorldX, tipY,
            System.currentTimeMillis(), life, butt, rnd.nextInt()))
        while (bits.size > 30) bits.removeAt(0)
        save()
    }

    fun draw(c: Canvas, w: Int, h: Int, viewLeft: Float, scale: Float) {
        if (bits.isEmpty()) return
        val now = System.currentTimeMillis()
        var expired = false
        for (b in bits) {
            val age = now - b.born
            if (age >= b.life) { expired = true; continue }
            val sx = (b.worldX - viewLeft) * w
            if (sx < -scale || sx > w + scale) continue
            val fade = min(1f, (b.life - age) / 120_000f) // the last two minutes: fades away
            val fall = min(1f, age / 1_400f)
            val r = Random(b.seed)
            if (fall < 1f) {
                // flakes still drifting down from the tip
                val fx = (b.fromX - viewLeft) * w
                for (i in 0 until 6) {
                    val k = (fall + i * 0.07f).coerceAtMost(1f)
                    val x = fx + (sx - fx) * k + (r.nextFloat() - 0.5f) * scale * 0.08f
                    val y = (b.fromY + (b.y - b.fromY) * k * k) * h
                    paint.color = Color.argb((170 * fade).toInt(), 150, 146, 138)
                    c.drawCircle(x, y, scale * (0.006f + r.nextFloat() * 0.006f), paint)
                }
                continue
            }
            val sy = b.y * h
            if (b.butt) drawButt(c, sx, sy, scale, fade, r) else drawPile(c, sx, sy, scale, fade, r)
        }
        if (expired) { bits.removeAll { now - it.born >= it.life }; save() }
    }

    private fun drawPile(c: Canvas, x: Float, y: Float, s: Float, a: Float, r: Random) {
        // a soft smudge, then grey and black specks heaped in a flat little mound
        paint.color = Color.argb((60 * a).toInt(), 40, 39, 37)
        rect.set(x - s * 0.09f, y - s * 0.02f, x + s * 0.09f, y + s * 0.025f)
        c.drawOval(rect, paint)
        repeat(26) {
            val dx = (r.nextFloat() - 0.5f) * s * 0.15f
            val dy = -r.nextFloat() * s * 0.035f * (1f - kotlin.math.abs(dx) / (s * 0.08f)).coerceAtLeast(0f)
            val g = if (r.nextFloat() < 0.25f) 25 else 110 + r.nextInt(60)
            paint.color = Color.argb((200 * a).toInt(), g, g - 3, g - 8)
            c.drawCircle(x + dx, y + dy, s * (0.004f + r.nextFloat() * 0.007f), paint)
        }
    }

    private fun drawButt(c: Canvas, x: Float, y: Float, s: Float, a: Float, r: Random) {
        c.save()
        c.rotate(-25f + r.nextFloat() * 50f, x, y)
        val len = s * 0.12f
        val th = s * 0.03f
        paint.color = Color.argb((50 * a).toInt(), 0, 0, 0)
        rect.set(x - len * 0.55f, y + th * 0.3f, x + len * 0.55f, y + th * 0.9f); c.drawOval(rect, paint) // shadow
        paint.color = Color.argb((235 * a).toInt(), 196, 190, 178)                                          // crushed paper
        rect.set(x - len / 2, y - th / 2, x + len / 2, y + th / 2); c.drawRoundRect(rect, th * 0.3f, th * 0.3f, paint)
        paint.color = Color.argb((200 * a).toInt(), 120, 114, 106)                                          // crease
        c.drawRect(x - len * 0.1f, y - th / 2, x - len * 0.06f, y + th / 2, paint)
        paint.color = Color.argb((235 * a).toInt(), 38, 36, 34)                                             // burnt end
        rect.set(x + len * 0.32f, y - th * 0.55f, x + len * 0.56f, y + th * 0.55f); c.drawOval(rect, paint)
        paint.color = Color.argb((150 * a).toInt(), 110, 106, 100)
        c.drawCircle(x + len * 0.52f, y, th * 0.25f, paint)
        c.restore()
    }

    fun clear() { bits.clear(); save() }
}
