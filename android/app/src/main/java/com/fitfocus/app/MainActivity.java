package com.fitfocus.app;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.webkit.JavascriptInterface;
import org.json.JSONObject;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {
    private WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setMediaPlaybackRequiresUserGesture(true);
        web.setBackgroundColor(0xFFF4F3EC);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                Uri u = req.getUrl();
                if ("file".equals(u.getScheme())) return false;
                startActivity(new Intent(Intent.ACTION_VIEW, u)); // open links in the browser
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(), "FFNative");
        setContentView(web);
        if (state != null) web.restoreState(state);
        else web.loadUrl("file:///android_asset/index.html");
    }

    /** Lets the web app hand over the code and name so alerts can be checked in the background. */
    final class Bridge {
        @JavascriptInterface
        public void setAuth(String json) {
            try {
                JSONObject j = new JSONObject(json);
                SharedPreferences p = Alerts.prefs(MainActivity.this);
                boolean first = !p.getBoolean("asked", false);
                SharedPreferences.Editor e = p.edit().putString("url", j.optString("url")).putString("key", j.optString("key"))
                        .putString("code", j.optString("code")).putString("who", j.optString("who"));
                if (p.getLong("last", 0) == 0) e.putLong("last", System.currentTimeMillis());
                e.apply();
                Alerts.schedule(MainActivity.this);
                if (first) enableAlerts();
            } catch (Exception ignored) { }
        }

        @JavascriptInterface
        public void enableAlerts() {
            Alerts.prefs(MainActivity.this).edit().putBoolean("asked", true).apply();
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7);
                else confirm();
            });
        }

        @JavascriptInterface
        public boolean alertsOn() { return enabled(); }
    }

    private boolean enabled() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        return nm != null && nm.areNotificationsEnabled() && !Alerts.prefs(this).getString("code", "").isEmpty();
    }

    private void confirm() {
        if (enabled()) {
            String who = Alerts.prefs(this).getString("who", "");
            Alerts.show(this, 1, "Alerts are on 🔔", "Sushy".equals(who) ? "You'll hear when Jay cheers you on." : "You'll hear when Sushy logs a win.");
        } else {
            startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName()));
        }
        web.evaluateJavascript("dispatchEvent(new Event('ffnative'))", null);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        if (code == 7) {
            if (enabled()) confirm(); else web.evaluateJavascript("dispatchEvent(new Event('ffnative'))", null);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else super.onBackPressed();
    }
}
