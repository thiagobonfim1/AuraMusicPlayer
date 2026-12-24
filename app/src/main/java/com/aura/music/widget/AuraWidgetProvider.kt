package com.aura.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.aura.music.MainActivity
import com.aura.music.R
import com.aura.music.playback.AuraPlaybackService

class AuraWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { id ->
            val views = RemoteViews(context.packageName, R.layout.aura_widget).apply {
                setOnClickPendingIntent(R.id.widget_title, activityIntent(context, id))
                setOnClickPendingIntent(R.id.widget_play, serviceIntent(context, AuraPlaybackService.ACTION_WIDGET_TOGGLE, id * 10 + 1))
                setOnClickPendingIntent(R.id.widget_previous, serviceIntent(context, AuraPlaybackService.ACTION_WIDGET_PREVIOUS, id * 10 + 2))
                setOnClickPendingIntent(R.id.widget_next, serviceIntent(context, AuraPlaybackService.ACTION_WIDGET_NEXT, id * 10 + 3))
            }
            manager.updateAppWidget(id, views)
        }
    }

    companion object {
        private fun activityIntent(context: Context, requestCode: Int) = PendingIntent.getActivity(
            context, requestCode, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        private fun serviceIntent(context: Context, action: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, AuraPlaybackService::class.java).setAction(action)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return PendingIntent.getService(context, requestCode, intent, flags)
        }

        fun refresh(context: Context, title: String, artist: String, isPlaying: Boolean = false) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, AuraWidgetProvider::class.java))
            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.aura_widget).apply {
                    setTextViewText(R.id.widget_title, title)
                    setTextViewText(R.id.widget_artist, artist)
                    setImageViewResource(
                        R.id.widget_play,
                        if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
                    )
                    setContentDescription(R.id.widget_play, if (isPlaying) "Pausar" else "Reproduzir")
                }
                manager.updateAppWidget(id, views)
            }
        }
    }
}
