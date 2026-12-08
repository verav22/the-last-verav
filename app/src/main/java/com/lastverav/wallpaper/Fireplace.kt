package com.lastverav.wallpaper

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.lastverav.R
import kotlin.math.min
import kotlin.math.sin

/**
 * A stone fireplace that lives on one page of his world: 8 hand-drawn flame frames, a warm glow
 * on the wall that flickers, and light pooling on the floor. He comes over to warm up.
 */
class Fireplace(res: Resources) {
    private val opts = BitmapFactory.Options().apply { inScaled = false }
    private val stone: Bitmap = BitmapFactory.decodeResource(res, R.drawable.verav_fireplace, opts)
    private val flames: List<Bitmap> = listOf(
        R.drawable.verav_fire_0, R.drawable.verav_fire_1, R.drawable.verav_fire_2, R.drawable.verav_fire_3,
        R.drawable.verav_fire_4, R.drawable.verav_fire_5, R.drawable.verav_fire_6, R.drawable.verav_fire_7,
    ).map { BitmapFactory.decodeResource(res, it, opts) }

    private val bmp = Paint(Paint.FILTER_BITMAP_FLAG)
    private val glow = Paint()
    private val dst = RectF()

    var folded = false

    /** World x of its centre: the middle page (or the only one). */
    fun worldX(world: Float) = (((world.toInt() - 1) / 2).coerceAtLeast(0)) + 0.5f

    /** Vertical centre as a fraction of screen height. */
    val y: Float get() = if (folded) 0.7f else 0.68f

    private fun size(w: Int, h: Int) = if (folded) w * 0.72f else min(w, h) * 0.46f

    fun onScreen(world: Float, viewLeft: Float) = (worldX(world) - viewLeft) in -0.4f..1.4f

    fun draw(c: Canvas, w: Int, h: Int, world: Float, viewLeft: Float, now: Long) {
        if (!onScreen(world, viewLeft)) return
        val s = size(w, h)
        val cx = (worldX(world) - viewLeft) * w
        val cy = (y * h).coerceAtMost(h - s * 0.52f)
        val t = now / 1000f
        val flicker = 0.8f + 0.12f * sin(t * 7.3f) + 0.08f * sin(t * 13.1f + 1f)

        // warm light on the wall and floor, breathing with the flames
        val fy = cy + s * 0.2f
        glow.shader = RadialGradient(cx, fy, s * 1.5f,
            intArrayOf(Color.argb((70 * flicker).toInt(), 190, 110, 55), Color.argb((25 * flicker).toInt(), 150, 85, 45), Color.TRANSPARENT),
            floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, fy, s * 1.5f, glow)

        dst.set(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2)
        c.drawBitmap(stone, null, dst, bmp)
        c.drawBitmap(flames[((now / 125) % flames.size).toInt()], null, dst, bmp)
    }
}
