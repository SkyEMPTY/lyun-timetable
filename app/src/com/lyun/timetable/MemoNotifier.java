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

public final class MemoNotifier {

    public static final String CHANNEL_ID = "memo_reminders_v1";
    public static final String EXTRA_ID = "memo_id";
    public static final String EXTRA_TITLE = "memo_title";
    public static final String EXTRA_NOTE = "memo_note";
    public static final String EXTRA_TIME = "memo_time";
    public static final String EXTRA_NOTIFICATION_ID = "memo_notification_id";

    private MemoNotifier() {
    }

    public static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "备忘提醒",
                NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("你为每条备忘自定义的通知时间");
        channel.enableLights(true);
        channel.setLightColor(Ui.PRIMARY);
        channel.enableVibration(true);
        channel.setVibrationPattern(new long[]{0, 200, 120, 200});
        channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        channel.setSound(Settings.System.DEFAULT_NOTIFICATION_URI, attrs);
        nm.createNotificationChannel(channel);
    }

    public static void show(Context context, Intent data) {
        ensureChannel(context);
        Context app = context.getApplicationContext();
        String title = data.getStringExtra(EXTRA_TITLE);
        if (title == null || title.trim().isEmpty()) title = "备忘提醒";
        String note = data.getStringExtra(EXTRA_NOTE);
        if (note == null) note = "";
        String time = data.getStringExtra(EXTRA_TIME);
        if (time == null) time = "";
        int id = data.getIntExtra(EXTRA_NOTIFICATION_ID, 8100);

        Intent open = new Intent(app, MainActivity.class);
        open.putExtra("open_memo", true);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent content = PendingIntent.getActivity(app, id, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String big = "备忘：" + title + "\n"
                + (note.trim().isEmpty() ? "" : "备注：" + note + "\n")
                + "通知时间：" + time;
        Notification.Builder builder = new Notification.Builder(app, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(note.trim().isEmpty() ? ("通知时间 " + time) : note)
                .setStyle(new Notification.BigTextStyle().bigText(big))
                .setSubText("备忘提醒 · 龙院课表")
                .setCategory(Notification.CATEGORY_REMINDER)
                .setPriority(Notification.PRIORITY_HIGH)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setColor(Ui.PRIMARY)
                .setWhen(System.currentTimeMillis())
                .setShowWhen(true)
                .setAutoCancel(true)
                .setContentIntent(content)
                .setTimeoutAfter(60 * 60 * 1000);

        NotificationManager nm = (NotificationManager) app.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        try {
            nm.notify(id, builder.build());
        } catch (SecurityException ignored) {
        }
    }
}
