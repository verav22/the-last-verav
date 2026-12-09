package com.lastverav.wallpaper

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.Base64
import com.lastverav.life.VeravState
import kotlin.math.min
import kotlin.random.Random

/**
 * White spray-paint graffiti on the wall of his room: whatever you texted him, sprayed letter by
 * letter while he holds the can, with a soft overspray halo and drips that run down afterwards.
 * Tags stay until you have him clean the wall. Saved in prefs (when [state] is given) so the home and lock screen share them.
 */
class GraffitiLayer(private val state: VeravState?) {

    class Tag(val id: Long, val text: String, val worldX: Float, val y: Float, val angle: Float, val born: Long, val seed: Int) {
        val lines: List<String> = wrap(text)
        val chars = lines.sumOf { it.length }.coerceAtLeast(1)
        /** How long he takes to spray it (wall-clock ms). */
        val duration: Long = (1_600L + chars * 230L).coerceIn(2_500L, 14_000L)
    }

    private val tags = ArrayList<Tag>()
    private var lastSaved: String? = null
    private var washAt = 0L // he's scrubbing the wall: everything fades out

    private val font: Typeface = Typeface.create(Typeface.create("casual", Typeface.BOLD), 700, false)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = font; color = Color.rgb(238, 235, 228) }
    private val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = font; color = Color.rgb(230, 228, 222); style = Paint.Style.FILL_AND_STROKE
    }
    private val drip = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(238, 235, 228); strokeCap = Paint.Cap.ROUND }
    private val dust = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(240, 238, 232) }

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
        val s = state ?: return
        val str = tags.joinToString(";") {
            val b = Base64.encodeToString(it.text.toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP)
            "${it.id},$b,${it.worldX},${it.y},${it.angle},${it.born},${it.seed}"
        }
        lastSaved = str
        s.graffiti = str
    }

    /** He sprays [text] at this spot. Returns the tag, or null if it's already on the wall (the other screen did it). */
    fun add(id: Long, text: String, worldX: Float, y: Float, startDelayMs: Long = 2_000L, rnd: Random = Random): Tag? {
        sync()
        if (washAt != 0L) { tags.clear(); washAt = 0L }
        if (tags.any { it.id == id }) return null
        tags.removeAll { kotlin.math.abs(it.worldX - worldX) < 0.6f && kotlin.math.abs(it.y - y) < 0.2f } // paints over the old one
        val t = Tag(id, text.trim().take(80), worldX, y, -6f + rnd.nextFloat() * 12f, System.currentTimeMillis() + startDelayMs, rnd.nextInt())
        tags.add(t)
        while (tags.size > 24) tags.removeAt(0)
        save()
        return t
    }

    fun clear() { washAt = System.currentTimeMillis(); save0() }
    private fun save0() { val s = state; lastSaved = ""; s?.graffiti = "" }

    /** True while he's still spraying something. */
    fun spraying(wall: Long = System.currentTimeMillis()) = tags.any { wall - it.born in 0 until it.duration }

    /** Half the width of a tag, in screen widths, for placing him at its end. */
    fun halfWidth(t: Tag, w: Int, h: Int): Float {
        size(t, w, h)
        val longest = t.lines.maxOf { fill.measureText(it) }
        return longest / 2f / w
    }

    // ------------------------------------------------------------------ drawing
    private fun size(t: Tag, w: Int, h: Int): Float {
        var s = min(w, h) * 0.085f
        fill.textSize = s
        val longest = t.lines.maxOf { fill.measureText(it) }
        if (longest > w * 0.8f) s *= w * 0.8f / longest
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
            val fade = wash // stays until you have him clean the wall
            val s = size(t, w, h)
            val lineH = s * 1.05f
            val totalH = lineH * t.lines.size
            val cy = t.y * h
            val progress = (age.toFloat() / t.duration).coerceIn(0f, 1f) * t.chars

            c.save()
            c.rotate(t.angle, cx, cy)
            halo.maskFilter = BlurMaskFilter(s * 0.22f, BlurMaskFilter.Blur.NORMAL)
            halo.strokeWidth = s * 0.08f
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
                c.clipRect(left - s, base - s * 1.3f, edge, base + s * 0.5f)
                halo.alpha = (55 * fade).toInt()
                c.drawText(line, left, base, halo) // overspray
                fill.alpha = (235 * fade).toInt()
                c.drawText(line, left, base, fill)
                fill.alpha = (70 * fade).toInt() // a slightly shaky second pass, like a real can
                c.drawText(line, left + s * 0.02f, base - s * 0.015f, fill)
                c.restore()
                // drips run down from some letters once they're sprayed
                var x = left
                for ((ci, ch) in line.withIndex()) {
                    val cw = fill.measureText(ch.toString())
                    val roll = r.nextFloat(); val len = r.nextFloat()
                    val sprayedAt = (done - line.length + ci + 1) / t.chars * t.duration
                    if (ch != ' ' && roll < 0.28f && age > sprayedAt) {
                        val grow = ((age - sprayedAt) / 4_000f).coerceIn(0f, 1f)
                        val dl = s * (0.15f + len * 0.6f) * grow
                        val dx = x + cw * (0.3f + 0.4f * roll / 0.28f)
                        drip.alpha = (200 * fade).toInt()
                        drip.strokeWidth = s * 0.045f
                        c.drawLine(dx, base - s * 0.05f, dx, base + dl, drip)
                        c.drawCircle(dx, base + dl, s * 0.035f, drip)
                    }
                    x += cw
                }
                // a puff of paint dust where the can is right now
                if (shown < line.length) {
                    for (i in 0 until 14) {
                        dust.alpha = (40 + Random.nextInt(120)).times(fade).toInt()
                        c.drawCircle(edge + (Random.nextFloat() - 0.3f) * s * 0.5f, base - s * 0.35f + (Random.nextFloat() - 0.5f) * s,
                            s * (0.01f + Random.nextFloat() * 0.02f), dust)
                    }
                }
            }
            c.restore()
        }
    }

    companion object {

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
