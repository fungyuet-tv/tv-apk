package com.fungyuet.tvlauncher;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.http.SslError;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    private static final String DEFAULT_HOME_URL = "http://fy9999.top/tv_index.php";

    private WebView webView;
    private LinearLayout splashOverlay;
    private TextView statusText;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean isPageLoadedOk = false;
    private boolean hasLoadError = false;

    @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemUI();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0B0C0E"));

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#0B0C0E"));
        setupWebView();
        root.addView(webView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        splashOverlay = buildLuxurySplash();
        root.addView(splashOverlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        setContentView(root);
        tryLoadPortal();
    }

    private LinearLayout buildLuxurySplash() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackgroundColor(Color.parseColor("#0B0C0E"));

        TextView kicker = new TextView(this);
        kicker.setText("WELCOME TO");
        kicker.setTextColor(Color.parseColor("#E5C07B"));
        kicker.setTextSize(14);
        kicker.setLetterSpacing(0.35f);
        kicker.setGravity(Gravity.CENTER);

        TextView title = new TextView(this);
        title.setText("枫悦度假酒店 · FUNG YUET RESORT");
        title.setTextColor(Color.WHITE);
        title.setTextSize(34);
        title.getPaint().setFakeBoldText(true);
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, 18, 0, 12);

        TextView khmer = new TextView(this);
        khmer.setText("ហ្វុង យៀត រីសត ហូថែល");
        khmer.setTextColor(Color.parseColor("#F5E6C8"));
        khmer.setTextSize(18);
        khmer.setGravity(Gravity.CENTER);
        khmer.setPadding(0, 0, 0, 48);

        statusText = new TextView(this);
        statusText.setText("正在连接客房专属高速网络...");
        statusText.setTextColor(Color.parseColor("#8E8E93"));
        statusText.setTextSize(14);
        statusText.setGravity(Gravity.CENTER);

        box.addView(kicker);
        box.addView(title);
        box.addView(khmer);
        box.addView(statusText);
        return box;
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setCacheMode(WebSettings.LOAD_NO_CACHE);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);

        webView.addJavascriptInterface(new HotelJsBridge(), "HotelTV");
        webView.setWebChromeClient(new WebChromeClient());

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (!hasLoadError && url != null && !url.startsWith("about:blank")) {
                    isPageLoadedOk = true;
                    String savedRoom = getSavedRoom();
                    webView.evaluateJavascript("if(localStorage.getItem('tv_room_no')!=='" + savedRoom + "'){localStorage.setItem('tv_room_no','" + savedRoom + "');}", null);
                    splashOverlay.animate().alpha(0f).setDuration(420).withEndAction(new Runnable() {
                        @Override
                        public void run() {
                            splashOverlay.setVisibility(View.GONE);
                            webView.requestFocus();
                        }
                    }).start();
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    handleMainFrameError();
                }
            }

            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                handleMainFrameError();
            }

            @Override
            public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                handler.proceed();
            }
        });
    }

    private void handleMainFrameError() {
        hasLoadError = true;
        isPageLoadedOk = false;
        webView.loadUrl("about:blank");
        splashOverlay.setAlpha(1f);
        splashOverlay.setVisibility(View.VISIBLE);
        statusText.setText("正在同步客房专属网络，请稍候...");
        handler.removeCallbacks(retryRunnable);
        handler.postDelayed(retryRunnable, 1800);
    }

    private final Runnable retryRunnable = new Runnable() {
        @Override
        public void run() {
            tryLoadPortal();
        }
    };

    private void tryLoadPortal() {
        handler.removeCallbacks(retryRunnable);
        if (!isNetworkAvailable()) {
            splashOverlay.setAlpha(1f);
            splashOverlay.setVisibility(View.VISIBLE);
            statusText.setText("正在等待网络就绪 (LAN / Wi-Fi)...");
            handler.postDelayed(retryRunnable, 1500);
            return;
        }
        hasLoadError = false;
        String room = getSavedRoom();
        String baseUrl = getSavedUrl();
        webView.loadUrl(baseUrl + "?room=" + room + "&v=" + System.currentTimeMillis());
    }

    private boolean isNetworkAvailable() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) return false;
        NetworkInfo info = cm.getActiveNetworkInfo();
        return info != null && info.isConnected();
    }

    private String getSavedRoom() {
        SharedPreferences sp = getSharedPreferences("fy_tv_prefs", MODE_PRIVATE);
        return sp.getString("room_no", "VIP");
    }

    private String getSavedUrl() {
        SharedPreferences sp = getSharedPreferences("fy_tv_prefs", MODE_PRIVATE);
        return sp.getString("portal_url", DEFAULT_HOME_URL);
    }

    public class HotelJsBridge {
        @JavascriptInterface
        public String getRoom() {
            return getSavedRoom();
        }

        @JavascriptInterface
        public void setRoom(String roomNo) {
            if (roomNo == null || roomNo.trim().isEmpty()) roomNo = "VIP";
            getSharedPreferences("fy_tv_prefs", MODE_PRIVATE)
                    .edit().putString("room_no", roomNo.trim()).apply();
        }

        @JavascriptInterface
        public void setPortalUrl(String newUrl) {
            if (newUrl != null && newUrl.startsWith("http")) {
                getSharedPreferences("fy_tv_prefs", MODE_PRIVATE)
                        .edit().putString("portal_url", newUrl.trim()).apply();
            }
        }

        @JavascriptInterface
        public boolean launchPackages(String csvPackages) {
            if (csvPackages == null) return false;
            PackageManager pm = getPackageManager();
            String[] pkgs = csvPackages.split(",");
            for (String raw : pkgs) {
                String pkg = raw.trim();
                if (pkg.isEmpty()) continue;
                Intent intent = pm.getLaunchIntentForPackage(pkg);
                if (intent == null) {
                    intent = pm.getLeanbackLaunchIntentForPackage(pkg);
                }
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                    return true;
                }
            }
            return false;
        }

        @JavascriptInterface
        public void openSettings() {
            Intent intent = new Intent(Settings.ACTION_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            String curUrl = webView.getUrl();
            if (curUrl != null && !curUrl.contains("tv_index.php") && webView.canGoBack()) {
                webView.goBack();
                return true;
            }
            webView.evaluateJavascript("document.dispatchEvent(new KeyboardEvent('keydown',{'key':'Escape','keyCode':27}));", null);
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUI();
        if (!isPageLoadedOk) {
            tryLoadPortal();
        }
    }

    private void hideSystemUI() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }
}
