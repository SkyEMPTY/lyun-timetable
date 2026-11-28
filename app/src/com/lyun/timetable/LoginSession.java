package com.lyun.timetable;

import android.content.Context;
import android.content.SharedPreferences;
import android.webkit.CookieManager;

/** Explicit snapshot of the school login cookies, similar to the NetEase session. */
public final class LoginSession {

    private static final String PREFS = "lyun_login_session";
    private static final String[] URLS = {
            "https://app.lyun.edu.cn",
            "https://jw.lyun.edu.cn",
            "https://lyun.edu.cn"
    };

    private LoginSession() {
    }

    public static boolean hasSession(Context context) {
        SharedPreferences sp = prefs(context);
        for (int i = 0; i < URLS.length; i++) {
            String value = sp.getString("cookie_" + i, "");
            if (value != null && !value.trim().isEmpty()) return true;
        }
        return false;
    }

    public static void restore(Context context) {
        SharedPreferences sp = prefs(context);
        try {
            CookieManager cm = CookieManager.getInstance();
            cm.setAcceptCookie(true);
            for (int i = 0; i < URLS.length; i++) {
                String value = sp.getString("cookie_" + i, "");
                if (value != null && !value.isEmpty()) cm.setCookie(URLS[i], value);
            }
            cm.flush();
        } catch (Exception ignored) {
        }
    }

    public static void capture(Context context) {
        try {
            CookieManager cm = CookieManager.getInstance();
            cm.setAcceptCookie(true);
            SharedPreferences.Editor editor = prefs(context).edit();
            for (int i = 0; i < URLS.length; i++) {
                String value = cm.getCookie(URLS[i]);
                editor.putString("cookie_" + i, value == null ? "" : value);
            }
            editor.putLong("savedAt", System.currentTimeMillis()).apply();
            cm.flush();
        } catch (Exception ignored) {
        }
    }

    public static long savedAt(Context context) {
        return prefs(context).getLong("savedAt", 0L);
    }

    public static void clear(Context context) {
        prefs(context).edit().clear().apply();
        try {
            CookieManager cm = CookieManager.getInstance();
            for (String url : URLS) cm.setCookie(url, "");
            cm.flush();
        } catch (Exception ignored) {
        }
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
