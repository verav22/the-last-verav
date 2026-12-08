package com.lastverav.player

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache

/** Decoded frames, least-recently-used out. ~48 frames of 384 px ≈ 28 MB at most. */
class FrameCache(private val res: Resources, maxBytes: Int = 28 * 1024 * 1024) {
    private val cache = object : LruCache<Int, Bitmap>(maxBytes) {
        override fun sizeOf(key: Int, value: Bitmap) = value.byteCount
    }
    private val opts = BitmapFactory.Options().apply { inScaled = false }

    operator fun get(id: Int): Bitmap =
        cache.get(id) ?: BitmapFactory.decodeResource(res, id, opts).also { cache.put(id, it) }

    fun clear() = cache.evictAll()
}
