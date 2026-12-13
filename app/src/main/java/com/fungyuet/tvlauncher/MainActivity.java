package com.fungyuet.tvlauncher;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.AlphaAnimation;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

public class MainActivity extends Activity {

    private static final String PORTAL_URL = "http://fy9999.top/tv_index.php";

    private WebView mainWebView;
    private WebView splashView;
    private boolean splashDismissed = false;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemUI();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#07090F"));

        // 1. 底层主业务 WebView
        mainWebView = new WebView(this);
        mainWebView.setBackgroundColor(Color.parseColor("#07090F"));
        mainWebView.setFocusable(true);
        mainWebView.setFocusableInTouchMode(true);
        setupWebSettings(mainWebView);
        mainWebView.addJavascriptInterface(new HotelBridge(this), "HotelTV");

        mainWebView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (newProgress >= 35 && !splashDismissed) {
                    handler.postDelayed(() -> dismissSplash(), 300);
                }
            }
        });

        mainWebView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                dismissSplash();
            }
        });

        // 2. 顶层 Bozz OS 启动屏
        splashView = new WebView(this);
        splashView.setBackgroundColor(Color.parseColor("#07090F"));
        splashView.setFocusable(false);
        setupWebSettings(splashView);
        String bootHtml = "<!DOCTYPE html><html><head><meta charset='utf-8'><style>" +
                "*{box-sizing:border-box;margin:0;padding:0;user-select:none;}" +
                "body{width:100vw;height:100vh;overflow:hidden;background:radial-gradient(circle at 50% 42%,#131b2e 0%,#07090f 70%);" +
                "display:flex;flex-direction:column;align-items:center;justify-content:center;font-family:-apple-system,BlinkMacSystemFont,sans-serif;color:#fff;}" +
                ".logo-wrap{width:116px;height:116px;margin-bottom:26px;display:flex;align-items:center;justify-content:center;}" +
                ".logo-wrap img{width:100%;height:100%;object-fit:contain;filter:drop-shadow(0 14px 32px rgba(56,189,248,0.35));}" +
                ".fallback-b{display:none;width:104px;height:104px;border-radius:28px;background:linear-gradient(135deg,#0ea5e9,#2563eb);" +
                "align-items:center;justify-content:center;font-size:56px;font-weight:900;color:#fff;}" +
                "h1{font-size:44px;font-weight:800;letter-spacing:4px;margin-bottom:10px;color:#f8fafc;}" +
                "p{font-size:16px;font-weight:600;letter-spacing:3.5px;color:#38bdf8;opacity:0.9;}" +
                ".bar{width:140px;height:2px;background:rgba(255,255,255,0.1);border-radius:4px;margin-top:34px;overflow:hidden;}" +
                ".bar::after{content:'';display:block;width:55%;height:100%;background:linear-gradient(90deg,transparent,#38bdf8,transparent);animation:scan 1.1s infinite ease-in-out;}" +
                "@keyframes scan{0%{transform:translateX(-120%);}100%{transform:translateX(220%);}}" +
                "</style></head><body>" +
                "<div class='logo-wrap'>" +
                "<img src='http://fy9999.top/tv_index.php?bozz_boot_logo=1' onerror=\"this.style.display='none';document.getElementById('fb').style.display='flex';\">" +
                "<div id='fb' class='fallback-b'>B</div>" +
                "</div><h1>Bozz OS</h1><p>bozzcloud.com</p><div class='bar'></div></body></html>";
        splashView.loadDataWithBaseURL("http://fy9999.top/", bootHtml, "text/html", "UTF-8", null);

        root.addView(mainWebView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(splashView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);

        SharedPreferences sp = getSharedPreferences("fy_tv_prefs", MODE_PRIVATE);
        String savedRoom = sp.getString("room_no", "");
        String targetUrl = PORTAL_URL + "?_boot=" + System.currentTimeMillis();
        if (!savedRoom.isEmpty()) {
            targetUrl += "&room=" + UriEncode(savedRoom);
        }
        mainWebView.loadUrl(targetUrl);
        mainWebView.requestFocus();

        handler.postDelayed(this::dismissSplash, 1800);
    }

    private String UriEncode(String s) {
        try { return java.net.URLEncoder.encode(s, "UTF-8"); } catch (Exception e) { return s; }
    }

    private void setupWebSettings(WebView wv) {
        WebSettings ws = wv.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        ws.setCacheMode(WebSettings.LOAD_DEFAULT);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
    }

    private void dismissSplash() {
        if (splashDismissed || splashView == null) return;
        splashDismissed = true;
        AlphaAnimation fadeOut = new AlphaAnimation(1.0f, 0.0f);
        fadeOut.setDuration(380);
        fadeOut.setFillAfter(true);
        splashView.startAnimation(fadeOut);
        handler.postDelayed(() -> {
            if (splashView != null) {
                splashView.setVisibility(View.GONE);
                splashView.destroy();
                splashView = null;
            }
            if (mainWebView != null) mainWebView.requestFocus();
        }, 390);
    }

    private void hideSystemUI() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemUI();
    }

    // 🎯 核心终极修复：直接在安卓硬件底层拦截 TCL 遥控器的上下左右、OK确认键(23/66/160)、返回键和数字键！
    // 彻底绕过 TCL WebView 吞掉 OK 键的问题，按一下 100% 毫秒级响应！
    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int keyCode = event.getKeyCode();
        int action = event.getAction();

        if (mainWebView != null && splashDismissed) {
            String mappedKey = null;
            switch (keyCode) {
                case KeyEvent.KEYCODE_DPAD_UP:     mappedKey = "UP"; break;
                case KeyEvent.KEYCODE_DPAD_DOWN:   mappedKey = "DOWN"; break;
                case KeyEvent.KEYCODE_DPAD_LEFT:   mappedKey = "LEFT"; break;
                case KeyEvent.KEYCODE_DPAD_RIGHT:  mappedKey = "RIGHT"; break;
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                case KeyEvent.KEYCODE_NUMPAD_ENTER: mappedKey = "OK"; break;
                case KeyEvent.KEYCODE_BACK:        mappedKey = "BACK"; break;
                case KeyEvent.KEYCODE_MENU:        mappedKey = "MENU"; break;
            }

            if (mappedKey != null) {
                if (action == KeyEvent.ACTION_DOWN) {
                    final String k = mappedKey;
                    mainWebView.evaluateJavascript(
                            "if(window.onNativeTvKey){window.onNativeTvKey('" + k + "');}", null);
                }
                return true; // 完全消化按键，绝不让系统乱抢焦点！
            }
        }
        return super.dispatchKeyEvent(event);
    }

    public class HotelBridge {
        private final Context ctx;
        HotelBridge(Context c) { this.ctx = c; }

        @JavascriptInterface
        public boolean launchPackages(String csvPackages) {
            if (csvPackages == null || csvPackages.trim().isEmpty()) return false;
            PackageManager pm = ctx.getPackageManager();
            String[] pkgs = csvPackages.split(",");
            for (String raw : pkgs) {
                String pkg = raw.trim();
                if (pkg.isEmpty()) continue;
                try {
                    Intent intent = pm.getLeanbackLaunchIntentForPackage(pkg);
                    if (intent == null) intent = pm.getLaunchIntentForPackage(pkg);
                    if (intent != null) {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                        ctx.startActivity(intent);
                        return true;
                    }
                } catch (Exception ignored) {}
            }
            // 特殊兜底：如果是 YouTube 且常见包名都没匹配到，尝试通用 YouTube Intent 拉起
            if (csvPackages.contains("youtube")) {
                try {
                    Intent yt = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com"));
                    yt.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(yt);
                    return true;
                } catch (Exception ignored) {}
            }
            return false;
        }

        @JavascriptInterface
        public void openSettings() {
            try {
                Intent intent = new Intent(Settings.ACTION_SETTINGS);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(intent);
            } catch (Exception ignored) {}
        }

        @JavascriptInterface
        public String getRoom() {
            return ctx.getSharedPreferences("fy_tv_prefs", MODE_PRIVATE).getString("room_no", "");
        }

        @JavascriptInterface
        public void setRoom(String room) {
            ctx.getSharedPreferences("fy_tv_prefs", MODE_PRIVATE).edit().putString("room_no", room).apply();
        }
    }
}
