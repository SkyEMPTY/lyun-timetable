package com.lyun.timetable;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CourseParser {

    public static class ParseResult {
        public final List<Course> courses = new ArrayList<>();
        public Semester semester = new Semester();
        public Student student = new Student();
        public String term = "";
        public boolean showWeekend = false;
    }

    public static ParseResult parseStructured(String raw) throws Exception {
        JSONObject root = new JSONObject(cleanJson(raw));
        ParseResult result = new ParseResult();

        String term = root.optString("term", "");
        JSONObject sem = root.optJSONObject("semester");
        if (sem != null) {
            result.semester = Semester.fromJson(sem);
        } else {
            result.semester = new Semester();
            result.semester.name = term.isEmpty() ? "本学期" : term;
            result.semester.startDate = Semester.defaultStartFor(result.semester.name);
        }
        if (!term.isEmpty()) result.semester.name = term;
        result.term = result.semester.name;

        JSONObject stu = root.optJSONObject("student");
        if (stu != null) result.student = Student.fromJson(stu);

        JSONArray arr = root.optJSONArray("courses");
        if (arr == null) arr = root.optJSONArray("kbList");
        if (arr == null) throw new Exception("没有找到课程数据");

        Set<String> assigned = new HashSet<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Course c = null;
            if (o.has("name") || o.has("kcmc")) {
                c = parseOne(o, result, assigned);
            }
            if (c != null && !c.name.isEmpty()) {
                result.courses.add(c);
                assigned.add(c.name);
                if (c.day >= 6) result.showWeekend = true;
            }
        }

        result.student = root.optJSONObject("student") != null
                ? Student.fromJson(root.optJSONObject("student")) : result.student;
        if (result.semester.totalWeeks < 1) result.semester.totalWeeks = 20;
        Collections.sort(result.courses, (a, b) -> {
            if (a.day != b.day) return a.day - b.day;
            if (a.start != b.start) return a.start - b.start;
            return a.name.compareTo(b.name);
        });
        return result;
    }

    private static Course parseOne(JSONObject o, ParseResult result, Set<String> assigned) {
        Course c = new Course();
        c.name = cleanName(o.optString("name", o.optString("kcmc", "")));
        if (c.name.isEmpty()) return null;
        c.teacher = o.optString("teacher", o.optString("xm", o.optString("jsxm", ""))).trim();
        c.location = normalizeLocation(o.optString("location", o.optString("cdmc", "")));
        c.note = o.optString("note", o.optString("xkbz", "")).trim();
        c.day = o.optInt("day", o.optInt("xqj", 1));
        if (c.day < 1 || c.day > 7) c.day = 1;

        if (o.has("start")) {
            c.start = o.optInt("start", 1);
            c.end = o.optInt("end", c.start);
        } else {
            int[] sec = parseSection(o.optString("jcs", o.optString("jc", o.optString("sksj", ""))));
            c.start = sec[0];
            c.end = sec[1];
        }
        if (c.start < 1) c.start = 1;
        if (c.start > SectionTimes.COUNT) c.start = SectionTimes.COUNT;
        if (c.end < c.start) c.end = c.start;
        if (c.end > SectionTimes.COUNT) c.end = SectionTimes.COUNT;

        JSONArray weeksArr = o.optJSONArray("weeks");
        if (weeksArr != null) {
            for (int i = 0; i < weeksArr.length(); i++) {
                int w = weeksArr.optInt(i, 0);
                if (w >= 1 && w <= 30 && !c.weeks.contains(w)) c.weeks.add(w);
            }
        }
        if (c.weeks.isEmpty()) {
            String weekText = o.optString("weeksText", o.optString("zcd", o.optString("qsjsz", "")));
            c.weeks.addAll(parseWeeks(weekText, result.semester.totalWeeks));
        }
        if (c.weeks.isEmpty()) {
            for (int i = 1; i <= result.semester.totalWeeks; i++) c.weeks.add(i);
        }
        Collections.sort(c.weeks);

        if (o.has("color")) {
            c.color = Math.abs(o.optInt("color", 0)) % Ui.COURSE_BG.length;
        } else {
            c.color = colorFor(c.name, assigned);
        }
        return c;
    }

    public static String normalizeLocation(String location) {
        if (location == null) return "";
        String s = location.replace('\u00a0', ' ').trim().replaceAll("\\s+", " ");
        if (s.startsWith("东肖校区") && s.length() > 4 && s.charAt(4) != ' ') {
            s = "东肖校区 " + s.substring(4).trim();
        }
        return s;
    }

    private static int colorFor(String name, Set<String> assigned) {
        int hash = Math.abs(name.hashCode());
        return hash % Ui.COURSE_BG.length;
    }

    /** Parses strings such as "1-16周", "5-17周(单)", "2-4周(双),5-18周". */
    public static List<Integer> parseWeeks(String text, int totalWeeks) {
        List<Integer> out = new ArrayList<>();
        if (text == null) return out;
        text = text.replace('（', '(').replace('）', ')')
                .replace('，', ',').replace('、', ',').replace('；', ',');
        for (String part : text.split("[,;]")) {
            if (part.trim().isEmpty()) continue;
            boolean odd = part.contains("单");
            boolean even = part.contains("双");
            String before = part;
            int w = before.indexOf('周');
            if (w >= 0) before = before.substring(0, w);
            Matcher range = Pattern.compile("(\\d+)\\s*[-~—至]\\s*(\\d+)").matcher(before);
            String rest = before;
            while (range.find()) {
                int a = safeInt(range.group(1));
                int b = safeInt(range.group(2));
                for (int i = Math.min(a, b); i <= Math.max(a, b); i++) {
                    if (odd && !even && i % 2 == 0) continue;
                    if (even && !odd && i % 2 == 1) continue;
                    if (i >= 1 && i <= 30 && !out.contains(i)) out.add(i);
                }
                rest = rest.replace(range.group(), " ");
            }
            Matcher single = Pattern.compile("\\d+").matcher(rest);
            while (single.find()) {
                int i = safeInt(single.group());
                if (odd && !even && i % 2 == 0) continue;
                if (even && !odd && i % 2 == 1) continue;
                if (i >= 1 && i <= 30 && !out.contains(i)) out.add(i);
            }
        }
        if (out.isEmpty() && totalWeeks > 0) {
            for (int i = 1; i <= totalWeeks; i++) out.add(i);
        }
        Collections.sort(out);
        return out;
    }

    public static int[] parseSection(String text) {
        if (text == null) return new int[]{1, 2};
        Matcher m = Pattern.compile("(\\d+)\\s*[-~—]\\s*(\\d+)\\s*节").matcher(text);
        if (m.find()) {
            return new int[]{safeInt(m.group(1)), safeInt(m.group(2))};
        }
        List<Integer> nums = new ArrayList<>();
        Matcher n = Pattern.compile("\\d+").matcher(text);
        while (n.find()) nums.add(safeInt(n.group()));
        if (nums.size() >= 2) return new int[]{nums.get(0), nums.get(1)};
        if (nums.size() == 1) return new int[]{nums.get(0), nums.get(0)};
        return new int[]{1, 2};
    }

    public static String cleanName(String name) {
        if (name == null) return "";
        return name.replaceAll("^【[^】]*】", "").trim();
    }

    public static String noteFromName(String name) {
        if (name == null) return "";
        Matcher m = Pattern.compile("^【([^】]*)】").matcher(name);
        return m.find() ? m.group(1) : "";
    }

    private static int safeInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (Exception e) {
            return 0;
        }
    }

    private static String cleanJson(String raw) {
        if (raw == null) return "{}";
        raw = raw.trim();
        if (raw.startsWith("\uFEFF")) raw = raw.substring(1);
        int a = raw.indexOf('{');
        int b = raw.lastIndexOf('}');
        if (a >= 0 && b > a) return raw.substring(a, b + 1);
        return raw;
    }
}
