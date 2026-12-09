package com.lyun.timetable;

import android.content.Context;
import android.content.res.AssetManager;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Loopback-only HTTP server that serves the bundled original game UI from APK assets. */
public final class AssetHttpServer implements Closeable {

    private final AssetManager assets;
    private final java.io.File fileRoot;
    private volatile ServerSocket server;
    private volatile int port;
    private volatile boolean closed;
    private Thread thread;

    public AssetHttpServer(Context context, int preferredPort) throws IOException {
        this(context, preferredPort, null);
    }

    public AssetHttpServer(Context context, int preferredPort, java.io.File fileRoot)
            throws IOException {
        this.assets = context.getApplicationContext().getAssets();
        this.fileRoot = fileRoot;
        final CountDownLatch ready = new CountDownLatch(1);
        final IOException[] failure = new IOException[1];
        thread = new Thread(() -> {
            try {
                ServerSocket socket = new ServerSocket();
                socket.setReuseAddress(true);
                try {
                    socket.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"),
                            preferredPort), 16);
                } catch (IOException bindError) {
                    socket.bind(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 16);
                }
                server = socket;
                port = socket.getLocalPort();
                ready.countDown();
                while (!closed) {
                    Socket client;
                    try {
                        client = socket.accept();
                    } catch (IOException e) {
                        break;
                    }
                    handle(client);
                }
            } catch (IOException e) {
                failure[0] = e;
                ready.countDown();
            }
        }, "local-game-http");
        thread.setDaemon(true);
        thread.start();
        try {
            if (!ready.await(3, TimeUnit.SECONDS)) throw new IOException("本地服务启动超时");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("本地服务启动中断");
        }
        if (failure[0] != null) throw failure[0];
        if (port <= 0) throw new IOException("本地服务端口无效");
    }

    public String url(String path) {
        return "http://127.0.0.1:" + port + "/" + path;
    }

    public String host() {
        return "127.0.0.1";
    }

    private void handle(Socket client) {
        try (Socket socket = client) {
            socket.setSoTimeout(5000);
            InputStream in = socket.getInputStream();
            ByteArrayOutputStream request = new ByteArrayOutputStream();
            byte[] buffer = new byte[1024];
            int read;
            while ((read = in.read(buffer)) != -1) {
                request.write(buffer, 0, read);
                byte[] data = request.toByteArray();
                if (data.length > 3 && data[data.length - 4] == '\r'
                        && data[data.length - 3] == '\n'
                        && data[data.length - 2] == '\r'
                        && data[data.length - 1] == '\n') break;
                if (data.length > 16 * 1024) break;
            }
            String head = request.toString(StandardCharsets.UTF_8.name());
            String[] lines = head.split("\r\n");
            if (lines.length == 0) {
                writeError(socket.getOutputStream(), 400, "Bad Request");
                return;
            }
            String[] parts = lines[0].split(" ");
            if (parts.length < 2 || !"GET".equalsIgnoreCase(parts[0])) {
                writeError(socket.getOutputStream(), 405, "Method Not Allowed");
                return;
            }
            String path = parts[1];
            int query = path.indexOf('?');
            if (query >= 0) path = path.substring(0, query);
            path = URLDecoder.decode(path, "UTF-8");
            if (path.startsWith("/")) path = path.substring(1);
            if (path.isEmpty() || path.endsWith("/")) path += "index.html";
            if (path.contains("..") || path.startsWith("/")) {
                writeError(socket.getOutputStream(), 403, "Forbidden");
                return;
            }
            byte[] body;
            try {
                if (fileRoot != null) {
                    java.io.File file = new java.io.File(fileRoot, path);
                    String base = fileRoot.getCanonicalPath();
                    if (!file.getCanonicalPath().startsWith(base)) {
                        throw new IOException("outside root");
                    }
                    try (InputStream fin = new java.io.FileInputStream(file)) {
                        body = readAll(fin);
                    }
                } else {
                    try (InputStream asset = assets.open(path)) {
                        body = readAll(asset);
                    }
                }
            } catch (IOException e) {
                android.util.Log.e("AssetHttp", "404 [" + path + "] " + e);
                writeError(socket.getOutputStream(), 404, "Not Found");
                return;
            }
            OutputStream out = new BufferedOutputStream(socket.getOutputStream());
            String mime = mime(path);
            String header = "HTTP/1.1 200 OK\r\n"
                    + "Content-Type: " + mime + "\r\n"
                    + "Content-Length: " + body.length + "\r\n"
                    + "Cache-Control: no-cache\r\n"
                    + "Access-Control-Allow-Origin: *\r\n"
                    + "Connection: close\r\n\r\n";
            out.write(header.getBytes(StandardCharsets.UTF_8));
            out.write(body);
            out.flush();
        } catch (Exception ignored) {
        }
    }

    private byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[16 * 1024];
        int read;
        while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
        return out.toByteArray();
    }

    private void writeError(OutputStream out, int code, String message) throws IOException {
        byte[] body = message.getBytes(StandardCharsets.UTF_8);
        String header = "HTTP/1.1 " + code + " " + message + "\r\n"
                + "Content-Type: text/plain; charset=utf-8\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Connection: close\r\n\r\n";
        out.write(header.getBytes(StandardCharsets.UTF_8));
        out.write(body);
        out.flush();
    }

    private String mime(String path) {
        String p = path.toLowerCase(Locale.ROOT);
        if (p.endsWith(".html") || p.endsWith(".htm")) return "text/html; charset=utf-8";
        if (p.endsWith(".css")) return "text/css; charset=utf-8";
        if (p.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (p.endsWith(".json")) return "application/json; charset=utf-8";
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

    @Override
    public void close() {
        closed = true;
        ServerSocket socket = server;
        if (socket != null) {
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }
        server = null;
    }
}
