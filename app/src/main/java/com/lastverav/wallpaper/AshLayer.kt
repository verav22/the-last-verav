package com.lastverav.wallpaper

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.lastverav.R
import com.lastverav.life.VeravState
import kotlin.math.min
import kotlin.random.Random

/**
 * The mess he leaves on the wallpaper: little charcoal piles of ash where he tapped his cigarette,
 * and a crushed butt when he finishes one. They stay a while, then fade away on their own
 * (or immediately via "clean up the ashes" in the app). Saved between restarts.
 */
class AshLayer(res: Resources, private val state: VeravState) {

    private val buttArt: List<Bitmap> = listOf(R.drawable.verav_butt_0, R.drawable.verav_butt_1, R.drawable.verav_butt_2, R.drawable.verav_butt_3)
        .map { BitmapFactory.decodeResource(res, it, BitmapFactory.Options().apply { inScaled = false }) }
    private val canArt: Bitmap = BitmapFactory.decodeResource(res, R.drawable.verav_can_floor, BitmapFactory.Options().apply { inScaled = false })
    private val bmpPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var seeded = false

    private class Bit(
        val worldX: Float, val y: Float,       // where it lands (world units / screen-height fraction)
        val fromX: Float, val fromY: Float,    // where it fell from (cigarette tip)
        val born: Long, val life: Long,        // wall-clock ms
        val kind: Int, val seed: Int,
    ) {
        val butt get() = kind == BUTT
    }

    private val bits = ArrayList<Bit>()
    private var lastSaved: String? = null
    // "clean up the ashes": everything fades away over FADE_MS, then it's gone
    private var fadeAt = 0L
    private var fadeFor = 0L
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    fun load() {
        bits.clear()
        seeded = false
        val now = System.currentTimeMillis()
        val saved = state.ash
        lastSaved = saved
        for (entry in saved.split(';')) {
            val f = entry.split(',')
            if (f.size != 8) continue
            runCatching {
                val b = Bit(f[0].toFloat(), f[1].toFloat(), f[2].toFloat(), f[3].toFloat(), f[4].toLong(), f[5].toLong(), f[6].toInt(), f[7].toInt())
                if (now < b.born + b.life) bits.add(b)
            }
        }
    }

    private fun save() {
        val s = bits.joinToString(";") {
            "${it.worldX},${it.y},${it.fromX},${it.fromY},${it.born},${it.life},${it.kind},${it.seed}"
        }
        lastSaved = s
        state.ash = s
    }

    /**
     * Called every frame: if the app cleaned up (or another wallpaper instance, e.g. the lock screen,
     * changed the ashes), pick that up right away instead of drawing, and later re-saving, stale ones.
     */
    fun sync() {
        val cleared = state.ashClearedAt
        if (cleared > state.ashHandledAt && fadeAt == 0L) {
            fadeAt = System.currentTimeMillis(); fadeFor = cleared; seeded = true
            return
        }
        if (state.ash != lastSaved) { val s = seeded; load(); seeded = s }
    }

    private fun finishFade() {
        if (fadeAt == 0L) return
        bits.clear(); fadeAt = 0L
        state.ashHandledAt = fadeFor
        save()
    }

    /** He tapped the cigarette (or finished it) with the tip at this world position. */
    fun drop(tipWorldX: Float, tipY: Float, butt: Boolean, rnd: Random = Random) {
        finishFade()
        val landY = (tipY + 0.12f + rnd.nextFloat() * 0.12f).coerceIn(0.3f, 0.88f)
        val life = if (butt) rnd.nextLong(60, 120) * 60_000L else rnd.nextLong(25, 50) * 60_000L
        bits.add(Bit(tipWorldX + (rnd.nextFloat() - 0.5f) * 0.04f, landY, tipWorldX, tipY,
            System.currentTimeMillis(), life, if (butt) BUTT else PILE, rnd.nextInt()))
        trim()
        save()
    }

    /** He threw the empty spray can: it flies in an arc and stays on the floor until you clean up. */
    fun throwCan(fromWorldX: Float, fromY: Float, rnd: Random = Random) {
        finishFade()
        val landX = fromWorldX - 0.08f - rnd.nextFloat() * 0.16f
        val landY = 0.8f + rnd.nextFloat() * 0.08f
        bits.add(Bit(landX, landY, fromWorldX, fromY, System.currentTimeMillis() + 550L, 7 * 24 * 3_600_000L, CAN, rnd.nextInt()))
        trim()
        save()
    }

    /** Old piles and butts go first; cans stay until you clean. */
    private fun trim() {
        while (bits.size > 40) {
            val i = bits.indexOfFirst { it.kind != CAN }
            bits.removeAt(if (i >= 0) i else 0)
        }
    }

    /** A few old butts are always lying around somewhere in his world. */
    fun seedIfSparse(world: Float, rnd: Random = Random) {
        if (seeded) return
        seeded = true
        if (System.currentTimeMillis() - state.ashClearedAt < 3 * 3600_000L) return // you just cleaned
        val butts = bits.count { it.butt }
        if (butts >= 4) return
        val now = System.currentTimeMillis()
        repeat(rnd.nextInt(3, 6) - butts.coerceAtMost(2)) {
            val x = 0.1f + rnd.nextFloat() * (world - 0.2f)
            val y = 0.55f + rnd.nextFloat() * 0.33f
            bits.add(Bit(x, y, x, y, now - 5_000L, rnd.nextLong(60, 120) * 60_000L, BUTT, rnd.nextInt()))
        }
        save()
    }

    fun draw(c: Canvas, w: Int, h: Int, viewLeft: Float, scale: Float) {
        if (bits.isEmpty()) { if (fadeAt != 0L) finishFade(); return }
        val now = System.currentTimeMillis()
        var gone = 1f // cleaning up: it all fades away and lifts off a little, like dust being blown
        if (fadeAt != 0L) {
            gone = 1f - (now - fadeAt) / FADE_MS
            if (gone <= 0f) { finishFade(); return }
            c.save(); c.translate(0f, -(1f - gone) * h * 0.02f)
        }
        var expired = false
        for (b in bits) {
            val age = now - b.born
            if (age >= b.life) { expired = true; continue }
            if (age < 0) continue
            val sx = (b.worldX - viewLeft) * w
            val fade = min(1f, (b.life - age) / 120_000f) * gone // the last two minutes: fades away
            val r = Random(b.seed)
            if (b.kind == CAN) { drawCan(c, b, age, sx, w, h, viewLeft, scale, fade, r); continue }
            if (sx < -scale || sx > w + scale) continue
            val fall = min(1f, age / 1_400f)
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
        if (fadeAt != 0L) c.restore()
        else if (expired) { bits.removeAll { now - it.born >= it.life }; save() }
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
        val art = buttArt[(r.nextInt() and 0x7fffffff) % buttArt.size]
        val bw = s * 0.24f
        val bh = bw * art.height / art.width
        c.save()
        c.rotate(-35f + r.nextFloat() * 70f, x, y)
        if (r.nextBoolean()) c.scale(-1f, 1f, x, y) // some lie the other way round
        bmpPaint.alpha = (255 * a).toInt()
        rect.set(x - bw / 2, y - bh / 2, x + bw / 2, y + bh / 2)
        c.drawBitmap(art, null, rect, bmpPaint)
        c.restore()
    }

    private fun drawCan(c: Canvas, b: Bit, age: Long, sx: Float, w: Int, h: Int, viewLeft: Float, s: Float, a: Float, r: Random) {
        val cw = s * 0.3f
        val ch = cw * canArt.height / canArt.width
        val rest = -12f + r.nextFloat() * 24f
        val flight = 900f
        val k = min(1f, age / flight)
        val fx = (b.fromX - viewLeft) * w
        val x = fx + (sx - fx) * k
        val y = (b.fromY + (b.y - b.fromY) * k) * h - kotlin.math.sin(k * Math.PI).toFloat() * h * 0.12f // up over his shoulder, then down
        if (x < -cw || x > w + cw) return
        val spin = if (k < 1f) k * 540f else 0f
        // a little bounce when it lands
        val bounce = if (age > flight && age < flight + 350) kotlin.math.sin((age - flight) / 350f * Math.PI).toFloat() * s * 0.03f else 0f
        c.save()
        c.rotate(rest + spin, x, y - bounce)
        bmpPaint.alpha = (255 * a).toInt()
        rect.set(x - cw / 2, y - bounce - ch / 2, x + cw / 2, y - bounce + ch / 2)
        c.drawBitmap(canArt, null, rect, bmpPaint)
        c.restore()
    }

    fun clear() { bits.clear(); save() }

    private companion object { const val PILE = 0; const val BUTT = 1; const val CAN = 2; const val FADE_MS = 1_800f }
}
