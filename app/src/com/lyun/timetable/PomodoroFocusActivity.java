package com.lyun.timetable;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * Locked full-screen focus screen. Back is blocked and, when the device allows
 * screen pinning, the app task is pinned until the user ends the session.
 */
public class PomodoroFocusActivity extends Activity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private PomodoroRingView ring;
    private TextView timeText;
    private TextView roundText;
    private TextView pauseButton;
    private TextView musicText;
    private TextView modeText;
    private TextView musicButton;
    private TextView nextButton;
    private TextView musicPickButton;
    private static final int REQ_MUSIC = 730;
    private boolean pinned = false;
    private boolean startedMusic = false;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            refresh();
            handler.postDelayed(this, 500);
        }
    };

    public static void start(Activity activity) {
        activity.startActivity(new Intent(activity, PomodoroFocusActivity.class));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        Ui.setStatusBar(this, 0xFF0D1525, false);
        hideSystemUi();
        buildUi();
        try {
            startLockTask();
            pinned = true;
        } catch (Exception ignored) {
        }
        List<NetEaseMusicRepository.Track> tracks = NetEaseMusicRepository.selectedTracks(this);
        if (!tracks.isEmpty()) {
            PomodoroMusicPlayer player = PomodoroMusicPlayer.get();
            player.setListener(this::refreshMusic);
            player.play(this, tracks, NetEaseMusicRepository.selectedStartIndex(this));
            startedMusic = true;
        }
        refresh();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(Ui.dp(this, 26), Ui.dp(this, 34), Ui.dp(this, 26), Ui.dp(this, 28));
        root.setBackground(Ui.gradient(0xFF0D1525, 0xFF213A56, 0));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(top, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        top.addView(titleCol, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        titleCol.addView(Ui.text(this, "专注模式", 18, 0xFFFFFFFF, true));
        titleCol.addView(Ui.text(this, "界面已锁定 · 结束专注后才能离开", 10.2f, 0x99FFFFFF, false));
        TextView lock = Ui.text(this, "LOCKED", 9, 0xFFFFC08A, true);
        lock.setLetterSpacing(0.12f);
        lock.setGravity(Gravity.CENTER);
        lock.setBackground(Ui.round(0x22FFC08A, 99));
        lock.setPadding(Ui.dp(this, 9), Ui.dp(this, 5), Ui.dp(this, 9), Ui.dp(this, 5));
        top.addView(lock);

        FrameLayout ringWrap = new FrameLayout(this);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 300));
        rlp.topMargin = Ui.dp(this, 18);
        root.addView(ringWrap, rlp);
        ring = new PomodoroRingView(this);
        FrameLayout.LayoutParams ringLp = new FrameLayout.LayoutParams(
                Ui.dp(this, 270), Ui.dp(this, 270));
        ringLp.gravity = Gravity.CENTER;
        ringWrap.addView(ring, ringLp);

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.CENTER;
        ringWrap.addView(center, clp);
        TextView phase = Ui.text(this, "专注中", 11, 0xCCFFFFFF, true);
        phase.setLetterSpacing(0.12f);
        center.addView(phase);
        timeText = Ui.text(this, "25:00", 57, 0xFFFFFFFF, true);
        timeText.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        center.addView(timeText);
        roundText = Ui.text(this, "", 10.5f, 0x99FFFFFF, false);
        center.addView(roundText);

        musicText = Ui.text(this, "专注时播放网易云歌单", 10.2f, 0x99FFFFFF, false);
        musicText.setGravity(Gravity.CENTER);
        musicText.setMaxLines(1);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = Ui.dp(this, 12);
        root.addView(musicText, mlp);

        modeText = Ui.text(this, "播放顺序：顺序播放", 9.8f, 0x99FFFFFF, true);
        modeText.setGravity(Gravity.CENTER);
        modeText.setClickable(true);
        modeText.setOnClickListener(v -> {
            int next = (PomodoroMusicPlayer.getMode(this) + 1) % 4;
            PomodoroMusicPlayer.setMode(this, next);
            refreshMusic();
        });
        root.addView(modeText);

        LinearLayout secondary = new LinearLayout(this);
        secondary.setOrientation(LinearLayout.HORIZONTAL);
        secondary.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 18);
        root.addView(secondary, slp);

        pauseButton = smallButton("暂停");
        pauseButton.setOnClickListener(v -> togglePause());
        secondary.addView(pauseButton, new LinearLayout.LayoutParams(
                0, Ui.dp(this, 44), 1f));

        musicButton = smallButton("音乐");
        musicButton.setOnClickListener(v -> {
            PomodoroMusicPlayer.get().toggle(this);
            refreshMusic();
        });
        LinearLayout.LayoutParams mlp2 = new LinearLayout.LayoutParams(
                0, Ui.dp(this, 44), 1f);
        mlp2.leftMargin = Ui.dp(this, 7);
        secondary.addView(musicButton, mlp2);

        nextButton = smallButton("下一首");
        nextButton.setOnClickListener(v -> {
            PomodoroMusicPlayer.get().next(this);
            refreshMusic();
        });
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                0, Ui.dp(this, 44), 1f);
        nlp.leftMargin = Ui.dp(this, 7);
        secondary.addView(nextButton, nlp);

        musicPickButton = smallButton("选歌");
        musicPickButton.setOnClickListener(v ->
                NetEaseMusicActivity.startForResult(this, REQ_MUSIC));
        LinearLayout.LayoutParams pmlp = new LinearLayout.LayoutParams(
                0, Ui.dp(this, 44), 1f);
        pmlp.leftMargin = Ui.dp(this, 7);
        secondary.addView(musicPickButton, pmlp);

        TextView end = Ui.text(this, "结束专注", 15, 0xFF2A1A18, true);
        end.setGravity(Gravity.CENTER);
        end.setBackground(Ui.ripple(0xFFFFB38A, Ui.dp(this, 16), 0x55FFFFFF));
        end.setClickable(true);
        end.setOnClickListener(v -> endFocus());
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 54));
        elp.topMargin = Ui.dp(this, 26);
        root.addView(end, elp);

        TextView hint = Ui.text(this, "一键结束会直接回到日常；专注期间不能切换页面", 9.8f, 0x77FFFFFF, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, Ui.dp(this, 12), 0, 0);
        root.addView(hint);

        setContentView(root);
        refreshMusic();
    }

    private TextView smallButton(String text) {
        TextView v = Ui.text(this, text, 11.5f, 0xE6FFFFFF, true);
        v.setGravity(Gravity.CENTER);
        v.setBackground(Ui.ripple(0x22FFFFFF, 99, 0x33FFFFFF));
        v.setClickable(true);
        return v;
    }

    private void togglePause() {
        PomodoroManager.State s = PomodoroManager.read(this);
        if (s.running) {
            PomodoroManager.pause(this);
            PomodoroMusicPlayer.get().pause();
        } else {
            PomodoroManager.start(this);
            if (startedMusic) PomodoroMusicPlayer.get().toggle(this);
        }
        refresh();
    }

    private void endFocus() {
        PomodoroManager.finish(this);
        finish();
    }

    private void refresh() {
        PomodoroManager.reconcile(this);
        PomodoroManager.State s = PomodoroManager.read(this);
        if (!"focus".equals(s.phase)) {
            finish();
            return;
        }
        long remain = s.remaining();
        timeText.setText(format(remain));
        roundText.setText("第 " + Math.min(s.cycles, s.completed + 1) + " / " + s.cycles + " 轮");
        long total = Math.max(1L, s.phaseTotalMs());
        ring.setRingColor(0xFFFFB27A);
        ring.setProgress(1f - (float) remain / (float) total);
        pauseButton.setText(s.running ? "暂停" : "继续");
        refreshMusic();
    }

    private void refreshMusic() {
        if (musicText == null || musicButton == null || nextButton == null) return;
        if (modeText != null) {
            modeText.setText("播放顺序：" + PomodoroMusicPlayer.modeName(this) + "（点击切换）");
        }
        PomodoroMusicPlayer player = PomodoroMusicPlayer.get();
        if (!player.hasTracks()) {
            musicText.setText("未选择歌曲或歌单 · 点“选歌”直接选择");
            musicButton.setVisibility(View.GONE);
            nextButton.setVisibility(View.GONE);
        } else {
            musicText.setText(player.isPreparing() ? "正在缓存/加载歌曲…"
                    : player.isPlaying() ? "♪ " + player.currentTitle()
                    : "已暂停 · " + player.currentTitle());
            musicButton.setVisibility(View.VISIBLE);
            nextButton.setVisibility(View.VISIBLE);
            musicButton.setText(player.isPlaying() ? "暂停音乐" : "播放音乐");
        }
        if (musicPickButton != null) musicPickButton.setVisibility(View.VISIBLE);
    }

    private void loadSelectedMusicAndPlay() {
        List<NetEaseMusicRepository.Track> tracks = NetEaseMusicRepository.selectedTracks(this);
        if (tracks.isEmpty()) return;
        PomodoroMusicPlayer player = PomodoroMusicPlayer.get();
        player.setListener(this::refreshMusic);
        player.stop();
        player.play(this, tracks, NetEaseMusicRepository.selectedStartIndex(this));
        startedMusic = true;
        refreshMusic();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_MUSIC && resultCode == RESULT_OK) {
            loadSelectedMusicAndPlay();
        }
    }

    private String format(long ms) {
        long total = Math.max(0, (ms + 999) / 1000);
        long h = total / 3600;
        long m = (total % 3600) / 60;
        long s = total % 60;
        if (h > 0) return String.format(java.util.Locale.ROOT, "%d:%02d:%02d", h, m, s);
        return String.format(java.util.Locale.ROOT, "%02d:%02d", m, s);
    }

    private void hideSystemUi() {
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController c = getWindow().getInsetsController();
            if (c != null) {
                c.hide(WindowInsets.Type.systemBars());
                c.setSystemBarsBehavior(
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            }
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) hideSystemUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        hideSystemUi();
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(ticker);
        super.onPause();
    }

    @Override
    public void onBackPressed() {
        Ui.toast(this, "专注中不能返回，点“结束专注”退出");
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        PomodoroMusicPlayer.get().stop();
        PomodoroMusicPlayer.get().setListener(null);
        if (pinned) {
            try {
                stopLockTask();
            } catch (Exception ignored) {
            }
        }
        super.onDestroy();
    }
}
