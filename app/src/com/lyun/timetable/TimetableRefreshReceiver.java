package com.lyun.timetable;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class TimetableRefreshReceiver extends BroadcastReceiver {

    private static final String CHANNEL = "timetable_refresh_v1";

    @Override
    public void onReceive(Context context, Intent intent) {
        TimetableRefreshScheduler.schedule(context);
        Store store = Store.get(context);
        if (java.time.LocalDate.now().toString().equals(store.autoRefreshLastDate)) return;
        ensureChannel(context);
        Intent open = new Intent(context, MainActivity.class);
        open.putExtra("auto_refresh", true);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(context, 7311, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder builder = new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("课表自动刷新")
                .setContentText("点击打开并自动更新今天的课表")
                .setStyle(new Notification.BigTextStyle().bigText(
                        "点击后会用已保存的登录状态自动刷新课表；登录失效时需要重新登录。"))
                .setCategory(Notification.CATEGORY_REMINDER)
                .setPriority(Notification.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(pi);
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            try {
                nm.notify(7312, builder.build());
            } catch (SecurityException ignored) {
            }
        }
    }

    private void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel channel = new NotificationChannel(CHANNEL, "课表自动刷新",
                NotificationManager.IMPORTANCE_DEFAULT);
        channel.setDescription("每日课表刷新提醒");
        nm.createNotificationChannel(channel);
    }
}
