package com.chanssjin.apptechstamp

import android.content.Context
import android.webkit.JavascriptInterface

/**
 * index.html의 window.AndroidBridge.
 * 오늘 걸음수 리워드 완료 여부(steps_done:YYYY-MM-DD)와 밤 알림 시간을 네이티브에 동기화한다.
 */
class AndroidBridge(context: Context) {

    private val appContext: Context = context.applicationContext

    @JavascriptInterface
    fun isAndroidApp(): Boolean = true

    @JavascriptInterface
    fun syncStepsStatus(dateStr: String, done: Boolean, alarmTime: String) {
        val prefs = appContext.getSharedPreferences(AlarmScheduler.PREFS_NAME, Context.MODE_PRIVATE)
        val time = AlarmScheduler.normalizeAlarmTime(alarmTime)
        val editor = prefs.edit().putString(AlarmScheduler.KEY_ALARM_TIME, time)

        val date = dateStr.trim()
        if (DATE_PATTERN.matches(date)) {
            editor.putBoolean("steps_done_$date", done)
        }
        editor.apply()

        AlarmScheduler.scheduleNext(appContext, time)
    }

    companion object {
        private val DATE_PATTERN = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    }
}
