package com.lyun.timetable;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalTime;

/**
 * 作息时间。默认值来自龙岩学院教务处（2021 版，共 11 节），
 * 用户可以在“我的 → 作息时间”里逐节自定义。
 */
public final class SectionTimes {

    public static final int COUNT = 11;

    public static final String[] DEFAULT_START = {
            "08:00", "08:55", "10:00", "10:55", "14:30",
            "15:25", "16:20", "17:15", "19:00", "19:55", "20:50"
    };
    public static final String[] DEFAULT_END = {
            "08:45", "09:40", "10:45", "11:40", "15:15",
            "16:10", "17:05", "18:00", "19:45", "20:40", "21:35"
    };

    private static String[] starts = DEFAULT_START.clone();
    private static String[] ends = DEFAULT_END.clone();
    private static boolean loaded = false;

    private SectionTimes() {
    }

    public static synchronized void load(Context context) {
        SharedPreferences sp = context.getApplicationContext()
                .getSharedPreferences("lyun_timetable", Context.MODE_PRIVATE);
        String raw = sp.getString("section_times", null);
        if (raw != null) {
            try {
                JSONObject o = new JSONObject(raw);
                JSONArray a = o.optJSONArray("starts");
                JSONArray b = o.optJSONArray("ends");
                if (a != null && b != null && a.length() == COUNT && b.length() == COUNT) {
                    String[] ns = new String[COUNT];
                    String[] ne = new String[COUNT];
                    for (int i = 0; i < COUNT; i++) {
                        ns[i] = a.getString(i);
                        ne[i] = b.getString(i);
                        validateOne(ns[i], ne[i]);
                    }
                    starts = ns;
                    ends = ne;
                }
            } catch (Exception ignored) {
                starts = DEFAULT_START.clone();
                ends = DEFAULT_END.clone();
            }
        }
        loaded = true;
    }

    public static synchronized void save(Context context, String[] newStarts, String[] newEnds) {
        if (newStarts == null || newEnds == null
                || newStarts.length != COUNT || newEnds.length != COUNT) {
            throw new IllegalArgumentException("作息时间数量不正确");
        }
        for (int i = 0; i < COUNT; i++) validateOne(newStarts[i], newEnds[i]);
        starts = newStarts.clone();
        ends = newEnds.clone();
        try {
            JSONObject o = new JSONObject();
            JSONArray a = new JSONArray();
            JSONArray b = new JSONArray();
            for (int i = 0; i < COUNT; i++) {
                a.put(starts[i]);
                b.put(ends[i]);
            }
            o.put("starts", a);
            o.put("ends", b);
            context.getApplicationContext()
                    .getSharedPreferences("lyun_timetable", Context.MODE_PRIVATE)
                    .edit().putString("section_times", o.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public static synchronized void reset(Context context) {
        starts = DEFAULT_START.clone();
        ends = DEFAULT_END.clone();
        context.getApplicationContext()
                .getSharedPreferences("lyun_timetable", Context.MODE_PRIVATE)
                .edit().remove("section_times").apply();
    }

    public static String[] currentStarts() {
        ensureLoaded();
        return starts.clone();
    }

    public static String[] currentEnds() {
        ensureLoaded();
        return ends.clone();
    }

    private static void ensureLoaded() {
        if (!loaded) {
            starts = DEFAULT_START.clone();
            ends = DEFAULT_END.clone();
        }
    }

    private static void validateOne(String start, String end) {
        LocalTime s = LocalTime.parse(start);
        LocalTime e = LocalTime.parse(end);
        if (!e.isAfter(s)) {
            throw new IllegalArgumentException("第 " + start + " 节的结束时间必须晚于开始时间");
        }
    }

    public static int clamp(int section) {
        if (section < 1) return 1;
        if (section > COUNT) return COUNT;
        return section;
    }

    public static LocalTime startTime(int section) {
        ensureLoaded();
        return LocalTime.parse(starts[clamp(section) - 1]);
    }

    public static String startText(int section) {
        ensureLoaded();
        return starts[clamp(section) - 1];
    }

    public static String endText(int section) {
        ensureLoaded();
        return ends[clamp(section) - 1];
    }

    public static String rangeText(int start, int end) {
        ensureLoaded();
        int a = clamp(start);
        int b = clamp(Math.max(start, end));
        return starts[a - 1] + " - " + ends[b - 1];
    }

    public static String periodName(int section) {
        int s = clamp(section);
        if (s <= 4) return "上午";
        if (s <= 8) return "下午";
        return "晚上";
    }

    public static String[] allDisplayRows() {
        ensureLoaded();
        String[] rows = new String[COUNT];
        for (int i = 0; i < COUNT; i++) {
            rows[i] = "第" + (i + 1) + "节  " + starts[i] + " - " + ends[i];
        }
        return rows;
    }
}
