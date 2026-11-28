package com.lyun.timetable;

import org.json.JSONObject;

public class Student {
    public String name = "";
    public String id = "";
    public String major = "";
    public String className = "";
    public String college = "龙岩学院";

    public Student() {
    }

    public boolean hasName() {
        return name != null && !name.trim().isEmpty();
    }

    public String initial() {
        if (name == null || name.isEmpty()) return "龙";
        return name.substring(0, 1);
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("name", name);
            o.put("id", id);
            o.put("major", major);
            o.put("className", className);
            o.put("college", college);
        } catch (Exception ignored) {
        }
        return o;
    }

    public static Student fromJson(JSONObject o) {
        Student s = new Student();
        if (o == null) return s;
        s.name = o.optString("name", "");
        s.id = o.optString("id", "");
        s.major = o.optString("major", "");
        s.className = o.optString("className", "");
        s.college = o.optString("college", "龙岩学院");
        return s;
    }
}
