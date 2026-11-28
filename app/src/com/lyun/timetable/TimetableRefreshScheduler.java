package com.lyun.timetable;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Schedules the daily timetable check notification. */
public final class TimetableRefreshScheduler {

    public static final String ACTION_REFRESH = "com.lyun.timetable.ACTION_TIMETABLE_REFRESH";
    private static final int REQUEST = 7310;

    private TimetableRefreshScheduler() {
    }

    public static void schedule(Context context) {
        Store store = Store.get(context);
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = pending(context);
        am.cancel(pi);
        if (!store.autoRefreshEnabled) return;

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime next = LocalDateTime.of(LocalDate.now(),
                LocalTime.of(store.autoRefreshHour, store.autoRefreshMinute));
        if (!next.isAfter(now.plusMinutes(1))) next = next.plusDays(1);
        long at = next.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();
        try {
            if (ReminderScheduler.canScheduleExact(context)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (SecurityException ignored) {
        }
    }

    public static void cancel(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(pending(context));
    }

    private static PendingIntent pending(Context context) {
        Intent i = new Intent(context, TimetableRefreshReceiver.class);
        i.setAction(ACTION_REFRESH);
        return PendingIntent.getBroadcast(context, REQUEST, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
