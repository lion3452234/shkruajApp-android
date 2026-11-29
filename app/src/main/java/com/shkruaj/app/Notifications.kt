package com.shkruaj.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

const val EXTRA_CHAT = "chat"

object Notifications {
    const val SERVICE_ID = 1
    private const val MESSAGES = "messages"
    private const val SERVICE = "service"

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)

    fun createChannels(context: Context) {
        manager(context).createNotificationChannel(
            NotificationChannel(MESSAGES, tr("Nachrichten"), NotificationManager.IMPORTANCE_HIGH))
        manager(context).createNotificationChannel(
            NotificationChannel(SERVICE, tr("Hintergrundverbindung"), NotificationManager.IMPORTANCE_MIN))
    }

    private fun openApp(context: Context, chatId: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (chatId != null) intent.putExtra(EXTRA_CHAT, chatId)
        return PendingIntent.getActivity(context, chatId?.hashCode() ?: 0, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    fun service(context: Context): Notification = Notification.Builder(context, SERVICE)
        .setSmallIcon(R.drawable.ic_notify)
        .setContentTitle(tr("shkruajApp ist bereit"))
        .setContentText(tr("Wartet auf neue Nachrichten"))
        .setContentIntent(openApp(context, null))
        .setOngoing(true)
        .build()

    fun message(context: Context, chatId: String, title: String, text: String) {
        val notification = Notification.Builder(context, MESSAGES)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setCategory(Notification.CATEGORY_MESSAGE)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(openApp(context, chatId))
            .setAutoCancel(true)
            .build()
        manager(context).notify(chatId, 2, notification)
    }

    fun cancel(context: Context, chatId: String) = manager(context).cancel(chatId, 2)
}
