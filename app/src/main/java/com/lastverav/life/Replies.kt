package com.lastverav.life

import kotlin.random.Random

/** What you texted him, roughly. He is not a chatbot; he just catches the gist. */
enum class Topic {
    DRAW, GOOD_NIGHT, GOOD_EVENING, GOOD_MORNING, HELLO, HOW_ARE_YOU, LOVE, SAD, HAPPY, THANKS, SORRY,
    SMOKE, MUSIC, RAIN, JOKE, MEAN, MISS_YOU, BORED, WHO, QUESTION, ELSE,
}

/** Window sky the text asks for: nothing special, the moon, or the sun (it still rains). */
object Sky { const val NONE = 0; const val MOON = 1; const val SUN = 2 }

/**
 * His answers when you text him from the app. Keyword matching in English and Russian;
 * he always answers in his own tired lowercase English.
 */
object Replies {

    private val keys: List<Pair<Topic, List<String>>> = listOf(
        Topic.GOOD_NIGHT to listOf("good night", "goodnight", "gn", "nighty", "night night", "sleep well", "sweet dreams",
            "going to sleep", "going to bed", "bedtime", "спокойной", "споки", "доброй ночи", "сладких снов", "иду спать", "спать"),
        Topic.GOOD_EVENING to listOf("good evening", "evening", "goodevening", "добрый вечер", "вечер", "вечерочек"),
        Topic.GOOD_MORNING to listOf("good morning", "goodmorning", "gm", "morning", "rise and shine", "wake up", "woke up",
            "доброе утро", "утро", "утречко", "проснулся", "проснулась", "просыпайся"),
        Topic.MEAN to listOf("stupid", "idiot", "ugly", "hate you", "fuck you", "shut up", "dumb", "loser",
            "дурак", "тупой", "урод", "ненавижу", "заткнись", "пошел", "пошёл"),
        Topic.LOVE to listOf("love you", "ily", "i love", "<3", "❤", "cute", "adorable", "люблю", "милый", "котик", "лапочка"),
        Topic.MISS_YOU to listOf("miss you", "missed you", "скучаю", "скучал", "скучала"),
        Topic.SAD to listOf("sad", "tired", "bad day", "depressed", "lonely", "cry", "crying", "anxious", "stressed", "exhausted",
            "грустно", "устал", "устала", "плохо", "одиноко", "плачу", "тревожно", "грущу", "депрессия"),
        Topic.HAPPY to listOf("happy", "good day", "great day", "amazing", "i'm good", "im good", "excited",
            "рад", "рада", "счастлив", "кайф", "отлично", "хорошо"),
        Topic.THANKS to listOf("thank", "thx", "ty", "спасибо", "спс", "благодарю"),
        Topic.SORRY to listOf("sorry", "my bad", "apolog", "прости", "извини", "сорри"),
        Topic.SMOKE to listOf("smok", "cigarette", "cig", "quit", "lung", "кури", "сигарет", "бросай", "брось"),
        Topic.MUSIC to listOf("music", "song", "listen", "headphone", "album", "музык", "песн", "слушаю", "наушник"),
        Topic.RAIN to listOf("weather", "rain", "storm", "thunder", "lightning", "погод", "дожд", "гроза", "гроз", "молни", "ливень"),
        Topic.JOKE to listOf("joke", "funny", "laugh", "lol", "haha", "шутк", "смешн", "ахах", "хаха", "лол"),
        Topic.BORED to listOf("bored", "boring", "nothing to do", "скучно", "нечего делать"),
        Topic.HOW_ARE_YOU to listOf("how are you", "how r u", "how're you", "hru", "wyd", "what are you doing", "you ok", "u ok",
            "как дела", "как ты", "что делаешь", "чем занят", "как жизнь"),
        Topic.WHO to listOf("who are you", "what are you", "your name", "кто ты", "что ты такое"),
        Topic.HELLO to listOf("hi", "hey", "hello", "yo", "sup", "hiya", "привет", "хай", "здравствуй", "салют", "йо"),
    )

    fun topicOf(text: String): Topic {
        if (Doodles.isRequest(text)) return Topic.DRAW
        val t = " " + text.lowercase().replace(Regex("[^\\p{L}\\p{N}<❤' ]"), " ").replace(Regex("\\s+"), " ").trim() + " "
        for ((topic, words) in keys) {
            if (words.any { w -> if (w.length <= 3) t.contains(" $w ") else t.contains(w) }) return topic
        }
        return if (text.trim().endsWith("?")) Topic.QUESTION else Topic.ELSE
    }

    /**
     * What the text does to his window: the moon (good night / good evening), the sun (good morning),
     * the storm back (asking about the weather), or null: the window doesn't change.
     */
    fun windowFor(topic: Topic): Int? = when (topic) {
        Topic.GOOD_NIGHT, Topic.GOOD_EVENING -> Sky.MOON
        Topic.GOOD_MORNING -> Sky.SUN
        Topic.RAIN -> Sky.NONE
        else -> null
    }

    /** He sprays everything you text him on the wall, except the greetings. */
    fun writes(topic: Topic): Boolean = topic != Topic.GOOD_MORNING && topic != Topic.GOOD_EVENING && topic != Topic.GOOD_NIGHT

    /** What goes on the wall for this text: a drawing if you asked for one he knows, else words. */
    fun graffitiFor(text: String): String {
        if (topicOf(text) != Topic.DRAW) return text
        val d = Doodles.find(text) ?: return Doodles.subject(text)
        return com.lastverav.wallpaper.GraffitiLayer.DOODLE + d.name
    }

    /** What he says about what he drew. */
    fun drawLine(text: String, rnd: Random): String {
        val d = Doodles.find(text)
        if (d != null) return d.lines.random(rnd)
        val what = Doodles.subject(text)
        return listOf("i can't draw $what. i wrote it instead. same thing.", "$what. i wrote it. use your imagination.",
            "that's a $what. trust me.", "i don't know how to draw that. the words will have to do.").random(rnd)
    }

    /** Sometimes what he says after spraying it. */
    val afterSpraying = listOf(
        "there. now it's art.", "signed it. it's on the wall now. forever. or a day.", "the wall agrees with you.",
        "i'd put my name on it but i can't spell verav.", "vandalism is just writing with feelings.",
        "the landlord's going to love this. i don't have a landlord.", "done. don't lick it, it's wet.",
        "it's not graffiti if you mean it.", "now the wall knows too.",
    )

    private val lines: Map<Topic, List<String>> = mapOf(
        Topic.GOOD_NIGHT to listOf(
            "night. i put the moon in the window for you.",
            "good night. i'll keep the rain going so it's easier to sleep.",
            "sleep. i'll stay up and watch the moon. someone has to.",
            "night night. don't dream about me, i'm boring in dreams too.",
            "go to sleep. the moon's out. i checked.",
            "good night. i'll be here. floating. as usual.",
        ),
        Topic.GOOD_EVENING to listOf(
            "evening. the moon's up. i put it in the window for you.",
            "good evening. the best part of the day. it's almost over.",
            "evening. moon's out, rain's on. perfect.",
            "oh, evening already? i've been staring at the wall since noon.",
            "good evening. i'm wearing my evening fur. same as the day fur.",
        ),
        Topic.GOOD_MORNING to listOf(
            "morning. there's a sun in the window. it's still raining. balance.",
            "good morning. i made the sun come out. a little. don't tell anyone.",
            "oh. you're up. the sun is too. both of you are very bright.",
            "morning. i didn't sleep. but look, sun.",
            "good morning. coffee first. existential dread later.",
            "morning. hold on. coffee. then i'll be a person. almost.",
            "good morning. this coffee is the only thing keeping me in one piece.",
            "you woke up. that's already more than most things do today.",
        ),
        Topic.HELLO to listOf("hi.", "oh. it's you. hi.", "hey. i was doing nothing. you can join.",
            "hello. i'm here. unfortunately.", "hi. nice of you to text. nobody texts a dust ball."),
        Topic.HOW_ARE_YOU to listOf("tired. but fluffy. so it evens out.", "same as always. floating. smoking. thinking.",
            "i'm okay. that's a lie, but a polite one.", "existing. it's a full-time job.",
            "staring at the rain. you?", "better now that someone asked."),
        Topic.LOVE to listOf("...stop. i'm blushing. you can't see it, i'm charcoal.", "you too. a bit. don't make it weird.",
            "nobody's ever said that to a dust ball before.", "i'll pretend i didn't read that. i read it twice.",
            "that's the nicest thing that happened to me this century."),
        Topic.MISS_YOU to listOf("i was right here. on your screen. all along.", "i missed you too. in a quiet way.",
            "you can't miss me, i live in your phone.", "i kept your spot warm. by the window."),
        Topic.SAD to listOf("come float with me for a bit. we don't have to talk.", "that's okay. bad days end. i checked.",
            "i'm tired too. we can be tired together.", "you don't have to be okay. i never am. look how fine i am.",
            "the rain doesn't fix anything, but it's nice to listen to. try.", "i'm here. that's all i've got, but it's yours."),
        Topic.HAPPY to listOf("good. someone in this phone should be.", "oh. that's nice. i'll be happy for both of us. quietly.",
            "tell me more. i'll pretend not to care.", "nice. keep it. don't let me near it, i'll get ash on it."),
        Topic.THANKS to listOf("for what? i did nothing. i'm great at that.", "anytime. i'm always here anyway.",
            "you're welcome. i think.", "no problem. no effort either."),
        Topic.SORRY to listOf("it's fine. i forgot already. i forget everything.", "apology accepted. reluctantly.",
            "don't worry. i've been through worse. i've been through dust."),
        Topic.SMOKE to listOf("it's not a habit. it's a personality.", "i'll quit tomorrow. i've said that for 300 years.",
            "smoke is just thoughts leaving.", "i don't have lungs. i think. never checked.",
            "you're right. after this one."),
        Topic.MUSIC to listOf("put something sad on. or happy. i'll make it sad.", "music is the only thing that understands me.",
            "i'd dance, but no legs. i'll nod.", "turn it up. the rain can be the drums."),
        Topic.RAIN to listOf("the weather? look. storm. as usual.", "terrible. rain, thunder, the works. i love it.",
            "the sky's having a bad day. i get it.", "weather report: wet. dramatic. a bit like me.",
            "it always rains here. i like it that way.", "the lightning is just the sky taking a photo of us.",
            "rain is the sky being honest.", "count after the lightning. if you get to five, you're safe. probably."),
        Topic.JOKE to listOf("i'm the joke. look at me.", "why did the dust ball cross the room? the window was open.",
            "knock knock. nobody's there. that's the joke.", "ha. that's my laugh. it was a good one, believe me."),
        Topic.MEAN to listOf("rude. accurate, maybe. but rude.", "wow. i'm telling the window.", "i've been called worse by dust.",
            "okay. i'll just float over here then.", "that's fine. i have no feelings. (i have some feelings.)"),
        Topic.BORED to listOf("welcome. i've been bored since the 1700s.", "stare at the rain with me. it's free.",
            "bored is just calm with bad PR.", "same. let's be bored together, professionally."),
        Topic.WHO to listOf("i'm verav. the last one. of what, i forgot.", "a dust ball with opinions.",
            "i'm what's left after the fire goes out.", "just verav. i live here. on your screen."),
        Topic.QUESTION to listOf("good question. i'll think about it for a few years.", "i don't know. but i'll stare at the wall about it.",
            "maybe. probably not. ask the rain.", "the answer is somewhere between yes and a nap.", "hm. ask me again when i'm less tired. so never."),
        Topic.ELSE to listOf("mhm.", "i heard you. i'm processing. slowly.", "okay.", "interesting. i'll write it on the wall.",
            "i don't understand, but i agree.", "noted. in charcoal.", "you text a dust ball. respect."),
    )

    fun line(topic: Topic, rnd: Random): String = lines.getValue(topic).random(rnd)
}
