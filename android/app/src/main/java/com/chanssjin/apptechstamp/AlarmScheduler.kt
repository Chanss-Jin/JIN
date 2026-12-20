package com.chanssjin.apptechstamp

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * 매일 밤(기본 22:00, KST) 걸음수 리워드 알림 예약을 관리한다.
 */
object AlarmScheduler {
    const val PREFS_NAME = "apptech_stamp_prefs"
    const val KEY_ALARM_TIME = "alarm_time"
    const val ACTION_STEPS_ALARM = "com.chanssjin.apptechstamp.action.STEPS_ALARM"
    const val DEFAULT_ALARM_TIME = "22:00"

    private const val ALARM_REQUEST_CODE = 2200
    private const val SHOW_REQUEST_CODE = 2202
    private val KST: TimeZone = TimeZone.getTimeZone("Asia/Seoul")
    private val TIME_PATTERN = Regex("^([01]?\\d|2[0-3]):([0-5]\\d)$")

    /** Asia/Seoul 기준 오늘 날짜(yyyy-MM-dd). */
    fun todaySeoul(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fmt.timeZone = KST
        return fmt.format(Date())
    }

    /** "HH:mm" 형식이 아니면 기본값(22:00)으로 되돌린다. */
    fun normalizeAlarmTime(raw: String?): String {
        val text = raw?.trim() ?: return DEFAULT_ALARM_TIME
        val match = TIME_PATTERN.matchEntire(text) ?: return DEFAULT_ALARM_TIME
        val hour = match.groupValues[1].toInt()
        val minute = match.groupValues[2].toInt()
        return String.format(Locale.US, "%02d:%02d", hour, minute)
    }

    fun getAlarmTime(prefs: SharedPreferences): String =
        normalizeAlarmTime(prefs.getString(KEY_ALARM_TIME, DEFAULT_ALARM_TIME))

    fun rescheduleFromPrefs(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        scheduleNext(context, getAlarmTime(prefs))
    }

    /** 지금 이후 가장 가까운 알림 시각(오늘 또는 내일)으로 한 번 예약한다. */
    fun scheduleNext(context: Context, alarmTime: String) {
        val normalized = normalizeAlarmTime(alarmTime)
        val hour = normalized.substring(0, 2).toInt()
        val minute = normalized.substring(3, 5).toInt()

        val now = System.currentTimeMillis()
        val trigger = Calendar.getInstance(KST).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now + 1000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            Intent(context, StepsAlarmReceiver::class.java).setAction(ACTION_STEPS_ALARM),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 알람 시계처럼 정각에 정확히 울리도록 setAlarmClock을 우선 사용한다.
        // 상태바에 알람 아이콘이 표시되고 Doze/배터리 최적화에 밀리지 않는다.
        val showIntent = PendingIntent.getActivity(
            context,
            SHOW_REQUEST_CODE,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            alarmManager.setAlarmClock(
                AlarmManager.AlarmClockInfo(trigger.timeInMillis, showIntent),
                pendingIntent
            )
            return
        } catch (e: SecurityException) {
            // 정확한 알람 권한이 없으면 아래 정확/일반 알람으로 대체
        }

        val canScheduleExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                alarmManager.canScheduleExactAlarms()
            } catch (e: Exception) {
                false
            }
        } else {
            true
        }

        if (canScheduleExact) {
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    trigger.timeInMillis,
                    pendingIntent
                )
                return
            } catch (e: SecurityException) {
                // 정확한 알람 권한이 없으면 아래 일반 알람으로 대체
            }
        }
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            trigger.timeInMillis,
            pendingIntent
        )
    }
}
