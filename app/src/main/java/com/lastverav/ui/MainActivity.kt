package com.lastverav.ui

import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.os.SystemClock
import android.os.PowerManager
import android.net.Uri
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.lastverav.wallpaper.GraffitiLayer
import com.lastverav.wallpaper.RainWindow
import com.lastverav.wallpaper.WallCleaner
import com.lastverav.wallpaper.VeravWallpaper
import com.lastverav.widget.VeravWidget
import com.lastverav.widget.WidgetDirector
import kotlinx.coroutines.delay
import kotlin.math.hypot
import kotlin.math.min

private val Chalk = Color(0xFFA9A49A)
private val Dim = Color(0xFF5E5A54)
private val Paper = Color(0xFF121110)

class MainActivity : ComponentActivity() {

    private val running = mutableStateOf(false)
    /** Is he actually the wallpaper right now, and is the phone allowed to leave him running? */
    private val onWallpaper = mutableStateOf(true)
    private val batteryFree = mutableStateOf(true)
    private lateinit var player: LivePlayer
    private lateinit var motion: PhoneMotion
    private lateinit var window: RainWindow
    private lateinit var wanderer: Wanderer
    private val appWall by lazy { GraffitiLayer(resources, null) }
    private val cleaner by lazy { WallCleaner(appWall, wanderer, player) } // the app's own wall: what you just texted, sprayed while you watch
    private var screenArea = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val state = VeravState.of(this)
        player = LivePlayer(Brain(state))
        motion = PhoneMotion(this) { e -> player.react(e, SystemClock.uptimeMillis()) }
        screenArea = resources.configuration.screenWidthDp * resources.configuration.screenHeightDp
        wanderer = Wanderer()
        player.onScene = { s -> wanderer.lazy = s.kind in setOf("sleeping", "doze", "void", "nothing", "window") }
        val frames = FrameCache(resources)
        val headphones = Headphones(resources)
        window = RainWindow(resources).apply { auto = false }
        setContent {
            Box(Modifier.fillMaxSize().background(Paper)) {
                Stage(player, wanderer, frames, headphones, window, appWall, { state.headphones }, { state.skyNow() }, running.value) { t ->
                    val dm = resources.displayMetrics
                    cleaner.update(t, System.currentTimeMillis(), dm.widthPixels, dm.heightPixels, min(dm.widthPixels, dm.heightPixels) * 0.72f)
                }
                Settings(state, Modifier.align(Alignment.BottomEnd))
                ChatBar(state, Modifier.align(Alignment.BottomStart))
                Health(Modifier.align(Alignment.TopCenter))
            }
        }
    }

    override fun onStart() { super.onStart(); running.value = true; motion.start() }

    override fun onResume() {
        super.onResume()
        onWallpaper.value = runCatching { WallpaperManager.getInstance(this).wallpaperInfo?.packageName == packageName }.getOrDefault(true)
        batteryFree.value = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
    }

    /**
     * If the phone took him off the wallpaper (a crash, or Samsung's battery saver putting the app
     * to sleep), say so and offer the fix: put him back, and let him run without battery limits.
     */
    @Composable
    private fun Health(modifier: Modifier) {
        val msg = when {
            !onWallpaper.value -> "he fell off your wallpaper. tap to put him back."
            !batteryFree.value -> "your phone puts him to sleep after a few hours. tap to let him stay."
            else -> return
        }
        Text(msg, color = Chalk, fontSize = 14.sp, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center,
            modifier = modifier.statusBarsPadding().padding(top = 18.dp, start = 24.dp, end = 24.dp)
                .clickable { if (!onWallpaper.value) setWallpaper() else allowBackground() })
    }

    @android.annotation.SuppressLint("BatteryLife")
    private fun allowBackground() {
        runCatching {
            startActivity(Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        }.onFailure { runCatching { startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }
    }
    override fun onStop() { running.value = false; motion.stop(); super.onStop() }

    /** Folding or unfolding the phone: he notices the room changing size. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val area = newConfig.screenWidthDp * newConfig.screenHeightDp
        val now = SystemClock.uptimeMillis()
        if (screenArea > 0 && area > screenArea * 1.4f) player.react(PhoneEvent.UNFOLDED, now)
        else if (screenArea > 0 && area < screenArea / 1.4f) player.react(PhoneEvent.FOLDED, now)
        screenArea = area
    }

    @Composable
    private fun Settings(state: VeravState, modifier: Modifier) {
        var open by remember { mutableStateOf(false) }
        var clear by remember { mutableStateOf(state.clearBackground) }
        var talk by remember { mutableStateOf(state.talkativeness) }
        var mood by remember { mutableStateOf(state.mood) }
        var smoke by remember { mutableStateOf(state.smokiness) }
        var ashGone by remember { mutableStateOf(false) }
        var phones by remember { mutableStateOf(state.headphones) }
        var wallClean by remember { mutableStateOf(false) }
        Column(
            modifier.navigationBarsPadding().padding(20.dp).widthIn(max = 320.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (open) {
                Option("widget background: " + if (clear) "transparent" else "almost black") {
                    clear = !clear; state.clearBackground = clear; WidgetDirector.notifySettingsChanged(this@MainActivity)
                }
                Option("mood: " + if (mood == 0) "miserable" else "mildly okay (still not happy)") {
                    mood = 1 - mood; state.mood = mood; WidgetDirector.notifySettingsChanged(this@MainActivity)
                }
                Option(if (phones) "headphones: on (he's in a better mood)" else "headphones: off") {
                    phones = !phones; state.headphones = phones; WidgetDirector.notifySettingsChanged(this@MainActivity)
                }
                Option("he talks: " + listOf("never", "rarely", "sometimes", "often", "won't shut up")[talk]) {
                    talk = (talk + 1) % 5; state.talkativeness = talk
                }
                Option("he smokes: " + listOf("never", "sometimes", "often", "like a chimney")[smoke]) {
                    smoke = (smoke + 1) % 4; state.smokiness = smoke; WidgetDirector.notifySettingsChanged(this@MainActivity)
                }
                Option(if (ashGone) "cleaned. he'll make more mess." else "clean up his ashes, butts and spray cans") {
                    state.ashClearedAt = System.currentTimeMillis(); ashGone = true // the wallpaper fades it all away
                }
                Option(if (wallClean) "he scrubbed the wall. it won't last." else "make him clean the graffiti off the wall") {
                    appWall.clear(); state.graffitiCleanAt = System.currentTimeMillis(); wallClean = true // he scrubs it off, piece by piece
                }
                if (!batteryFree.value) Option("let him run without battery limits") { allowBackground() }
                Option("put him on the home screen") { pinWidget() }
                Option("let him roam the wallpaper") { setWallpaper() }
            }
            Text(if (open) "close" else "···", color = Dim, fontSize = 18.sp,
                modifier = Modifier.clickable { open = !open }.padding(6.dp))
        }
    }

    private var wallN = 0L
    private val wall0 = System.currentTimeMillis()

    /** Text him. He answers and sprays it on the wall; good night / good morning put the moon / the sun in his window. */
    @Composable
    private fun ChatBar(state: VeravState, modifier: Modifier) {
        var text by remember { mutableStateOf("") }
        var sent by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(sent) { if (sent != null) { delay(6_000); sent = null } }
        fun send() {
            val t = text.trim()
            if (t.isEmpty()) return
            val wall = System.currentTimeMillis()
            val now = SystemClock.uptimeMillis()
            val sky = Replies.windowFor(Replies.topicOf(t))
            if (sky != null) { state.sky = sky; state.skyAt = wall; window.showNow(0f, now) }
            var travel = 0L
            if (Replies.writes(Replies.topicOf(t))) {
                // he picks a spot on the app's wall too, floats over and sprays it
                val dm = resources.displayMetrics
                val w = dm.widthPixels; val h = dm.heightPixels
                val content = Replies.graffitiFor(t)
                val (x, y) = appWall.chooseSpot(content, 1f, 0f, w, h)
                val (hw, _) = appWall.extent(GraffitiLayer.Tag(0, content, 0f, 0f, 0f, 0L, 0), w, h)
                val size = min(w, h) * 0.72f
                val standX = (x + hw + size / w * 0.36f).coerceAtMost(0.85f)
                val standY = y - size / h * 0.06f
                travel = Wanderer.travelMs(wanderer.x, wanderer.y, standX, standY)
                appWall.add(wall0 + wallN++, content, x, y, startDelayMs = travel + 2_000L)
                wanderer.visit(standX, standY, travel + GraffitiLayer.durationFor(content) + 8_000L, now)
            }
            state.lastText = t
            state.textedAt = wall // the wallpaper picks this up when you go back home
            player.hear(t, now, travel)
            sent = t
            text = ""
        }
        Column(modifier.navigationBarsPadding().imePadding().padding(start = 20.dp, end = 84.dp, bottom = 22.dp).widthIn(max = 420.dp)) {
            sent?.let {
                Text("you: $it", color = Dim, fontSize = 13.sp, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic,
                    modifier = Modifier.padding(bottom = 6.dp, start = 4.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.border(1.dp, Dim.copy(alpha = 0.5f), RoundedCornerShape(20.dp)).padding(horizontal = 14.dp, vertical = 9.dp)) {
                Box(Modifier.weight(1f)) {
                    if (text.isEmpty()) Text("text him…", color = Dim, fontSize = 15.sp, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic)
                    BasicTextField(
                        text, { text = it.take(200) }, singleLine = true,
                        textStyle = TextStyle(color = Chalk, fontSize = 15.sp, fontFamily = FontFamily.Serif),
                        cursorBrush = SolidColor(Chalk),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { send() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text("send", color = if (text.isBlank()) Dim else Chalk, fontSize = 14.sp, fontFamily = FontFamily.Serif,
                    fontStyle = FontStyle.Italic, modifier = Modifier.padding(start = 10.dp).clickable { send() })
            }
        }
    }

    @Composable
    private fun Option(text: String, onClick: () -> Unit) {
        Text(text, color = Chalk, fontSize = 14.sp, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic,
            modifier = Modifier.clickable(onClick = onClick).padding(4.dp))
    }

    private fun pinWidget() {
        val m = getSystemService(AppWidgetManager::class.java)
        if (m.isRequestPinAppWidgetSupported) m.requestPinAppWidget(ComponentName(this, VeravWidget::class.java), null, null)
    }

    private fun setWallpaper() {
        startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
            WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(this, VeravWallpaper::class.java)))
    }
}

/** Full-screen, continuously animated Verav. Ticks at 8 fps only while the activity is visible. */
@Composable
private fun Stage(
    player: LivePlayer, wanderer: Wanderer, frames: FrameCache,
    headphones: Headphones, window: RainWindow, graffiti: GraffitiLayer, wantHeadphones: () -> Boolean, sky: () -> Int, running: Boolean,
    onTick: (Long) -> Unit = {},
) {
    var now by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    LaunchedEffect(running) {
        var last = SystemClock.uptimeMillis()
        while (running) {
            delay(STEP_MS)
            val t = SystemClock.uptimeMillis()
            val dt = ((t - last).coerceIn(0, 250)) / 1000f
            wanderer.update(dt, t)
            headphones.update(wantHeadphones(), dt)
            window.sky = sky()
            window.update(t, dt, 1f)
            onTick(t)
            last = t
            now = t
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val size = min(wPx, hPx) * 0.72f // he takes most of the screen, folded or unfolded
        val cx = wanderer.x * wPx
        val cy = wanderer.y * hPx
        val frame = player.frame(now)

        Canvas(
            Modifier.fillMaxSize().pointerInput(Unit) {
                detectTapGestures { p ->
                    val dx = p.x - wanderer.x * this.size.width
                    val dy = p.y - wanderer.y * this.size.height
                    val t = SystemClock.uptimeMillis()
                    if (hypot(dx, dy) < min(this.size.width, this.size.height) * 0.72f * 0.36f) {
                        if (player.poke(t) == Reaction.FLOAT_AWAY) wanderer.floatAway(t)
                    } else {
                        player.glance(dx, dy, t) // he looks where you touched
                    }
                }
            },
        ) {
            drawRect(Brush.radialGradient(listOf(Color.Transparent, Color(0xC0000000)),
                center = Offset(this.size.width / 2, this.size.height * 0.45f), radius = hypot(this.size.width, this.size.height) * 0.62f))
            drawIntoCanvas {
                window.folded = this.size.height > this.size.width * 1.35f
                window.draw(it.nativeCanvas, this.size.width.toInt(), this.size.height.toInt(), 0f, now)
                graffiti.draw(it.nativeCanvas, this.size.width.toInt(), this.size.height.toInt(), 0f, System.currentTimeMillis())
            }
            val bmp = frames[frame].asImageBitmap()
            drawImage(bmp, dstOffset = IntOffset((cx - size / 2).toInt(), (cy - size / 2).toInt()),
                dstSize = IntSize(size.toInt(), size.toInt()))
            drawIntoCanvas { headphones.draw(it.nativeCanvas, frame, cx - size / 2, cy - size / 2, size) }
        }

        player.message(now)?.let { (m, a) ->
            Text(
                m, color = Chalk.copy(alpha = a), fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic,
                fontSize = 17.sp, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.TopCenter)
                    .padding(top = with(density) { (cy - size * 0.45f).coerceAtLeast(60f).toDp() })
                    .widthIn(max = 300.dp),
            )
        }
    }
}
