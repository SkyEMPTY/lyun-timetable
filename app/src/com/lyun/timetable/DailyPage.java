package com.lyun.timetable;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Daily hub with four equal entry buttons: Pomodoro, memos, break, vocabulary. */
public class DailyPage extends FrameLayout {

    private static final int MODE_HUB = -1;
    private static final int MODE_POMODORO = 0;
    private static final int MODE_MEMO = 1;
    private static final int MODE_SLACK = 2;
    private static final int MODE_WORD = 3;

    private final MainActivity host;
    private final PomodoroPanel pomodoro;
    private final MemoPage memo;
    private final SlackPage slack;
    private final WordPage word;
    private final LinearLayout hub;
    private final View backButton;
    private final TextView titleText;
    private final TextView subtitleText;
    private final TextView sortButton;
    private final View addButton;
    private int module = MODE_HUB;

    public DailyPage(MainActivity host) {
        super(host);
        this.host = host;
        setBackgroundColor(Ui.BG);

        LinearLayout root = new LinearLayout(host);
        root.setOrientation(LinearLayout.VERTICAL);
        addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout header = new LinearLayout(host);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Ui.dp(host, 14), Ui.dp(host, 12), Ui.dp(host, 20), Ui.dp(host, 8));
        header.setBackground(Ui.gradient(0xFFEFF4FF, 0xFFF7F9FE, 0));
        root.addView(header);

        backButton = new IconView(host, IconView.Kind.BACK, Ui.TEXT);
        backButton.setPadding(Ui.dp(host, 9), Ui.dp(host, 9), Ui.dp(host, 9), Ui.dp(host, 9));
        backButton.setBackground(Ui.ripple(0x00000000, 99, 0x14000000));
        backButton.setClickable(true);
        backButton.setOnClickListener(v -> showHub());
        backButton.setVisibility(View.GONE);
        header.addView(backButton, new LinearLayout.LayoutParams(Ui.dp(host, 38), Ui.dp(host, 38)));

        LinearLayout titleCol = new LinearLayout(host);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(host, 4);
        header.addView(titleCol, tlp);
        titleText = Ui.title(host, "日常", 23);
        titleCol.addView(titleText);
        subtitleText = Ui.text(host, "专注 · 备忘 · 摸鱼 · 背单词 · 连点器", 10.2f, Ui.MUTED, false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(host, 4);
        titleCol.addView(subtitleText, slp);

        sortButton = Ui.text(host, "排序", 11.5f, Ui.PRIMARY, true);
        sortButton.setGravity(Gravity.CENTER);
        sortButton.setBackground(Ui.ripple(Ui.PRIMARY_SOFT, 99, 0x30356DF3));
        sortButton.setPadding(Ui.dp(host, 10), Ui.dp(host, 7), Ui.dp(host, 10), Ui.dp(host, 7));
        sortButton.setClickable(true);
        sortButton.setOnClickListener(v -> showSortDialog());
        LinearLayout.LayoutParams stlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(host, 34));
        stlp.rightMargin = Ui.dp(host, 6);
        header.addView(sortButton, stlp);
        sortButton.setVisibility(View.GONE);

        addButton = new IconView(host, IconView.Kind.PLUS, Ui.PRIMARY);
        addButton.setBackground(Ui.ripple(Ui.PRIMARY_SOFT, 99, 0x30356DF3));
        addButton.setPadding(Ui.dp(host, 9), Ui.dp(host, 9), Ui.dp(host, 9), Ui.dp(host, 9));
        addButton.setClickable(true);
        addButton.setOnClickListener(v -> host.openAddMemo());
        header.addView(addButton, new LinearLayout.LayoutParams(Ui.dp(host, 38), Ui.dp(host, 38)));
        addButton.setVisibility(View.GONE);

        FrameLayout body = new FrameLayout(host);
        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        hub = buildHub();
        body.addView(hub, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        pomodoro = new PomodoroPanel(host);
        pomodoro.setVisibility(View.GONE);
        body.addView(pomodoro, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        memo = new MemoPage(host);
        memo.setEmbedded(true);
        memo.setVisibility(View.GONE);
        body.addView(memo, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        slack = new SlackPage(host);
        slack.setVisibility(View.GONE);
        body.addView(slack, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        word = new WordPage(host);
        word.setVisibility(View.GONE);
        body.addView(word, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        showHub();
    }

    private LinearLayout buildHub() {
        LinearLayout outer = new LinearLayout(host);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.BG);

        ScrollView scroll = new ScrollView(host);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(Ui.dp(host, 16), Ui.dp(host, 8), Ui.dp(host, 16), Ui.dp(host, 24));
        outer.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout content = new LinearLayout(host);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);

        LinearLayout intro = new LinearLayout(host);
        intro.setOrientation(LinearLayout.VERTICAL);
        intro.setBackground(Ui.gradient(0xFFEAF0FF, 0xFFF7F9FF, Ui.dp(host, 20)));
        intro.setPadding(Ui.dp(host, 18), Ui.dp(host, 15), Ui.dp(host, 18), Ui.dp(host, 15));
        content.addView(intro);
        intro.addView(Ui.text(host, "今天想做什么？", 17, Ui.TEXT, true));
        TextView introSub = Ui.text(host, "五个入口，专注、记事、摸鱼、背单词和连点器。", 10.5f, Ui.MUTED, false);
        LinearLayout.LayoutParams islp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        islp.topMargin = Ui.dp(host, 4);
        intro.addView(introSub, islp);
        TextView clickerQuick = Ui.text(host, "点   连点器  ·  多点循环 / 无障碍点击",
                10.5f, 0xFFFFFFFF, true);
        clickerQuick.setGravity(Gravity.CENTER_VERTICAL);
        clickerQuick.setPadding(Ui.dp(host, 14), 0, Ui.dp(host, 14), 0);
        clickerQuick.setBackground(Ui.ripple(0xFF3E7B6B, Ui.dp(host, 12), 0x33FFFFFF));
        clickerQuick.setClickable(true);
        clickerQuick.setOnClickListener(v ->
                host.startActivity(new Intent(host, ClickerHomeActivity.class)));
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 42));
        qlp.topMargin = Ui.dp(host, 12);
        intro.addView(clickerQuick, qlp);

        LinearLayout row1 = new LinearLayout(host);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r1lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 138));
        r1lp.topMargin = Ui.dp(host, 14);
        content.addView(row1, r1lp);
        row1.addView(moduleCard("专", "番茄钟", "专注与休息", 0xFF3F63D8, 0xFFEAF0FF,
                () -> showModule(MODE_POMODORO)),
                cardParams(0, 7));
        row1.addView(moduleCard("记", "备忘", "记录与提醒", 0xFFB7791F, 0xFFFFF5DF,
                () -> showModule(MODE_MEMO)),
                cardParams(7, 0));

        LinearLayout row2 = new LinearLayout(host);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r2lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 138));
        r2lp.topMargin = Ui.dp(host, 10);
        content.addView(row2, r2lp);
        row2.addView(moduleCard("玩", "摸鱼", "2048 · 木鱼 · 占卜", 0xFFD77A2E, 0xFFFFF1E2,
                () -> showModule(MODE_SLACK)),
                cardParams(0, 7));
        row2.addView(moduleCard("词", "背单词", "离线词库与答题", 0xFF2F7A67, 0xFFE8F6F1,
                () -> showModule(MODE_WORD)),
                cardParams(7, 0));

        TextView hint = Ui.text(host, "选择模块进入二级页面，左上角可返回日常", 9.5f, Ui.FAINT, false);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(host, 18);
        content.addView(hint, hlp);
        return outer;
    }

    private LinearLayout.LayoutParams cardParams(int left, int right) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        lp.leftMargin = Ui.dp(host, left);
        lp.rightMargin = Ui.dp(host, right);
        return lp;
    }

    private View moduleCard(String mark, String title, String subtitle,
                            int accent, int background, Runnable click) {
        LinearLayout card = new LinearLayout(host);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(Ui.dp(host, 16), Ui.dp(host, 15), Ui.dp(host, 16), Ui.dp(host, 15));
        card.setBackground(Ui.ripple(background, Ui.dp(host, 20), 0x18356DF3));
        card.setElevation(Ui.dp(host, 1));
        card.setClickable(true);
        card.setOnClickListener(v -> click.run());

        TextView icon = Ui.text(host, mark, 20, 0xFFFFFFFF, true);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(Ui.round(accent, Ui.dp(host, 13)));
        card.addView(icon, new LinearLayout.LayoutParams(Ui.dp(host, 44), Ui.dp(host, 44)));
        TextView name = Ui.text(host, title, 16, Ui.TEXT, true);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = Ui.dp(host, 10);
        card.addView(name, nlp);
        TextView sub = Ui.text(host, subtitle, 9.6f, Ui.MUTED, false);
        sub.setMaxLines(2);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(host, 4);
        card.addView(sub, slp);
        return card;
    }

    private void showModule(int module) {
        this.module = module;
        hub.setVisibility(View.GONE);
        pomodoro.setVisibility(module == MODE_POMODORO ? View.VISIBLE : View.GONE);
        memo.setVisibility(module == MODE_MEMO ? View.VISIBLE : View.GONE);
        slack.setVisibility(module == MODE_SLACK ? View.VISIBLE : View.GONE);
        word.setVisibility(module == MODE_WORD ? View.VISIBLE : View.GONE);
        backButton.setVisibility(View.VISIBLE);
        sortButton.setVisibility(module == MODE_MEMO ? View.VISIBLE : View.GONE);
        addButton.setVisibility(module == MODE_MEMO ? View.VISIBLE : View.GONE);

        if (module == MODE_POMODORO) {
            titleText.setText("番茄钟");
            subtitleText.setText("专注、休息与音乐");
            pomodoro.onShown();
        } else if (module == MODE_MEMO) {
            titleText.setText("备忘");
            subtitleText.setText("记录、创建时间与优先级");
            memo.refresh();
        } else if (module == MODE_SLACK) {
            titleText.setText("摸鱼");
            subtitleText.setText("2048 · 电子木鱼 · 每日占卜");
            slack.refresh();
        } else {
            titleText.setText("背单词");
            subtitleText.setText("离线词库 · 答题升级");
            word.refresh();
        }
    }

    public void showHub() {
        module = MODE_HUB;
        hub.setVisibility(View.VISIBLE);
        pomodoro.setVisibility(View.GONE);
        memo.setVisibility(View.GONE);
        slack.setVisibility(View.GONE);
        word.setVisibility(View.GONE);
        pomodoro.onHidden();
        backButton.setVisibility(View.GONE);
        sortButton.setVisibility(View.GONE);
        addButton.setVisibility(View.GONE);
        titleText.setText("日常");
        subtitleText.setText("专注 · 备忘 · 摸鱼 · 背单词 · 连点器");
    }

    private void showSortDialog() {
        String[] labels = {"优先级优先", "创建时间（最新）", "提醒时间"};
        new AlertDialog.Builder(host)
                .setTitle("备忘排序")
                .setSingleChoiceItems(labels, host.store.memoSortMode, (d, which) -> {
                    host.store.setMemoSortMode(which);
                    d.dismiss();
                    memo.refresh();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    public boolean handleBack() {
        if (module == MODE_SLACK && slack.handleBack()) return true;
        if (module != MODE_HUB) {
            showHub();
            return true;
        }
        return false;
    }

    public void showMemo() {
        showModule(MODE_MEMO);
    }

    public void showPomodoro() {
        showModule(MODE_POMODORO);
    }

    public void showSlack() {
        showModule(MODE_SLACK);
    }

    public void showWord() {
        showModule(MODE_WORD);
    }

    public void refresh() {
        memo.refresh();
        if (module == MODE_POMODORO) pomodoro.refresh();
        if (module == MODE_SLACK) slack.refresh();
        if (module == MODE_WORD) word.refresh();
    }

    public void onResume() {
        if (module == MODE_POMODORO) pomodoro.onShown();
        else if (module == MODE_MEMO) memo.refresh();
        else if (module == MODE_SLACK) slack.onResume();
        else if (module == MODE_WORD) word.refresh();
    }

    public void onPause() {
        pomodoro.onHidden();
    }
}
