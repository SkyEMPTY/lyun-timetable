package com.lyun.timetable;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;

/** All timetable/reminder options live here instead of cluttering the profile page. */
public class TimetableSettingsActivity extends Activity {

    private static final int REQ_NOTIFICATIONS = 602;

    private Store store;
    private TextView minutesValue;
    private TextView popupValue;
    private TextView startValue;
    private TextView weeksValue;
    private TextView reminderStatus;
    private Switch reminderSwitch;
    private Switch weekendSwitch;
    private Switch autoRefreshSwitch;
    private TextView autoRefreshValue;
    private TextView cacheLimitValue;
    private TextView cacheUsageValue;
    private ScrollView scroll;
    private View anchorReminder;
    private View anchorTimetable;
    private View anchorMusic;
    private View anchorData;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = Store.get(this);
        Ui.setStatusBar(this, Ui.BG, true);
        Ui.setNavigationBar(this, Ui.SURFACE, true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        root.addView(bar);
        View back = new IconView(this, IconView.Kind.BACK, Ui.TEXT);
        back.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
        back.setBackground(Ui.ripple(0x00000000, 99, 0x14000000));
        back.setClickable(true);
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 6);
        bar.addView(titleCol, tlp);
        titleCol.addView(Ui.text(this, "设置", 19, Ui.TEXT, true));
        titleCol.addView(Ui.text(this, "提醒 · 课表 · 音乐 · 数据", 9.8f, Ui.MUTED, false));

        LinearLayout categories = new LinearLayout(this);
        categories.setOrientation(LinearLayout.HORIZONTAL);
        categories.setGravity(Gravity.CENTER);
        categories.setPadding(Ui.dp(this, 16), Ui.dp(this, 2), Ui.dp(this, 16), Ui.dp(this, 6));
        root.addView(categories);
        String[] catLabels = {"提醒", "课表", "音乐", "数据"};
        for (int i = 0; i < catLabels.length; i++) {
            final int index = i;
            TextView chip = Ui.text(this, catLabels[i], 11.5f, Ui.PRIMARY, true);
            chip.setGravity(Gravity.CENTER);
            chip.setBackground(Ui.ripple(Ui.PRIMARY_SOFT, 99, 0x20356DF3));
            chip.setClickable(true);
            chip.setOnClickListener(v -> {
                View target = index == 0 ? anchorReminder : index == 1 ? anchorTimetable
                        : index == 2 ? anchorMusic : anchorData;
                scrollToSection(target);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 34), 1f);
            lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
            categories.addView(chip, lp);
        }

        scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 30));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // ---- reminder ----
        anchorReminder = addSection(content, "上课提醒");
        LinearLayout reminderMenu = menu();
        reminderMenu.addView(reminderRow());
        divider(reminderMenu);
        minutesValue = Ui.text(this, "—", 12, Ui.MUTED, true);
        reminderMenu.addView(row(IconView.Kind.CLOCK, "提前提醒", "可自定义 1–60 分钟", minutesValue,
                v -> editReminderMinutes()));
        divider(reminderMenu);
        popupValue = Ui.text(this, "—", 12, Ui.MUTED, true);
        reminderMenu.addView(row(IconView.Kind.CLOCK, "弹窗自动关闭", "倒计时或到上课时间", popupValue,
                v -> pickPopupDismiss()));
        divider(reminderMenu);
        reminderMenu.addView(row(IconView.Kind.INFO, "通知类别：上课提醒", "vivo 无声/无横幅时点这里设为重要", null,
                v -> openChannelSettings()));
        divider(reminderMenu);
        reminderMenu.addView(row(IconView.Kind.INFO, "弹窗与锁屏权限", "弹窗不显示、被滑掉时点这里", null,
                v -> openPermissionHelp()));
        divider(reminderMenu);
        reminderMenu.addView(row(IconView.Kind.CLOCK, "测试上课弹窗", "立即发一条测试提醒", null,
                v -> ReminderScheduler.testPopup(this)));
        content.addView(reminderMenu);

        // ---- timetable ----
        anchorTimetable = addSection(content, "课表显示");
        LinearLayout timetableMenu = menu();
        timetableMenu.addView(row(IconView.Kind.CLOCK, "作息时间", "逐节自定义上下课时间", null,
                v -> startActivity(new Intent(this, SectionTimesActivity.class))));
        divider(timetableMenu);
        startValue = Ui.text(this, "—", 12, Ui.MUTED, true);
        timetableMenu.addView(row(IconView.Kind.CALENDAR, "开学第一周", "用于计算当前教学周", startValue,
                v -> pickStartDate()));
        divider(timetableMenu);
        weeksValue = Ui.text(this, "—", 12, Ui.MUTED, true);
        timetableMenu.addView(row(IconView.Kind.CLOCK, "学期总周数", "课表显示范围", weeksValue,
                v -> pickWeeks()));
        divider(timetableMenu);
        timetableMenu.addView(weekendRow());
        content.addView(timetableMenu);

        // ---- auto refresh ----
        addSection(content, "自动刷新");
        LinearLayout autoMenu = menu();
        autoMenu.addView(autoRefreshRow());
        divider(autoMenu);
        autoRefreshValue = Ui.text(this, "—", 12, Ui.MUTED, true);
        autoMenu.addView(row(IconView.Kind.CLOCK, "每天刷新时间", "到点后用保存的登录态刷新", autoRefreshValue,
                v -> pickAutoRefreshTime()));
        content.addView(autoMenu);

        // ---- music cache ----
        anchorMusic = addSection(content, "音乐缓存");
        LinearLayout musicMenu = menu();
        cacheLimitValue = Ui.text(this, "—", 12, Ui.MUTED, true);
        musicMenu.addView(row(IconView.Kind.NOTE, "音乐缓存文件上限",
                "自定义 MB；超过 1024MB 自动显示 GB", cacheLimitValue,
                v -> editCacheLimit()));
        divider(musicMenu);
        cacheUsageValue = Ui.text(this, "—", 12, Ui.MUTED, true);
        musicMenu.addView(row(IconView.Kind.INFO, "已用缓存",
                "超过上限自动清理最久未使用的歌曲", cacheUsageValue, v -> refresh()));
        divider(musicMenu);
        musicMenu.addView(row(IconView.Kind.TRASH, "清理音乐缓存",
                "删除全部已缓存的音频文件", null, v -> {
                    MusicCache.clear(this);
                    refresh();
                    Ui.toast(this, "音乐缓存已清理");
                }, true));
        content.addView(musicMenu);

        // ---- data ----
        anchorData = addSection(content, "数据");
        LinearLayout dataMenu = menu();
        dataMenu.addView(row(IconView.Kind.TRASH, "清空课表", "删除本机保存的全部课程", null,
                v -> confirmClear(), true));
        content.addView(dataMenu);

        TextView footer = Ui.text(this, "课程和设置只保存在本机\n账号密码只在学校官方页面输入", 10.2f,
                Ui.FAINT, false);
        footer.setGravity(Gravity.CENTER);
        footer.setLineSpacing(Ui.dp(this, 3), 1f);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = Ui.dp(this, 24);
        content.addView(footer, flp);

        setContentView(root);
        refresh();
    }

    private TextView addSection(LinearLayout parent, String text) {
        TextView title = Ui.text(this, text, 11.5f, Ui.MUTED, true);
        title.setLetterSpacing(0.07f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, Ui.dp(this, 20), 0, Ui.dp(this, 8));
        parent.addView(title, lp);
        return title;
    }

    private void scrollToSection(View target) {
        if (target == null) return;
        scroll.post(() -> scroll.smoothScrollTo(0, Math.max(0, target.getTop() - Ui.dp(this, 8))));
    }

    private LinearLayout menu() {
        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 18)));
        menu.setElevation(Ui.dp(this, 0.8f));
        return menu;
    }

    private View row(IconView.Kind kind, String title, String subtitle, TextView value,
                     View.OnClickListener click) {
        return row(kind, title, subtitle, value, click, false);
    }

    private View row(IconView.Kind kind, String title, String subtitle, TextView value,
                     View.OnClickListener click, boolean danger) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 12), Ui.dp(this, 12));
        row.setBackground(Ui.ripple(0x00000000, 0, 0x12356DF3));
        row.setClickable(true);
        row.setOnClickListener(click);
        LinearLayout iconBox = new LinearLayout(this);
        iconBox.setGravity(Gravity.CENTER);
        iconBox.setBackground(Ui.round(danger ? Ui.RED_SOFT : Ui.PRIMARY_SOFT, Ui.dp(this, 11)));
        IconView icon = new IconView(this, kind, danger ? Ui.RED : Ui.PRIMARY);
        iconBox.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        row.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = Ui.dp(this, 12);
        row.addView(col, clp);
        col.addView(Ui.text(this, title, 13.5f, danger ? Ui.RED : Ui.TEXT, true));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView sub = Ui.text(this, subtitle, 10.3f, Ui.MUTED, false);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = Ui.dp(this, 3);
            col.addView(sub, slp);
        }
        if (value != null) row.addView(value);
        if (!danger) {
            IconView chevron = new IconView(this, IconView.Kind.CHEVRON, Ui.FAINT);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    Ui.dp(this, 15), Ui.dp(this, 15));
            ilp.leftMargin = Ui.dp(this, 7);
            row.addView(chevron, ilp);
        }
        return row;
    }

    private void divider(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(0xFFEDF1F7);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 0.7f));
        lp.leftMargin = Ui.dp(this, 62);
        parent.addView(line, lp);
    }

    private View reminderRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        LinearLayout iconBox = new LinearLayout(this);
        iconBox.setGravity(Gravity.CENTER);
        iconBox.setBackground(Ui.round(Ui.PRIMARY_SOFT, Ui.dp(this, 11)));
        IconView icon = new IconView(this, IconView.Kind.CLOCK, Ui.PRIMARY);
        iconBox.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        row.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = Ui.dp(this, 12);
        row.addView(col, clp);
        col.addView(Ui.text(this, "上课提醒", 13.5f, Ui.TEXT, true));
        reminderStatus = Ui.text(this, "按自定义时间提醒", 10.3f, Ui.MUTED, false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 3);
        col.addView(reminderStatus, slp);
        reminderSwitch = new Switch(this);
        reminderSwitch.setShowText(false);
        reminderSwitch.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
        reminderSwitch.setTrackTintList(android.content.res.ColorStateList.valueOf(0x55356DF3));
        reminderSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            store.remindersEnabled = isChecked;
            store.saveAll();
            if (isChecked) {
                requestReminderPermissions();
            } else {
                ReminderScheduler.cancelAll(this);
                refresh();
                Ui.toast(this, "上课提醒已关闭");
            }
        });
        row.addView(reminderSwitch);
        return row;
    }

    private View autoRefreshRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        LinearLayout iconBox = new LinearLayout(this);
        iconBox.setGravity(Gravity.CENTER);
        iconBox.setBackground(Ui.round(Ui.PRIMARY_SOFT, Ui.dp(this, 11)));
        IconView icon = new IconView(this, IconView.Kind.REFRESH, Ui.PRIMARY);
        iconBox.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        row.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = Ui.dp(this, 12);
        row.addView(col, clp);
        col.addView(Ui.text(this, "每天自动刷新课表", 13.5f, Ui.TEXT, true));
        TextView sub = Ui.text(this, "打开 App 或点提醒时自动更新", 10.3f, Ui.MUTED, false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 3);
        col.addView(sub, slp);
        autoRefreshSwitch = new Switch(this);
        autoRefreshSwitch.setShowText(false);
        autoRefreshSwitch.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
        autoRefreshSwitch.setTrackTintList(android.content.res.ColorStateList.valueOf(0x55356DF3));
        autoRefreshSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            store.autoRefreshEnabled = isChecked;
            store.saveAll();
            TimetableRefreshScheduler.schedule(this);
            if (isChecked && !LoginSession.hasSession(this)) {
                Ui.toast(this, "首次需要先登录一次融合门户，保存登录状态");
            }
            refresh();
        });
        row.addView(autoRefreshSwitch);
        return row;
    }

    private View weekendRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        LinearLayout iconBox = new LinearLayout(this);
        iconBox.setGravity(Gravity.CENTER);
        iconBox.setBackground(Ui.round(Ui.PRIMARY_SOFT, Ui.dp(this, 11)));
        IconView icon = new IconView(this, IconView.Kind.CALENDAR, Ui.PRIMARY);
        iconBox.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        row.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = Ui.dp(this, 12);
        row.addView(col, clp);
        col.addView(Ui.text(this, "显示周末", 13.5f, Ui.TEXT, true));
        TextView sub = Ui.text(this, "在课表中显示周六、周日", 10.3f, Ui.MUTED, false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 3);
        col.addView(sub, slp);
        weekendSwitch = new Switch(this);
        weekendSwitch.setShowText(false);
        weekendSwitch.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
        weekendSwitch.setTrackTintList(android.content.res.ColorStateList.valueOf(0x55356DF3));
        weekendSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            store.showWeekend = isChecked;
            store.saveAll();
        });
        row.addView(weekendSwitch);
        return row;
    }

    private void refresh() {
        minutesValue.setText(store.reminderMinutesBefore + " 分钟前");
        popupValue.setText(popupDismissLabel());
        startValue.setText(formatDate(store.semester.startDate));
        weeksValue.setText(store.semester.totalWeeks + " 周");
        reminderSwitch.setOnCheckedChangeListener(null);
        reminderSwitch.setChecked(store.remindersEnabled);
        reminderSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            store.remindersEnabled = isChecked;
            store.saveAll();
            if (isChecked) requestReminderPermissions();
            else {
                ReminderScheduler.cancelAll(this);
                refresh();
            }
        });
        weekendSwitch.setOnCheckedChangeListener(null);
        weekendSwitch.setChecked(store.showWeekend);
        weekendSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            store.showWeekend = isChecked;
            store.saveAll();
        });
        autoRefreshSwitch.setOnCheckedChangeListener(null);
        autoRefreshSwitch.setChecked(store.autoRefreshEnabled);
        autoRefreshSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            store.autoRefreshEnabled = isChecked;
            store.saveAll();
            TimetableRefreshScheduler.schedule(this);
            if (isChecked && !LoginSession.hasSession(this)) {
                Ui.toast(this, "首次需要先登录一次融合门户，保存登录状态");
            }
            refresh();
        });
        autoRefreshValue.setText(String.format(java.util.Locale.ROOT, "%02d:%02d",
                store.autoRefreshHour, store.autoRefreshMinute));
        cacheLimitValue.setText(MusicCache.formatMb(this));
        cacheUsageValue.setText(MusicCache.formatUsage(this));
        int scheduled = ReminderScheduler.scheduledCount(this);
        if (!store.remindersEnabled) reminderStatus.setText("已关闭");
        else if (!ReminderScheduler.hasNotificationPermission(this))
            reminderStatus.setText("需要通知权限");
        else if (!ReminderScheduler.canScheduleExact(this))
            reminderStatus.setText("精确提醒未授权，可能延迟");
        else if (scheduled == 0)
            reminderStatus.setText("没有排到提醒，检查课表和开学日期");
        else if (!canUseFullScreen())
            reminderStatus.setText("已排期 " + scheduled + " 个 · 建议开启全屏通知");
        else reminderStatus.setText("已排期 " + scheduled + " 个 · 课前 "
                    + store.reminderMinutesBefore + " 分钟");
    }

    private String popupDismissLabel() {
        if (store.popupDismissSeconds == 10) return "10 秒后";
        if (store.popupDismissSeconds == 30) return "30 秒后";
        if (store.popupDismissSeconds == 60) return "60 秒后";
        return "到上课时间";
    }

    private void pickPopupDismiss() {
        String[] labels = {"到上课时间", "10 秒后", "30 秒后", "60 秒后"};
        int[] values = {0, 10, 30, 60};
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i] == store.popupDismissSeconds) { checked = i; break; }
        }
        new AlertDialog.Builder(this)
                .setTitle("弹窗自动关闭")
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    store.popupDismissSeconds = values[which];
                    store.saveAll();
                    popupValue.setText(popupDismissLabel());
                    dialog.dismiss();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void editReminderMinutes() {
        final EditText input = new EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(store.reminderMinutesBefore));
        input.setSelectAllOnFocus(true);
        input.setTextSize(16);
        input.setGravity(Gravity.CENTER);
        input.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        FrameLayout box = new FrameLayout(this);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, 0, pad, 0);
        box.addView(input, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 56)));
        new AlertDialog.Builder(this)
                .setTitle("提前多少分钟提醒")
                .setMessage("请输入 1–60 分钟。")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", (dialog, which) -> {
                    int value;
                    try {
                        value = Integer.parseInt(input.getText().toString().trim());
                    } catch (Exception e) {
                        Ui.toast(this, "请输入 1–60 的数字");
                        return;
                    }
                    if (value < 1 || value > 60) {
                        Ui.toast(this, "请输入 1–60 的数字");
                        return;
                    }
                    store.reminderMinutesBefore = value;
                    store.saveAll();
                    ReminderScheduler.scheduleAll(this);
                    refresh();
                    Ui.toast(this, "已设置为课前 " + value + " 分钟");
                })
                .show();
    }

    private void pickAutoRefreshTime() {
        new TimePickerDialog(this, (view, hour, minute) -> {
            store.autoRefreshHour = hour;
            store.autoRefreshMinute = minute;
            store.saveAll();
            TimetableRefreshScheduler.schedule(this);
            refresh();
            Ui.toast(this, "每天 " + String.format(java.util.Locale.ROOT, "%02d:%02d", hour, minute)
                    + " 检查课表");
        }, store.autoRefreshHour, store.autoRefreshMinute, true).show();
    }

    private void editCacheLimit() {
        final EditText input = new EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(MusicCache.getLimitMb(this)));
        input.setSelectAllOnFocus(true);
        input.setTextSize(17);
        input.setGravity(Gravity.CENTER);
        FrameLayout box = new FrameLayout(this);
        int pad = Ui.dp(this, 20);
        box.setPadding(pad, 0, pad, 0);
        box.addView(input, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 56)));
        new AlertDialog.Builder(this)
                .setTitle("音乐缓存文件上限（MB）")
                .setMessage("自定义 64–10240 MB；超过 1024MB 会自动换算为 GB。超限时清理最久未使用的缓存。")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", (d, w) -> {
                    int value;
                    try {
                        value = Integer.parseInt(input.getText().toString().trim());
                    } catch (Exception e) {
                        Ui.toast(this, "请输入 64–10240 的数字");
                        return;
                    }
                    if (value < 64 || value > 10240) {
                        Ui.toast(this, "请输入 64–10240 的数字");
                        return;
                    }
                    MusicCache.setLimitMb(this, value);
                    refresh();
                    Ui.toast(this, "音乐缓存上限已设为 " + MusicCache.formatMb(this));
                })
                .show();
    }

    private void pickStartDate() {
        LocalDate current;
        try {
            current = LocalDate.parse(store.semester.startDate);
        } catch (Exception e) {
            current = LocalDate.now();
        }
        DatePickerDialog d = new DatePickerDialog(this, R.style.AppDatePicker,
                (view, year, month, dayOfMonth) -> {
                    LocalDate picked = LocalDate.of(year, month + 1, dayOfMonth);
                    LocalDate monday = picked.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                    store.semester.startDate = monday.toString();
                    store.saveAll();
                    if (!monday.equals(picked)) Ui.toast(this, "已自动调整为该周周一");
                    refresh();
                }, current.getYear(), current.getMonthValue() - 1, current.getDayOfMonth());
        d.setTitle("选择开学第一周的周一");
        d.show();
    }

    private void pickWeeks() {
        final int[] values = {16, 18, 20, 22};
        String[] labels = {"16 周", "18 周", "20 周", "22 周"};
        int checked = 2;
        for (int i = 0; i < values.length; i++) if (values[i] == store.semester.totalWeeks) checked = i;
        new AlertDialog.Builder(this)
                .setTitle("学期总周数")
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    store.semester.totalWeeks = values[which];
                    store.saveAll();
                    dialog.dismiss();
                    refresh();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void confirmClear() {
        new AlertDialog.Builder(this)
                .setTitle("清空全部课表？")
                .setMessage("本机保存的课程将被删除，此操作不可撤销。")
                .setNegativeButton("取消", null)
                .setPositiveButton("清空", (d, w) -> {
                    store.clear();
                    Ui.toast(this, "课表已清空");
                }).show();
    }

    private boolean canUseFullScreen() {
        if (Build.VERSION.SDK_INT < 34) return true;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        return nm == null || nm.canUseFullScreenIntent();
    }

    private void requestReminderPermissions() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATIONS);
            return;
        }
        if (Build.VERSION.SDK_INT >= 31 && !ReminderScheduler.canScheduleExact(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("允许准时提醒")
                    .setMessage("需要“闹钟和提醒”权限，才能按设置的提前分钟数准时提醒。")
                    .setNegativeButton("稍后", null)
                    .setPositiveButton("去授权", (d, w) ->
                            ReminderScheduler.openExactAlarmSettings(this))
                    .show();
            return;
        }
        if (Build.VERSION.SDK_INT >= 34 && !canUseFullScreen()) {
            new AlertDialog.Builder(this)
                    .setTitle("允许全屏通知")
                    .setMessage("Android 14 起需要允许全屏通知，锁屏弹窗才能正常显示。\n\n"
                            + "小米/OPPO/vivo 还需在系统设置里允许锁屏显示、后台弹出界面。")
                    .setNegativeButton("稍后", null)
                    .setPositiveButton("去授权", (d, w) -> openFullScreenSettings())
                    .show();
            return;
        }
        Ui.toast(this, "上课提醒已开启");
        ReminderScheduler.scheduleAll(this);
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (store != null) {
            if (store.remindersEnabled) ReminderScheduler.scheduleAll(this);
            TimetableRefreshScheduler.schedule(this);
            refresh();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIFICATIONS) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                requestReminderPermissions();
            } else {
                store.remindersEnabled = false;
                store.saveAll();
                refresh();
                Ui.toast(this, "没有通知权限，提醒无法显示");
            }
        }
    }

    private void openPermissionHelp() {
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle("提醒弹窗设置")
                .setMessage("如果上课前没有弹窗：\n\n"
                        + "1. 通知类别“上课提醒”设为重要，允许横幅/悬浮/锁屏\n"
                        + "2. Android 14+ 允许“全屏通知”\n"
                        + "3. vivo：设置 → 应用与权限 → 权限管理 → 龙院课表 → "
                        + "“后台弹出界面”“锁屏显示”“自启动”全部允许\n"
                        + "4. 电池设置里允许后台高耗电，不要省电限制\n\n"
                        + "备忘录能弹、上课提醒不弹，通常就是通知类别或后台弹出权限被限制。")
                .setNegativeButton("关闭", null)
                .setPositiveButton("提醒类别", (d, w) -> openChannelSettings());
        if (Build.VERSION.SDK_INT >= 34) {
            b.setNeutralButton("全屏通知", (d, w) -> openFullScreenSettings());
        } else {
            b.setNeutralButton("通知设置", (d, w) -> openNotificationSettings());
        }
        b.show();
    }

    private void openChannelSettings() {
        if (Build.VERSION.SDK_INT < 26) {
            openNotificationSettings();
            return;
        }
        try {
            Intent i = new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS);
            i.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            i.putExtra(Settings.EXTRA_CHANNEL_ID, ReminderNotifier.CHANNEL_ID);
            startActivity(i);
        } catch (Exception e) {
            openNotificationSettings();
        }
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

    private void openFullScreenSettings() {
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

    private String formatDate(String value) {
        try {
            return LocalDate.parse(value).format(DateTimeFormatter.ofPattern("yyyy年M月d日"));
        } catch (Exception e) {
            return value;
        }
    }
}
