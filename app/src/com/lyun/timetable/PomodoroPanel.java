package com.lyun.timetable;

import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ScrollView;
import android.widget.TextView;

/** Cozy-style Pomodoro card embedded in the Daily module. */
public class PomodoroPanel extends ScrollView {

    private final MainActivity host;
    private final PomodoroRingView ring;
    private final TextView timeText;
    private final TextView phaseText;
    private final TextView roundText;
    private final TextView mainButton;
    private final TextView skipButton;
    private final TextView endButton;
    private final TextView musicButton;
    private final TextView playModeButton;
    private final LinearLayout chips;
    private final TextView chipFocus;
    private final TextView chipBreak;
    private final TextView chipCycles;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean attached = false;
    private boolean focusLaunchRequested = false;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!attached) return;
            refresh();
            handler.postDelayed(this, 500);
        }
    };

    public PomodoroPanel(MainActivity host) {
        super(host);
        this.host = host;
        setFillViewport(true);
        setClipToPadding(false);
        setVerticalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setPadding(Ui.dp(host, 14), Ui.dp(host, 8), Ui.dp(host, 14), Ui.dp(host, 18));

        LinearLayout content = new LinearLayout(host);
        content.setOrientation(LinearLayout.VERTICAL);
        addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout card = new LinearLayout(host);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.gradient(0xFF18243A, 0xFF2B4768, Ui.dp(host, 26)));
        card.setPadding(Ui.dp(host, 20), Ui.dp(host, 18), Ui.dp(host, 20), Ui.dp(host, 18));
        card.setElevation(Ui.dp(host, 3));
        content.addView(card);

        LinearLayout top = new LinearLayout(host);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(top);
        LinearLayout topCol = new LinearLayout(host);
        topCol.setOrientation(LinearLayout.VERTICAL);
        top.addView(topCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        topCol.addView(Ui.text(host, "专注空间", 18, 0xFFFFFFFF, true));
        topCol.addView(Ui.text(host, "一次只做一件事", 10.2f, 0x99FFFFFF, false));
        endButton = Ui.text(host, "结束", 11, 0xFFFFC08A, true);
        endButton.setGravity(Gravity.CENTER);
        endButton.setBackground(Ui.ripple(0x22FFC08A, 99, 0x44FFC08A));
        endButton.setPadding(Ui.dp(host, 9), Ui.dp(host, 5), Ui.dp(host, 9), Ui.dp(host, 5));
        endButton.setClickable(true);
        endButton.setOnClickListener(v -> {
            PomodoroManager.finish(host);
            PomodoroMusicPlayer.get().stop();
            refresh();
            Ui.toast(host, "番茄钟已结束");
        });
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(host, 30));
        elp.rightMargin = Ui.dp(host, 8);
        top.addView(endButton, elp);
        View settings = new IconView(host, IconView.Kind.SETTING, 0xCCFFFFFF);
        settings.setPadding(Ui.dp(host, 9), Ui.dp(host, 9), Ui.dp(host, 9), Ui.dp(host, 9));
        settings.setBackground(Ui.ripple(0x22FFFFFF, 99, 0x33FFFFFF));
        settings.setClickable(true);
        settings.setOnClickListener(v -> showSettings());
        top.addView(settings, new LinearLayout.LayoutParams(Ui.dp(host, 38), Ui.dp(host, 38)));

        FrameLayout ringWrap = new FrameLayout(host);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 238));
        rlp.topMargin = Ui.dp(host, 6);
        card.addView(ringWrap, rlp);
        ring = new PomodoroRingView(host);
        FrameLayout.LayoutParams ringLp = new FrameLayout.LayoutParams(
                Ui.dp(host, 216), Ui.dp(host, 216));
        ringLp.gravity = Gravity.CENTER;
        ringWrap.addView(ring, ringLp);

        LinearLayout center = new LinearLayout(host);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams centerLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        centerLp.gravity = Gravity.CENTER;
        ringWrap.addView(center, centerLp);
        phaseText = Ui.text(host, "准备开始", 10.5f, 0xCCFFFFFF, true);
        phaseText.setLetterSpacing(0.08f);
        phaseText.setGravity(Gravity.CENTER);
        center.addView(phaseText);
        timeText = Ui.text(host, "25:00", 45, 0xFFFFFFFF, true);
        timeText.setGravity(Gravity.CENTER);
        timeText.setTypeface(android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL));
        center.addView(timeText);
        roundText = Ui.text(host, "", 10.5f, 0x99FFFFFF, false);
        roundText.setGravity(Gravity.CENTER);
        center.addView(roundText);

        LinearLayout controls = new LinearLayout(host);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(host, 2);
        card.addView(controls, clp);

        View reset = new IconView(host, IconView.Kind.REFRESH, 0xCCFFFFFF);
        reset.setPadding(Ui.dp(host, 11), Ui.dp(host, 11), Ui.dp(host, 11), Ui.dp(host, 11));
        reset.setBackground(Ui.ripple(0x22FFFFFF, 99, 0x33FFFFFF));
        reset.setClickable(true);
        reset.setOnClickListener(v -> confirmReset());
        controls.addView(reset, new LinearLayout.LayoutParams(Ui.dp(host, 46), Ui.dp(host, 46)));

        mainButton = Ui.text(host, "开始专注", 15, 0xFF1B2B42, true);
        mainButton.setGravity(Gravity.CENTER);
        mainButton.setBackground(Ui.ripple(0xFFFFC08A, Ui.dp(host, 99), 0x55FFFFFF));
        mainButton.setClickable(true);
        mainButton.setOnClickListener(v -> toggleTimer());
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(0,
                Ui.dp(host, 50), 1f);
        mlp.leftMargin = Ui.dp(host, 10);
        mlp.rightMargin = Ui.dp(host, 10);
        controls.addView(mainButton, mlp);

        skipButton = Ui.text(host, "跳过", 11.5f, 0xCCFFFFFF, true);
        skipButton.setGravity(Gravity.CENTER);
        skipButton.setBackground(Ui.ripple(0x22FFFFFF, 99, 0x33FFFFFF));
        skipButton.setClickable(true);
        skipButton.setOnClickListener(v -> confirmSkip());
        controls.addView(skipButton, new LinearLayout.LayoutParams(Ui.dp(host, 56), Ui.dp(host, 46)));

        chips = new LinearLayout(host);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER);
        chips.setPadding(0, Ui.dp(host, 14), 0, 0);
        card.addView(chips);
        chipFocus = chip("专注", this::showSettings);
        chipBreak = chip("休息", this::showSettings);
        chipCycles = chip("轮", this::showSettings);
        chips.addView(chipFocus);
        chips.addView(chipBreak);
        chips.addView(chipCycles);

        TextView hint = Ui.text(host, "专注阶段会进入锁定的全屏界面；阶段结束发送通知", 9.8f, 0x88FFFFFF, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, Ui.dp(host, 12), 0, 0);
        card.addView(hint);

        musicButton = Ui.text(host, "网易云音乐 · 选择歌单", 10.5f, 0xE6FFFFFF, true);
        musicButton.setGravity(Gravity.CENTER);
        musicButton.setMaxLines(1);
        musicButton.setEllipsize(android.text.TextUtils.TruncateAt.END);
        musicButton.setBackground(Ui.ripple(0x22FFFFFF, 99, 0x33FFFFFF));
        musicButton.setPadding(Ui.dp(host, 12), Ui.dp(host, 9), Ui.dp(host, 12), Ui.dp(host, 9));
        musicButton.setClickable(true);
        musicButton.setOnClickListener(v -> NetEaseMusicActivity.start(host));
        LinearLayout.LayoutParams mbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mbLp.topMargin = Ui.dp(host, 12);
        card.addView(musicButton, mbLp);

        playModeButton = Ui.text(host, "播放顺序：顺序播放", 10.2f, 0xCCFFFFFF, true);
        playModeButton.setGravity(Gravity.CENTER);
        playModeButton.setPadding(Ui.dp(host, 12), Ui.dp(host, 7), Ui.dp(host, 12), Ui.dp(host, 7));
        playModeButton.setClickable(true);
        playModeButton.setOnClickListener(v -> choosePlayMode());
        LinearLayout.LayoutParams pmlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pmlp.topMargin = Ui.dp(host, 6);
        card.addView(playModeButton, pmlp);

        refresh();
    }

    private void toggleTimer() {
        PomodoroManager.State s = PomodoroManager.read(host);
        if (s.running) {
            PomodoroManager.pause(host);
        } else {
            PomodoroManager.start(host);
            PomodoroManager.State next = PomodoroManager.read(host);
            if ("focus".equals(next.phase) && next.running) {
                focusLaunchRequested = true;
                PomodoroFocusActivity.start(host);
            }
        }
        refresh();
    }

    private void confirmReset() {
        PomodoroManager.State s = PomodoroManager.read(host);
        if (!s.running && "idle".equals(s.phase)) {
            PomodoroManager.reset(host);
            refresh();
            return;
        }
        new AlertDialog.Builder(host)
                .setTitle("重置番茄钟？")
                .setMessage("当前计时进度会清空。")
                .setNegativeButton("取消", null)
                .setPositiveButton("重置", (d, w) -> {
                    PomodoroManager.reset(host);
                    refresh();
                }).show();
    }

    private void confirmSkip() {
        PomodoroManager.State s = PomodoroManager.read(host);
        if (!"focus".equals(s.phase) && !"break".equals(s.phase)) {
            Ui.toast(host, "当前没有进行中的阶段");
            return;
        }
        new AlertDialog.Builder(host)
                .setTitle("跳过当前阶段？")
                .setMessage("会直接进入下一阶段。")
                .setNegativeButton("取消", null)
                .setPositiveButton("跳过", (d, w) -> {
                    PomodoroManager.skip(host);
                    refresh();
                }).show();
    }

    private void choosePlayMode() {
        int checked = PomodoroMusicPlayer.getMode(host);
        new AlertDialog.Builder(host)
                .setTitle("播放顺序")
                .setSingleChoiceItems(PomodoroMusicPlayer.MODE_LABELS, checked, (d, which) -> {
                    PomodoroMusicPlayer.setMode(host, which);
                    d.dismiss();
                    refresh();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showSettings() {
        PomodoroManager.State s = PomodoroManager.read(host);
        if (s.running) {
            Ui.toast(host, "请先暂停或重置，再修改番茄钟时长");
            return;
        }
        NumberPicker focus = new NumberPicker(host);
        focus.setMinValue(1);
        focus.setMaxValue(120);
        focus.setValue(s.focusMinutes);
        NumberPicker rest = new NumberPicker(host);
        rest.setMinValue(1);
        rest.setMaxValue(60);
        rest.setValue(s.breakMinutes);
        NumberPicker cycles = new NumberPicker(host);
        cycles.setMinValue(1);
        cycles.setMaxValue(12);
        cycles.setValue(s.cycles);

        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(host, 20), Ui.dp(host, 8), Ui.dp(host, 20), 0);
        box.addView(Ui.text(host, "专注时长（分钟）", 11.5f, Ui.MUTED, true));
        box.addView(focus, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 96)));
        box.addView(Ui.text(host, "休息时长（分钟）", 11.5f, Ui.MUTED, true));
        box.addView(rest, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 96)));
        box.addView(Ui.text(host, "循环轮数", 11.5f, Ui.MUTED, true));
        box.addView(cycles, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 96)));

        new AlertDialog.Builder(host)
                .setTitle("番茄钟设置")
                .setView(box)
                .setNegativeButton("取消", null)
                .setPositiveButton("保存", (d, w) -> {
                    boolean ok = PomodoroManager.configure(host,
                            focus.getValue(), rest.getValue(), cycles.getValue());
                    refresh();
                    if (!ok) Ui.toast(host, "正在计时，暂时无法修改");
                }).show();
    }

    public void refresh() {
        PomodoroManager.reconcile(host);
        PomodoroManager.State s = PomodoroManager.read(host);
        if (isShown() && "focus".equals(s.phase) && s.running && !focusLaunchRequested) {
            focusLaunchRequested = true;
            PomodoroFocusActivity.start(host);
        } else if (!"focus".equals(s.phase)) {
            focusLaunchRequested = false;
        }
        long remain = s.remaining();
        timeText.setText(format(remain));
        phaseText.setText(s.phaseLabel());
        if ("focus".equals(s.phase)) {
            ring.setRingColor(0xFFFFB27A);
            roundText.setText("第 " + Math.min(s.cycles, s.completed + 1) + " / " + s.cycles + " 轮");
        } else if ("break".equals(s.phase)) {
            ring.setRingColor(0xFF7DD3B0);
            roundText.setText("已完成 " + s.completed + " / " + s.cycles + " 轮");
        } else if ("done".equals(s.phase)) {
            ring.setRingColor(0xFF7DD3B0);
            roundText.setText("全部完成 · " + s.completed + " 轮");
        } else {
            ring.setRingColor(0xFFFFB27A);
            roundText.setText("第 1 / " + s.cycles + " 轮");
        }
        long total = Math.max(1L, s.phaseTotalMs());
        float progress = 1f - (float) remain / (float) total;
        ring.setProgress(progress);
        if (s.running) {
            mainButton.setText("暂停");
            mainButton.setBackground(Ui.round(0xFFFFC08A, Ui.dp(host, 99)));
        } else if ("done".equals(s.phase)) {
            mainButton.setText("再来一轮");
            mainButton.setBackground(Ui.round(0xFF7DD3B0, Ui.dp(host, 99)));
        } else if ("focus".equals(s.phase) || "break".equals(s.phase)) {
            mainButton.setText("继续");
            mainButton.setBackground(Ui.round(0xFFFFC08A, Ui.dp(host, 99)));
        } else {
            mainButton.setText("开始专注");
            mainButton.setBackground(Ui.round(0xFFFFC08A, Ui.dp(host, 99)));
        }
        skipButton.setVisibility(
                ("focus".equals(s.phase) || "break".equals(s.phase)) ? View.VISIBLE : View.INVISIBLE);
        chipFocus.setText("专注 " + s.focusMinutes + " 分");
        chipBreak.setText("休息 " + s.breakMinutes + " 分");
        chipCycles.setText(s.cycles + " 轮");
        endButton.setVisibility(("focus".equals(s.phase) || "break".equals(s.phase))
                ? View.VISIBLE : View.INVISIBLE);
        String selectedSong = NetEaseMusicRepository.selectedName(host);
        String startSong = NetEaseMusicRepository.selectedStartName(host);
        musicButton.setText(selectedSong.isEmpty()
                ? "网易云音乐 · 选择歌单/搜索歌曲"
                : "网易云音乐 · " + selectedSong
                    + (startSong.isEmpty() ? "" : " · 从《" + startSong + "》开始"));
        playModeButton.setText("播放顺序：" + PomodoroMusicPlayer.modeName(host));
        setKeepScreenOn(s.running);
    }

    private TextView chip(String text, Runnable click) {
        TextView chip = Ui.text(host, text, 9.8f, 0xE6FFFFFF, true);
        chip.setGravity(Gravity.CENTER);
        chip.setBackground(Ui.ripple(0x22FFFFFF, 99, 0x33FFFFFF));
        chip.setPadding(Ui.dp(host, 10), Ui.dp(host, 5), Ui.dp(host, 10), Ui.dp(host, 5));
        chip.setClickable(true);
        chip.setOnClickListener(v -> click.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(host, 4);
        lp.rightMargin = Ui.dp(host, 4);
        chip.setLayoutParams(lp);
        return chip;
    }

    private String format(long ms) {
        long total = Math.max(0, (ms + 999) / 1000);
        long h = total / 3600;
        long m = (total % 3600) / 60;
        long s = total % 60;
        if (h > 0) return String.format(java.util.Locale.ROOT, "%d:%02d:%02d", h, m, s);
        return String.format(java.util.Locale.ROOT, "%02d:%02d", m, s);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = isShown();
        handler.removeCallbacks(ticker);
        if (attached) handler.post(ticker);
    }

    @Override
    protected void onDetachedFromWindow() {
        attached = false;
        handler.removeCallbacksAndMessages(null);
        super.onDetachedFromWindow();
    }

    public void onShown() {
        attached = true;
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    public void onHidden() {
        handler.removeCallbacks(ticker);
        setKeepScreenOn(false);
    }
}
