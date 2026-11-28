package com.lyun.timetable;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalTime;
import java.util.Locale;

/** Lets the student customise the start/end clock time of each of the 11 periods. */
public class SectionTimesActivity extends Activity {

    private String[] starts;
    private String[] ends;
    private final TextView[] startViews = new TextView[SectionTimes.COUNT];
    private final TextView[] endViews = new TextView[SectionTimes.COUNT];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        SectionTimes.load(this);
        starts = SectionTimes.currentStarts();
        ends = SectionTimes.currentEnds();
        Ui.setStatusBar(this, Ui.BG, true);
        Ui.setNavigationBar(this, Ui.SURFACE, true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        root.addView(bar);

        View back = new IconView(this, IconView.Kind.BACK, Ui.TEXT);
        back.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
        back.setBackground(Ui.ripple(0x00000000, 99, 0x14000000));
        back.setClickable(true);
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tclp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tclp.leftMargin = Ui.dp(this, 6);
        bar.addView(titleCol, tclp);
        titleCol.addView(Ui.text(this, "作息时间", 18, Ui.TEXT, true));
        titleCol.addView(Ui.text(this, "可逐节自定义上下课时间", 9.8f, Ui.MUTED, false));

        TextView reset = Ui.text(this, "恢复默认", 11.5f, Ui.PRIMARY, true);
        reset.setPadding(Ui.dp(this, 10), Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7));
        reset.setClickable(true);
        reset.setOnClickListener(v -> resetDefaults());
        bar.addView(reset);

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 100));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView tip = Ui.text(this,
                "提醒时间和课表左侧显示的时间都会使用这里的设置。修改后会自动重排已安排的提醒。",
                10.5f, Ui.MUTED, false);
        tip.setLineSpacing(Ui.dp(this, 3), 1f);
        tip.setBackground(Ui.round(Ui.PRIMARY_SOFT, Ui.dp(this, 13)));
        tip.setPadding(Ui.dp(this, 13), Ui.dp(this, 10), Ui.dp(this, 13), Ui.dp(this, 10));
        content.addView(tip);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 18)));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 12);
        content.addView(card, clp);

        for (int i = 1; i <= SectionTimes.COUNT; i++) {
            final int section = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(this, 15), Ui.dp(this, 11), Ui.dp(this, 15), Ui.dp(this, 11));

            LinearLayout labelCol = new LinearLayout(this);
            labelCol.setOrientation(LinearLayout.VERTICAL);
            row.addView(labelCol, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            labelCol.addView(Ui.text(this, "第 " + i + " 节", 13.5f, Ui.TEXT, true));
            TextView period = Ui.text(this, SectionTimes.periodName(i), 9.5f, Ui.FAINT, false);
            LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            plp.topMargin = Ui.dp(this, 2);
            labelCol.addView(period, plp);

            startViews[i - 1] = timeChip(starts[i - 1], section, true);
            endViews[i - 1] = timeChip(ends[i - 1], section, false);
            row.addView(startViews[i - 1]);
            TextView dash = Ui.text(this, "—", 12, Ui.FAINT, false);
            dash.setGravity(Gravity.CENTER);
            row.addView(dash, new LinearLayout.LayoutParams(Ui.dp(this, 24),
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(endViews[i - 1]);
            card.addView(row);
            if (i != SectionTimes.COUNT) {
                View line = new View(this);
                line.setBackgroundColor(0xFFEDF1F7);
                LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 0.7f));
                llp.leftMargin = Ui.dp(this, 15);
                card.addView(line, llp);
            }
        }

        LinearLayout bottom = new LinearLayout(this);
        bottom.setBackgroundColor(Ui.SURFACE);
        bottom.setElevation(Ui.dp(this, 10));
        bottom.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
        root.addView(bottom, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView save = Ui.text(this, "保存并应用", 15, 0xFFFFFFFF, true);
        save.setGravity(Gravity.CENTER);
        save.setBackground(Ui.ripple(Ui.PRIMARY, Ui.dp(this, 16), 0x40FFFFFF));
        save.setOnClickListener(v -> save());
        bottom.addView(save, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52)));

        setContentView(root);
    }

    private TextView timeChip(String value, int section, boolean isStart) {
        TextView t = Ui.text(this, value, 13, Ui.PRIMARY, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.ripple(Ui.PRIMARY_SOFT, Ui.dp(this, 10), 0x24356DF3));
        t.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        t.setMinWidth(Ui.dp(this, 68));
        t.setOnClickListener(v -> {
            String raw = isStart ? starts[section - 1] : ends[section - 1];
            LocalTime now;
            try {
                now = LocalTime.parse(raw);
            } catch (Exception e) {
                now = LocalTime.of(8, 0);
            }
            TimePickerDialog picker = new TimePickerDialog(this, (view, hour, minute) -> {
                String next = String.format(Locale.CHINA, "%02d:%02d", hour, minute);
                if (isStart) starts[section - 1] = next;
                else ends[section - 1] = next;
                t.setText(next);
            }, now.getHour(), now.getMinute(), true);
            picker.setTitle("第 " + section + " 节" + (isStart ? "上课时间" : "下课时间"));
            picker.show();
        });
        return t;
    }

    private void resetDefaults() {
        for (int i = 0; i < SectionTimes.COUNT; i++) {
            starts[i] = SectionTimes.DEFAULT_START[i];
            ends[i] = SectionTimes.DEFAULT_END[i];
            startViews[i].setText(starts[i]);
            endViews[i].setText(ends[i]);
        }
        Ui.toast(this, "已恢复官方默认作息，点击保存后生效");
    }

    private void save() {
        try {
            SectionTimes.save(this, starts, ends);
            ReminderScheduler.scheduleAll(this);
            Ui.toast(this, "作息时间已更新");
            finish();
        } catch (Exception e) {
            Ui.toast(this, "时间不正确：" + e.getMessage());
        }
    }
}
