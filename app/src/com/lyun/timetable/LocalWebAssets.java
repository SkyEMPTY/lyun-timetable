package com.lyun.timetable;

import android.content.Context;
import android.content.res.AssetManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Copies a bundled web game to app-private files so WebView can open it reliably. */
public final class LocalWebAssets {

    private LocalWebAssets() {
    }

    public static void reset(Context context, String assetDir) {
        delete(new File(context.getFilesDir(), "webgame_" + assetDir));
    }

    public static File install(Context context, String assetDir) throws IOException {
        File target = new File(context.getFilesDir(), "webgame_" + assetDir);
        File index = new File(target, "index.html");
        if (index.isFile() && index.length() > 100
                && new File(target, "assets").isDirectory()) return target;
        delete(target);
        if (!target.mkdirs() && !target.isDirectory()) {
            throw new IOException("无法创建游戏目录");
        }
        try (InputStream raw = context.getAssets().open(assetDir + ".zip");
             ZipInputStream zip = new ZipInputStream(raw)) {
            ZipEntry entry;
            byte[] buffer = new byte[16 * 1024];
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory()) continue;
                String name = entry.getName();
                if (name.contains("..")) continue;
                File out = new File(target, name);
                File parent = out.getParentFile();
                if (parent != null && !parent.isDirectory() && !parent.mkdirs()) continue;
                try (FileOutputStream stream = new FileOutputStream(out)) {
                    int read;
                    while ((read = zip.read(buffer)) != -1) stream.write(buffer, 0, read);
                }
            }
        } catch (IOException zipError) {
            // Older packages may only have the asset directory.
            copyDir(context.getAssets(), assetDir, target);
        }
        if (!index.isFile()) throw new IOException("游戏入口缺失");
        return target;
    }

    private static void copyDir(AssetManager am, String assetPath, File target) throws IOException {
        String[] children = am.list(assetPath);
        if (children == null || children.length == 0) {
            copyFile(am, assetPath, target);
            return;
        }
        for (String child : children) {
            String childAsset = assetPath + "/" + child;
            String[] nested = am.list(childAsset);
            if (nested != null && nested.length > 0) {
                File dir = new File(target, child);
                if (!dir.mkdirs() && !dir.isDirectory()) throw new IOException("无法创建目录 " + dir);
                copyDir(am, childAsset, dir);
            } else {
                copyFile(am, childAsset, new File(target, child));
            }
        }
    }

    private static void copyFile(AssetManager am, String assetPath, File target) throws IOException {
        File parent = target.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("无法创建目录 " + parent);
        }
        try (InputStream in = am.open(assetPath); FileOutputStream out = new FileOutputStream(target)) {
            byte[] buffer = new byte[16 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
        }
    }

    private static void delete(File file) {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) for (File child : children) delete(child);
        }
        file.delete();
    }
}
