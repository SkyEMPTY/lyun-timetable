package com.lyun.timetable;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class Course {
    public String id = UUID.randomUUID().toString();
    public String name = "";
    public String teacher = "";
    public String location = "";
    public String note = "";
    public int day = 1;
    public int start = 1;
    public int end = 2;
    public int color = 0;
    public List<Integer> weeks = new ArrayList<>();

    public Course() {
    }

    public static String dayName(int day) {
        String[] names = {"", "周一", "周二", "周三", "周四", "周五", "周六", "周日"};
        return day >= 1 && day <= 7 ? names[day] : "周一";
    }

    public static String fullDayName(int day) {
        String[] names = {"", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日"};
        return day >= 1 && day <= 7 ? names[day] : "星期一";
    }

    public boolean activeInWeek(int week) {
        return weeks.contains(week);
    }

    public String timeText() {
        if (start == end) return dayName(day) + " 第" + start + "节";
        return dayName(day) + " 第" + start + "-" + end + "节";
    }

    public String clockText() {
        return SectionTimes.rangeText(start, end);
    }

    public String clockTimeText() {
        return timeText() + "  " + clockText();
    }

    public String weeksText() {
        if (weeks == null || weeks.isEmpty()) return "周次待定";
        List<Integer> sorted = new ArrayList<>(weeks);
        Collections.sort(sorted);
        if (sorted.size() == 1) return sorted.get(0) + "周";

        boolean allOdd = true, allEven = true;
        for (int w : sorted) {
            if (w % 2 == 0) allOdd = false;
            else allEven = false;
        }
        if (sorted.size() >= 4 && (allOdd || allEven)) {
            boolean consecutive = true;
            for (int i = 1; i < sorted.size(); i++) {
                if (sorted.get(i) - sorted.get(i - 1) != 2) {
                    consecutive = false;
                    break;
                }
            }
            if (consecutive) {
                return sorted.get(0) + "-" + sorted.get(sorted.size() - 1) + "周" + (allOdd ? "(单)" : "(双)");
            }
        }

        StringBuilder sb = new StringBuilder();
        int i = 0;
        while (i < sorted.size()) {
            int begin = sorted.get(i);
            int last = begin;
            while (i + 1 < sorted.size() && sorted.get(i + 1) == last + 1) {
                i++;
                last = sorted.get(i);
            }
            if (sb.length() > 0) sb.append(", ");
            if (begin == last) sb.append(begin);
            else sb.append(begin).append("-").append(last);
            i++;
        }
        return sb.append("周").toString();
    }

    public String teacherOr(String fallback) {
        return teacher == null || teacher.trim().isEmpty() ? fallback : teacher;
    }

    public String locationOr(String fallback) {
        return location == null || location.trim().isEmpty() ? fallback : location;
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("name", name);
            o.put("teacher", teacher);
            o.put("location", location);
            o.put("note", note);
            o.put("day", day);
            o.put("start", start);
            o.put("end", end);
            o.put("color", color);
            JSONArray a = new JSONArray();
            for (int w : weeks) a.put(w);
            o.put("weeks", a);
        } catch (Exception ignored) {
        }
        return o;
    }

    public static Course fromJson(JSONObject o) {
        Course c = new Course();
        c.id = o.optString("id", UUID.randomUUID().toString());
        c.name = o.optString("name", "");
        c.teacher = o.optString("teacher", "");
        c.location = o.optString("location", "");
        c.note = o.optString("note", "");
        c.day = o.optInt("day", 1);
        c.start = o.optInt("start", 1);
        c.end = o.optInt("end", c.start);
        c.color = o.optInt("color", 0);
        JSONArray a = o.optJSONArray("weeks");
        c.weeks.clear();
        if (a != null) {
            for (int i = 0; i < a.length(); i++) c.weeks.add(a.optInt(i));
        }
        if (c.weeks.isEmpty()) {
            for (int i = 1; i <= 20; i++) c.weeks.add(i);
        }
        Collections.sort(c.weeks);
        return c;
    }
}
