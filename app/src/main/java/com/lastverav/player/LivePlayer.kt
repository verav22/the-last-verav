package com.lastverav.player

import com.lastverav.anim.STEP_MS
import com.lastverav.anim.Scene
import com.lastverav.life.Brain
import com.lastverav.life.PhoneEvent
import com.lastverav.life.Reaction

/**
 * Plays his life continuously: scene after scene from the [Brain], one frame per 125 ms.
 * Used by the companion screen and the live wallpaper.
 */
class LivePlayer(val brain: Brain) {
    private var steps = IntArray(0)
    private var clips = emptyArray<String>()
    private var startedAt = 0L
    var scene: Scene? = null
        private set

    private var message: String? = null
    private var messageFrom = 0L
    private var messageUntil = 0L

    private var nextChatAt = 0L

    /** False while he is off screen (another page): he saves his words for when you can see him. */
    var canChat = true

    /** Called when a new scene starts (the wanderer uses it for "away"). */
    var onScene: ((Scene) -> Unit)? = null

    fun frame(now: Long): Int {
        if (steps.isEmpty() || now - startedAt >= steps.size * STEP_MS) play(brain.nextScene(), now)
        chatter(now)
        val i = ((now - startedAt) / STEP_MS).toInt().coerceIn(0, steps.size - 1)
        return steps[i]
    }

    /** He talks on his own every so often, as set in the app. The first line comes soon after you look. */
    private fun chatter(now: Long) {
        if (nextChatAt == 0L) { nextChatAt = now + 9_000L; return }
        if (now < nextChatAt) return
        val delay = brain.nextChatDelayMs()
        if (delay == null) { nextChatAt = now + 60_000L; return }
        if (!canChat || message != null) { nextChatAt = now + 3_000L; return }
        say(brain.chat(scene?.kind), now)
        nextChatAt = now + delay
    }

    private fun say(text: String, now: Long) {
        message = text
        messageFrom = now + 300
        messageUntil = messageFrom + 3_500 + text.length * 70L
    }

    private fun play(s: Scene, now: Long) {
        scene = s
        steps = s.steps()
        clips = s.stepClips()
        startedAt = now
        s.message?.let { say(it, now + 600 + s.messageDelayMs) }
        onScene?.invoke(s)
    }

    /** Name of the clip playing right now (e.g. "smoking"). */
    fun clipAt(now: Long): String {
        if (clips.isEmpty()) return ""
        return clips[((now - startedAt) / STEP_MS).toInt().coerceIn(0, clips.size - 1)]
    }

    /** Current message and its opacity (fades in and out), or null. */
    fun message(now: Long): Pair<String, Float>? {
        val m = message ?: return null
        if (now < messageFrom) return null
        if (now > messageUntil) { message = null; return null }
        val a = minOf(1f, (now - messageFrom) / 600f, (messageUntil - now) / 900f)
        return m to a
    }

    fun poke(now: Long): Reaction {
        val (reaction, s) = brain.poke()
        if (s != null) play(s, now)
        return reaction
    }

    fun react(event: PhoneEvent, now: Long) = play(brain.react(event), now)

    /** Cleaning the graffiti off: float to the next piece and scrub it. */
    fun cleanUp(now: Long, travelMs: Long, scrubMs: Long, first: Boolean, last: Boolean) {
        play(brain.cleanScene(travelMs, scrubMs, first, last), now)
        nextChatAt = now + 20_000L
    }

    /** You texted him: he answers out loud and acts on it. */
    fun hear(text: String, now: Long, travelMs: Long = 0L) {
        play(brain.respond(text, travelMs = travelMs), now)
        nextChatAt = now + 30_000L // he doesn't talk over his own answer
    }

    /** Tap away from him: he may glance toward it. Not while reacting to something bigger. */
    fun glance(dx: Float, dy: Float, now: Long) {
        if (scene?.kind in setOf("flipped", "shaken", "away")) return
        brain.glance(dx, dy)?.let { play(it, now) }
    }
}
