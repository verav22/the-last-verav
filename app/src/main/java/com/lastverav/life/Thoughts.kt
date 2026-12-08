package com.lastverav.life

import kotlin.random.Random

/** Where he is and what is going on, so what he says fits the moment. */
data class ChatContext(
    val headphones: Boolean = false,
    val nearFire: Boolean = false,
    val nearWindow: Boolean = false,
    val okayMood: Boolean = false,
    val night: Boolean = false,
    val smoking: Boolean = false,
    val asleep: Boolean = false,
)

/**
 * Everything he says. Tired, dry, sometimes deep, sometimes stupid, now and then a line of a song
 * nobody wrote. All lowercase, because capital letters take effort.
 */
object Thoughts {

    private val questions = listOf(
        "if nobody remembers a day, did it happen?",
        "do you think the moon gets tired of being looked at?",
        "is it still floating if you never land?",
        "what if the dark is just light that gave up?",
        "when you forget something, where does it go?",
        "are you the same person who started reading this?",
        "do clouds know they're temporary?",
        "if i disappear quietly, does that count as a sound?",
        "what's the opposite of a shadow?",
        "is a habit just a decision you stopped making?",
        "if you could mute one feeling, which one would it be?",
        "what would you do if nobody was watching? i'd do this.",
        "do you think silence has a colour?",
        "where were you before you were you?",
        "is boredom just peace with bad marketing?",
        "can you miss a place you've never been?",
        "are we having a nice time, or just a time?",
        "if time only goes one way, why does it feel like circles?",
        "what do you think about when you think about nothing?",
        "is a memory the thing, or just a photo of the thing?",
        "would you rather know everything, or still be surprised?",
        "what's something you stopped doing and never noticed?",
    )

    private val lyrics = listOf(
        "♪ i float through the evening like nobody's home ♪",
        "♪ ash on the floor, rain at the door, nothing at all and nothing more ♪",
        "♪ hold me like smoke, hold me like weather ♪",
        "♪ the night is long and i'm still here ♪",
        "♪ little dark thing, drifting in the light ♪",
        "♪ tired eyes, slow skies, no reply ♪",
        "♪ somebody turn the world down low ♪",
        "♪ we were never meant to land ♪",
        "♪ count the drops until the morning comes ♪",
        "♪ i'm not sad, i'm just made of evening ♪",
        "♪ hum it once and let it go ♪",
        "♪ wake me when the stars get bored ♪",
    )

    private val facts = listOf(
        "octopuses have three hearts. i have none and i'm still tired.",
        "sunlight is about eight minutes old when it reaches you. everything arrives a little late.",
        "a day on venus is longer than its year. relatable.",
        "honey basically never goes bad. must be nice.",
        "wombat poop is cube-shaped. i don't know why i know that.",
        "sharks are older than trees. think about it. or don't.",
        "you can't hum while holding your nose. okay. try it.",
        "bananas are berries. strawberries aren't. nothing is what it says it is.",
        "some of the atoms in you were made inside old stars. you're recycled starlight. i'm recycled lint.",
        "a cloud can weigh as much as a hundred elephants and it still floats. respect.",
    )

    private val jokes = listOf(
        "i tried being productive once. it didn't take.",
        "my plans for today: exist. ambitious, i know.",
        "i'm not lazy. i'm on energy-saving mode. permanently.",
        "if i had legs i still wouldn't go anywhere.",
        "i'd tell you a joke about the void, but it's nothing.",
        "today i achieved nothing. personal best.",
        "i'm fluffy on the outside. also on the inside.",
        "someone has to stare at nothing. might as well be me.",
        "i have two moods and you're looking at both of them.",
        "nothing again.",
        "i need a different existence.",
        "what are we doing.",
        "the ceiling is looking at me.",
        "not today.",
        "i forgot what i was thinking about.",
        "...",
        "beautiful weather for absolutely nothing.",
    )

    private val deep = listOf(
        "being tired isn't the same as being done.",
        "most of life is waiting rooms. i've decorated mine.",
        "you don't have to be happy. you just have to be here. that's plenty.",
        "small things count. i'm small. i count.",
        "everything ends. that's why the middle matters.",
        "the hard days are still days. you've survived all of them so far.",
        "it's okay to just float for a while.",
        "nobody has it figured out. some people are just louder about it.",
        "you're allowed to be a work in progress. i'm a work in pause.",
    )

    private val toYou = listOf(
        "are you okay? you can lie. i won't check.",
        "drink some water. i can't, but you can.",
        "you've been staring at your phone. i've been staring back.",
        "thanks for checking on me. i'm still weird.",
        "you look tired. welcome.",
        "hi. that's all. hi.",
    )

    private val music = listOf(
        "this song understands me. it's the only one.",
        "turning the world down. volume: almost nothing.",
        "okay. this one's good. don't tell anyone i said that.",
        "music is just feelings someone organized.",
        "if i had feet they'd be tapping.",
        "the bass is doing something to my fur.",
        "this is my favourite song. until the next one.",
        "i feel... decent. it's the headphones. don't get used to it.",
        "everything's a bit softer with music on.",
    )

    private val fire = listOf(
        "fire is just the sun remembering the tree.",
        "warm. finally. don't move.",
        "if i get any cozier i might become happy. careful.",
        "the fire talks more than i do. it's nicer about it.",
        "i could stay here until the wood runs out. and then a bit more.",
        "crackle. that's the whole conversation. i love it.",
    )

    private val rain = listOf(
        "rain is just the sky taking a long breath out.",
        "every drop is going somewhere. i'm going nowhere. it's fine.",
        "i like rain. it makes staying inside feel like a choice.",
        "listen. that's the sound of nobody needing anything from you.",
        "the window is crying for both of us. efficient.",
    )

    private val night = listOf(
        "it's late. the good thoughts come out now. and the weird ones.",
        "everyone's asleep. it's just us and the fridge humming.",
        "3am thoughts are just 3pm thoughts without supervision.",
    )

    private val smoke = listOf(
        "one more. then i'll become a person.",
        "the smoke goes up. at least something does.",
        "i quit every morning.",
        "every cigarette is a tiny campfire with bad decisions.",
    )

    private val dreams = listOf("zz... the moon owes me money... zz", "zzz", "...five more centuries...", "mm... no... the other void...")

    private val okay = listOf(
        "today is fine. suspiciously.",
        "i almost smiled. don't tell anyone.",
        "this is... acceptable.",
        "i feel slightly less terrible.",
        "the sun exists. good for it.",
        "i'm okay. ish.",
        "not bad. not good. fine.",
        "nice. i guess.",
    )

    private val byScene = mapOf(
        "void" to listOf("the void is very relaxing.", "i stared into the abyss. it was busy.", "nothing is happening and i'm part of it."),
        "window" to rain,
        "smoke" to smoke,
        "upside" to listOf("this didn't help either.", "same problems. different angle."),
        "bored" to listOf("thrilling.", "i'm unimpressed. by everything.", "is this it."),
        "watching_you" to toYou,
        "weird" to listOf("i don't know why i did that.", "don't look at me."),
        "away" to listOf("i went somewhere. it was the same.", "back. sadly."),
        "waking" to listOf("who woke me up. it was me.", "five more centuries.", "oh no. consciousness."),
        "humming" to lyrics,
        "vibing" to music,
        "content" to listOf("okay. that was okay.", "a good sigh. rare."),
        "doze" to listOf("i'll just close my eyes for a year.", "zz."),
    )

    private val poked = listOf(
        "please don't.", "what.", "yes?", "i was busy doing nothing.", "yes. hello. why.",
        "stop.", "i felt that.", "leave me in peace. or pieces.", "hm.",
    )
    private val okayPoked = listOf("oh. it's you. hi.", "hm. hello.", "that was almost nice.", "yes, i see you.", "i'm floating. thanks for asking.")
    private val again = listOf("what. again.", "what. again.", "what again.", "again?", "yes. still me. what.")

    val reactions = mapOf(
        "flipped" to listOf("put me down.", "why would you do that.", "this is not how floating works.", "the ceiling is the floor now. great."),
        "unflipped" to listOf("never do that again.", "i saw my whole existence. it was short.", "thank you. i hate it."),
        "shaken" to listOf("stop.", "i'm not a snow globe.", "my insides are outsides now.", "what was that for."),
        "unfolded" to listOf("oh. more room.", "the world got bigger. i didn't.", "too much space. i'll fill it with nothing."),
        "folded" to listOf("it's getting smaller in here.", "cozy. unfortunately.", "hey. i was using that."),
    )

    fun again(rnd: Random = Random) = again.random(rnd)

    /** Something to say unprompted, fitting where he is and what he's doing. */
    fun chat(c: ChatContext, rnd: Random = Random): String {
        if (c.asleep) return dreams.random(rnd)
        val pools = buildList {
            add(questions to 3f)
            add(deep to 2f)
            add(jokes to 2.5f)
            add(facts to 1.5f)
            add(toYou to 1f)
            add(lyrics to if (c.headphones) 3f else 1f)
            if (c.headphones) add(music to 5f)
            if (c.nearFire) add(fire to 5f)
            if (c.nearWindow) add(rain to 5f)
            if (c.night) add(night to 1.5f)
            if (c.smoking) add(smoke to 3f)
            if (c.okayMood) add(okay to 2f)
        }
        var x = rnd.nextFloat() * pools.sumOf { it.second.toDouble() }.toFloat()
        for ((pool, w) in pools) { x -= w; if (x <= 0f) return pool.random(rnd) }
        return questions.random(rnd)
    }

    fun forScene(kind: String, rnd: Random = Random, okayMood: Boolean = false): String {
        if (okayMood && rnd.nextFloat() < 0.4f) return okay.random(rnd)
        val specific = byScene[kind]
        return if (specific != null && rnd.nextFloat() < 0.6f) specific.random(rnd)
        else chat(ChatContext(okayMood = okayMood), rnd)
    }

    fun forPoke(rnd: Random = Random, okayMood: Boolean = false): String =
        if (okayMood && rnd.nextFloat() < 0.6f) okayPoked.random(rnd) else if (rnd.nextFloat() < 0.7f) poked.random(rnd) else toYou.random(rnd)
}
