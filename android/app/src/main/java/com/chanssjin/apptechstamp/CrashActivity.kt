package com.chanssjin.apptechstamp

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * 처리되지 않은 예외가 발생했을 때 보여 주는 오류 화면.
 * 전체 스택 트레이스를 선택·복사할 수 있고, "다시 시도"로 MainActivity를 다시 연다.
 */
class CrashActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val errorText = intent.getStringExtra(EXTRA_ERROR)
            ?: readSavedCrash()
            ?: "알 수 없는 오류예요. 앱을 다시 열어 주세요."

        val pad = dp(20)

        val title = TextView(this).apply {
            text = "앱 실행 중 오류가 발생했어요"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#222222"))
        }

        val hint = TextView(this).apply {
            text = "아래 내용을 복사해 보내 주시면 원인을 찾는 데 큰 도움이 돼요."
            textSize = 13f
            setTextColor(Color.parseColor("#666666"))
        }

        val traceView = TextView(this).apply {
            text = errorText
            textSize = 11f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#222222"))
            setTextIsSelectable(true)
            setPadding(0, dp(8), 0, dp(8))
        }

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.WHITE)
            isFillViewport = true
            addView(
                traceView,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }

        val retryButton = Button(this).apply {
            text = "다시 시도"
            setOnClickListener { retry() }
        }

        val copyButton = Button(this).apply {
            text = "오류 내용 복사"
            setOnClickListener { copyToClipboard(errorText) }
        }

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                copyButton,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(8)
                }
            )
            addView(
                retryButton,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(pad, pad + dp(24), pad, pad)
            addView(
                title,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
            addView(
                hint,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(6)
                    bottomMargin = dp(8)
                }
            )
            addView(
                scroll,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            )
            addView(
                buttonRow,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(12)
                }
            )
        }

        setContentView(root)
    }

    private fun readSavedCrash(): String? {
        return try {
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getString(KEY_LAST_CRASH, null)
        } catch (_: Throwable) {
            null
        }
    }

    private fun copyToClipboard(text: String) {
        try {
            val manager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            manager.setPrimaryClip(ClipData.newPlainText("오류 내용", text))
            Toast.makeText(this, "오류 내용을 복사했어요", Toast.LENGTH_SHORT).show()
        } catch (_: Throwable) {
            Toast.makeText(this, "복사하지 못했어요. 내용을 길게 눌러 선택해 주세요.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun retry() {
        try {
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit().remove(KEY_LAST_CRASH).apply()
        } catch (_: Throwable) {
        }
        try {
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
            )
        } catch (_: Throwable) {
        }
        finish()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val PREFS_NAME = "crash_prefs"
        const val KEY_LAST_CRASH = "last_crash"
        const val KEY_LAST_CRASH_TIME = "last_crash_time"
        const val EXTRA_ERROR = "error"

        fun createIntent(context: Context, error: String): Intent =
            Intent(context, CrashActivity::class.java).putExtra(EXTRA_ERROR, error)
    }
}
