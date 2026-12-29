package com.afratube.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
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

        // Only shown if Titanium Browser wasn't found or failed to launch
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
                    val extras = Bundle().apply {
                        putBinder(EXTRA_SESSION, null)
                    }
                    putExtras(extras)
                    putExtra(EXTRA_TOOLBAR_COLOR, COLOR_BG)
                    putExtra(EXTRA_SECONDARY_TOOLBAR_COLOR, COLOR_BG)
                    putExtra(EXTRA_TITLE_VISIBILITY, 0)
                    putExtra(EXTRA_ENABLE_URLBAR_HIDING, true)
                    putExtra(EXTRA_SHOW_SHARE_MENU_ITEM, false)
                    putExtra(EXTRA_COLOR_SCHEME, COLOR_SCHEME_DARK)
                    putExtra(EXTRA_CLOSE_BUTTON_POSITION, 1)
                    putExtra(EXTRA_BROWSER_ID, packageName)
                }
            }
            startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    private fun showControlPanel(detectedPkg: String?) {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(COLOR_BG)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(42), dp(24), dp(32))
        }

        root.addView(TextView(this).apply {
            text = "AfraTube"
            setTextColor(Color.WHITE)
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        })

        val statusText = if (detectedPkg != null) {
            "Titanium Browser পাওয়া গেছে:\n$detectedPkg"
        } else {
            "ফোনে Titanium Browser পাওয়া যায়নি। নিচে অন্য ব্রাউজারের প্যাকেজ নেম দিতে পারেন অথবা সাধারণ ব্রাউজারে খুলতে পারেন।"
        }
        root.addView(TextView(this).apply {
            text = statusText
            setTextColor(if (detectedPkg != null) Color.parseColor("#81C784") else Color.parseColor("#FFAB91"))
            textSize = 14f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
                bottomMargin = dp(22)
            }
        })

        // Mode selector
        val modeLabel = label("ডিফল্ট ওপেন মোড:")
        root.addView(modeLabel)

        val radioGroup = RadioGroup(this).apply {
            orientation = RadioGroup.VERTICAL
            setBackgroundColor(COLOR_SURFACE)
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        val rbCustom = RadioButton(this).apply {
            id = 1001
            text = "Custom Tab (অ্যাপের মতো ভিউ, স্ক্রলে বার লুকায়)"
            setTextColor(Color.WHITE)
            textSize = 14f
        }
        val rbFull = RadioButton(this).apply {
            id = 1002
            text = "Full Browser Tab (সব এক্সটেনশন টুলবারসহ)"
            setTextColor(Color.WHITE)
            textSize = 14f
        }
        radioGroup.addView(rbCustom)
        radioGroup.addView(rbFull)
        if (prefs.useCustomTab) radioGroup.check(rbCustom.id) else radioGroup.check(rbFull.id)
        root.addView(radioGroup, matchWrap(top = 6, bottom = 16))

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
        root.addView(urlInput, matchWrap(top = 6, bottom = 14))

        // Custom package override (optional)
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
        root.addView(pkgInput, matchWrap(top = 6, bottom = 22))

        // Action buttons
        val saveAndOpen = makeButton("সেভ করে Titanium-এ খুলুন", COLOR_ACCENT).apply {
            setOnClickListener {
                prefs.useCustomTab = (radioGroup.checkedRadioButtonId == rbCustom.id)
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
        private const val EXTRA_TITLE_VISIBILITY = "android.support.customtabs.extra.TITLE_VISIBILITY"
        private const val EXTRA_ENABLE_URLBAR_HIDING = "android.support.customtabs.extra.ENABLE_URLBAR_HIDING"
        private const val EXTRA_SHOW_SHARE_MENU_ITEM = "android.support.customtabs.extra.SHARE_MENU_ITEM"
        private const val EXTRA_COLOR_SCHEME = "androidx.browser.customtabs.extra.COLOR_SCHEME"
        private const val EXTRA_CLOSE_BUTTON_POSITION = "androidx.browser.customtabs.extra.CLOSE_BUTTON_POSITION"
        private const val EXTRA_BROWSER_ID = "com.android.browser.application_id"

        private const val COLOR_BG = 0xFF0F0F0F.toInt()
        private const val COLOR_SURFACE = 0xFF1F1F1F.toInt()
        private const val COLOR_BTN_DARK = 0xFF2E2E2E.toInt()
        private const val COLOR_ACCENT = 0xFFE50914.toInt()
        private const val COLOR_SCHEME_DARK = 2
    }
}
