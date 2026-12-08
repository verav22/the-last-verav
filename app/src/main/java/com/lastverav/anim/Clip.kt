package com.lastverav.anim

/** One drawn animation: a loop of frames (drawable ids) at its own frame rate. */
class Clip(val name: String, val fps: Int, val frames: IntArray, val xform: FloatArray = FloatArray(0)) {
    val durationMs: Long get() = frames.size * 1000L / fps
}
