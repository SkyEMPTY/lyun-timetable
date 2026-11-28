package com.lyun.timetable;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.util.DisplayMetrics;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Accessibility-based multi-point auto clicker with a draggable bubble. */
public class AutoClickerService extends AccessibilityService {

    public static final String PREFS = "auto_clicker";
    public static final String KEY_POINTS = "points";
    public static final String KEY_INTERVAL = "interval";
    public static final String KEY_DURATION = "duration";
    public static final String KEY_LOOPS = "loops";
    public static final String KEY_RANDOM = "random_radius";
    public static final String KEY_MULTI = "multi_finger";
    public static final String KEY_BUBBLE_SIZE = "bubble_size";
    public static final String KEY_BUBBLE_ALPHA = "bubble_alpha";
    public static final String KEY_BUBBLE_ENABLED = "bubble_enabled";
    public static final String KEY_BUBBLE_X = "bubble_x";
    public static final String KEY_BUBBLE_Y = "bubble_y";
    public static final String KEY_PENDING = "pending_start";
    public static final String ACTION_START = "com.lyun.timetable.CLICKER_START";
    public static final String ACTION_STOP = "com.lyun.timetable.CLICKER_STOP";

    public static AutoClickerService instance;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<int[]> points = new ArrayList<>();
    private int interval = 120;
    private int duration = 80;
    private int maxLoops;
    private int completedLoops;
    private int randomRadius;
    private boolean multiFinger;
    private boolean multiFingerEnabled;
    private int index;
    private boolean running;
    private final java.util.Random random = new java.util.Random();
    private Runnable timedStart;
    private WindowManager windowManager;
    private TextView bubble;
    private WindowManager.LayoutParams bubbleParams;
    private LinearLayout bubblePanel;
    private final List<TextView> targetMarkers = new ArrayList<>();
    private boolean targetsVisible = true;
    private WindowManager.LayoutParams panelParams;
    private TextView startAction;
    private boolean panelOpen;
    private long lastDeleteTap;
    private int bubbleSize = 48;
    private int bubbleAlpha = 90;
    private boolean bubbleEnabled = true;
    private int bubbleX = -1;
    private int bubbleY = -1;

    private final Runnable clickTask = new Runnable() {
        @Override
        public void run() {
            if (!running || points.isEmpty()) return;
            int[] p = points.get(index % points.size());
            index++;
            int type = p.length > 2 ? p[2] : 0;
            int count = p.length > 4 && p[4] > 0 ? p[4] : 1;
            int clickGap = p.length > 5 && p[5] > 0 ? p[5] : 80;
            int press = p.length > 6 && p[6] > 0 ? p[6] : duration;
            int targetRandom = p.length > 7 && p[7] > 0 ? p[7] : randomRadius;
            if (multiFingerEnabled) {
                performMultiClick(duration);
            } else if (type == 4) {
                performGlobalAction(GLOBAL_ACTION_BACK);
            } else if (type == 2) {
                performClick(p[0], p[1], Math.max(500, press));
            } else {
                performRepeatedClick(p[0], p[1], type == 1 ? Math.max(2, count) : count,
                        clickGap, press, targetRandom);
            }
            if (index >= points.size()) {
                index = 0;
                completedLoops++;
                if (maxLoops > 0 && completedLoops >= maxLoops) {
                    stopClicking();
                    return;
                }
            }
            int pressWait = p.length > 6 && p[6] > 0 ? p[6] : duration;
            int wait = Math.max(interval, pressWait + 50);
            if (p.length > 3 && p[3] > wait) wait = p[3];
            handler.postDelayed(this, wait);
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        loadConfig();
        showBubble();
        refreshTargets();
    }

    public void setTargetsVisible(boolean visible) {
        targetsVisible = visible;
        refreshTargets();
    }

    private void removeTargetMarkers() {
        if (windowManager == null) return;
        for (TextView marker : targetMarkers) {
            try {
                windowManager.removeView(marker);
            } catch (Exception ignored) {
            }
        }
        targetMarkers.clear();
    }

    private void setTargetsTouchable(boolean touchable) {
        if (windowManager == null) return;
        for (TextView marker : targetMarkers) {
            WindowManager.LayoutParams lp =
                    (WindowManager.LayoutParams) marker.getLayoutParams();
            if (lp == null) continue;
            if (touchable) {
                lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            } else {
                lp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            }
            try {
                windowManager.updateViewLayout(marker, lp);
            } catch (Exception ignored) {
            }
        }
    }

    public void refreshTargets() {
        if (windowManager == null) {
            windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        }
        for (TextView marker : targetMarkers) {
            try {
                windowManager.removeView(marker);
            } catch (Exception ignored) {
            }
        }
        targetMarkers.clear();
        if (windowManager == null || !targetsVisible) return;
        loadConfig();
        for (int i = 0; i < points.size(); i++) {
            final int index = i;
            final int[] p = points.get(i);
            TextView marker = new TextView(this);
            marker.setText(String.valueOf(i + 1));
            marker.setTextSize(11);
            marker.setTextColor(Color.WHITE);
            marker.setGravity(Gravity.CENTER);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xEEEA7A2E);
            bg.setCornerRadius(99);
            bg.setStroke(Ui.dp(this, 2), 0xFFFFFFFF);
            marker.setBackground(bg);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    Ui.dp(this, 32), Ui.dp(this, 32),
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                            | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.START;
            lp.x = Math.max(0, p[0] - Ui.dp(this, 16));
            lp.y = Math.max(0, p[1] - Ui.dp(this, 16));
            marker.setOnTouchListener(new View.OnTouchListener() {
                float downX;
                float downY;
                int startX;
                int startY;
                boolean moved;

                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    switch (event.getActionMasked()) {
                        case MotionEvent.ACTION_DOWN:
                            downX = event.getRawX();
                            downY = event.getRawY();
                            startX = lp.x;
                            startY = lp.y;
                            moved = false;
                            return true;
                        case MotionEvent.ACTION_MOVE:
                            int dx = (int) (event.getRawX() - downX);
                            int dy = (int) (event.getRawY() - downY);
                            if (Math.abs(dx) > Ui.dp(AutoClickerService.this, 6)
                                    || Math.abs(dy) > Ui.dp(AutoClickerService.this, 6)) {
                                moved = true;
                            }
                            lp.x = Math.max(0, startX + dx);
                            lp.y = Math.max(0, startY + dy);
                            windowManager.updateViewLayout(marker, lp);
                            return true;
                        case MotionEvent.ACTION_UP:
                            if (moved) {
                                p[0] = lp.x + Ui.dp(AutoClickerService.this, 16);
                                p[1] = lp.y + Ui.dp(AutoClickerService.this, 16);
                                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                                        .putString(KEY_POINTS, encodePoints(points)).apply();
                            } else {
                                openTarget(index);
                            }
                            return true;
                        default:
                            return false;
                    }
                }
            });
            try {
                windowManager.addView(marker, lp);
                targetMarkers.add(marker);
            } catch (Exception ignored) {
            }
        }
    }

    private void openTarget(int index) {
        try {
            Intent intent = new Intent(this, ClickerActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            intent.putExtra(ClickerActivity.EXTRA_TARGET, index);
            startActivity(intent);
            togglePanel();
        } catch (Exception ignored) {
        }
    }

    private void loadConfig() {
        SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        interval = Math.max(50, sp.getInt(KEY_INTERVAL, 120));
        duration = Math.max(1, Math.min(5000, sp.getInt(KEY_DURATION, 80)));
        maxLoops = Math.max(0, sp.getInt(KEY_LOOPS, 0));
        randomRadius = Math.max(0, Math.min(200, sp.getInt(KEY_RANDOM, 0)));
        multiFinger = sp.getBoolean(KEY_MULTI, false);
        bubbleSize = Math.max(40, Math.min(72, sp.getInt(KEY_BUBBLE_SIZE, 48)));
        bubbleAlpha = Math.max(20, Math.min(100, sp.getInt(KEY_BUBBLE_ALPHA, 90)));
        bubbleEnabled = sp.getBoolean(KEY_BUBBLE_ENABLED, true);
        bubbleX = sp.getInt(KEY_BUBBLE_X, -1);
        bubbleY = sp.getInt(KEY_BUBBLE_Y, -1);
        if (bubbleY == 260) bubbleY = -1;
        multiFingerEnabled = multiFinger;
        points.clear();
        points.addAll(parsePoints(sp.getString(KEY_POINTS, "")));
    }

    public static List<int[]> parsePoints(String raw) {
        List<int[]> result = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return result;
        for (String p : raw.split(";")) {
            String[] xy = p.split(",");
            if (xy.length < 2) continue;
            try {
                int x = Integer.parseInt(xy[0].trim());
                int y = Integer.parseInt(xy[1].trim());
                int type = xy.length > 2 ? Integer.parseInt(xy[2].trim()) : 0;
                int delay = xy.length > 3 ? Integer.parseInt(xy[3].trim()) : 0;
                int count = xy.length > 4 ? Integer.parseInt(xy[4].trim()) : 1;
                int clickGap = xy.length > 5 ? Integer.parseInt(xy[5].trim()) : 80;
                int press = xy.length > 6 ? Integer.parseInt(xy[6].trim()) : 0;
                int randomSize = xy.length > 7 ? Integer.parseInt(xy[7].trim()) : 0;
                if (x >= 0 && y >= 0) {
                    result.add(new int[]{x, y, type, delay, count, clickGap, press, randomSize});
                }
            } catch (Exception ignored) {
            }
        }
        return result;
    }

    public static String encodePoints(List<int[]> list) {
        StringBuilder b = new StringBuilder();
        for (int[] p : list) {
            if (b.length() > 0) b.append(';');
            b.append(p[0]).append(',').append(p[1]).append(',')
                    .append(p.length > 2 ? p[2] : 0).append(',')
                    .append(p.length > 3 ? p[3] : 0).append(',')
                    .append(p.length > 4 ? p[4] : 1).append(',')
                    .append(p.length > 5 ? p[5] : 80).append(',')
                    .append(p.length > 6 ? p[6] : 0).append(',')
                    .append(p.length > 7 ? p[7] : 0);
        }
        return b.toString();
    }

    public void showBubble() {
        if (bubble != null) return;
        if (!bubbleEnabled) return;
        windowManager = (WindowManager) getSystemService(Context.WINDOW_SERVICE);
        if (windowManager == null) return;
        bubble = new TextView(this);
        bubble.setTextSize(15);
        bubble.setTextColor(Color.WHITE);
        bubble.setGravity(Gravity.CENTER);
        bubble.setElevation(8);
        bubbleSize = Math.max(40, Math.min(72, bubbleSize));
        int size = Ui.dp(this, bubbleSize);
        bubbleParams = new WindowManager.LayoutParams(
                size, size,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        bubbleParams.gravity = Gravity.TOP | Gravity.START;
        DisplayMetrics dm = new DisplayMetrics();
        windowManager.getDefaultDisplay().getRealMetrics(dm);
        int screenW = dm.widthPixels;
        bubbleParams.x = bubbleX >= 0 ? bubbleX : screenW - size - Ui.dp(this, 16);
        bubbleParams.y = bubbleY >= 0 ? bubbleY : (int) (dm.heightPixels * 0.72f);
        bubbleParams.x = Math.max(0, Math.min(screenW - size, bubbleParams.x));
        bubble.setAlpha(bubbleAlpha / 100f);
        updateBubbleStyle();
        bubble.setOnTouchListener(new View.OnTouchListener() {
            float downX;
            float downY;
            int startX;
            int startY;
            long downAt;

            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = event.getRawX();
                        downY = event.getRawY();
                        startX = bubbleParams.x;
                        startY = bubbleParams.y;
                        downAt = System.currentTimeMillis();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (panelOpen) togglePanel();
                        int size = bubbleParams.width;
                        int maxX = getResources().getDisplayMetrics().widthPixels - size;
                        int maxY = getResources().getDisplayMetrics().heightPixels - size;
                        bubbleParams.x = Math.max(0, Math.min(maxX,
                                startX + (int) (event.getRawX() - downX)));
                        bubbleParams.y = Math.max(0, Math.min(maxY,
                                startY + (int) (event.getRawY() - downY)));
                        if (windowManager != null && bubble != null) {
                            windowManager.updateViewLayout(bubble, bubbleParams);
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        float dx = event.getRawX() - downX;
                        float dy = event.getRawY() - downY;
                        if (Math.abs(dx) < Ui.dp(AutoClickerService.this, 8)
                                && Math.abs(dy) < Ui.dp(AutoClickerService.this, 8)) {
                            if (System.currentTimeMillis() - downAt > 650) {
                                openSettings();
                            } else {
                                togglePanel();
                            }
                        } else {
                            bubbleX = bubbleParams.x;
                            bubbleY = bubbleParams.y;
                            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                                    .putInt(KEY_BUBBLE_X, bubbleX)
                                    .putInt(KEY_BUBBLE_Y, bubbleY)
                                    .apply();
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });
        try {
            windowManager.addView(bubble, bubbleParams);
        } catch (Exception e) {
            bubble = null;
        }
    }

    public void applyBubbleSettings() {
        loadConfig();
        if (!bubbleEnabled) {
            if (windowManager != null && bubble != null) {
                try {
                    windowManager.removeView(bubble);
                } catch (Exception ignored) {
                }
            }
            bubble = null;
            return;
        }
        if (bubble == null) {
            showBubble();
            return;
        }
        int size = Ui.dp(this, bubbleSize);
        bubbleParams.width = size;
        bubbleParams.height = size;
        DisplayMetrics dm = new DisplayMetrics();
        windowManager.getDefaultDisplay().getRealMetrics(dm);
        int screenW = dm.widthPixels;
        bubbleParams.x = bubbleX >= 0 ? bubbleX : screenW - size - Ui.dp(this, 16);
        bubbleParams.y = bubbleY >= 0 ? bubbleY : (int) (dm.heightPixels * 0.72f);
        bubbleParams.x = Math.max(0, Math.min(screenW - size, bubbleParams.x));
        bubble.setAlpha(bubbleAlpha / 100f);
        updateBubbleStyle();
        if (windowManager != null) {
            windowManager.updateViewLayout(bubble, bubbleParams);
        }
    }

    public void resetBubblePosition() {
        bubbleX = -1;
        bubbleY = -1;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putInt(KEY_BUBBLE_X, bubbleX)
                .putInt(KEY_BUBBLE_Y, bubbleY)
                .apply();
        if (bubble != null && windowManager != null) {
            bubbleParams.x = getResources().getDisplayMetrics().widthPixels
                    - bubbleParams.width - Ui.dp(this, 16);
            bubbleParams.y = (int) (getResources().getDisplayMetrics().heightPixels * 0.72f);
            windowManager.updateViewLayout(bubble, bubbleParams);
        }
    }

    private void updateBubbleStyle() {
        if (startAction != null) startAction.setText(running ? "停止" : "启动");
        if (bubble == null) return;
        bubble.setText(running ? "停" : "连");
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(running ? 0xEE3E8E6A : 0xEE3F63D8);
        bg.setCornerRadius(99);
        bubble.setBackground(bg);
        bubble.setAlpha(bubbleAlpha / 100f);
    }

    private void openSettings() {
        try {
            Intent intent = new Intent(this, ClickerActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
        } catch (Exception ignored) {
        }
    }

    private void openPick() {
        try {
            Intent intent = new Intent(this, ClickerActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            intent.putExtra(ClickerActivity.EXTRA_PICK, true);
            startActivity(intent);
            togglePanel();
        } catch (Exception ignored) {
        }
    }

    private void closeClicker() {
        stopClicking();
        if (panelOpen) togglePanel();
        removeTargetMarkers();
        if (windowManager != null && bubble != null) {
            try {
                windowManager.removeView(bubble);
            } catch (Exception ignored) {
            }
        }
        bubble = null;
    }

    private void togglePanel() {
        if (windowManager == null) return;
        if (panelOpen) {
            if (bubblePanel != null) {
                try {
                    windowManager.removeView(bubblePanel);
                } catch (Exception ignored) {
                }
            }
            panelOpen = false;
            return;
        }
        ensurePanel();
        if (bubblePanel == null) return;
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int screenH = getResources().getDisplayMetrics().heightPixels;
        int panelW = Ui.dp(this, 116);
        panelParams.x = Math.max(0, Math.min(screenW - panelW,
                bubbleParams.x - panelW - Ui.dp(this, 8)));
        panelParams.y = Math.max(0, Math.min(screenH - Ui.dp(this, 330),
                bubbleParams.y));
        try {
            windowManager.addView(bubblePanel, panelParams);
            panelOpen = true;
        } catch (Exception ignored) {
            bubblePanel = null;
        }
    }

    private void ensurePanel() {
        if (bubblePanel != null) return;
        bubblePanel = new LinearLayout(this);
        bubblePanel.setOrientation(LinearLayout.VERTICAL);
        bubblePanel.setPadding(Ui.dp(this, 6), Ui.dp(this, 8),
                Ui.dp(this, 6), Ui.dp(this, 8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xEE111827);
        bg.setCornerRadius(Ui.dp(this, 14));
        bubblePanel.setBackground(bg);
        bubblePanel.setElevation(8);

        startAction = action(running ? "停止" : "启动", 0xFF3F63D8);
        startAction.setOnClickListener(v -> {
            toggle();
            startAction.setText(running ? "停止" : "启动");
        });
        bubblePanel.addView(startAction);
        TextView add = action("＋ 准星", 0xFF374151);
        add.setOnClickListener(v -> openPick());
        bubblePanel.addView(add);
        TextView delete = action("删点", 0xFF374151);
        delete.setOnClickListener(v -> {
            long now = System.currentTimeMillis();
            if (now - lastDeleteTap > 2000) {
                lastDeleteTap = now;
                android.widget.Toast.makeText(this, "再次点击“删点”确认",
                        android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            lastDeleteTap = 0;
            loadConfig();
            if (!points.isEmpty()) {
                points.remove(points.size() - 1);
                getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                        .putString(KEY_POINTS, encodePoints(points)).apply();
                refreshTargets();
                android.widget.Toast.makeText(this, "已删除最后一个点",
                        android.widget.Toast.LENGTH_SHORT).show();
            }
        });
        bubblePanel.addView(delete);
        TextView settings = action("设置", 0xFF374151);
        settings.setOnClickListener(v -> {
            togglePanel();
            openSettings();
        });
        bubblePanel.addView(settings);
        TextView collapse = action("收起", 0xFF4B5573);
        collapse.setOnClickListener(v -> togglePanel());
        bubblePanel.addView(collapse);
        TextView close = action("关闭", 0xFF7A3030);
        close.setOnClickListener(v -> closeClicker());
        bubblePanel.addView(close);

        panelParams = new WindowManager.LayoutParams(
                Ui.dp(this, 116), WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        panelParams.gravity = Gravity.TOP | Gravity.START;
    }

    private TextView action(String text, int color) {
        TextView button = new TextView(this);
        button.setText(text);
        button.setTextSize(11);
        button.setTextColor(Color.WHITE);
        button.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(Ui.dp(this, 9));
        button.setBackground(bg);
        button.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 36));
        lp.bottomMargin = Ui.dp(this, 5);
        button.setLayoutParams(lp);
        button.setClickable(true);
        return button;
    }

    public boolean isRunning() {
        return running;
    }

    public void startTimed(int seconds) {
        stopClicking();
        loadConfig();
        if (timedStart != null) handler.removeCallbacks(timedStart);
        if (bubble != null) bubble.setText("候");
        timedStart = () -> {
            timedStart = null;
            startClicking(points, interval, duration, maxLoops, randomRadius, multiFinger);
        };
        handler.postDelayed(timedStart, Math.max(0, seconds) * 1000L);
    }

    public void toggle() {
        if (running) {
            stopClicking();
        } else {
            loadConfig();
            startClicking(points, interval, duration, maxLoops, randomRadius, multiFinger);
        }
    }

    public void startClicking(List<int[]> newPoints, int newInterval) {
        startClicking(newPoints, newInterval, duration, maxLoops, randomRadius, multiFinger);
    }

    public void startClicking(List<int[]> newPoints, int newInterval, int newDuration,
                              int newMaxLoops, int newRandomRadius) {
        startClicking(newPoints, newInterval, newDuration, newMaxLoops, newRandomRadius, multiFinger);
    }

    public void startClicking(List<int[]> newPoints, int newInterval, int newDuration,
                              int newMaxLoops, int newRandomRadius, boolean newMultiFinger) {
        if (newPoints == null || newPoints.isEmpty()) return;
        List<int[]> copy = new ArrayList<>();
        for (int[] p : newPoints) copy.add(new int[]{p[0], p[1],
                p.length > 2 ? p[2] : 0, p.length > 3 ? p[3] : 0,
                p.length > 4 ? p[4] : 1, p.length > 5 ? p[5] : 80,
                p.length > 6 ? p[6] : 0, p.length > 7 ? p[7] : 0});
        points.clear();
        points.addAll(copy);
        interval = Math.max(50, Math.min(60_000, newInterval));
        duration = Math.max(1, Math.min(5000, newDuration));
        maxLoops = Math.max(0, newMaxLoops);
        randomRadius = Math.max(0, Math.min(200, newRandomRadius));
        multiFingerEnabled = newMultiFinger;
        index = 0;
        completedLoops = 0;
        running = true;
        if (panelOpen) togglePanel();
        removeTargetMarkers();
        updateBubbleStyle();
        handler.removeCallbacks(clickTask);
        handler.post(clickTask);
    }

    public void stopClicking() {
        running = false;
        if (timedStart != null) {
            handler.removeCallbacks(timedStart);
            timedStart = null;
        }
        handler.removeCallbacks(clickTask);
        refreshTargets();
        updateBubbleStyle();
    }

    private void performClick(int x, int y, int durationMs) {
        Path path = new Path();
        path.moveTo(x, y);
        GestureDescription.StrokeDescription stroke =
                new GestureDescription.StrokeDescription(path, 0, Math.max(1, durationMs));
        GestureDescription gesture = new GestureDescription.Builder()
                .addStroke(stroke).build();
        dispatchGesture(gesture, null, null);
    }

    private void performRepeatedClick(int x, int y, int count, int gap,
                                      int durationMs, int randomSize) {
        GestureDescription.Builder builder = new GestureDescription.Builder();
        for (int i = 0; i < Math.max(1, Math.min(20, count)); i++) {
            int dx = randomSize > 0 ? random.nextInt(randomSize * 2 + 1) - randomSize : 0;
            int dy = randomSize > 0 ? random.nextInt(randomSize * 2 + 1) - randomSize : 0;
            Path path = new Path();
            path.moveTo(x + dx, y + dy);
            builder.addStroke(new GestureDescription.StrokeDescription(path,
                    (long) i * gap, Math.max(1, durationMs)));
        }
        dispatchGesture(builder.build(), null, null);
    }

    private void performMultiClick(int durationMs) {
        if (points.isEmpty()) return;
        GestureDescription.Builder builder = new GestureDescription.Builder();
        for (int[] p : points) {
            int dx = randomRadius > 0 ? random.nextInt(randomRadius * 2 + 1) - randomRadius : 0;
            int dy = randomRadius > 0 ? random.nextInt(randomRadius * 2 + 1) - randomRadius : 0;
            Path path = new Path();
            path.moveTo(p[0] + dx, p[1] + dy);
            builder.addStroke(new GestureDescription.StrokeDescription(
                    path, 0, Math.max(1, durationMs)));
        }
        dispatchGesture(builder.build(), null, null);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
        stopClicking();
    }

    @Override
    public void onDestroy() {
        stopClicking();
        if (windowManager != null && bubble != null) {
            try {
                windowManager.removeView(bubble);
            } catch (Exception ignored) {
            }
        }
        bubble = null;
        instance = null;
        super.onDestroy();
    }
}
