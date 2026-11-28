package com.lyun.timetable;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.util.Log;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.io.File;
import java.io.InputStream;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A small electronic wooden fish; all art is drawn locally. */
public class WoodenFishActivity extends Activity {

    private static final String PREFS = "wooden_fish";

    private TextView countText;
    private TextView meritLabel;
    private boolean meritMode = true;
    private FrameLayout fishWrap;
    private WoodenFishView fish;
    private ImageView deepSeekFish;
    private WebView live2dView;
    private LocalLive2DServer live2dServer;
    private File live2dRoot;
    private FishMoodView moodView;
    private TextView skinButton;
    private TextView hintText;
    private TextView creditText;
    private boolean deepSeekSkin;
    private String outfit;
    private LinearLayout outfitRow;
    private DeepSeekBackdrop backdrop;
    private FrameLayout pageRoot;
    private LinearLayout rootView;
    private android.graphics.drawable.GradientDrawable stageBorder;
    private ImageView customBg;
    private TextView bgButton;
    private TextView resetButton;
    private String bgMode;
    private String walkMode, replyMode;
    private TextView behaviorButton;
    private final java.util.List<TextView> walkChips = new java.util.ArrayList<>();
    private final java.util.List<TextView> replyChips = new java.util.ArrayList<>();
    private android.net.Uri customBgUri;
    private long lastTapAt, downAt;
    private float downX, downY;
    private boolean dragging;
    private TextView comboText;
    private int combo;
    private int lastMood = FishMoodView.CALM;
    private final EmotionSound emotionSound = new EmotionSound();
    private FishVoice fishVoice;
    private long synthUntil;
    private long lastHitAt;
    private final android.os.Handler comboHandler =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable returnHome = () -> {
        if (live2dView != null) {
            live2dView.animate().translationX(0).translationY(0)
                    .setDuration(280).start();
        }
    };
    private final Runnable idleBreath = new Runnable() {
        @Override
        public void run() {
            if (!deepSeekSkin || deepSeekFish == null) return;
            deepSeekFish.animate().scaleX(1.015f).scaleY(1.015f)
                    .setDuration(1200).withEndAction(() -> {
                        if (deepSeekSkin) {
                            deepSeekFish.animate().scaleX(1f).scaleY(1f)
                                    .setDuration(1200).start();
                        }
                    }).start();
            comboHandler.postDelayed(this, 2600);
        }
    };
    private SoundPool soundPool;
    private int soundId;
    private boolean soundLoaded = false;
    private MediaPlayer fallbackSound;
    private final java.util.Random random = new java.util.Random();
    private int count;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        fishVoice = new FishVoice(this);
        meritMode = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean("fish_merit_mode", true);
        count = getSharedPreferences(PREFS, MODE_PRIVATE).getInt("count", 0);
        deepSeekSkin = "deepseek".equals(getSharedPreferences(PREFS, MODE_PRIVATE)
                .getString("skin", "wood"));
        outfit = getSharedPreferences(PREFS, MODE_PRIVATE).getString("outfit", "maid");
        bgMode = getSharedPreferences(PREFS, MODE_PRIVATE).getString("bg_mode", "sea");
        walkMode = getSharedPreferences(PREFS, MODE_PRIVATE).getString("walk_mode", "still");
        replyMode = getSharedPreferences(PREFS, MODE_PRIVATE).getString("reply_mode", "default");
        String savedBg = getSharedPreferences(PREFS, MODE_PRIVATE).getString("bg_uri", null);
        if (savedBg != null) {
            try { customBgUri = android.net.Uri.parse(savedBg); } catch (Exception ignored) {}
        }
        Ui.setStatusBar(this, 0xFF102B27, false);
        Ui.setNavigationBar(this, 0xFF102B27, false);

        FrameLayout page = new FrameLayout(this);
        pageRoot = page;
        page.setBackground(Ui.gradient(0xFF102B27, 0xFF25483D, 0));
        customBg = new ImageView(this);
        customBg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        customBg.setAlpha(0.55f);
        page.addView(customBg, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        backdrop = new DeepSeekBackdrop(this);
        page.addView(backdrop, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout root = new LinearLayout(this);
        rootView = root;
        root.setOrientation(LinearLayout.VERTICAL);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(0, insets.getSystemWindowInsetTop(),
                    0, insets.getSystemWindowInsetBottom());
            return insets;
        });

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        root.addView(bar);
        View back = new IconView(this, IconView.Kind.BACK, 0xFFE8D9B5);
        back.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
        back.setBackground(Ui.ripple(0x22FFFFFF, 99, 0x33FFFFFF));
        back.setClickable(true);
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        LinearLayout tc = new LinearLayout(this);
        tc.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 6);
        bar.addView(tc, tlp);
        tc.addView(Ui.text(this, "电子木鱼", 18, 0xFFF4E6C5, true));
        tc.addView(Ui.text(this, "轻点一下，功德 +1", 9.8f, 0x99F4E6C5, false));
        skinButton = Ui.text(this, "", 9.5f, 0xFFFFD28A, true);
        skinButton.setPadding(Ui.dp(this, 10), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
        skinButton.setBackground(Ui.round(0x33FFFFFF, 99));
        skinButton.setClickable(true);
        skinButton.setOnClickListener(v -> {
            deepSeekSkin = !deepSeekSkin;
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putString("skin", deepSeekSkin ? "deepseek" : "wood").apply();
            applySkin();
        });
        resetButton = Ui.text(this, "清零", 9.2f, 0xFFD8C8A8, true);
        resetButton.setPadding(Ui.dp(this, 9), Ui.dp(this, 7), Ui.dp(this, 9), Ui.dp(this, 7));
        resetButton.setBackground(Ui.round(0x22FFFFFF, 99));
        resetButton.setClickable(true);
        resetButton.setOnClickListener(v -> showResetDialog());
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.rightMargin = Ui.dp(this, 6);
        bar.addView(resetButton, rlp);
        bgButton = Ui.text(this, "背景", 9.2f, 0xFFB8D8E8, true);
        bgButton.setPadding(Ui.dp(this, 9), Ui.dp(this, 7), Ui.dp(this, 9), Ui.dp(this, 7));
        bgButton.setBackground(Ui.round(0x22FFFFFF, 99));
        bgButton.setClickable(true);
        LinearLayout.LayoutParams bglp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bglp.rightMargin = Ui.dp(this, 6);
        bgButton.setOnClickListener(v -> showBackgroundDialog());
        bar.addView(bgButton, bglp);
        bar.addView(skinButton);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(Ui.dp(this, 24), Ui.dp(this, 20), Ui.dp(this, 24), Ui.dp(this, 24));
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        meritLabel = Ui.text(this, "功 德", 12, 0x99F4E6C5, true);
        meritLabel.setLetterSpacing(0.35f);
        meritLabel.setGravity(Gravity.CENTER);
        content.addView(meritLabel);
        countText = Ui.text(this, String.valueOf(count), 52, 0xFFF4E6C5, true);
        countText.setGravity(Gravity.CENTER);
        countText.setTypeface(android.graphics.Typeface.create("sans-serif-light",
                android.graphics.Typeface.NORMAL));
        content.addView(countText);
        comboText = Ui.text(this, "", 9.2f, 0xFFB8C2D8, true);
        comboText.setGravity(Gravity.CENTER);
        comboText.setPadding(Ui.dp(this, 10), Ui.dp(this, 4),
                Ui.dp(this, 10), Ui.dp(this, 4));
        comboText.setBackground(Ui.round(0x1FFFFFFF, 99));
        comboText.setAlpha(0f);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 2);
        content.addView(comboText, clp);
        outfitRow = new LinearLayout(this);
        outfitRow.setOrientation(LinearLayout.HORIZONTAL);
        outfitRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 32));
        olp.topMargin = Ui.dp(this, 4);
        content.addView(outfitRow, olp);
        outfit = "maid";
        behaviorButton = Ui.text(this, "", 9.2f, 0xFFB8D8E8, true);
        behaviorButton.setGravity(Gravity.CENTER);
        behaviorButton.setPadding(Ui.dp(this, 12), Ui.dp(this, 5),
                Ui.dp(this, 12), Ui.dp(this, 5));
        behaviorButton.setBackground(Ui.round(0x1FFFFFFF, 99));
        behaviorButton.setClickable(true);
        behaviorButton.setOnClickListener(v -> showBehaviorDialog());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(this, 4);
        content.addView(behaviorButton, blp);

        fishWrap = new FrameLayout(this);
        content.addView(fishWrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        fish = new WoodenFishView(this);
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                Ui.dp(this, 300), Ui.dp(this, 300));
        flp.gravity = Gravity.CENTER;
        fishWrap.addView(fish, flp);
        fish.setOnClickListener(v -> hit());

        deepSeekFish = new ImageView(this);
        deepSeekFish.setScaleType(ImageView.ScaleType.FIT_CENTER);
        deepSeekFish.setOnClickListener(v -> hit());
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(
                Ui.dp(this, 300), Ui.dp(this, 300));
        dlp.gravity = Gravity.CENTER;
        fishWrap.addView(deepSeekFish, dlp);
        live2dView = new WebView(this);
        live2dView.setBackgroundColor(0x00000000);
        live2dView.getSettings().setJavaScriptEnabled(true);
        live2dView.getSettings().setDomStorageEnabled(true);
        live2dView.setWebChromeClient(new android.webkit.WebChromeClient() {
            @Override
            public boolean onConsoleMessage(android.webkit.ConsoleMessage m) {
                android.util.Log.d("L2D", m.message() + " @" + m.lineNumber());
                return true;
            }
        });
        live2dView.setWebViewClient(new android.webkit.WebViewClient() {
            @Override
            public android.webkit.WebResourceResponse shouldInterceptRequest(
                    WebView view, android.webkit.WebResourceRequest request) {
                String url = request.getUrl().toString();
                String prefix = "https://appassets.androidplatform.net/";
                if (!url.startsWith(prefix)) return null;
                String path = url.substring(prefix.length());
                int q = path.indexOf('?');
                if (q >= 0) path = path.substring(0, q);
                try {
                    File f = new File(live2dRoot, path);
                    boolean ok = f.getCanonicalPath().startsWith(live2dRoot.getCanonicalPath()) && f.isFile();
                    android.util.Log.d("L2D", "serve " + path + " " + ok + " " + f.length());
                    if (!ok) return null;
                    String mime = path.endsWith(".js") ? "text/javascript"
                            : path.endsWith(".json") ? "application/json"
                            : path.endsWith(".png") ? "image/png"
                            : path.endsWith(".html") ? "text/html" : "application/octet-stream";
                    return new android.webkit.WebResourceResponse(mime, "UTF-8",
                            new java.io.FileInputStream(f));
                } catch (Exception e) {
                    return null;
                }
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                android.util.Log.d("L2D", "finished " + url);
                view.postDelayed(() -> {
                    view.evaluateJavascript("window.resizeStage&&window.resizeStage()", null);
                    view.evaluateJavascript("window.setOutfit&&window.setOutfit('" + outfit + "')", null);
                    view.evaluateJavascript("window.setBehavior&&window.setBehavior('"
                            + walkMode + "','" + replyMode + "')", null);
                }, 1200);
                view.postDelayed(() -> view.evaluateJavascript(
                        "document.title+'|c='+document.querySelectorAll('canvas').length"
                        + "+'|gl='+!!document.createElement('canvas').getContext('webgl')"
                        + "+'|sz='+[...document.querySelectorAll('canvas')].map(c=>c.width+'x'+c.height).join(',')",
                        v -> android.util.Log.d("L2D", "title5=" + v)), 5000);
            }

            @Override
            public void onReceivedError(WebView view, int code, String desc, String url) {
                android.util.Log.d("L2D", "error " + code + " " + desc + " " + url);
            }
        });
        try {
            live2dRoot = Live2DWebAssets.ensure(this);
            android.util.Log.d("L2D", "root=" + live2dRoot
                    + " index=" + new File(live2dRoot, "index.html").length()
                    + " model=" + new File(live2dRoot, "whale/model.json").length()
                    + " figure=" + new File(live2dRoot, "whale/figure.js").length());
            live2dView.loadUrl("https://appassets.androidplatform.net/index-" + outfit + ".html");
        } catch (Exception e) {
            android.util.Log.d("Live2D", "assets " + e);
        }
        live2dView.setOnTouchListener((v, e) -> {
            float x = e.getX() / Math.max(1f, v.getWidth());
            float y = e.getY() / Math.max(1f, v.getHeight());
            switch (e.getActionMasked()) {
                case android.view.MotionEvent.ACTION_DOWN:
                    downX = e.getX();
                    downY = e.getY();
                    downAt = System.currentTimeMillis();
                    comboHandler.removeCallbacks(returnHome);
                    live2dView.animate().cancel();
                    dragging = false;
                    live2dView.evaluateJavascript(
                            "window.pointer&&window.pointer('down'," + x + "," + y + ")", null);
                    return true;
                case android.view.MotionEvent.ACTION_MOVE:
                    float dx = e.getX() - downX, dy = e.getY() - downY;
                    if (Math.abs(dx) + Math.abs(dy) > 12) dragging = true;
                    live2dView.evaluateJavascript(
                            "window.pointer&&window.pointer('move'," + x + "," + y + ")", null);
                    return true;
                case android.view.MotionEvent.ACTION_UP:
                    live2dView.evaluateJavascript(
                            "window.pointer&&window.pointer('up'," + x + "," + y + ")", null);
                    if (!dragging) hit();
                    return true;
            }
            return true;
        });
        stageBorder = new android.graphics.drawable.GradientDrawable();
        stageBorder.setColor(0x00000000);
        stageBorder.setStroke(Ui.dp(this, 1), 0x33B8D8E8);
        stageBorder.setCornerRadius(0);
        live2dView.setForeground(null);
        pageRoot.addView(live2dView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ViewGroup clip = fishWrap;
        while (clip != null) {
            clip.setClipChildren(false);
            clip.setClipToPadding(false);
            android.view.ViewParent vp = clip.getParent();
            clip = vp instanceof ViewGroup ? (ViewGroup) vp : null;
        }
        moodView = new FishMoodView(this);
        FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(
                Ui.dp(this, 300), Ui.dp(this, 300));
        mlp.gravity = Gravity.CENTER;
        fishWrap.addView(moodView, mlp);
        try (java.io.InputStream in = getAssets().open("woodfish_deepseek.png")) {
            Bitmap bmp = BitmapFactory.decodeStream(in);
            deepSeekFish.setImageBitmap(bmp);
        } catch (Exception ignored) {
        }

        applySkin();

        page.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(page);
        AudioManager audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (audioManager != null
                && audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) {
            Ui.toast(this, "媒体音量为 0，请在侧边音量键调高“媒体”音量");
        }
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .setLegacyStreamType(AudioManager.STREAM_MUSIC)
                .build();
        soundPool = new SoundPool.Builder()
                .setMaxStreams(8)
                .setAudioAttributes(attrs)
                .build();
        soundPool.setOnLoadCompleteListener((sp, id, status) ->
                soundLoaded = status == 0 && id != 0);
        soundId = soundPool.load(this, R.raw.muyu, 1);
    }

    private void playFallback() {
        try {
            if (fallbackSound != null) {
                fallbackSound.release();
                fallbackSound = null;
            }
            fallbackSound = MediaPlayer.create(this, R.raw.muyu);
            if (fallbackSound == null) return;
            fallbackSound.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setLegacyStreamType(AudioManager.STREAM_MUSIC)
                    .build());
            fallbackSound.setVolume(1f, 1f);
            fallbackSound.setOnCompletionListener(mp -> {
                if (mp == fallbackSound) fallbackSound = null;
                mp.release();
            });
            fallbackSound.start();
        } catch (Exception ignored) {
        }
    }

    private void showResetDialog() {
        new AlertDialog.Builder(this)
                .setTitle("清零功德？")
                .setMessage("只会清空这台设备上的木鱼计数。")
                .setNegativeButton("取消", null)
                .setPositiveButton("清零", (d, w) -> {
                    count = 0;
                    combo = 0;
                    lastMood = FishMoodView.CALM;
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt("count", 0).apply();
                    countText.setText("0");
                    comboText.animate().alpha(0f).setDuration(120).start();
                    if (live2dView != null && deepSeekSkin) {
                        live2dView.evaluateJavascript(
                                "window.setEmotion&&window.setEmotion('neutral')", null);
                    }
                    updateCountColor();
                }).show();
    }

    private void applyBehavior() {
        if (behaviorButton == null) return;
        String walk = "often".equals(walkMode) ? "常走动"
                : "still".equals(walkMode) ? "不乱动" : "多待着";
        String reply = "quiet".equals(replyMode) ? "安静"
                : "active".equals(replyMode) ? "积极"
                : "custom".equals(replyMode) ? "自定义" : "默认";
        behaviorButton.setText("行为与互动 · " + walk + " / " + reply);
        if (deepSeekSkin && live2dView != null) {
            live2dView.evaluateJavascript("window.setBehavior&&window.setBehavior('"
                    + walkMode + "','" + replyMode + "')", null);
        }
    }

    private void showBehaviorDialog() {
        final android.app.Dialog dialog = new android.app.Dialog(this);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(Ui.dp(this, 20), Ui.dp(this, 16), Ui.dp(this, 20), Ui.dp(this, 22));
        panel.setBackground(Ui.round(0xFF122732, 24));
        panel.addView(Ui.text(this, "行为与互动", 17, 0xFFEAF7FF, true));
        TextView close = Ui.text(this, "关闭", 9.5f, 0xFF8FB4C8, false);
        close.setGravity(Gravity.END);
        close.setClickable(true);
        close.setOnClickListener(v -> dialog.dismiss());
        panel.addView(close);

        panel.addView(Ui.text(this, "大肥鱼模式", 10, 0xFF8FB4C8, true));
        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        panel.addView(modeRow);
        addModeChip(modeRow, "木鱼模式", true);
        addModeChip(modeRow, "正常模式", false);
        TextView modeHint = Ui.text(this, "正常模式不计功德，每次点击都会有动作反馈，且不播放语音。",
                9f, 0xFF7FA0B4, false);
        modeHint.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 12));
        panel.addView(modeHint);

        panel.addView(Ui.text(this, "走动", 10, 0xFF8FB4C8, true));
        LinearLayout walkRow = new LinearLayout(this);
        walkRow.setOrientation(LinearLayout.HORIZONTAL);
        panel.addView(walkRow);
        walkChips.clear();
        addBehaviorChip(walkRow, "常走动", "often", true);
        addBehaviorChip(walkRow, "多待着", "calm", true);
        addBehaviorChip(walkRow, "不乱动", "still", true);

        TextView replyLabel = Ui.text(this, "回应模式", 10, 0xFF8FB4C8, true);
        LinearLayout.LayoutParams rllp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rllp.topMargin = Ui.dp(this, 14);
        panel.addView(replyLabel, rllp);
        LinearLayout replyRow = new LinearLayout(this);
        replyRow.setOrientation(LinearLayout.HORIZONTAL);
        panel.addView(replyRow);
        replyChips.clear();
        addBehaviorChip(replyRow, "安静", "quiet", false);
        addBehaviorChip(replyRow, "默认", "default", false);
        addBehaviorChip(replyRow, "积极", "active", false);
        addBehaviorChip(replyRow, "自定义…", "custom", false);

        TextView desc = Ui.text(this, "", 9.5f, 0xFF9FC0D2, false);
        desc.setLineSpacing(Ui.dp(this, 3), 1f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = Ui.dp(this, 12);
        panel.addView(desc, dlp);
        refreshBehaviorChips(desc);
        dialog.setContentView(panel);
        android.view.Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setGravity(Gravity.BOTTOM);
        }
        dialog.show();
        if (w != null) {
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private void addModeChip(LinearLayout row, String label, boolean merit) {
        TextView chip = Ui.text(this, label, 9.8f, 0xFFEAF7FF, true);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(Ui.dp(this, 14), Ui.dp(this, 8),
                Ui.dp(this, 14), Ui.dp(this, 8));
        chip.setTag(merit);
        chip.setBackground(Ui.round(meritMode == merit ? 0xFF2F63E8 : 0x22FFFFFF, 99));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(this, 8);
        chip.setClickable(true);
        chip.setOnClickListener(v -> {
            setMeritMode(merit);
            for (int i = 0; i < row.getChildCount(); i++) {
                View c = row.getChildAt(i);
                boolean m = Boolean.TRUE.equals(c.getTag());
                c.setBackground(Ui.round(meritMode == m ? 0xFF2F63E8 : 0x22FFFFFF, 99));
            }
        });
        row.addView(chip, lp);
    }

    private void setMeritMode(boolean merit) {
        meritMode = merit;
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean("fish_merit_mode", merit).apply();
        applyMeritMode();
    }

    private void applyMeritMode() {
        boolean show = meritMode || !deepSeekSkin;
        if (meritLabel != null) meritLabel.setVisibility(show ? View.VISIBLE : View.GONE);
        if (countText != null) countText.setVisibility(show ? View.VISIBLE : View.GONE);
        if (resetButton != null) resetButton.setVisibility(
                deepSeekSkin && !meritMode ? View.GONE : View.VISIBLE);
        if (comboText != null && !show) comboText.animate().alpha(0f).setDuration(100).start();
    }

    private void addBehaviorChip(LinearLayout row, String label, String id, boolean walk) {
        TextView chip = Ui.text(this, label, 10, 0xFFB8D8E8, true);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(Ui.dp(this, 13), Ui.dp(this, 8),
                Ui.dp(this, 13), Ui.dp(this, 8));
        chip.setTag(id);
        chip.setClickable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dp(this, 6);
        chip.setOnClickListener(v -> {
            if (walk) walkMode = id; else replyMode = id;
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putString("walk_mode", walkMode)
                    .putString("reply_mode", replyMode).apply();
            applyBehavior();
            View parent = (View) v.getParent();
            if (parent instanceof LinearLayout) {
                refreshBehaviorChips(null);
            }
            TextView desc = null;
            for (int i = 0; i < ((ViewGroup) v.getParent().getParent()).getChildCount(); i++) {
                // description is the last TextView in the panel; refresh by walking from the dialog root
            }
            android.view.ViewGroup root = (android.view.ViewGroup) v.getParent().getParent();
            for (int i = 0; i < root.getChildCount(); i++) {
                android.view.View child = root.getChildAt(i);
                if (child instanceof TextView && ((TextView) child).getText().length() > 20) {
                    desc = (TextView) child;
                }
            }
            refreshBehaviorChips(desc);
        });
        row.addView(chip, lp);
        if (walk) walkChips.add(chip); else replyChips.add(chip);
    }

    private void refreshBehaviorChips(TextView desc) {
        for (TextView c : walkChips) {
            boolean on = walkMode.equals(c.getTag());
            c.setBackground(Ui.round(on ? 0x446EC8FF : 0x1AFFFFFF, 99));
            c.setTextColor(on ? 0xFFEAF7FF : 0xFF8FB4C8);
        }
        for (TextView c : replyChips) {
            boolean on = replyMode.equals(c.getTag());
            c.setBackground(Ui.round(on ? 0x446EC8FF : 0x1AFFFFFF, 99));
            c.setTextColor(on ? 0xFFEAF7FF : 0xFF8FB4C8);
        }
        if (desc != null) {
            String d = "often".equals(walkMode) ? "会在画面里常走动。"
                    : "still".equals(walkMode) ? "待在原地，不乱跑。"
                    : "多数时间待着，偶尔走动。";
            d += "quiet".equals(replyMode) ? "\n只有被戳的时候才回应。"
                    : "active".equals(replyMode) ? "\n更频繁地主动换表情和动作。"
                    : "custom".equals(replyMode) ? "\n按当前走动档位自定义互动。"
                    : "\n偶尔自己动一动、换个表情。";
            desc.setText(d);
        }
    }

    private void setEdgeToEdge(boolean on) {
        android.view.Window w = getWindow();
        android.view.View decor = w.getDecorView();
        if (on) {
            w.setNavigationBarColor(0x00000000);
            decor.setSystemUiVisibility(android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
            int id = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
            int nav = id > 0 ? getResources().getDimensionPixelSize(id) : 0;
            if (rootView != null) rootView.setPadding(0, rootView.getPaddingTop(), 0, nav);
        } else {
            decor.setSystemUiVisibility(android.view.View.SYSTEM_UI_FLAG_VISIBLE);
            Ui.setStatusBar(this, 0xFF102B27, false);
            Ui.setNavigationBar(this, 0xFF102B27, false);
            if (rootView != null) rootView.setPadding(0, rootView.getPaddingTop(), 0, 0);
        }
    }

    private void applyBackground() {
        if (pageRoot == null) return;
        boolean edge = deepSeekSkin && "custom".equals(bgMode) && customBgUri != null;
        setEdgeToEdge(edge);
        if (!deepSeekSkin) {
            pageRoot.setBackground(Ui.gradient(0xFF102B27, 0xFF25483D, 0));
            if (backdrop != null) backdrop.setVisibility(View.GONE);
            if (customBg != null) customBg.setVisibility(View.GONE);
            return;
        }
        if ("night".equals(bgMode)) {
            pageRoot.setBackground(Ui.gradient(0xFF040812, 0xFF16243A, 0));
            if (backdrop != null) backdrop.setVisibility(View.GONE);
            if (customBg != null) customBg.setVisibility(View.GONE);
        } else if ("warm".equals(bgMode)) {
            pageRoot.setBackground(Ui.gradient(0xFF20140D, 0xFF402A1A, 0));
            if (backdrop != null) backdrop.setVisibility(View.GONE);
            if (customBg != null) customBg.setVisibility(View.GONE);
        } else if ("custom".equals(bgMode) && customBgUri != null) {
            pageRoot.setBackground(Ui.gradient(0xFF061722, 0xFF0D2E40, 0));
            if (backdrop != null) backdrop.setVisibility(View.GONE);
            if (customBg != null) {
                customBg.setVisibility(View.VISIBLE);
                customBg.setImageURI(customBgUri);
            }
        } else {
            pageRoot.setBackground(Ui.gradient(0xFF061722, 0xFF0D2E40, 0));
            if (backdrop != null) backdrop.setVisibility(View.VISIBLE);
            if (customBg != null) customBg.setVisibility(View.GONE);
        }
    }

    private void showBackgroundDialog() {
        String[] items = {"深海默认", "极夜蓝", "暖光", "从相册选择图片", "恢复深海默认"};
        new AlertDialog.Builder(this)
                .setTitle("大肥鱼背景")
                .setItems(items, (d, which) -> {
                    if (which == 3) {
                        android.content.Intent i = new android.content.Intent(
                                android.content.Intent.ACTION_OPEN_DOCUMENT);
                        i.addCategory(android.content.Intent.CATEGORY_OPENABLE);
                        i.setType("image/*");
                        startActivityForResult(i, 42);
                    } else {
                        bgMode = which == 1 ? "night" : which == 2 ? "warm" : "sea";
                        if (which == 4) {
                            bgMode = "sea";
                            customBgUri = null;
                            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                                    .remove("bg_uri").putString("bg_mode", bgMode).apply();
                        } else {
                            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                                    .putString("bg_mode", bgMode).apply();
                        }
                        applyBackground();
                    }
                })
                .show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == 42 && resultCode == RESULT_OK && data != null && data.getData() != null) {
            customBgUri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(customBgUri,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {
            }
            bgMode = "custom";
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                    .putString("bg_mode", bgMode)
                    .putString("bg_uri", customBgUri.toString()).apply();
            applyBackground();
        }
    }

    private void addOutfitChip(String label, String id) {
        TextView chip = Ui.text(this, label, 9.5f, 0xFFB8C2D8, true);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), 0);
        chip.setTag(id);
        chip.setClickable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.rightMargin = Ui.dp(this, 6);
        chip.setOnClickListener(v -> {
            outfit = id;
            getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString("outfit", outfit).apply();
            applyOutfit();
            if (deepSeekSkin && live2dView != null) {
                live2dView.loadUrl("https://appassets.androidplatform.net/index-" + id + ".html");
                live2dView.postDelayed(() -> live2dView.evaluateJavascript(
                        "document.title", val -> android.util.Log.d("L2D", "outfit " + id + " title=" + val)), 4000);
            }
        });
        outfitRow.addView(chip, lp);
    }

    private void applyOutfit() {
        if (outfitRow == null) return;
        for (int i = 0; i < outfitRow.getChildCount(); i++) {
            View v = outfitRow.getChildAt(i);
            boolean on = outfit.equals(v.getTag());
            v.setBackground(Ui.round(on ? 0x335FB8E8 : 0x1AFFFFFF, 99));
            if (v instanceof TextView) {
                ((TextView) v).setTextColor(on ? 0xFFEAF7FF : 0xFF9FB4C4);
            }
        }
        if (deepSeekSkin && live2dView != null) {
            live2dView.evaluateJavascript(
                    "window.setOutfit&&window.setOutfit('" + outfit + "')", null);
        }
    }

    private void applySkin() {
        if (fish == null || deepSeekFish == null) return;
        fish.setVisibility(deepSeekSkin ? View.GONE : View.VISIBLE);
        fishWrap.setForeground(null);
        if (live2dView != null) live2dView.setForeground(null);
        comboHandler.removeCallbacks(returnHome);
        if (live2dView != null) live2dView.setTranslationX(0);
        if (live2dView != null) live2dView.setTranslationY(0);
        deepSeekFish.setVisibility(View.GONE);
        if (live2dView != null) {
            live2dView.setVisibility(deepSeekSkin ? View.VISIBLE : View.GONE);
        }
        if (moodView != null) {
            moodView.setVisibility(deepSeekSkin ? View.VISIBLE : View.GONE);
            if (!deepSeekSkin) moodView.setMood(FishMoodView.CALM);
        }
        if (outfitRow != null) outfitRow.setVisibility(View.GONE);
        if (bgButton != null) bgButton.setVisibility(deepSeekSkin ? View.VISIBLE : View.GONE);
        if (behaviorButton != null) behaviorButton.setVisibility(deepSeekSkin ? View.VISIBLE : View.GONE);
        applyBehavior();
        applyBackground();
        applyOutfit();
        applyMeritMode();
        skinButton.setText(deepSeekSkin ? "皮肤：大肥鱼" : "皮肤：木鱼");

        updateCountColor();
        comboHandler.removeCallbacks(idleBreath);
        if (deepSeekSkin) comboHandler.postDelayed(idleBreath, 800);
    }

    private void updateCountColor() {
        if (countText == null) return;
        countText.setTextColor(0xFFF4E6C5);
    }

    private void resetCombo() {
        combo = 0;
        lastMood = FishMoodView.CALM;
        comboText.animate().alpha(0f).setDuration(160).start();
        if (moodView != null) moodView.setMood(FishMoodView.CALM);
        if (live2dView != null && deepSeekSkin) {
            live2dView.evaluateJavascript(
                    "window.setEmotion&&window.setEmotion('neutral')", null);
        }
        updateCountColor();
    }

    private int moodForCombo(int n) {
        if (n >= 100) return FishMoodView.ANGRY;
        if (n >= 50) return FishMoodView.SAD;
        if (n >= 20) return FishMoodView.HAPPY;
        return FishMoodView.CALM;
    }

    private String moodName(int mood) {
        return mood == FishMoodView.HAPPY ? "开心"
                : mood == FishMoodView.ANGRY ? "忍无可忍"
                : mood == FishMoodView.SAD ? "伤心" : "平静";
    }

    private void hit() {
        if (!deepSeekSkin) {
            hitWood();
            return;
        }
        if (!meritMode) {
            hitFishNormal();
            return;
        }
        hitFish();
    }

    private void hitFishNormal() {
        if (live2dView == null) return;
        live2dView.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
        int mood = FishMoodView.HAPPY;
        long now = android.os.SystemClock.uptimeMillis();
        boolean voice = !fishVoice.isBusy() && now >= synthUntil
                && random.nextFloat() < 0.08f;
        if (voice) {
            int[] pool = {FishMoodView.HAPPY, FishMoodView.SAD,
                    FishMoodView.ANGRY, FishMoodView.EXCITED};
            mood = pool[random.nextInt(pool.length)];
            if (!fishVoice.playMood(mood)) {
                fishVoice.stopMood();
                emotionSound.play(mood);
                synthUntil = now + 700;
            }
        } else if (!fishVoice.isBusy() && now >= synthUntil) {
            emotionSound.click();
            synthUntil = now + 300;
        }
        String word = mood == FishMoodView.SAD ? "sad"
                : mood == FishMoodView.ANGRY ? "angry"
                : mood == FishMoodView.EXCITED ? "love" : "happy";
        live2dView.evaluateJavascript(
                "window.setEmotion&&(window.setEmotion('neutral'),window.setEmotion('" + word + "'))",
                null);
    }

    private void hitWood() {
        count++;
        countText.setText(String.valueOf(count));
        countText.animate().scaleX(1.08f).scaleY(1.08f).setDuration(70)
                .withEndAction(() -> countText.animate().scaleX(1f).scaleY(1f)
                        .setDuration(120).start()).start();
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt("count", count).apply();
        comboText.animate().alpha(0f).setDuration(100).start();
        fish.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
        fish.animate().cancel();
        fish.setScaleX(0.94f);
        fish.setScaleY(0.94f);
        fish.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
        boolean played = false;
        try {
            if (soundPool != null && soundLoaded && soundId != 0) {
                float rate = 0.94f + random.nextFloat() * 0.12f;
                played = soundPool.play(soundId, 1f, 1f, 1, 0, rate) != 0;
            }
        } catch (Exception ignored) {
        }
        if (!played) playFallback();
        TextView floatText = Ui.text(this, "+1", 12, 0xCCFFD28A, true);
        floatText.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Ui.dp(this, 100), Ui.dp(this, 34));
        lp.gravity = Gravity.CENTER;
        fishWrap.addView(floatText, lp);
        floatText.animate().translationYBy(-Ui.dp(this, 110)).alpha(0f)
                .setDuration(620)
                .withEndAction(() -> fishWrap.removeView(floatText)).start();
    }

    private void hitFish() {
        count++;
        countText.setText(String.valueOf(count));
        countText.animate().scaleX(1.08f).scaleY(1.08f).setDuration(70)
                .withEndAction(() -> countText.animate().scaleX(1f).scaleY(1f)
                        .setDuration(120).start()).start();
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putInt("count", count).apply();
        long now = System.currentTimeMillis();
        if (!deepSeekSkin) {
            combo = 0;
            comboText.animate().alpha(0f).setDuration(100).start();
        } else {
            combo = now - lastHitAt <= 1500 ? combo + 1 : 1;
            lastHitAt = now;
            comboHandler.removeCallbacksAndMessages(null);
            comboHandler.postDelayed(this::resetCombo, 1600);
        }
        int mood = deepSeekSkin ? moodForCombo(combo) : FishMoodView.CALM;
        if (moodView != null) moodView.setMood(FishMoodView.CALM);
        if (live2dView != null && deepSeekSkin) {
            String word = mood == FishMoodView.HAPPY ? "happy"
                    : mood == FishMoodView.SAD ? "sad"
                    : mood == FishMoodView.ANGRY ? "angry" : "neutral";
            live2dView.evaluateJavascript("window.poke&&window.poke();window.setEmotion&&window.setEmotion('"
                    + word + "')", null);
        }
        if (deepSeekSkin && combo > 1) {
            String mark = mood == FishMoodView.HAPPY ? "♥ "
                    : mood == FishMoodView.ANGRY ? "! " : "‥ ";
            comboText.setText(mark + moodName(mood) + " · 本轮 " + combo);
            comboText.setTextColor(mood == FishMoodView.HAPPY ? 0xFFFFE2A8
                    : mood == FishMoodView.ANGRY ? 0xFFFFB3B3
                    : mood == FishMoodView.SAD ? 0xFFB9C6FF : 0xFFB8C2D8);
            comboText.animate().alpha(0.92f).scaleX(1f).scaleY(1f)
                    .setDuration(140).start();
        } else {
            comboText.animate().alpha(0f).setDuration(120).start();
        }
        View target = deepSeekSkin ? deepSeekFish : fish;
        target.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
        target.animate().cancel();
        target.setRotation(0f);
        target.setTranslationX(0f);
        target.setTranslationY(0f);
        target.setScaleX(0.96f);
        target.setScaleY(0.96f);
        if (deepSeekFish != null) deepSeekFish.setColorFilter(null);
        if (mood == FishMoodView.SAD) {
            if (deepSeekFish != null) {
                deepSeekFish.setColorFilter(0x559DB7FF, android.graphics.PorterDuff.Mode.SRC_ATOP);
            }
            target.animate().scaleX(0.96f).scaleY(0.96f)
                    .translationY(Ui.dp(this, 10)).setDuration(260).start();
        } else if (mood == FishMoodView.ANGRY) {
            if (deepSeekFish != null) {
                deepSeekFish.setColorFilter(0x55FF5A5A, android.graphics.PorterDuff.Mode.SRC_ATOP);
            }
            target.animate().translationX(-Ui.dp(this, 8)).setDuration(60)
                    .withEndAction(() -> target.animate().translationX(Ui.dp(this, 8))
                            .setDuration(60).withEndAction(() -> target.animate()
                                    .translationX(0).setDuration(60).start()).start()).start();
        } else if (mood == FishMoodView.EXCITED) {
            if (deepSeekFish != null) {
                deepSeekFish.setColorFilter(0x558FE3FF, android.graphics.PorterDuff.Mode.SRC_ATOP);
            }
            target.animate().scaleX(1.08f).scaleY(1.08f).rotation(-4f).setDuration(90)
                    .withEndAction(() -> target.animate().rotation(4f).setDuration(90)
                            .withEndAction(() -> target.animate().rotation(0f)
                                    .setDuration(90).start()).start()).start();
        } else if (mood == FishMoodView.HAPPY) {
            if (deepSeekFish != null) {
                deepSeekFish.setColorFilter(0x33FFD28A, android.graphics.PorterDuff.Mode.SRC_ATOP);
            }
            target.animate().scaleX(1.07f).scaleY(1.07f).translationY(-Ui.dp(this, 8))
                    .setDuration(140).withEndAction(() -> target.animate()
                            .scaleX(1f).scaleY(1f).translationY(0)
                            .setDuration(180).start()).start();
        } else {
            target.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
        }
        if (deepSeekFish != null && mood != FishMoodView.CALM) {
            comboHandler.postDelayed(() -> {
                if (deepSeekFish != null) deepSeekFish.setColorFilter(null);
            }, 900);
        }
        updateCountColor();
        if (deepSeekSkin) {
            if (mood != lastMood) {
                lastMood = mood;
                if (mood != FishMoodView.CALM) {
                    if (!fishVoice.playMood(mood)) {
                        fishVoice.stopMood();
                        emotionSound.play(mood);
                        synthUntil = android.os.SystemClock.uptimeMillis() + 700;
                    }
                }
            } else if (android.os.SystemClock.uptimeMillis() >= synthUntil
                    && !fishVoice.isBusy()) {
                if (combo < 20) {
                    if (combo % 3 == 0) fishVoice.playClick();
                } else if (random.nextBoolean()) {
                    if (!fishVoice.playMood(mood)) fishVoice.playClick();
                } else {
                    fishVoice.playClick();
                }
            }
        } else {
            boolean played = false;
            try {
                if (soundPool != null && soundLoaded && soundId != 0) {
                    float rate = 0.94f + random.nextFloat() * 0.12f;
                    played = soundPool.play(soundId, 1f, 1f, 1, 0, rate) != 0;
                }
            } catch (Exception ignored) {
            }
            if (!played) playFallback();
        }

        TextView floatText = Ui.text(this, "+1", 12, 0xCCFFD28A, true);
        floatText.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Ui.dp(this, 100), Ui.dp(this, 34));
        lp.gravity = Gravity.CENTER;
        fishWrap.addView(floatText, lp);
        floatText.setAlpha(1f);
        floatText.animate()
                .translationYBy(-Ui.dp(this, 110))
                .alpha(0f)
                .setDuration(620)
                .withEndAction(() -> fishWrap.removeView(floatText))
                .start();
    }

    private void spawnHeart(int index, int tier) {
        TextView heart = Ui.text(this, tier >= 3 ? "♥" : "✦", 18,
                tier >= 3 ? 0xFFFFA8D4 : 0xFF8FE3FF, true);
        int size = Ui.dp(this, 40);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size);
        lp.gravity = Gravity.CENTER;
        lp.leftMargin = (index - 1) * Ui.dp(this, 54);
        lp.topMargin = Ui.dp(this, 20);
        fishWrap.addView(heart, lp);
        heart.setAlpha(0f);
        heart.animate().alpha(1f).translationYBy(-Ui.dp(this, 90))
                .setStartDelay(index * 70L).setDuration(520)
                .withEndAction(() -> fishWrap.removeView(heart)).start();
    }

    @Override
    protected void onDestroy() {
        emotionSound.release();
        if (fishVoice != null) fishVoice.release();
        if (live2dView != null) {
            fishWrap.removeView(live2dView);
            live2dView.destroy();
            live2dView = null;
        }
        if (live2dServer != null) {
            live2dServer.stop();
            live2dServer = null;
        }
        comboHandler.removeCallbacksAndMessages(null);
        if (soundPool != null) {
            soundPool.release();
            soundPool = null;
        }
        if (fallbackSound != null) {
            fallbackSound.release();
            fallbackSound = null;
        }
        super.onDestroy();
    }
}
