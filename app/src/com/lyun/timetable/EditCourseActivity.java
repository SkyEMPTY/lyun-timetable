package com.lyun.timetable;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class EditCourseActivity extends Activity {

    private static final String EXTRA_ID = "course_id";

    private Store store;
    private Course editing;
    private EditText nameInput;
    private EditText teacherInput;
    private EditText locationInput;
    private EditText weeksInput;
    private EditText noteInput;
    private Spinner daySpinner;
    private Spinner startSpinner;
    private Spinner endSpinner;
    private int color = 0;
    private final List<View> swatches = new ArrayList<>();

    public static void start(Activity activity, String courseId) {
        Intent i = new Intent(activity, EditCourseActivity.class);
        if (courseId != null) i.putExtra(EXTRA_ID, courseId);
        activity.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = Store.get(this);
        String id = getIntent().getStringExtra(EXTRA_ID);
        if (id != null) editing = store.find(id);
        Ui.setStatusBar(this, Ui.BG, true);
        Ui.setNavigationBar(this, Ui.SURFACE, true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        bar.setBackgroundColor(Ui.BG);
        root.addView(bar);

        View back = new IconView(this, IconView.Kind.BACK, Ui.TEXT);
        back.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
        back.setBackground(Ui.ripple(0x00000000, 99, 0x14000000));
        back.setClickable(true);
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));

        TextView title = Ui.title(this, editing == null ? "添加课程" : "编辑课程", 19);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 6);
        bar.addView(title, tlp);

        TextView saveTop = Ui.text(this, "保存", 14, Ui.PRIMARY, true);
        saveTop.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
        saveTop.setClickable(true);
        saveTop.setOnClickListener(v -> save());
        bar.addView(saveTop);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(Ui.dp(this, 20), Ui.dp(this, 4), Ui.dp(this, 20), Ui.dp(this, 30));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(form, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        nameInput = input("如：数据库系统", false);
        addField(form, "课程名称", nameInput);
        teacherInput = input("任课教师", false);
        addField(form, "任课教师", teacherInput);
        locationInput = input("如：东肖校区 敏515", false);
        addField(form, "上课地点", locationInput);

        daySpinner = new Spinner(this);
        configureSpinner(daySpinner);
        ArrayAdapter<String> dayAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item,
                new String[]{"周一", "周二", "周三", "周四", "周五", "周六", "周日"});
        daySpinner.setAdapter(dayAdapter);
        addField(form, "星期", daySpinner);

        LinearLayout sections = new LinearLayout(this);
        sections.setOrientation(LinearLayout.HORIZONTAL);
        startSpinner = new Spinner(this);
        endSpinner = new Spinner(this);
        configureSpinner(startSpinner);
        configureSpinner(endSpinner);
        String[] sectionNames = new String[SectionTimes.COUNT];
        for (int i = 0; i < SectionTimes.COUNT; i++) sectionNames[i] = "第 " + (i + 1) + " 节";
        ArrayAdapter<String> secAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, sectionNames);
        startSpinner.setAdapter(secAdapter);
        endSpinner.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, sectionNames));
        sections.addView(startSpinner, new LinearLayout.LayoutParams(0,
                Ui.dp(this, 50), 1f));
        TextView dash = Ui.text(this, "至", 12, Ui.MUTED, false);
        dash.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Ui.dp(this, 34),
                Ui.dp(this, 50));
        sections.addView(dash, dlp);
        sections.addView(endSpinner, new LinearLayout.LayoutParams(0,
                Ui.dp(this, 50), 1f));
        addField(form, "节次", sections);

        weeksInput = input("如：1-16 或 1-8,10-16", false);
        weeksInput.setInputType(InputType.TYPE_CLASS_TEXT);
        addField(form, "上课周次", weeksInput);
        TextView hint = Ui.text(this, "支持 1-16、1-8,10-16、1-16(单) 等写法", 10.2f, Ui.FAINT, false);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(this, 6);
        form.addView(hint, hlp);

        noteInput = input("选填，如：调课、实验课", false);
        addField(form, "备注", noteInput);

        addLabel(form, "课程颜色");
        LinearLayout colors = new LinearLayout(this);
        colors.setOrientation(LinearLayout.HORIZONTAL);
        colors.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        for (int i = 0; i < Ui.COURSE_BG.length; i++) {
            final int index = i;
            View dot = new View(this);
            dot.setBackground(Ui.roundStroke(Ui.COURSE_BG[i], 0x00000000, 99, 0));
            dot.setOnClickListener(v -> {
                color = index;
                updateSwatches();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    Ui.dp(this, 34), Ui.dp(this, 34));
            lp.rightMargin = Ui.dp(this, 8);
            colors.addView(dot, lp);
            swatches.add(dot);
        }
        form.addView(colors);

        TextView save = Ui.text(this, editing == null ? "添加到课表" : "保存修改", 15, 0xFFFFFFFF, true);
        save.setGravity(Gravity.CENTER);
        save.setBackground(Ui.ripple(Ui.PRIMARY, Ui.dp(this, 16), 0x40FFFFFF));
        save.setOnClickListener(v -> save());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        slp.topMargin = Ui.dp(this, 24);
        form.addView(save, slp);

        if (editing != null) {
            TextView delete = Ui.text(this, "删除这门课的当前时段", 12.5f, Ui.RED, true);
            delete.setGravity(Gravity.CENTER);
            delete.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 12));
            delete.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("删除这个时段？")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("删除", (d, w) -> {
                        store.delete(editing.id);
                        finish();
                    }).show());
            form.addView(delete);
        }

        setContentView(root);

        if (editing != null) {
            nameInput.setText(editing.name);
            teacherInput.setText(editing.teacher);
            locationInput.setText(editing.location);
            weeksInput.setText(editing.weeksText());
            noteInput.setText(editing.note);
            daySpinner.setSelection(Math.max(0, Math.min(6, editing.day - 1)));
            startSpinner.setSelection(Math.max(0, Math.min(SectionTimes.COUNT - 1, editing.start - 1)));
            endSpinner.setSelection(Math.max(0, Math.min(SectionTimes.COUNT - 1, editing.end - 1)));
            color = editing.color;
        } else {
            weeksInput.setText("1-16");
            color = store.courses.size() % Ui.COURSE_BG.length;
            startSpinner.setSelection(0);
            endSpinner.setSelection(1);
        }
        updateSwatches();
    }

    private void configureSpinner(Spinner spinner) {
        spinner.setBackground(Ui.roundStroke(0xFFF7F9FD, 0xFFE8EDF5, Ui.dp(this, 14), 1));
        spinner.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        spinner.setPopupBackgroundDrawable(Ui.round(Ui.SURFACE, Ui.dp(this, 12)));
    }

    private EditText input(String hint, boolean multiline) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(Ui.FAINT);
        e.setTextColor(Ui.TEXT);
        e.setTextSize(14);
        e.setSingleLine(!multiline);
        e.setGravity(Gravity.CENTER_VERTICAL);
        e.setBackground(Ui.roundStroke(0xFFF7F9FD, 0xFFE8EDF5, Ui.dp(this, 14), 1));
        e.setPadding(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
        return e;
    }

    private void addLabel(LinearLayout form, String text) {
        TextView l = Ui.text(this, text, 11.5f, Ui.MUTED, true);
        l.setLetterSpacing(0.04f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 16);
        lp.bottomMargin = Ui.dp(this, 7);
        form.addView(l, lp);
    }

    private void addField(LinearLayout form, String label, View field) {
        addLabel(form, label);
        form.addView(field, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 50)));
    }

    private void updateSwatches() {
        for (int i = 0; i < swatches.size(); i++) {
            if (i == color) {
                swatches.get(i).setBackground(Ui.roundStroke(Ui.COURSE_BG[i], Ui.PRIMARY, 99,
                        Ui.dp(this, 2.5f)));
            } else {
                swatches.get(i).setBackground(Ui.roundStroke(Ui.COURSE_BG[i], 0x00000000, 99, 0));
            }
        }
    }

    private void save() {
        String name = nameInput.getText().toString().trim();
        if (name.isEmpty()) {
            Ui.toast(this, "请填写课程名称");
            nameInput.requestFocus();
            return;
        }
        String weeksText = weeksInput.getText().toString().trim();
        List<Integer> weeks = CourseParser.parseWeeks(weeksText, store.semester.totalWeeks);
        if (weeks.isEmpty()) {
            Ui.toast(this, "请填写正确的上课周次");
            weeksInput.requestFocus();
            return;
        }
        Course c = editing == null ? new Course() : editing;
        c.name = name;
        c.teacher = teacherInput.getText().toString().trim();
        c.location = locationInput.getText().toString().trim();
        c.note = noteInput.getText().toString().trim();
        c.day = daySpinner.getSelectedItemPosition() + 1;
        c.start = startSpinner.getSelectedItemPosition() + 1;
        c.end = endSpinner.getSelectedItemPosition() + 1;
        if (c.end < c.start) {
            int t = c.start;
            c.start = c.end;
            c.end = t;
        }
        c.color = color;
        c.weeks = new ArrayList<>(weeks);
        store.addOrUpdate(c);
        Ui.hideKeyboard(this);
        finish();
    }
}
