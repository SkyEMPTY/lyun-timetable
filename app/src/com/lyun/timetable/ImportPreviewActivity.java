package com.lyun.timetable;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ImportPreviewActivity extends Activity {

    private CourseParser.ParseResult result;
    private Store store;
    private TextView dateValue;
    private TextView weeksValue;
    private TextView countLabel;
    private int totalWeeks = 20;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = Store.get(this);
        result = ImportSession.result;
        if (result == null || result.courses.isEmpty()) {
            finish();
            return;
        }
        if (result.semester.startDate == null || result.semester.startDate.isEmpty()) {
            result.semester.startDate = Semester.defaultStartFor(result.semester.name);
        }
        totalWeeks = Math.max(1, result.semester.totalWeeks);
        Ui.setStatusBar(this, Ui.BG, true);
        Ui.setNavigationBar(this, Ui.SURFACE, true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        bar.setBackgroundColor(Ui.BG);
        root.addView(bar);
        View back = new IconView(this, IconView.Kind.BACK, Ui.TEXT);
        back.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
        back.setBackground(Ui.ripple(0x00000000, 99, 0x14000000));
        back.setClickable(true);
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        LinearLayout tc = new LinearLayout(this);
        tc.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 6);
        bar.addView(tc, tlp);
        tc.addView(Ui.text(this, "识别结果", 18, Ui.TEXT, true));
        tc.addView(Ui.text(this, "确认学期信息后导入", 9.8f, Ui.MUTED, false));

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 110));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // success card
        LinearLayout success = new LinearLayout(this);
        success.setOrientation(LinearLayout.HORIZONTAL);
        success.setGravity(Gravity.CENTER_VERTICAL);
        success.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 18)));
        success.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        success.setElevation(Ui.dp(this, 1));
        content.addView(success);
        TextView check = Ui.text(this, "✓", 20, 0xFFFFFFFF, true);
        check.setGravity(Gravity.CENTER);
        check.setBackground(Ui.round(Ui.GREEN, 99));
        success.addView(check, new LinearLayout.LayoutParams(Ui.dp(this, 42), Ui.dp(this, 42)));
        LinearLayout sc = new LinearLayout(this);
        sc.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams sclp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        sclp.leftMargin = Ui.dp(this, 12);
        success.addView(sc, sclp);
        sc.addView(Ui.text(this, "课表识别成功", 16, Ui.TEXT, true));
        int groups = groupCount();
        countLabel = Ui.text(this, groups + " 门课程 · " + result.courses.size() + " 个上课时段", 11.5f,
                Ui.MUTED, false);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 4);
        sc.addView(countLabel, clp);

        TextView settingsTitle = Ui.text(this, "学期设置", 11.5f, Ui.MUTED, true);
        settingsTitle.setLetterSpacing(0.07f);
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.topMargin = Ui.dp(this, 20);
        stlp.bottomMargin = Ui.dp(this, 8);
        content.addView(settingsTitle, stlp);

        LinearLayout settings = new LinearLayout(this);
        settings.setOrientation(LinearLayout.VERTICAL);
        settings.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 18)));
        content.addView(settings);

        settings.addView(infoRow("学期", result.semester.name, null));
        divider(settings);
        dateValue = Ui.text(this, formatDate(result.semester.startDate), 12.5f, Ui.PRIMARY, true);
        settings.addView(infoRow("开学第一周", "点击选择该周周一", dateValue, v -> pickDate()));
        divider(settings);
        weeksValue = Ui.text(this, totalWeeks + " 周", 12.5f, Ui.PRIMARY, true);
        settings.addView(infoRow("学期总周数", "决定课表周次范围", weeksValue, v -> pickWeeks()));

        TextView previewTitle = Ui.text(this, "课程预览", 11.5f, Ui.MUTED, true);
        previewTitle.setLetterSpacing(0.07f);
        LinearLayout.LayoutParams ptlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ptlp.topMargin = Ui.dp(this, 20);
        ptlp.bottomMargin = Ui.dp(this, 8);
        content.addView(previewTitle, ptlp);

        LinearLayout previewCard = new LinearLayout(this);
        previewCard.setOrientation(LinearLayout.VERTICAL);
        previewCard.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 18)));
        content.addView(previewCard);
        Map<String, List<Course>> groupsMap = groups();
        int index = 0;
        for (Map.Entry<String, List<Course>> e : groupsMap.entrySet()) {
            previewCard.addView(previewRow(e.getKey(), e.getValue()));
            if (++index != groupsMap.size()) divider(previewCard);
        }

        TextView note = Ui.text(this, store.hasCourses()
                ? "导入后将覆盖本机现有的 " + store.courses.size() + " 个时段，可在“课程”中继续编辑。"
                : "导入后课表只保存在本机，可随时重新识别或手动编辑。", 10.2f, Ui.FAINT, false);
        note.setLineSpacing(Ui.dp(this, 3), 1f);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = Ui.dp(this, 16);
        content.addView(note, nlp);

        // fixed bottom action
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setBackgroundColor(Ui.SURFACE);
        bottom.setElevation(Ui.dp(this, 12));
        bottom.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        root.addView(bottom, blp);

        TextView importBtn = Ui.text(this, "导入 " + result.courses.size() + " 个时段", 15, 0xFFFFFFFF, true);
        importBtn.setGravity(Gravity.CENTER);
        importBtn.setBackground(Ui.ripple(Ui.PRIMARY, Ui.dp(this, 16), 0x40FFFFFF));
        importBtn.setOnClickListener(v -> confirmImport());
        bottom.addView(importBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52)));

        setContentView(root);
    }

    private View infoRow(String title, String subtitle, TextView value) {
        return infoRow(title, subtitle, value, null);
    }

    private View infoRow(String title, String subtitle, TextView value, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 15), Ui.dp(this, 12), Ui.dp(this, 15), Ui.dp(this, 12));
        if (click != null) {
            row.setBackground(Ui.ripple(0x00000000, 0, 0x12356DF3));
            row.setClickable(true);
            row.setOnClickListener(click);
        }
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(Ui.text(this, title, 13.3f, Ui.TEXT, true));
        TextView sub = Ui.text(this, subtitle, 10.2f, Ui.MUTED, false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 3);
        col.addView(sub, slp);
        if (value != null) row.addView(value);
        if (click != null) {
            IconView chevron = new IconView(this, IconView.Kind.CHEVRON, Ui.FAINT);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    Ui.dp(this, 15), Ui.dp(this, 15));
            ilp.leftMargin = Ui.dp(this, 6);
            row.addView(chevron, ilp);
        }
        return row;
    }

    private View previewRow(String name, List<Course> list) {
        Course first = list.get(0);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 15), Ui.dp(this, 11), Ui.dp(this, 15), Ui.dp(this, 11));
        View dot = new View(this);
        dot.setBackground(Ui.round(Ui.COURSE_ACCENT[first.color % Ui.COURSE_ACCENT.length], 99));
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Ui.dp(this, 7), Ui.dp(this, 7));
        dlp.rightMargin = Ui.dp(this, 10);
        row.addView(dot, dlp);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView n = Ui.text(this, name, 12.8f, Ui.TEXT, true);
        n.setMaxLines(1);
        n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(n);
        java.util.Set<String> unique = new java.util.LinkedHashSet<>();
        for (Course c : list) unique.add(c.timeText());
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (String t : unique) {
            if (shown == 2) break;
            if (shown > 0) sb.append("  ·  ");
            sb.append(t);
            shown++;
        }
        if (unique.size() > shown) sb.append(" 等 ").append(unique.size()).append(" 个时间");
        TextView detail = Ui.text(this, sb + "  ·  " + first.locationOr("地点待定"), 9.8f, Ui.MUTED, false);
        detail.setMaxLines(1);
        detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams dlp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp2.topMargin = Ui.dp(this, 3);
        col.addView(detail, dlp2);
        return row;
    }

    private void divider(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(0xFFEDF1F7);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 0.7f));
        lp.leftMargin = Ui.dp(this, 15);
        parent.addView(line, lp);
    }

    private int groupCount() {
        return groups().size();
    }

    private Map<String, List<Course>> groups() {
        Map<String, List<Course>> map = new LinkedHashMap<>();
        for (Course c : result.courses) {
            List<Course> l = map.get(c.name);
            if (l == null) {
                l = new java.util.ArrayList<>();
                map.put(c.name, l);
            }
            l.add(c);
        }
        return map;
    }

    private void pickDate() {
        LocalDate current;
        try {
            current = LocalDate.parse(result.semester.startDate);
        } catch (Exception e) {
            current = LocalDate.now();
        }
        DatePickerDialog d = new DatePickerDialog(this, R.style.AppDatePicker, (view, year, month, day) -> {
            LocalDate picked = LocalDate.of(year, month + 1, day);
            LocalDate monday = picked.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            result.semester.startDate = monday.toString();
            dateValue.setText(formatDate(result.semester.startDate));
            if (!monday.equals(picked)) Ui.toast(this, "已自动调整为该周周一");
        }, current.getYear(), current.getMonthValue() - 1, current.getDayOfMonth());
        d.setTitle("选择开学第一周的周一");
        d.show();
    }

    private void pickWeeks() {
        final int[] values = {16, 18, 20, 22};
        String[] labels = {"16 周", "18 周", "20 周", "22 周"};
        int checked = 2;
        for (int i = 0; i < values.length; i++) if (values[i] == totalWeeks) checked = i;
        new AlertDialog.Builder(this)
                .setTitle("学期总周数")
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    totalWeeks = values[which];
                    weeksValue.setText(totalWeeks + " 周");
                    dialog.dismiss();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void confirmImport() {
        String msg = store.hasCourses()
                ? "将覆盖当前课表，并导入 " + result.courses.size() + " 个上课时段。"
                : "将导入 " + result.courses.size() + " 个上课时段。";
        new AlertDialog.Builder(this)
                .setTitle("确认导入")
                .setMessage(msg)
                .setNegativeButton("再看看", null)
                .setPositiveButton("导入", (d, w) -> doImport())
                .show();
    }

    private void doImport() {
        result.semester.totalWeeks = totalWeeks;
        if (result.semester.name == null || result.semester.name.trim().isEmpty()) {
            result.semester.name = store.semester.name;
        }
        store.replace(result);
        ImportSession.result = null;
        Ui.toast(this, "课表已导入");
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
        finish();
    }

    private String formatDate(String value) {
        try {
            return LocalDate.parse(value).format(DateTimeFormatter.ofPattern("yyyy年M月d日"));
        } catch (Exception e) {
            return value;
        }
    }
}
