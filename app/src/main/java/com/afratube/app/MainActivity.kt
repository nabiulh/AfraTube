package com.afratube.app

import android.app.Activity
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var prefs: PrefsManager
    private var launched = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PrefsManager(this)

        val action = intent?.action
        val url = resolveUrl(intent)

        when (action) {
            ACTION_SETTINGS -> {
                showControlPanel(findTitaniumPackage())
                return
            }
            ACTION_FULL_TAB -> {
                if (launchInBrowser(url, findTitaniumPackage(), customTab = false)) {
                    launched = true
                    finish()
                    return
                }
            }
            ACTION_CUSTOM_TAB -> {
                if (launchInBrowser(url, findTitaniumPackage(), customTab = true)) {
                    launched = true
                    finish()
                    return
                }
            }
            else -> {
                val titaniumPkg = findTitaniumPackage()
                if (titaniumPkg != null) {
                    val ok = launchInBrowser(url, titaniumPkg, customTab = prefs.useCustomTab) ||
                        launchInBrowser(url, titaniumPkg, customTab = !prefs.useCustomTab)
                    if (ok) {
                        launched = true
                        finish()
                        return
                    }
                }
            }
        }

        showControlPanel(findTitaniumPackage())
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent == null) return
        if (intent.action == ACTION_SETTINGS) {
            showControlPanel(findTitaniumPackage())
            return
        }
        val url = resolveUrl(intent)
        val pkg = findTitaniumPackage()
        val useCustom = when (intent.action) {
            ACTION_FULL_TAB -> false
            ACTION_CUSTOM_TAB -> true
            else -> prefs.useCustomTab
        }
        if (pkg != null && launchInBrowser(url, pkg, customTab = useCustom)) {
            launched = true
            finish()
        } else {
            showControlPanel(pkg)
        }
    }

    override fun onResume() {
        super.onResume()
        if (launched) {
            finish()
        }
    }

    private fun resolveUrl(intent: Intent?): String {
        val data = intent?.data
        if (data != null) {
            val str = data.toString()
            if (str.startsWith("https://") || str.startsWith("http://")) {
                return str
            }
        }
        return prefs.targetUrl
    }

    private fun findTitaniumPackage(): String? {
        val candidates = ArrayList<String>()
        if (prefs.customBrowserPkg.isNotEmpty()) {
            candidates.add(prefs.customBrowserPkg)
        }
        candidates.add(TITANIUM_PRIMARY)
        candidates.add(TITANIUM_ALT)

        for (pkg in candidates) {
            if (isInstalled(pkg)) return pkg
        }
        return null
    }

    private fun isInstalled(pkg: String): Boolean {
        return try {
            packageManager.getPackageInfo(pkg, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun launchInBrowser(url: String, browserPkg: String?, customTab: Boolean): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                if (!browserPkg.isNullOrEmpty()) {
                    setPackage(browserPkg)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

                if (customTab) {
                    val barColor = prefs.toolbarThemeColor
                    val extras = Bundle().apply {
                        putBinder(EXTRA_SESSION, null)
                    }
                    putExtras(extras)

                    // Styled Custom Tab top & bottom bars
                    putExtra(EXTRA_TOOLBAR_COLOR, barColor)
                    putExtra(EXTRA_SECONDARY_TOOLBAR_COLOR, barColor)
                    putExtra(EXTRA_NAVIGATION_BAR_COLOR, COLOR_BG)
                    putExtra(EXTRA_TITLE_VISIBILITY, if (prefs.showTitleInBar) 1 else 0)
                    putExtra(EXTRA_ENABLE_URLBAR_HIDING, prefs.autoHideBar)
                    putExtra(EXTRA_SHOW_SHARE_MENU_ITEM, false)
                    putExtra(EXTRA_COLOR_SCHEME, COLOR_SCHEME_DARK)
                    putExtra(EXTRA_CLOSE_BUTTON_POSITION, 1) // start/left
                    putExtra(EXTRA_BROWSER_ID, packageName)

                    // Custom native-style Back Arrow close icon instead of plain X
                    try {
                        putExtra(EXTRA_CLOSE_BUTTON_ICON, createBackArrowBitmap())
                    } catch (_: Throwable) {}

                    // Top bar quick action button: open current app settings
                    try {
                        val settingsIntent = Intent(this@MainActivity, MainActivity::class.java).apply {
                            action = ACTION_SETTINGS
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        val piFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        } else {
                            PendingIntent.FLAG_UPDATE_CURRENT
                        }
                        val settingsPi = PendingIntent.getActivity(this@MainActivity, 10, settingsIntent, piFlags)

                        val actionBundle = Bundle().apply {
                            putInt(KEY_ID, 0)
                            putParcelable(KEY_ICON, createSlidersBitmap())
                            putString(KEY_DESCRIPTION, "AfraTube Settings")
                            putParcelable(KEY_PENDING_INTENT, settingsPi)
                        }
                        putExtra(EXTRA_ACTION_BUTTON_BUNDLE, actionBundle)
                        putExtra(EXTRA_TINT_ACTION_BUTTON, true)

                        // Custom menu items inside the top bar 3-dot menu
                        val fullTabIntent = Intent(this@MainActivity, MainActivity::class.java).apply {
                            action = ACTION_FULL_TAB
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        val fullTabPi = PendingIntent.getActivity(this@MainActivity, 11, fullTabIntent, piFlags)

                        val menuItems = ArrayList<Bundle>()
                        menuItems.add(Bundle().apply {
                            putString(KEY_MENU_ITEM_TITLE, "Full Tab (Extensions Toolbar)")
                            putParcelable(KEY_PENDING_INTENT, fullTabPi)
                        })
                        menuItems.add(Bundle().apply {
                            putString(KEY_MENU_ITEM_TITLE, "AfraTube Theme & Settings")
                            putParcelable(KEY_PENDING_INTENT, settingsPi)
                        })
                        putParcelableArrayListExtra(EXTRA_MENU_ITEMS, menuItems)
                    } catch (_: Throwable) {}

                    // Smooth app-like transition
                    putExtra(
                        EXTRA_EXIT_ANIMATION_BUNDLE,
                        Bundle()
                    )
                }
            }
            startActivity(intent)
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    /** Draws a crisp white native back arrow for the Custom Tab top bar. */
    private fun createBackArrowBitmap(): Bitmap {
        val size = dp(24).coerceAtLeast(48)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = size * 0.095f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val path = Path().apply {
            moveTo(size * 0.78f, size * 0.50f)
            lineTo(size * 0.24f, size * 0.50f)
            moveTo(size * 0.46f, size * 0.26f)
            lineTo(size * 0.22f, size * 0.50f)
            lineTo(size * 0.46f, size * 0.74f)
        }
        canvas.drawPath(path, paint)
        return bmp
    }

    /** Draws a clean white theme/sliders icon for the Custom Tab top bar action button. */
    private fun createSlidersBitmap(): Bitmap {
        val size = dp(24).coerceAtLeast(48)
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = size * 0.085f
            strokeCap = Paint.Cap.ROUND
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val ys = floatArrayOf(size * 0.28f, size * 0.50f, size * 0.72f)
        val dots = floatArrayOf(size * 0.36f, size * 0.66f, size * 0.46f)
        for (i in 0..2) {
            canvas.drawLine(size * 0.16f, ys[i], size * 0.84f, ys[i], stroke)
            canvas.drawCircle(dots[i], ys[i], size * 0.10f, fill)
        }
        return bmp
    }

    private fun showControlPanel(detectedPkg: String?) {
        val scroll = ScrollView(this).apply { setBackgroundColor(COLOR_BG) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(36), dp(22), dp(28))
        }

        root.addView(TextView(this).apply {
            text = "AfraTube"
            setTextColor(Color.WHITE)
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        })

        val statusText = if (detectedPkg != null) {
            "Titanium Browser সংযুক্ত: $detectedPkg"
        } else {
            "ফোনে Titanium Browser পাওয়া যায়নি। নিচে প্যাকেজ নেম দিন বা অন্য ব্রাউজারে খুলুন।"
        }
        root.addView(TextView(this).apply {
            text = statusText
            setTextColor(if (detectedPkg != null) Color.parseColor("#81C784") else Color.parseColor("#FFAB91"))
            textSize = 13f
            gravity = Gravity.CENTER
            layoutParams = matchWrap(top = 8, bottom = 18)
        })

        // Top Bar Design / Theme selector
        root.addView(label("উপরের বারের ডিজাইন ও কালার থিম:"))
        val themeGroup = RadioGroup(this).apply {
            orientation = RadioGroup.VERTICAL
            setBackgroundColor(COLOR_SURFACE)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        PrefsManager.TOOLBAR_THEMES.forEachIndexed { idx, (name, color) ->
            val rb = RadioButton(this).apply {
                id = 2000 + idx
                text = "  $name"
                setTextColor(Color.WHITE)
                textSize = 14f
                background = GradientDrawable().apply {
                    setColor(color)
                    cornerRadius = dp(8).toFloat()
                    setStroke(dp(1), 0x33FFFFFF)
                }
                setPadding(dp(10), dp(10), dp(10), dp(10))
                layoutParams = RadioGroup.LayoutParams(
                    RadioGroup.LayoutParams.MATCH_PARENT,
                    RadioGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(4)
                    bottomMargin = dp(4)
                }
            }
            themeGroup.addView(rb)
        }
        themeGroup.check(2000 + prefs.toolbarThemeIndex)
        root.addView(themeGroup, matchWrap(top = 6, bottom = 14))

        // Bar options
        val autoHideCheck = CheckBox(this).apply {
            text = "স্ক্রল করলে উপরের বার লুকাবে (Auto-hide)"
            isChecked = prefs.autoHideBar
            setTextColor(Color.WHITE)
            textSize = 14f
        }
        val showTitleCheck = CheckBox(this).apply {
            text = "উপরের বারে ভিডিওর টাইটেল দেখান"
            isChecked = prefs.showTitleInBar
            setTextColor(Color.WHITE)
            textSize = 14f
        }
        root.addView(autoHideCheck, matchWrap(top = 0, bottom = 2))
        root.addView(showTitleCheck, matchWrap(top = 0, bottom = 14))

        // Mode selector
        root.addView(label("ওপেন মোড:"))
        val modeGroup = RadioGroup(this).apply {
            orientation = RadioGroup.VERTICAL
            setBackgroundColor(COLOR_SURFACE)
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        val rbCustom = RadioButton(this).apply {
            id = 1001
            text = "Custom Tab (ডিজাইন করা টপ বার + এক্সটেনশন)"
            setTextColor(Color.WHITE)
            textSize = 14f
        }
        val rbFull = RadioButton(this).apply {
            id = 1002
            text = "Full Browser Tab (সব এক্সটেনশন টুলবারসহ)"
            setTextColor(Color.WHITE)
            textSize = 14f
        }
        modeGroup.addView(rbCustom)
        modeGroup.addView(rbFull)
        if (prefs.useCustomTab) modeGroup.check(rbCustom.id) else modeGroup.check(rbFull.id)
        root.addView(modeGroup, matchWrap(top = 6, bottom = 14))

        // URL input
        root.addView(label("ওয়েবসাইট লিংক (URL):"))
        val urlInput = EditText(this).apply {
            setText(prefs.targetUrl)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#777777"))
            setBackgroundColor(COLOR_SURFACE)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            textSize = 14f
            setSingleLine(true)
        }
        root.addView(urlInput, matchWrap(top = 6, bottom = 12))

        // Optional package override
        root.addView(label("Titanium প্যাকেজ নেম (ঐচ্ছিক):"))
        val pkgInput = EditText(this).apply {
            setText(prefs.customBrowserPkg)
            hint = TITANIUM_PRIMARY
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#777777"))
            setBackgroundColor(COLOR_SURFACE)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            textSize = 14f
            setSingleLine(true)
        }
        root.addView(pkgInput, matchWrap(top = 6, bottom = 18))

        val saveAndOpen = makeButton("ডিজাইন সেভ করে Titanium-এ খুলুন", COLOR_ACCENT).apply {
            setOnClickListener {
                prefs.toolbarThemeIndex = (themeGroup.checkedRadioButtonId - 2000).coerceIn(0, PrefsManager.TOOLBAR_THEMES.lastIndex)
                prefs.autoHideBar = autoHideCheck.isChecked
                prefs.showTitleInBar = showTitleCheck.isChecked
                prefs.useCustomTab = (modeGroup.checkedRadioButtonId == rbCustom.id)
                prefs.targetUrl = urlInput.text.toString()
                prefs.customBrowserPkg = pkgInput.text.toString()

                val pkg = findTitaniumPackage()
                if (launchInBrowser(prefs.targetUrl, pkg, customTab = prefs.useCustomTab)) {
                    launched = true
                    finish()
                } else {
                    Toast.makeText(this@MainActivity, "ব্রাউজার চালু করা যায়নি", Toast.LENGTH_SHORT).show()
                }
            }
        }
        root.addView(saveAndOpen, matchWrap(top = 0, bottom = 10))

        val openFullBtn = makeButton("সরাসরি Full Tab-এ খুলুন (Extensions)", COLOR_BTN_DARK).apply {
            setOnClickListener {
                prefs.targetUrl = urlInput.text.toString()
                prefs.customBrowserPkg = pkgInput.text.toString()
                val pkg = findTitaniumPackage()
                if (launchInBrowser(prefs.targetUrl, pkg, customTab = false)) {
                    launched = true
                    finish()
                } else {
                    Toast.makeText(this@MainActivity, "ব্রাউজার চালু করা যায়নি", Toast.LENGTH_SHORT).show()
                }
            }
        }
        root.addView(openFullBtn, matchWrap(top = 0, bottom = 0))

        scroll.addView(root)
        setContentView(scroll)
    }

    private fun label(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            setTextColor(Color.parseColor("#CCCCCC"))
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
    }

    private fun makeButton(text: String, bgColor: Int): Button {
        return Button(this).apply {
            this.text = text
            isAllCaps = false
            setTextColor(Color.WHITE)
            textSize = 15f
            background = GradientDrawable().apply {
                setColor(bgColor)
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(18), dp(14), dp(18), dp(14))
        }
    }

    private fun matchWrap(top: Int, bottom: Int): LinearLayout.LayoutParams {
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
        private const val TITANIUM_PRIMARY = "io.github.jqssun.helium"
        private const val TITANIUM_ALT = "com.browserantiblokir.titanium.browser"

        private const val ACTION_SETTINGS = "com.afratube.app.ACTION_SETTINGS"
        private const val ACTION_FULL_TAB = "com.afratube.app.ACTION_FULL_TAB"
        private const val ACTION_CUSTOM_TAB = "com.afratube.app.ACTION_CUSTOM_TAB"

        private const val EXTRA_SESSION = "android.support.customtabs.extra.SESSION"
        private const val EXTRA_TOOLBAR_COLOR = "android.support.customtabs.extra.TOOLBAR_COLOR"
        private const val EXTRA_SECONDARY_TOOLBAR_COLOR = "android.support.customtabs.extra.SECONDARY_TOOLBAR_COLOR"
        private const val EXTRA_NAVIGATION_BAR_COLOR = "androidx.browser.customtabs.extra.NAVIGATION_BAR_COLOR"
        private const val EXTRA_TITLE_VISIBILITY = "android.support.customtabs.extra.TITLE_VISIBILITY"
        private const val EXTRA_ENABLE_URLBAR_HIDING = "android.support.customtabs.extra.ENABLE_URLBAR_HIDING"
        private const val EXTRA_SHOW_SHARE_MENU_ITEM = "android.support.customtabs.extra.SHARE_MENU_ITEM"
        private const val EXTRA_COLOR_SCHEME = "androidx.browser.customtabs.extra.COLOR_SCHEME"
        private const val EXTRA_CLOSE_BUTTON_POSITION = "androidx.browser.customtabs.extra.CLOSE_BUTTON_POSITION"
        private const val EXTRA_CLOSE_BUTTON_ICON = "android.support.customtabs.extra.CLOSE_BUTTON_ICON"
        private const val EXTRA_ACTION_BUTTON_BUNDLE = "android.support.customtabs.extra.ACTION_BUTTON_BUNDLE"
        private const val EXTRA_TINT_ACTION_BUTTON = "android.support.customtabs.extra.TINT_ACTION_BUTTON"
        private const val EXTRA_MENU_ITEMS = "android.support.customtabs.extra.MENU_ITEMS"
        private const val EXTRA_EXIT_ANIMATION_BUNDLE = "android.support.customtabs.extra.EXIT_ANIMATION_BUNDLE"
        private const val EXTRA_BROWSER_ID = "com.android.browser.application_id"

        private const val KEY_ID = "android.support.customtabs.customaction.ID"
        private const val KEY_ICON = "android.support.customtabs.customaction.ICON"
        private const val KEY_DESCRIPTION = "android.support.customtabs.customaction.DESCRIPTION"
        private const val KEY_PENDING_INTENT = "android.support.customtabs.customaction.PENDING_INTENT"
        private const val KEY_MENU_ITEM_TITLE = "android.support.customtabs.customaction.MENU_ITEM_TITLE"

        private const val COLOR_BG = 0xFF0F0F0F.toInt()
        private const val COLOR_SURFACE = 0xFF1F1F1F.toInt()
        private const val COLOR_BTN_DARK = 0xFF2E2E2E.toInt()
        private const val COLOR_ACCENT = 0xFFE50914.toInt()
        private const val COLOR_SCHEME_DARK = 2
    }
}
