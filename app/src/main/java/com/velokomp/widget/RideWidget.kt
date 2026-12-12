package com.velokomp.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.velokomp.MainActivity
import com.velokomp.R
import com.velokomp.VeloApp
import com.velokomp.data.Fmt
import com.velokomp.data.PraiseMaker
import com.velokomp.data.Stats
import com.velokomp.service.RideSession

/**
 * Home screen widget. The button opens the app with START or STOP:
 * starting a location recording from an activity is always allowed,
 * and the ride screen then keeps the display on.
 */
class RideWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { manager.updateAppWidget(it, build(context)) }
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, RideWidget::class.java))
            if (ids.isEmpty()) return
            val views = build(context)
            ids.forEach { mgr.updateAppWidget(it, views) }
        }

        private fun build(context: Context): RemoteViews {
            val v = RemoteViews(context.packageName, R.layout.widget_ride)
            val live = RideSession.state.value
            val rides = VeloApp.instance.store.rides.value
            val streak = Stats.streak(rides)
            v.setTextViewText(R.id.w_streak, if (streak > 0) "серия $streak дн." else "")

            if (live.recording) {
                v.setTextViewText(
                    R.id.w_status,
                    when {
                        live.manualPause -> "❚❚ пауза"
                        live.autoPaused -> "● автопауза"
                        else -> "● запись"
                    },
                )
                v.setTextViewText(R.id.w_main, Fmt.duration(live.movingMs))
                v.setTextViewText(R.id.w_sub, "${Fmt.km(live.distanceM)} км · ср. ${Fmt.kmh(live.avgMovingKmh)} км/ч")
                v.setTextViewText(R.id.w_button, "■  Стоп")
                v.setInt(R.id.w_button, "setBackgroundResource", R.drawable.widget_btn_stop)
                v.setTextColor(R.id.w_button, 0xFFFFF4EE.toInt())
                v.setOnClickPendingIntent(R.id.w_button, activityIntent(context, MainActivity.ACTION_STOP, 11))
            } else {
                val (main, sub) = PraiseMaker.widgetLine(rides)
                v.setTextViewText(R.id.w_status, "VeloKomp")
                v.setTextViewText(R.id.w_main, main)
                v.setTextViewText(R.id.w_sub, sub)
                v.setTextViewText(R.id.w_button, "▶  Старт")
                v.setInt(R.id.w_button, "setBackgroundResource", R.drawable.widget_btn_start)
                v.setTextColor(R.id.w_button, context.getColor(R.color.sand_dark))
                v.setOnClickPendingIntent(R.id.w_button, activityIntent(context, MainActivity.ACTION_START, 10))
            }
            v.setOnClickPendingIntent(R.id.widget_root, activityIntent(context, null, 12))
            return v
        }

        private fun activityIntent(context: Context, action: String?, code: Int): PendingIntent {
            val i = Intent(context, MainActivity::class.java).apply {
                this.action = action
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            return PendingIntent.getActivity(
                context, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }
    }
}
