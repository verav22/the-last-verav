package com.lastverav.life

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Things he can spray when you ask him to draw something ("draw a christian cross", "нарисуй сердце").
 * Each doodle is a few strokes, as polylines of (x, y) pairs in a unit box (y down),
 * sprayed one after another in the order given.
 */
object Doodles {

    class Doodle(val name: String, val keys: List<String>, val strokes: List<FloatArray>, val lines: List<String>)

    // ---------------------------------------------------------------- helpers
    private fun line(vararg p: Float) = p
    private fun circle(cx: Float, cy: Float, r: Float, n: Int = 28, from: Double = 0.0, to: Double = 2 * PI): FloatArray {
        val out = FloatArray((n + 1) * 2)
        for (i in 0..n) {
            val a = from + (to - from) * i / n
            out[i * 2] = cx + r * cos(a).toFloat(); out[i * 2 + 1] = cy + r * sin(a).toFloat()
        }
        return out
    }
    private fun ellipse(cx: Float, cy: Float, rx: Float, ry: Float, n: Int = 28): FloatArray {
        val out = FloatArray((n + 1) * 2)
        for (i in 0..n) {
            val a = 2 * PI * i / n
            out[i * 2] = cx + rx * cos(a).toFloat(); out[i * 2 + 1] = cy + ry * sin(a).toFloat()
        }
        return out
    }
    private fun star(cx: Float, cy: Float, ro: Float, ri: Float, points: Int = 5): FloatArray {
        val n = points * 2
        val out = FloatArray((n + 1) * 2)
        for (i in 0..n) {
            val a = -PI / 2 + PI * i / points
            val r = if (i % 2 == 0) ro else ri
            out[i * 2] = cx + r * cos(a).toFloat(); out[i * 2 + 1] = cy + r * sin(a).toFloat()
        }
        return out
    }
    private fun heart(cx: Float, cy: Float, s: Float): FloatArray {
        val n = 40
        val out = FloatArray((n + 1) * 2)
        for (i in 0..n) {
            val t = 2 * PI * i / n
            val x = 16 * sin(t).pow(3)
            val y = 13 * cos(t) - 5 * cos(2 * t) - 2 * cos(3 * t) - cos(4 * t)
            out[i * 2] = cx + (x / 34 * s).toFloat(); out[i * 2 + 1] = cy - (y / 34 * s).toFloat()
        }
        return out
    }
    private fun fuzz(cx: Float, cy: Float, r: Float): FloatArray { // his own fluffy outline
        val n = 60
        val out = FloatArray((n + 1) * 2)
        for (i in 0..n) {
            val a = 2 * PI * i / n
            val rr = r * (if (i % 2 == 0) 1.08f else 0.94f)
            out[i * 2] = cx + rr * cos(a).toFloat(); out[i * 2 + 1] = cy + rr * sin(a).toFloat()
        }
        return out
    }

    // ---------------------------------------------------------------- the doodles
    val all: List<Doodle> = listOf(
        Doodle("cross", listOf("cross", "crucifix", "jesus", "крест", "распят"),
            listOf(line(0.5f, 0.02f, 0.5f, 0.98f), line(0.24f, 0.3f, 0.76f, 0.3f)),
            listOf("a cross. i'm not religious, i'm just covering my bases.", "there. now the wall is protected. from what, i don't know.",
                "a cross. for the nights it rains too hard.", "amen. or whatever. it's on the wall now.")),
        Doodle("heart", listOf("heart", "love", "сердц", "сердечк", "любов"),
            listOf(heart(0.5f, 0.52f, 0.9f)),
            listOf("a heart. don't read into it.", "there. a heart. it's yours. don't tell anyone.", "i drew a heart. i feel ill.")),
        Doodle("star", listOf("star", "звезд", "звёзд"),
            listOf(star(0.5f, 0.53f, 0.48f, 0.2f)),
            listOf("a star. the only one you'll see through this rain.", "star. a bit wonky. like all of us.")),
        Doodle("smiley", listOf("smile", "smiley", "happy face", "смайл", "улыбк", "смайлик"),
            listOf(circle(0.5f, 0.5f, 0.46f), line(0.36f, 0.34f, 0.36f, 0.46f), line(0.64f, 0.34f, 0.64f, 0.46f),
                circle(0.5f, 0.52f, 0.26f, 16, 0.2, PI - 0.2)),
            listOf("a smile. one of us had to.", "there. a happy face. it's lying.", "it's smiling. i'm not. teamwork.")),
        Doodle("sun", listOf("sun", "солнц"),
            listOf(circle(0.5f, 0.5f, 0.22f)) + (0 until 8).map { i ->
                val a = PI / 4 * i
                line(0.5f + 0.3f * cos(a).toFloat(), 0.5f + 0.3f * sin(a).toFloat(), 0.5f + 0.46f * cos(a).toFloat(), 0.5f + 0.46f * sin(a).toFloat())
            },
            listOf("a sun. the closest we'll get to one.", "there. sunshine. indoors. legally.")),
        Doodle("moon", listOf("moon", "луна", "луну", "месяц"),
            listOf(circle(0.5f, 0.5f, 0.45f, 30, PI * 0.35, PI * 1.65), circle(0.68f, 0.5f, 0.36f, 24, PI * 0.62, PI * 1.38)),
            listOf("a moon. for when you're asleep and i'm not.", "moon. the night shift.")),
        Doodle("flower", listOf("flower", "rose", "цвет", "роз", "ромашк"),
            listOf(circle(0.5f, 0.32f, 0.08f)) + (0 until 6).map { i ->
                val a = PI / 3 * i
                circle(0.5f + 0.17f * cos(a).toFloat(), 0.32f + 0.17f * sin(a).toFloat(), 0.1f, 16)
            } + listOf(line(0.5f, 0.5f, 0.48f, 0.72f, 0.5f, 0.98f), line(0.49f, 0.78f, 0.34f, 0.68f, 0.3f, 0.74f, 0.49f, 0.82f)),
            listOf("a flower. it'll never die. it'll never live either.", "for you. it doesn't smell of anything. like me.")),
        Doodle("house", listOf("house", "home", "дом", "домик"),
            listOf(line(0.18f, 0.45f, 0.18f, 0.95f, 0.82f, 0.95f, 0.82f, 0.45f), line(0.08f, 0.5f, 0.5f, 0.08f, 0.92f, 0.5f),
                line(0.42f, 0.95f, 0.42f, 0.7f, 0.58f, 0.7f, 0.58f, 0.95f), line(0.62f, 0.52f, 0.74f, 0.52f, 0.74f, 0.62f, 0.62f, 0.62f, 0.62f, 0.52f)),
            listOf("a house. i live in a phone. this is aspirational.", "home. it has a window. it's raining in there too.")),
        Doodle("cat", listOf("cat", "kitty", "кот", "кошк", "котик", "котёнк", "котенк"),
            listOf(line(0.2f, 0.42f, 0.26f, 0.1f, 0.42f, 0.3f), line(0.58f, 0.3f, 0.74f, 0.1f, 0.8f, 0.42f),
                ellipse(0.5f, 0.56f, 0.33f, 0.3f), line(0.38f, 0.5f, 0.38f, 0.56f), line(0.62f, 0.5f, 0.62f, 0.56f),
                line(0.46f, 0.64f, 0.5f, 0.68f, 0.54f, 0.64f), line(0.1f, 0.6f, 0.36f, 0.66f), line(0.1f, 0.72f, 0.36f, 0.7f),
                line(0.9f, 0.6f, 0.64f, 0.66f), line(0.9f, 0.72f, 0.64f, 0.7f)),
            listOf("a cat. it's ignoring me already. accurate.", "cat. we'd get along. we'd ignore each other.")),
        Doodle("skull", listOf("skull", "death", "череп", "смерт"),
            listOf(line(0.3f, 0.75f, 0.18f, 0.6f, 0.15f, 0.38f, 0.24f, 0.16f, 0.5f, 0.06f, 0.76f, 0.16f, 0.85f, 0.38f, 0.82f, 0.6f, 0.7f, 0.75f,
                0.7f, 0.92f, 0.3f, 0.92f, 0.3f, 0.75f), circle(0.36f, 0.45f, 0.1f, 18), circle(0.64f, 0.45f, 0.1f, 18),
                line(0.5f, 0.56f, 0.45f, 0.66f, 0.55f, 0.66f, 0.5f, 0.56f), line(0.42f, 0.76f, 0.42f, 0.92f), line(0.5f, 0.76f, 0.5f, 0.92f),
                line(0.58f, 0.76f, 0.58f, 0.92f)),
            listOf("a skull. self-portrait, emotionally.", "skull. very goth. very me.")),
        Doodle("crown", listOf("crown", "king", "queen", "корон", "корол"),
            listOf(line(0.1f, 0.8f, 0.1f, 0.25f, 0.3f, 0.55f, 0.5f, 0.15f, 0.7f, 0.55f, 0.9f, 0.25f, 0.9f, 0.8f, 0.1f, 0.8f),
                line(0.12f, 0.68f, 0.88f, 0.68f)),
            listOf("a crown. for you. you're the king of texting dust balls.", "crown. king of the wall.")),
        Doodle("lightning", listOf("lightning", "bolt", "thunder", "молни", "гром"),
            listOf(line(0.6f, 0.02f, 0.22f, 0.55f, 0.48f, 0.55f, 0.36f, 0.98f, 0.8f, 0.38f, 0.52f, 0.38f, 0.6f, 0.02f)),
            listOf("lightning. we have plenty outside, but fine.", "zap. there.")),
        Doodle("arrow", listOf("arrow", "стрел"),
            listOf(line(0.06f, 0.75f, 0.9f, 0.25f), line(0.62f, 0.22f, 0.9f, 0.25f, 0.8f, 0.52f)),
            listOf("an arrow. pointing nowhere, like me.", "arrow. that way. no idea what's there.")),
        Doodle("peace", listOf("peace", "пацифик", "мир"),
            listOf(circle(0.5f, 0.5f, 0.45f), line(0.5f, 0.05f, 0.5f, 0.95f), line(0.5f, 0.5f, 0.18f, 0.82f), line(0.5f, 0.5f, 0.82f, 0.82f)),
            listOf("peace. on the wall at least.", "peace. i'm too tired for anything else anyway.")),
        Doodle("note", listOf("music note", "note", "music", "нот", "музык"),
            listOf(ellipse(0.32f, 0.8f, 0.14f, 0.1f), line(0.46f, 0.8f, 0.46f, 0.1f, 0.72f, 0.24f, 0.72f, 0.38f, 0.46f, 0.26f)),
            listOf("a note. it sounds sad if you look at it long enough.", "music. silent music. my favourite.")),
        Doodle("cigarette", listOf("cigarette", "cig", "smoke", "сигарет", "сигу"),
            listOf(line(0.05f, 0.62f, 0.85f, 0.62f, 0.85f, 0.76f, 0.05f, 0.76f, 0.05f, 0.62f), line(0.24f, 0.62f, 0.24f, 0.76f),
                line(0.92f, 0.55f, 0.86f, 0.42f, 0.95f, 0.3f, 0.86f, 0.16f, 0.93f, 0.04f)),
            listOf("a cigarette. a self-portrait, basically.", "cigarette. this one doesn't count, right?")),
        Doodle("eye", listOf("eye", "глаз", "око"),
            listOf(line(0.04f, 0.5f, 0.25f, 0.28f, 0.5f, 0.2f, 0.75f, 0.28f, 0.96f, 0.5f, 0.75f, 0.72f, 0.5f, 0.8f, 0.25f, 0.72f, 0.04f, 0.5f),
                circle(0.5f, 0.5f, 0.17f, 22), circle(0.5f, 0.5f, 0.06f, 12)),
            listOf("an eye. it watches the wall when i'm asleep.", "eye. i know. i have two. they're tired.")),
        Doodle("tree", listOf("tree", "дерев", "ёлк", "елк"),
            listOf(line(0.44f, 0.98f, 0.46f, 0.6f), line(0.56f, 0.98f, 0.54f, 0.6f), circle(0.5f, 0.38f, 0.22f, 20),
                circle(0.3f, 0.48f, 0.16f, 18), circle(0.7f, 0.48f, 0.16f, 18)),
            listOf("a tree. the wall needed some nature.", "tree. no leaves fall. no autumn. perfect.")),
        Doodle("fish", listOf("fish", "рыб"),
            listOf(line(0.08f, 0.5f, 0.3f, 0.3f, 0.6f, 0.3f, 0.78f, 0.5f, 0.6f, 0.7f, 0.3f, 0.7f, 0.08f, 0.5f),
                line(0.78f, 0.5f, 0.96f, 0.32f, 0.96f, 0.68f, 0.78f, 0.5f), circle(0.26f, 0.46f, 0.03f, 10)),
            listOf("a fish. it likes the rain more than me.", "fish. it's drowning in the wall. no wait.")),
        Doodle("ghost", listOf("ghost", "призрак", "привиден"),
            listOf(line(0.2f, 0.95f, 0.2f, 0.4f) + circle(0.5f, 0.4f, 0.3f, 20, PI, 2 * PI).drop(2).toFloatArray() +
                line(0.8f, 0.95f, 0.7f, 0.85f, 0.6f, 0.95f, 0.5f, 0.85f, 0.4f, 0.95f, 0.3f, 0.85f, 0.2f, 0.95f),
                ellipse(0.4f, 0.45f, 0.04f, 0.07f, 12), ellipse(0.6f, 0.45f, 0.04f, 0.07f, 12)),
            listOf("a ghost. my cousin.", "boo. that's all he says. relatable.")),
        Doodle("cloud", listOf("cloud", "облак", "туч"),
            listOf(circle(0.3f, 0.58f, 0.17f, 18, PI * 0.5, PI * 1.6), circle(0.5f, 0.42f, 0.22f, 20, PI * 1.05, PI * 1.95),
                circle(0.72f, 0.56f, 0.18f, 18, PI * 1.4, PI * 2.5), line(0.3f, 0.75f, 0.72f, 0.74f),
                line(0.36f, 0.82f, 0.32f, 0.94f), line(0.52f, 0.82f, 0.48f, 0.94f), line(0.68f, 0.82f, 0.64f, 0.94f)),
            listOf("a cloud. raining, obviously.", "cloud. it's personal.")),
        Doodle("anarchy", listOf("anarchy", "анарх"),
            listOf(circle(0.5f, 0.5f, 0.45f), line(0.22f, 0.92f, 0.5f, 0.04f, 0.78f, 0.92f), line(0.12f, 0.6f, 0.88f, 0.6f)),
            listOf("anarchy. i don't pay rent anyway.", "a for anarchy. or a for apathy. same energy.")),
        Doodle("verav", listOf("yourself", "self portrait", "you", "verav", "себя", "тебя", "верав"),
            listOf(fuzz(0.5f, 0.52f, 0.42f), circle(0.36f, 0.46f, 0.12f, 18), circle(0.64f, 0.48f, 0.13f, 18),
                line(0.25f, 0.42f, 0.47f, 0.42f), line(0.52f, 0.44f, 0.76f, 0.44f), line(0.45f, 0.72f, 0.55f, 0.71f)),
            listOf("me. the likeness is upsetting.", "self-portrait. i look tired. good, it's accurate.")),
    )

    private val verbs = listOf("draw", "paint", "spray", "sketch", "doodle", "нарисуй", "нарисовать", "рисуй", "намалюй", "изобрази", "нарисуешь")

    /** True if the text asks him to draw something. */
    fun isRequest(text: String): Boolean = text.lowercase().let { t -> verbs.any { t.contains(it) } }

    /** The doodle asked for, if he knows how to draw it. */
    fun find(text: String): Doodle? {
        val t = " " + text.lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), " ") + " "
        return all.firstOrNull { d -> d.keys.any { k -> if (k.length <= 3) t.contains(" $k ") else t.contains(k) } }
    }

    /** What's left after "draw a ...", for when he doesn't know how to draw it and writes it instead. */
    fun subject(text: String): String {
        var t = text.trim()
        for (v in verbs) { val i = t.lowercase().indexOf(v); if (i >= 0) { t = t.substring(i + v.length); break } }
        t = t.trim().replace(Regex("^(me |мне )?(a |an |the |some )?", RegexOption.IGNORE_CASE), "").trim()
        return t.ifEmpty { "?" }
    }

    fun byName(name: String): Doodle? = all.firstOrNull { it.name == name }
}
