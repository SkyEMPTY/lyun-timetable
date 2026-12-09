package com.lyun.timetable;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Daily break hub. The 2048 board is opened explicitly from its own card. */
public class SlackPage extends FrameLayout {

    private static final String PREFS = "slack_2048";

    private final MainActivity host;
    private final View landing;
    private final View gamePage;
    private final TextView landingBest;
    private final TextView scoreText;
    private final TextView bestText;
    private final Game2048View game;
    private int best;
    private boolean gameStarted = false;
    private boolean overDialogShown = false;
    private boolean winDialogShown = false;

    public SlackPage(MainActivity host) {
        super(host);
        this.host = host;
        setBackgroundColor(Ui.BG);
        best = prefs().getInt("best", 0);

        landing = buildLanding();
        addView(landing, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        landingBest = (TextView) landing.findViewWithTag("best");
        landing.setAlpha(0f);
        landing.setTranslationY(Ui.dp(host, 12));
        landing.animate().alpha(1f).translationY(0f).setDuration(320).start();

        scoreText = new TextView(host);
        bestText = new TextView(host);
        game = new Game2048View(host);
        gamePage = buildGame();
        gamePage.setVisibility(View.GONE);
        addView(gamePage, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        game.setListener(listener);
        bestText.setText(String.valueOf(best));
        landingBest.setText(String.valueOf(best));
    }

    private android.content.SharedPreferences prefs() {
        return host.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private View buildLanding() {
        ScrollView scroll = new ScrollView(host);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(Ui.dp(host, 16), Ui.dp(host, 8), Ui.dp(host, 16), Ui.dp(host, 24));

        LinearLayout content = new LinearLayout(host);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);

        LinearLayout header = new LinearLayout(host);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackground(Ui.gradient(0xFFFFF7E8, 0xFFFFE8C7, Ui.dp(host, 20)));
        header.setPadding(Ui.dp(host, 18), Ui.dp(host, 16), Ui.dp(host, 18), Ui.dp(host, 16));
        content.addView(header);
        header.addView(Ui.text(host, "摸鱼一下", 22, 0xFF5C3A16, true));
        TextView headerSub = Ui.text(host, "选一个小游戏，给大脑放个短假", 10.2f, 0xFF9A6A35, false);
        LinearLayout.LayoutParams hslp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hslp.topMargin = Ui.dp(host, 4);
        header.addView(headerSub, hslp);

        LinearLayout row = new LinearLayout(host);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 150));
        rlp.topMargin = Ui.dp(host, 14);
        content.addView(row, rlp);

        LinearLayout gameCard = featureCard("2048", "数字合并", "滑动合并",
                0xFFE89A3C, 0xFFFFF0DA, this::enterGame);
        TextView bestLabel = Ui.text(host, "最高 " + best, 9, 0xFF9A6A35, true);
        bestLabel.setTag("best");
        bestLabel.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(host, 4);
        gameCard.addView(bestLabel, blp);
        row.addView(gameCard, featureParams(0, 6));

        row.addView(featureCard("木", "电子木鱼", "功德 +1",
                        0xFF8D5C32, 0xFFF4E6D6, () ->
                                host.startActivity(new Intent(host, WoodenFishActivity.class))),
                featureParams(6, 6));
        LinearLayout row2 = new LinearLayout(host);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 150));
        r2lp.topMargin = Ui.dp(host, 10);
        content.addView(row2, r2lp);
        row2.addView(featureCard("卦", "每日占卜", "今日一卦",
                        0xFF4A635B, 0xFFE8F1EC, () ->
                                host.startActivity(new Intent(host, DailyDivinationActivity.class))),
                featureParams(0, 6));
        row2.addView(featureCard("时", "时间点击器", "时光机修复 · 离线",
                        0xFF3F63D8, 0xFFEAF0FF, () ->
                                host.startActivity(new Intent(host, TimeClickerActivity.class))),
                featureParams(6, 0));

        LinearLayout row3 = new LinearLayout(host);
        row3.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r3lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 118));
        r3lp.topMargin = Ui.dp(host, 10);
        content.addView(row3, r3lp);
        row3.addView(featureCard("进", "从细胞到奇点", "原创进化 · 离线",
                        0xFF7A5BB5, 0xFFF1ECFF, () ->
                                host.startActivity(new Intent(host, EvolutionActivity.class))),
                featureParams(0, 6));
        row3.addView(featureCard("轮", "轮回勇者传说", "刷装备 · 离线无广告",
                        0xFF3E7B6B, 0xFFE8F4F0, () ->
                                host.startActivity(new Intent(host, CouyActivity.class))),
                featureParams(6, 0));

        LinearLayout row4 = new LinearLayout(host);
        row4.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r4lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 118));
        r4lp.topMargin = Ui.dp(host, 10);
        content.addView(row4, r4lp);
        row4.addView(featureCard("生", "人生重开", "多路线 · 离线人生模拟",
                        0xFFB56576, 0xFFFCEBEF, () ->
                                host.startActivity(new Intent(host, LifeRestartActivity.class))),
                featureParams(0, 0));

        TextView hint = Ui.text(host, "七个入口；轮回勇者、人生重开为 MIT 开源离线游戏", 9.4f, 0xFF9A6A35, false);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(host, 16);
        content.addView(hint, hlp);
        return scroll;
    }

    private LinearLayout.LayoutParams featureParams(int left, int right) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        lp.leftMargin = Ui.dp(host, left);
        lp.rightMargin = Ui.dp(host, right);
        return lp;
    }

    private LinearLayout featureCard(String mark, String title, String subtitle,
                                     int accent, int background, Runnable click) {
        LinearLayout card = new LinearLayout(host);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER);
        card.setPadding(Ui.dp(host, 10), Ui.dp(host, 14), Ui.dp(host, 10), Ui.dp(host, 12));
        card.setBackground(Ui.ripple(background, Ui.dp(host, 18), 0x18356DF3));
        card.setElevation(Ui.dp(host, 1));
        card.setClickable(true);
        card.setOnClickListener(v -> {
            card.animate().scaleX(0.95f).scaleY(0.95f).setDuration(70)
                    .withEndAction(() -> {
                        card.animate().scaleX(1f).scaleY(1f).setDuration(130).start();
                        card.postDelayed(click, 30);
                    }).start();
        });

        TextView icon = Ui.text(host, mark, mark.length() > 1 ? 18 : 24, 0xFFFFFFFF, true);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(Ui.round(accent, Ui.dp(host, 13)));
        card.addView(icon, new LinearLayout.LayoutParams(Ui.dp(host, 48), Ui.dp(host, 48)));
        TextView name = Ui.text(host, title, 14, 0xFF5C3A16, true);
        name.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = Ui.dp(host, 9);
        card.addView(name, nlp);
        TextView sub = Ui.text(host, subtitle, 9.2f, 0xFF9A6A35, false);
        sub.setGravity(Gravity.CENTER);
        sub.setMaxLines(1);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(host, 3);
        card.addView(sub, slp);
        return card;
    }
    private View buildGame() {
        LinearLayout page = new LinearLayout(host);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Ui.BG);

        LinearLayout gameBar = new LinearLayout(host);
        gameBar.setOrientation(LinearLayout.HORIZONTAL);
        gameBar.setGravity(Gravity.CENTER_VERTICAL);
        gameBar.setPadding(Ui.dp(host, 12), Ui.dp(host, 6), Ui.dp(host, 16), Ui.dp(host, 4));
        page.addView(gameBar);
        View back = new IconView(host, IconView.Kind.BACK, Ui.TEXT);
        back.setPadding(Ui.dp(host, 9), Ui.dp(host, 9), Ui.dp(host, 9), Ui.dp(host, 9));
        back.setBackground(Ui.ripple(0x00000000, 99, 0x14000000));
        back.setClickable(true);
        back.setOnClickListener(v -> showLanding());
        gameBar.addView(back, new LinearLayout.LayoutParams(Ui.dp(host, 38), Ui.dp(host, 38)));
        TextView exitLabel = Ui.text(host, "退出 2048", 12, Ui.TEXT_SOFT, true);
        exitLabel.setPadding(Ui.dp(host, 8), Ui.dp(host, 8), Ui.dp(host, 4), Ui.dp(host, 8));
        exitLabel.setClickable(true);
        exitLabel.setOnClickListener(v -> showLanding());
        gameBar.addView(exitLabel, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(host, 38)));

        ScrollView scroll = new ScrollView(host);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setPadding(Ui.dp(host, 16), Ui.dp(host, 8), Ui.dp(host, 16), Ui.dp(host, 24));
        page.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout content = new LinearLayout(host);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);

        LinearLayout card = new LinearLayout(host);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.gradient(0xFFFFF7E8, 0xFFFFE8C7, Ui.dp(host, 26)));
        card.setPadding(Ui.dp(host, 18), Ui.dp(host, 16), Ui.dp(host, 18), Ui.dp(host, 18));
        card.setElevation(Ui.dp(host, 2));
        content.addView(card);

        LinearLayout top = new LinearLayout(host);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(top);
        LinearLayout titleCol = new LinearLayout(host);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        top.addView(titleCol, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        titleCol.addView(Ui.text(host, "2048", 20, 0xFF5C3A16, true));
        titleCol.addView(Ui.text(host, "上下左右滑动合并数字", 9.8f, 0xFF9A6A35, false));
        TextView badge = Ui.pill(host, "BREAK", 0xFF9A6A35, 0x33FFFFFF, 9);
        top.addView(badge);

        LinearLayout scores = new LinearLayout(host);
        scores.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(host, 14);
        card.addView(scores, slp);

        LinearLayout scoreCard = scoreCard("得分", scoreText);
        scores.addView(scoreCard, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout bestCard = scoreCard("最高", bestText);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        blp.leftMargin = Ui.dp(host, 8);
        scores.addView(bestCard, blp);

        LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        glp.topMargin = Ui.dp(host, 14);
        card.addView(game, glp);

        TextView newGame = Ui.text(host, "新游戏", 13.5f, 0xFFFFFFFF, true);
        newGame.setGravity(Gravity.CENTER);
        newGame.setBackground(Ui.ripple(0xFFE89A3C, Ui.dp(host, 14), 0x55FFFFFF));
        newGame.setClickable(true);
        newGame.setOnClickListener(v -> restart());
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 48));
        nlp.topMargin = Ui.dp(host, 14);
        card.addView(newGame, nlp);
        return page;
    }

    private LinearLayout scoreCard(String label, TextView value) {
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setBackground(Ui.round(0x55FFFFFF, Ui.dp(host, 14)));
        box.setPadding(0, Ui.dp(host, 8), 0, Ui.dp(host, 8));
        box.addView(Ui.text(host, label, 9.5f, 0xFF9A6A35, true));
        value.setText("0");
        value.setTextSize(20);
        value.setTextColor(0xFF5C3A16);
        value.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        value.setGravity(Gravity.CENTER);
        box.addView(value);
        return box;
    }

    private final Game2048View.Listener listener = new Game2048View.Listener() {
        @Override
        public void onState(int score, int bestScore, boolean gameOver, boolean justWon) {
            scoreText.setText(String.valueOf(score));
            scoreText.animate().scaleX(1.12f).scaleY(1.12f).setDuration(70)
                    .withEndAction(() -> scoreText.animate().scaleX(1f).scaleY(1f)
                            .setDuration(110).start()).start();
            if (bestScore > best) {
                best = bestScore;
                prefs().edit().putInt("best", best).apply();
            }
            bestText.setText(String.valueOf(best));
            landingBest.setText(String.valueOf(best));
            if (gameOver && !overDialogShown) {
                overDialogShown = true;
                showGameOver(score);
            }
            if (justWon && !winDialogShown) {
                winDialogShown = true;
                new AlertDialog.Builder(host)
                        .setTitle("达成 2048")
                        .setMessage("摸鱼成功，还可以继续冲更高分。")
                        .setPositiveButton("继续", null)
                        .show();
            }
        }
    };

    private void enterGame() {
        if (!gameStarted) {
            game.newGame();
            gameStarted = true;
        }
        landing.animate().alpha(0f).translationX(-Ui.dp(host, 18)).setDuration(160)
                .withEndAction(() -> landing.setVisibility(View.GONE)).start();
        gamePage.setAlpha(0f);
        gamePage.setTranslationX(Ui.dp(host, 18));
        gamePage.setVisibility(View.VISIBLE);
        gamePage.animate().alpha(1f).translationX(0f).setDuration(240).start();
        game.setBest(best);
        refresh();
    }

    private void showLanding() {
        gamePage.animate().alpha(0f).translationX(Ui.dp(host, 18)).setDuration(150)
                .withEndAction(() -> gamePage.setVisibility(View.GONE)).start();
        landing.setVisibility(View.VISIBLE);
        landing.setAlpha(0f);
        landing.setTranslationX(-Ui.dp(host, 18));
        landing.animate().alpha(1f).translationX(0f).setDuration(220).start();
        refresh();
    }

    /** Back from the board returns to the 摸鱼 card before leaving the tab. */
    public boolean handleBack() {
        if (gamePage.getVisibility() == View.VISIBLE) {
            showLanding();
            return true;
        }
        return false;
    }

    private void restart() {
        overDialogShown = false;
        winDialogShown = false;
        game.newGame();
    }

    private void showGameOver(int score) {
        new AlertDialog.Builder(host)
                .setTitle("游戏结束")
                .setMessage("本局得分 " + score + "，最高分 " + best)
                .setNegativeButton("看看棋盘", null)
                .setPositiveButton("再来一局", (d, w) -> restart())
                .show();
    }

    public void refresh() {
        best = prefs().getInt("best", 0);
        if (bestText != null) bestText.setText(String.valueOf(best));
        if (landingBest != null) landingBest.setText(String.valueOf(best));
        if (game != null) game.setBest(best);
    }

    public void onResume() {
        refresh();
    }
}
