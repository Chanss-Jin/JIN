package com.chanssjin.apptechstamp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.webkit.JavascriptInterface
import android.widget.Toast

/**
 * index.html의 window.AndroidBridge.
 * 오늘 걸음수 리워드 완료 여부(steps_done:YYYY-MM-DD)와 밤 알림 시간을 네이티브에 동기화하고,
 * 웹에서 사용자 제스처 없이도 외부 앱/링크를 바로 열 수 있게 한다.
 */
class AndroidBridge(private val activity: MainActivity) {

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

    /**
     * 보드의 '🔔 알림 테스트' 버튼에서 호출한다.
     * 알림 권한이 없으면 요청하고, 있으면 밤 알림과 같은 리마인더 알림을 즉시 띄운다.
     */
    @JavascriptInterface
    fun sendTestStepsNotification() {
        activity.runOnUiThread {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    activity.requestPermissions(
                        arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                        1001
                    )
                    Toast.makeText(
                        activity,
                        "알림 권한을 허용한 뒤 다시 눌러 주세요",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@runOnUiThread
                }
                StepsAlarmReceiver.showReminderNotification(activity.applicationContext)
                Toast.makeText(activity, "테스트 알림을 보냈어요!", Toast.LENGTH_SHORT).show()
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
