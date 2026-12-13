package com.fungyuet.tvlauncher;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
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

    // 指向你的正式云端电视门户
    private static final String PORTAL_URL = "http://fy9999.top/tv_index.php";

    private WebView mainWebView;
    private WebView splashView;
    private boolean splashDismissed = false;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 全屏沉浸常亮，无状态栏无导航栏
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        hideSystemUI();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#07090F"));

        // 1. 底层主业务 WebView
        mainWebView = new WebView(this);
        mainWebView.setBackgroundColor(Color.parseColor("#07090F"));
        setupWebSettings(mainWebView);
        mainWebView.addJavascriptInterface(new HotelBridge(this), "HotelTV");

        mainWebView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                // ⚡ 极速揭幕机制：只要 DOM 框架加载到 35% 立即丝滑切入主界面，绝不等大视频卡死！
                if (newProgress >= 35 && !splashDismissed) {
                    handler.postDelayed(() -> dismissSplash(), 350);
                }
            }
        });

        mainWebView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                dismissSplash();
            }
        });

        // 2. 顶层 Bozz OS 高定开机启动屏（直接加载数据库/服务器 logo.png + Bozz OS + bozzcloud.com）
        splashView = new WebView(this);
        splashView.setBackgroundColor(Color.parseColor("#07090F"));
        setupWebSettings(splashView);
        String bootHtml = "<!DOCTYPE html><html><head><meta charset='utf-8'><style>" +
                "*{box-sizing:border-box;margin:0;padding:0;user-select:none;}" +
                "body{width:100vw;height:100vh;overflow:hidden;background:radial-gradient(circle at 50% 42%,#131b2e 0%,#07090f 70%);" +
                "display:flex;flex-direction:column;align-items:center;justify-content:center;font-family:-apple-system,BlinkMacSystemFont,'SF Pro Display',sans-serif;color:#fff;}" +
                ".logo-wrap{position:relative;width:116px;height:116px;margin-bottom:26px;display:flex;align-items:center;justify-content:center;}" +
                ".logo-wrap img{width:100%;height:100%;object-fit:contain;filter:drop-shadow(0 14px 32px rgba(56,189,248,0.35));animation:floatIn 0.8s ease-out;}" +
                ".fallback-b{display:none;width:104px;height:104px;border-radius:28px;background:linear-gradient(135deg,#0ea5e9,#2563eb);" +
                "align-items:center;justify-content:center;font-size:56px;font-weight:900;color:#fff;box-shadow:0 14px 35px rgba(37,99,235,0.45);}" +
                "h1{font-size:44px;font-weight:800;letter-spacing:4px;background:linear-gradient(180deg,#ffffff 20%,#cbd5e1 100%);" +
                "-webkit-background-clip:text;-webkit-text-fill-color:transparent;margin-bottom:10px;}" +
                "p{font-size:16px;font-weight:600;letter-spacing:3.5px;color:#38bdf8;opacity:0.9;text-transform:lowercase;}" +
                ".bar{width:140px;height:2px;background:rgba(255,255,255,0.1);border-radius:4px;margin-top:34px;overflow:hidden;}" +
                ".bar::after{content:'';display:block;width:55%;height:100%;background:linear-gradient(90deg,transparent,#38bdf8,transparent);animation:scan 1.1s infinite ease-in-out;}" +
                "@keyframes scan{0%{transform:translateX(-120%);}100%{transform:translateX(220%);}}" +
                "@keyframes floatIn{from{opacity:0;transform:scale(0.88);}to{opacity:1;transform:scale(1);}}" +
                "</style></head><body>" +
                "<div class='logo-wrap'>" +
                "<img src='http://fy9999.top/tv_index.php?bozz_boot_logo=1' onerror=\"this.style.display='none';document.getElementById('fb').style.display='flex';\">" +
                "<div id='fb' class='fallback-b'>B</div>" +
                "</div>" +
                "<h1>Bozz OS</h1>" +
                "<p>bozzcloud.com</p>" +
                "<div class='bar'></div>" +
                "</body></html>";
        splashView.loadDataWithBaseURL("http://fy9999.top/", bootHtml, "text/html", "UTF-8", null);

        root.addView(mainWebView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(splashView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);

        // 加载主界面（附带时间戳彻底防止旧缓存）
        SharedPreferences sp = getSharedPreferences("fy_tv_prefs", MODE_PRIVATE);
        String savedRoom = sp.getString("room_no", "");
        String targetUrl = PORTAL_URL + "?_boot=" + System.currentTimeMillis();
        if (!savedRoom.isEmpty()) {
            targetUrl += "&room=" + UriEncode(savedRoom);
        }
        mainWebView.loadUrl(targetUrl);
        mainWebView.requestFocus();

        // 🛡️ 双重防卡死硬兜底：最多 2.0 秒必定丝滑揭开 Bozz OS 启动屏进入电视主界面，永不卡“同步数据”！
        handler.postDelayed(this::dismissSplash, 2000);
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
        fadeOut.setDuration(420);
        fadeOut.setFillAfter(true);
        splashView.startAnimation(fadeOut);
        handler.postDelayed(() -> {
            if (splashView != null) {
                splashView.setVisibility(View.GONE);
                splashView.destroy();
                splashView = null;
            }
            if (mainWebView != null) mainWebView.requestFocus();
        }, 430);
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

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (mainWebView != null) {
                mainWebView.evaluateJavascript(
                        "window.dispatchEvent(new KeyboardEvent('keydown',{key:'Escape',keyCode:4}));", null);
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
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
                Intent intent = pm.getLaunchIntentForPackage(pkg);
                if (intent == null) intent = pm.getLeanbackLaunchIntentForPackage(pkg);
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(intent);
                    return true;
                }
            }
            return false;
        }

        @JavascriptInterface
        public void openSettings() {
            Intent intent = new Intent(Settings.ACTION_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(intent);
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
