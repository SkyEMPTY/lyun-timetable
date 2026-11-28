package com.lyun.timetable;

import org.json.JSONObject;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

/** A free-form memo with one absolute notification time. */
public class Memo {
    public String id = UUID.randomUUID().toString();
    public String title = "";
    public String note = "";
    public long remindAt = 0L;
    public long createdAt = 0L;
    /** 0 低, 1 中, 2 高, 3 紧急. */
    public int priority = 1;
    public boolean done = false;
    public int color = 0;

    public Memo() {
    }

    public boolean hasReminder() {
        return remindAt > 0;
    }

    public LocalDateTime dateTime() {
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(remindAt), ZoneId.systemDefault());
    }

    public String dateText() {
        if (!hasReminder()) return "未设置";
        try {
            return dateTime().format(DateTimeFormatter.ofPattern("M月d日 EEE", Locale.CHINA));
        } catch (Exception e) {
            return "未设置";
        }
    }

    public String timeText() {
        if (!hasReminder()) return "--:--";
        try {
            return dateTime().format(DateTimeFormatter.ofPattern("HH:mm"));
        } catch (Exception e) {
            return "--:--";
        }
    }

    public String dateTimeText() {
        if (!hasReminder()) return "无提醒时间";
        try {
            return dateTime().format(DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm"));
        } catch (Exception e) {
            return "无提醒时间";
        }
    }

    public boolean isUpcoming() {
        return !done && remindAt > System.currentTimeMillis();
    }

    public String priorityLabel() {
        switch (priority) {
            case 3: return "紧急";
            case 2: return "高";
            case 0: return "低";
            default: return "中";
        }
    }

    public String createdText() {
        if (createdAt <= 0L) return "旧备忘";
        try {
            return LocalDateTime.ofInstant(Instant.ofEpochMilli(createdAt), ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("M月d日 HH:mm", Locale.CHINA));
        } catch (Exception e) {
            return "旧备忘";
        }
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("title", title);
            o.put("note", note);
            o.put("remindAt", remindAt);
            o.put("createdAt", createdAt);
            o.put("priority", priority);
            o.put("done", done);
            o.put("color", color);
        } catch (Exception ignored) {
        }
        return o;
    }

    public static Memo fromJson(JSONObject o) {
        Memo m = new Memo();
        m.id = o.optString("id", UUID.randomUUID().toString());
        m.title = o.optString("title", "");
        m.note = o.optString("note", "");
        m.remindAt = o.optLong("remindAt", 0L);
        m.createdAt = o.optLong("createdAt", 0L);
        m.priority = Math.max(0, Math.min(3, o.optInt("priority", 1)));
        m.done = o.optBoolean("done", false);
        m.color = o.optInt("color", 0);
        return m;
    }
}
