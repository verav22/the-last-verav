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
import com.lastverav.life.Sky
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

    /** Vertical centre as a fraction of screen height: always below the lock-screen clock (top ~30% of the screen). */
    val y: Float get() = if (folded) 0.5f + 0.05f * yUnit else 0.48f + 0.06f * yUnit
    var alpha = 0f; private set

    /** Sky outside: Sky.NONE (storm), Sky.MOON or Sky.SUN. It always rains, and there's always lightning. */
    var sky = 0

    /** False in the app: the window only appears when you text him, not on its own schedule. */
    var auto = true

    // lightning: a strike every 6-20 s, a double flash with a bolt in one pane
    private var nextStrikeAt = 0L
    private var strikeAt = -10_000L
    private var strikeSeed = 0
    private val bolt = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; style = Paint.Style.STROKE }
    private val orb = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cloud = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = android.graphics.Path()
    val present: Boolean get() = alpha > 0.05f

    private var target = 0f
    private var nextChangeAt = 0L
    private var first = true

    private val skyPaint = Paint()
    private val rain = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; color = Color.rgb(176, 182, 188) }
    private val drop = Paint(Paint.ANTI_ALIAS_FLAG)
    private val light = Paint()
    private val framePaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val src = Rect(0, 0, frame.width, frame.height)
    private val dst = RectF()
    private val pane = RectF()

    /** You texted him: the window comes right now, on the page you're looking at, and stays a while. */
    fun showNow(viewLeft: Float, now: Long, rnd: Random = Random) {
        first = false
        if (target == 0f || !onScreen(viewLeft)) {
            if (!onScreen(viewLeft)) alpha = 0f
            worldX = viewLeft + 0.45f + rnd.nextFloat() * 0.1f
            yUnit = rnd.nextFloat()
        }
        target = 1f
        nextChangeAt = now + 12 * 60_000L
        nextStrikeAt = now + 2_500L // and a strike soon after, for drama
    }

    fun update(now: Long, dtSec: Float, world: Float) {
        if (now >= nextStrikeAt) {
            strikeAt = now
            strikeSeed = rnd.nextInt()
            nextStrikeAt = now + if (sky == Sky.NONE) rnd.nextLong(3_500L, 11_000L) else rnd.nextLong(6_000L, 20_000L)
        }
        if (!auto && now >= nextChangeAt && target > 0f) { target = 0f; nextChangeAt = Long.MAX_VALUE }
        if (!auto) { fade(dtSec); return }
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
        fade(dtSec)
    }

    private fun fade(dtSec: Float) {
        val step = dtSec / 3f // three-second fades
        alpha = if (target > alpha) minOf(target, alpha + step) else maxOf(target, alpha - step)
    }

    /** Lightning brightness right now: a quick double flash, 0..1. */
    private fun flashAt(now: Long): Float {
        val d = now - strikeAt
        return when {
            d < 0 -> 0f
            d < 90 -> 1f
            d < 170 -> 0.25f
            d < 260 -> 0.85f
            d < 700 -> 0.85f * (1f - (d - 260) / 440f)
            else -> 0f
        }
    }

    /** Screen-space x of the window centre, as a fraction of screen width. */
    fun screenX(viewLeft: Float) = worldX - viewLeft

    fun onScreen(viewLeft: Float): Boolean = present && screenX(viewLeft) in -0.3f..1.3f

    fun draw(c: Canvas, w: Int, h: Int, viewLeft: Float, now: Long) {
        if (!onScreen(viewLeft)) return
        val fw = if (folded) w * 0.5f else min(w, h) * 0.3f
        val fh = fw * 1.25f
        val cx = screenX(viewLeft) * w
        val cy = y * h
        dst.set(cx - fw / 2, cy - fh / 2, cx + fw / 2, cy + fh / 2)
        val a = alpha
        val t = (now % 3_600_000L) / 1000f // keep float precision on phones that have been up for days

        // cold light from outside falling onto the dark wall
        light.shader = RadialGradient(cx, cy + fh * 0.3f, fw * 1.6f,
            intArrayOf(Color.argb((26 * a).toInt(), 170, 178, 186), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy + fh * 0.3f, fw * 1.6f, light)

        val flash = flashAt(now)
        if (flash > 0f) { // the flash lights up the room a little too
            light.shader = RadialGradient(cx, cy, fw * 2.2f,
                intArrayOf(Color.argb((60 * a * flash).toInt(), 200, 210, 225), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, fw * 2.2f, light)
        }
        // sky colours: storm night, moonlit night, rainy morning
        val (top, bottom) = when (sky) {
            Sky.MOON -> intArrayOf(22, 28, 44) to intArrayOf(10, 13, 22)
            Sky.SUN -> intArrayOf(128, 122, 108) to intArrayOf(74, 78, 84)
            else -> intArrayOf(34, 38, 42) to intArrayOf(18, 20, 22)
        }
        val boltPane = (strikeSeed and 0x7fffffff) % 4
        for ((pi, p) in panes.withIndex()) {
            pane.set(dst.left + p[0] * fw, dst.top + p[1] * fh, dst.left + p[2] * fw, dst.top + p[3] * fh)
            c.save()
            c.clipRect(pane)
            val fl = (90 * flash).toInt()
            skyPaint.shader = LinearGradient(0f, pane.top, 0f, pane.bottom,
                Color.argb((255 * a).toInt(), minOf(255, top[0] + fl), minOf(255, top[1] + fl), minOf(255, top[2] + fl + 10)),
                Color.argb((255 * a).toInt(), minOf(255, bottom[0] + fl / 2), minOf(255, bottom[1] + fl / 2), minOf(255, bottom[2] + fl / 2)),
                Shader.TileMode.CLAMP)
            c.drawRect(pane, skyPaint)
            drawOrb(c, fw, fh, a, t)
            if (flash > 0.2f && pi == boltPane) drawBolt(c, a * flash)
            // rain: slanted streaks falling at slightly different speeds
            val ph = pane.height()
            val r = Random(pi * 97 + 11)
            for (i in 0 until if (sky == Sky.NONE) 40 else 26) {
                val x0 = r.nextFloat()
                val speed = 0.9f + r.nextFloat() * 0.6f
                val len = ph * (0.07f + r.nextFloat() * 0.09f)
                val off = r.nextFloat()
                val yy = ((off + t * speed) % 1f) * (ph + len) - len
                val xx = pane.left + x0 * pane.width() + yy * 0.12f
                rain.alpha = ((if (sky == Sky.SUN) 110 else 60) + 70 * r.nextFloat()).times(a).toInt().coerceAtMost(255)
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

    /** The moon or the sun, seen through the rain, with slow clouds drifting over it. Window coordinates. */
    private fun drawOrb(c: Canvas, fw: Float, fh: Float, a: Float, t: Float) {
        if (sky == Sky.NONE) return
        val moon = sky == Sky.MOON
        val ox = dst.left + fw * (if (moon) 0.7f else 0.3f)
        val oy = dst.top + fh * (if (moon) 0.22f else 0.25f)
        val rad = fw * (if (moon) 0.12f else 0.14f)
        // glow
        orb.shader = RadialGradient(ox, oy, rad * (if (moon) 3.2f else 4.2f),
            intArrayOf(if (moon) Color.argb((90 * a).toInt(), 170, 185, 215) else Color.argb((150 * a).toInt(), 255, 226, 170), Color.TRANSPARENT),
            null, Shader.TileMode.CLAMP)
        c.drawCircle(ox, oy, rad * (if (moon) 3.2f else 4.2f), orb)
        orb.shader = null
        if (moon) {
            orb.color = Color.argb((235 * a).toInt(), 226, 228, 218)
            c.drawCircle(ox, oy, rad, orb)
            orb.color = Color.argb((50 * a).toInt(), 120, 124, 120) // craters
            c.drawCircle(ox - rad * 0.3f, oy - rad * 0.2f, rad * 0.22f, orb)
            c.drawCircle(ox + rad * 0.35f, oy + rad * 0.25f, rad * 0.15f, orb)
            c.drawCircle(ox + rad * 0.05f, oy + rad * 0.5f, rad * 0.1f, orb)
        } else {
            orb.color = Color.argb((240 * a).toInt(), 255, 240, 205)
            c.drawCircle(ox, oy, rad, orb)
        }
        // clouds drifting across it
        for (i in 0 until 3) {
            val speed = 0.012f + i * 0.006f
            val u = ((t * speed + i * 0.37f) % 1.4f) - 0.2f
            val cxx = dst.left + fw * u
            val cyy = oy + rad * (-0.6f + i * 0.6f)
            cloud.color = if (moon) Color.argb((110 * a).toInt(), 30, 34, 46) else Color.argb((90 * a).toInt(), 108, 106, 100)
            c.drawOval(cxx - fw * 0.16f, cyy - rad * 0.28f, cxx + fw * 0.16f, cyy + rad * 0.28f, cloud)
            c.drawOval(cxx - fw * 0.08f, cyy - rad * 0.45f, cxx + fw * 0.06f, cyy + rad * 0.1f, cloud)
        }
    }

    /** A jagged bolt in the current pane. */
    private fun drawBolt(c: Canvas, k: Float) {
        val r = Random(strikeSeed)
        path.reset()
        var x = pane.left + pane.width() * (0.25f + r.nextFloat() * 0.5f)
        var y = pane.top
        path.moveTo(x, y)
        val segs = 7
        for (i in 1..segs) {
            x += (r.nextFloat() - 0.5f) * pane.width() * 0.22f
            y = pane.top + pane.height() * (i.toFloat() / segs) * 0.9f
            path.lineTo(x, y)
        }
        bolt.color = Color.argb((90 * k).toInt(), 190, 205, 255)
        bolt.strokeWidth = pane.width() * 0.05f
        c.drawPath(path, bolt)
        bolt.color = Color.argb((255 * k).toInt(), 240, 244, 255)
        bolt.strokeWidth = pane.width() * 0.012f
        c.drawPath(path, bolt)
    }
}
