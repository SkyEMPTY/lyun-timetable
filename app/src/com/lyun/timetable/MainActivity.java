package com.lyun.timetable;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;

public class MainActivity extends Activity {

    private static boolean foreground = false;

    public static boolean isForeground() {
        return foreground;
    }

    private final Handler autoRefreshHandler = new Handler(Looper.getMainLooper());
    private final Runnable autoRefreshTick = new Runnable() {
        @Override
        public void run() {
            maybeAutoRefresh(false);
            autoRefreshHandler.postDelayed(this, 60_000);
        }
    };

    private static final int REQ_IMPORT_JSON = 401;
    private static final int REQ_NOTIFICATIONS = 502;
    public Store store;
    private FrameLayout content;
    private LinearLayout nav;
    private SchedulePage schedulePage;
    private CourseListPage courseListPage;
    private DailyPage dailyPage;
    private ProfilePage profilePage;
    private final NavItem[] navItems = new NavItem[4];
    private int tabIndex = 0;
    private long lastBack = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = Store.get(this);
        Ui.setStatusBar(this, Ui.BG, true);
        Ui.setNavigationBar(this, Ui.SURFACE, true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        nav = buildNav();
        root.addView(nav, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 64)));

        setContentView(root);
        schedulePage = new SchedulePage(this);
        courseListPage = new CourseListPage(this);
        dailyPage = new DailyPage(this);
        profilePage = new ProfilePage(this);
        switchTab(0);
        handleImportIntent(getIntent());
        if (getIntent() != null && getIntent().getBooleanExtra("open_memo", false)) {
            getIntent().removeExtra("open_memo");
            switchTab(2);
            dailyPage.showMemo();
        }
        if (getIntent() != null && getIntent().getBooleanExtra("open_daily_pomodoro", false)) {
            getIntent().removeExtra("open_daily_pomodoro");
            switchTab(2);
            dailyPage.showPomodoro();
        }
        ensureReminderSetup();

        if (getIntent() != null && getIntent().getBooleanExtra("preview_reminder", false)) {
            getIntent().removeExtra("preview_reminder");
            content.postDelayed(() -> ReminderScheduler.previewNext(this), 700);
        }
        boolean fromAutoNotice = getIntent() != null
                && getIntent().getBooleanExtra("auto_refresh", false);
        if (getIntent() != null) getIntent().removeExtra("auto_refresh");
        maybeAutoRefresh(fromAutoNotice);
    }

    private void maybeAutoRefresh(boolean fromNotice) {
        if (!store.autoRefreshEnabled) return;
        if (!LoginSession.hasSession(this)) {
            if (fromNotice) Ui.toast(this, "还没有保存登录状态，请先登录一次融合门户");
            return;
        }
        LocalDate today = LocalDate.now();
        String date = today.toString();
        if (date.equals(store.autoRefreshLastDate)
                || date.equals(store.autoRefreshAttemptDate)) return;
        LocalTime now = LocalTime.now();
        int scheduled = store.autoRefreshHour * 60 + store.autoRefreshMinute;
        int current = now.getHour() * 60 + now.getMinute();
        if (!fromNotice && current < scheduled) return;
        store.autoRefreshAttemptDate = date;
        store.saveAll();
        startActivity(new Intent(this, LoginWebActivity.class)
                .putExtra("auto_refresh", true));
    }

    private void ensureReminderSetup() {
        ReminderNotifier.ensureChannel(this);
        if (!store.hasCourses() && !store.hasMemos()) return;
        SharedPreferences sp = getSharedPreferences("lyun_timetable", MODE_PRIVATE);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
                && !sp.getBoolean("asked_notifications", false)) {
            sp.edit().putBoolean("asked_notifications", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATIONS);
        }
        if (Build.VERSION.SDK_INT >= 31 && store.remindersEnabled
                && !ReminderScheduler.canScheduleExact(this)
                && !sp.getBoolean("asked_exact_alarm", false)) {
            sp.edit().putBoolean("asked_exact_alarm", true).apply();
            showExactAlarmDialog();
        }
        if (Build.VERSION.SDK_INT >= 34 && store.remindersEnabled
                && !canUseFullScreenReminder()
                && !sp.getBoolean("asked_full_screen", false)) {
            sp.edit().putBoolean("asked_full_screen", true).apply();
            showFullScreenReminderDialog();
        }
    }

    public void requestReminderPermissions() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATIONS);
            return;
        }
        if (Build.VERSION.SDK_INT >= 31 && !ReminderScheduler.canScheduleExact(this)) {
            showExactAlarmDialog();
            return;
        }
        if (Build.VERSION.SDK_INT >= 34 && !canUseFullScreenReminder()) {
            showFullScreenReminderDialog();
            return;
        }
        Ui.toast(this, "上课提醒已开启");
        refreshAll();
    }

    private boolean canUseFullScreenReminder() {
        if (Build.VERSION.SDK_INT < 34) return true;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        return nm == null || nm.canUseFullScreenIntent();
    }

    private void showFullScreenReminderDialog() {
        new AlertDialog.Builder(this)
                .setTitle("让上课弹窗真正弹出")
                .setMessage("Android 14 起，“全屏通知”需要单独授权，否则上课提醒只会变成普通通知，滑一下就不见了。\n\n"
                        + "小米 / OPPO / vivo 等手机还需要在系统设置里允许“锁屏显示”“后台弹出界面”“自启动”。")
                .setNegativeButton("稍后", null)
                .setPositiveButton("去授权", (d, w) -> openFullScreenReminderSettings())
                .show();
    }

    public void openReminderPermissionHelp() {
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle("提醒弹窗设置")
                .setMessage("如果上课前没有弹窗，或弹窗一滑就消失：\n\n"
                        + "1. 允许通知、横幅、锁屏通知\n"
                        + "2. Android 14+ 允许“全屏通知”\n"
                        + "3. 小米/OPPO/vivo 允许“锁屏显示”“后台弹出界面”“自启动”\n\n"
                        + "提醒已改成常驻通知，需要点“知道了”才会消失。")
                .setNegativeButton("关闭", null)
                .setPositiveButton("通知设置", (d, w) -> openNotificationSettings());
        if (Build.VERSION.SDK_INT >= 34) {
            b.setNeutralButton("全屏通知", (d, w) -> openFullScreenReminderSettings());
        } else {
            b.setNeutralButton("应用设置", (d, w) -> openAppSettings());
        }
        b.show();
    }

    private void openNotificationSettings() {
        try {
            Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            i.putExtra("android.provider.extra.APP_PACKAGE", getPackageName());
            startActivity(i);
        } catch (Exception e) {
            openAppSettings();
        }
    }

    private void openFullScreenReminderSettings() {
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                Intent i = new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT);
                i.setData(Uri.parse("package:" + getPackageName()));
                startActivity(i);
                return;
            } catch (Exception ignored) {
            }
        }
        openAppSettings();
    }

    private void openAppSettings() {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            i.setData(Uri.parse("package:" + getPackageName()));
            startActivity(i);
        } catch (Exception ignored) {
        }
    }

    private void showExactAlarmDialog() {
        new AlertDialog.Builder(this)
                .setTitle("让上课提醒准时弹出")
                .setMessage("安卓需要“闹钟和提醒”权限，才能按设置的提前分钟数准时唤醒通知。\n\n"
                        + "如果暂不授权，提醒仍可能出现，但可能延迟几分钟。")
                .setNegativeButton("暂不", null)
                .setPositiveButton("去授权", (d, w) -> ReminderScheduler.openExactAlarmSettings(this))
                .show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIFICATIONS) {
            refreshAll();
        }
    }

    private void handleImportIntent(Intent intent) {
        if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            importJsonUri(intent.getData());
            intent.setData(null);
        }
    }

    private LinearLayout buildNav() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Ui.SURFACE);
        bar.setElevation(Ui.dp(this, 12));
        bar.setPadding(Ui.dp(this, 18), Ui.dp(this, 2), Ui.dp(this, 18), Ui.dp(this, 2));
        String[] labels = {"课表", "课程", "日常", "我的"};
        IconView.Kind[] kinds = {IconView.Kind.CALENDAR, IconView.Kind.BOOK,
                IconView.Kind.CLOCK, IconView.Kind.USER};
        final boolean[] navSwiped = {false};
        final GestureDetector navGesture = new GestureDetector(this,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDown(MotionEvent e) {
                        return true;
                    }

                    @Override
                    public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                        if (e1 == null || e2 == null) return false;
                        float dx = e2.getX() - e1.getX();
                        float dy = e2.getY() - e1.getY();
                        if (Math.abs(dx) > Math.abs(dy) * 1.3f
                                && Math.abs(dx) > Ui.dp(MainActivity.this, 46)) {
                            navSwiped[0] = true;
                            int target = dx < 0 ? Math.min(3, tabIndex + 1)
                                    : Math.max(0, tabIndex - 1);
                            if (target != tabIndex) switchTab(target);
                            return true;
                        }
                        return false;
                    }
                });
        View.OnTouchListener navSwipe = (v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN) navSwiped[0] = false;
            navGesture.onTouchEvent(event);
            if (event.getActionMasked() == MotionEvent.ACTION_UP && navSwiped[0]) {
                v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                return true;
            }
            return false;
        };
        for (int i = 0; i < 4; i++) {
            final int index = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setClickable(true);
            item.setBackground(Ui.ripple(0x00000000, Ui.dp(this, 14), 0x16356DF3));
            item.setOnClickListener(v -> switchTab(index));
            item.setOnTouchListener(navSwipe);

            View indicator = new View(this);
            indicator.setBackground(Ui.round(Ui.PRIMARY, 99));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(Ui.dp(this, 16), Ui.dp(this, 3));
            ilp.bottomMargin = Ui.dp(this, 3);
            item.addView(indicator, ilp);

            IconView icon = new IconView(this, kinds[i], Ui.MUTED);
            LinearLayout.LayoutParams icp = new LinearLayout.LayoutParams(Ui.dp(this, 23), Ui.dp(this, 23));
            item.addView(icon, icp);

            TextView label = Ui.text(this, labels[i], 10.5f, Ui.MUTED, true);
            label.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            llp.topMargin = Ui.dp(this, 4);
            item.addView(label, llp);

            bar.addView(item, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            navItems[i] = new NavItem(item, icon, label, indicator);
        }
        return bar;
    }

    public void switchTab(int index) {
        if (index < 0 || index > 3) return;
        int previous = tabIndex;
        tabIndex = index;
        content.removeAllViews();
        View page;
        if (index == 0) {
            page = schedulePage;
            schedulePage.refresh();
        } else if (index == 1) {
            page = courseListPage;
            courseListPage.refresh();
        } else if (index == 2) {
            page = dailyPage;
            dailyPage.onResume();
        } else {
            page = profilePage;
            profilePage.refresh();
        }
        content.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (previous != index) {
            float from = index > previous ? Ui.dp(this, 18) : -Ui.dp(this, 18);
            page.setTranslationX(from);
            page.setAlpha(0.55f);
            page.animate().translationX(0f).alpha(1f).setDuration(150).start();
        }
        for (int i = 0; i < navItems.length; i++) {
            NavItem item = navItems[i];
            if (item == null) continue;
            boolean on = i == index;
            item.icon.setColor(on ? Ui.PRIMARY : Ui.MUTED);
            item.label.setTextColor(on ? Ui.PRIMARY : Ui.MUTED);
            item.label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            item.indicator.setVisibility(on ? View.VISIBLE : View.INVISIBLE);
        }
    }

    public void refreshAll() {
        if (schedulePage != null) schedulePage.refresh();
        if (courseListPage != null) courseListPage.refresh();
        if (dailyPage != null) dailyPage.refresh();
        if (profilePage != null) profilePage.refresh();
        ReminderScheduler.scheduleAll(this);
        MemoScheduler.scheduleAll(this);
    }

    public void openLogin() {
        startActivity(new Intent(this, LoginWebActivity.class));
    }

    public void openImportHub() {
        startActivity(new Intent(this, ImportHubActivity.class));
    }

    public void openAddCourse() {
        EditCourseActivity.start(this, null);
    }

    public void openAddMemo() {
        EditMemoActivity.start(this, null);
    }

    public void openJsonImport() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "text/html"});
        startActivityForResult(i, REQ_IMPORT_JSON);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_IMPORT_JSON || resultCode != RESULT_OK || data == null) return;
        importJsonUri(data.getData());
    }

    private void importJsonUri(Uri uri) {
        if (uri == null) return;
        try {
            InputStream in;
            if ("file".equals(uri.getScheme())) {
                in = new FileInputStream(new File(uri.getPath()));
            } else {
                in = getContentResolver().openInputStream(uri);
            }
            if (in == null) {
                Toast.makeText(this, "无法读取文件", Toast.LENGTH_SHORT).show();
                return;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            String line;
            int limit = 0;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
                limit += line.length();
                if (limit > 8 * 1024 * 1024) break;
            }
            reader.close();
            CourseParser.ParseResult result = CourseParser.parseStructured(sb.toString());
            if (result.courses.isEmpty()) {
                Toast.makeText(this, "文件里没有识别到课程", Toast.LENGTH_SHORT).show();
                return;
            }
            if (result.student.major == null || result.student.major.isEmpty()) {
                result.student.major = store.student.major;
            }
            if (result.student.className == null || result.student.className.isEmpty()) {
                result.student.className = store.student.className;
            }
            if ((result.student.name == null || result.student.name.isEmpty()) && store.student.hasName()) {
                result.student.name = store.student.name;
            }
            if ((result.student.id == null || result.student.id.isEmpty())) {
                result.student.id = store.student.id;
            }
            ImportSession.result = result;
            startActivity(new Intent(this, ImportPreviewActivity.class));
        } catch (Exception e) {
            Toast.makeText(this, "JSON 解析失败：" + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    public void openCourse(Course course) {
        CourseSheet.show(this, course, this::refreshAll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        foreground = true;
        if (AutoClickerService.instance != null) {
            AutoClickerService.instance.setTargetsVisible(false);
        }
        if (schedulePage != null) {
            refreshAll();
            if (dailyPage != null && tabIndex == 2) dailyPage.onResume();
            ensureReminderSetup();
            PomodoroManager.State pomodoro = PomodoroManager.read(this);
            if (pomodoro.running && "focus".equals(pomodoro.phase)) {
                PomodoroFocusActivity.start(this);
            }
            autoRefreshHandler.removeCallbacks(autoRefreshTick);
            autoRefreshHandler.postDelayed(autoRefreshTick, 60_000);
        }
    }

    @Override
    protected void onPause() {
        foreground = false;
        if (AutoClickerService.instance != null) {
            AutoClickerService.instance.setTargetsVisible(true);
        }
        autoRefreshHandler.removeCallbacks(autoRefreshTick);
        if (dailyPage != null) dailyPage.onPause();
        super.onPause();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        refreshAll();
        ensureReminderSetup();
        handleImportIntent(intent);
        if (intent != null && intent.getBooleanExtra("open_memo", false)) {
            intent.removeExtra("open_memo");
            switchTab(2);
            dailyPage.showMemo();
        }
        if (intent != null && intent.getBooleanExtra("open_daily_pomodoro", false)) {
            intent.removeExtra("open_daily_pomodoro");
            switchTab(2);
            dailyPage.showPomodoro();
        }
        if (intent != null && intent.getBooleanExtra("preview_reminder", false)) {
            intent.removeExtra("preview_reminder");
            content.postDelayed(() -> ReminderScheduler.previewNext(this), 400);
        }
        boolean fromNotice = intent != null && intent.getBooleanExtra("auto_refresh", false);
        if (intent != null) intent.removeExtra("auto_refresh");
        maybeAutoRefresh(fromNotice);
    }

    @Override
    public void onBackPressed() {
        if (tabIndex == 2 && dailyPage != null && dailyPage.handleBack()) {
            return;
        }
        if (tabIndex != 0) {
            switchTab(0);
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastBack < 2000) {
            super.onBackPressed();
        } else {
            lastBack = now;
            Toast.makeText(this, "再按一次退出龙院课表", Toast.LENGTH_SHORT).show();
        }
    }

    private static class NavItem {
        final View root;
        final IconView icon;
        final TextView label;
        final View indicator;

        NavItem(View root, IconView icon, TextView label, View indicator) {
            this.root = root;
            this.icon = icon;
            this.label = label;
            this.indicator = indicator;
        }
    }
}
