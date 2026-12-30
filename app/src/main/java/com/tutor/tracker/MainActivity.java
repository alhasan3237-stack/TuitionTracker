package com.tutor.tracker;

import android.Manifest;
import android.app.Activity;
import android.app.backup.BackupManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {

    private static final int REQ_EXPORT = 101;
    private static final int REQ_IMPORT = 102;
    private static final int REQ_NOTIF = 103;
    private static final String DATA_FILE = "data.json";

    private WebView webView;
    private View statusSpacer;
    private View navSpacer;
    private String pendingExport;
    private boolean pageLoaded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Window window = getWindow();

        // Draw edge-to-edge on every Android version and add our own spacers for the bars.
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
        } else {
            window.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | (Build.VERSION.SDK_INT >= 27 ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
        }
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#F6F4EF"));

        statusSpacer = new View(this);
        statusSpacer.setBackgroundColor(Color.parseColor("#0D6A5A"));
        root.addView(statusSpacer, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0));

        webView = new WebView(this);
        root.addView(webView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        navSpacer = new View(this);
        navSpacer.setBackgroundColor(Color.WHITE);
        root.addView(navSpacer, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0));

        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int top;
            int bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                android.graphics.Insets ime = insets.getInsets(WindowInsets.Type.ime());
                top = bars.top;
                bottom = Math.max(bars.bottom, ime.bottom);
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
            }
            setHeight(statusSpacer, top);
            setHeight(navSpacer, bottom);
            return insets;
        });

        setContentView(root);

        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setAllowFileAccess(true);
        ws.setTextZoom(100);
        ws.setSupportZoom(false);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setBackgroundColor(Color.parseColor("#F6F4EF"));
        webView.addJavascriptInterface(new Bridge(), "Android");
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if ("file".equals(uri.getScheme())) return false;
                openExternal(uri.toString());
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                pageLoaded = true;
            }
        });
        webView.loadUrl("file:///android_asset/index.html");
    }

    private static void setHeight(View v, int h) {
        ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp.height != h) {
            lp.height = h;
            v.setLayoutParams(lp);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (pageLoaded) sendEvent("resume", "");
    }

    @Override
    public void onBackPressed() {
        webView.evaluateJavascript("(window.handleBack&&window.handleBack())?'1':'0'", value -> {
            if (value == null || !value.contains("1")) {
                finish();
            }
        });
    }

    private void sendEvent(String type, String payload) {
        final String js = "window.onNativeEvent&&window.onNativeEvent(" + JSONObject.quote(type) + "," + JSONObject.quote(payload) + ")";
        runOnUiThread(() -> webView.evaluateJavascript(js, null));
    }

    private void openExternal(String url) {
        try {
            Intent i = new Intent(url.startsWith("tel:") ? Intent.ACTION_DIAL : Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No app found to open this", Toast.LENGTH_SHORT).show();
        }
    }

    // ---------- Data storage ----------
    String readData() {
        File f = new File(getFilesDir(), DATA_FILE);
        if (!f.exists()) return "";
        try (InputStream in = new FileInputStream(f)) {
            return readAll(in);
        } catch (Exception e) {
            return "";
        }
    }

    synchronized void writeData(String json) {
        File tmp = new File(getFilesDir(), DATA_FILE + ".tmp");
        File dst = new File(getFilesDir(), DATA_FILE);
        try (OutputStream out = new FileOutputStream(tmp)) {
            out.write(json.getBytes(StandardCharsets.UTF_8));
            out.flush();
        } catch (Exception e) {
            return;
        }
        if (!tmp.renameTo(dst)) {
            try (OutputStream out = new FileOutputStream(dst)) {
                out.write(json.getBytes(StandardCharsets.UTF_8));
            } catch (Exception ignored) {
            }
            tmp.delete();
        }
        // Tell Android's Google backup that our data changed.
        new BackupManager(this).dataChanged();
    }

    private static String readAll(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        char[] buf = new char[8192];
        int n;
        while ((n = r.read(buf)) > 0) sb.append(buf, 0, n);
        return sb.toString();
    }

    // ---------- File pickers (export / import) ----------
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_EXPORT) {
            if (resultCode != RESULT_OK || data == null || data.getData() == null || pendingExport == null) {
                sendEvent("export", "cancel");
                return;
            }
            try (OutputStream out = getContentResolver().openOutputStream(data.getData(), "wt")) {
                out.write(pendingExport.getBytes(StandardCharsets.UTF_8));
                out.flush();
                sendEvent("export", "ok");
            } catch (Exception e) {
                sendEvent("export", "error");
            }
            pendingExport = null;
        } else if (requestCode == REQ_IMPORT) {
            if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
            try (InputStream in = getContentResolver().openInputStream(data.getData())) {
                sendEvent("import", readAll(in));
            } catch (Exception e) {
                Toast.makeText(this, "Could not read that file", Toast.LENGTH_SHORT).show();
            }
        }
    }

    // ---------- JavaScript bridge ----------
    private class Bridge {
        @JavascriptInterface
        public String loadData() {
            return readData();
        }

        @JavascriptInterface
        public void saveData(String json) {
            writeData(json);
        }

        @JavascriptInterface
        public void setReminders(String slotsJson, int minutesBefore) {
            ReminderScheduler.save(MainActivity.this, slotsJson, minutesBefore);
            ReminderScheduler.scheduleAll(MainActivity.this);
        }

        @JavascriptInterface
        public void requestNotificationPermission() {
            if (Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                runOnUiThread(() -> requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF));
            }
        }

        @JavascriptInterface
        public void exportBackup(String json, String fileName) {
            pendingExport = json;
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("application/json");
                i.putExtra(Intent.EXTRA_TITLE, fileName);
                try {
                    startActivityForResult(i, REQ_EXPORT);
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(MainActivity.this, "No file app available", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void importBackup() {
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                try {
                    startActivityForResult(i, REQ_IMPORT);
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(MainActivity.this, "No file app available", Toast.LENGTH_SHORT).show();
                }
            });
        }

        @JavascriptInterface
        public void openUrl(String url) {
            runOnUiThread(() -> openExternal(url));
        }

        @JavascriptInterface
        public void setSystemBars(String statusHex, String navHex, boolean lightStatus, boolean lightNav) {
            runOnUiThread(() -> {
                try {
                    statusSpacer.setBackgroundColor(Color.parseColor(statusHex));
                    navSpacer.setBackgroundColor(Color.parseColor(navHex));
                    Window w = getWindow();
                    if (Build.VERSION.SDK_INT >= 30) {
                        android.view.WindowInsetsController ctrl = w.getInsetsController();
                        if (ctrl != null) {
                            int mask = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                    | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                            int val = (lightStatus ? android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS : 0)
                                    | (lightNav ? android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS : 0);
                            ctrl.setSystemBarsAppearance(val, mask);
                        }
                    } else if (Build.VERSION.SDK_INT >= 27) {
                        View decor = w.getDecorView();
                        int flags = decor.getSystemUiVisibility();
                        if (lightStatus) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                        else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                        if (lightNav) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                        else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                        decor.setSystemUiVisibility(flags);
                    }
                } catch (Exception ignored) {
                }
            });
        }
    }
}
