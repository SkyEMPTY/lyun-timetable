package com.lyun.timetable;

import org.json.JSONObject;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;

public class Semester {
    public String name = "本学期";
    public String startDate = "2026-09-07";
    public int totalWeeks = 20;

    public Semester() {
    }

    public Semester(String name, String startDate, int totalWeeks) {
        this.name = name;
        this.startDate = startDate;
        this.totalWeeks = totalWeeks;
    }

    public LocalDate start() {
        try {
            return LocalDate.parse(startDate);
        } catch (Exception e) {
            return LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        }
    }

    public int currentWeek() {
        LocalDate start = start();
        long days = ChronoUnit.DAYS.between(start, LocalDate.now());
        int week = (int) Math.floor(days / 7.0) + 1;
        if (week < 1) return 1;
        return Math.min(week, Math.max(totalWeeks, 1));
    }

    public int weekFor(LocalDate date) {
        if (date == null) return 0;
        long days = ChronoUnit.DAYS.between(start(), date);
        int week = (int) Math.floor(days / 7.0) + 1;
        return week;
    }

    public LocalDate mondayOf(int week) {
        return start().plusWeeks(Math.max(0, week - 1));
    }

    public LocalDate dateOf(int week, int dayIndex) {
        return mondayOf(week).plusDays(Math.max(0, dayIndex - 1));
    }

    public String rangeText(int week) {
        LocalDate mon = mondayOf(week);
        LocalDate sun = mon.plusDays(6);
        DateTimeFormatter f = DateTimeFormatter.ofPattern("M月d日");
        return mon.format(f) + " - " + sun.format(f);
    }

    public String shortRange(int week) {
        LocalDate mon = mondayOf(week);
        LocalDate sun = mon.plusDays(6);
        DateTimeFormatter f = DateTimeFormatter.ofPattern("M/d");
        return mon.format(f) + " - " + sun.format(f);
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("name", name);
            o.put("startDate", startDate);
            o.put("totalWeeks", totalWeeks);
        } catch (Exception ignored) {
        }
        return o;
    }

    public static Semester fromJson(JSONObject o) {
        Semester s = new Semester();
        if (o == null) return s;
        s.name = o.optString("name", "本学期");
        s.startDate = o.optString("startDate", "2026-09-07");
        s.totalWeeks = o.optInt("totalWeeks", 20);
        if (s.totalWeeks < 1) s.totalWeeks = 20;
        return s;
    }

    public static String defaultStartFor(String termName) {
        int year = LocalDate.now().getYear();
        int month = LocalDate.now().getMonthValue();
        boolean first = termName != null && (termName.contains("第1学期") || termName.contains("第一学期")
                || termName.contains("-1") || termName.contains("秋"));
        try {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{4})").matcher(termName == null ? "" : termName);
            if (m.find()) year = Integer.parseInt(m.group(1));
        } catch (Exception ignored) {
        }
        if (!first) {
            if (termName != null && (termName.contains("第2学期") || termName.contains("第二学期")
                    || termName.contains("-2") || termName.contains("春"))) {
                year = year + 1;
            } else {
                first = month >= 8;
            }
        }
        if (first) {
            LocalDate d = LocalDate.of(year, 9, 1);
            return d.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY)).toString();
        } else {
            LocalDate d = LocalDate.of(year, 2, 18);
            return d.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY)).toString();
        }
    }
}
