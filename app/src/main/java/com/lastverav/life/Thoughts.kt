package com.lastverav.life

import kotlin.random.Random

/** Things he says. Rarely. */
object Thoughts {
    private val general = listOf(
        "nothing again.",
        "i need a different existence.",
        "what are we doing.",
        "the ceiling is looking at me.",
        "not today.",
        "i forgot what i was thinking about.",
        "...",
        "beautiful weather for absolutely nothing.",
        "still here. unfortunately.",
        "i was thinking. it didn't help.",
        "everything is fine. that's the problem.",
        "existence is a lot.",
        "another tuesday. probably.",
    )

    private val byScene = mapOf(
        "void" to listOf("the void is very relaxing.", "i stared into the abyss. it was busy.", "nothing is happening and i'm part of it."),
        "window" to listOf("it's still out there.", "the outside looks exhausting.", "someone is having a day out there."),
        "smoke" to listOf("one more. then i'll become a person.", "the smoke goes up. at least something does.", "i quit every morning."),
        "upside" to listOf("this didn't help either.", "same problems. different angle."),
        "bored" to listOf("thrilling.", "i'm unimpressed. by everything.", "is this it."),
        "watching_you" to listOf("you again.", "i see you. regrettably.", "what."),
        "weird" to listOf("i don't know why i did that.", "don't look at me."),
        "away" to listOf("i went somewhere. it was the same.", "back. sadly."),
        "waking" to listOf("who woke me up. it was me.", "five more centuries.", "oh no. consciousness."),
        "humming" to listOf("hm hm hmm.", "that wasn't a song. don't ask."),
        "content" to listOf("okay. that was okay.", "a good sigh. rare."),
        "doze" to listOf("i'll just close my eyes for a year.", "zz."),
    )

    private val poked = listOf(
        "please don't.", "what.", "i was busy doing nothing.", "yes. hello. why.",
        "stop.", "i felt that.", "what.", "yes?", "leave me in peace. or pieces.", "hm.",
    )

    /** "Mildly okay" mood. Still not happy. */
    private val okay = listOf(
        "today is fine. suspiciously.",
        "i almost smiled. don't tell anyone.",
        "this is... acceptable.",
        "i feel slightly less terrible.",
        "the sun exists. good for it.",
        "i'm okay. ish.",
        "not bad. not good. fine.",
        "i hummed. it happened. moving on.",
        "nice. i guess.",
        "existence is a lot. but less today.",
    )
    private val okayPoked = listOf("oh. it's you. hi.", "hm. hello.", "that was almost nice.", "yes, i see you.", "i'm floating. thanks for asking.")

    private val again = listOf("what. again.", "what. again.", "what again.", "again?", "yes. still me. what.")
    fun again(rnd: Random = Random) = again.random(rnd)

    val reactions = mapOf(
        "flipped" to listOf("put me down.", "why would you do that.", "this is not how floating works.", "the ceiling is the floor now. great."),
        "unflipped" to listOf("never do that again.", "i saw my whole existence. it was short.", "thank you. i hate it."),
        "shaken" to listOf("stop.", "i'm not a snow globe.", "my insides are outsides now.", "what was that for."),
        "unfolded" to listOf("oh. more room.", "the world got bigger. i didn't.", "too much space. i'll fill it with nothing."),
        "folded" to listOf("it's getting smaller in here.", "cozy. unfortunately.", "hey. i was using that."),
    )

    fun forScene(kind: String, rnd: Random = Random, okayMood: Boolean = false): String {
        if (okayMood && rnd.nextFloat() < 0.55f) return okay.random(rnd)
        val specific = byScene[kind]
        return if (specific != null && rnd.nextFloat() < 0.6f) specific.random(rnd) else general.random(rnd)
    }

    fun forPoke(rnd: Random = Random, okayMood: Boolean = false): String =
        if (okayMood && rnd.nextFloat() < 0.6f) okayPoked.random(rnd) else if (rnd.nextFloat() < 0.7f) poked.random(rnd) else general.random(rnd)
}
