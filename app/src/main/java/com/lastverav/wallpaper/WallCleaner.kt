package com.lastverav.wallpaper

import com.lastverav.player.LivePlayer
import com.lastverav.player.Wanderer

/**
 * You told him to clean the graffiti off: he gets his sponge, floats to the nearest piece,
 * scrubs it off, then the next, until the wall is clean. Used by the wallpaper and the app.
 */
class WallCleaner(private val graffiti: GraffitiLayer, private val wanderer: Wanderer, private val player: LivePlayer) {
    private var busyUntil = 0L
    private var first = true

    /** [now] uptime ms, [wall] wall-clock ms, [sprite] his size in px on this screen. */
    fun update(now: Long, wall: Long, w: Int, h: Int, sprite: Float) {
        if (!graffiti.cleaning) { first = true; busyUntil = 0L; return }
        graffiti.hurryCleaning(wall)
        if (now < busyUntil) return
        val t = graffiti.nextDirty(wanderer.x, wanderer.y) ?: return
        val last = graffiti.dirtyLeft() == 1
        // the sponge is out on his left: stand to the right of the piece's middle
        val standX = t.worldX + sprite / w * 0.28f
        val standY = t.y - sprite / h * 0.04f
        val travel = Wanderer.travelMs(wanderer.x, wanderer.y, standX, standY)
        graffiti.scrub(t, wall + travel + 400L)
        wanderer.visit(standX, standY, travel + GraffitiLayer.SCRUB_MS + 3_000L, now)
        player.cleanUp(now, travel, GraffitiLayer.SCRUB_MS, first, last)
        busyUntil = now + travel + 400L + GraffitiLayer.SCRUB_MS + 300L
        first = false
    }
}
