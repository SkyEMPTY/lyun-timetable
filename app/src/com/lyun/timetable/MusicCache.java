package com.lyun.timetable;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** LRU audio-file cache for NetEase playback. */
public final class MusicCache {

    private static final String PREFS = "music_cache";
    private static final String DIR = "music";
    private static final int DEFAULT_LIMIT_MB = 512;

    private MusicCache() {
    }

    public static int getLimitMb(Context context) {
        return Math.max(64, prefs(context).getInt("limit_mb", DEFAULT_LIMIT_MB));
    }

    public static void setLimitMb(Context context, int mb) {
        prefs(context).edit().putInt("limit_mb", Math.max(64, mb)).apply();
        prune(context);
    }

    public static File find(Context context, String songId) {
        File file = fileFor(context, songId);
        if (file != null && file.isFile() && file.length() > 0) {
            file.setLastModified(System.currentTimeMillis());
            return file;
        }
        return null;
    }

    /**
     * Download a complete song. Returns null when it cannot be cached within the
     * configured limit; callers can fall back to streaming the remote URL.
     */
    public static File download(Context context, String songId, String url, String cookie) {
        if (url == null || url.isEmpty()) return null;
        File dir = dir(context);
        if (!dir.exists() && !dir.mkdirs()) return null;
        File target = fileFor(context, songId);
        if (target == null) return null;
        if (target.isFile() && target.length() > 0) {
            target.setLastModified(System.currentTimeMillis());
            return target;
        }

        long limitBytes = (long) getLimitMb(context) * 1024L * 1024L;
        File temp = new File(dir, target.getName() + ".part");
        boolean success = false;
        HttpURLConnection conn = null;
        InputStream in = null;
        FileOutputStream out = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent",
                    "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/122.0 Mobile Safari/537.36");
            conn.setRequestProperty("Referer", "https://music.163.com/");
            if (cookie != null && !cookie.isEmpty()) conn.setRequestProperty("Cookie", cookie);
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) return null;
            long contentLength = conn.getContentLengthLong();
            if (contentLength > limitBytes) return null;

            in = conn.getInputStream();
            out = new FileOutputStream(temp);
            byte[] buffer = new byte[32 * 1024];
            long total = 0;
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > limitBytes) {
                    return null;
                }
                out.write(buffer, 0, read);
            }
            out.flush();
            out.close();
            out = null;
            in.close();
            in = null;
            if (total <= 0) return null;
            if (target.exists()) target.delete();
            if (!temp.renameTo(target)) return null;
            success = true;
            target.setLastModified(System.currentTimeMillis());
            prune(context);
            return target;
        } catch (Exception ignored) {
            return null;
        } finally {
            try {
                if (out != null) out.close();
            } catch (Exception ignored) {
            }
            try {
                if (in != null) in.close();
            } catch (Exception ignored) {
            }
            if (conn != null) conn.disconnect();
            if (!success) temp.delete();
        }
    }

    public static long totalBytes(Context context) {
        File dir = dir(context);
        File[] files = dir.listFiles();
        if (files == null) return 0L;
        long total = 0;
        for (File f : files) {
            if (f.isFile() && !f.getName().endsWith(".part")) total += f.length();
        }
        return total;
    }

    public static void prune(Context context) {
        File dir = dir(context);
        File[] files = dir.listFiles();
        if (files == null) return;
        long limit = (long) getLimitMb(context) * 1024L * 1024L;
        long total = 0;
        List<File> all = new ArrayList<>();
        for (File f : files) {
            if (!f.isFile()) continue;
            if (f.getName().endsWith(".part")) {
                if (System.currentTimeMillis() - f.lastModified() > 60 * 60 * 1000L) f.delete();
                continue;
            }
            total += f.length();
            all.add(f);
        }
        if (total <= limit) return;
        Collections.sort(all, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return Long.compare(a.lastModified(), b.lastModified());
            }
        });
        for (File f : all) {
            if (total <= limit) break;
            long length = f.length();
            if (f.delete()) total -= length;
        }
    }

    public static void clear(Context context) {
        File[] files = dir(context).listFiles();
        if (files == null) return;
        for (File f : files) f.delete();
    }

    public static String formatMb(Context context) {
        return formatSize((long) getLimitMb(context) * 1024L * 1024L);
    }

    public static String formatUsage(Context context) {
        return formatSize(totalBytes(context));
    }

    public static String formatSize(long bytes) {
        double mb = bytes / (1024.0 * 1024.0);
        if (mb >= 1024.0) {
            double gb = mb / 1024.0;
            return String.format(Locale.ROOT, gb >= 10 ? "%.1f GB" : "%.2f GB", gb);
        }
        return String.format(Locale.ROOT, mb >= 10 ? "%.1f MB" : "%.1f MB", mb);
    }

    private static File dir(Context context) {
        File base = new File(context.getCacheDir(), DIR);
        if (!base.exists()) base.mkdirs();
        return base;
    }

    private static File fileFor(Context context, String songId) {
        if (songId == null || songId.isEmpty()) return null;
        String safe = songId.replaceAll("[^a-zA-Z0-9_-]", "_");
        return new File(dir(context), safe + ".mp3");
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
