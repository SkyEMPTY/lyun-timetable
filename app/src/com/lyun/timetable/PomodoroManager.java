package com.lyun.timetable;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/** Persistent, alarm-backed Pomodoro engine. */
public final class PomodoroManager {

    public static final String ACTION_TICK = "com.lyun.timetable.ACTION_POMODORO_TICK";
    private static final String PREFS = "pomodoro";
    private static final int REQUEST_CODE = 7101;

    private PomodoroManager() {
    }

    public static class State {
        public int focusMinutes = 25;
        public int breakMinutes = 5;
        public int cycles = 4;
        public int completed = 0;
        public String phase = "idle"; // idle, focus, break, done
        public boolean running = false;
        public long endAt = 0L;
        public long remainingMs = 25 * 60 * 1000L;

        public long remaining() {
            if (running) return Math.max(0L, endAt - System.currentTimeMillis());
            return Math.max(0L, remainingMs);
        }

        public long phaseTotalMs() {
            if ("break".equals(phase)) return Math.max(1, breakMinutes) * 60 * 1000L;
            if ("done".equals(phase)) return 1L;
            return Math.max(1, focusMinutes) * 60 * 1000L;
        }

        public String phaseLabel() {
            if ("focus".equals(phase)) return "专注中";
            if ("break".equals(phase)) return "休息中";
            if ("done".equals(phase)) return "已完成";
            return "准备开始";
        }
    }

    public static State read(Context context) {
        SharedPreferences sp = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        State s = new State();
        s.focusMinutes = clamp(sp.getInt("focusMinutes", 25), 1, 120);
        s.breakMinutes = clamp(sp.getInt("breakMinutes", 5), 1, 60);
        s.cycles = clamp(sp.getInt("cycles", 4), 1, 12);
        s.completed = clamp(sp.getInt("completed", 0), 0, s.cycles);
        s.phase = sp.getString("phase", "idle");
        if (!"focus".equals(s.phase) && !"break".equals(s.phase)
                && !"done".equals(s.phase)) s.phase = "idle";
        s.running = sp.getBoolean("running", false);
        s.endAt = sp.getLong("endAt", 0L);
        s.remainingMs = sp.getLong("remainingMs", s.focusMinutes * 60 * 1000L);
        if (s.remainingMs <= 0) s.remainingMs = s.focusMinutes * 60 * 1000L;
        return s;
    }

    public static void save(Context context, State s) {
        context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putInt("focusMinutes", s.focusMinutes)
                .putInt("breakMinutes", s.breakMinutes)
                .putInt("cycles", s.cycles)
                .putInt("completed", s.completed)
                .putString("phase", s.phase)
                .putBoolean("running", s.running)
                .putLong("endAt", s.endAt)
                .putLong("remainingMs", s.remainingMs)
                .apply();
    }

    public static boolean configure(Context context, int focus, int breakMinutes, int cycles) {
        State s = read(context);
        if (s.running) return false;
        s.focusMinutes = clamp(focus, 1, 120);
        s.breakMinutes = clamp(breakMinutes, 1, 60);
        s.cycles = clamp(cycles, 1, 12);
        s.completed = 0;
        s.phase = "idle";
        s.remainingMs = s.focusMinutes * 60 * 1000L;
        s.endAt = 0L;
        save(context, s);
        cancelAlarm(context);
        return true;
    }

    public static void start(Context context) {
        State s = read(context);
        if (s.running) return;
        if ("idle".equals(s.phase) || "done".equals(s.phase)) {
            s.phase = "focus";
            s.completed = 0;
            s.remainingMs = s.focusMinutes * 60 * 1000L;
        }
        if (s.remainingMs <= 0) {
            s.remainingMs = ("break".equals(s.phase) ? s.breakMinutes : s.focusMinutes) * 60 * 1000L;
        }
        s.running = true;
        s.endAt = System.currentTimeMillis() + s.remainingMs;
        save(context, s);
        schedule(context, s.endAt);
        PomodoroNotifier.ensureChannel(context);
    }

    public static void pause(Context context) {
        State s = read(context);
        if (!s.running) return;
        s.remainingMs = s.remaining();
        s.running = false;
        s.endAt = 0L;
        save(context, s);
        cancelAlarm(context);
    }

    public static void finish(Context context) {
        PomodoroMusicPlayer.get().stop();
        State s = read(context);
        s.phase = "idle";
        s.running = false;
        s.completed = 0;
        s.endAt = 0L;
        s.remainingMs = s.focusMinutes * 60 * 1000L;
        save(context, s);
        cancelAlarm(context);
    }

    public static void reset(Context context) {
        finish(context);
    }

    public static boolean isFocusLocked(Context context) {
        State s = read(context);
        return "focus".equals(s.phase) && !"idle".equals(s.phase);
    }

    public static void skip(Context context) {
        State s = read(context);
        if (!"focus".equals(s.phase) && !"break".equals(s.phase)) return;
        s.running = true;
        s.endAt = System.currentTimeMillis() - 1L;
        s.remainingMs = 0L;
        save(context, s);
        onAlarm(context);
    }

    public static void reconcile(Context context) {
        State s = read(context);
        if (s.running && s.endAt > 0L && s.endAt <= System.currentTimeMillis() + 500L) {
            onAlarm(context);
        }
    }

    public static void ensureScheduled(Context context) {
        State s = read(context);
        if (!s.running) {
            cancelAlarm(context);
            return;
        }
        if (s.endAt <= System.currentTimeMillis()) onAlarm(context);
        else schedule(context, s.endAt);
    }

    public static synchronized void onAlarm(Context context) {
        State s = read(context);
        if (!s.running) return;
        long now = System.currentTimeMillis();
        if (s.endAt > now + 1500L) {
            schedule(context, s.endAt);
            return;
        }

        String oldPhase = s.phase;
        if ("focus".equals(oldPhase)) {
            s.completed = Math.min(s.cycles, s.completed + 1);
            PomodoroMusicPlayer.get().stop();
            if (s.completed >= s.cycles) {
                s.phase = "done";
                s.running = false;
                s.endAt = 0L;
                s.remainingMs = 0L;
                save(context, s);
                cancelAlarm(context);
                PomodoroNotifier.show(context, "番茄钟完成", "已完成 " + s.completed + " / " + s.cycles + " 轮专注", true);
                return;
            }
            s.phase = "break";
            s.endAt = now + s.breakMinutes * 60 * 1000L;
            s.remainingMs = s.breakMinutes * 60 * 1000L;
            s.running = true;
            save(context, s);
            schedule(context, s.endAt);
            PomodoroNotifier.show(context, "专注结束 · 休息一下",
                    "已完成 " + s.completed + " / " + s.cycles + " 轮，休息 " + s.breakMinutes + " 分钟", false);
        } else if ("break".equals(oldPhase)) {
            s.phase = "focus";
            s.endAt = now + s.focusMinutes * 60 * 1000L;
            s.remainingMs = s.focusMinutes * 60 * 1000L;
            s.running = true;
            save(context, s);
            schedule(context, s.endAt);
            PomodoroNotifier.show(context, "休息结束 · 开始专注",
                    "第 " + s.completed + " / " + s.cycles + " 轮，专注 " + s.focusMinutes + " 分钟", false);
        } else {
            s.running = false;
            s.endAt = 0L;
            save(context, s);
            cancelAlarm(context);
        }
    }

    private static void schedule(Context context, long at) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(context, PomodoroReceiver.class);
        i.setAction(ACTION_TICK);
        PendingIntent pi = PendingIntent.getBroadcast(context, REQUEST_CODE, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            if (ReminderScheduler.canScheduleExact(context)) {
                try {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                } catch (SecurityException e) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
                }
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
        } catch (SecurityException ignored) {
        }
    }

    private static void cancelAlarm(Context context) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(context, PomodoroReceiver.class);
        i.setAction(ACTION_TICK);
        PendingIntent pi = PendingIntent.getBroadcast(context, REQUEST_CODE, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
