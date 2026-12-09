package com.lastverav.wallpaper

import android.content.res.Resources
import android.graphics.LinearGradient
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
 * Spray paint on the walls of his room, done like a pro: whatever you texted him as a piece
 * (bouncy throw-up letters, background cloud, 3D block, black outline, fading fill, shine,
 * sparkles, an arrow, his signature, drips), or a drawing when you ask for one ("draw a cross"). He picks the spot himself,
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
    // Cleaning: every piece sprayed before [cleanAt] gets scrubbed off, one at a time, by him with a sponge.
    private var localCleanAt = 0L
    private val cleanAt: Long get() = state?.graffitiCleanAt ?: localCleanAt
    private val scrubAt = HashMap<Long, Long>() // tag id -> when he starts scrubbing it (wall clock)
    private val foam = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Knewave for the pieces (bouncy, brushy throw-up letters), Sedgwick Ave Display for his signature. */
    private val pieceFont: Typeface = runCatching { res.getFont(R.font.piece) }.getOrDefault(Typeface.DEFAULT_BOLD)
    private val tagFont: Typeface = runCatching { res.getFont(R.font.tag) }.getOrDefault(Typeface.DEFAULT)

    private val cloud = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = pieceFont; style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
        color = Color.rgb(56, 54, 49)
    }
    private val block = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = pieceFont; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = pieceFont; style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
        color = Color.rgb(13, 12, 11)
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = pieceFont; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    private val shine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = pieceFont; color = Color.WHITE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
    }
    private val sig = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tagFont; color = Color.rgb(224, 220, 212) }
    private val drip = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(222, 217, 207); strokeCap = Paint.Cap.ROUND }
    private val dust = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(230, 226, 218) }
    private val star = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val path = Path()
    private var gradSize = -1f

    /** Light at the top, greyer at the bottom, like a real fill fade. In each letter's own coordinates. */
    private fun fillShader(s: Float) {
        if (s == gradSize) return
        gradSize = s
        fill.shader = LinearGradient(0f, -s * 0.75f, 0f, s * 0.1f,
            intArrayOf(Color.rgb(244, 240, 232), Color.rgb(223, 218, 208), Color.rgb(168, 163, 153)), floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP)
    }

    private class Glyph(val ch: String, val x: Float, val dy: Float, val rot: Float, val sc: Float, val adv: Float)

    /** Bouncy letters: each one hops, tilts and grows a little, overlapping its neighbour. */
    private fun layout(line: String, s: Float, seed: Int): Pair<List<Glyph>, Float> {
        fill.textSize = s
        val r = Random(seed)
        var x = 0f
        val out = ArrayList<Glyph>(line.length)
        for (c in line) {
            val ch = c.toString()
            val adv = fill.measureText(ch)
            val sc = 0.9f + r.nextFloat() * 0.22f
            out.add(Glyph(ch, x, (r.nextFloat() - 0.5f) * s * 0.22f, (r.nextFloat() - 0.5f) * 16f, sc, adv))
            x += adv * 0.9f * sc
        }
        return out to x
    }

    // ------------------------------------------------------------------ storage
    fun sync() {
        val s = state ?: return
        val saved = s.graffiti
        if (saved == lastSaved) return
        lastSaved = saved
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
        if (tags.any { it.id == id }) return null
        val t = Tag(id, text.trim().take(80), worldX, y, -7f + rnd.nextFloat() * 14f, System.currentTimeMillis() + startDelayMs, rnd.nextInt())
        tags.add(t)
        while (tags.size > 30) tags.removeAt(0) // the oldest gets painted over
        save()
        return t
    }

    /** The app's own wall (no prefs): start the clean-up. The wallpaper's is started via VeravState.graffitiCleanAt. */
    fun clear() { localCleanAt = System.currentTimeMillis() }

    private fun dirty(t: Tag) = t.born < cleanAt

    /** True while there's still graffiti he's been told to clean. */
    val cleaning: Boolean get() { sync(); return tags.any { dirty(it) } }

    /** The nearest piece still waiting to be scrubbed. */
    fun nextDirty(x: Float, y: Float): Tag? =
        tags.filter { dirty(it) && it.id !in scrubAt }.minByOrNull { hypot(it.worldX - x, it.y - y) }

    fun dirtyLeft(): Int = tags.count { dirty(it) && it.id !in scrubAt }

    /** He'll be scrubbing this one from [startWall] for SCRUB_MS. */
    fun scrub(t: Tag, startWall: Long) { scrubAt[t.id] = startWall }

    /** Something went wrong (he got stuck, the screen was off for ages): finish the job quickly. */
    fun hurryCleaning(wall: Long) {
        if (cleanAt == 0L || wall - cleanAt < 4 * 60_000L) return
        for (t in tags) if (dirty(t) && t.id !in scrubAt) scrubAt[t.id] = wall
    }

    /** True while he's still spraying something. */
    fun spraying(wall: Long = System.currentTimeMillis()) = tags.any { wall - it.born in -3_000L until it.duration }

    // ------------------------------------------------------------------ where
    /** Half width and half height of a piece on this screen, as fractions of screen width / height. */
    fun extent(t: Tag, w: Int, h: Int): Pair<Float, Float> {
        if (t.doodle != null) { val s = doodleSize(w, h); return s * 0.6f / w to s * 0.6f / h }
        val s = textSize(t, w, h)
        val widest = t.lines.withIndex().maxOf { (i, l) -> layout(l, s, t.seed + i * 31).second } + s * 0.8f
        return widest / 2f / w to (s * 1.2f * t.lines.size + s * 0.5f) / 2f / h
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
        var s = min(w, h) * 0.12f
        val widest = t.lines.withIndex().maxOf { (i, l) -> layout(l, s, t.seed + i * 31).second } + s * 0.8f
        if (widest > w * 0.8f) s *= w * 0.8f / widest
        return s
    }

    fun draw(c: Canvas, w: Int, h: Int, viewLeft: Float, wall: Long) {
        // pieces he has finished scrubbing are gone for good
        val done = tags.filter { t -> scrubAt[t.id]?.let { wall - it >= SCRUB_MS } == true }
        if (done.isNotEmpty()) { tags.removeAll(done.toSet()); done.forEach { scrubAt.remove(it.id) }; save() }
        for (t in tags) {
            val sAt = scrubAt[t.id]
            val wash = if (sAt == null || wall < sAt) 1f else 1f - (wall - sAt).toFloat() / SCRUB_MS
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
            else drawPiece(c, t, cx, cy, w, h, p, age, wash)
            c.restore()
            if (wash < 1f) drawFoam(c, t, cx, cy, w, h, wall - sAt!!)
        }
    }

    /** One pass over every letter of a line: translate, tilt and scale it, then draw. */
    private inline fun letters(c: Canvas, gl: List<Glyph>, left: Float, base: Float, dx: Float, dy: Float, draw: (String) -> Unit) {
        for (g in gl) {
            if (g.ch == " ") continue
            c.save()
            c.translate(left + g.x + dx, base + g.dy + dy)
            c.rotate(g.rot)
            c.scale(g.sc, g.sc)
            draw(g.ch)
            c.restore()
        }
    }

    /** A proper piece: background cloud, 3D block, black outline, fading fill, shine, sparkles, arrow, signature, drips. */
    private fun drawPiece(c: Canvas, t: Tag, cx: Float, cy: Float, w: Int, h: Int, p: Float, age: Long, a: Float) {
        val s = textSize(t, w, h)
        val chars = t.lines.sumOf { it.length }.coerceAtLeast(1)
        val progress = p * chars
        val lineH = s * 1.2f
        val totalH = lineH * t.lines.size
        for (pt in listOf(cloud, block, outline, fill, shine)) pt.textSize = s
        cloud.strokeWidth = s * 0.34f; outline.strokeWidth = s * 0.075f
        fillShader(s)
        var done = 0f
        val r = Random(t.seed)
        var lastEnd = 0f; var lastBase = 0f; var lastDy = 0f
        val layouts = t.lines.mapIndexed { i, l -> layout(l, s, t.seed + i * 31) }
        for ((li, line) in t.lines.withIndex()) {
            val (gl, lw) = layouts[li]
            val left = cx - lw / 2 - s * 0.3f
            val base = cy - totalH / 2 + lineH * (li + 0.78f)
            val shown = (progress - done).coerceIn(0f, line.length.toFloat())
            done += line.length
            if (li == t.lines.lastIndex) { lastEnd = left + lw; lastBase = base; lastDy = gl.lastOrNull()?.dy ?: 0f }
            if (shown <= 0f) { repeat(line.length) { r.nextFloat(); r.nextFloat() }; continue }
            val edge = left + lw * (shown / line.length) + s * 0.25f
            c.save()
            c.clipRect(left - s, base - s * 1.6f, if (shown >= line.length) left + lw + s * 2f else edge, base + s * 0.8f)
            cloud.alpha = (255 * a).toInt()
            letters(c, gl, left, base, 0f, 0f) { c.drawText(it, 0f, 0f, cloud) }
            for (k in 9 downTo 1) {
                block.color = Color.rgb(84 + k * 3, 81 + k * 3, 76 + k * 3); block.alpha = (255 * a).toInt()
                letters(c, gl, left, base, k * s * 0.013f, k * s * 0.013f) { c.drawText(it, 0f, 0f, block) }
            }
            outline.alpha = (255 * a).toInt()
            letters(c, gl, left, base, 0f, 0f) { c.drawText(it, 0f, 0f, outline) }
            fill.alpha = (255 * a).toInt()
            letters(c, gl, left, base, 0f, 0f) { c.drawText(it, 0f, 0f, fill) }
            shine.alpha = (80 * a).toInt()
            letters(c, gl, left, base, 0f, 0f) { ch ->
                c.save(); c.clipRect(-s, -s * 1.2f, s * 3f, -s * 0.5f); c.drawText(ch, 0f, 0f, shine); c.restore()
            }
            c.restore()
            // drips run down from some letters once they're sprayed
            for ((ci, g) in gl.withIndex()) {
                val roll = r.nextFloat(); val len = r.nextFloat()
                val sprayedAt = (done - line.length + ci + 1) / chars * t.duration
                if (g.ch != " " && roll < 0.22f && age > sprayedAt) {
                    val grow = ((age - sprayedAt) / 4_000f).coerceIn(0f, 1f)
                    drawDrip(c, left + g.x + g.adv * g.sc * (0.25f + 2f * roll), base + g.dy + s * 0.02f, s * (0.12f + len * 0.5f) * grow, s * 0.045f, a)
                }
            }
            if (shown < line.length) sprayDust(c, edge, base - s * 0.35f, s, a)
        }
        // finishing touches once the letters are done: sparkles, an arrow, and he signs it
        val after = age - t.duration
        if (after > 0) {
            val k = (after / 900f).coerceIn(0f, 1f) * a
            val gl0 = layouts[0].first
            val left0 = cx - layouts[0].second / 2 - s * 0.3f
            val base0 = cy - totalH / 2 + lineH * 0.78f
            for (j in 0 until 2) {
                val g = gl0.getOrNull(1 + j * 3) ?: break
                sparkle(c, left0 + g.x + g.adv * 0.4f, base0 + g.dy - s * 0.62f, s * 0.13f, k)
            }
            arrow(c, lastEnd + s * 0.05f, lastBase + lastDy - s * 0.55f, s, k)
            sig.textSize = s * 0.3f; sig.alpha = (235 * k).toInt()
            c.drawText("verav", lastEnd - s * 1.4f, lastBase + s * 0.55f, sig)
        }
    }

    /** Soap foam spreading over the piece while he scrubs it, then popping and running down. */
    private fun drawFoam(c: Canvas, t: Tag, cx: Float, cy: Float, w: Int, h: Int, sinceMs: Long) {
        val (hw, hh) = extent(t, w, h)
        val rw = hw * w; val rh = hh * h
        val k = sinceMs.toFloat() / SCRUB_MS
        val cover = (k * 2.2f).coerceAtMost(1f)          // foam spreads across it
        val life = if (k < 0.75f) 1f else (1f - k) / 0.25f // then pops away
        val r = Random(t.seed + 99)
        val n = 70
        for (i in 0 until n) {
            val fx = (r.nextFloat() * 2f - 1f); val fy = (r.nextFloat() * 2f - 1f)
            val order = r.nextFloat()
            if (order > cover) continue
            val br = min(w, h) * (0.006f + r.nextFloat() * 0.018f)
            val run = if (k > 0.5f) (k - 0.5f) * rh * 0.8f * r.nextFloat() else 0f // soapy water running down
            val x = cx + fx * rw * 0.9f
            val y = cy + fy * rh * 0.8f + run
            foam.style = Paint.Style.FILL; foam.color = Color.argb((60 * life).toInt(), 236, 236, 232)
            c.drawCircle(x, y, br, foam)
            foam.style = Paint.Style.STROKE; foam.strokeWidth = maxOf(1f, br * 0.18f); foam.color = Color.argb((190 * life).toInt(), 248, 248, 244)
            c.drawCircle(x, y, br, foam)
            foam.style = Paint.Style.FILL; foam.color = Color.argb((210 * life).toInt(), 255, 255, 255)
            c.drawCircle(x - br * 0.35f, y - br * 0.35f, br * 0.22f, foam)
        }
    }

    private fun sparkle(c: Canvas, x: Float, y: Float, r: Float, a: Float) {
        star.alpha = (255 * a).toInt()
        path.reset()
        path.moveTo(x, y - r); path.lineTo(x + r * 0.2f, y - r * 0.2f); path.lineTo(x + r, y); path.lineTo(x + r * 0.2f, y + r * 0.2f)
        path.lineTo(x, y + r); path.lineTo(x - r * 0.2f, y + r * 0.2f); path.lineTo(x - r, y); path.lineTo(x - r * 0.2f, y - r * 0.2f); path.close()
        c.drawPath(path, star)
    }

    private fun arrow(c: Canvas, x: Float, y: Float, s: Float, a: Float) {
        path.reset()
        path.moveTo(x, y); path.quadTo(x + s * 0.4f, y - s * 0.35f, x + s * 0.6f, y - s * 0.05f)
        outline.alpha = (255 * a).toInt(); outline.strokeWidth = s * 0.16f
        c.drawPath(path, outline)
        drip.alpha = (255 * a).toInt(); drip.style = Paint.Style.STROKE; drip.strokeWidth = s * 0.08f
        c.drawPath(path, drip)
        drip.style = Paint.Style.FILL
        path.reset()
        path.moveTo(x + s * 0.76f, y + s * 0.06f); path.lineTo(x + s * 0.44f, y + s * 0.05f); path.lineTo(x + s * 0.66f, y - s * 0.22f); path.close()
        c.drawPath(path, outline)
        c.drawPath(path, drip)
        outline.strokeWidth = s * 0.075f
    }

    /** Drawings get the same treatment: cloud, 3D, outline, light fill and a shine line. */
    private fun drawDoodle(c: Canvas, t: Tag, d: Doodles.Doodle, cx: Float, cy: Float, w: Int, h: Int, p: Float, age: Long, a: Float) {
        val s = doodleSize(w, h)
        val ox = cx - s / 2; val oy = cy - s / 2
        val total = d.strokes.sumOf { strokeLen(it).toDouble() }.toFloat()
        var left = p * total
        val sw = s * 0.06f
        // the part of each stroke sprayed so far
        val paths = ArrayList<Path>()
        var tipX = 0f; var tipY = 0f; var spraying = false
        for (st in d.strokes) {
            if (left <= 0f) break
            val len = strokeLen(st)
            val pa = Path()
            pa.moveTo(ox + st[0] * s, oy + st[1] * s)
            var rem = left
            var i = 2
            while (i < st.size) {
                val x0 = st[i - 2]; val y0 = st[i - 1]; val x1 = st[i]; val y1 = st[i + 1]
                val seg = hypot(x1 - x0, y1 - y0)
                val k = if (seg <= 0f) 1f else min(1f, rem / seg)
                tipX = ox + (x0 + (x1 - x0) * k) * s; tipY = oy + (y0 + (y1 - y0) * k) * s
                pa.lineTo(tipX, tipY)
                rem -= seg
                if (rem <= 0f) break
                i += 2
            }
            paths.add(pa)
            spraying = left < len
            left -= len
        }
        fun pass(paint: Paint, width: Float, dx: Float = 0f, dy: Float = 0f) {
            paint.style = Paint.Style.STROKE; paint.strokeWidth = width
            c.save(); c.translate(dx, dy)
            for (pa in paths) c.drawPath(pa, paint)
            c.restore()
        }
        cloud.alpha = (255 * a).toInt(); pass(cloud, sw * 3.6f)
        for (k in 7 downTo 1) {
            block.color = Color.rgb(84 + k * 3, 81 + k * 3, 76 + k * 3); block.alpha = (255 * a).toInt()
            pass(block, sw * 1.6f, k * sw * 0.16f, k * sw * 0.16f)
        }
        outline.alpha = (255 * a).toInt(); pass(outline, sw * 1.7f)
        drip.alpha = (255 * a).toInt(); pass(drip, sw)
        shine.alpha = (110 * a).toInt(); pass(shine, sw * 0.28f, -sw * 0.18f, -sw * 0.18f)
        outline.strokeWidth = s * 0.075f; drip.style = Paint.Style.FILL; shine.style = Paint.Style.FILL; block.style = Paint.Style.FILL
        cloud.style = Paint.Style.STROKE; outline.style = Paint.Style.STROKE
        // drips from the lowest point of some strokes, once that stroke is done
        val r = Random(t.seed)
        var travelled = 0f
        for ((si, st) in d.strokes.withIndex()) {
            val len = strokeLen(st)
            val roll = r.nextFloat(); val dl = r.nextFloat()
            if (si < paths.size - (if (spraying) 1 else 0) && roll < 0.45f) {
                var bi = 0
                for (j in 0 until st.size / 2) if (st[j * 2 + 1] > st[bi * 2 + 1]) bi = j
                val doneAt = (travelled + len) / total * t.duration
                val grow = ((age - doneAt) / 4_000f).coerceIn(0f, 1f)
                drawDrip(c, ox + st[bi * 2] * s, oy + st[bi * 2 + 1] * s + sw * 0.4f, s * (0.06f + dl * 0.2f) * grow, sw * 0.6f, a)
            }
            travelled += len
        }
        if (spraying) sprayDust(c, tipX, tipY, s * 0.4f, a)
        else if (age > t.duration) {
            val k = ((age - t.duration) / 900f).coerceIn(0f, 1f) * a
            sparkle(c, ox + s * 0.15f, oy + s * 0.1f, s * 0.06f, k)
            sig.textSize = s * 0.13f; sig.alpha = (235 * k).toInt()
            c.drawText("verav", ox + s * 0.62f, oy + s * 1.08f, sig)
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
        drip.alpha = (240 * a).toInt()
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
        /** How long he scrubs one piece. */
        const val SCRUB_MS = 4_000L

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
                cur = if (cur.isEmpty()) wd else if (cur.length + 1 + wd.length <= 12) "$cur $wd" else { lines.add(cur); wd }
            }
            if (cur.isNotEmpty()) lines.add(cur)
            if (lines.size > 3) { val keep = lines.take(3).toMutableList(); keep[2] = keep[2].take(13) + "…"; return keep }
            return lines.ifEmpty { listOf("?") }
        }
    }
}
