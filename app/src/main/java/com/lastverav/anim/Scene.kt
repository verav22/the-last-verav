package com.lastverav.anim

/** Every player in the app (widget, companion screen, wallpaper) ticks at this rate: 8 fps. */
const val STEP_MS = 125L

/** Play [clip] [loops] times in a row. */
data class Beat(val clip: String, val loops: Int = 1)

/**
 * A short stretch of his life (roughly 15–40 s): a list of beats plus, rarely, something he says.
 * [kind] says what it is, so the players can react (e.g. the companion screen moves him off-screen for "away").
 */
class Scene(
    val kind: String,
    val beats: List<Beat>,
    val message: String? = null,
    /** Say [message] this long after the scene starts (e.g. after he finishes spraying). */
    val messageDelayMs: Long = 0L,
) {
    /**
     * Flattens the scene into one drawable id per 125 ms step. Clips drawn at 6 or 10 fps are
     * resampled onto the 8 fps grid; long holds simply repeat the same id, which costs nothing
     * because Android shares the decoded drawable between identical resource ids.
     */
    fun steps(maxSteps: Int = Int.MAX_VALUE): IntArray = flatten(maxSteps, null)

    /** The clip name playing at each step (same length as [steps]). */
    fun stepClips(maxSteps: Int = Int.MAX_VALUE): Array<String> {
        val names = ArrayList<String>(256)
        flatten(maxSteps, names)
        return names.toTypedArray()
    }

    private fun flatten(maxSteps: Int, names: MutableList<String>?): IntArray {
        val out = ArrayList<Int>(256)
        var clock = 0.0
        var nextStep = 0.0
        for (beat in beats) {
            val clip = ClipLibrary[beat.clip]
            val frameMs = 1000.0 / clip.fps
            for (l in 0 until beat.loops) {
                for (f in clip.frames) {
                    val end = clock + frameMs
                    while (nextStep < end) {
                        out.add(f)
                        names?.add(beat.clip)
                        nextStep += STEP_MS
                        if (out.size >= maxSteps) return out.toIntArray()
                    }
                    clock = end
                }
            }
        }
        return out.toIntArray()
    }
}
