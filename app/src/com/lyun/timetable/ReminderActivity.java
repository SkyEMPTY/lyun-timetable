package com.lyun.timetable;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Full-screen reminder shown over the lock screen by the full-screen notification intent. */
public class ReminderActivity extends Activity {

    private int notificationId = 9001;
    private final Handler autoClose = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent data = getIntent();
        String course = data.getStringExtra(ReminderNotifier.EXTRA_COURSE);
        if (course == null || course.trim().isEmpty()) {
            finish();
            return;
        }
        notificationId = data.getIntExtra(ReminderNotifier.EXTRA_NOTIFICATION_ID, 9001);
        String teacher = data.getStringExtra(ReminderNotifier.EXTRA_TEACHER);
        String location = data.getStringExtra(ReminderNotifier.EXTRA_LOCATION);
        String time = data.getStringExtra(ReminderNotifier.EXTRA_TIME);
        String date = data.getStringExtra(ReminderNotifier.EXTRA_DATE);
        int minutes = data.getIntExtra(ReminderNotifier.EXTRA_MINUTES,
                Store.get(this).reminderMinutesBefore);
        if (minutes < 1) minutes = 1;

        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        setFinishOnTouchOutside(false);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xCC08101F);
        root.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        setContentView(root);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 28)));
        card.setPadding(Ui.dp(this, 22), Ui.dp(this, 20), Ui.dp(this, 22), Ui.dp(this, 20));
        card.setElevation(Ui.dp(this, 18));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.CENTER;
        int screenW = getResources().getDisplayMetrics().widthPixels;
        clp.width = Math.min(screenW - Ui.dp(this, 32), Ui.dp(this, 540));
        root.addView(card, clp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(top);

        LinearLayout badge = new LinearLayout(this);
        badge.setOrientation(LinearLayout.HORIZONTAL);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(Ui.round(Ui.PRIMARY_SOFT, 99));
        badge.setPadding(Ui.dp(this, 9), Ui.dp(this, 5), Ui.dp(this, 10), Ui.dp(this, 5));
        IconView bell = new IconView(this, IconView.Kind.CLOCK, Ui.PRIMARY);
        badge.addView(bell, new LinearLayout.LayoutParams(Ui.dp(this, 14), Ui.dp(this, 14)));
        TextView badgeText = Ui.text(this, "上课提醒", 10.5f, Ui.PRIMARY, true);
        LinearLayout.LayoutParams btlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btlp.leftMargin = Ui.dp(this, 5);
        badge.addView(badgeText, btlp);
        top.addView(badge);

        top.addView(Ui.spacer(this));

        TextView inTen = Ui.text(this, "还有 " + minutes + " 分钟", 11.5f, Ui.PRIMARY, true);
        inTen.setGravity(Gravity.CENTER);
        top.addView(inTen);

        TextView name = Ui.title(this, course, 24);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = Ui.dp(this, 16);
        card.addView(name, nlp);

        TextView dateText = Ui.text(this,
                (date == null ? "" : formatDate(date)) + " · 上课前 " + minutes + " 分钟提醒",
                11, Ui.MUTED, false);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = Ui.dp(this, 6);
        card.addView(dateText, dlp);

        LinearLayout timeBox = new LinearLayout(this);
        timeBox.setOrientation(LinearLayout.VERTICAL);
        timeBox.setBackground(Ui.gradient(0xFF2F63E8, 0xFF6D9AFF, Ui.dp(this, 18)));
        timeBox.setPadding(Ui.dp(this, 16), Ui.dp(this, 13), Ui.dp(this, 16), Ui.dp(this, 13));
        LinearLayout.LayoutParams tbp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tbp.topMargin = Ui.dp(this, 16);
        card.addView(timeBox, tbp);
        TextView timeValue = Ui.text(this, or(time, "时间待定"), 20, 0xFFFFFFFF, true);
        timeBox.addView(timeValue);
        TextView timeHint = Ui.text(this, "上课时间", 10, 0xCCFFFFFF, false);
        LinearLayout.LayoutParams thlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        thlp.topMargin = Ui.dp(this, 4);
        timeBox.addView(timeHint, thlp);

        addInfo(card, IconView.Kind.USER, "任课教师", or(teacher, "教师待定"));
        addInfo(card, IconView.Kind.PLACE, "上课教室", or(location, "教室待定"));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 50));
        alp.topMargin = Ui.dp(this, 18);
        card.addView(actions, alp);

        TextView open = Ui.text(this, "打开课表", 13.5f, Ui.PRIMARY, true);
        open.setGravity(Gravity.CENTER);
        open.setBackground(Ui.ripple(0xFFEDF3FF, Ui.dp(this, 14), 0x25356DF3));
        open.setOnClickListener(v -> {
            dismissReminder();
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(i);
            finish();
        });
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        olp.rightMargin = Ui.dp(this, 10);
        actions.addView(open, olp);

        TextView know = Ui.text(this, "知道了", 13.5f, 0xFFFFFFFF, true);
        know.setGravity(Gravity.CENTER);
        know.setBackground(Ui.ripple(Ui.PRIMARY, Ui.dp(this, 14), 0x40FFFFFF));
        know.setOnClickListener(v -> {
            dismissReminder();
            finish();
        });
        actions.addView(know, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        // The full-screen card is now visible; remove the ongoing tray reminder.
        dismissReminder();

        long classStart = data.getLongExtra(ReminderNotifier.EXTRA_CLASS_START_MS, 0L);
        int seconds = Store.get(this).popupDismissSeconds;
        long now = System.currentTimeMillis();
        long delay;
        if (seconds > 0) {
            delay = seconds * 1000L;
        } else if (classStart > now) {
            delay = classStart - now + 1000L;
        } else {
            delay = 30000L;
        }
        // Never leave a reminder card occupying the screen for an unbounded time.
        delay = Math.max(3000L, Math.min(delay, 30 * 60 * 1000L));
        autoClose.postDelayed(() -> {
            dismissReminder();
            if (!isFinishing()) finish();
        }, delay);
    }

    @Override
    protected void onDestroy() {
        autoClose.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void addInfo(LinearLayout card, IconView.Kind kind, String label, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 13), 0, 0);
        IconView icon = new IconView(this, kind, Ui.MUTED);
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        TextView l = Ui.text(this, label, 11.5f, Ui.MUTED, false);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        llp.leftMargin = Ui.dp(this, 10);
        row.addView(l, llp);
        TextView v = Ui.text(this, value, 12.5f, Ui.TEXT, true);
        v.setGravity(Gravity.END);
        v.setMaxWidth(Ui.dp(this, 220));
        row.addView(v);
        card.addView(row);
    }

    private void dismissReminder() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(notificationId);
    }

    @Override
    public void onBackPressed() {
        dismissReminder();
        super.onBackPressed();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    private String formatDate(String value) {
        try {
            return LocalDate.parse(value).format(DateTimeFormatter.ofPattern("M月d日 EEEE"));
        } catch (Exception e) {
            return value;
        }
    }

    private String or(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }
}
