package com.chanssjin.apptechstamp

import android.app.Activity
import android.content.Context
import android.webkit.JavascriptInterface

/**
 * index.html의 window.AndroidBridge.
 * 오늘 걸음수 리워드 완료 여부(steps_done:YYYY-MM-DD)와 밤 알림 시간을 네이티브에 동기화하고,
 * 웹에서 사용자 제스처 없이도 외부 앱/링크를 바로 열 수 있게 한다.
 */
class AndroidBridge(private val activity: Activity) {

    private val appContext: Context = activity.applicationContext

    /**
     * JS에서 호출하면 WebView의 shouldOverrideUrlLoading(비제스처 이동 차단)을 거치지 않고
     * MainActivity.handleUrl로 바로 외부 앱/브라우저를 연다.
     */
    @JavascriptInterface
    fun openExternalUrl(url: String) {
        val target = url.trim()
        if (target.isEmpty()) return
        activity.runOnUiThread {
            try {
                activity.handleUrl(target)
            } catch (_: Throwable) {}
        }
    }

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
