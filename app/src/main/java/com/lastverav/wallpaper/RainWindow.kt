package com.lastverav.wallpaper

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.lastverav.R
import kotlin.math.min
import kotlin.random.Random

/**
 * A charcoal window that appears on the wallpaper every so often, somewhere in his world,
 * with rain falling outside. It fades in, stays a few minutes, fades out, comes back later.
 */
class RainWindow(res: Resources, private val rnd: Random = Random.Default) {
    private val frame: Bitmap = BitmapFactory.decodeResource(res, R.drawable.verav_window_frame, BitmapFactory.Options().apply { inScaled = false })

    // Glass panes in the 512 x 640 frame image (see tools/artgen/soot-rig.js).
    private val panes = arrayOf(
        floatArrayOf(40f, 40f, 245f, 309f), floatArrayOf(267f, 40f, 472f, 309f),
        floatArrayOf(40f, 331f, 245f, 600f), floatArrayOf(267f, 331f, 472f, 600f),
    ).map { floatArrayOf(it[0] / 512f, it[1] / 640f, it[2] / 512f, it[3] / 640f) }

    /** Centre of the window in world units (1 = one screen wide) and screen-height fraction. */
    var worldX = 0.5f; private set
    private var yUnit = 0.5f

    /** Set by the wallpaper: true on the tall, narrow cover screen. */
    var folded = false

    /** Vertical centre as a fraction of screen height. Folded: lower and centred, clear of the clock and top icons. */
    val y: Float get() = if (folded) 0.38f + 0.1f * yUnit else 0.18f + 0.14f * yUnit
    var alpha = 0f; private set
    val present: Boolean get() = alpha > 0.05f

    private var target = 0f
    private var nextChangeAt = 0L
    private var first = true

    private val sky = Paint()
    private val rain = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; color = Color.rgb(176, 182, 188) }
    private val drop = Paint(Paint.ANTI_ALIAS_FLAG)
    private val light = Paint()
    private val framePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val src = Rect(0, 0, frame.width, frame.height)
    private val dst = RectF()
    private val pane = RectF()

    fun update(now: Long, dtSec: Float, world: Float) {
        if (first) { first = false; nextChangeAt = now + 8_000L; return } // the first one shows up soon
        if (now >= nextChangeAt) {
            if (target == 0f) {
                // appear somewhere in his world
                target = 1f
                // centred on one of the pages, give or take a little
                val page = rnd.nextInt(maxOf(1, world.toInt()))
                worldX = page + 0.4f + rnd.nextFloat() * 0.2f
                yUnit = rnd.nextFloat()
                nextChangeAt = now + rnd.nextLong(3 * 60_000L, 8 * 60_000L)
            } else {
                target = 0f
                nextChangeAt = now + rnd.nextLong(40_000L, 150_000L)
            }
        }
        val step = dtSec / 3f // three-second fades
        alpha = if (target > alpha) minOf(target, alpha + step) else maxOf(target, alpha - step)
    }

    /** Screen-space x of the window centre, as a fraction of screen width. */
    fun screenX(viewLeft: Float) = worldX - viewLeft

    fun onScreen(viewLeft: Float): Boolean = present && screenX(viewLeft) in -0.3f..1.3f

    fun draw(c: Canvas, w: Int, h: Int, viewLeft: Float, now: Long) {
        if (!onScreen(viewLeft)) return
        val fw = if (folded) w * 0.6f else min(w, h) * 0.34f
        val fh = fw * 1.25f
        val cx = screenX(viewLeft) * w
        val cy = y * h
        dst.set(cx - fw / 2, cy - fh / 2, cx + fw / 2, cy + fh / 2)
        val a = alpha
        val t = now / 1000f

        // cold light from outside falling onto the dark wall
        light.shader = RadialGradient(cx, cy + fh * 0.3f, fw * 1.6f,
            intArrayOf(Color.argb((26 * a).toInt(), 170, 178, 186), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy + fh * 0.3f, fw * 1.6f, light)

        val flash = if ((now / 100) % 470 < 2) 1f else 0f // a far-off lightning flicker, rarely
        for ((pi, p) in panes.withIndex()) {
            pane.set(dst.left + p[0] * fw, dst.top + p[1] * fh, dst.left + p[2] * fw, dst.top + p[3] * fh)
            c.save()
            c.clipRect(pane)
            sky.shader = LinearGradient(0f, pane.top, 0f, pane.bottom,
                Color.argb((255 * a).toInt(), 34 + (40 * flash).toInt(), 38 + (40 * flash).toInt(), 42 + (40 * flash).toInt()),
                Color.argb((255 * a).toInt(), 18, 20, 22), Shader.TileMode.CLAMP)
            c.drawRect(pane, sky)
            // rain: slanted streaks falling at slightly different speeds
            val ph = pane.height()
            val r = Random(pi * 97 + 11)
            for (i in 0 until 26) {
                val x0 = r.nextFloat()
                val speed = 0.9f + r.nextFloat() * 0.6f
                val len = ph * (0.07f + r.nextFloat() * 0.09f)
                val off = r.nextFloat()
                val yy = ((off + t * speed) % 1f) * (ph + len) - len
                val xx = pane.left + x0 * pane.width() + yy * 0.12f
                rain.alpha = ((60 + 70 * r.nextFloat()) * a).toInt()
                rain.strokeWidth = fw * (0.004f + 0.003f * r.nextFloat())
                c.drawLine(xx, pane.top + yy, xx + len * 0.12f, pane.top + yy + len, rain)
            }
            // drops sliding down the glass
            for (i in 0 until 5) {
                val x0 = r.nextFloat()
                val slow = 0.03f + r.nextFloat() * 0.05f
                val yy = ((r.nextFloat() + t * slow) % 1f) * ph
                val dx = pane.left + x0 * pane.width()
                drop.color = Color.argb((70 * a).toInt(), 190, 194, 198)
                drop.strokeWidth = fw * 0.004f
                c.drawLine(dx, pane.top + yy - ph * 0.08f, dx, pane.top + yy, drop)
                drop.color = Color.argb((150 * a).toInt(), 205, 208, 210)
                c.drawCircle(dx, pane.top + yy, fw * 0.008f, drop)
            }
            c.restore()
        }
        framePaint.alpha = (255 * a).toInt()
        c.drawBitmap(frame, src, dst, framePaint)
    }
}
