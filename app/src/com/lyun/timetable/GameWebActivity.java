package com.lyun.timetable;

import android.app.Activity;
import android.app.AlertDialog;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.ByteArrayInputStream;

/** Native host for a bundled original web UI, served over a loopback-only HTTP port. */
public abstract class GameWebActivity extends Activity {

    protected abstract String gameId();

    protected abstract String gameTitle();

    private AssetHttpServer server;
    private WebView webView;
    private ProgressBar progress;
    private String gameUrl;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.setStatusBar(this, 0xFF10131A, false);
        Ui.setNavigationBar(this, 0xFF10131A, false);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF10131A);

        webView = new WebView(this);
        webView.setBackgroundColor(0xFF10131A);
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setBlockNetworkLoads(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                android.util.Log.d("GameWeb", "start " + url);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                android.util.Log.d("GameWeb", "finish " + url);
                if (progress != null) progress.setVisibility(View.GONE);
            }



            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return !url.startsWith("http://127.0.0.1:")
                        && !url.startsWith("about:");
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                android.util.Log.e("GameWeb", "load error " + request.getUrl()
                        + " " + error.getErrorCode() + " " + error.getDescription());
                if (request.isForMainFrame()) {
                    Ui.toast(GameWebActivity.this, "游戏加载失败：" + error.getDescription());
                }
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if ("127.0.0.1".equals(uri.getHost())) return null;
                return new WebResourceResponse("text/plain", "UTF-8",
                        new ByteArrayInputStream(new byte[0]));
            }
        });
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage message) {
                android.util.Log.d("GameWeb", message.message()
                        + " @" + message.sourceId() + ":" + message.lineNumber());
                return true;
            }
        });
        root.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View back = new IconView(this, IconView.Kind.BACK, 0xFFF4F6FA);
        back.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        back.setBackground(Ui.ripple(0x66000000, 99, 0x66FFFFFF));
        back.setClickable(true);
        back.setOnClickListener(v -> handleBack());
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                Ui.dp(this, 38), Ui.dp(this, 38));
        blp.gravity = Gravity.TOP | Gravity.START;
        blp.leftMargin = Ui.dp(this, 8);
        blp.topMargin = Ui.dp(this, 8);
        root.addView(back, blp);

        TextView clear = Ui.text(this, "清缓存", 10, 0xFFF4F6FA, true);
        clear.setGravity(Gravity.CENTER);
        clear.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), 0);
        clear.setBackground(Ui.ripple(0x66000000, 99, 0x66FFFFFF));
        clear.setClickable(true);
        clear.setOnClickListener(v -> confirmClearCache());
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 36));
        clp.gravity = Gravity.TOP | Gravity.END;
        clp.rightMargin = Ui.dp(this, 8);
        clp.topMargin = Ui.dp(this, 9);
        root.addView(clear, clp);

        if ("liferestart".equals(gameId())) {
            TextView secret = Ui.text(this, "人生重开", 10.5f, 0xFFF4F6FA, true);
            secret.setGravity(Gravity.CENTER);
            secret.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
            secret.setBackground(Ui.ripple(0x55000000, 99, 0x44FFFFFF));
            secret.setLongClickable(true);
            secret.setOnLongClickListener(v -> {
                if (webView != null) {
                    webView.evaluateJavascript(
                            "try{localStorage.setItem('cheatmode','aaaxingnai5bot')}catch(e){};location.reload();",
                            null);
                }
                Ui.toast(this, "已解锁「我的命运我做主」隐藏模式");
                return true;
            });
            FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 34));
            tlp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            tlp.topMargin = Ui.dp(this, 10);
            root.addView(secret, tlp);
        }

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(0xFF7FA7FF));
        root.addView(progress, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 2)));

        setContentView(root);
        try {
            int port = "couy".equals(gameId()) ? 17654
                    : "liferestart".equals(gameId()) ? 17656 : 17655;
            java.io.File fileRoot = null;
            String indexPath = gameId() + "/index.html";
            if ("liferestart".equals(gameId())) {
                LocalWebAssets.reset(this, "liferestart");
                fileRoot = LocalWebAssets.install(this, "liferestart");
                indexPath = "index.html";
            }
            server = new AssetHttpServer(this, port, fileRoot);
            gameUrl = server.url(indexPath);
            android.util.Log.d("GameWeb", "loading " + gameUrl);
            webView.loadUrl(gameUrl);
        } catch (Exception e) {
            Ui.toast(this, "本地游戏服务启动失败：" + e.getMessage());
        }
    }

    private void confirmClearCache() {
        new AlertDialog.Builder(this)
                .setTitle("清除游戏缓存")
                .setMessage("会清除《" + gameTitle() + "》的本地进度和 WebView 缓存，不影响其他游戏。")
                .setNegativeButton("取消", null)
                .setPositiveButton("清除", (d, w) -> clearGameCache())
                .show();
    }

    private void clearGameCache() {
        if (webView == null) return;
        webView.evaluateJavascript(
                "try{localStorage.clear();sessionStorage.clear();}catch(e){}", value -> {
                    if (webView == null) return;
                    webView.clearCache(true);
                    webView.clearHistory();
                    webView.clearFormData();
                    if (server != null && gameUrl != null) webView.loadUrl(gameUrl);
                    Ui.toast(this, "已清除" + gameTitle() + "缓存");
                });
    }

    private void handleBack() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else finish();
    }

    @Override
    public void onBackPressed() {
        handleBack();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        if (server != null) {
            server.close();
            server = null;
        }
        super.onDestroy();
    }
}
