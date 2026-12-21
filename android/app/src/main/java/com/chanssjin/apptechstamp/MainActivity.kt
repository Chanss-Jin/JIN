package com.chanssjin.apptechstamp

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.method.ScrollingMovementMethod
import android.util.Log
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

/**
 * 매일 출석체크 스탬프 보드 — 네이티브 WebView 래퍼.
 * GitHub Pages에 올라간 보드(https://chanss-jin.github.io/JIN/)를 불러오고,
 * 앱 열기 링크(intent://, https 외부 링크, 커스텀 스킴)를 설치된 앱/브라우저로 넘긴다.
 */
class MainActivity : Activity() {

    private lateinit var webView: WebView
    private var currentDaySeoul: String = ""
    // 외부 앱/링크를 실제로 띄운 뒤 onResume으로 돌아왔는지 구분해 릴레이 모드에 알린다.
    private var launchedExternalApp = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            webView = WebView(this)
            val root = FrameLayout(this)
            root.setBackgroundColor(Color.parseColor(BG_COLOR))
            root.addView(
                webView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
            // setContentView 이후에 창 설정을 적용해야 일부 삼성/OneUI 기기에서
            // insetsController 접근으로 인한 시작 튕김을 피할 수 있다.
            setContentView(root)

            try { setupWindow() } catch (_: Throwable) {}
            try { applySystemBarInsets(root) } catch (_: Throwable) {}

            try {
                configureWebView()
            } catch (t: Throwable) {
                showStartupError(t)
                return
            }
            try { requestNotificationPermissionIfNeeded() } catch (_: Throwable) {}

            currentDaySeoul = AlarmScheduler.todaySeoul()
            try { AlarmScheduler.rescheduleFromPrefs(this) } catch (_: Throwable) {}

            val restored = savedInstanceState != null && webView.restoreState(savedInstanceState) != null
            if (!restored) {
                webView.loadUrl(START_URL)
            }
        } catch (t: Throwable) {
            // 어떤 이유로든 시작에 실패하면 조용히 죽지 않고 오류 내용을 화면에 보여 준다.
            showStartupError(t)
        }
    }

    private fun showStartupError(t: Throwable) {
        try {
            val details = Log.getStackTraceString(t).ifEmpty { t.toString() }
            val errorView = TextView(this).apply {
                text = "앱을 시작하는 중 문제가 생겼어요.\n\n$details"
                textSize = 12f
                setTextColor(Color.parseColor("#222222"))
                setBackgroundColor(Color.WHITE)
                setPadding(32, 48, 32, 48)
                setTextIsSelectable(true)
                movementMethod = ScrollingMovementMethod()
            }
            val scroll = ScrollView(this).apply {
                setBackgroundColor(Color.WHITE)
                addView(errorView)
            }
            setContentView(scroll)
        } catch (_: Throwable) {
            // 최후의 표시마저 실패하면 더 할 수 있는 일이 없다.
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::webView.isInitialized) {
            try {
                webView.saveState(outState)
            } catch (_: Throwable) {
            }
        }
    }

    override fun onResume() {
        super.onResume()
        try {
            if (::webView.isInitialized) {
                webView.onResume()
            }
            // 앱을 다시 열었을 때 날짜가 바뀌었으면 새 날짜 기준으로 보드를 다시 불러온다.
            val today = AlarmScheduler.todaySeoul()
            if (::webView.isInitialized && today != currentDaySeoul) {
                currentDaySeoul = today
                webView.reload()
            }
            // 외부 앱/링크를 열고 돌아왔을 때만 웹 보드의 릴레이 모드 콜백을 실행한다.
            if (launchedExternalApp) {
                launchedExternalApp = false
                if (::webView.isInitialized) {
                    // onResume 직후 한 프레임 기다렸다가 웹 보드의 릴레이 모드 콜백을 실행한다.
                    webView.postDelayed({
                        try {
                            if (::webView.isInitialized) {
                                webView.evaluateJavascript(
                                    "window.__onAndroidRelayResume && window.__onAndroidRelayResume();",
                                    null
                                )
                            }
                        } catch (_: Throwable) {}
                    }, 150L)
                }
            }
        } catch (_: Throwable) {
            launchedExternalApp = false
        }
    }

    override fun onPause() {
        try {
            if (::webView.isInitialized) {
                webView.onPause()
            }
        } catch (_: Throwable) {
        }
        super.onPause()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    @Suppress("DEPRECATION")
    private fun setupWindow() {
        val bg = Color.parseColor(BG_COLOR)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false)
            val lightBars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(lightBars, lightBars)
        } else {
            window.decorView.systemUiVisibility =
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
    }

    /**
     * Android 11+에서는 edge-to-edge로 그리므로 상태바·내비게이션바·키보드 영역만큼
     * 루트 컨테이너에 여백을 준다. (Android 15의 강제 edge-to-edge도 함께 처리)
     */
    private fun applySystemBarInsets(root: View) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        root.setOnApplyWindowInsetsListener { view, insets ->
            try {
                val bars = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                )
                val ime = insets.getInsets(WindowInsets.Type.ime())
                view.setPadding(
                    bars.left,
                    bars.top,
                    bars.right,
                    maxOf(bars.bottom, ime.bottom)
                )
            } catch (_: Throwable) {
                // 인셋 처리 중 예외가 나도 앱이 죽지 않도록 기본 여백 없이 진행한다.
            }
            insets
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView() {
        webView.setBackgroundColor(Color.parseColor(BG_COLOR))

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            cacheMode = WebSettings.LOAD_NO_CACHE
            loadWithOverviewMode = true
            useWideViewPort = true
            mediaPlaybackRequiresUserGesture = false
            // WebView 전용 표시("; wv", "Version/4.0")를 빼서 일반 Chrome 모바일 UA처럼 보이게 한다.
            // 일부 기기에서 userAgentString이 null을 반환할 수 있으므로 null을 허용한다.
            val ua: String? = userAgentString
            if (ua != null) {
                userAgentString = ua
                    .replace("; wv", "")
                    .replace(" Version/4.0", "")
            }
        }

        webView.addJavascriptInterface(AndroidBridge(this), "AndroidBridge")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url?.toString() ?: return false
                return handleUrl(url)
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                REQUEST_POST_NOTIFICATIONS
            )
        }
    }

    /**
     * @return true면 WebView가 직접 로드하지 않고 우리가 처리했다는 뜻.
     */
    internal fun handleUrl(url: String): Boolean {
        // 보드 자체(GitHub Pages)는 WebView 안에서 연다.
        if (url.startsWith(HOME_PREFIX)) return false

        if (url.startsWith("intent://", ignoreCase = true)) {
            handleIntentUri(url)
            return true
        }

        val uri = try {
            Uri.parse(url)
        } catch (e: Exception) {
            return true
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: ""

        // 외부 http/https 링크(앱링크 브릿지, onelink.me, deepLinkGate 등)는 기본 브라우저/앱으로 넘긴다.
        if (scheme == "http" || scheme == "https") {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, uri))
                launchedExternalApp = true
            } catch (e: Exception) {
                toast(getString(R.string.no_app_to_open))
            }
            return true
        }

        // 픽클 앱 전용 버튼(prompt:...)은 안드로이드 앱에서 동작하지 않는다.
        if (scheme == "prompt") {
            toast(getString(R.string.pickle_only_link))
            return true
        }

        // 커스텀 스킴(monimoapp://, bslink://, seoulhealthcare://, tel:, sms:, mailto: 등)
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE))
            launchedExternalApp = true
        } catch (e: ActivityNotFoundException) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, uri))
                launchedExternalApp = true
            } catch (e2: Exception) {
                toast(getString(R.string.no_app_to_open))
            }
        } catch (e: Exception) {
            toast(getString(R.string.no_app_to_open))
        }
        return true
    }

    private fun handleIntentUri(url: String) {
        val intent: Intent = try {
            Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
        } catch (e: Exception) {
            toast(getString(R.string.no_app_to_open))
            return
        }

        intent.addCategory(Intent.CATEGORY_BROWSABLE)
        intent.component = null
        intent.selector = null

        try {
            startActivity(intent)
            launchedExternalApp = true
            return
        } catch (e: ActivityNotFoundException) {
            // 설치된 앱이 없으면 아래 fallback으로 이어간다.
        } catch (e: Exception) {
            // 잘못된 intent도 아래 fallback으로 이어간다.
        }

        // 1) 브라우저 대체 URL(browser_fallback_url)
        val fallbackUrl = intent.getStringExtra("browser_fallback_url")
        if (!fallbackUrl.isNullOrBlank()) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)))
                launchedExternalApp = true
                return
            } catch (e: Exception) {
                // 다음 fallback 시도
            }
        }

        // 2) 설치된 앱의 런처 인텐트로 바로 열기 (스킴이 맞지 않는 앱용 fallback)
        //    예: 아파트아이(aptip.app)처럼 스킴 실행에 실패해도 패키지가 설치돼 있으면 앱 홈을 연다.
        val pkg = intent.`package`
        if (!pkg.isNullOrBlank()) {
            try {
                val launchIntent = packageManager.getLaunchIntentForPackage(pkg)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(launchIntent)
                    launchedExternalApp = true
                    return
                }
            } catch (e: Exception) {
                // 조회/실행에 실패하면 아래 Play 스토어 fallback으로 이어간다.
            }
        }

        // 3) Play 스토어 설치 페이지
        if (!pkg.isNullOrBlank()) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))
                launchedExternalApp = true
                return
            } catch (e: Exception) {
                try {
                    startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://play.google.com/store/apps/details?id=$pkg")
                        )
                    )
                    launchedExternalApp = true
                    return
                } catch (e2: Exception) {
                    // 아래 토스트로 안내
                }
            }
        }

        toast(getString(R.string.no_app_to_open))
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val START_URL = "https://chanss-jin.github.io/JIN/"
        const val HOME_PREFIX = "https://chanss-jin.github.io/JIN"
        private const val BG_COLOR = "#f6f3ec"
        private const val REQUEST_POST_NOTIFICATIONS = 1001
    }
}
