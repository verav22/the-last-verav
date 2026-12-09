package com.lastverav.life

import com.lastverav.anim.Beat
import com.lastverav.anim.Scene
import java.time.LocalTime
import kotlin.random.Random

enum class Reaction { LOOK, ANNOYED, IGNORE, SPEAK, FLOAT_AWAY, WAKE }

/** Things that happen to the phone. */
enum class PhoneEvent(val kind: String) { FLIPPED("flipped"), UNFLIPPED("unflipped"), SHAKEN("shaken"), UNFOLDED("unfolded"), FOLDED("folded") }

/**
 * Decides what he does next. Mostly nothing. The weights lean toward long, quiet scenes
 * (staring, hovering, half-asleep) broken up by short pointless events, and shift with
 * the time of day, how tired he is and how much you have been poking him.
 */
class Brain(private val state: VeravState, private val rnd: Random = Random.Default) {

    private companion object {
        /** never, sometimes, often, like a chimney */
        val SMOKE_FACTOR = floatArrayOf(0f, 0.6f, 1.8f, 4.5f)
    }

    /** Set by the live wallpaper: -1 a window is to his left, +1 to his right, 0 no window nearby. */
    var windowSide = 0

    private fun r(a: Int, b: Int) = rnd.nextInt(a, b + 1)
    /** Mildly okay mood, or music in his ears: both swap in the less miserable faces. */
    private val okay get() = state.mood == 1 || state.headphones


    /** In the "mildly okay" mood the resting faces are swapped for slightly less miserable ones. */
    private val okayFaces = mapOf("idle" to "idle_ok", "still" to "still_ok", "look_at_user" to "look_at_user_ok")
    private fun b(clip: String, loops: Int = 1) = Beat(if (okay) okayFaces[clip] ?: clip else clip, loops)

    private val funny = listOf("funny_cross_eyed", "funny_startled", "funny_skeptical", "funny_dizzy", "funny_squish")

    // ------------------------------------------------------------------ scenes
    private fun build(kind: String): List<Beat> = when (kind) {
        "nothing" -> listOf(b("still", r(5, 10)), b("blink"), b("still", r(3, 6)))
        "floating" -> listOf(b("idle", r(5, 9)), b("blink"), b("idle", r(5, 9)))
        "drifting" -> listOf(b("idle", 3), b("drift", r(3, 6)), b("idle", 3), b("blink"))
        "looking" -> listOf(b("still", 6), b("look_around", r(1, 2)), b("idle", 4), b("blink"), b("still", 6))
        "watching_you" -> listOf(b("still", 4), b("look_at_user", r(6, 12)), b("blink"), b("look_at_user", 4))
        "void" -> listOf(b("stare_void", r(15, 25)), b("blink"), b("stare_void", 5))
        "window" -> {
            val w = if (windowSide > 0) "window_right" else "window"
            listOf(b(w, r(8, 14)), b("blink"), b(w, 4), b("idle", 2))
        }
        "eye_roll" -> listOf(b("idle", 4), b("eye_roll"), b("still", 10), b("blink"))
        "upside" -> listOf(b("idle", 2), b("upside_down", r(1, 2)), b("still", 6))
        // a whole cigarette: he holds it, drags, exhales, blows a ring, keeps it going
        "coffee" -> listOf(b("still", 2)) + coffee()
        "smoke" -> buildList {
            // a proper, slow cigarette: 5-7 long drags, each one breathed out in a big cloud
            add(b("still", 2)); add(b("smoke_hold", 2))
            val drags = r(5, 7)
            for (d in 0 until drags) {
                add(b("smoking"))
                add(if (d > 0 && rnd.nextFloat() < 0.25f) b("smoke_ring") else b("exhaling"))
                if (rnd.nextFloat() < 0.4f) add(b("exhaling")) // and a bit more
                add(b("smoke_hold", r(1, 3)))
            }
            add(b("idle", 2))
        }
        "weird" -> listOf(b("idle", 3), b(funny.random(rnd), r(3, 6)), b("idle", 2), b("blink"), b("still", 4))
        "bored" -> listOf(b("bored", r(8, 14)), b("blink"), b("bored", 4))
        "away" -> listOf(b("idle", 2), b("offscreen"), b("still", 6), b("blink"))
        "doze" -> listOf(b("idle", 2), b("blink"), b("falling_asleep"), b("sleep", r(8, 12)))
        "humming" -> listOf(b("idle", 2), b("humming", r(2, 4)), b("idle", 3), b("blink"))
        "content" -> listOf(b("still", 6), b("content_sigh"), b("idle", 6), b("blink"))
        "vibing" -> listOf(b("vibing", r(4, 8)), b("idle", 2), b("vibing", r(3, 6)), b("blink"))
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
            "nothing" to 1.8f,
            "floating" to 3f,
            "drifting" to 3f,
            "looking" to 3f,
            "watching_you" to 2f,
            "void" to 2f + (1f - e),
            "window" to 1.5f * (if (windowSide != 0) 5f else 1f),
            "eye_roll" to 1.3f,
            "upside" to 1.2f * (0.5f + e),
            "coffee" to if (hour in 6..11) 3f else 0f, // morning coffee
            "smoke" to (1.5f + (if (evening || night) 1.2f else 0f)) * SMOKE_FACTOR[state.smokiness],
            "weird" to 1.8f * (0.4f + e),
            "bored" to 2f,
            "away" to 1f,
            "doze" to 0.3f + (1f - e) * 3f + (if (night) 4f else 0f),
        )
        if (!okay) return base
        // Mildly okay: less void, less boredom, some humming. Still not happy.
        val tweak = mapOf("void" to 0.3f, "bored" to 0.4f, "eye_roll" to 0.6f, "doze" to 0.6f, "smoke" to 0.7f,
            "floating" to 1.4f, "watching_you" to 1.5f, "looking" to 1.3f, "weird" to 1.3f)
        val music = if (state.headphones) mapOf("vibing" to 6f, "humming" to 3f, "content" to 2.5f) else mapOf("humming" to 2f, "content" to 2f)
        return (base.mapValues { (k, v) -> v * (tweak[k] ?: 1f) } + music)
    }

    private fun pick(w: Map<String, Float>, avoid: String): String {
        val adjusted = w.filterValues { it > 0f }.mapValues { (k, v) -> if (k == avoid) v * 0.15f else v }
        var x = rnd.nextFloat() * adjusted.values.sum()
        for ((k, v) in adjusted) { x -= v; if (x <= 0f) return k }
        return adjusted.keys.first()
    }

    private fun maybeMessage(kind: String, now: Long): String? {
        if (state.asleep || kind == "sleeping") return null
        val (chance, cooldown) = when (state.talkativeness) {
            0 -> return null
            1 -> 0.07f to 25 * 60_000L
            2 -> 0.2f to 5 * 60_000L
            3 -> 0.4f to 2 * 60_000L
            else -> 0.65f to 45_000L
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
        val talk = state.talkativeness > 0
        val streak = if (now - state.lastPokeAt < 25_000L) state.pokeStreak + 1 else 1
        state.pokeStreak = streak
        state.lastPokeAt = now

        if (!state.asleep && streak >= 2) {
            val (reaction, scene) = when (streak) {
                2 -> Reaction.SPEAK to Scene("watching_you",
                    listOf(b("unimpressed", 3), b("blink"), b("look_at_user", 4), b("still", 6)), if (talk) Thoughts.again(rnd) else null)
                3 -> Reaction.ANNOYED to Scene("annoyed",
                    listOf(b("annoyed", 3), b("eye_roll"), b("unimpressed", 3), b("bored", 4)), if (talk) "i'm not a button." else null)
                else -> {
                    state.pokeStreak = 0
                    Reaction.FLOAT_AWAY to Scene("away",
                        listOf(b("annoyed"), b("drift"), b("offscreen"), b("still", 6)), if (talk) "that's it. i'm leaving." else null)
                }
            }
            state.lastScene = scene.kind
            return reaction to scene
        }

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
            Reaction.IGNORE to 0.6f + a * 2f,
            Reaction.SPEAK to if (state.talkativeness > 0) 2f + (if (okay) 0.5f else 0f) else 0f,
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

    // ------------------------------------------------------------ the phone moved
    /** The phone was flipped, shaken, folded or unfolded. He always notices. */
    fun react(event: PhoneEvent, now: Long = System.currentTimeMillis()): Scene {
        state.age(now)
        val wasAsleep = state.asleep
        state.asleep = false
        val wake = if (wasAsleep) listOf(b("wake_up")) else emptyList()
        val beats = wake + when (event) {
            PhoneEvent.FLIPPED -> listOf(b("flip_turn"), b("flip_hold", 40)) // he stays upright for you until you turn it back
            PhoneEvent.UNFLIPPED -> listOf(b("flip_back"), b("funny_dizzy", 3), b("annoyed", 2), b("idle", 2))
            PhoneEvent.SHAKEN -> listOf(b("funny_startled", 2), b("funny_dizzy", 4), b("annoyed", 2), b("idle", 2))
            PhoneEvent.UNFOLDED -> listOf(b("funny_startled"), b("look_around"), b("idle", 3))
            PhoneEvent.FOLDED -> listOf(b("annoyed"), b("bored", 3))
        }
        state.annoyance = state.annoyance + if (event == PhoneEvent.SHAKEN || event == PhoneEvent.FLIPPED) 0.2f else 0f
        state.lastScene = event.kind
        val text = if (state.talkativeness > 0) Thoughts.reactions.getValue(event.kind).random(rnd) else null
        return Scene(event.kind, beats, text)
    }

    /** You touched the screen somewhere else: he glances that way. Or doesn't. */
    fun glance(dx: Float, dy: Float): Scene? {
        if (state.asleep || rnd.nextFloat() < 0.25f) return null
        val clip = if (kotlin.math.abs(dx) > kotlin.math.abs(dy)) (if (dx < 0) "glance_left" else "glance_right")
        else (if (dy < 0) "glance_up" else "glance_down")
        return Scene("glance", listOf(b(clip, 3), b("blink"), b("still", 2)))
    }

    // ---------------------------------------------------------------- texting
    /** You texted him from the app. He always answers (even on "never talks": you started it). */
    fun respond(text: String, now: Long = System.currentTimeMillis(), travelMs: Long = 0L): Scene {
        state.age(now)
        val topic = Replies.topicOf(text)
        val reply = if (topic == Topic.DRAW) Replies.drawLine(text, rnd) else Replies.line(topic, rnd)
        val wasAsleep = state.asleep
        val wake = if (wasAsleep && topic != Topic.GOOD_NIGHT) listOf(b("wake_up")) else emptyList()
        val beats: List<Beat> = when (topic) {
            Topic.GOOD_NIGHT -> {
                state.asleep = true
                listOf(b("look_at_user", 4), b("blink"), b("look_at_user", 4), b("falling_asleep"), b("sleep", r(10, 16)))
            }
            Topic.GOOD_MORNING -> {
                state.asleep = false
                (if (wasAsleep) listOf(b("sleep", 2), b("wake_up")) else emptyList()) +
                    listOf(b("look_at_user", 3), b("blink")) + coffee()
            }
            Topic.GOOD_EVENING -> wake + listOf(b("look_at_user", 4), b("blink"), b("window", 6), b("content_sigh"), b("still", 4))
            Topic.LOVE, Topic.MISS_YOU -> wake + listOf(b("funny_startled"), b("look_at_user_ok", 6), b("content_sigh"), b("still_ok", 6))
            Topic.MEAN -> wake + listOf(b("unimpressed", 3), b("eye_roll"), b("annoyed", 3), b("bored", 4))
            Topic.JOKE -> wake + listOf(b("look_at_user", 3), b(funny.random(rnd), 3), b("idle", 4))
            Topic.SAD -> wake + listOf(b("look_at_user", 6), b("blink"), b("look_at_user", 6), b("content_sigh"), b("still", 6))
            Topic.SMOKE -> wake + listOf(b("look_at_user", 3), b("eye_roll"), b("smoke_hold", 3), b("smoking"), b("exhaling"), b("smoke_hold", 2))
            Topic.MUSIC -> wake + listOf(b("look_at_user", 3), b(if (state.headphones) "vibing" else "humming", 4), b("idle", 3))
            Topic.RAIN -> wake + listOf(b("look_at_user", 3), b(if (windowSide > 0) "window_right" else "window", 8), b("idle", 2))
            Topic.QUESTION, Topic.WHO -> wake + listOf(b("look_at_user", 3), b("stare_void", 8), b("blink"), b("look_at_user", 4))
            else -> wake + listOf(b("look_at_user", 6), b("blink"), b("look_at_user", 4), b("still", 6))
        }
        if (topic != Topic.GOOD_NIGHT && topic != Topic.GOOD_MORNING) state.asleep = false
        state.lastMessageAt = now
        state.lastScene = "texted"
        if (Replies.writes(topic)) {
            // he sprays it on the wall first (shake, spray for as long as the text takes), then answers
            // first he floats over to the spot he picked, then shakes the can and sprays
            val sprayMs = com.lastverav.wallpaper.GraffitiLayer.durationFor(Replies.graffitiFor(text))
            val loops = ((sprayMs + 1_999) / 2_000).toInt()
            val idle = com.lastverav.anim.ClipLibrary["idle"].let { it.frames.size * 1000L / it.fps }
            val go = ((travelMs + idle - 1) / idle).toInt()
            val travel = if (go > 0) listOf(b("idle", go)) else emptyList()
            val spray = listOf(b("spray_shake", 2), b("spraying", loops), b("spray_toss"))
            val words = if (topic != Topic.DRAW && rnd.nextFloat() < 0.4f) Replies.afterSpraying.random(rnd) else reply
            return Scene("texted", wake + travel + spray + beats.drop(wake.size), words,
                messageDelayMs = go * idle + 2_500L + loops * 2_000L)
        }
        return Scene("texted", beats, reply)
    }

    /** Scrubbing a piece of his graffiti off the wall with a soapy sponge. */
    fun cleanScene(travelMs: Long, scrubMs: Long, first: Boolean, last: Boolean): Scene {
        state.asleep = false
        val idle = com.lastverav.anim.ClipLibrary["idle"].let { it.frames.size * 1000L / it.fps }
        val go = ((travelMs + idle - 1) / idle).toInt()
        val loops = ((scrubMs + 1_999) / 2_000).toInt()
        val beats = (if (go > 0) listOf(b("idle", go)) else emptyList()) +
            listOf(b("scrubbing", loops)) + (if (last) listOf(b("scrub_done"), b("still", 4)) else emptyList())
        state.lastScene = "cleaning"
        val startLines = listOf("fine. i'll clean it. it was art, though.", "scrubbing off my own masterpiece. this is what fame costs.",
            "okay okay. the wall will be boring again.", "cleaning. against my artistic will.", "where's the soap... found it. ugh.")
        val endLines = listOf("spotless. boring. i hate it.", "done. a blank wall. just like my mind.",
            "clean. for now. i still have cans.", "there. the landlord would be proud. i don't have a landlord.")
        return when {
            first -> Scene("cleaning", beats, startLines.random(rnd))
            last -> Scene("cleaning", beats, endLines.random(rnd), messageDelayMs = go * idle + loops * 2_000L)
            else -> Scene("cleaning", beats)
        }
    }

    /** Morning coffee: a few slow sips, an "ahh", steam. */
    private fun coffee(): List<Beat> = buildList {
        add(b("coffee_hold", 2))
        repeat(r(3, 4)) { add(b("coffee_sip")); add(if (rnd.nextBoolean()) b("coffee_ahh") else b("coffee_hold", r(1, 2))) }
        add(b("coffee_hold", 2)); add(b("idle", 2))
    }

    // ---------------------------------------------------------------- talking
    /** Something to say right now, fitting the moment. */
    fun chat(sceneKind: String?): String = Thoughts.chat(
        ChatContext(
            headphones = state.headphones,
            nearWindow = windowSide != 0,
            okayMood = state.mood == 1,
            night = LocalTime.now().hour.let { it < 5 || it >= 23 },
            smoking = sceneKind == "smoke",
            asleep = state.asleep,
        ),
        rnd,
    )

    /** How long until he says something on his own, from the "he talks" setting. Null = never. */
    fun nextChatDelayMs(): Long? = when (state.talkativeness) {
        0 -> null
        1 -> rnd.nextLong(240_000, 420_000)
        2 -> rnd.nextLong(80_000, 160_000)
        3 -> rnd.nextLong(35_000, 70_000)
        else -> rnd.nextLong(14_000, 28_000)
    }

    val headphones: Boolean get() = state.headphones
}
