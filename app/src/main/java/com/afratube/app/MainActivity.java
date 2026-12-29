package com.afratube.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final String TARGET_URL = "https://m.youtube.com/";

    // Titanium Browser (jqssun / formerly Helium)
    private static final String TITANIUM_PRIMARY = "io.github.jqssun.helium";
    // Alternate legacy Titanium Browser package if ever used
    private static final String TITANIUM_ALT = "com.browserantiblokir.titanium.browser";

    // Custom Tabs Intent Extras (no external androidx dependency needed)
    private static final String EXTRA_SESSION = "android.support.customtabs.extra.SESSION";
    private static final String EXTRA_TOOLBAR_COLOR = "android.support.customtabs.extra.TOOLBAR_COLOR";
    private static final String EXTRA_SECONDARY_TOOLBAR_COLOR = "android.support.customtabs.extra.SECONDARY_TOOLBAR_COLOR";
    private static final String EXTRA_TITLE_VISIBILITY = "android.support.customtabs.extra.TITLE_VISIBILITY";
    private static final String EXTRA_ENABLE_URLBAR_HIDING = "android.support.customtabs.extra.ENABLE_URLBAR_HIDING";
    private static final String EXTRA_SHOW_SHARE_MENU_ITEM = "android.support.customtabs.extra.SHARE_MENU_ITEM";
    private static final String EXTRA_COLOR_SCHEME = "androidx.browser.customtabs.extra.COLOR_SCHEME";
    private static final String EXTRA_CLOSE_BUTTON_POSITION = "androidx.browser.customtabs.extra.CLOSE_BUTTON_POSITION";
    private static final String EXTRA_BROWSER_ID = "com.android.browser.application_id";

    private static final int COLOR_DARK_TOOLBAR = 0xFF0F0F0F;
    private static final int COLOR_SCHEME_DARK = 2;

    private boolean launchedOnce = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String titaniumPkg = findInstalledTitanium();
        if (titaniumPkg != null) {
            if (launchCustomTab(titaniumPkg)) {
                launchedOnce = true;
                finish();
                return;
            }
            if (launchFullTab(titaniumPkg)) {
                launchedOnce = true;
                finish();
                return;
            }
        }

        // Fallback UI if Titanium Browser is not found or blocked launching
        showFallbackUi(titaniumPkg);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (launchedOnce) {
            finish();
        }
    }

    private String findInstalledTitanium() {
        PackageManager pm = getPackageManager();
        String[] candidates = new String[] { TITANIUM_PRIMARY, TITANIUM_ALT };
        for (String pkg : candidates) {
            if (isPackageInstalled(pm, pkg)) {
                return pkg;
            }
        }
        return null;
    }

    private boolean isPackageInstalled(PackageManager pm, String pkg) {
        try {
            pm.getPackageInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private boolean launchCustomTab(String browserPkg) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(TARGET_URL));
            if (browserPkg != null) {
                intent.setPackage(browserPkg);
            }

            Bundle extras = new Bundle();
            // Required marker telling Chromium-based browsers to open in Custom Tab mode
            extras.putBinder(EXTRA_SESSION, null);
            intent.putExtras(extras);

            intent.putExtra(EXTRA_TOOLBAR_COLOR, COLOR_DARK_TOOLBAR);
            intent.putExtra(EXTRA_SECONDARY_TOOLBAR_COLOR, COLOR_DARK_TOOLBAR);
            intent.putExtra(EXTRA_TITLE_VISIBILITY, 0); // NO_TITLE for cleaner app-like look
            intent.putExtra(EXTRA_ENABLE_URLBAR_HIDING, true);
            intent.putExtra(EXTRA_SHOW_SHARE_MENU_ITEM, false);
            intent.putExtra(EXTRA_COLOR_SCHEME, COLOR_SCHEME_DARK);
            intent.putExtra(EXTRA_CLOSE_BUTTON_POSITION, 1);
            intent.putExtra(EXTRA_BROWSER_ID, getPackageName());
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

            startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    private boolean launchFullTab(String browserPkg) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(TARGET_URL));
            if (browserPkg != null) {
                intent.setPackage(browserPkg);
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }

    private void showFallbackUi(final String titaniumPkg) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#0F0F0F"));
        int pad = dp(28);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("AfraTube");
        title.setTextColor(Color.WHITE);
        title.setTextSize(28);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText(titaniumPkg != null
                ? "Titanium Browser পাওয়া গেছে, কিন্তু Custom Tab চালু করা যায়নি।"
                : "ফোনে Titanium Browser (io.github.jqssun.helium) পাওয়া যায়নি। নিচের বাটন থেকে যেকোনো ব্রাউজারে খুলতে পারেন।");
        subtitle.setTextColor(Color.parseColor("#BDBDBD"));
        subtitle.setTextSize(15);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(12);
        subLp.bottomMargin = dp(28);
        root.addView(subtitle, subLp);

        Button customTabBtn = makeButton("Custom Tab-এ খুলুন", "#E50914");
        customTabBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (launchCustomTab(titaniumPkg)) {
                    finish();
                } else {
                    Toast.makeText(MainActivity.this, "Custom Tab চালু করা যায়নি", Toast.LENGTH_SHORT).show();
                }
            }
        });
        root.addView(customTabBtn, buttonParams(0));

        Button fullTabBtn = makeButton("Full Browser Tab-এ খুলুন", "#2A2A2A");
        fullTabBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (launchFullTab(titaniumPkg)) {
                    finish();
                } else {
                    Toast.makeText(MainActivity.this, "কোনো ব্রাউজার পাওয়া যায়নি", Toast.LENGTH_SHORT).show();
                }
            }
        });
        root.addView(fullTabBtn, buttonParams(dp(12)));

        setContentView(root);
    }

    private Button makeButton(String label, String hexColor) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setAllCaps(false);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(16);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(hexColor));
        bg.setCornerRadius(dp(12));
        btn.setBackground(bg);
        btn.setPadding(dp(20), dp(14), dp(20), dp(14));
        return btn;
    }

    private LinearLayout.LayoutParams buttonParams(int topMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = topMargin;
        return lp;
    }

    private int dp(int value) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(value * density);
    }
}
