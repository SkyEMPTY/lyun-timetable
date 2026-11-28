package com.lyun.timetable;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

/** Read-only SQLite dictionary generated from the supplied Collins MDX. */
public final class CollinsDatabase {

    private static final Object LOCK = new Object();
    private static SQLiteDatabase database;
    private static boolean prepared = false;

    private CollinsDatabase() {
    }

    public static class Entry {
        public String headword;
        public String html;
    }

    public static void prepare(Context context) throws Exception {
        synchronized (LOCK) {
            if (prepared && database != null && database.isOpen()) return;
            File target = new File(context.getFilesDir(), "collins_offline.db");
            if (!target.isFile() || target.length() < 1000) {
                File temp = new File(context.getFilesDir(), "collins_offline.db.part");
                try (InputStream raw = context.getAssets().open("collins.db.gz");
                     GZIPInputStream gzip = new GZIPInputStream(raw);
                     FileOutputStream out = new FileOutputStream(temp)) {
                    byte[] buffer = new byte[64 * 1024];
                    int read;
                    while ((read = gzip.read(buffer)) != -1) out.write(buffer, 0, read);
                }
                if (target.exists()) target.delete();
                if (!temp.renameTo(target)) throw new Exception("词典数据库解压失败");
            }
            database = SQLiteDatabase.openDatabase(target.getAbsolutePath(), null,
                    SQLiteDatabase.OPEN_READONLY);
            prepared = true;
        }
    }

    public static List<String> search(Context context, String query, int limit) throws Exception {
        prepare(context);
        String q = query == null ? "" : query.trim().toLowerCase();
        List<String> result = new ArrayList<>();
        if (q.isEmpty()) return result;
        String esc = q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        String prefix = esc + "%";
        String contains = "%" + esc + "%";
        synchronized (LOCK) {
            try (Cursor c = database.rawQuery(
                    "SELECT headword FROM entries WHERE search = ? OR search LIKE ? ESCAPE '\\' "
                            + "OR search LIKE ? ESCAPE '\\' "
                            + "ORDER BY CASE WHEN search = ? THEN 0 WHEN search LIKE ? ESCAPE '\\' THEN 1 ELSE 2 END, "
                            + "length(headword) LIMIT ?",
                    new String[]{q, prefix, contains, q, prefix, String.valueOf(limit)})) {
                while (c.moveToNext()) result.add(c.getString(0));
            }
        }
        return result;
    }

    public static Entry lookup(Context context, String headword) throws Exception {
        prepare(context);
        String key = headword == null ? "" : headword.trim().toLowerCase();
        synchronized (LOCK) {
            try (Cursor c = database.rawQuery(
                    "SELECT headword, html FROM entries WHERE search = ? LIMIT 1",
                    new String[]{key})) {
                if (!c.moveToFirst()) return null;
                Entry e = new Entry();
                e.headword = c.getString(0);
                e.html = c.getString(1);
                return e;
            }
        }
    }

    public static int count(Context context) throws Exception {
        prepare(context);
        synchronized (LOCK) {
            try (Cursor c = database.rawQuery("SELECT COUNT(*) FROM entries", null)) {
                return c.moveToFirst() ? c.getInt(0) : 0;
            }
        }
    }
}
