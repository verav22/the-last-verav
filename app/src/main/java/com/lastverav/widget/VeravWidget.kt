package com.lastverav.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * The home-screen widget.
 *
 * How it is animated: the widget layout is a ViewFlipper whose children are the frames of a
 * 15–40 s "scene". The launcher flips through them by itself every 125 ms, so the creature
 * really moves on the home screen without this app running, and only while the widget is visible.
 * Every few minutes (inexact, non-wakeup alarm) or when tapped, a new scene is composed and sent.
 */
class VeravWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetDirector.run(context, goAsync(), WidgetDirector.Reason.REFRESH)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, newOptions: Bundle) {
        // Resized, or moved between the cover and inner display: re-send so the frames fit.
        WidgetDirector.run(context, goAsync(), WidgetDirector.Reason.REFRESH)
    }

    override fun onEnabled(context: Context) = WidgetClock.schedule(context, asleep = false)

    override fun onDisabled(context: Context) = WidgetClock.cancel(context)

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            WidgetDirector.ACTION_TICK -> WidgetDirector.run(context, goAsync(), WidgetDirector.Reason.TICK)
            WidgetDirector.ACTION_POKE -> WidgetDirector.run(context, goAsync(), WidgetDirector.Reason.POKE)
            WidgetDirector.ACTION_SETTINGS -> WidgetDirector.run(context, goAsync(), WidgetDirector.Reason.REFRESH)
            else -> super.onReceive(context, intent)
        }
    }
}
