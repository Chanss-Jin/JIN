package com.chanssjin.apptechstamp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 재부팅/앱 업데이트 후에는 예약된 알람이 사라지므로 다시 예약한다.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON" -> {
                AlarmScheduler.rescheduleFromPrefs(context.applicationContext)
            }
        }
    }
}
