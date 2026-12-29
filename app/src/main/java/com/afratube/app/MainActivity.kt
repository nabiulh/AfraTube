package com.afratube.app

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.app.PictureInPictureParams
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.util.Rational
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var prefs: PrefsManager
    private lateinit var rootLayout: FrameLayout
    private lateinit var webView: WebView
    private lateinit var progressBar: ProgressBar
    private lateinit var splashOverlay: LinearLayout
    private lateinit var errorOverlay: LinearLayout
    private lateinit var fullscreenContainer: FrameLayout

    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    private var isVideoActive = false
    private var backPressedAt = 0L
    private var splashDismissed = false
    private var twoFingerDownAt = 0L
    private var settingsTriggeredByTouch = false

    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installCrashScreenHandler()

        try {
            prefs = PrefsManager(this)
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

            buildUi()
            applyDarkSystemBars()
            configureWebView()

            val startUrl = resolveIntentUrl(intent) ?: defaultHomeUrl()
            handleSpecialAction(intent)
            webView.loadUrl(startUrl)

            // Safety fallback so splash never stays stuck on slow networks
            handler.postDelayed({ dismissSplash() }, 4500L)

            if (!prefs.hintShown) {
                prefs.hintShown = true
                handler.postDelayed({
                    Toast.makeText(
                        this,
                        "টিপ: Settings খুলতে স্ক্রিনে ২ আঙুলে ট্যাপ করুন বা অ্যাপ আইকন লং-প্রেস করুন",
                        Toast.LENGTH_LONG
                    ).show()
                }, 2200L)
            }
        } catch (t: Throwable) {
            showCrashScreen(t)
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent == null) return
        if (handleSpecialAction(intent)) return
        resolveIntentUrl(intent)?.let { webView.loadUrl(it) }
    }

    private fun handleSpecialAction(intent: Intent?): Boolean {
        return when (intent?.action) {
            ACTION_SETTINGS -> {
                handler.postDelayed({ showSettingsDialog() }, 300L)
                true
            }
            ACTION_OPEN_TITANIUM -> {
                openInTitaniumBrowser(webView.url ?: HOME_URL_MOBILE)
                true
            }
            else -> false
        }
    }

    private fun resolveIntentUrl(intent: Intent?): String? {
        val data = intent?.data ?: return null
        val url = data.toString()
        return if (url.startsWith("https://") || url.startsWith("http://")) url else null
    }

    private fun defaultHomeUrl(): String {
        return if (prefs.desktopModeEnabled) HOME_URL_DESKTOP else HOME_URL_MOBILE
    }

    private fun buildUi() {
        rootLayout = FrameLayout(this).apply {
            setBackgroundColor(COLOR_BG)
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        webView = WebView(this).apply {
            setBackgroundColor(COLOR_BG)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        rootLayout.addView(webView)

        // Thin 2dp crimson loading bar (hidden once page finishes loading)
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            visibility = View.GONE
            progressDrawable?.setColorFilter(COLOR_ACCENT, android.graphics.PorterDuff.Mode.SRC_IN)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dp(3),
                Gravity.TOP
            )
        }
        rootLayout.addView(progressBar)

        // Fullscreen container for landscape video playback
        fullscreenContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        rootLayout.addView(fullscreenContainer)

        // Sleek native dark splash overlay
        splashOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(COLOR_BG)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )

            val icon = ImageView(this@MainActivity).apply {
                setImageResource(R.mipmap.ic_launcher)
                layoutParams = LinearLayout.LayoutParams(dp(84), dp(84))
            }
            addView(icon)

            val title = TextView(this@MainActivity).apply {
                text = "AfraTube"
                setTextColor(Color.WHITE)
                textSize = 24f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(14) }
            }
            addView(title)
        }
        rootLayout.addView(splashOverlay)

        // Offline / error overlay
        errorOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(COLOR_BG)
            visibility = View.GONE
            setPadding(dp(28), dp(28), dp(28), dp(28))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )

            val title = TextView(this@MainActivity).apply {
                text = "সংযোগ পাওয়া যাচ্ছে না"
                setTextColor(Color.WHITE)
                textSize = 20f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            }
            addView(title)

            val desc = TextView(this@MainActivity).apply {
                text = "ইন্টারনেট সংযোগ চেক করে আবার চেষ্টা করুন।"
                setTextColor(Color.parseColor("#B0B0B0"))
                textSize = 14f
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(8)
                    bottomMargin = dp(20)
                }
            }
            addView(desc)

            val retryBtn = makePillButton("আবার চেষ্টা করুন", COLOR_ACCENT).apply {
                setOnClickListener {
                    errorOverlay.visibility = View.GONE
                    webView.reload()
                }
            }
            addView(
                retryBtn,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }
        rootLayout.addView(errorOverlay)

        setContentView(rootLayout)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView() {
        val cookieManager = CookieManager.getInstance()
        cookieManager.setAcceptCookie(true)
        cookieManager.setAcceptThirdPartyCookies(webView, true)

        with(webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = false
            displayZoomControls = false
            setSupportZoom(false)
            allowFileAccess = true
            allowContentAccess = true
            javaScriptCanOpenWindowsAutomatically = true
            cacheMode = WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            userAgentString = if (prefs.desktopModeEnabled) UA_DESKTOP else UA_MOBILE
        }

        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false

        webView.setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            try {
                val request = DownloadManager.Request(Uri.parse(url)).apply {
                    setMimeType(mimetype)
                    addRequestHeader("User-Agent", userAgent)
                    addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url))
                    val filename = URLUtil.guessFileName(url, contentDisposition, mimetype)
                    setTitle(filename)
                    setDescription("Downloading via AfraTube")
                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename)
                }
                val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                dm.enqueue(request)
                Toast.makeText(this, "ডাউনলোড শুরু হয়েছে", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "ডাউনলোড শুরু করা যায়নি", Toast.LENGTH_SHORT).show()
            }
        })

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return false
                val scheme = uri.scheme?.lowercase() ?: return false

                if (scheme == "http" || scheme == "https") {
                    val host = uri.host?.lowercase() ?: ""
                    if (isAllowedInAppHost(host)) {
                        return false
                    }
                    // Open external non-YouTube/non-Google links in Titanium (or default browser)
                    openExternal(uri.toString())
                    return true
                }

                // Ignore intent:// "Open in YouTube App" redirects so the user stays in AfraTube
                if (scheme == "intent" || scheme == "vnd.youtube") {
                    return true
                }

                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                    true
                } catch (_: Exception) {
                    true
                }
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                errorOverlay.visibility = View.GONE
                progressBar.visibility = View.VISIBLE
                isVideoActive = url?.contains("/watch") == true || url?.contains("/shorts/") == true
                injectScripts()
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                progressBar.visibility = View.GONE
                injectScripts()
                dismissSplash()
                CookieManager.getInstance().flush()
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    dismissSplash()
                    errorOverlay.visibility = View.VISIBLE
                }
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progressBar.progress = newProgress
                if (newProgress >= 100) {
                    progressBar.visibility = View.GONE
                } else {
                    progressBar.visibility = View.VISIBLE
                }
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (customView != null) {
                    callback?.onCustomViewHidden()
                    return
                }
                customView = view
                customViewCallback = callback
                isVideoActive = true

                webView.visibility = View.GONE
                fullscreenContainer.addView(
                    view,
                    FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT
                    )
                )
                fullscreenContainer.visibility = View.VISIBLE
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                setImmersiveMode(true)
            }

            override fun onHideCustomView() {
                if (customView == null) return
                fullscreenContainer.removeView(customView)
                fullscreenContainer.visibility = View.GONE
                customView = null
                customViewCallback?.onCustomViewHidden()
                customViewCallback = null
                webView.visibility = View.VISIBLE
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                setImmersiveMode(false)
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback
                return try {
                    val intent = fileChooserParams?.createIntent() ?: return false
                    startActivityForResult(intent, REQ_FILE_CHOOSER)
                    true
                } catch (_: Exception) {
                    this@MainActivity.filePathCallback = null
                    false
                }
            }
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        // Two-finger quick tap anywhere opens AfraTube native Settings without cluttering the UI
        when (ev.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (ev.pointerCount == 2) {
                    twoFingerDownAt = System.currentTimeMillis()
                    settingsTriggeredByTouch = false
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                if (ev.pointerCount == 2 && !settingsTriggeredByTouch) {
                    val held = System.currentTimeMillis() - twoFingerDownAt
                    if (held in 40..380) {
                        settingsTriggeredByTouch = true
                        showSettingsDialog()
                        return true
                    }
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun isAllowedInAppHost(host: String): Boolean {
        return host == "youtube.com" ||
            host.endsWith(".youtube.com") ||
            host == "youtu.be" ||
            host == "accounts.google.com" ||
            host.endsWith(".google.com") ||
            host.endsWith(".gstatic.com") ||
            host.endsWith(".googleapis.com") ||
            host.endsWith(".googlevideo.com") ||
            host.endsWith(".ytimg.com")
    }

    private fun injectScripts() {
        webView.evaluateJavascript(UserScripts.BASE_NATIVE_CSS_JS, null)
        if (prefs.backgroundPlayEnabled) {
            webView.evaluateJavascript(UserScripts.BACKGROUND_PLAY_JS, null)
        }
        if (prefs.adHelperEnabled) {
            webView.evaluateJavascript(UserScripts.AD_HELPER_JS, null)
        }
        if (prefs.hideShortsEnabled) {
            webView.evaluateJavascript(UserScripts.HIDE_SHORTS_JS, null)
        }
        val custom = UserScripts.wrapCustomScript(prefs.customScript)
        if (custom.isNotEmpty()) {
            webView.evaluateJavascript(custom, null)
        }
    }

    private fun dismissSplash() {
        if (splashDismissed) return
        splashDismissed = true
        splashOverlay.animate()
            .alpha(0f)
            .setDuration(260L)
            .withEndAction { splashOverlay.visibility = View.GONE }
            .start()
    }

    private fun applyDarkSystemBars() {
        try {
            window.statusBarColor = COLOR_BG
            window.navigationBarColor = COLOR_BG
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.decorView.post {
                    try {
                        window.insetsController?.setSystemBarsAppearance(
                            0,
                            WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                        )
                    } catch (_: Throwable) {}
                }
            }
        } catch (_: Throwable) {}
    }

    private fun installCrashScreenHandler() {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                runOnUiThread { showCrashScreen(throwable) }
            } catch (_: Throwable) {
                prev?.uncaughtException(thread, throwable)
            }
        }
    }

    private fun showCrashScreen(t: Throwable) {
        val stack = android.util.Log.getStackTraceString(t)
        val scroll = ScrollView(this).apply { setBackgroundColor(COLOR_BG) }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(28))
        }
        box.addView(TextView(this).apply {
            text = "AfraTube Error"
            setTextColor(COLOR_ACCENT)
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
        })
        box.addView(TextView(this).apply {
            text = stack.ifBlank { t.toString() }
            setTextColor(Color.parseColor("#E0E0E0"))
            textSize = 12f
            setTextIsSelectable(true)
            setPadding(0, dp(12), 0, dp(16))
        })
        box.addView(makePillButton("Titanium Browser-এ খুলুন", COLOR_ACCENT).apply {
            setOnClickListener { openInTitaniumBrowser(HOME_URL_MOBILE) }
        })
        scroll.addView(box)
        setContentView(scroll)
    }

    private fun setImmersiveMode(enabled: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val controller = window.insetsController ?: return
            if (enabled) {
                controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = if (enabled) {
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            } else {
                View.SYSTEM_UI_FLAG_VISIBLE
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && (isVideoActive || customView != null)) {
            try {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            } catch (_: Exception) {
                // Ignore if device disables PiP
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration?
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        if (::progressBar.isInitialized) {
            progressBar.visibility = if (isInPictureInPictureMode) View.GONE else progressBar.visibility
        }
    }

    private fun showSettingsDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_SURFACE)
            setPadding(dp(20), dp(18), dp(20), dp(18))
        }

        val adCheck = makeCheckBox("Ad-Skip & Ad Hider", prefs.adHelperEnabled)
        val shortsCheck = makeCheckBox("Hide Shorts", prefs.hideShortsEnabled)
        val bgCheck = makeCheckBox("Background Play Hook", prefs.backgroundPlayEnabled)
        val desktopCheck = makeCheckBox("Desktop Mode", prefs.desktopModeEnabled)

        container.addView(adCheck)
        container.addView(shortsCheck)
        container.addView(bgCheck)
        container.addView(desktopCheck)

        val scriptLabel = TextView(this).apply {
            text = "Custom Userscript (JavaScript):"
            setTextColor(Color.parseColor("#CCCCCC"))
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(12)
                bottomMargin = dp(6)
            }
        }
        container.addView(scriptLabel)

        val scriptInput = EditText(this).apply {
            setText(prefs.customScript)
            hint = "// এখানে আপনার কাস্টম JS কোড লিখুন"
            setHintTextColor(Color.parseColor("#777777"))
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#121212"))
            textSize = 13f
            minLines = 3
            maxLines = 6
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        container.addView(scriptInput)

        val openTitaniumBtn = makePillButton("Titanium Browser-এ খুলুন", COLOR_BTN_DARK).apply {
            setOnClickListener {
                openInTitaniumBrowser(webView.url ?: defaultHomeUrl())
            }
        }
        container.addView(
            openTitaniumBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        )

        val clearCacheBtn = makePillButton("ক্যাশ পরিষ্কার ও রিলোড", COLOR_BTN_DARK).apply {
            setOnClickListener {
                webView.clearCache(true)
                webView.reload()
                Toast.makeText(this@MainActivity, "ক্যাশ পরিষ্কার হয়েছে", Toast.LENGTH_SHORT).show()
            }
        }
        container.addView(
            clearCacheBtn,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        )

        val scroll = ScrollView(this).apply { addView(container) }

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("AfraTube Settings")
            .setView(scroll)
            .setPositiveButton("সেভ ও রিলোড") { _, _ ->
                val desktopChanged = prefs.desktopModeEnabled != desktopCheck.isChecked
                prefs.adHelperEnabled = adCheck.isChecked
                prefs.hideShortsEnabled = shortsCheck.isChecked
                prefs.backgroundPlayEnabled = bgCheck.isChecked
                prefs.desktopModeEnabled = desktopCheck.isChecked
                prefs.customScript = scriptInput.text.toString()

                if (desktopChanged) {
                    webView.settings.userAgentString =
                        if (prefs.desktopModeEnabled) UA_DESKTOP else UA_MOBILE
                    webView.loadUrl(defaultHomeUrl())
                } else {
                    webView.reload()
                }
            }
            .setNegativeButton("বন্ধ করুন", null)
            .show()
    }

    private fun openInTitaniumBrowser(url: String) {
        val candidates = arrayOf(TITANIUM_PRIMARY, TITANIUM_ALT)
        for (pkg in candidates) {
            if (isPackageInstalled(pkg)) {
                try {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        setPackage(pkg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    startActivity(intent)
                    return
                } catch (_: Exception) {}
            }
        }
        openExternal(url)
    }

    private fun openExternal(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "কোনো ব্রাউজার পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
        }
    }

    private fun isPackageInstalled(pkg: String): Boolean {
        return try {
            packageManager.getPackageInfo(pkg, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == REQ_FILE_CHOOSER) {
            val result = if (resultCode == RESULT_OK && data != null) {
                WebChromeClient.FileChooserParams.parseResult(resultCode, data)
            } else null
            filePathCallback?.onReceiveValue(result)
            filePathCallback = null
            return
        }
        super.onActivityResult(requestCode, resultCode, data)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            customView != null -> {
                webView.webChromeClient?.onHideCustomView()
            }
            webView.canGoBack() -> {
                webView.goBack()
            }
            else -> {
                val now = System.currentTimeMillis()
                if (now - backPressedAt < 2000L) {
                    super.onBackPressed()
                } else {
                    backPressedAt = now
                    Toast.makeText(this, "বের হতে আবার ব্যাক চাপুন", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        webView.destroy()
        super.onDestroy()
    }

    private fun makeCheckBox(label: String, checked: Boolean): CheckBox {
        return CheckBox(this).apply {
            text = label
            isChecked = checked
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding(dp(4), dp(8), dp(4), dp(8))
        }
    }

    private fun makePillButton(label: String, color: Int): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.WHITE)
            textSize = 14f
            background = GradientDrawable().apply {
                setColor(color)
                cornerRadius = dp(10).toFloat()
            }
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    companion object {
        private const val HOME_URL_MOBILE = "https://m.youtube.com/"
        private const val HOME_URL_DESKTOP = "https://www.youtube.com/"
        private const val TITANIUM_PRIMARY = "io.github.jqssun.helium"
        private const val TITANIUM_ALT = "com.browserantiblokir.titanium.browser"

        private const val ACTION_SETTINGS = "com.afratube.app.ACTION_SETTINGS"
        private const val ACTION_OPEN_TITANIUM = "com.afratube.app.ACTION_OPEN_TITANIUM"
        private const val REQ_FILE_CHOOSER = 1001

        private const val COLOR_BG = 0xFF0F0F0F.toInt()
        private const val COLOR_SURFACE = 0xFF1F1F1F.toInt()
        private const val COLOR_BTN_DARK = 0xFF2E2E2E.toInt()
        private const val COLOR_ACCENT = 0xFFFF1E2D.toInt()

        private const val UA_MOBILE =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        private const val UA_DESKTOP =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
