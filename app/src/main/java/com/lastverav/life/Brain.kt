package com.lastverav.life

import com.lastverav.anim.Beat
import com.lastverav.anim.Scene
import java.time.LocalTime
import kotlin.random.Random

enum class Reaction { LOOK, ANNOYED, IGNORE, SPEAK, FLOAT_AWAY, WAKE }

/**
 * Decides what he does next. Mostly nothing. The weights lean toward long, quiet scenes
 * (staring, hovering, half-asleep) broken up by short pointless events, and shift with
 * the time of day, how tired he is and how much you have been poking him.
 */
class Brain(private val state: VeravState, private val rnd: Random = Random.Default) {

    private fun r(a: Int, b: Int) = rnd.nextInt(a, b + 1)
    private val okay get() = state.mood == 1

    /** In the "mildly okay" mood the resting faces are swapped for slightly less miserable ones. */
    private val okayFaces = mapOf("idle" to "idle_ok", "still" to "still_ok", "look_at_user" to "look_at_user_ok")
    private fun b(clip: String, loops: Int = 1) = Beat(if (okay) okayFaces[clip] ?: clip else clip, loops)

    private val funny = listOf("funny_cross_eyed", "funny_startled", "funny_skeptical", "funny_dizzy", "funny_squish")

    // ------------------------------------------------------------------ scenes
    private fun build(kind: String): List<Beat> = when (kind) {
        "nothing" -> listOf(b("still", r(12, 24)), b("blink"), b("still", r(6, 12)))
        "floating" -> listOf(b("idle", r(5, 9)), b("blink"), b("idle", r(5, 9)))
        "drifting" -> listOf(b("idle", 3), b("drift", r(3, 6)), b("idle", 3), b("blink"))
        "looking" -> listOf(b("still", 6), b("look_around", r(1, 2)), b("idle", 4), b("blink"), b("still", 6))
        "watching_you" -> listOf(b("still", 4), b("look_at_user", r(6, 12)), b("blink"), b("look_at_user", 4))
        "void" -> listOf(b("stare_void", r(15, 25)), b("blink"), b("stare_void", 5))
        "window" -> listOf(b("window", r(8, 14)), b("blink"), b("window", 4), b("idle", 2))
        "eye_roll" -> listOf(b("idle", 4), b("eye_roll"), b("still", 10), b("blink"))
        "upside" -> listOf(b("idle", 2), b("upside_down", r(1, 2)), b("still", 6))
        "smoke" -> listOf(b("still", 3), b("smoking"), b("exhaling"), b("idle", 3), b("smoking"), b("exhaling"), b("still", 5), b("blink"))
        "weird" -> listOf(b("idle", 3), b(funny.random(rnd), r(3, 6)), b("idle", 2), b("blink"), b("still", 4))
        "bored" -> listOf(b("bored", r(8, 14)), b("blink"), b("bored", 4))
        "away" -> listOf(b("idle", 2), b("offscreen"), b("still", 6), b("blink"))
        "doze" -> listOf(b("idle", 2), b("blink"), b("falling_asleep"), b("sleep", r(8, 12)))
        "humming" -> listOf(b("idle", 2), b("humming", r(2, 4)), b("idle", 3), b("blink"))
        "content" -> listOf(b("still", 6), b("content_sigh"), b("idle", 6), b("blink"))
        "sleeping" -> listOf(b("sleep", r(12, 20)))
        "waking" -> listOf(b("sleep", 3), b("wake_up"), b("look_around"), b("idle", 4))
        else -> listOf(b("idle", 6))
    }

    private fun weights(hour: Int): Map<String, Float> {
        val night = hour < 6 || hour >= 23
        val evening = hour in 20..22
        val e = state.energy
        if (state.asleep) {
            return mapOf(
                "sleeping" to 6f * (if (night) 1.6f else 1f) * (1.2f - e),
                "waking" to 0.6f + e * 3f + (if (night) 0f else 1.5f),
            )
        }
        val base = mapOf(
            "nothing" to 5f,
            "floating" to 3f,
            "drifting" to 2f,
            "looking" to 2f,
            "watching_you" to 1.2f,
            "void" to 2f + (1f - e),
            "window" to 1.5f,
            "eye_roll" to 1f,
            "upside" to 0.8f * (0.5f + e),
            "smoke" to 1.1f + (if (evening || night) 1.2f else 0f),
            "weird" to 1f * (0.4f + e),
            "bored" to 2f,
            "away" to 0.7f,
            "doze" to 0.3f + (1f - e) * 3f + (if (night) 4f else 0f),
        )
        if (!okay) return base
        // Mildly okay: less void, less boredom, some humming. Still not happy.
        val tweak = mapOf("void" to 0.3f, "bored" to 0.4f, "eye_roll" to 0.6f, "doze" to 0.6f, "smoke" to 0.7f,
            "floating" to 1.4f, "watching_you" to 1.5f, "looking" to 1.3f, "weird" to 1.3f)
        return base.mapValues { (k, v) -> v * (tweak[k] ?: 1f) } + mapOf("humming" to 2f, "content" to 2f)
    }

    private fun pick(w: Map<String, Float>, avoid: String): String {
        val adjusted = w.mapValues { (k, v) -> if (k == avoid) v * 0.15f else v }
        var x = rnd.nextFloat() * adjusted.values.sum()
        for ((k, v) in adjusted) { x -= v; if (x <= 0f) return k }
        return adjusted.keys.first()
    }

    private fun maybeMessage(kind: String, now: Long): String? {
        if (state.asleep || kind == "sleeping") return null
        val (chance, cooldown) = when (state.talkativeness) {
            0 -> return null
            1 -> 0.07f to 25 * 60_000L
            else -> 0.18f to 6 * 60_000L
        }
        if (now - state.lastMessageAt < cooldown || rnd.nextFloat() > chance) return null
        state.lastMessageAt = now
        return Thoughts.forScene(kind, rnd, okay)
    }

    fun nextScene(now: Long = System.currentTimeMillis()): Scene {
        state.age(now)
        val kind = pick(weights(LocalTime.now().hour), state.lastScene)
        when (kind) {
            "doze" -> state.asleep = true
            "waking" -> state.asleep = false
        }
        state.lastScene = kind
        return Scene(kind, build(kind), maybeMessage(kind, now))
    }

    // --------------------------------------------------------------- reactions
    /** You tapped him. Returns what he does about it, and the scene to play (null = he ignores you). */
    fun poke(now: Long = System.currentTimeMillis()): Pair<Reaction, Scene?> {
        state.age(now)
        val a = state.annoyance
        state.annoyance = a + 0.25f

        if (state.asleep) {
            if (rnd.nextFloat() < 0.3f) return Reaction.IGNORE to null // sleeps through it
            state.asleep = false
            state.energy = state.energy - 0.05f
            state.lastScene = "waking"
            val text = if (state.talkativeness > 0 && rnd.nextFloat() < 0.5f) Thoughts.forScene("waking", rnd) else null
            return Reaction.WAKE to Scene("waking", listOf(b("wake_up"), b("annoyed", 2), b("look_at_user", 3), b("idle", 6)), text)
        }

        val w = mapOf(
            Reaction.LOOK to 3f - a * 2f + (if (okay) 1f else 0f),
            Reaction.ANNOYED to (1f + a * 4f) * (if (okay) 0.5f else 1f),
            Reaction.IGNORE to 2f + a * 2f,
            Reaction.SPEAK to if (state.talkativeness > 0) 1.5f + (if (okay) 0.5f else 0f) else 0f,
            Reaction.FLOAT_AWAY to 0.8f + a * 2.5f,
        ).mapValues { it.value.coerceAtLeast(0.1f) }
            .filterKeys { it != Reaction.SPEAK || state.talkativeness > 0 }
        var x = rnd.nextFloat() * w.values.sum()
        var reaction = Reaction.LOOK
        for ((k, v) in w) { x -= v; if (x <= 0f) { reaction = k; break } }

        val scene = when (reaction) {
            Reaction.LOOK -> Scene("watching_you", listOf(b("look_at_user", 4), b("blink"), b("look_at_user", 3), b("still", 10)))
            Reaction.ANNOYED -> Scene("annoyed", listOf(b("annoyed", 3), b("eye_roll"), b("bored", 6)),
                if (state.talkativeness > 0 && rnd.nextFloat() < 0.3f) Thoughts.forPoke(rnd, okay) else null)
            Reaction.SPEAK -> {
                state.lastMessageAt = now
                Scene("watching_you", listOf(b("look_at_user", 3), b("blink"), b("still", 12)), Thoughts.forPoke(rnd, okay))
            }
            Reaction.FLOAT_AWAY -> Scene("away", listOf(b("drift", 1), b("offscreen"), b("still", 8), b("blink")))
            else -> null
        }
        scene?.let { state.lastScene = it.kind }
        return reaction to scene
    }
}
