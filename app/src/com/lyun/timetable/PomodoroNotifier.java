package com.lyun.timetable;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.os.Build;
import android.provider.Settings;

/** Phase-complete notifications for the Pomodoro timer. */
public final class PomodoroNotifier {

    public static final String CHANNEL_ID = "pomodoro_v1";

    private PomodoroNotifier() {
    }

    public static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "番茄钟提醒",
                NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("专注/休息阶段结束提醒");
        channel.enableLights(true);
        channel.setLightColor(0xFFFFA45E);
        channel.enableVibration(true);
        channel.setVibrationPattern(new long[]{0, 180, 100, 180});
        channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        channel.setSound(Settings.System.DEFAULT_NOTIFICATION_URI, attrs);
        nm.createNotificationChannel(channel);
    }

    public static void show(Context context, String title, String text, boolean finished) {
        ensureChannel(context);
        Context app = context.getApplicationContext();
        Intent open = new Intent(app, MainActivity.class);
        open.putExtra("open_daily_pomodoro", true);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent content = PendingIntent.getActivity(app, 9200, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = new Notification.Builder(app, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setSubText("龙院课表 · 日常")
                .setCategory(Notification.CATEGORY_REMINDER)
                .setPriority(Notification.PRIORITY_HIGH)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setColor(0xFFF0A23C)
                .setWhen(System.currentTimeMillis())
                .setAutoCancel(true)
                .setContentIntent(content)
                .setTimeoutAfter(10 * 60 * 1000);
        NotificationManager nm = (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        try {
            nm.notify(finished ? 9201 : 9202, builder.build());
        } catch (SecurityException ignored) {
        }
    }
}
