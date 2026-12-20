package com.chanssjin.apptechstamp

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build

/**
 * 매일 밤 알림 시각에 울리는 리시버.
 * 오늘 걸음수 리워드(steps_done:YYYY-MM-DD)가 아직 완료 전이면 알림을 띄우고,
 * 완료 여부와 상관없이 다음 날 알림을 다시 예약한다.
 */
class StepsAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(AlarmScheduler.PREFS_NAME, Context.MODE_PRIVATE)
        val today = AlarmScheduler.todaySeoul()
        val done = prefs.getBoolean("steps_done_$today", false)

        if (!done) {
            showReminderNotification(appContext)
        }

        // 내일 같은 시각에 다시 울리도록 항상 재예약
        AlarmScheduler.scheduleNext(appContext, AlarmScheduler.getAlarmTime(prefs))
    }

    companion object {
        const val CHANNEL_ID = "steps_reminder"
        private const val NOTIFICATION_ID = 2200
        private const val NOTIFICATION_REQUEST_CODE = 2201

        /** 알림 권한이 있으면 지금 바로 밤 알림과 같은 리마인더 알림을 띄운다. */
        @JvmStatic
        fun showReminderNotification(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                return
            }

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.alarm_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.alarm_channel_desc)
                enableVibration(true)
                enableLights(true)
            }
            manager.createNotificationChannel(channel)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val contentIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_REQUEST_CODE,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val text = context.getString(R.string.alarm_notification_text)
            val notification = Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_stamp)
                .setContentTitle(context.getString(R.string.alarm_notification_title))
                .setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text))
                .setColor(Color.parseColor("#e04f33"))
                .setAutoCancel(true)
                .setContentIntent(contentIntent)
                .setCategory(Notification.CATEGORY_REMINDER)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .build()

            manager.notify(NOTIFICATION_ID, notification)
        }
    }
}
