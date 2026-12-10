package com.lastverav.wallpaper

import android.app.WallpaperManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import android.view.SurfaceHolder
import com.lastverav.anim.STEP_MS
import com.lastverav.life.Brain
import com.lastverav.life.PhoneEvent
import com.lastverav.life.Reaction
import com.lastverav.life.VeravState
import com.lastverav.life.Replies
import com.lastverav.player.FrameCache
import com.lastverav.player.Headphones
import com.lastverav.player.LivePlayer
import com.lastverav.player.PhoneMotion
import com.lastverav.player.Wanderer
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The "genuinely alive" mode: a live wallpaper where he roams the whole home screen continuously.
 * 8 fps, drawn only while the wallpaper is visible; nothing runs when the screen is off or an app covers it.
 */
class VeravWallpaper : WallpaperService() {

    override fun onCreateEngine(): Engine = VeravEngine()

    private inner class VeravEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val frames = FrameCache(resources, 20 * 1024 * 1024)
        private val player = LivePlayer(Brain(VeravState.of(this@VeravWallpaper)))
        private val wanderer = Wanderer()
        private val rainWindow = RainWindow(resources)
        private val state = VeravState.of(this@VeravWallpaper)
        // 0 = not seen yet: Samsung often recreates the wallpaper while you're in the app,
        // so a fresh engine still picks up what you texted in the last few minutes.
        private var seenTextAt = 0L
        private var seenSkyAt = 0L
        private val ash = AshLayer(resources, state)
        private val headphones = Headphones(resources)
        private val graffiti = GraffitiLayer(resources, state)
        private val cleaner by lazy { WallCleaner(graffiti, wanderer, player) }
        private var lastClip = ""
        private val minTextPx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 16f, resources.displayMetrics)
        private val motion = PhoneMotion(this@VeravWallpaper) { e ->
            runCatching { player.react(e, SystemClock.uptimeMillis()) }
            drawFrame()
        }
        private val tick = Runnable { drawFrame() }

        private var visible = false
        private var w = 0
        private var h = 0
        private var lastAt = 0L

        private val paper = Paint()
        private val vignette = Paint()
        private val sprite = Paint(Paint.FILTER_BITMAP_FLAG)
        private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(169, 164, 154)
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            setShadowLayer(8f, 0f, 2f, Color.BLACK)
        }
        private val dst = RectF()
        private val src = Rect()

        init {
            player.onScene = { s ->
                wanderer.lazy = s.kind in setOf("sleeping", "doze", "void", "nothing", "window")
            }
        }

        override fun onCreate(holder: SurfaceHolder) {
            super.onCreate(holder)
            setOffsetNotificationsEnabled(true)
        }

        override fun onVisibilityChanged(v: Boolean) {
            visible = v
            if (v) {
                lastAt = SystemClock.uptimeMillis()
                ash.load() // picks up "clean up the ashes" from the app
                motion.start()
                drawFrame()
            } else {
                motion.stop()
                handler.removeCallbacks(tick)
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            // Fires on fold/unfold too: cover screen and inner screen just get a different size.
            if (w > 0 && h > 0) {
                val before = w.toFloat() * h
                val after = width.toFloat() * height
                val now = SystemClock.uptimeMillis()
                if (after > before * 1.4f) player.react(PhoneEvent.UNFOLDED, now)
                else if (after < before / 1.4f) player.react(PhoneEvent.FOLDED, now)
            }
            w = width; h = height
            rainWindow.folded = folded()
            paper.color = Color.rgb(18, 17, 16)
            vignette.shader = RadialGradient(w / 2f, h * 0.45f, hypot(w.toFloat(), h.toFloat()) * 0.62f,
                intArrayOf(Color.TRANSPARENT, Color.argb(190, 0, 0, 0)), floatArrayOf(0.35f, 1f), Shader.TileMode.CLAMP)
            drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            motion.stop()
            handler.removeCallbacks(tick)
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacks(tick)
            motion.stop()
            frames.clear()
            super.onDestroy()
        }

        /**
         * The launcher tells us which home-screen page is showing. His world is as wide as all the
         * pages together, so swiping moves you past him. If the launcher keeps the wallpaper still
         * (xStep = 0), the world is one screen and he is simply there on every page.
         */
        override fun onOffsetsChanged(xOffset: Float, yOffset: Float, xStep: Float, yStep: Float, xPx: Int, yPx: Int) {
            val pages = if (xStep > 0f && xStep < 1f) (1f / xStep).roundToInt() + 1 else 1
            wanderer.world = pages.toFloat()
            wanderer.viewLeft = xOffset.coerceIn(0f, 1f) * (pages - 1)
            if (!visible) return
            drawFrame() // follow the swipe right away rather than at the next 8 fps tick
        }

        /** The cover screen is tall and narrow: size him by its width there so he isn't tiny. */
        // Cover screen is clearly portrait (about 1.6 : 1 on the Fold 8); the inner screen is almost square.
        private fun folded() = h > w * 1.35f
        /**
         * He sprays what you texted somewhere on his walls, at a spot he picks himself. Returns how long
         * he needs to float over there first (ms), so the brain can time the spraying.
         */
        private fun sprayTag(id: Long, text: String, now: Long): Long {
            if (graffiti.has(id)) return 0L // the other screen (home / lock) already did it
            val content = Replies.graffitiFor(text)
            val (x, y) = graffiti.chooseSpot(content, wanderer.world, wanderer.viewLeft, w, h)
            val (hw, _) = graffiti.extent(GraffitiLayer.Tag(0, content, 0f, 0f, 0f, 0L, 0), w, h)
            val size = spriteSize()
            val standX = x + hw + size / w * 0.36f // the can's nozzle points at the end of the tag
            val standY = y - size / h * 0.06f
            val travel = Wanderer.travelMs(wanderer.x, wanderer.y, standX, standY)
            graffiti.add(id, content, x, y, startDelayMs = travel + 2_000L) ?: return 0L
            wanderer.visit(standX, standY, travel + GraffitiLayer.durationFor(content) + 8_000L, now)
            return travel
        }

        private fun spriteSize() = if (folded()) w * 0.5f else min(w, h) * 0.36f

        override fun onCommand(action: String?, x: Int, y: Int, z: Int, extras: Bundle?, resultRequested: Boolean): Bundle? {
            if (action == WallpaperManager.COMMAND_TAP) runCatching {
                val cx = wanderer.screenX * w
                val cy = wanderer.y * h
                val now = SystemClock.uptimeMillis()
                if (hypot(x - cx, y - cy) < spriteSize() * 0.38f) {
                    if (player.poke(now) == Reaction.FLOAT_AWAY) wanderer.floatAway(now)
                } else if (cx > -spriteSize() * 0.3f && cx < w + spriteSize() * 0.3f) {
                    player.glance(x - cx, y - cy, now) // he looks where you touched
                }
            }
            return null
        }

        private var speechText = ""
        private var speechWidth = 0
        private var speechSize = 0f
        private var speech: StaticLayout? = null

        private fun speechLayout(m: String, maxW: Int): StaticLayout {
            val cached = speech
            if (cached != null && m == speechText && maxW == speechWidth && text.textSize == speechSize) return cached
            speechText = m; speechWidth = maxW; speechSize = text.textSize
            return StaticLayout.Builder.obtain(m, 0, m.length, text, maxW)
                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                .setLineSpacing(0f, 1.1f)
                .build().also { speech = it }
        }

        /** Ash falls when he taps the cigarette after a drag; a butt is left when he finishes. */
        private fun leaveAsh(now: Long) {
            val clip = player.clipAt(now)
            if (clip == lastClip) return
            val smoking = setOf("smoke_hold", "smoking", "exhaling", "smoke_ring")
            val size = spriteSize()
            // where the cigarette tip is in his frame (see cigGeom in soot-rig.js)
            val tipX = wanderer.viewLeft + (wanderer.screenX * w + 0.23f * size) / w
            val tipY = (wanderer.y * h + 0.3f * size) / h
            if (lastClip == "smoking" && clip in smoking && kotlin.random.Random.nextFloat() < 0.8f) ash.drop(tipX, tipY, butt = false)
            if (lastClip in smoking && clip !in smoking) ash.drop(tipX, tipY, butt = true)
            // done spraying: the empty can goes over his shoulder onto the floor
            if (clip == "spray_toss") ash.throwCan(wanderer.viewLeft + (wanderer.screenX * w - 0.25f * size) / w, (wanderer.y * h - 0.1f * size) / h)
            lastClip = clip
        }

        /**
         * Never let anything escape from a frame: if a live wallpaper crashes, Android quietly puts the
         * default wallpaper back and he's gone. A bad frame is skipped instead and he carries on.
         */
        private fun drawFrame() {
            try {
                drawFrameUnsafe()
            } catch (t: Throwable) {
                android.util.Log.e("Verav", "frame failed, carrying on", t)
                if (t is OutOfMemoryError) frames.clear()
                handler.removeCallbacks(tick)
                if (visible) handler.postDelayed(tick, 500L)
            }
        }

        private fun drawFrameUnsafe() {
            handler.removeCallbacks(tick)
            if (!visible || w == 0) return
            val now = SystemClock.uptimeMillis()
            val dt = ((now - lastAt).coerceIn(0, 250)) / 1000f
            lastAt = now
            // you texted him in the app: he answers here too, and "good night"/"good morning" bring the window
            rainWindow.sky = state.skyNow()
            val wall = System.currentTimeMillis()
            if (state.skyAt != seenSkyAt) { // good morning / good evening / the weather: the window comes to you
                seenSkyAt = state.skyAt
                if (wall - seenSkyAt < 60 * 60_000L) rainWindow.showNow(wanderer.viewLeft, now)
            }
            graffiti.sync() // the other screen (home / lock) may have sprayed something, or the app washed the wall
            if (state.textedAt != seenTextAt) {
                seenTextAt = state.textedAt
                if (wall - seenTextAt < 10 * 60_000L) {
                    val text = state.lastText
                    val travel = if (Replies.writes(Replies.topicOf(text))) sprayTag(seenTextAt, text, now) else 0L
                    player.hear(text, now, travel)
                }
            }
            cleaner.update(now, wall, w, h, spriteSize()) // "clean the graffiti": he scrubs it off piece by piece
            rainWindow.update(now, dt, wanderer.world)
            if (rainWindow.present) {
                wanderer.attractX = rainWindow.worldX
                wanderer.attractY = rainWindow.y
                val d = rainWindow.worldX - wanderer.x
                player.brain.windowSide = if (kotlin.math.abs(d) < 0.7f) (if (d > 0) 1 else -1) else 0
            } else {
                wanderer.attractX = null
                player.brain.windowSide = 0
            }
            player.canChat = wanderer.screenX in 0.05f..0.95f // only talks where you can see him
            ash.sync()
            ash.seedIfSparse(wanderer.world)
            headphones.update(state.headphones, dt)
            val frameId = player.frame(now)
            wanderer.update(dt, now)
            leaveAsh(now)

            val holder = surfaceHolder
            val canvas: Canvas = try { holder.lockHardwareCanvas() } catch (e: Exception) { null } ?: return
            try {
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paper)
                rainWindow.draw(canvas, w, h, wanderer.viewLeft, now)
                    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), vignette)
                graffiti.draw(canvas, w, h, wanderer.viewLeft, System.currentTimeMillis())
                ash.draw(canvas, w, h, wanderer.viewLeft, spriteSize())
                val size = spriteSize()
                val cx = wanderer.screenX * w
                val cy = wanderer.y * h
                val bmp = frames[frameId]
                src.set(0, 0, bmp.width, bmp.height)
                dst.set(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2)
                canvas.drawBitmap(bmp, src, dst, sprite)
                headphones.draw(canvas, frameId, dst.left, dst.top, size)
                if (cx > -size * 0.3f && cx < w + size * 0.3f) player.message(now)?.let { (m, a) ->
                    text.textSize = maxOf(size * 0.075f, minTextPx)
                    text.alpha = (a * 255).toInt()
                    val maxW = minOf(w * 0.86f, maxOf(size * 1.5f, w * 0.5f)).toInt()
                    val layout = speechLayout(m, maxW)
                    // above his head, wrapped, always fully on screen
                    val left = (cx - maxW / 2f).coerceIn(w * 0.07f, w * 0.93f - maxW)
                    val top = (cy - size * 0.36f - layout.height).coerceIn(h * 0.06f, h * 0.9f - layout.height)
                    canvas.save()
                    canvas.translate(left, top)
                    layout.draw(canvas)
                    canvas.restore()
                }
            } finally {
                holder.unlockCanvasAndPost(canvas)
            }
            // Rain on screen gets 15 fps so it falls smoothly; otherwise 8 fps.
            handler.postDelayed(tick, if (rainWindow.onScreen(wanderer.viewLeft) || graffiti.spraying() || graffiti.cleaning) 66L else STEP_MS)
        }
    }
}
