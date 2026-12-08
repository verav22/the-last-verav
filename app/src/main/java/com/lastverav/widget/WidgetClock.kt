package com.lastverav.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import kotlin.random.Random

/**
 * Schedules the next scene change. Uses an inexact RTC alarm (not RTC_WAKEUP): it never wakes
 * the phone, it simply fires the next time the device is awake. No exact-alarm permission needed.
 */
object WidgetClock {
    private fun intent(context: Context) = PendingIntent.getBroadcast(
        context, 1,
        Intent(context, VeravWidget::class.java).setAction(WidgetDirector.ACTION_TICK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun schedule(context: Context, asleep: Boolean) {
        val minutes = if (asleep) Random.nextInt(9, 20) else Random.nextInt(3, 9)
        val am = context.getSystemService(AlarmManager::class.java)
        am.set(AlarmManager.RTC, System.currentTimeMillis() + minutes * 60_000L + Random.nextLong(0, 45_000), intent(context))
    }

    fun cancel(context: Context) = context.getSystemService(AlarmManager::class.java).cancel(intent(context))
}
