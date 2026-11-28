package com.lyun.timetable;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class Live2DWebAssets {
    private Live2DWebAssets() {}

    public static File ensure(Context c) {
        File dir = new File(c.getFilesDir(), "live2d_web");
        File index = new File(dir, "index.html");
        if (index.exists()) return dir;
        dir.mkdirs();
        try (ZipInputStream zin = new ZipInputStream(c.getAssets().open("live2d_web.zip"))) {
            ZipEntry e;
            byte[] buf = new byte[16384];
            while ((e = zin.getNextEntry()) != null) {
                String name = e.getName().replace('\\', '/');
                if (name.startsWith("schemes/") || name.startsWith("thumbs/")) continue;
                File f = new File(dir, name);
                String leaf = name.substring(name.lastIndexOf('/') + 1);
                if (e.isDirectory() || !leaf.contains(".")) {
                    if (f.exists() && !f.isDirectory()) f.delete();
                    f.mkdirs();
                    continue;
                }
                File p = f.getParentFile();
                if (p != null) p.mkdirs();
                try (FileOutputStream out = new FileOutputStream(f)) {
                    int n;
                    while ((n = zin.read(buf)) > 0) out.write(buf, 0, n);
                }
            }
        } catch (Exception ignored) {
        }
        return dir;
    }
}
