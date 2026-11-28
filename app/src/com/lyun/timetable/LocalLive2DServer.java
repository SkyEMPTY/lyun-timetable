package com.lyun.timetable;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;

/** Serves the extracted Live2D framework over localhost so ES modules and fetch work in WebView. */
public class LocalLive2DServer {
    private final File root;
    private ServerSocket server;
    private Thread thread;
    private volatile boolean running;

    public LocalLive2DServer(File root) {
        this.root = root;
    }

    public int start() throws Exception {
        server = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        running = true;
        thread = new Thread(() -> {
            while (running) {
                try {
                    Socket s = server.accept();
                    new Thread(() -> handle(s), "live2d-http").start();
                } catch (Exception ignored) {
                }
            }
        }, "live2d-server");
        thread.setDaemon(true);
        thread.start();
        return server.getLocalPort();
    }

    private void handle(Socket s) {
        try (Socket socket = s;
             BufferedInputStream in = new BufferedInputStream(socket.getInputStream());
             OutputStream out = new BufferedOutputStream(socket.getOutputStream())) {
            StringBuilder head = new StringBuilder();
            int b;
            while ((b = in.read()) != -1) {
                head.append((char) b);
                if (head.length() >= 4 && head.substring(head.length() - 4).equals("\r\n\r\n")) break;
                if (head.length() > 8192) break;
            }
            String first = head.toString().split("\r\n")[0];
            String[] bits = first.split(" ");
            String path = bits.length > 1 ? bits[1] : "/";
            int q = path.indexOf('?');
            if (q >= 0) path = path.substring(0, q);
            if (path.equals("/")) path = "/index.html";
            path = java.net.URLDecoder.decode(path, "UTF-8");
            File f = new File(root, path.replace("/", File.separator));
            if (!f.getCanonicalPath().startsWith(root.getCanonicalPath()) || !f.isFile()) {
                byte[] msg = "not found".getBytes("UTF-8");
                out.write(("HTTP/1.1 404 Not Found\r\nContent-Length: " + msg.length
                        + "\r\nConnection: close\r\n\r\n").getBytes("ASCII"));
                out.write(msg);
                out.flush();
                return;
            }
            String mime = path.endsWith(".js") ? "text/javascript; charset=utf-8"
                    : path.endsWith(".json") ? "application/json; charset=utf-8"
                    : path.endsWith(".html") ? "text/html; charset=utf-8"
                    : path.endsWith(".css") ? "text/css; charset=utf-8"
                    : path.endsWith(".png") ? "image/png"
                    : path.endsWith(".webp") ? "image/webp" : "application/octet-stream";
            out.write(("HTTP/1.1 200 OK\r\nContent-Type: " + mime
                    + "\r\nContent-Length: " + f.length()
                    + "\r\nCache-Control: no-cache\r\nConnection: close\r\n\r\n").getBytes("ASCII"));
            try (InputStream fin = new FileInputStream(f)) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = fin.read(buf)) > 0) out.write(buf, 0, n);
            }
            out.flush();
        } catch (Exception ignored) {
        }
    }

    public void stop() {
        running = false;
        try {
            if (server != null) server.close();
        } catch (Exception ignored) {
        }
    }
}
