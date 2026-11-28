package com.lyun.timetable;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Store {
    private static Store instance;

    private final Context context;
    private final SharedPreferences sp;
    public final List<Course> courses = new ArrayList<>();
    public final List<Memo> memos = new ArrayList<>();
    public Semester semester = new Semester();
    public Student student = new Student();
    public boolean showWeekend = false;
    public boolean remindersEnabled = true;
    public int reminderMinutesBefore = 10;
    /** 0 = dismiss at class start; 10/30/60 = seconds after the popup opens. */
    public int popupDismissSeconds = 30;
    /** 0 = priority, 1 = created newest, 2 = reminder time. */
    public int memoSortMode = 0;
    public boolean autoRefreshEnabled = false;
    public int autoRefreshHour = 7;
    public int autoRefreshMinute = 0;
    public String autoRefreshLastDate = "";
    public String autoRefreshAttemptDate = "";

    private Store(Context context) {
        this.context = context.getApplicationContext();
        SectionTimes.load(this.context);
        sp = this.context.getSharedPreferences("lyun_timetable", Context.MODE_PRIVATE);
        load();
    }

    public static synchronized Store get(Context context) {
        if (instance == null) instance = new Store(context);
        return instance;
    }

    private void load() {
        boolean initialized = sp.getBoolean("initialized", false);
        if (!initialized) {
            courses.clear();
            student = new Student();
            semester = new Semester("尚未导入课表", Semester.defaultStartFor(""), 20);
            sp.edit().putBoolean("initialized", true).apply();
            saveAll();
            return;
        }
        String coursesJson = sp.getString("courses", "[]");
        try {
            JSONArray arr = new JSONArray(coursesJson);
            courses.clear();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) courses.add(Course.fromJson(o));
            }
        } catch (Exception ignored) {
        }
        try {
            JSONArray memoArray = new JSONArray(sp.getString("memos", "[]"));
            memos.clear();
            for (int i = 0; i < memoArray.length(); i++) {
                JSONObject o = memoArray.optJSONObject(i);
                if (o != null) memos.add(Memo.fromJson(o));
            }
        } catch (Exception ignored) {
        }
        try {
            semester = Semester.fromJson(new JSONObject(sp.getString("semester", "{}")));
            student = Student.fromJson(new JSONObject(sp.getString("student", "{}")));
        } catch (Exception ignored) {
            semester = new Semester();
            student = new Student();
        }
        showWeekend = sp.getBoolean("showWeekend", false);
        remindersEnabled = sp.getBoolean("remindersEnabled", true);
        reminderMinutesBefore = sp.getInt("reminderMinutesBefore", 10);
        if (reminderMinutesBefore < 1) reminderMinutesBefore = 1;
        if (reminderMinutesBefore > 60) reminderMinutesBefore = 60;
        popupDismissSeconds = sp.getInt("popupDismissSeconds", 30);
        if (popupDismissSeconds != 0 && popupDismissSeconds != 10
                && popupDismissSeconds != 30 && popupDismissSeconds != 60) {
            popupDismissSeconds = 30;
        }
        memoSortMode = Math.max(0, Math.min(2, sp.getInt("memoSortMode", 0)));
        autoRefreshEnabled = sp.getBoolean("autoRefreshEnabled", false);
        autoRefreshHour = Math.max(0, Math.min(23, sp.getInt("autoRefreshHour", 7)));
        autoRefreshMinute = Math.max(0, Math.min(59, sp.getInt("autoRefreshMinute", 0)));
        autoRefreshLastDate = sp.getString("autoRefreshLastDate", "");
        autoRefreshAttemptDate = sp.getString("autoRefreshAttemptDate", "");
        sort();
        sortMemos();
    }

    public void sort() {
        Collections.sort(courses, new Comparator<Course>() {
            @Override
            public int compare(Course a, Course b) {
                if (a.day != b.day) return a.day - b.day;
                if (a.start != b.start) return a.start - b.start;
                return a.name.compareTo(b.name);
            }
        });
    }

    public void saveAll() {
        JSONArray arr = new JSONArray();
        for (Course c : courses) arr.put(c.toJson());
        JSONArray memoArr = new JSONArray();
        for (Memo m : memos) memoArr.put(m.toJson());
        sp.edit()
                .putString("courses", arr.toString())
                .putString("memos", memoArr.toString())
                .putString("semester", semester.toJson().toString())
                .putString("student", student.toJson().toString())
                .putBoolean("showWeekend", showWeekend)
                .putBoolean("remindersEnabled", remindersEnabled)
                .putInt("reminderMinutesBefore", reminderMinutesBefore)
                .putInt("popupDismissSeconds", popupDismissSeconds)
                .putInt("memoSortMode", memoSortMode)
                .putBoolean("autoRefreshEnabled", autoRefreshEnabled)
                .putInt("autoRefreshHour", autoRefreshHour)
                .putInt("autoRefreshMinute", autoRefreshMinute)
                .putString("autoRefreshLastDate", autoRefreshLastDate)
                .putString("autoRefreshAttemptDate", autoRefreshAttemptDate)
                .putBoolean("initialized", true)
                .apply();
    }

    /** Portable backup / hand-off payload for the iPhone Safari companion. */
    public JSONObject exportJson() {
        JSONObject root = new JSONObject();
        try {
            root.put("app", "龙院课表");
            root.put("version", 3);
            root.put("exportedAt", System.currentTimeMillis());
            root.put("student", student.toJson());
            root.put("semester", semester.toJson());
            JSONArray cs = new JSONArray();
            for (Course c : courses) cs.put(c.toJson());
            root.put("courses", cs);
            JSONArray ms = new JSONArray();
            for (Memo m : memos) ms.put(m.toJson());
            root.put("memos", ms);
            JSONObject settings = new JSONObject();
            settings.put("showWeekend", showWeekend);
            settings.put("reminderMinutes", reminderMinutesBefore);
            settings.put("popupDismissSeconds", popupDismissSeconds);
            JSONArray starts = new JSONArray();
            JSONArray ends = new JSONArray();
            for (String s : SectionTimes.currentStarts()) starts.put(s);
            for (String s : SectionTimes.currentEnds()) ends.put(s);
            settings.put("sectionStarts", starts);
            settings.put("sectionEnds", ends);
            root.put("settings", settings);
        } catch (Exception ignored) {
        }
        return root;
    }

    public int nextColor(String name) {
        for (Course c : courses) {
            if (c.name.equals(name)) return c.color;
        }
        int max = -1;
        for (Course c : courses) max = Math.max(max, c.color);
        return (max + 1) % Ui.COURSE_BG.length;
    }

    public void addOrUpdate(Course course) {
        if (course.id == null || course.id.isEmpty()) course.id = java.util.UUID.randomUUID().toString();
        for (int i = 0; i < courses.size(); i++) {
            if (courses.get(i).id.equals(course.id)) {
                courses.set(i, course);
                sort();
                saveAll();
                return;
            }
        }
        courses.add(course);
        sort();
        saveAll();
    }

    public Course find(String id) {
        if (id == null) return null;
        for (Course c : courses) if (id.equals(c.id)) return c;
        return null;
    }

    public void delete(String id) {
        for (int i = courses.size() - 1; i >= 0; i--) {
            if (courses.get(i).id.equals(id)) courses.remove(i);
        }
        saveAll();
    }

    public void deleteName(String name) {
        for (int i = courses.size() - 1; i >= 0; i--) {
            if (courses.get(i).name.equals(name)) courses.remove(i);
        }
        saveAll();
    }

    public void clear() {
        courses.clear();
        saveAll();
    }

    public void replace(CourseParser.ParseResult result) {
        Map<String, Integer> oldColors = new java.util.HashMap<>();
        for (Course c : courses) {
            if (!oldColors.containsKey(c.name)) oldColors.put(c.name, c.color);
        }
        for (Course c : result.courses) {
            Integer old = oldColors.get(c.name);
            if (old != null) c.color = old;
        }
        courses.clear();
        courses.addAll(result.courses);
        semester = result.semester;
        if (result.showWeekend) showWeekend = true;
        if (result.student.hasName()) {
            student = result.student;
        } else {
            student.name = this.student.name;
            student.id = this.student.id;
        }
        sort();
        saveAll();
    }

    public boolean hasCourses() {
        return !courses.isEmpty();
    }

    public boolean hasMemos() {
        return !memos.isEmpty();
    }

    public void addOrUpdateMemo(Memo memo) {
        if (memo.id == null || memo.id.isEmpty()) memo.id = java.util.UUID.randomUUID().toString();
        if (memo.createdAt <= 0L) memo.createdAt = System.currentTimeMillis();
        memo.priority = Math.max(0, Math.min(3, memo.priority));
        for (int i = 0; i < memos.size(); i++) {
            if (memos.get(i).id.equals(memo.id)) {
                memos.set(i, memo);
                sortMemos();
                saveAll();
                return;
            }
        }
        memos.add(memo);
        sortMemos();
        saveAll();
    }

    public Memo findMemo(String id) {
        if (id == null) return null;
        for (Memo m : memos) if (id.equals(m.id)) return m;
        return null;
    }

    public void deleteMemo(String id) {
        for (int i = memos.size() - 1; i >= 0; i--) {
            if (memos.get(i).id.equals(id)) memos.remove(i);
        }
        saveAll();
    }

    public void setMemoSortMode(int mode) {
        memoSortMode = Math.max(0, Math.min(2, mode));
        sortMemos();
        saveAll();
    }

    public void sortMemos() {
        Collections.sort(memos, new Comparator<Memo>() {
            @Override
            public int compare(Memo a, Memo b) {
                if (a.done != b.done) return a.done ? 1 : -1;
                if (memoSortMode == 1) {
                    int c = Long.compare(b.createdAt, a.createdAt);
                    if (c != 0) return c;
                } else if (memoSortMode == 2) {
                    if (a.remindAt == 0L && b.remindAt != 0L) return 1;
                    if (b.remindAt == 0L && a.remindAt != 0L) return -1;
                    int c = Long.compare(a.remindAt, b.remindAt);
                    if (c != 0) return c;
                } else {
                    int c = Integer.compare(b.priority, a.priority);
                    if (c != 0) return c;
                    c = Long.compare(b.createdAt, a.createdAt);
                    if (c != 0) return c;
                }
                return Long.compare(a.remindAt, b.remindAt);
            }
        });
    }

    /** Grouped by course name, preserving the timetable order. */
    public Map<String, List<Course>> grouped() {
        Map<String, List<Course>> map = new LinkedHashMap<>();
        for (Course c : courses) {
            List<Course> list = map.get(c.name);
            if (list == null) {
                list = new ArrayList<>();
                map.put(c.name, list);
            }
            list.add(c);
        }
        return map;
    }

    public List<Course> activeAt(int week, int day, int section) {
        List<Course> out = new ArrayList<>();
        for (Course c : courses) {
            if (c.day == day && section >= c.start && section <= c.end && c.activeInWeek(week)) {
                out.add(c);
            }
        }
        return out;
    }

    public int blockCount() {
        return courses.size();
    }
}
