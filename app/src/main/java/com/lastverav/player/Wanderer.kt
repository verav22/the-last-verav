package com.lastverav.player

import kotlin.random.Random

/**
 * Where he is on a full screen, as fractions of width/height. A soft spring toward slowly
 * changing targets: he drifts, hangs around, sometimes leaves the screen entirely and comes back.
 */
class Wanderer(private val rnd: Random = Random.Default) {
    var x = 0.5f; private set
    var y = 0.45f; private set
    private var vx = 0f
    private var vy = 0f
    private var tx = 0.5f
    private var ty = 0.45f
    private var nextMoveAt = 0L
    private var awayUntil = 0L
    var lazy = false // asleep / staring: barely moves

    fun update(dtSec: Float, now: Long) {
        if (awayUntil in 1..now) {
            awayUntil = 0L
            x = if (x < 0.5f) -0.6f else 1.6f // re-enter from where he left
            pickTarget(now)
        }
        if (awayUntil == 0L && now >= nextMoveAt) pickTarget(now)
        val k = if (lazy) 0.15f else 0.55f
        val c = if (lazy) 1.2f else 1.9f
        vx += ((tx - x) * k - vx * c) * dtSec
        vy += ((ty - y) * k - vy * c) * dtSec
        x += vx * dtSec
        y += vy * dtSec
    }

    private fun pickTarget(now: Long) {
        tx = 0.25f + rnd.nextFloat() * 0.5f
        ty = if (lazy) 0.55f + rnd.nextFloat() * 0.1f else 0.3f + rnd.nextFloat() * 0.35f
        nextMoveAt = now + rnd.nextLong(9_000, 26_000)
    }

    /** Float off one side of the screen; returns some time later. */
    fun floatAway(now: Long) {
        tx = if (rnd.nextBoolean()) -0.7f else 1.7f
        ty = y + (rnd.nextFloat() - 0.6f) * 0.2f
        awayUntil = now + rnd.nextLong(7_000, 20_000)
    }
}
