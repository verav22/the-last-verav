package com.lastverav.player

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import com.lastverav.R
import com.lastverav.anim.ClipLibrary
import kotlin.math.sqrt

/**
 * Draws his headphones on top of whatever frame is showing. The art pipeline exports where his
 * body is in every frame (offset, tilt, squash), so the headphones sit on his head as he bobs,
 * tilts, rolls upside down or squishes. Putting them on or off is animated: they float down onto
 * his head, or lift off and fade.
 */
class Headphones(res: Resources) {
    private val bmp: Bitmap = BitmapFactory.decodeResource(res, R.drawable.verav_headphones, BitmapFactory.Options().apply { inScaled = false })
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val src = Rect(0, 0, bmp.width, bmp.height)
    private val dst = RectF()

    /** 0 = off, 1 = on his head. Moves toward [wanted] over about a second. */
    private var amount = -1f

    fun update(wanted: Boolean, dtSec: Float) {
        val target = if (wanted) 1f else 0f
        if (amount < 0f) { amount = target; return } // first frame: no animation
        amount = if (target > amount) minOf(target, amount + dtSec / 1.1f) else maxOf(target, amount - dtSec / 0.9f)
    }

    /** [left],[top],[size]: where the frame bitmap was drawn. */
    fun draw(c: Canvas, frameId: Int, left: Float, top: Float, size: Float) {
        if (amount <= 0f) return
        val xf = xforms[frameId] ?: return
        val x = xf[0]; val y = xf[1]; val tilt = xf[2]; val squash = xf[3]
        if (x > 10f) return // he's out of his frame (drifting off-screen)
        val r = size * 0.29f
        val ease = 1f - (1f - amount) * (1f - amount)
        c.save()
        c.translate(left + (0.5f + x * 0.29f) * size, top + (0.57f + y * 0.29f) * size)
        c.rotate(tilt)
        c.translate(0f, r * (1f - squash) * 0.9f)
        c.scale(1f / sqrt(squash), squash)
        c.translate(0f, -(1f - ease) * r * 1.6f) // floating down onto his head
        paint.alpha = (255 * minOf(1f, amount * 1.6f)).toInt()
        dst.set(-0.5f * size, -0.57f * size, 0.5f * size, 0.43f * size)
        c.drawBitmap(bmp, src, dst, paint)
        c.restore()
    }

    companion object {
        /** frame drawable id -> [x, y, tilt, squash] of his body in that frame */
        val xforms: Map<Int, FloatArray> by lazy {
            val m = HashMap<Int, FloatArray>()
            for (clip in ClipLibrary.all) {
                if (clip.xform.size < clip.frames.size * 4) continue
                clip.frames.forEachIndexed { i, id -> m[id] = clip.xform.copyOfRange(i * 4, i * 4 + 4) }
            }
            m
        }
    }
}
