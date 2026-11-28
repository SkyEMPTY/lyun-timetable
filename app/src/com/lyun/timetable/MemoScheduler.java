package com.lyun.timetable;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Schedules absolute notification times chosen for each memo. */
public final class MemoScheduler {

    public static final String ALARM_ACTION = "com.lyun.timetable.ACTION_MEMO_REMINDER";
    private static final String PREFS = "memo_alarms";
    private static final String KEY_CODES = "codes";
    private static final int MAX_ALARMS = 150;

    private MemoScheduler() {
    }

    public static void scheduleAll(Context context) {
        Context app = context.getApplicationContext();
        Store store = Store.get(app);
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        cancelPrevious(app, am);

        long now = System.currentTimeMillis();
        List<Memo> upcoming = new ArrayList<>();
        for (Memo memo : store.memos) {
            if (!memo.done && memo.remindAt > now) upcoming.add(memo);
        }
        Collections.sort(upcoming, Comparator.comparingLong(m -> m.remindAt));
        int count = Math.min(upcoming.size(), MAX_ALARMS);
        Set<String> codes = new HashSet<>();
        boolean exact = ReminderScheduler.canScheduleExact(app);
        for (int i = 0; i < count; i++) {
            Memo memo = upcoming.get(i);
            int requestCode = 4000 + i;
            Intent intent = new Intent(app, MemoReceiver.class);
            intent.setAction(ALARM_ACTION);
            intent.putExtra(MemoNotifier.EXTRA_ID, memo.id);
            intent.putExtra(MemoNotifier.EXTRA_TITLE, memo.title);
            intent.putExtra(MemoNotifier.EXTRA_NOTE, memo.note);
            intent.putExtra(MemoNotifier.EXTRA_TIME, memo.dateTimeText());
            intent.putExtra(MemoNotifier.EXTRA_NOTIFICATION_ID, requestCode + 8000);
            PendingIntent pi = PendingIntent.getBroadcast(app, requestCode, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            try {
                if (exact) {
                    try {
                        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, memo.remindAt, pi);
                    } catch (SecurityException e) {
                        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, memo.remindAt, pi);
                    }
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, memo.remindAt, pi);
                }
                codes.add(String.valueOf(requestCode));
            } catch (SecurityException ignored) {
            }
        }
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putStringSet(KEY_CODES, codes).apply();
    }

    public static void cancelAll(Context context) {
        Context app = context.getApplicationContext();
        AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        if (am != null) cancelPrevious(app, am);
    }

    private static void cancelPrevious(Context app, AlarmManager am) {
        SharedPreferences sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Set<String> old = sp.getStringSet(KEY_CODES, new HashSet<>());
        for (String raw : old) {
            try {
                int code = Integer.parseInt(raw);
                Intent intent = new Intent(app, MemoReceiver.class);
                intent.setAction(ALARM_ACTION);
                PendingIntent pi = PendingIntent.getBroadcast(app, code, intent,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                am.cancel(pi);
            } catch (Exception ignored) {
            }
        }
        sp.edit().putStringSet(KEY_CODES, new HashSet<>()).apply();
    }
}
