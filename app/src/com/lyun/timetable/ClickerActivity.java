package com.lyun.timetable;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Compact multi-point accessibility clicker, organized into Click and Floating tabs. */
public class ClickerActivity extends Activity {

    public static final String EXTRA_PICK = "pick";
    public static final String EXTRA_RECORD = "record";
    public static final String EXTRA_TARGET = "target_index";

    private final List<int[]> points = new ArrayList<>();
    private FrameLayout root;
    private TextView targetCount;
    private TextView clearTargets;
    private EditText intervalInput;
    private EditText durationInput;
    private EditText loopsInput;
    private EditText randomInput;
    private EditText startDelayInput;
    private EditText bubbleSizeInput;
    private EditText bubbleAlphaInput;
    private TextView bubbleToggle;
    private TextView statusText;
    private TextView startButton;
    private TextView stopButton;
    private boolean bubbleEnabled = true;
    private boolean multiFinger;
    private ScrollView clickScroll;
    private ScrollView floatScroll;
    private TextView clickTab;
    private TextView floatTab;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.setStatusBar(this, Ui.BG, true);
        Ui.setNavigationBar(this, Ui.SURFACE, true);
        loadPoints();
        loadConfig();

        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        root.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        column.addView(bar);
        View back = new IconView(this, IconView.Kind.BACK, Ui.TEXT);
        back.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
        back.setBackground(Ui.ripple(0x00000000, 99, 0x14000000));
        back.setClickable(true);
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 6);
        bar.addView(titleCol, tlp);
        titleCol.addView(Ui.text(this, "连点器", 18, Ui.TEXT, true));
        titleCol.addView(Ui.text(this, "无障碍点击 · 免 Root", 9.2f, Ui.MUTED, false));

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(Ui.dp(this, 16), Ui.dp(this, 2), Ui.dp(this, 16), Ui.dp(this, 8));
        column.addView(tabs);
        clickTab = tab("连点");
        floatTab = tab("悬浮窗");
        clickTab.setOnClickListener(v -> showTab(0));
        floatTab.setOnClickListener(v -> showTab(1));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, Ui.dp(this, 34), 1f);
        tabs.addView(clickTab, tl);
        LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(0, Ui.dp(this, 34), 1f);
        fl.leftMargin = Ui.dp(this, 8);
        tabs.addView(floatTab, fl);

        FrameLayout pageHost = new FrameLayout(this);
        column.addView(pageHost, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        clickScroll = new ScrollView(this);
        clickScroll.setFillViewport(true);
        clickScroll.setClipToPadding(false);
        clickScroll.setPadding(Ui.dp(this, 16), Ui.dp(this, 2), Ui.dp(this, 16), Ui.dp(this, 24));
        pageHost.addView(clickScroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        buildClickPage(clickScroll);

        floatScroll = new ScrollView(this);
        floatScroll.setFillViewport(true);
        floatScroll.setClipToPadding(false);
        floatScroll.setPadding(Ui.dp(this, 16), Ui.dp(this, 2), Ui.dp(this, 16), Ui.dp(this, 24));
        floatScroll.setVisibility(View.GONE);
        pageHost.addView(floatScroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        buildFloatPage(floatScroll);

        setContentView(root);
        showTab(0);
        renderPoints();
        updateStatus();
        if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_PICK, false)) {
            root.post(this::startPick);
        } else if (getIntent() != null && getIntent().getBooleanExtra(EXTRA_RECORD, false)) {
            root.post(this::startRecord);
        } else if (getIntent() != null && getIntent().hasExtra(EXTRA_TARGET)) {
            int index = getIntent().getIntExtra(EXTRA_TARGET, -1);
            if (index >= 0 && index < points.size()) {
                root.post(() -> showTargetEditor(index));
            }
        }
    }

    private void showTargetEditor(int index) {
        if (index < 0 || index >= points.size()) return;
        int[] source = points.get(index);
        int[] target = new int[8];
        for (int i = 0; i < Math.min(8, source.length); i++) target[i] = source[i];
        if (target[4] == 0) target[4] = 1;
        if (target[5] == 0) target[5] = 80;
        ScrollView scroll = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 10), Ui.dp(this, 18), Ui.dp(this, 8));
        scroll.addView(box);
        final int[] type = {target[2]};
        String[] types = {"单击", "双击", "长按", "区域点击", "系统返回"};
        int[] typeCodes = {0, 1, 2, 3, 4};
        TextView typeButton = compactButton("动作：" + types[Math.min(4, Math.max(0, type[0]))],
                0xFFE8EDF7, 0xFF3F63D8);
        typeButton.setOnClickListener(v -> {
            int next = (Math.max(0, type[0]) + 1) % typeCodes.length;
            type[0] = typeCodes[next];
            typeButton.setText("动作：" + types[next]);
        });
        box.addView(typeButton, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 38)));
        box.addView(Ui.text(this, "位置：直接拖动屏幕上的编号小球", 9, Ui.FAINT, false));
        EditText delayInput = targetField(box, "执行前延迟 ms", String.valueOf(target[3]));
        EditText countInput = targetField(box, "点击次数", String.valueOf(target[4]));
        EditText gapInput = targetField(box, "多次点击间隔 ms", String.valueOf(target[5]));
        EditText pressInput = targetField(box, "按下时长 ms（0=全局）", String.valueOf(target[6]));
        EditText randomInput = targetField(box, "随机偏移 px（0=全局）", String.valueOf(target[7]));
        new AlertDialog.Builder(this)
                .setTitle("目标 " + (index + 1) + " 设置")
                .setView(scroll)
                .setNegativeButton("取消", null)
                .setNeutralButton("删除", (d, w) -> deleteTarget(index))
                .setPositiveButton("保存", (d, w) -> {
                    int[] t = new int[8];
                    t[0] = target[0];
                    t[1] = target[1];
                    t[2] = type[0];
                    t[3] = Math.max(0, Math.min(60_000, value(delayInput, target[3])));
                    t[4] = Math.max(1, Math.min(100, value(countInput, target[4])));
                    t[5] = Math.max(20, Math.min(60_000, value(gapInput, target[5])));
                    t[6] = Math.max(0, Math.min(5000, value(pressInput, target[6])));
                    t[7] = Math.max(0, Math.min(200, value(randomInput, target[7])));
                    points.set(index, t);
                    savePoints();
                    renderPoints();
                    if (AutoClickerService.instance != null) {
                        AutoClickerService.instance.refreshTargets();
                    }
                }).show();
    }

    private EditText targetField(LinearLayout parent, String label, String value) {
        parent.addView(Ui.text(this, label, 9.5f, Ui.MUTED, true));
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        input.setText(value);
        input.setTextSize(13);
        input.setSingleLine(true);
        parent.addView(input);
        return input;
    }

    private TextView tab(String label) {
        TextView t = Ui.text(this, label, 11, Ui.MUTED, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.round(0xFFF0F3F8, 99));
        t.setClickable(true);
        return t;
    }

    private void showTab(int index) {
        clickScroll.setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        floatScroll.setVisibility(index == 1 ? View.VISIBLE : View.GONE);
        styleTab(clickTab, index == 0);
        styleTab(floatTab, index == 1);
    }

    private void styleTab(TextView tab, boolean selected) {
        tab.setTextColor(selected ? Color.WHITE : Ui.MUTED);
        tab.setBackground(Ui.round(selected ? 0xFF3F63D8 : 0xFFF0F3F8, 99));
    }

    private void buildClickPage(ScrollView scroll) {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);

        LinearLayout statusCard = card(content);
        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusCard.addView(statusRow);
        statusText = Ui.text(this, "", 10, 0xFFB04A4A, true);
        statusRow.addView(statusText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView accessibility = Ui.text(this, "无障碍设置", 9.5f, Ui.PRIMARY, true);
        accessibility.setClickable(true);
        accessibility.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), 0, Ui.dp(this, 6));
        accessibility.setOnClickListener(v -> openAccessibilitySettings());
        statusRow.addView(accessibility);

        LinearLayout params = card(content);
        params.addView(Ui.text(this, "参数", 11, Ui.TEXT, true));
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        params.addView(row1);
        intervalInput = param(row1, "间隔", String.valueOf(getSharedPreferences(
                AutoClickerService.PREFS, MODE_PRIVATE).getInt(AutoClickerService.KEY_INTERVAL, 120)), "ms");
        durationInput = param(row1, "按下", String.valueOf(getSharedPreferences(
                AutoClickerService.PREFS, MODE_PRIVATE).getInt(AutoClickerService.KEY_DURATION, 80)), "ms");
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        params.addView(row2);
        loopsInput = param(row2, "循环", String.valueOf(getSharedPreferences(
                AutoClickerService.PREFS, MODE_PRIVATE).getInt(AutoClickerService.KEY_LOOPS, 0)), "0=无限");
        randomInput = param(row2, "随机", String.valueOf(getSharedPreferences(
                AutoClickerService.PREFS, MODE_PRIVATE).getInt(AutoClickerService.KEY_RANDOM, 0)), "px");
        multiFinger = getSharedPreferences(AutoClickerService.PREFS, MODE_PRIVATE)
                .getBoolean(AutoClickerService.KEY_MULTI, false);
        TextView multi = compactButton(multiFinger ? "多指：开" : "多指：关",
                multiFinger ? 0xFF3F63D8 : 0xFFE8EDF7,
                multiFinger ? Color.WHITE : 0xFF3F63D8);
        multi.setOnClickListener(v -> {
            multiFinger = !multiFinger;
            multi.setText(multiFinger ? "多指：开" : "多指：关");
            multi.setTextColor(multiFinger ? Color.WHITE : 0xFF3F63D8);
            multi.setBackground(Ui.round(multiFinger ? 0xFF3F63D8 : 0xFFE8EDF7, 99));
        });
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 34));
        mlp.topMargin = Ui.dp(this, 6);
        params.addView(multi, mlp);
        LinearLayout delayRow = new LinearLayout(this);
        delayRow.setOrientation(LinearLayout.HORIZONTAL);
        params.addView(delayRow);
        startDelayInput = param(delayRow, "延迟启动", "0", "秒");

        LinearLayout pointsCard = card(content);
        LinearLayout pointsHeader = new LinearLayout(this);
        pointsHeader.setGravity(Gravity.CENTER_VERTICAL);
        pointsCard.addView(pointsHeader);
        targetCount = Ui.text(this, "目标 0 个", 11, Ui.TEXT, true);
        pointsHeader.addView(targetCount, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView add = Ui.text(this, "＋ 添加", 10, Ui.PRIMARY, true);
        add.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), 0, Ui.dp(this, 6));
        add.setClickable(true);
        add.setOnClickListener(v -> addTarget());
        pointsHeader.addView(add);
        TextView record = Ui.text(this, "录制", 10, 0xFF7A5BB5, true);
        record.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), 0, Ui.dp(this, 6));
        record.setClickable(true);
        record.setOnClickListener(v -> startRecord());
        pointsHeader.addView(record);
        clearTargets = Ui.text(this, "清空全部目标", 9, 0xFFB04A4A, true);
        clearTargets.setPadding(0, Ui.dp(this, 8), 0, 0);
        clearTargets.setClickable(true);
        clearTargets.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setMessage("清空全部目标？")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("清空", (d, w) -> {
                        points.clear();
                        savePoints();
                        renderPoints();
                        if (AutoClickerService.instance != null) {
                            AutoClickerService.instance.refreshTargets();
                        }
                    }).show();
        });
        pointsCard.addView(clearTargets);

        startButton = compactButton("开始连点", 0xFF3F63D8, Color.WHITE);
        startButton.setTextSize(13);
        startButton.setOnClickListener(v -> startClicking());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 46));
        slp.topMargin = Ui.dp(this, 12);
        content.addView(startButton, slp);
        stopButton = compactButton("停止", 0xFFE8EDF7, 0xFF3F63D8);
        stopButton.setTextSize(13);
        stopButton.setOnClickListener(v -> stopClicking());
        LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
        stp.topMargin = Ui.dp(this, 7);
        content.addView(stopButton, stp);

        TextView tip = Ui.text(this, "提示：坐标按屏幕绝对位置保存；仅用于允许的场景。",
                8.5f, Ui.FAINT, false);
        tip.setPadding(0, Ui.dp(this, 12), 0, 0);
        content.addView(tip);
    }

    private void buildFloatPage(ScrollView scroll) {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);

        LinearLayout card = card(content);
        card.addView(Ui.text(this, "悬浮球", 12, Ui.TEXT, true));
        card.addView(Ui.text(this, "拖动后自动记住位置；运行中显示“停”。",
                9, Ui.MUTED, false));
        LinearLayout sizeRow = new LinearLayout(this);
        sizeRow.setOrientation(LinearLayout.HORIZONTAL);
        card.addView(sizeRow);
        bubbleSizeInput = param(sizeRow, "大小",
                String.valueOf(prefs().getInt(AutoClickerService.KEY_BUBBLE_SIZE, 48)), "dp 40-72");
        LinearLayout alphaRow = new LinearLayout(this);
        alphaRow.setOrientation(LinearLayout.HORIZONTAL);
        card.addView(alphaRow);
        bubbleAlphaInput = param(alphaRow, "透明度",
                String.valueOf(prefs().getInt(AutoClickerService.KEY_BUBBLE_ALPHA, 90)), "20-100");
        bubbleEnabled = prefs().getBoolean(AutoClickerService.KEY_BUBBLE_ENABLED, true);
        bubbleToggle = compactButton(bubbleEnabled ? "显示悬浮球" : "隐藏悬浮球",
                bubbleEnabled ? 0xFF3F63D8 : 0xFFE8EDF7,
                bubbleEnabled ? Color.WHITE : 0xFF3F63D8);
        bubbleToggle.setOnClickListener(v -> {
            bubbleEnabled = !bubbleEnabled;
            bubbleToggle.setText(bubbleEnabled ? "显示悬浮球" : "隐藏悬浮球");
            bubbleToggle.setTextColor(bubbleEnabled ? Color.WHITE : 0xFF3F63D8);
            bubbleToggle.setBackground(Ui.round(bubbleEnabled ? 0xFF3F63D8 : 0xFFE8EDF7, 99));
        });
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 38));
        blp.topMargin = Ui.dp(this, 6);
        card.addView(bubbleToggle, blp);

        TextView apply = compactButton("应用设置", 0xFF3F63D8, Color.WHITE);
        apply.setOnClickListener(v -> applyBubbleSettings());
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
        alp.topMargin = Ui.dp(this, 10);
        card.addView(apply, alp);
        TextView reset = compactButton("重置位置", 0xFFE8EDF7, 0xFF3F63D8);
        reset.setOnClickListener(v -> {
            prefs().edit().putInt(AutoClickerService.KEY_BUBBLE_X, -1)
                    .putInt(AutoClickerService.KEY_BUBBLE_Y, -1).apply();
            if (AutoClickerService.instance != null) {
                AutoClickerService.instance.resetBubblePosition();
            }
            Ui.toast(this, "位置已重置");
        });
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 38));
        rlp.topMargin = Ui.dp(this, 7);
        card.addView(reset, rlp);
    }

    private EditText param(LinearLayout parent, String label, String value, String suffix) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (parent.getChildCount() > 0) lp.leftMargin = Ui.dp(this, 8);
        parent.addView(col, lp);
        col.addView(Ui.text(this, label, 9.5f, Ui.MUTED, true));
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(value);
        input.setHint(suffix);
        input.setTextSize(13);
        input.setSingleLine(true);
        input.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
        col.addView(input);
        return input;
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(this, 13), Ui.dp(this, 11), Ui.dp(this, 13), Ui.dp(this, 12));
        card.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 14)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 8);
        parent.addView(card, lp);
        return card;
    }

    private TextView compactButton(String text, int bg, int fg) {
        TextView b = Ui.text(this, text, 11, fg, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Ui.ripple(bg, Ui.dp(this, 10), 0x20FFFFFF));
        b.setClickable(true);
        return b;
    }

    private android.content.SharedPreferences prefs() {
        return getSharedPreferences(AutoClickerService.PREFS, MODE_PRIVATE);
    }

    private void loadConfig() {
        bubbleEnabled = prefs().getBoolean(AutoClickerService.KEY_BUBBLE_ENABLED, true);
        multiFinger = prefs().getBoolean(AutoClickerService.KEY_MULTI, false);
        bubbleEnabled = prefs().getBoolean(AutoClickerService.KEY_BUBBLE_ENABLED, true);
    }

    private void loadPoints() {
        points.clear();
        points.addAll(AutoClickerService.parsePoints(
                prefs().getString(AutoClickerService.KEY_POINTS, "")));
    }

    private void savePoints() {
        prefs().edit().putString(AutoClickerService.KEY_POINTS,
                AutoClickerService.encodePoints(points)).apply();
    }

    private void renderPoints() {
        if (targetCount != null) {
            targetCount.setText(points.isEmpty()
                    ? "目标 0 个 · 点＋添加"
                    : "目标 " + points.size() + " 个 · 拖动小球定位");
        }
        if (clearTargets != null) {
            clearTargets.setVisibility(points.isEmpty() ? View.GONE : View.VISIBLE);
        }
    }

    private void addTarget() {
        String[] labels = {"单击", "双击", "长按", "区域点击", "系统返回"};
        int[] codes = {0, 1, 2, 3, 4};
        new AlertDialog.Builder(this)
                .setTitle("选择目标功能")
                .setItems(labels, (d, which) -> {
                    if (points.size() >= 8) {
                        Ui.toast(this, "最多 8 个目标");
                        return;
                    }
                    int w = getResources().getDisplayMetrics().widthPixels;
                    int h = getResources().getDisplayMetrics().heightPixels;
                    points.add(new int[]{w / 2, h / 2, codes[which], 10, 1, 80, 0, 0});
                    savePoints();
                    renderPoints();
                    if (AutoClickerService.instance != null) {
                        AutoClickerService.instance.refreshTargets();
                    }
                    Ui.toast(this, "目标已添加：拖动小球定位，点小球设置");
                }).show();
    }

    private void startPick() {
        if (points.size() >= 8) {
            Ui.toast(this, "最多 8 个坐标");
            return;
        }
        final FrameLayout pick = new FrameLayout(this);
        final List<int[]> before = new ArrayList<>();
        for (int[] p : points) before.add(new int[]{p[0], p[1]});
        final CrosshairPickerView cross = new CrosshairPickerView(this);
        cross.setPoints(points);
        pick.addView(cross, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView tip = Ui.text(this, "拖动准星，点击准星添加", 11, Color.WHITE, true);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        tip.setBackgroundColor(0xAA111827);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.TOP;
        tlp.topMargin = Ui.dp(this, 76);
        pick.addView(tip, tlp);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 14));
        bottom.setBackgroundColor(0xE6111827);
        bottom.setClickable(true);
        TextView count = Ui.text(this, "已选 " + points.size() + " 个", 9.5f, Color.WHITE, true);
        count.setGravity(Gravity.CENTER);
        bottom.addView(count);

        final int[] step = {1};
        LinearLayout precision = new LinearLayout(this);
        precision.setGravity(Gravity.CENTER_VERTICAL);
        bottom.addView(precision);
        precision.addView(Ui.text(this, "步长", 8.5f, 0xFFB8C2D8, false));
        int[] vals = {1, 5, 10};
        TextView[] chips = new TextView[3];
        for (int i = 0; i < vals.length; i++) {
            final int v = vals[i];
            TextView chip = Ui.text(this, v + "px", 8.5f, 0xFFB8C2D8, true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4));
            chip.setBackground(Ui.round(0xFF374151, 99));
            chip.setClickable(true);
            chip.setOnClickListener(x -> {
                step[0] = v;
                for (int n = 0; n < vals.length; n++) {
                    chips[n].setTextColor(vals[n] == v ? Color.WHITE : 0xFFB8C2D8);
                    chips[n].setBackground(Ui.round(vals[n] == v ? 0xFF3F63D8 : 0xFF374151, 99));
                }
            });
            chips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 26));
            lp.leftMargin = Ui.dp(this, 5);
            precision.addView(chip, lp);
        }
        chips[0].setTextColor(Color.WHITE);
        chips[0].setBackground(Ui.round(0xFF3F63D8, 99));

        LinearLayout arrows = new LinearLayout(this);
        bottom.addView(arrows);
        String[] labels = {"←", "↑", "↓", "→"};
        int[][] deltas = {{-1, 0}, {0, -1}, {0, 1}, {1, 0}};
        for (int i = 0; i < labels.length; i++) {
            final int dx = deltas[i][0];
            final int dy = deltas[i][1];
            TextView arrow = compactButton(labels[i], 0xFF374151, Color.WHITE);
            arrow.setTextSize(14);
            arrow.setOnClickListener(v -> cross.moveBy(dx * step[0], dy * step[0]));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, Ui.dp(this, 30), 1f);
            lp.leftMargin = i == 0 ? 0 : Ui.dp(this, 4);
            arrows.addView(arrow, lp);
        }

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        bottom.addView(buttons);
        TextView undo = compactButton("撤销", 0xFF4B5573, Color.WHITE);
        undo.setOnClickListener(v -> {
            if (points.size() > before.size()) {
                points.remove(points.size() - 1);
                savePoints();
                cross.setPoints(points);
                count.setText("已选 " + points.size() + " 个");
            }
        });
        buttons.addView(undo, new LinearLayout.LayoutParams(0, Ui.dp(this, 36), 1f));
        TextView done = compactButton("完成", 0xFF3F63D8, Color.WHITE);
        done.setOnClickListener(v -> {
            root.removeView(pick);
            renderPoints();
            if (AutoClickerService.instance != null) {
                AutoClickerService.instance.refreshTargets();
            }
        });
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, Ui.dp(this, 36), 1.3f);
        dlp.leftMargin = Ui.dp(this, 5);
        buttons.addView(done, dlp);
        TextView cancel = compactButton("取消", 0xFF374151, Color.WHITE);
        cancel.setOnClickListener(v -> {
            points.clear();
            points.addAll(before);
            savePoints();
            renderPoints();
            root.removeView(pick);
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, Ui.dp(this, 36), 1f);
        clp.leftMargin = Ui.dp(this, 5);
        buttons.addView(cancel, clp);

        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.gravity = Gravity.BOTTOM;
        pick.addView(bottom, blp);

        cross.setListener((x, y) -> {
            if (points.size() >= 8) {
                Ui.toast(this, "最多 8 个坐标");
                return;
            }
            points.add(new int[]{x, y});
            savePoints();
            cross.setPoints(points);
            count.setText("已选 " + points.size() + " 个");
        });
        root.addView(pick, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void startRecord() {
        final List<int[]> before = new ArrayList<>();
        for (int[] p : points) before.add(new int[]{p[0], p[1]});
        points.clear();
        final long[] last = {System.currentTimeMillis()};
        final FrameLayout record = new FrameLayout(this);
        record.setBackgroundColor(0x99000000);
        TextView tip = Ui.text(this, "点击屏幕记录点击顺序\n再次点击会按时间间隔回放",
                12, Color.WHITE, true);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        tip.setBackgroundColor(0xAA111827);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.TOP;
        tlp.topMargin = Ui.dp(this, 76);
        record.addView(tip, tlp);
        TextView count = Ui.text(this, "已录制 0 步", 11, Color.WHITE, true);
        count.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.CENTER;
        record.addView(count, clp);
        record.setOnTouchListener((v, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                long now = System.currentTimeMillis();
                int delay = (int) Math.max(50, Math.min(60_000, now - last[0]));
                last[0] = now;
                points.add(new int[]{(int) event.getRawX(), (int) event.getRawY(), 0, delay});
                count.setText("已录制 " + points.size() + " 步");
            }
            return true;
        });
        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 18));
        buttons.setBackgroundColor(0xDD111827);
        TextView stop = compactButton("停止并保存", 0xFF3F63D8, Color.WHITE);
        stop.setOnClickListener(v -> {
            savePoints();
            root.removeView(record);
            renderPoints();
            if (AutoClickerService.instance != null) {
                AutoClickerService.instance.refreshTargets();
            }
            Ui.toast(this, "录制完成，共 " + points.size() + " 步");
        });
        buttons.addView(stop, new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1.4f));
        TextView cancel = compactButton("取消", 0xFF374151, Color.WHITE);
        cancel.setOnClickListener(v -> {
            points.clear();
            points.addAll(before);
            savePoints();
            renderPoints();
            root.removeView(record);
        });
        LinearLayout.LayoutParams clp2 = new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f);
        clp2.leftMargin = Ui.dp(this, 8);
        buttons.addView(cancel, clp2);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.gravity = Gravity.BOTTOM;
        record.addView(buttons, blp);
        root.addView(record, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void deleteTarget(int index) {
        if (index < 0 || index >= points.size()) return;
        new AlertDialog.Builder(this)
                .setMessage("删除目标 " + (index + 1) + "？")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", (d, w) -> {
                    points.remove(index);
                    savePoints();
                    renderPoints();
                    if (AutoClickerService.instance != null) {
                        AutoClickerService.instance.refreshTargets();
                    }
                }).show();
    }

    private void startClicking() {
        int interval = Math.max(50, Math.min(60_000, value(intervalInput, 120)));
        int duration = Math.max(1, Math.min(5000, value(durationInput, 80)));
        int loops = Math.max(0, Math.min(100_000, value(loopsInput, 0)));
        int radius = Math.max(0, Math.min(200, value(randomInput, 0)));
        intervalInput.setText(String.valueOf(interval));
        durationInput.setText(String.valueOf(duration));
        loopsInput.setText(String.valueOf(loops));
        randomInput.setText(String.valueOf(radius));
        if (points.isEmpty()) {
            Ui.toast(this, "请先添加坐标");
            return;
        }
        prefs().edit().putString(AutoClickerService.KEY_POINTS,
                        AutoClickerService.encodePoints(points))
                .putInt(AutoClickerService.KEY_INTERVAL, interval)
                .putInt(AutoClickerService.KEY_DURATION, duration)
                .putInt(AutoClickerService.KEY_LOOPS, loops)
                .putInt(AutoClickerService.KEY_RANDOM, radius)
                .putBoolean(AutoClickerService.KEY_MULTI, multiFinger).apply();
        if (!isAccessibilityEnabled()) {
            prefs().edit().putBoolean(AutoClickerService.KEY_PENDING, true).apply();
            Ui.toast(this, "请先开启无障碍服务");
            openAccessibilitySettings();
            return;
        }
        if (AutoClickerService.instance == null) {
            Ui.toast(this, "服务正在连接，请稍后重试");
            updateStatus();
            return;
        }
        int startDelay = Math.max(0, Math.min(3600, value(startDelayInput, 0)));
        startDelayInput.setText(String.valueOf(startDelay));
        if (startDelay > 0) {
            AutoClickerService.instance.startTimed(startDelay);
            Ui.toast(this, startDelay + " 秒后开始连点");
        } else {
            AutoClickerService.instance.startClicking(points, interval, duration, loops,
                    radius, multiFinger);
            Ui.toast(this, "连点已开始");
        }
        updateStatus();
    }

    private void stopClicking() {
        if (AutoClickerService.instance != null) AutoClickerService.instance.stopClicking();
        prefs().edit().putBoolean(AutoClickerService.KEY_PENDING, false).apply();
        updateStatus();
    }

    private void applyBubbleSettings() {
        int size = Math.max(40, Math.min(72, value(bubbleSizeInput, 48)));
        int alpha = Math.max(20, Math.min(100, value(bubbleAlphaInput, 90)));
        bubbleSizeInput.setText(String.valueOf(size));
        bubbleAlphaInput.setText(String.valueOf(alpha));
        prefs().edit().putInt(AutoClickerService.KEY_BUBBLE_SIZE, size)
                .putInt(AutoClickerService.KEY_BUBBLE_ALPHA, alpha)
                .putBoolean(AutoClickerService.KEY_BUBBLE_ENABLED, bubbleEnabled).apply();
        if (AutoClickerService.instance != null) {
            AutoClickerService.instance.applyBubbleSettings();
        }
        Ui.toast(this, bubbleEnabled ? "悬浮球设置已应用" : "悬浮球已隐藏");
    }

    private int value(EditText input, int fallback) {
        try {
            return Integer.parseInt(input.getText().toString().trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private void openAccessibilitySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            Ui.toast(this, "开启“龙院课表连点器”");
        } catch (Exception e) {
            Ui.toast(this, "无法打开无障碍设置");
        }
    }

    private boolean isAccessibilityEnabled() {
        try {
            String enabled = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (enabled == null) return false;
            ComponentName cn = new ComponentName(this, AutoClickerService.class);
            return enabled.contains(cn.flattenToString())
                    || enabled.contains(cn.flattenToShortString());
        } catch (Exception e) {
            return false;
        }
    }

    private void updateStatus() {
        boolean enabled = isAccessibilityEnabled();
        boolean running = AutoClickerService.instance != null
                && AutoClickerService.instance.isRunning();
        statusText.setText(enabled ? (running ? "运行中" : "无障碍已开启") : "无障碍未开启");
        statusText.setTextColor(enabled ? Ui.GREEN : 0xFFB04A4A);
        startButton.setAlpha(enabled ? 1f : 0.72f);
        stopButton.setAlpha(running ? 1f : 0.72f);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) updateStatus();
    }

    @Override
    protected void onPause() {
        saveConfig();
        super.onPause();
        if (AutoClickerService.instance != null) {
            AutoClickerService.instance.setTargetsVisible(true);
        }
    }

    private void saveConfig() {
        if (intervalInput == null || durationInput == null || loopsInput == null
                || randomInput == null) return;
        int interval = Math.max(50, Math.min(60_000, value(intervalInput, 120)));
        int duration = Math.max(1, Math.min(5000, value(durationInput, 80)));
        int loops = Math.max(0, Math.min(100_000, value(loopsInput, 0)));
        int radius = Math.max(0, Math.min(200, value(randomInput, 0)));
        int delay = Math.max(0, Math.min(3600, value(startDelayInput, 0)));
        prefs().edit().putInt(AutoClickerService.KEY_INTERVAL, interval)
                .putInt(AutoClickerService.KEY_DURATION, duration)
                .putInt(AutoClickerService.KEY_LOOPS, loops)
                .putInt(AutoClickerService.KEY_RANDOM, radius)
                .putBoolean(AutoClickerService.KEY_MULTI, multiFinger)
                .apply();
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadPoints();
        renderPoints();
        updateStatus();
        if (AutoClickerService.instance != null) {
            AutoClickerService.instance.showBubble();
        }
        if (AutoClickerService.instance != null) {
            AutoClickerService.instance.setTargetsVisible(false);
        }
        boolean pending = prefs().getBoolean(AutoClickerService.KEY_PENDING, false);
        if (pending && isAccessibilityEnabled() && AutoClickerService.instance != null) {
            prefs().edit().putBoolean(AutoClickerService.KEY_PENDING, false).apply();
            startClicking();
        }
    }
}
