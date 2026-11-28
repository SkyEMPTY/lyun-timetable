package com.lyun.timetable;

import android.content.Context;
import android.net.Uri;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Locale;

/** Serves a bundled web game from APK assets under a private virtual origin. */
public class GameWebViewClient extends WebViewClient {

    public static String host(String game) {
        return game + ".appassets.local";
    }

    public static String origin(String game) {
        return "https://" + host(game);
    }
    private final Context context;
    private final String game;
    private final Runnable onFinished;

    public GameWebViewClient(Context context, String game, Runnable onFinished) {
        this.context = context.getApplicationContext();
        this.game = game;
        this.onFinished = onFinished;
    }

    public static String startUrl(String game) {
        return origin(game) + "/" + game + "/index.html";
    }

    @Override
    public void onPageFinished(WebView view, String url) {
        super.onPageFinished(view, url);
        if (onFinished != null) onFinished.run();
    }

    @Override
    public boolean shouldOverrideUrlLoading(WebView view, String url) {
        return !url.startsWith(origin(game) + "/" + game + "/")
                && !url.startsWith("about:");
    }

    @Override
    public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
        Uri uri = request.getUrl();
        if (!host(game).equalsIgnoreCase(uri.getHost())) return blocked();
        String path = uri.getPath();
        if (path == null) return notFound();
        String prefix = "/" + game + "/";
        if (!path.startsWith(prefix)) return notFound();
        String relative = path.substring(prefix.length());
        if (relative.isEmpty()) relative = "index.html";
        if (relative.contains("..")) return notFound();
        String assetPath = game + "/" + relative;
        try {
            InputStream stream = context.getAssets().open(assetPath);
            return new WebResourceResponse(mime(relative), encoding(relative), stream);
        } catch (Exception e) {
            return notFound();
        }
    }

    private WebResourceResponse blocked() {
        return new WebResourceResponse("text/plain", "UTF-8",
                new ByteArrayInputStream(new byte[0]));
    }

    private WebResourceResponse notFound() {
        return new WebResourceResponse("text/plain", "UTF-8",
                new ByteArrayInputStream("Not found".getBytes()));
    }

    private String encoding(String path) {
        String p = path.toLowerCase(Locale.ROOT);
        if (p.endsWith(".png") || p.endsWith(".jpg") || p.endsWith(".jpeg")
                || p.endsWith(".gif") || p.endsWith(".webp") || p.endsWith(".ico")) return null;
        return "UTF-8";
    }

    private String mime(String path) {
        String p = path.toLowerCase(Locale.ROOT);
        if (p.endsWith(".html") || p.endsWith(".htm")) return "text/html";
        if (p.endsWith(".css")) return "text/css";
        if (p.endsWith(".js")) return "application/javascript";
        if (p.endsWith(".json")) return "application/json";
        if (p.endsWith(".png")) return "image/png";
        if (p.endsWith(".jpg") || p.endsWith(".jpeg")) return "image/jpeg";
        if (p.endsWith(".gif")) return "image/gif";
        if (p.endsWith(".webp")) return "image/webp";
        if (p.endsWith(".svg")) return "image/svg+xml";
        if (p.endsWith(".woff")) return "font/woff";
        if (p.endsWith(".woff2")) return "font/woff2";
        if (p.endsWith(".ttf")) return "font/ttf";
        return "application/octet-stream";
    }
}
