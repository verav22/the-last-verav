package com.lastverav.wallpaper

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.util.Base64
import com.lastverav.R
import com.lastverav.life.Doodles
import com.lastverav.life.VeravState
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.random.Random

/**
 * Spray paint on the walls of his room: whatever you texted him in a graffiti tag hand, or a
 * drawing when you ask for one ("draw a cross"). Sprayed bit by bit while he holds the can, in a
 * dusty off-white with a grainy spray texture, overspray and drips. He picks the spot himself,
 * anywhere on his walls (all the home-screen pages), away from what's already there.
 * Everything stays until you have him clean the wall. Saved in prefs (when [state] is given)
 * so the home and lock screen share them.
 */
class GraffitiLayer(res: Resources, private val state: VeravState?) {

    class Tag(val id: Long, val text: String, val worldX: Float, val y: Float, val angle: Float, val born: Long, val seed: Int) {
        val doodle: Doodles.Doodle? = if (text.startsWith(DOODLE)) Doodles.byName(text.drop(1)) else null
        val lines: List<String> = if (doodle != null) emptyList() else wrap(text)
        val duration: Long = durationFor(text)
    }

    private val tags = ArrayList<Tag>()
    private var lastSaved: String? = null
    private var washAt = 0L // he's scrubbing the wall: everything fades out

    private val font: Typeface = runCatching { res.getFont(R.font.tag) }.getOrDefault(Typeface.create("casual", Typeface.BOLD))
    private val paintColor = Color.rgb(206, 202, 194) // dusty off-white, not glaring

    /** Spray grain: speckled alpha so the paint looks sprayed onto a rough wall, not printed. */
    private val grain: Bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888).apply {
        val r = Random(7)
        val px = IntArray(96 * 96) {
            val a = if (r.nextFloat() < 0.08f) 60 + r.nextInt(80) else 170 + r.nextInt(85)
            Color.argb(a, 206, 202, 194)
        }
        setPixels(px, 0, 96, 0, 0, 96, 96)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = font; color = paintColor
        shader = BitmapShader(grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = font; color = paintColor; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val drip = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paintColor; strokeCap = Paint.Cap.ROUND }
    private val dust = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = paintColor }
    private val path = Path()

    // ------------------------------------------------------------------ storage
    fun sync() {
        val s = state ?: return
        val saved = s.graffiti
        if (saved == lastSaved) return
        if (saved.isEmpty() && tags.isNotEmpty() && lastSaved != null) { // cleaned from the app: wash it off, don't just vanish
            lastSaved = saved
            washAt = System.currentTimeMillis()
            return
        }
        lastSaved = saved
        washAt = 0L
        tags.clear()
        for (e in saved.split(';')) {
            val f = e.split(',')
            if (f.size != 7) continue
            runCatching {
                val text = String(Base64.decode(f[1], Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)
                tags.add(Tag(f[0].toLong(), text, f[2].toFloat(), f[3].toFloat(), f[4].toFloat(), f[5].toLong(), f[6].toInt()))
            }
        }
    }

    private fun save() {
        val str = tags.joinToString(";") {
            val b = Base64.encodeToString(it.text.toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP)
            "${it.id},$b,${it.worldX},${it.y},${it.angle},${it.born},${it.seed}"
        }
        lastSaved = str
        state?.graffiti = str
    }

    fun has(id: Long): Boolean { sync(); return tags.any { it.id == id } }

    /** He sprays [text] at this spot, starting after [startDelayMs]. Null if it's already on the wall. */
    fun add(id: Long, text: String, worldX: Float, y: Float, startDelayMs: Long = 2_000L, rnd: Random = Random): Tag? {
        sync()
        if (washAt != 0L) { tags.clear(); washAt = 0L }
        if (tags.any { it.id == id }) return null
        val t = Tag(id, text.trim().take(80), worldX, y, -7f + rnd.nextFloat() * 14f, System.currentTimeMillis() + startDelayMs, rnd.nextInt())
        tags.add(t)
        while (tags.size > 30) tags.removeAt(0) // the oldest gets painted over
        save()
        return t
    }

    fun clear() { washAt = System.currentTimeMillis(); lastSaved = ""; state?.graffiti = "" }

    /** True while he's still spraying something. */
    fun spraying(wall: Long = System.currentTimeMillis()) = tags.any { wall - it.born in -3_000L until it.duration }

    // ------------------------------------------------------------------ where
    /** Half width and half height of a tag on this screen, as fractions of screen width / height. */
    fun extent(t: Tag, w: Int, h: Int): Pair<Float, Float> {
        if (t.doodle != null) { val s = doodleSize(w, h); return s / 2f / w to s / 2f / h }
        val s = textSize(t, w, h)
        val longest = t.lines.maxOf { fill.measureText(it) }
        return longest / 2f / w to s * 1.1f * t.lines.size / 2f / h
    }

    /**
     * He picks a spot on his walls himself: somewhere in his world (more often the page you're on,
     * so you catch him at it), clear of the clock at the top, the dock at the bottom and his other work.
     */
    fun chooseSpot(text: String, world: Float, viewLeft: Float, w: Int, h: Int, rnd: Random = Random): Pair<Float, Float> {
        sync()
        val probe = Tag(0, text, 0f, 0f, 0f, 0L, 0)
        val (hw, hh) = extent(probe, w, h)
        val pages = maxOf(1, world.toInt())
        var best = viewLeft + 0.5f to 0.45f
        var bestScore = Float.MAX_VALUE
        repeat(30) {
            val page = if (rnd.nextFloat() < 0.6f) (viewLeft + 0.5f).toInt().coerceIn(0, pages - 1) else rnd.nextInt(pages)
            val x = page + hw + 0.04f + rnd.nextFloat() * maxOf(0.001f, 1f - 2 * hw - 0.08f)
            val y = (0.3f + hh) + rnd.nextFloat() * maxOf(0.001f, 0.78f - 0.3f - 2 * hh)
            var score = 0f
            for (t in tags) {
                val (ohw, ohh) = extent(t, w, h)
                val ox = (hw + ohw) - abs(t.worldX - x)
                val oy = (hh + ohh) - abs(t.y - y)
                if (ox > 0 && oy > 0) score += ox * oy * 10f
                score += 0.02f / (0.05f + hypot(t.worldX - x, t.y - y)) // a bit of breathing room
            }
            score += rnd.nextFloat() * 0.01f
            if (score < bestScore) { bestScore = score; best = x to y }
        }
        return best
    }

    // ------------------------------------------------------------------ drawing
    private fun doodleSize(w: Int, h: Int) = min(w, h) * 0.3f

    private fun textSize(t: Tag, w: Int, h: Int): Float {
        var s = min(w, h) * 0.11f
        fill.textSize = s
        val longest = t.lines.maxOf { fill.measureText(it) }
        if (longest > w * 0.72f) s *= w * 0.72f / longest
        fill.textSize = s; halo.textSize = s
        return s
    }

    fun draw(c: Canvas, w: Int, h: Int, viewLeft: Float, wall: Long) {
        var wash = 1f
        if (washAt != 0L) {
            wash = 1f - (wall - washAt) / 2_500f
            if (wash <= 0f) { tags.clear(); washAt = 0L; return }
        }
        for (t in tags) {
            val cx = (t.worldX - viewLeft) * w
            if (cx < -w * 0.6f || cx > w * 1.6f) continue
            val age = wall - t.born
            if (age < 0) continue
            val p = (age.toFloat() / t.duration).coerceIn(0f, 1f)
            val cy = t.y * h
            c.save()
            c.rotate(t.angle, cx, cy)
            val d = t.doodle
            if (d != null) drawDoodle(c, t, d, cx, cy, w, h, p, age, wash)
            else drawText(c, t, cx, cy, w, h, p, age, wash)
            c.restore()
        }
    }

    private fun drawText(c: Canvas, t: Tag, cx: Float, cy: Float, w: Int, h: Int, p: Float, age: Long, a: Float) {
        val s = textSize(t, w, h)
        val chars = t.lines.sumOf { it.length }.coerceAtLeast(1)
        val progress = p * chars
        val lineH = s * 1.1f
        val totalH = lineH * t.lines.size
        halo.maskFilter = BlurMaskFilter(s * 0.2f, BlurMaskFilter.Blur.NORMAL)
        halo.style = Paint.Style.FILL_AND_STROKE; halo.strokeWidth = s * 0.06f
        fill.style = Paint.Style.FILL
        var done = 0f
        val r = Random(t.seed)
        for ((li, line) in t.lines.withIndex()) {
            val lw = fill.measureText(line)
            val left = cx - lw / 2
            val base = cy - totalH / 2 + lineH * (li + 0.8f)
            val shown = (progress - done).coerceIn(0f, line.length.toFloat())
            done += line.length
            if (shown <= 0f) { repeat(line.length) { r.nextFloat(); r.nextFloat() }; continue }
            val edge = left + lw * (shown / line.length)
            c.save()
            c.clipRect(left - s, base - s * 1.5f, edge, base + s * 0.6f)
            halo.alpha = (30 * a).toInt()
            c.drawText(line, left, base, halo) // overspray
            fill.alpha = (215 * a).toInt()
            c.drawText(line, left, base, fill)
            c.restore()
            // drips run down from some letters once they're sprayed
            var x = left
            for ((ci, ch) in line.withIndex()) {
                val cw = fill.measureText(ch.toString())
                val roll = r.nextFloat(); val len = r.nextFloat()
                val sprayedAt = (done - line.length + ci + 1) / chars * t.duration
                if (ch != ' ' && roll < 0.25f && age > sprayedAt) {
                    val grow = ((age - sprayedAt) / 4_000f).coerceIn(0f, 1f)
                    drawDrip(c, x + cw * (0.3f + 1.6f * roll), base - s * 0.08f, s * (0.12f + len * 0.55f) * grow, s * 0.04f, a)
                }
                x += cw
            }
            if (shown < line.length) sprayDust(c, edge, base - s * 0.35f, s, a)
        }
    }

    private fun drawDoodle(c: Canvas, t: Tag, d: Doodles.Doodle, cx: Float, cy: Float, w: Int, h: Int, p: Float, age: Long, a: Float) {
        val s = doodleSize(w, h)
        val ox = cx - s / 2; val oy = cy - s / 2
        val total = d.strokes.sumOf { strokeLen(it).toDouble() }.toFloat()
        var left = p * total
        val sw = s * 0.05f
        fill.style = Paint.Style.STROKE; fill.strokeWidth = sw; fill.alpha = (215 * a).toInt()
        halo.style = Paint.Style.STROKE; halo.strokeWidth = sw * 1.8f; halo.alpha = (30 * a).toInt()
        halo.maskFilter = BlurMaskFilter(sw * 1.4f, BlurMaskFilter.Blur.NORMAL)
        val r = Random(t.seed)
        var travelled = 0f
        for (st in d.strokes) {
            if (left <= 0f) break
            val len = strokeLen(st)
            path.reset()
            path.moveTo(ox + st[0] * s, oy + st[1] * s)
            var rem = left
            var tipX = ox + st[0] * s; var tipY = oy + st[1] * s
            var i = 2
            while (i < st.size) {
                val x0 = st[i - 2]; val y0 = st[i - 1]; val x1 = st[i]; val y1 = st[i + 1]
                val seg = hypot(x1 - x0, y1 - y0)
                val k = if (seg <= 0f) 1f else min(1f, rem / seg)
                tipX = ox + (x0 + (x1 - x0) * k) * s; tipY = oy + (y0 + (y1 - y0) * k) * s
                path.lineTo(tipX, tipY)
                rem -= seg
                if (rem <= 0f) break
                i += 2
            }
            c.drawPath(path, halo)
            c.drawPath(path, fill)
            // a drip from the lowest point of some strokes, once that stroke is sprayed
            val roll = r.nextFloat(); val dl = r.nextFloat()
            if (roll < 0.45f && left >= len) {
                var bi = 0
                for (j in 0 until st.size / 2) if (st[j * 2 + 1] > st[bi * 2 + 1]) bi = j
                val doneAt = (travelled + len) / total * t.duration
                val grow = ((age - doneAt) / 4_000f).coerceIn(0f, 1f)
                drawDrip(c, ox + st[bi * 2] * s, oy + st[bi * 2 + 1] * s, s * (0.06f + dl * 0.2f) * grow, sw * 0.7f, a)
            }
            if (left < len) sprayDust(c, tipX, tipY, s * 0.4f, a)
            left -= len
            travelled += len
        }
    }

    private fun strokeLen(st: FloatArray): Float {
        var l = 0f
        var i = 2
        while (i < st.size) { l += hypot(st[i] - st[i - 2], st[i + 1] - st[i - 1]); i += 2 }
        return l
    }

    private fun drawDrip(c: Canvas, x: Float, y: Float, len: Float, width: Float, a: Float) {
        if (len <= 0.5f) return
        drip.alpha = (185 * a).toInt()
        drip.strokeWidth = width
        c.drawLine(x, y, x, y + len, drip)
        c.drawCircle(x, y + len, width * 0.85f, drip)
    }

    private fun sprayDust(c: Canvas, x: Float, y: Float, s: Float, a: Float) {
        for (i in 0 until 14) {
            dust.alpha = (30 + Random.nextInt(110)).times(a).toInt()
            c.drawCircle(x + (Random.nextFloat() - 0.4f) * s * 0.5f, y + (Random.nextFloat() - 0.5f) * s * 0.8f,
                s * (0.008f + Random.nextFloat() * 0.018f), dust)
        }
    }

    companion object {
        /** Marks a tag that is a drawing: DOODLE + doodle name. */
        const val DOODLE = "\u0001"

        /** How long he takes to spray it (ms). Pure Kotlin, so the brain can time his spraying. */
        fun durationFor(text: String): Long {
            if (text.startsWith(DOODLE)) {
                val d = Doodles.byName(text.drop(1)) ?: return 4_000L
                var l = 0f
                for (st in d.strokes) { var i = 2; while (i < st.size) { l += hypot(st[i] - st[i - 2], st[i + 1] - st[i - 1]); i += 2 } }
                return (1_500L + (l * 900f).toLong()).coerceIn(4_000L, 11_000L)
            }
            val chars = wrap(text).sumOf { it.length }
            return (1_600L + chars * 230L).coerceIn(2_500L, 14_000L)
        }

        /** Up to 3 lines of about 14 characters, broken at spaces where possible. */
        fun wrap(text: String): List<String> {
            val words = text.trim().replace(Regex("\\s+"), " ").split(' ')
            val lines = ArrayList<String>()
            var cur = ""
            for (word in words) {
                var wd = word
                while (wd.length > 16) { if (cur.isNotEmpty()) { lines.add(cur); cur = "" }; lines.add(wd.take(16)); wd = wd.drop(16) }
                cur = if (cur.isEmpty()) wd else if (cur.length + 1 + wd.length <= 14) "$cur $wd" else { lines.add(cur); wd }
            }
            if (cur.isNotEmpty()) lines.add(cur)
            if (lines.size > 3) { val keep = lines.take(3).toMutableList(); keep[2] = keep[2].take(13) + "…"; return keep }
            return lines.ifEmpty { listOf("?") }
        }
    }
}
