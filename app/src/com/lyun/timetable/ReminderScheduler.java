package com.lyun.timetable;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Schedules exact, wake-up alarms for the next 28 days of classes. */
public final class ReminderScheduler {

    public static final String ALARM_ACTION = "com.lyun.timetable.ACTION_CLASS_REMINDER";
    private static final String PREFS = "reminder_alarms";
    private static final String KEY_CODES = "codes";
    private static final int HORIZON_DAYS = 28;
    private static final int MAX_ALARMS = 180;

    private ReminderScheduler() {
    }

    public static void scheduleAll(Context context) {
        Context app = context.getApplicationContext();
        Store store = Store.get(app);
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        cancelPrevious(app, am);
        if (!store.remindersEnabled || store.courses.isEmpty()) return;

        LocalDateTime now = LocalDateTime.now();
        int minutesBefore = store.reminderMinutesBefore;
        List<Slot> slots = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int offset = 0; offset <= HORIZON_DAYS; offset++) {
            LocalDate date = now.toLocalDate().plusDays(offset);
            int week = store.semester.weekFor(date);
            if (week < 1 || week > store.semester.totalWeeks) continue;
            int day = date.getDayOfWeek().getValue();
            for (Course c : store.courses) {
                if (c.day != day || !c.activeInWeek(week)) continue;
                LocalTime start = SectionTimes.startTime(c.start);
                LocalDateTime startAt = date.atTime(start);
                LocalDateTime trigger = startAt.minusMinutes(minutesBefore);
                if (!trigger.isAfter(now) || !startAt.isAfter(now)) continue;
                String key = c.name + "|" + c.teacher + "|" + c.location + "|" + date + "|" + c.start;
                if (!seen.add(key)) continue;
                slots.add(new Slot(c, date, trigger));
            }
        }
        Collections.sort(slots, Comparator.comparing(s -> s.trigger));
        int count = Math.min(slots.size(), MAX_ALARMS);
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < count; i++) {
            Slot slot = slots.get(i);
            int requestCode = 1000 + i;
            Intent intent = new Intent(app, ReminderReceiver.class);
            intent.setAction(ALARM_ACTION);
            intent.putExtra(ReminderNotifier.EXTRA_COURSE, slot.course.name);
            intent.putExtra(ReminderNotifier.EXTRA_TEACHER, slot.course.teacher);
            intent.putExtra(ReminderNotifier.EXTRA_LOCATION, slot.course.location);
            intent.putExtra(ReminderNotifier.EXTRA_TIME, slot.course.clockTimeText());
            intent.putExtra(ReminderNotifier.EXTRA_START, SectionTimes.startText(slot.course.start));
            intent.putExtra(ReminderNotifier.EXTRA_RANGE, slot.course.clockText());
            intent.putExtra(ReminderNotifier.EXTRA_MINUTES, minutesBefore);
            intent.putExtra(ReminderNotifier.EXTRA_DATE, slot.date.toString());
            intent.putExtra(ReminderNotifier.EXTRA_NOTIFICATION_ID, requestCode + 5000);
            try {
                long classStartMs = java.time.LocalDateTime.of(slot.date,
                                SectionTimes.startTime(slot.course.start))
                        .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
                intent.putExtra(ReminderNotifier.EXTRA_CLASS_START_MS, classStartMs);
            } catch (Exception ignored) {
            }
            PendingIntent pi = PendingIntent.getBroadcast(app, requestCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            long triggerAt = slot.trigger.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
            try {
                if (canScheduleExact(app)) {
                    try {
                        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
                    } catch (SecurityException e) {
                        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
                    }
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi);
                }
                codes.add(String.valueOf(requestCode));
            } catch (SecurityException ignored) {
            }
        }
        SharedPreferences sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        sp.edit().putStringSet(KEY_CODES, codes).apply();
    }

    private static void cancelPrevious(Context app, AlarmManager am) {
        SharedPreferences sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Set<String> old = sp.getStringSet(KEY_CODES, new HashSet<>());
        for (String raw : old) {
            try {
                int code = Integer.parseInt(raw);
                Intent intent = new Intent(app, ReminderReceiver.class);
                intent.setAction(ALARM_ACTION);
                PendingIntent pi = PendingIntent.getBroadcast(app, code, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                am.cancel(pi);
            } catch (Exception ignored) {
            }
        }
        sp.edit().putStringSet(KEY_CODES, new HashSet<>()).apply();
    }

    public static void cancelAll(Context context) {
        Context app = context.getApplicationContext();
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        if (am != null) cancelPrevious(app, am);
    }

    public static int scheduledCount(Context context) {
        SharedPreferences sp = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return sp.getStringSet(KEY_CODES, new HashSet<>()).size();
    }

    public static boolean canScheduleExact(Context context) {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        return am != null && am.canScheduleExactAlarms();
    }

    public static boolean hasNotificationPermission(Context context) {
        if (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        return nm != null && nm.areNotificationsEnabled();
    }

    public static void openExactAlarmSettings(Activity activity) {
        if (Build.VERSION.SDK_INT < 31) return;
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
            i.setData(Uri.parse("package:" + activity.getPackageName()));
            activity.startActivity(i);
        } catch (Exception e) {
            try {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                i.setData(Uri.parse("package:" + activity.getPackageName()));
                activity.startActivity(i);
            } catch (Exception ignored) {
            }
        }
    }

    public static void testPopup(Activity activity) {
        Store store = Store.get(activity);
        Course course;
        if (!store.courses.isEmpty()) {
            course = store.courses.get(0);
        } else {
            course = new Course();
            course.name = "测试课程";
            course.teacher = "测试老师";
            course.location = "测试教室";
            course.day = LocalDate.now().getDayOfWeek().getValue();
            course.start = 1;
            course.end = 2;
        }
        ReminderNotifier.ensureChannel(activity);
        ReminderNotifier.show(activity, course, LocalDate.now(), 8888);
        Ui.toast(activity, "已发送测试提醒；没有横幅就看通知类别与全屏权限");
    }

    /** Hidden diagnostic helper used by adb to preview the reminder look. */
    public static void previewNext(Activity activity) {
        Store store = Store.get(activity);
        if (store.courses.isEmpty()) {
            Ui.toast(activity, "课表为空，无法预览提醒");
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        Course chosen = null;
        LocalDate chosenDate = now.toLocalDate();
        long best = Long.MAX_VALUE;
        for (int offset = 0; offset <= 14; offset++) {
            LocalDate date = now.toLocalDate().plusDays(offset);
            int week = store.semester.weekFor(date);
            if (week < 1 || week > store.semester.totalWeeks) continue;
            for (Course c : store.courses) {
                if (c.day != date.getDayOfWeek().getValue() || !c.activeInWeek(week)) continue;
                LocalDateTime at = date.atTime(SectionTimes.startTime(c.start));
                if (!at.isAfter(now)) continue;
                long diff = java.time.Duration.between(now, at).toMinutes();
                if (diff < best) {
                    best = diff;
                    chosen = c;
                    chosenDate = date;
                }
            }
        }
        if (chosen == null) {
            chosen = store.courses.get(0);
            chosenDate = now.toLocalDate().with(java.time.temporal.TemporalAdjusters.nextOrSame(
                    java.time.DayOfWeek.of(chosen.day)));
        }
        ReminderNotifier.show(activity, chosen, chosenDate, 9001);
    }

    private static class Slot {
        final Course course;
        final LocalDate date;
        final LocalDateTime trigger;

        Slot(Course course, LocalDate date, LocalDateTime trigger) {
            this.course = course;
            this.date = date;
            this.trigger = trigger;
        }
    }
}
