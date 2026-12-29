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
import android.util.Log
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
import android.webkit.JavascriptInterface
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
import org.json.JSONObject

class MainActivity : Activity() {

    private lateinit var prefs: PrefsManager
    private lateinit var translator: TranslatorEngine
    private lateinit var rootLayout: FrameLayout
    private lateinit var webView: WebView
    private lateinit var progressBar: ProgressBar
    private lateinit var splashOverlay: LinearLayout
    private lateinit var errorOverlay: LinearLayout
    private lateinit var fullscreenContainer: FrameLayout
    private lateinit var translateFab: TextView

    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    private var isVideoActive = false
    private var pageTranslatedNow = false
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
            translator = TranslatorEngine()
            pageTranslatedNow = prefs.translatePageEnabled
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

            buildUi()
            applyDarkSystemBars()
            configureWebView()

            val startUrl = resolveIntentUrl(intent) ?: defaultHomeUrl()
            handleSpecialAction(intent)
            webView.loadUrl(startUrl)

            handler.postDelayed({ dismissSplash() }, 4500L)

            if (!prefs.hintShown) {
                prefs.hintShown = true
                handler.postDelayed({
                    Toast.makeText(
                        this,
                        "টিপ: ভাসমান 'অ' বাটনে ট্যাপ করলে পেজ ট্রান্সলেট হবে, লং-প্রেসে Settings খুলবে",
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

    @SuppressLint("ClickableViewAccessibility")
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

        // Sleek mini floating Immersive Translate button (draggable, long-press = Settings)
        translateFab = TextView(this).apply {
            text = "অ"
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            alpha = 0.72f
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (pageTranslatedNow) COLOR_ACCENT else 0xCC1E1E1E.toInt())
                setStroke(dp(1), 0x66FFFFFF)
            }
            layoutParams = FrameLayout.LayoutParams(dp(40), dp(40), Gravity.BOTTOM or Gravity.END).apply {
                marginEnd = dp(12)
                bottomMargin = dp(76)
            }
            visibility = if (prefs.showTranslateFab) View.VISIBLE else View.GONE
        }
        attachDraggableFabListeners(translateFab)
        rootLayout.addView(translateFab)

        fullscreenContainer = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        rootLayout.addView(fullscreenContainer)

        splashOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(COLOR_BG)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )

            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.mipmap.ic_launcher)
                layoutParams = LinearLayout.LayoutParams(dp(84), dp(84))
            })

            addView(TextView(this@MainActivity).apply {
                text = "AfraTube"
                setTextColor(Color.WHITE)
                textSize = 24f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(14) }
            })
        }
        rootLayout.addView(splashOverlay)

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

            addView(TextView(this@MainActivity).apply {
                text = "সংযোগ পাওয়া যাচ্ছে না"
                setTextColor(Color.WHITE)
                textSize = 20f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
            })

            addView(TextView(this@MainActivity).apply {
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
            })

            addView(
                makePillButton("আবার চেষ্টা করুন", COLOR_ACCENT).apply {
                    setOnClickListener {
                        errorOverlay.visibility = View.GONE
                        webView.reload()
                    }
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }
        rootLayout.addView(errorOverlay)

        setContentView(rootLayout)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDraggableFabListeners(fab: TextView) {
        var dX = 0f
        var dY = 0f
        var downX = 0f
        var downY = 0f
        var downTime = 0L
        var longPressTriggered = false

        val longPressRunnable = Runnable {
            longPressTriggered = true
            showSettingsDialog()
        }

        fab.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dX = v.x - event.rawX
                    dY = v.y - event.rawY
                    downX = event.rawX
                    downY = event.rawY
                    downTime = System.currentTimeMillis()
                    longPressTriggered = false
                    handler.postDelayed(longPressRunnable, 550L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val moved = Math.hypot((event.rawX - downX).toDouble(), (event.rawY - downY).toDouble())
                    if (moved > dp(10)) {
                        handler.removeCallbacks(longPressRunnable)
                        v.x = (event.rawX + dX).coerceIn(0f, (rootLayout.width - v.width).toFloat().coerceAtLeast(0f))
                        v.y = (event.rawY + dY).coerceIn(0f, (rootLayout.height - v.height).toFloat().coerceAtLeast(0f))
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    handler.removeCallbacks(longPressRunnable)
                    val moved = Math.hypot((event.rawX - downX).toDouble(), (event.rawY - downY).toDouble())
                    val elapsed = System.currentTimeMillis() - downTime
                    if (!longPressTriggered && moved <= dp(10) && elapsed < 520L) {
                        togglePageTranslation()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun togglePageTranslation() {
        pageTranslatedNow = !pageTranslatedNow
        updateFabStyle()
        injectScripts()
        if (pageTranslatedNow) {
            webView.evaluateJavascript("if(window.__afraTranslatePageNow) window.__afraTranslatePageNow();", null)
            Toast.makeText(this, "Immersive Translate চালু হয়েছে (${prefs.targetLang})", Toast.LENGTH_SHORT).show()
        } else {
            webView.evaluateJavascript("if(window.__afraClearPageTranslations) window.__afraClearPageTranslations();", null)
            Toast.makeText(this, "পেজ ট্রান্সলেট বন্ধ করা হয়েছে", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateFabStyle() {
        translateFab.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (pageTranslatedNow) COLOR_ACCENT else 0xCC1E1E1E.toInt())
            setStroke(dp(1), 0x66FFFFFF)
        }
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

        // Native Kotlin bridge for Immersive Translate (bypasses CORS/CSP!)
        webView.addJavascriptInterface(AfraBridge(), "AfraBridge")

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
            } catch (_: Exception) {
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
                    if (isAllowedInAppHost(host)) return false
                    openExternal(uri.toString())
                    return true
                }
                // Block YouTube's "Open App" intent redirects
                if (scheme == "intent" || scheme == "vnd.youtube") return true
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
                progressBar.visibility = if (newProgress >= 100) View.GONE else View.VISIBLE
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
                translateFab.visibility = View.GONE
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
                translateFab.visibility = if (prefs.showTranslateFab) View.VISIBLE else View.GONE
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

    inner class AfraBridge {
        @JavascriptInterface
        fun translate(callbackId: String, text: String, targetLang: String) {
            if (!::translator.isInitialized) return
            translator.translateAsync(text, targetLang) { translated ->
                val result = translated ?: return@translateAsync
                val qId = JSONObject.quote(callbackId)
                val qText = JSONObject.quote(result)
                handler.post {
                    try {
                        webView.evaluateJavascript(
                            "window.__afraOnTranslated && window.__afraOnTranslated($qId, $qText);",
                            null
                        )
                    } catch (_: Throwable) {}
                }
            }
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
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
        webView.evaluateJavascript(
            UserScripts.immersiveTranslateSetupJs(
                enableSubs = prefs.translateSubtitlesEnabled,
                enablePage = pageTranslatedNow,
                bilingual = prefs.bilingualMode,
                targetLang = prefs.targetLang
            ),
            null
        )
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

    private fun setImmersiveMode(enabled: Boolean) {
        try {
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
        } catch (_: Throwable) {}
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && (isVideoActive || customView != null)) {
            try {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            } catch (_: Exception) {}
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration?
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        if (::progressBar.isInitialized && isInPictureInPictureMode) {
            progressBar.visibility = View.GONE
        }
        if (::translateFab.isInitialized) {
            translateFab.visibility =
                if (!isInPictureInPictureMode && prefs.showTranslateFab) View.VISIBLE else View.GONE
        }
    }

    private fun showSettingsDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(COLOR_SURFACE)
            setPadding(dp(20), dp(16), dp(20), dp(16))
        }

        // Section: Immersive Translate
        container.addView(sectionTitle("Immersive Translate (Built-in)"))
        val subCheck = makeCheckBox("ভিডিও সাবটাইটেল অনুবাদ (Bilingual CC)", prefs.translateSubtitlesEnabled)
        val pageCheck = makeCheckBox("পেজ ও কমেন্ট অটো-ট্রান্সলেট", prefs.translatePageEnabled)
        val bilingualCheck = makeCheckBox("Bilingual মোড (আসল + অনুবাদ)", prefs.bilingualMode)
        val fabCheck = makeCheckBox("ভাসমান 'অ' বাটন দেখান", prefs.showTranslateFab)

        container.addView(subCheck)
        container.addView(pageCheck)
        container.addView(bilingualCheck)
        container.addView(fabCheck)

        var selectedLang = prefs.targetLang
        val langBtn = makePillButton(
            "ভাষা: ${langLabel(selectedLang)} (বদলাতে ট্যাপ করুন)",
            COLOR_BTN_DARK
        )
        langBtn.setOnClickListener {
            val labels = PrefsManager.SUPPORTED_LANGS.map { it.second }.toTypedArray()
            val idx = PrefsManager.SUPPORTED_LANGS.indexOfFirst { it.first == selectedLang }.coerceAtLeast(0)
            AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("অনুবাদের ভাষা")
                .setSingleChoiceItems(labels, idx) { dlg, which ->
                    selectedLang = PrefsManager.SUPPORTED_LANGS[which].first
                    langBtn.text = "ভাষা: ${langLabel(selectedLang)} (বদলাতে ট্যাপ করুন)"
                    dlg.dismiss()
                }
                .show()
        }
        container.addView(langBtn, marginParams(top = 6, bottom = 14))

        // Section: Features
        container.addView(sectionTitle("YouTube নেটিভ ফিচার"))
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
            layoutParams = marginParams(top = 12, bottom = 6)
        }
        container.addView(scriptLabel)

        val scriptInput = EditText(this).apply {
            setText(prefs.customScript)
            hint = "// এখানে আপনার কাস্টম JS কোড লিখুন"
            setHintTextColor(Color.parseColor("#777777"))
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#121212"))
            textSize = 13f
            minLines = 2
            maxLines = 5
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        container.addView(scriptInput)

        container.addView(
            makePillButton("এখনই পেজ ট্রান্সলেট করুন", COLOR_ACCENT).apply {
                setOnClickListener {
                    pageTranslatedNow = true
                    prefs.targetLang = selectedLang
                    updateFabStyle()
                    injectScripts()
                    webView.evaluateJavascript("if(window.__afraTranslatePageNow) window.__afraTranslatePageNow();", null)
                }
            },
            marginParams(top = 14, bottom = 8)
        )

        container.addView(
            makePillButton("Titanium Browser-এ খুলুন", COLOR_BTN_DARK).apply {
                setOnClickListener {
                    openInTitaniumBrowser(webView.url ?: defaultHomeUrl())
                }
            },
            marginParams(top = 0, bottom = 8)
        )

        container.addView(
            makePillButton("ক্যাশ পরিষ্কার ও রিলোড", COLOR_BTN_DARK).apply {
                setOnClickListener {
                    translator.clearCache()
                    webView.clearCache(true)
                    webView.reload()
                    Toast.makeText(this@MainActivity, "ক্যাশ পরিষ্কার হয়েছে", Toast.LENGTH_SHORT).show()
                }
            },
            marginParams(top = 0, bottom = 0)
        )

        val scroll = ScrollView(this).apply { addView(container) }

        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .setTitle("AfraTube Settings")
            .setView(scroll)
            .setPositiveButton("সেভ ও রিলোড") { _, _ ->
                val desktopChanged = prefs.desktopModeEnabled != desktopCheck.isChecked
                prefs.translateSubtitlesEnabled = subCheck.isChecked
                prefs.translatePageEnabled = pageCheck.isChecked
                prefs.bilingualMode = bilingualCheck.isChecked
                prefs.showTranslateFab = fabCheck.isChecked
                prefs.targetLang = selectedLang
                prefs.adHelperEnabled = adCheck.isChecked
                prefs.hideShortsEnabled = shortsCheck.isChecked
                prefs.backgroundPlayEnabled = bgCheck.isChecked
                prefs.desktopModeEnabled = desktopCheck.isChecked
                prefs.customScript = scriptInput.text.toString()

                pageTranslatedNow = prefs.translatePageEnabled
                translateFab.visibility = if (prefs.showTranslateFab) View.VISIBLE else View.GONE
                updateFabStyle()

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

    private fun langLabel(code: String): String {
        return PrefsManager.SUPPORTED_LANGS.firstOrNull { it.first == code }?.second ?: code
    }

    private fun sectionTitle(title: String): TextView {
        return TextView(this).apply {
            text = title
            setTextColor(Color.parseColor("#FF8A80"))
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(4), 0, dp(4))
        }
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
        val stack = Log.getStackTraceString(t)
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

    private fun openInTitaniumBrowser(url: String) {
        val candidates = arrayOf(TITANIUM_PRIMARY, TITANIUM_ALT)
        for (pkg in candidates) {
            if (isPackageInstalled(pkg)) {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        setPackage(pkg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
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
            customView != null -> webView.webChromeClient?.onHideCustomView()
            webView.canGoBack() -> webView.goBack()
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
        if (::translator.isInitialized) translator.shutdown()
        if (::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }

    private fun makeCheckBox(label: String, checked: Boolean): CheckBox {
        return CheckBox(this).apply {
            text = label
            isChecked = checked
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(dp(4), dp(6), dp(4), dp(6))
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

    private fun marginParams(top: Int, bottom: Int): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(top)
            bottomMargin = dp(bottom)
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
