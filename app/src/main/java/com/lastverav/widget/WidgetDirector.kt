package com.lastverav.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.view.View
import android.widget.RemoteViews
import com.lastverav.R
import com.lastverav.anim.Scene
import com.lastverav.life.Brain
import com.lastverav.life.Reaction
import com.lastverav.life.VeravState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object WidgetDirector {
    const val ACTION_TICK = "com.lastverav.action.TICK"
    const val ACTION_POKE = "com.lastverav.action.POKE"
    const val ACTION_SETTINGS = "com.lastverav.action.SETTINGS"

    /** 320 steps × 125 ms = 40 s before the launcher loops the scene. */
    private const val MAX_STEPS = 320
    private const val MESSAGE_MS = 7_000L

    enum class Reason { REFRESH, TICK, POKE }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Mutex()

    fun run(context: Context, pending: BroadcastReceiver.PendingResult, reason: Reason) {
        val app = context.applicationContext
        scope.launch {
            try {
                val hideMessageOn = lock.withLock { update(app, reason) }
                if (hideMessageOn != null) {
                    delay(MESSAGE_MS)
                    // Partial update: hides the text without restarting the flipper.
                    val hide = RemoteViews(app.packageName, R.layout.widget_verav)
                    hide.setViewVisibility(R.id.message, View.GONE)
                    AppWidgetManager.getInstance(app).partiallyUpdateAppWidget(hideMessageOn, hide)
                }
            } finally {
                pending.finish()
            }
        }
    }

    /** Ask the widget to redraw after a settings change in the companion app. */
    fun notifySettingsChanged(context: Context) {
        context.sendBroadcast(Intent(context, VeravWidget::class.java).setAction(ACTION_SETTINGS))
    }

    /** Returns the widget ids whose message must be hidden later, or null. */
    private fun update(context: Context, reason: Reason): IntArray? {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, VeravWidget::class.java))
        val state = VeravState.of(context)
        if (ids.isEmpty()) { WidgetClock.cancel(context); return null }

        val screenOn = context.getSystemService(PowerManager::class.java).isInteractive
        if (reason == Reason.TICK && !screenOn) {
            // Nobody is looking. Don't spend anything; try again later.
            WidgetClock.schedule(context, state.asleep)
            return null
        }

        val brain = Brain(state)
        val scene: Scene = when (reason) {
            Reason.POKE -> {
                val (reaction, s) = brain.poke()
                if (reaction == Reaction.IGNORE || s == null) return null // he ignores you. the scene keeps playing.
                s
            }
            else -> brain.nextScene()
        }

        manager.updateAppWidget(ids, build(context, scene, state))
        WidgetClock.schedule(context, state.asleep)

        return if (scene.message != null) ids else null
    }

    private fun build(context: Context, scene: Scene, state: VeravState): RemoteViews {
        val rv = RemoteViews(context.packageName, R.layout.widget_verav)
        rv.setInt(
            android.R.id.background, "setBackgroundResource",
            if (state.clearBackground) R.drawable.widget_bg_clear else R.drawable.widget_bg_dark,
        )
        rv.removeAllViews(R.id.flipper)
        for (frame in scene.steps(MAX_STEPS)) {
            val child = RemoteViews(context.packageName, R.layout.widget_frame)
            child.setImageViewResource(R.id.frame, frame)
            rv.addView(R.id.flipper, child)
        }
        if (scene.message != null) {
            rv.setTextViewText(R.id.message, scene.message)
            rv.setViewVisibility(R.id.message, View.VISIBLE)
        } else {
            rv.setViewVisibility(R.id.message, View.GONE)
        }
        val poke = PendingIntent.getBroadcast(
            context, 2,
            Intent(context, VeravWidget::class.java).setAction(ACTION_POKE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        rv.setOnClickPendingIntent(android.R.id.background, poke)
        return rv
    }
}
