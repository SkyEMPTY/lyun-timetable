package com.lyun.timetable;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public class EditMemoActivity extends Activity {

    private static final String EXTRA_ID = "memo_id";

    private Store store;
    private Memo editing;
    private LocalDateTime dateTime;
    private EditText titleInput;
    private EditText noteInput;
    private TextView dateValue;
    private TextView timeValue;
    private Switch reminderSwitch;
    private LinearLayout timeSection;
    private int priority = 1;
    private TextView[] priorityChips;

    public static void start(Activity activity, String memoId) {
        Intent i = new Intent(activity, EditMemoActivity.class);
        if (memoId != null) i.putExtra(EXTRA_ID, memoId);
        activity.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = Store.get(this);
        String id = getIntent().getStringExtra(EXTRA_ID);
        if (id != null) editing = store.findMemo(id);
        dateTime = editing != null ? editing.dateTime()
                : LocalDateTime.now().plusHours(1).withSecond(0).withNano(0);
        if (dateTime.isBefore(LocalDateTime.now())) dateTime = LocalDateTime.now().plusHours(1);

        Ui.setStatusBar(this, Ui.BG, true);
        Ui.setNavigationBar(this, Ui.SURFACE, true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        root.addView(bar);

        View back = new IconView(this, IconView.Kind.BACK, Ui.TEXT);
        back.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
        back.setBackground(Ui.ripple(0x00000000, 99, 0x14000000));
        back.setClickable(true);
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        TextView title = Ui.title(this, editing == null ? "添加备忘" : "编辑备忘", 19);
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
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setPadding(Ui.dp(this, 20), Ui.dp(this, 4), Ui.dp(this, 20), Ui.dp(this, 24));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(form, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        titleInput = input("如：提交实验报告", false);
        addField(form, "事项标题", titleInput);

        noteInput = input("补充说明（选填）", true);
        noteInput.setGravity(Gravity.TOP);
        noteInput.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        addField(form, "备注", noteInput, 100);

        if (editing != null) priority = editing.priority;
        addLabel(form, "优先级");
        LinearLayout priorityRow = new LinearLayout(this);
        priorityRow.setOrientation(LinearLayout.HORIZONTAL);
        form.addView(priorityRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 42)));
        String[] labels = {"低", "中", "高", "紧急"};
        priorityChips = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int value = i;
            TextView chip = Ui.text(this, labels[i], 12.5f, Ui.MUTED, true);
            chip.setGravity(Gravity.CENTER);
            chip.setClickable(true);
            chip.setOnClickListener(v -> {
                priority = value;
                updatePriorityChips();
            });
            priorityChips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 6);
            priorityRow.addView(chip, lp);
        }
        updatePriorityChips();

        TextView createdInfo = Ui.text(this, editing == null
                        ? "保存后自动记录创建时间"
                        : "创建时间：" + editing.createdText(),
                9.8f, Ui.FAINT, false);
        LinearLayout.LayoutParams cilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cilp.topMargin = Ui.dp(this, 8);
        form.addView(createdInfo, cilp);

        LinearLayout reminderToggle = new LinearLayout(this);
        reminderToggle.setOrientation(LinearLayout.HORIZONTAL);
        reminderToggle.setGravity(Gravity.CENTER_VERTICAL);
        reminderToggle.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 16)));
        reminderToggle.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        LinearLayout.LayoutParams rtlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rtlp.topMargin = Ui.dp(this, 16);
        form.addView(reminderToggle, rtlp);
        LinearLayout toggleCol = new LinearLayout(this);
        toggleCol.setOrientation(LinearLayout.VERTICAL);
        reminderToggle.addView(toggleCol, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        toggleCol.addView(Ui.text(this, "设置提醒", 14, Ui.TEXT, true));
        toggleCol.addView(Ui.text(this, "不设置提醒也可以保存为普通备忘", 10.3f, Ui.MUTED, false));
        reminderSwitch = new Switch(this);
        reminderSwitch.setShowText(false);
        reminderSwitch.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
        reminderSwitch.setTrackTintList(android.content.res.ColorStateList.valueOf(0x55356DF3));
        reminderToggle.addView(reminderSwitch);

        timeSection = new LinearLayout(this);
        timeSection.setOrientation(LinearLayout.VERTICAL);
        form.addView(timeSection, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addLabel(timeSection, "通知时间");
        LinearLayout timeCard = new LinearLayout(this);
        timeCard.setOrientation(LinearLayout.VERTICAL);
        timeCard.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 16)));
        timeCard.setPadding(Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 4));
        LinearLayout.LayoutParams tclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tclp.topMargin = Ui.dp(this, 2);
        timeSection.addView(timeCard, tclp);

        dateValue = Ui.text(this, "", 13, Ui.PRIMARY, true);
        dateValue.setBackground(Ui.round(Ui.PRIMARY_SOFT, Ui.dp(this, 9)));
        dateValue.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        timeCard.addView(memoRow(IconView.Kind.CALENDAR, "通知日期", dateValue, v -> pickDate()));
        View line = new View(this);
        line.setBackgroundColor(0xFFEDF1F7);
        timeCard.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 0.7f)));

        timeValue = Ui.text(this, "", 13, Ui.PRIMARY, true);
        timeValue.setBackground(Ui.round(Ui.PRIMARY_SOFT, Ui.dp(this, 9)));
        timeValue.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        timeCard.addView(memoRow(IconView.Kind.CLOCK, "通知时间", timeValue, v -> pickTime()));

        TextView hint = Ui.text(this, "到点后会发送系统通知；如果开启了精确提醒，误差在 1 分钟内。", 10.2f, Ui.FAINT, false);
        hint.setLineSpacing(Ui.dp(this, 3), 1f);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(this, 10);
        timeSection.addView(hint, hlp);

        boolean hasReminder = editing != null && editing.hasReminder();
        reminderSwitch.setChecked(hasReminder);
        timeSection.setVisibility(hasReminder ? View.VISIBLE : View.GONE);
        reminderSwitch.setOnCheckedChangeListener((buttonView, checked) ->
                timeSection.setVisibility(checked ? View.VISIBLE : View.GONE));

        TextView save = Ui.text(this, editing == null ? "保存备忘" : "保存修改", 15, 0xFFFFFFFF, true);
        save.setGravity(Gravity.CENTER);
        save.setBackground(Ui.ripple(Ui.PRIMARY, Ui.dp(this, 16), 0x40FFFFFF));
        save.setOnClickListener(v -> save());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        slp.topMargin = Ui.dp(this, 22);
        form.addView(save, slp);

        if (editing != null) {
            TextView delete = Ui.text(this, "删除这条备忘", 12.5f, Ui.RED, true);
            delete.setGravity(Gravity.CENTER);
            delete.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 12));
            delete.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("删除这条备忘？")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("删除", (d, w) -> {
                        store.deleteMemo(editing.id);
                        MemoScheduler.scheduleAll(this);
                        finish();
                    }).show());
            form.addView(delete);
        }

        if (editing != null) {
            titleInput.setText(editing.title);
            noteInput.setText(editing.note);
        }
        updateDateTimeLabels();
        setContentView(root);
    }

    private View memoRow(IconView.Kind kind, String label, TextView value, View.OnClickListener click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        row.setClickable(true);
        row.setOnClickListener(click);
        IconView icon = new IconView(this, kind, Ui.MUTED);
        row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 18), Ui.dp(this, 18)));
        TextView l = Ui.text(this, label, 12.5f, Ui.TEXT_SOFT, false);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        llp.leftMargin = Ui.dp(this, 10);
        row.addView(l, llp);
        row.addView(value);
        return row;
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
        addField(form, label, field, 50);
    }

    private void addField(LinearLayout form, String label, View field, int heightDp) {
        addLabel(form, label);
        form.addView(field, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, heightDp)));
    }

    private void pickDate() {
        DatePickerDialog d = new DatePickerDialog(this, R.style.AppDatePicker,
                (view, year, month, day) -> {
                    dateTime = LocalDateTime.of(year, month + 1, day,
                            dateTime.getHour(), dateTime.getMinute());
                    updateDateTimeLabels();
                }, dateTime.getYear(), dateTime.getMonthValue() - 1, dateTime.getDayOfMonth());
        d.setTitle("选择通知日期");
        d.show();
    }

    private void pickTime() {
        TimePickerDialog d = new TimePickerDialog(this, (view, hour, minute) -> {
            dateTime = dateTime.withHour(hour).withMinute(minute).withSecond(0).withNano(0);
            updateDateTimeLabels();
        }, dateTime.getHour(), dateTime.getMinute(), true);
        d.setTitle("选择通知时间");
        d.show();
    }

    private void updateDateTimeLabels() {
        if (dateValue != null) {
            dateValue.setText(dateTime.format(DateTimeFormatter.ofPattern("yyyy年M月d日 EEE")));
        }
        if (timeValue != null) {
            timeValue.setText(dateTime.format(DateTimeFormatter.ofPattern("HH:mm")));
        }
    }

    private void updatePriorityChips() {
        if (priorityChips == null) return;
        int[] textColors = {Ui.MUTED, Ui.PRIMARY, 0xFFC27803, Ui.RED};
        int[] backgrounds = {0xFFF1F4F9, Ui.PRIMARY_SOFT, 0xFFFFF1D6, Ui.RED_SOFT};
        for (int i = 0; i < priorityChips.length; i++) {
            boolean selected = i == priority;
            priorityChips[i].setTextColor(selected ? textColors[i] : Ui.MUTED);
            priorityChips[i].setBackground(selected
                    ? Ui.round(backgrounds[i], Ui.dp(this, 12))
                    : Ui.ripple(0xFFF6F8FC, Ui.dp(this, 12), 0x12356DF3));
        }
    }

    private void save() {
        String title = titleInput.getText().toString().trim();
        if (title.isEmpty()) {
            Ui.toast(this, "请填写事项标题");
            titleInput.requestFocus();
            return;
        }
        long at = 0L;
        if (reminderSwitch.isChecked()) {
            at = dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            if (at <= System.currentTimeMillis()) {
                Ui.toast(this, "通知时间需要晚于现在");
                return;
            }
        }
        Memo memo = editing == null ? new Memo() : editing;
        memo.title = title;
        memo.note = noteInput.getText().toString().trim();
        memo.remindAt = at;
        memo.priority = priority;
        memo.createdAt = editing == null
                ? System.currentTimeMillis()
                : (editing.createdAt > 0 ? editing.createdAt : System.currentTimeMillis());
        memo.color = editing == null ? Math.abs(title.hashCode()) % Ui.COURSE_BG.length : editing.color;
        if (editing == null) memo.done = false;
        store.addOrUpdateMemo(memo);
        MemoScheduler.scheduleAll(this);
        Ui.hideKeyboard(this);
        finish();
    }
}
