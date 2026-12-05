package com.newtermux.chat

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.newtermux.look.LookSettings
import com.termux.R

/** Notifications for chats while NewTermux is not on screen: Claude finished or needs an answer. */
object ChatAlerts {
    const val EXTRA_CHAT = "com.newtermux.chat_id"
    private const val CHANNEL = "newtermux_chat"

    /** Set by TermuxActivity onStart/onStop. */
    @Volatile
    @JvmStatic
    var appVisible = false

    private fun manager(ctx: Context) = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun notificationId(chatId: String) = 0x4E540000 or (chatId.hashCode() and 0xFFFF)

    fun notify(ctx: Context, chat: ChatSession, title: String, text: String) {
        if (appVisible || !LookSettings.chatNotify(ctx)) return
        runCatching {
            val nm = manager(ctx)
            if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL, "Claude chats", NotificationManager.IMPORTANCE_HIGH))
            }
            val open = Intent().setClassName(ctx, "com.termux.app.TermuxActivity")
                .putExtra(EXTRA_CHAT, chat.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
            val pi = PendingIntent.getActivity(ctx, notificationId(chat.id), open, flags)
            @Suppress("DEPRECATION")
            val b = if (Build.VERSION.SDK_INT >= 26) android.app.Notification.Builder(ctx, CHANNEL) else android.app.Notification.Builder(ctx)
            b.setSmallIcon(R.drawable.ic_service_notification)
                .setContentTitle(title)
                .setContentText(text.take(200))
                .setStyle(android.app.Notification.BigTextStyle().bigText(text.take(600)))
                .setContentIntent(pi)
                .setAutoCancel(true)
                // Own group per chat: Android would otherwise bundle it with the Termux service
                // notification, and a tap on that bundle opens the app without this chat.
                .setGroup("newtermux_chat_" + chat.id)
            if (Build.VERSION.SDK_INT < 26) {
                @Suppress("DEPRECATION")
                b.setPriority(android.app.Notification.PRIORITY_HIGH).setDefaults(android.app.Notification.DEFAULT_ALL)
            }
            nm.notify(notificationId(chat.id), b.build())
        }
    }

    @JvmStatic
    fun cancel(ctx: Context, chatId: String) {
        runCatching { manager(ctx).cancel(notificationId(chatId)) }
    }
}
