package com.lyun.timetable;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Small drawing / typography helpers shared by every screen. */
public final class Ui {

    public static final int BG = 0xFFF5F7FB;
    public static final int SURFACE = 0xFFFFFFFF;
    public static final int TEXT = 0xFF172033;
    public static final int TEXT_SOFT = 0xFF3B465B;
    public static final int MUTED = 0xFF7C879E;
    public static final int FAINT = 0xFFA8B1C2;
    public static final int LINE = 0xFFE8EDF5;
    public static final int PRIMARY = 0xFF356DF3;
    public static final int PRIMARY_DARK = 0xFF1F51C7;
    public static final int PRIMARY_SOFT = 0xFFEDF3FF;
    public static final int GREEN = 0xFF159B76;
    public static final int GREEN_SOFT = 0xFFE8F8F2;
    public static final int RED = 0xFFE05260;
    public static final int RED_SOFT = 0xFFFFEDEF;
    public static final int AMBER = 0xFFF0A23C;

    public static final int[] COURSE_BG = {
            0xFFEAF1FF, 0xFFE8F8F1, 0xFFFFF1E6, 0xFFF4EBFF,
            0xFFFFEDF0, 0xFFE8F7FA, 0xFFFFF7DE, 0xFFEEF0FF
    };
    public static final int[] COURSE_ACCENT = {
            0xFF3F6FE0, 0xFF1B9C77, 0xFFE07B2B, 0xFF8A5BC8,
            0xFFDE5B6C, 0xFF178FA4, 0xFFC29120, 0xFF5A67D8
    };
    public static final int[] COURSE_TEXT = {
            0xFF23458F, 0xFF146B56, 0xFF945018, 0xFF5D3A8C,
            0xFF963845, 0xFF106474, 0xFF7C5A0A, 0xFF39428F
    };

    private Ui() {
    }

    public static int dp(Context c, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                c.getResources().getDisplayMetrics()));
    }

    public static int sp(Context c, float value) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value,
                c.getResources().getDisplayMetrics()));
    }

    public static TextView text(Context c, String value, float size, int color, boolean medium) {
        TextView v = new TextView(c);
        v.setText(value);
        v.setTextSize(TypedValue.COMPLEX_UNIT_SP, size);
        v.setTextColor(color);
        v.setIncludeFontPadding(false);
        v.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        v.setLineSpacing(dp(c, 2), 1f);
        return v;
    }

    public static TextView title(Context c, String value, float size) {
        TextView v = text(c, value, size, TEXT, true);
        v.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        v.setLetterSpacing(-0.015f);
        return v;
    }

    public static GradientDrawable round(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radiusDp);
        return d;
    }

    public static GradientDrawable roundStroke(int fill, int stroke, float radiusDp, int strokeWidthDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radiusDp);
        d.setStroke(strokeWidthDp, stroke);
        return d;
    }

    public static GradientDrawable gradient(int start, int end, float radiusDp) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{start, end});
        d.setCornerRadius(radiusDp);
        return d;
    }

    public static RippleDrawable ripple(int fill, float radiusDp, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor),
                round(fill, radiusDp), null);
    }

    public static void setRipple(View v, float radiusDp) {
        v.setBackground(ripple(0x00000000, radiusDp, 0x1A356DF3));
    }

    public static View space(Context c, int heightDp) {
        View v = new View(c);
        v.setLayoutParams(new ViewGroup.LayoutParams(1, dp(c, heightDp)));
        return v;
    }

    public static View spacer(Context c) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        return v;
    }

    public static void pad(View v, int l, int t, int r, int b) {
        v.setPadding(dp(v.getContext(), l), dp(v.getContext(), t),
                dp(v.getContext(), r), dp(v.getContext(), b));
    }

    public static void margin(View v, int l, int t, int r, int b) {
        ViewGroup.LayoutParams raw = v.getLayoutParams();
        if (raw instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) raw;
            lp.setMargins(dp(v.getContext(), l), dp(v.getContext(), t),
                    dp(v.getContext(), r), dp(v.getContext(), b));
            v.setLayoutParams(lp);
        }
    }

    public static int alpha(int color, float a) {
        int al = Math.max(0, Math.min(255, Math.round(Color.alpha(color) * a)));
        return (color & 0x00FFFFFF) | (al << 24);
    }

    public static int mix(int base, int over, float amount) {
        amount = Math.max(0f, Math.min(1f, amount));
        int r = Math.round(Color.red(base) * (1 - amount) + Color.red(over) * amount);
        int g = Math.round(Color.green(base) * (1 - amount) + Color.green(over) * amount);
        int b = Math.round(Color.blue(base) * (1 - amount) + Color.blue(over) * amount);
        return Color.rgb(r, g, b);
    }

    public static void setStatusBar(Activity a, int color, boolean lightIcons) {
        a.getWindow().setStatusBarColor(color);
        int flags = a.getWindow().getDecorView().getSystemUiVisibility();
        if (Build.VERSION.SDK_INT >= 23) {
            if (lightIcons) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            } else {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            }
        }
        a.getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    public static void setNavigationBar(Activity a, int color, boolean lightIcons) {
        a.getWindow().setNavigationBarColor(color);
        if (Build.VERSION.SDK_INT >= 26) {
            int flags = a.getWindow().getDecorView().getSystemUiVisibility();
            if (lightIcons) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            } else {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            }
            a.getWindow().getDecorView().setSystemUiVisibility(flags);
        }
    }

    public static int statusBarHeight(Context c) {
        int id = c.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? c.getResources().getDimensionPixelSize(id) : dp(c, 24);
    }

    public static int navigationBarHeight(Context c) {
        int id = c.getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        return id > 0 ? c.getResources().getDimensionPixelSize(id) : dp(c, 48);
    }

    public static void hideKeyboard(Activity a) {
        View focus = a.getCurrentFocus();
        if (focus != null) {
            InputMethodManager imm = (InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(focus.getWindowToken(), 0);
        }
    }

    public static void toast(Context c, String message) {
        Toast toast = Toast.makeText(c, message, Toast.LENGTH_SHORT);
        toast.show();
    }

    public static TextView pill(Context c, String text, int textColor, int bg, float size) {
        TextView v = text(c, text, size, textColor, true);
        v.setGravity(Gravity.CENTER);
        v.setBackground(round(bg, 99));
        v.setPadding(dp(c, 10), dp(c, 5), dp(c, 10), dp(c, 5));
        return v;
    }

    public static int parseColor(String s, int fallback) {
        try {
            return Color.parseColor(s);
        } catch (Exception e) {
            return fallback;
        }
    }

    public static String oneLine(String s, int max) {
        if (s == null) return "";
        s = s.replace('\n', ' ').trim();
        return s.length() <= max ? s : s.substring(0, Math.max(0, max - 1)) + "…";
    }
}
