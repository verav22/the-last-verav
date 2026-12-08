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
        "doze" to listOf("i'll just close my eyes for a year.", "zz."),
    )

    private val poked = listOf(
        "please don't.", "what.", "i was busy doing nothing.", "yes. hello. why.",
        "stop.", "i felt that.", "leave me in peace. or pieces.", "hm.",
    )

    fun forScene(kind: String, rnd: Random = Random): String {
        val specific = byScene[kind]
        return if (specific != null && rnd.nextFloat() < 0.6f) specific.random(rnd) else general.random(rnd)
    }

    fun forPoke(rnd: Random = Random): String = if (rnd.nextFloat() < 0.7f) poked.random(rnd) else general.random(rnd)
}
