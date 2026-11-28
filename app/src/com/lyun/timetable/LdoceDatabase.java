package com.lyun.timetable;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.text.Html;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

/** Read-only offline LDOCE5++ dictionary generated from the supplied MDX. */
public final class LdoceDatabase {

    private static final Object LOCK = new Object();
    private static SQLiteDatabase database;
    private static boolean prepared = false;

    private LdoceDatabase() {
    }

    public static class Entry {
        public String headword;
        public String html;
    }

    public static void prepare(Context context) throws Exception {
        synchronized (LOCK) {
            if (prepared && database != null && database.isOpen()) return;
            File target = new File(context.getFilesDir(), "ldoce_offline.db");
            if (!target.isFile() || target.length() < 100000) {
                File temp = new File(context.getFilesDir(), "ldoce_offline.db.part");
                try (InputStream raw = context.getAssets().open("ldoce.db.gz");
                     GZIPInputStream gzip = new GZIPInputStream(raw);
                     FileOutputStream out = new FileOutputStream(temp)) {
                    byte[] buffer = new byte[128 * 1024];
                    int read;
                    while ((read = gzip.read(buffer)) != -1) out.write(buffer, 0, read);
                }
                if (target.exists()) target.delete();
                if (!temp.renameTo(target)) throw new Exception("朗文词典解压失败");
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

    /** Follows @@@LINK aliases to the actual article. */
    public static Entry lookup(Context context, String headword) throws Exception {
        prepare(context);
        String key = headword == null ? "" : headword.trim().toLowerCase();
        synchronized (LOCK) {
            for (int depth = 0; depth < 4; depth++) {
                try (Cursor c = database.rawQuery(
                        "SELECT headword, html FROM entries WHERE search = ? LIMIT 1",
                        new String[]{key})) {
                    if (!c.moveToFirst()) return null;
                    String shown = c.getString(0);
                    String html = c.getString(1);
                    if (html != null && html.startsWith("@@@LINK=")) {
                        key = html.substring(8).trim().toLowerCase();
                        continue;
                    }
                    Entry e = new Entry();
                    e.headword = shown;
                    e.html = html;
                    return e;
                }
            }
        }
        return null;
    }

    public static String plainText(String html) {
        if (html == null) return "";
        try {
            String text = Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString();
            return text.replaceAll("[ \\t]+", " ").replaceAll("\\n{3,}", "\n\n").trim();
        } catch (Exception e) {
            return html.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
        }
    }

    /** LDOCE entries contain a dictionary title and a Chinese lookup widget; strip them. */
    public static String plainTextLongman(String html) {
        if (html == null) return "";
        try {
            String h = html;
            h = h.replace("Longman Dictionary of Contemporary English 5++", "")
                    .replace("朗文当代英语 5++", "")
                    .replace("LDOCE 5++", "")
                    .replace("朗文 5++", "");
            int chinese = h.indexOf(">Chinese<");
            if (chinese < 0) chinese = h.indexOf("Chinese<label");
            if (chinese > 0) {
                int start = h.lastIndexOf("<div", chinese);
                if (start > 0) h = h.substring(0, start);
            }
            h = h.replace("<span>Examples from the Corpus</span>",
                            "\n\nExamples from the Corpus\n")
                    .replace("<span>Origin</span>", "\n\nOrigin\n")
                    .replace("<div><span>Related topics: ", "\nRelated topics: ");
            h = h.replaceAll("(?i)<br\\s*/?>", "\n")
                    .replaceAll("(?i)</(p|div|li|h[1-6]|tr|ul|ol)>", "\n")
                    .replaceAll("(?i)<li[^>]*>", "• ")
                    .replaceAll("<[^>]+>", "");
            String text = Html.fromHtml(h, Html.FROM_HTML_MODE_LEGACY).toString();
            text = text.replace("MX", "释义：")
                    .replace("•", "\n• ")
                    .replaceAll("[ \\t]+", " ")
                    .replaceAll(" *\\n *", "\n")
                    .replaceAll("\\n{3,}", "\n\n")
                    .trim();
            return text;
        } catch (Exception e) {
            return plainText(html);
        }
    }
}
