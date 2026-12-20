package com.chanssjin.apptechstamp

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.util.Log
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

/**
 * 앱 전역 기본 예외 처리기.
 * onCreate 바깥(인셋 리스너, WebView 콜백, 다른 스레드 등)에서 처리되지 않은 예외가 나도
 * 스택 트레이스를 저장하고 오류 화면(CrashActivity)을 띄운 뒤 프로세스를 정리한다.
 */
class App : Application() {

    override fun onCreate() {
        super.onCreate()
        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            handleUncaughtException(throwable)
        }
    }

    private fun handleUncaughtException(throwable: Throwable) {
        val now = System.currentTimeMillis()
        val report = buildCrashReport(throwable)

        var shouldShowCrashScreen = true
        try {
            val prefs = getSharedPreferences(CrashActivity.PREFS_NAME, Context.MODE_PRIVATE)
            val lastTime = prefs.getLong(CrashActivity.KEY_LAST_CRASH_TIME, 0L)
            // 오류 화면 자체가 연달아 죽는 경우 무한 재실행을 막는다.
            if (lastTime > 0L && now >= lastTime && now - lastTime < CRASH_LOOP_WINDOW_MS) {
                shouldShowCrashScreen = false
            }
            // 프로세스가 곧 종료되므로 commit()으로 즉시 기록한다.
            prefs.edit()
                .putString(CrashActivity.KEY_LAST_CRASH, report)
                .putLong(CrashActivity.KEY_LAST_CRASH_TIME, now)
                .commit()
        } catch (_: Throwable) {
            // 기록에 실패해도 오류 화면 표시는 시도한다.
        }

        if (shouldShowCrashScreen) {
            try {
                val intent = CrashActivity.createIntent(this, report).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                startActivity(intent)
            } catch (t: Throwable) {
                Log.e(TAG, "Failed to launch CrashActivity", t)
            }
        }

        // 시스템 기본 크래시 다이얼로그·재실행 루프 없이 프로세스를 끝낸다.
        try {
            Process.killProcess(Process.myPid())
        } catch (_: Throwable) {
        }
        exitProcess(10)
    }

    @Suppress("DEPRECATION")
    private fun buildCrashReport(throwable: Throwable): String {
        val buffer = StringWriter()
        try {
            throwable.printStackTrace(PrintWriter(buffer))
        } catch (_: Throwable) {
            buffer.append(throwable.toString())
        }
        val time = try {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.KOREA).format(Date())
        } catch (_: Throwable) {
            ""
        }
        val versionName = try {
            packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
        } catch (_: Throwable) {
            "?"
        }
        return buildString {
            append("발생 시각: ").append(time).append('\n')
            append("기기: ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
            append(" (Android ").append(Build.VERSION.RELEASE)
            append(", API ").append(Build.VERSION.SDK_INT).append(")\n")
            append("앱 버전: ").append(versionName).append('\n')
            append('\n')
            append(buffer.toString())
        }
    }

    companion object {
        private const val TAG = "AppTechStamp"
        private const val CRASH_LOOP_WINDOW_MS = 3_000L
    }
}
