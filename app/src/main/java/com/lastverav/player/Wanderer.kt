package com.lastverav.player

import kotlin.math.abs
import kotlin.math.sign
import kotlin.random.Random

/**
 * Where he is. Units: 1.0 = one screen. Horizontally he lives in a world [world] screens wide,
 * one per home-screen page, so on the live wallpaper he can be on another page entirely and you
 * have to swipe to find him. Vertically 0..1 is the screen height.
 *
 * He floats slowly toward targets that change every so often, sometimes on another page,
 * sometimes back on the page you're looking at. Now and then he leaves the screen and returns.
 */
class Wanderer(private val rnd: Random = Random.Default) {
    var x = 0.5f; private set
    var y = 0.45f; private set

    /** How many screens wide his world is (home-screen pages). 1 in the companion app. */
    var world = 1f
        set(v) { field = v.coerceAtLeast(1f); x = x.coerceIn(-1f, field + 1f) }

    /** World x of the left edge of what is on screen right now. */
    var viewLeft = 0f

    /** Something interesting in the world (the window). He drifts over to it often. */
    var attractX: Float? = null
    var attractY = 0.3f

    /** The fireplace, if there is one: he goes and warms up beside it. */
    var fireX: Float? = null
    var fireY = 0.7f

    /** Asleep / staring / doing nothing: he barely moves. */
    var lazy = false

    private var vx = 0f
    private var vy = 0f
    private var tx = 0.5f
    private var ty = 0.45f
    private var nextMoveAt = 0L
    private var awayUntil = 0L
    private var awaySide = 1f

    /** His x on the current screen, as a fraction of its width (may be outside 0..1). */
    val screenX: Float get() = x - viewLeft

    fun update(dtSec: Float, now: Long) {
        if (awayUntil in 1..now) {
            awayUntil = 0L
            x = if (awaySide < 0f) viewLeft - 0.6f else viewLeft + 1.6f // he comes back the way he left
            pickTarget(now, nearYou = true)
        }
        if (awayUntil == 0L && now >= nextMoveAt) pickTarget(now)

        val k = if (lazy) 0.15f else 0.5f
        val c = if (lazy) 1.2f else 1.8f
        vx += ((tx - x) * k - vx * c) * dtSec
        vy += ((ty - y) * k - vy * c) * dtSec
        // Floating, not flying: cap the speed so a trip across pages takes a while.
        val maxV = if (lazy) 0.05f else 0.16f
        if (abs(vx) > maxV) vx = maxV * sign(vx)
        if (abs(vy) > maxV) vy = maxV * sign(vy)
        x += vx * dtSec
        y += vy * dtSec
    }

    private fun pickTarget(now: Long, nearYou: Boolean = world <= 1f || rnd.nextFloat() < 0.4f) {
        val m = 0.15f
        val a = attractX
        if (a != null && rnd.nextFloat() < 0.55f) {
            // hang around beside the window, a little below it, so he looks up and out
            tx = a + if (rnd.nextBoolean()) 0.3f else -0.3f
            ty = (attractY + 0.25f).coerceIn(0.3f, 0.8f)
            nextMoveAt = now + rnd.nextLong(15_000, 35_000)
            return
        }
        val f = fireX
        if (f != null && rnd.nextFloat() < 0.3f) {
            tx = f + if (rnd.nextBoolean()) 0.3f else -0.3f
            ty = (fireY - 0.04f).coerceIn(0.3f, 0.8f)
            nextMoveAt = now + rnd.nextLong(20_000, 45_000)
            return
        }
        tx = if (nearYou) viewLeft + m + rnd.nextFloat() * (1f - 2 * m)
        else m + rnd.nextFloat() * (world - 2 * m)
        ty = if (lazy) 0.6f + rnd.nextFloat() * 0.15f else 0.18f + rnd.nextFloat() * 0.62f
        nextMoveAt = now + if (lazy) rnd.nextLong(15_000, 30_000) else rnd.nextLong(6_000, 16_000)
    }

    /** Float off the side of the current screen; returns some time later. */
    fun floatAway(now: Long) {
        awaySide = if (rnd.nextBoolean()) -1f else 1f
        tx = if (awaySide < 0f) viewLeft - 0.8f else viewLeft + 1.8f
        ty = (y + (rnd.nextFloat() - 0.6f) * 0.2f).coerceIn(0.15f, 0.85f)
        awayUntil = now + rnd.nextLong(8_000, 20_000)
    }
}
