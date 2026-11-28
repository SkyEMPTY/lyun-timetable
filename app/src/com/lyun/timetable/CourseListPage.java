package com.lyun.timetable;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public class CourseListPage extends FrameLayout {

    private final MainActivity host;
    private final Store store;
    private final LinearLayout list;
    private final TextView subtitle;
    private final ScrollView scroll;
    private final LinearLayout empty;

    public CourseListPage(MainActivity host) {
        super(host);
        this.host = host;
        this.store = host.store;
        setBackgroundColor(Ui.BG);

        LinearLayout root = new LinearLayout(host);
        root.setOrientation(LinearLayout.VERTICAL);
        addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout header = new LinearLayout(host);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Ui.dp(host, 20), Ui.dp(host, 16), Ui.dp(host, 20), Ui.dp(host, 12));
        header.setBackground(Ui.gradient(0xFFEFF4FF, 0xFFF7F9FE, 0));
        root.addView(header);

        LinearLayout titleCol = new LinearLayout(host);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        header.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView title = Ui.title(host, "课程", 24);
        titleCol.addView(title);
        subtitle = Ui.text(host, "", 10.8f, Ui.MUTED, false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(host, 5);
        titleCol.addView(subtitle, slp);

        View add = new IconView(host, IconView.Kind.PLUS, Ui.PRIMARY);
        add.setBackground(Ui.ripple(Ui.PRIMARY_SOFT, 99, 0x30356DF3));
        add.setPadding(Ui.dp(host, 9), Ui.dp(host, 9), Ui.dp(host, 9), Ui.dp(host, 9));
        add.setClickable(true);
        add.setOnClickListener(v -> host.openAddCourse());
        header.addView(add, new LinearLayout.LayoutParams(Ui.dp(host, 40), Ui.dp(host, 40)));

        FrameLayout body = new FrameLayout(host);
        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        scroll = new ScrollView(host);
        scroll.setClipToPadding(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setPadding(Ui.dp(host, 14), Ui.dp(host, 4), Ui.dp(host, 14), Ui.dp(host, 22));
        body.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        list = new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        empty = buildEmpty();
        body.addView(empty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        refresh();
    }

    private LinearLayout buildEmpty() {
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(Ui.dp(host, 32), 0, Ui.dp(host, 32), Ui.dp(host, 50));

        HeroArtView art = new HeroArtView(host);
        box.addView(art, new LinearLayout.LayoutParams(Ui.dp(host, 190), Ui.dp(host, 138)));
        TextView title = Ui.title(host, "还没有课程", 20);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(host, 4);
        box.addView(title, tlp);
        TextView desc = Ui.text(host, "从教务系统导入，或手动添加一门课", 12, Ui.MUTED, false);
        desc.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = Ui.dp(host, 8);
        box.addView(desc, dlp);
        return box;
    }

    public void refresh() {
        Map<String, List<Course>> groups = store.grouped();
        int count = store.courses.size();
        subtitle.setText(count == 0 ? "暂无课程" : groups.size() + " 门课程 · " + count + " 个上课时段");
        list.removeAllViews();
        boolean has = !groups.isEmpty();
        scroll.setVisibility(has ? View.VISIBLE : View.GONE);
        empty.setVisibility(has ? View.GONE : View.VISIBLE);
        if (!has) return;

        int index = 0;
        for (Map.Entry<String, List<Course>> entry : groups.entrySet()) {
            list.addView(buildCard(entry.getKey(), entry.getValue()));
            if (index == groups.size() - 1) {
                View tail = new View(host);
                tail.setLayoutParams(new LinearLayout.LayoutParams(1, Ui.dp(host, 8)));
                list.addView(tail);
            }
            index++;
        }
    }

    private View buildCard(String name, List<Course> group) {
        Course first = group.get(0);
        LinearLayout outer = new LinearLayout(host);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackground(Ui.ripple(Ui.SURFACE, Ui.dp(host, 18), 0x12356DF3));
        outer.setPadding(Ui.dp(host, 14), Ui.dp(host, 14), Ui.dp(host, 13), Ui.dp(host, 13));
        outer.setElevation(Ui.dp(host, 0.8f));
        outer.setClickable(true);
        outer.setOnClickListener(v -> CourseGroupSheet.show(host, name, group, host::refreshAll));
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.bottomMargin = Ui.dp(host, 10);
        outer.setLayoutParams(olp);

        LinearLayout top = new LinearLayout(host);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        outer.addView(top);

        TextView initial = Ui.text(host, name.substring(0, 1), 18,
                Ui.COURSE_TEXT[first.color % Ui.COURSE_TEXT.length], true);
        initial.setGravity(Gravity.CENTER);
        initial.setBackground(Ui.round(Ui.COURSE_BG[first.color % Ui.COURSE_BG.length], Ui.dp(host, 13)));
        top.addView(initial, new LinearLayout.LayoutParams(Ui.dp(host, 44), Ui.dp(host, 44)));

        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = Ui.dp(host, 12);
        top.addView(col, clp);
        TextView courseName = Ui.text(host, name, 15.5f, Ui.TEXT, true);
        courseName.setMaxLines(2);
        courseName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(courseName);
        TextView meta = Ui.text(host, first.teacherOr("教师待定") + "  ·  "
                + shortRoom(first.location), 11.2f, Ui.MUTED, false);
        meta.setMaxLines(1);
        meta.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = Ui.dp(host, 4);
        col.addView(meta, mlp);

        TextView count = Ui.text(host, group.size() + " 段", 10.5f, Ui.PRIMARY, true);
        count.setGravity(Gravity.CENTER);
        count.setBackground(Ui.round(Ui.PRIMARY_SOFT, 99));
        count.setPadding(Ui.dp(host, 8), Ui.dp(host, 4), Ui.dp(host, 8), Ui.dp(host, 4));
        top.addView(count);

        LinearLayout times = new LinearLayout(host);
        times.setOrientation(LinearLayout.HORIZONTAL);
        times.setGravity(Gravity.CENTER_VERTICAL);
        times.setPadding(0, Ui.dp(host, 11), 0, 0);
        outer.addView(times);
        View dot = new View(host);
        dot.setBackground(Ui.round(Ui.COURSE_ACCENT[first.color % Ui.COURSE_ACCENT.length], 99));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Ui.dp(host, 5), Ui.dp(host, 5));
        dlp.rightMargin = Ui.dp(host, 7);
        times.addView(dot, dlp);
        Set<String> uniqueTimes = new LinkedHashSet<>();
        for (Course c : group) uniqueTimes.add(c.timeText());
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (String t : uniqueTimes) {
            if (shown == 2) break;
            if (shown > 0) sb.append("  ·  ");
            sb.append(t);
            shown++;
        }
        if (uniqueTimes.size() > shown) sb.append("  等 ").append(uniqueTimes.size()).append(" 个时间");
        TextView when = Ui.text(host, sb.toString(), 11.0f, Ui.TEXT_SOFT, false);
        when.setMaxLines(1);
        when.setEllipsize(android.text.TextUtils.TruncateAt.END);
        times.addView(when, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView weeks = Ui.text(host, weeksSummary(group), 10.2f, Ui.FAINT, false);
        times.addView(weeks);
        return outer;
    }

    private String weeksSummary(List<Course> group) {
        TreeSet<Integer> union = new TreeSet<>();
        for (Course c : group) union.addAll(c.weeks);
        Course temp = new Course();
        temp.weeks = new ArrayList<>(union);
        return temp.weeksText();
    }

    private String shortRoom(String s) {
        if (s == null) return "地点待定";
        String out = s.replace("东肖校区", "").trim();
        return out.isEmpty() ? "地点待定" : out;
    }
}
