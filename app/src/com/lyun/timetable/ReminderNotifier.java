package com.lyun.timetable;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public final class ReminderNotifier {

    public static final String CHANNEL_ID = "course_reminders_v3";
    public static final String EXTRA_COURSE = "course";
    public static final String EXTRA_TEACHER = "teacher";
    public static final String EXTRA_LOCATION = "location";
    public static final String EXTRA_TIME = "time";
    public static final String EXTRA_START = "start";
    public static final String EXTRA_RANGE = "range";
    public static final String EXTRA_MINUTES = "minutes";
    public static final String EXTRA_DATE = "date";
    public static final String EXTRA_NOTIFICATION_ID = "notification_id";
    public static final String EXTRA_CLASS_START_MS = "class_start_ms";

    private ReminderNotifier() {
    }

    public static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "上课提醒（横幅弹窗）",
                NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("按设置提前提醒课程；高重要性渠道用于状态栏横幅和锁屏提醒");
        channel.enableLights(true);
        channel.setLightColor(Ui.PRIMARY);
        channel.enableVibration(true);
        channel.setVibrationPattern(new long[]{0, 220, 120, 220});
        channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        channel.setShowBadge(true);
        if (Build.VERSION.SDK_INT >= 26) {
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            channel.setSound(Settings.System.DEFAULT_NOTIFICATION_URI, attrs);
        }
        nm.createNotificationChannel(channel);
    }

    public static void show(Context context, Course course, LocalDate date, int notificationId) {
        if (course == null) return;
        Intent data = new Intent();
        data.putExtra(EXTRA_COURSE, course.name);
        data.putExtra(EXTRA_TEACHER, course.teacher);
        data.putExtra(EXTRA_LOCATION, course.location);
        data.putExtra(EXTRA_TIME, course.clockTimeText());
        data.putExtra(EXTRA_START, SectionTimes.startText(course.start));
        data.putExtra(EXTRA_RANGE, course.clockText());
        data.putExtra(EXTRA_MINUTES, Store.get(context).reminderMinutesBefore);
        LocalDate day = date == null ? LocalDate.now() : date;
        data.putExtra(EXTRA_DATE, day.toString());
        data.putExtra(EXTRA_NOTIFICATION_ID, notificationId);
        try {
            long classStartMs = java.time.LocalDateTime.of(day,
                            SectionTimes.startTime(course.start))
                    .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
            data.putExtra(EXTRA_CLASS_START_MS, classStartMs);
        } catch (Exception ignored) {
        }
        show(context, data);
    }

    public static void show(Context context, Intent data) {
        ensureChannel(context);
        String name = data.getStringExtra(EXTRA_COURSE);
        if (name == null || name.isEmpty()) name = "即将上课";
        String teacher = or(data.getStringExtra(EXTRA_TEACHER), "教师待定");
        String location = or(data.getStringExtra(EXTRA_LOCATION), "教室待定");
        String time = or(data.getStringExtra(EXTRA_TIME), "时间待定");
        int id = data.getIntExtra(EXTRA_NOTIFICATION_ID, 5000);
        String date = data.getStringExtra(EXTRA_DATE);
        String dateText = "";
        try {
            if (date != null) {
                dateText = LocalDate.parse(date).format(DateTimeFormatter.ofPattern("M月d日"));
            }
        } catch (Exception ignored) {
        }

        Context app = context.getApplicationContext();
        Intent open = new Intent(app, ReminderActivity.class);
        open.putExtras(data);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent content = PendingIntent.getActivity(app, id, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String displayName = name.length() > 12 ? TimetableView.shortName(name) : name;
        String start = data.getStringExtra(EXTRA_START);
        if (start == null || start.isEmpty()) {
            start = time;
        }
        String range = data.getStringExtra(EXTRA_RANGE);
        if (range == null || range.isEmpty()) {
            range = start;
        }
        String shortRoom = location.replace("东肖校区", "").trim();
        if (shortRoom.isEmpty()) shortRoom = location;
        int minutes = data.getIntExtra(EXTRA_MINUTES, Store.get(app).reminderMinutesBefore);
        if (minutes < 1) minutes = 1;
        String title = displayName;
        String line = teacher + " · " + range + " · " + shortRoom;
        String big = "课程：" + name + "\n"
                + "教师：" + teacher + "\n"
                + "时间：" + time + "\n"
                + "教室：" + location + "\n\n"
                + "还有 " + minutes + " 分钟上课"
                + (dateText.isEmpty() ? "" : "（" + dateText + "）");

        Intent dismissIntent = new Intent(app, DismissReminderReceiver.class);
        dismissIntent.putExtra(EXTRA_NOTIFICATION_ID, id);
        PendingIntent dismiss = PendingIntent.getBroadcast(app, id + 100000, dismissIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder = new Notification.Builder(app, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(line)
                .setStyle(new Notification.BigTextStyle().bigText(big))
                .setSubText(minutes + " 分钟后上课 · 龙院课表")
                .setCategory(Notification.CATEGORY_REMINDER)
                .setPriority(Notification.PRIORITY_MAX)
                .setDefaults(Notification.DEFAULT_ALL)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setColor(Ui.PRIMARY)
                .setWhen(System.currentTimeMillis())
                .setShowWhen(true)
                // Do not use an ongoing notification here: vivo/ColorOS often
                // silence ongoing notifications, so no heads-up/full-screen.
                .setAutoCancel(true)
                .setOngoing(false)
                .setOnlyAlertOnce(false)
                .setContentIntent(content)
                .addAction(new Notification.Action.Builder(
                        Icon.createWithResource(app, R.drawable.ic_notification),
                        "知道了", dismiss).build())
                .setTimeoutAfter(30 * 60 * 1000);

        boolean fullScreenAllowed = true;
        if (Build.VERSION.SDK_INT >= 34) {
            NotificationManager nm = (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
            fullScreenAllowed = nm == null || nm.canUseFullScreenIntent();
        }
        if (fullScreenAllowed) {
            builder.setFullScreenIntent(content, true);
        }

        NotificationManager nm = (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        try {
            nm.notify(id, builder.build());
        } catch (SecurityException ignored) {
        }

        // Some OEMs suppress heads-up banners while the app is already in front.
        // In that case show the reminder card directly; background delivery still
        // relies on the high-importance notification + full-screen intent.
        if (MainActivity.isForeground()) {
            try {
                Intent direct = new Intent(app, ReminderActivity.class);
                direct.putExtras(data);
                direct.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                app.startActivity(direct);
            } catch (Exception ignored) {
            }
        }
    }

    private static String or(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }
}
