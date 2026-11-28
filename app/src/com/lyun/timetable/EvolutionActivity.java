package com.lyun.timetable;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;

import java.util.Locale;
import java.util.Random;

/**
 * Original evolution idle game with two main resources, a civilization branch,
 * a metabit reality engine, and a small Mesozoic card sub-simulation.
 * No code, artwork, text, or UI from the commercial game is used.
 */
public class EvolutionActivity extends Activity {

    private static final String PREFS = "evolution_v2";

    private static final String[] GEN_NAMES = {
            "核苷酸", "原核细胞", "真核细胞", "多细胞生物", "海绵",
            "鱼", "两栖动物", "爬行动物", "哺乳动物", "人类"
    };
    private static final String[] GEN_EMOJI = {
            "◌", "●", "◎", "✿", "❋", "🐟", "🐸", "🦎", "🐾", "🧠"
    };
    private static final double[] GEN_COST = {
            15, 100, 1_100, 12_000, 130_000,
            1_400_000, 20_000_000, 300_000_000, 5_000_000_000d, 80_000_000_000d
    };
    private static final double[] GEN_PROD = {
            0.1, 1, 8, 50, 300,
            2_000, 12_000, 80_000, 500_000, 3_000_000
    };
    private static final String[] CIV_NAMES = {
            "工具", "火", "语言", "农业", "工业", "信息", "火星殖民"
    };
    private static final double[] CIV_COST = {
            50, 300, 2_000, 15_000, 100_000, 500_000, 2_000_000
    };
    private static final String[] TRAIT_NAMES = {
            "高效代谢", "光合作用", "神经加速", "共生网络"
    };
    private static final double[] TRAIT_COST = {1_000_000, 100_000, 10_000_000, 1_000_000_000};
    private static final String[] TRAIT_EFFECT = {
            "全部产出 ×2", "点击产出 ×3", "自动产出 ×2", "全部产出 ×3"
    };
    private static final String[] DINO_NAMES = {
            "霸王龙", "三角龙", "翼龙", "剑龙", "迅猛龙", "腕龙"
    };

    private double entropy;
    private double totalEntropy;
    private double ideas;
    private double totalIdeas;
    private int[] gens = new int[10];
    private boolean[] civ = new boolean[7];
    private boolean[] traits = new boolean[4];
    private int metabits;
    private int metaSpeed;
    private int metaOffline;
    private int metaClick;
    private int singularities;
    private double fossils;
    private int[] dinoCards = new int[6];
    private int dinoPrestige;
    private long lastSave;
    private long lastTick;
    private int lastSpecies = -1;
    private int lastEra = -1;
    private double offlineEntropy;
    private double offlineIdeas;
    private double offlineFossils;

    private FrameLayout stage;
    private FrameLayout overlay;
    private EvolutionView evolutionView;
    private TextView entropyText;
    private TextView rateText;
    private TextView ideasText;
    private TextView clickButton;
    private TextView ideaButton;
    private TextView metabitsText;
    private TextView prestigeInfo;
    private TextView dinoInfo;
    private TextView dinoCardsText;
    private final TextView[] genCounts = new TextView[10];
    private final TextView[] genPrices = new TextView[10];
    private final LinearLayout[] genRows = new LinearLayout[10];
    private final TextView[] traitPrices = new TextView[4];
    private final TextView[] civPrices = new TextView[7];
    private final TextView[] metaPrices = new TextView[3];
    private final TextView[] dinoLevels = new TextView[6];
    private LinearLayout dinoCardBox;
    private final Random random = new Random();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean ticking = false;
    private boolean resetting = false;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!ticking) return;
            long now = System.currentTimeMillis();
            double seconds = Math.max(0, (now - lastTick) / 1000.0);
            lastTick = now;
            double e = entropyRate() * seconds;
            double i = ideaRate() * seconds;
            double f = fossilRate() * seconds;
            entropy += e;
            totalEntropy += e;
            ideas += i;
            totalIdeas += i;
            fossils += f;
            sanitize();
            updateUi();
            handler.postDelayed(this, 500);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        load();
        Ui.setStatusBar(this, Ui.BG, true);
        Ui.setNavigationBar(this, Ui.SURFACE, true);
        buildUi();
        lastSpecies = speciesIndex();
        if (evolutionView != null) evolutionView.setEra(lastSpecies);
        updateUi();
        if (offlineEntropy > 0.5 || offlineIdeas > 0.5) {
            Ui.toast(this, "离线收益：熵 +" + format(offlineEntropy)
                    + (offlineIdeas > 0 ? " · 想法 +" + format(offlineIdeas) : ""));
        }
        lastTick = System.currentTimeMillis();
        lastSave = lastTick;
        startTicker();
    }

    private void buildUi() {
        stage = new FrameLayout(this);
        stage.setBackgroundColor(Ui.BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        stage.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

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
        LinearLayout tc = new LinearLayout(this);
        tc.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 6);
        bar.addView(tc, tlp);
        tc.addView(Ui.text(this, "从细胞到奇点", 18, Ui.TEXT, true));
        tc.addView(Ui.text(this, "原创双资源进化 · 无广告", 9.5f, Ui.MUTED, false));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 16), Ui.dp(this, 26));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setBackground(Ui.gradient(0xFFF1F6FF, 0xFFFFFFFF, Ui.dp(this, 22)));
        hero.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 16));
        hero.setElevation(Ui.dp(this, 1));
        content.addView(hero);
        evolutionView = new EvolutionView(this);
        hero.addView(evolutionView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 205)));
        entropyText = Ui.text(this, "0", 34, Ui.TEXT, true);
        entropyText.setGravity(Gravity.CENTER);
        entropyText.setSingleLine(true);
        entropyText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        entropyText.setAutoSizeTextTypeUniformWithConfiguration(16, 34, 1,
                android.util.TypedValue.COMPLEX_UNIT_SP);
        hero.addView(entropyText);
        TextView label = Ui.text(this, "熵 · 生命进化资源", 9.2f, Ui.MUTED, true);
        label.setGravity(Gravity.CENTER);
        hero.addView(label);
        rateText = Ui.text(this, "每秒 +0", 10.5f, Ui.PRIMARY, true);
        rateText.setGravity(Gravity.CENTER);
        hero.addView(rateText);
        ideasText = Ui.text(this, "想法 0 · +0 / 秒", 9.5f, 0xFF8A5A00, true);
        ideasText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = Ui.dp(this, 3);
        hero.addView(ideasText, ilp);

        clickButton = Ui.text(this, "采集熵", 14, 0xFFFFFFFF, true);
        clickButton.setGravity(Gravity.CENTER);
        clickButton.setSingleLine(true);
        clickButton.setEllipsize(android.text.TextUtils.TruncateAt.END);
        clickButton.setBackground(Ui.ripple(0xFF3F63D8, Ui.dp(this, 14), 0x40FFFFFF));
        clickButton.setClickable(true);
        clickButton.setOnClickListener(v -> doEntropyClick());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48));
        clp.topMargin = Ui.dp(this, 12);
        hero.addView(clickButton, clp);

        ideaButton = Ui.text(this, "产生想法", 12.5f, 0xFF8A5A00, true);
        ideaButton.setGravity(Gravity.CENTER);
        ideaButton.setBackground(Ui.ripple(0xFFFFF1D8, Ui.dp(this, 12), 0x30A06A20));
        ideaButton.setClickable(true);
        ideaButton.setOnClickListener(v -> doIdeaClick());
        ideaButton.setVisibility(View.GONE);
        LinearLayout.LayoutParams idlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 40));
        idlp.topMargin = Ui.dp(this, 7);
        hero.addView(ideaButton, idlp);

        addSection(content, "生命线", "买够前一个物种 5 只，才能解锁下一阶段");
        LinearLayout gensCard = card(content);
        for (int i = 0; i < GEN_NAMES.length; i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 11), Ui.dp(this, 9));
            row.setBackground(Ui.ripple(0x00000000, 0, 0x18356DF3));
            row.setClickable(true);
            row.setOnClickListener(v -> buyGenerator(index));
            genRows[i] = row;
            gensCard.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView icon = Ui.text(this, GEN_EMOJI[i], 18, Ui.PRIMARY, false);
            icon.setGravity(Gravity.CENTER);
            row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 32), Ui.dp(this, 32)));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            row.addView(col, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(Ui.text(this, GEN_NAMES[i], 12.5f, Ui.TEXT, true));
            TextView prod = Ui.text(this, "+" + format(GEN_PROD[i]) + " / 秒", 8.8f, Ui.MUTED, false);
            col.addView(prod);
            genCounts[i] = Ui.text(this, "×0", 9.5f, Ui.MUTED, true);
            genCounts[i].setPadding(0, 0, Ui.dp(this, 7), 0);
            row.addView(genCounts[i]);
            genPrices[i] = Ui.text(this, "", 10.5f, Ui.PRIMARY, true);
            row.addView(genPrices[i]);
            divider(gensCard);
        }

        addSection(content, "生命词条", "一次性购买，重置后失效");
        LinearLayout traitsCard = card(content);
        for (int i = 0; i < TRAIT_NAMES.length; i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 11), Ui.dp(this, 9));
            row.setBackground(Ui.ripple(0x00000000, 0, 0x18356DF3));
            row.setClickable(true);
            row.setOnClickListener(v -> buyTrait(index));
            traitsCard.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            row.addView(col, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(Ui.text(this, TRAIT_NAMES[i], 12.5f, Ui.TEXT, true));
            col.addView(Ui.text(this, TRAIT_EFFECT[i], 8.8f, Ui.MUTED, false));
            traitPrices[i] = Ui.text(this, "", 10.5f, Ui.PRIMARY, true);
            row.addView(traitPrices[i]);
            divider(traitsCard);
        }

        addSection(content, "文明线", "人类出现后产生想法，解锁文明节点");
        LinearLayout civCard = card(content);
        for (int i = 0; i < CIV_NAMES.length; i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 11), Ui.dp(this, 9));
            row.setBackground(Ui.ripple(0x00000000, 0, 0x18356DF3));
            row.setClickable(true);
            row.setOnClickListener(v -> buyCiv(index));
            civCard.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            row.addView(col, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(Ui.text(this, CIV_NAMES[i], 12.5f, Ui.TEXT, true));
            col.addView(Ui.text(this, i == 6 ? "解锁奇点重置" : "全部产出 +15%",
                    8.8f, Ui.MUTED, false));
            civPrices[i] = Ui.text(this, "", 10.5f, Ui.PRIMARY, true);
            row.addView(civPrices[i]);
            divider(civCard);
        }

        addSection(content, "现实引擎", "用元比特购买永久升级");
        LinearLayout reality = card(content);
        metabitsText = Ui.text(this, "元比特 0", 11, Ui.TEXT, true);
        metabitsText.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 4));
        reality.addView(metabitsText);
        metaPrices[0] = metaRow(reality, "模拟速度", "全部产出 +20% / 级", 0);
        metaPrices[1] = metaRow(reality, "离线效率", "离线收益 +25% / 级", 1);
        metaPrices[2] = metaRow(reality, "点击增益", "点击产出 +25% / 级", 2);
        prestigeInfo = Ui.text(this, "", 9.2f, Ui.MUTED, false);
        prestigeInfo.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 4));
        reality.addView(prestigeInfo);
        TextView prestige = Ui.text(this, "奇点重置", 12.5f, 0xFFFFFFFF, true);
        prestige.setGravity(Gravity.CENTER);
        prestige.setBackground(Ui.ripple(0xFF3F63D8, Ui.dp(this, 12), 0x40FFFFFF));
        prestige.setClickable(true);
        prestige.setOnClickListener(v -> confirmPrestige());
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
        plp.topMargin = Ui.dp(this, 8);
        reality.addView(prestige, plp);

        addSection(content, "中生代山谷", "独立化石/卡牌子系统，给主模拟提供被动加成");
        LinearLayout dino = card(content);
        dinoInfo = Ui.text(this, "", 9.5f, Ui.MUTED, false);
        dinoInfo.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 4));
        dino.addView(dinoInfo);
        dinoCardsText = Ui.text(this, "", 9.2f, Ui.TEXT_SOFT, false);
        dinoCardsText.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), Ui.dp(this, 6));
        dino.addView(dinoCardsText);
        dinoCardBox = new LinearLayout(this);
        dinoCardBox.setOrientation(LinearLayout.VERTICAL);
        dinoCardBox.setVisibility(View.GONE);
        dino.addView(dinoCardBox);
        LinearLayout dinoButtons = new LinearLayout(this);
        dinoButtons.setOrientation(LinearLayout.HORIZONTAL);
        dinoButtons.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 10));
        dino.addView(dinoButtons);
        TextView pack = actionButton("开卡包");
        pack.setOnClickListener(v -> openDinoPack());
        dinoButtons.addView(pack, new LinearLayout.LayoutParams(0,
                Ui.dp(this, 38), 1f));
        TextView asteroid = actionButton("小行星重置");
        asteroid.setOnClickListener(v -> resetDinoValley());
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0,
                Ui.dp(this, 38), 1f);
        alp.leftMargin = Ui.dp(this, 7);
        dinoButtons.addView(asteroid, alp);
        TextView showCards = Ui.text(this, "查看卡牌", 9.5f, Ui.PRIMARY, true);
        showCards.setGravity(Gravity.CENTER);
        showCards.setPadding(0, Ui.dp(this, 7), 0, 0);
        showCards.setClickable(true);
        showCards.setOnClickListener(v -> showDinoCards());
        dino.addView(showCards);

        TextView stats = Ui.text(this, "", 8.8f, Ui.FAINT, false);
        stats.setGravity(Gravity.CENTER);
        stats.setPadding(0, Ui.dp(this, 16), 0, 0);
        content.addView(stats);
        TextView credit = Ui.text(this,
                "原创双资源进化放置玩法；未使用任何商业游戏的代码、图片、文字或界面素材。",
                8.5f, Ui.FAINT, false);
        credit.setGravity(Gravity.CENTER);
        credit.setPadding(0, Ui.dp(this, 6), 0, 0);
        content.addView(credit);

        overlay = new FrameLayout(this);
        overlay.setClickable(false);
        overlay.setFocusable(false);
        stage.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(stage);
        content.setAlpha(0f);
        content.setTranslationY(Ui.dp(this, 12));
        content.animate().alpha(1f).translationY(0f).setDuration(360).start();
    }

    private void addSection(LinearLayout parent, String title, String subtitle) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 16);
        parent.addView(header, lp);
        header.addView(Ui.text(this, title, 14, Ui.TEXT, true));
        header.addView(Ui.text(this, subtitle, 9.2f, Ui.MUTED, false));
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 16)));
        card.setElevation(Ui.dp(this, 0.8f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 6);
        parent.addView(card, lp);
        return card;
    }

    private void divider(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(0xFFEDF1F7);
        parent.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 0.7f)));
    }

    private TextView metaRow(LinearLayout parent, String title, String effect, int index) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 11), Ui.dp(this, 9));
        row.setBackground(Ui.ripple(0x00000000, 0, 0x18356DF3));
        row.setClickable(true);
        row.setOnClickListener(v -> buyMeta(index));
        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        row.addView(col, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(Ui.text(this, title, 12.5f, Ui.TEXT, true));
        col.addView(Ui.text(this, effect, 8.8f, Ui.MUTED, false));
        TextView price = Ui.text(this, "", 10.5f, Ui.PRIMARY, true);
        row.addView(price);
        divider(parent);
        return price;
    }

    private TextView actionButton(String text) {
        TextView button = Ui.text(this, text, 10.5f, Ui.PRIMARY, true);
        button.setGravity(Gravity.CENTER);
        button.setBackground(Ui.ripple(Ui.PRIMARY_SOFT, Ui.dp(this, 11), 0x20356DF3));
        button.setClickable(true);
        return button;
    }

    // ---- economy ----

    private boolean unlocked(int index) {
        return index == 0 || gens[index - 1] >= 5;
    }

    private double generatorCost(int index) {
        return GEN_COST[index] * Math.pow(1.15, gens[index]);
    }

    private int speciesIndex() {
        int index = 0;
        for (int i = 0; i < gens.length; i++) if (gens[i] > 0) index = i;
        return index;
    }

    private double globalMultiplier() {
        double civBonus = 1 + 0.15 * civCount();
        double traitBonus = (traits[0] ? 2 : 1) * (traits[3] ? 3 : 1);
        double metaBonus = 1 + 0.2 * metaSpeed;
        return civBonus * traitBonus * metaBonus * dinoBonus();
    }

    private double dinoBonus() {
        return 1 + 0.02 * dinoCardLevels() + 0.2 * dinoPrestige;
    }

    private int dinoBonusPercent() {
        return (int) Math.round((dinoBonus() - 1) * 100);
    }

    private int civCount() {
        int n = 0;
        for (boolean b : civ) if (b) n++;
        return n;
    }

    private double entropyRate() {
        double base = 0;
        for (int i = 0; i < gens.length; i++) base += GEN_PROD[i] * gens[i];
        return base * globalMultiplier() * (traits[2] ? 2 : 1);
    }

    private double ideaRate() {
        return gens[9] * 5 * globalMultiplier();
    }

    private double clickPower() {
        int totalGens = 0;
        for (int n : gens) totalGens += n;
        return (1 + totalGens * 0.35) * globalMultiplier()
                * (traits[1] ? 3 : 1) * (1 + 0.25 * metaClick);
    }

    private double ideaClickPower() {
        return (1 + civCount() * 0.5) * globalMultiplier();
    }

    private double fossilRate() {
        double base = singularities > 0 ? 0.5 : 0;
        return base + dinoCardLevels() * 0.35 + dinoPrestige * 0.3;
    }

    private int dinoCardLevels() {
        int n = 0;
        for (int c : dinoCards) n += c;
        return n;
    }

    private void doEntropyClick() {
        double gain = clickPower();
        entropy += gain;
        totalEntropy += gain;
        clickButton.animate().scaleX(0.96f).scaleY(0.96f).setDuration(60)
                .withEndAction(() -> clickButton.animate().scaleX(1f).scaleY(1f)
                        .setDuration(110).start()).start();
        entropyText.animate().scaleX(1.06f).scaleY(1.06f).setDuration(70)
                .withEndAction(() -> entropyText.animate().scaleX(1f).scaleY(1f)
                        .setDuration(120).start()).start();
        if (evolutionView != null) evolutionView.pulse();
        clickButton.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
        floatText("+" + format(gain));
        updateUi();
        save();
    }

    private void doIdeaClick() {
        if (gens[9] <= 0) return;
        double gain = ideaClickPower();
        ideas += gain;
        totalIdeas += gain;
        ideaButton.animate().scaleX(0.96f).scaleY(0.96f).setDuration(60)
                .withEndAction(() -> ideaButton.animate().scaleX(1f).scaleY(1f)
                        .setDuration(110).start()).start();
        ideaButton.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
        floatText("+" + format(gain) + " 想法");
        updateUi();
        save();
    }

    private void floatText(String text) {
        if (overlay == null || clickButton == null) return;
        int[] b = new int[2];
        int[] s = new int[2];
        clickButton.getLocationOnScreen(b);
        stage.getLocationOnScreen(s);
        TextView f = Ui.text(this, text, 17, Ui.PRIMARY, true);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Math.max(0, b[0] - s[0] + clickButton.getWidth() / 2
                - Ui.dp(this, 22) + (int) (Math.random() * Ui.dp(this, 42)));
        lp.topMargin = Math.max(0, b[1] - s[1] - Ui.dp(this, 8));
        overlay.addView(f, lp);
        f.animate().translationY(-Ui.dp(this, 82)).alpha(0f).setDuration(680)
                .withEndAction(() -> overlay.removeView(f)).start();
    }

    private void buyGenerator(int index) {
        if (!unlocked(index)) {
            Ui.toast(this, "需要 " + GEN_NAMES[index - 1] + " ×5 才能解锁");
            return;
        }
        double cost = generatorCost(index);
        if (entropy < cost) {
            Ui.toast(this, "熵不够，还差 " + format(cost - entropy));
            return;
        }
        entropy -= cost;
        gens[index]++;
        genRows[index].animate().scaleX(1.02f).scaleY(1.02f).setDuration(80)
                .withEndAction(() -> genRows[index].animate().scaleX(1f).scaleY(1f)
                        .setDuration(120).start()).start();
        if (evolutionView != null) evolutionView.setEra(speciesIndex());
        updateUi();
        save();
    }

    private void buyTrait(int index) {
        if (traits[index]) {
            Ui.toast(this, "这个词条已经获得");
            return;
        }
        if (entropy < TRAIT_COST[index]) {
            Ui.toast(this, "熵不够，还差 " + format(TRAIT_COST[index] - entropy));
            return;
        }
        entropy -= TRAIT_COST[index];
        traits[index] = true;
        Ui.toast(this, "获得词条：" + TRAIT_NAMES[index]);
        updateUi();
        save();
    }

    private void buyCiv(int index) {
        if (civ[index]) {
            Ui.toast(this, "这个文明节点已经解锁");
            return;
        }
        if (gens[9] <= 0) {
            Ui.toast(this, "需要先出现人类");
            return;
        }
        if (index > 0 && !civ[index - 1]) {
            Ui.toast(this, "需要先解锁 " + CIV_NAMES[index - 1]);
            return;
        }
        if (ideas < CIV_COST[index]) {
            Ui.toast(this, "想法不够，还差 " + format(CIV_COST[index] - ideas));
            return;
        }
        ideas -= CIV_COST[index];
        civ[index] = true;
        Ui.toast(this, "文明推进：" + CIV_NAMES[index]);
        updateUi();
        save();
    }

    private int metaCost(int index) {
        int level = index == 0 ? metaSpeed : index == 1 ? metaOffline : metaClick;
        return 1 + level;
    }

    private void buyMeta(int index) {
        int cost = metaCost(index);
        if (metabits < cost) {
            Ui.toast(this, "元比特不够，需要 " + cost);
            return;
        }
        metabits -= cost;
        if (index == 0) metaSpeed++;
        else if (index == 1) metaOffline++;
        else metaClick++;
        Ui.toast(this, "现实引擎升级");
        updateUi();
        save();
    }

    private int metabitGain() {
        return (int) (Math.sqrt(totalEntropy / 1e8)
                + Math.sqrt(totalIdeas / 1e6));
    }

    private void confirmPrestige() {
        if (!civ[6]) {
            Ui.toast(this, "需要先完成火星殖民");
            return;
        }
        int gain = metabitGain();
        if (gain <= 0) {
            Ui.toast(this, "累计资源不足，先多积累一些");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("奇点重置")
                .setMessage("获得 " + gain + " 元比特。\n\n"
                        + "会清空熵、想法、生命升级、词条和文明节点；"
                        + "元比特、现实引擎和恐龙山谷保留。")
                .setNegativeButton("再想想", null)
                .setPositiveButton("确认重置", (d, w) -> doPrestige(gain))
                .show();
    }

    private void doPrestige(int gain) {
        metabits += gain;
        singularities++;
        entropy = 0;
        totalEntropy = 0;
        ideas = 0;
        totalIdeas = 0;
        gens = new int[10];
        civ = new boolean[7];
        traits = new boolean[4];
        lastSpecies = 0;
        if (evolutionView != null) evolutionView.setEra(0);
        save();
        updateUi();
        Ui.toast(this, "奇点重置完成：+" + gain + " 元比特");
    }

    // ---- dino sub-simulation ----

    private void openDinoPack() {
        if (singularities <= 0) {
            Ui.toast(this, "完成第一次奇点重置后解锁中生代山谷");
            return;
        }
        double cost = 25 + dinoCardLevels() * 6;
        if (fossils < cost) {
            Ui.toast(this, "化石不够，还差 " + format(cost - fossils));
            return;
        }
        fossils -= cost;
        int card = random.nextInt(DINO_NAMES.length);
        dinoCards[card]++;
        Ui.toast(this, "获得卡牌：" + DINO_NAMES[card] + " Lv." + dinoCards[card]);
        updateUi();
        save();
    }

    private void resetDinoValley() {
        if (dinoCardLevels() < 20) {
            Ui.toast(this, "卡牌总等级达到 20 后才能小行星重置");
            return;
        }
        dinoPrestige++;
        dinoCards = new int[6];
        fossils = 0;
        save();
        updateUi();
        Ui.toast(this, "小行星重置：中生代山谷等级 " + dinoPrestige);
    }

    private void showDinoCards() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(this, 18), Ui.dp(this, 4), Ui.dp(this, 18), Ui.dp(this, 8));
        for (int i = 0; i < DINO_NAMES.length; i++) {
            TextView row = Ui.text(this, DINO_NAMES[i] + "   Lv." + dinoCards[i],
                    13, Ui.TEXT, false);
            row.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
            box.addView(row);
        }
        new AlertDialog.Builder(this)
                .setTitle("中生代卡牌")
                .setView(box)
                .setPositiveButton("关闭", null)
                .show();
    }

    // ---- ui ----

    private void updateUi() {
        if (entropyText == null) return;
        entropyText.setText(format(entropy));
        rateText.setText("每秒 +" + format(entropyRate())
                + " · 点击 +" + format(clickPower())
                + " · 中生代 +" + dinoBonusPercent() + "%");
        ideasText.setText("想法 " + format(ideas) + " · +" + format(ideaRate()) + " / 秒");
        clickButton.setText("采集熵 +" + format(clickPower()));
        ideaButton.setVisibility(gens[9] > 0 ? View.VISIBLE : View.GONE);
        if (gens[9] > 0) ideaButton.setText("产生想法 +" + format(ideaClickPower()));

        for (int i = 0; i < GEN_NAMES.length; i++) {
            genCounts[i].setText("×" + gens[i]);
            boolean unlock = unlocked(i);
            boolean afford = entropy >= generatorCost(i);
            genPrices[i].setText(unlock ? format(generatorCost(i)) : "锁");
            genPrices[i].setTextColor(unlock && afford ? Ui.PRIMARY : Ui.FAINT);
            genPrices[i].setAlpha(unlock && afford ? 1f : 0.55f);
            genRows[i].setAlpha(unlock ? 1f : 0.45f);
        }
        for (int i = 0; i < TRAIT_NAMES.length; i++) {
            traitPrices[i].setText(traits[i] ? "已获得" : format(TRAIT_COST[i]));
            traitPrices[i].setTextColor(traits[i] ? Ui.GREEN
                    : (entropy >= TRAIT_COST[i] ? Ui.PRIMARY : Ui.FAINT));
            traitPrices[i].setAlpha(traits[i] || entropy >= TRAIT_COST[i] ? 1f : 0.55f);
        }
        for (int i = 0; i < CIV_NAMES.length; i++) {
            civPrices[i].setText(civ[i] ? "已完成" : format(CIV_COST[i]));
            civPrices[i].setTextColor(civ[i] ? Ui.GREEN
                    : (ideas >= CIV_COST[i] ? Ui.PRIMARY : Ui.FAINT));
            civPrices[i].setAlpha(civ[i] || ideas >= CIV_COST[i] ? 1f : 0.55f);
        }
        metabitsText.setText("元比特 " + metabits + " · 奇点重置 " + singularities + " 次");
        metaPrices[0].setText(metaCost(0) + " 元比特");
        metaPrices[1].setText(metaCost(1) + " 元比特");
        metaPrices[2].setText(metaCost(2) + " 元比特");
        int gain = metabitGain();
        prestigeInfo.setText("本局累计熵 " + format(totalEntropy)
                + " · 累计想法 " + format(totalIdeas)
                + "\n奇点重置可获得 " + gain + " 元比特"
                + (civ[6] ? "" : "（需完成火星殖民）"));

        if (singularities > 0) {
            dinoInfo.setText("化石 " + format(fossils) + " · +" + format(fossilRate())
                    + " / 秒 · 山谷等级 " + dinoPrestige
                    + " · 卡牌总等级 " + dinoCardLevels()
                    + "\n主模拟全产出 +" + dinoBonusPercent() + "%");
            StringBuilder levels = new StringBuilder();
            for (int i = 0; i < DINO_NAMES.length; i++) {
                if (dinoCards[i] > 0) {
                    if (levels.length() > 0) levels.append(" · ");
                    levels.append(DINO_NAMES[i]).append(" Lv.").append(dinoCards[i]);
                }
            }
            dinoCardsText.setText(levels.length() == 0 ? "还没有卡牌，先用化石开包。" : levels.toString());
        } else {
            dinoInfo.setText("完成第一次奇点重置后解锁");
            dinoCardsText.setText("");
        }

        if (evolutionView != null) evolutionView.setEra(speciesIndex());
        if (traitPrices[0] != null) {
            traitPrices[0].setAlpha(traits[0] || entropy >= TRAIT_COST[0] ? 1f : 0.55f);
        }
    }

    private void load() {
        android.content.SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        entropy = parse(sp.getString("entropy", "0"));
        totalEntropy = parse(sp.getString("totalEntropy", "0"));
        ideas = parse(sp.getString("ideas", "0"));
        totalIdeas = parse(sp.getString("totalIdeas", "0"));
        for (int i = 0; i < gens.length; i++) gens[i] = sp.getInt("gen" + i, 0);
        for (int i = 0; i < civ.length; i++) civ[i] = sp.getBoolean("civ" + i, false);
        for (int i = 0; i < traits.length; i++) traits[i] = sp.getBoolean("trait" + i, false);
        metabits = sp.getInt("metabits", 0);
        metaSpeed = sp.getInt("metaSpeed", 0);
        metaOffline = sp.getInt("metaOffline", 0);
        metaClick = sp.getInt("metaClick", 0);
        singularities = sp.getInt("singularities", 0);
        fossils = parse(sp.getString("fossils", "0"));
        dinoPrestige = sp.getInt("dinoPrestige", 0);
        for (int i = 0; i < dinoCards.length; i++) dinoCards[i] = sp.getInt("dino" + i, 0);
        lastSave = sp.getLong("lastSave", System.currentTimeMillis());
        long elapsed = Math.max(0, System.currentTimeMillis() - lastSave);
        long seconds = elapsed / 1000;
        offlineEntropy = entropyRate() * seconds * (1 + 0.25 * metaOffline);
        offlineIdeas = ideaRate() * seconds * (1 + 0.25 * metaOffline);
        offlineFossils = fossilRate() * seconds;
        entropy += offlineEntropy;
        totalEntropy += offlineEntropy;
        ideas += offlineIdeas;
        totalIdeas += offlineIdeas;
        fossils += offlineFossils;
        sanitize();
        lastEra = speciesIndex();
    }

    private void sanitize() {
        entropy = finite(entropy);
        totalEntropy = finite(totalEntropy);
        ideas = finite(ideas);
        totalIdeas = finite(totalIdeas);
        fossils = finite(fossils);
        if (totalEntropy < entropy) totalEntropy = entropy;
        if (totalIdeas < ideas) totalIdeas = ideas;
    }

    private double finite(double value) {
        if (!Double.isFinite(value) || value < 0) return 1e300;
        return Math.min(value, 1e300);
    }

    private void save() {
        if (resetting) return;
        lastSave = System.currentTimeMillis();
        android.content.SharedPreferences.Editor e = getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString("entropy", Double.toString(entropy))
                .putString("totalEntropy", Double.toString(totalEntropy))
                .putString("ideas", Double.toString(ideas))
                .putString("totalIdeas", Double.toString(totalIdeas))
                .putInt("metabits", metabits)
                .putInt("metaSpeed", metaSpeed)
                .putInt("metaOffline", metaOffline)
                .putInt("metaClick", metaClick)
                .putInt("singularities", singularities)
                .putString("fossils", Double.toString(fossils))
                .putInt("dinoPrestige", dinoPrestige)
                .putLong("lastSave", lastSave);
        for (int i = 0; i < gens.length; i++) e.putInt("gen" + i, gens[i]);
        for (int i = 0; i < civ.length; i++) e.putBoolean("civ" + i, civ[i]);
        for (int i = 0; i < traits.length; i++) e.putBoolean("trait" + i, traits[i]);
        for (int i = 0; i < dinoCards.length; i++) e.putInt("dino" + i, dinoCards[i]);
        e.apply();
    }

    private void startTicker() {
        ticking = true;
        handler.removeCallbacks(ticker);
        lastTick = System.currentTimeMillis();
        handler.post(ticker);
    }

    private void applyOfflineOnResume() {
        long now = System.currentTimeMillis();
        long elapsed = Math.max(0, now - lastSave);
        long seconds = elapsed / 1000;
        if (seconds >= 5) {
            double e = entropyRate() * seconds * (1 + 0.25 * metaOffline);
            double i = ideaRate() * seconds * (1 + 0.25 * metaOffline);
            double f = fossilRate() * seconds;
            entropy += e;
            totalEntropy += e;
            ideas += i;
            totalIdeas += i;
            fossils += f;
            sanitize();
            updateUi();
            if (e > 0.5) Ui.toast(this, "离线收益：熵 +" + format(e));
        }
        lastSave = now;
    }

    private double parse(String value) {
        try {
            return Double.parseDouble(value);
        } catch (Exception e) {
            return 0;
        }
    }

    private String format(double value) {
        if (!Double.isFinite(value)) return "∞";
        if (value < 0) return "-" + format(-value);
        if (value < 1000) {
            return value < 10 ? String.format(Locale.ROOT, "%.2f", value)
                    : String.format(Locale.ROOT, "%.0f", value);
        }
        String[] units = {"K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No",
                "Dc", "Ud", "Dd", "Td", "Qad", "Qid", "Sxd", "Spd", "Ocd", "Nod", "Vg"};
        double v = value;
        int unit = -1;
        while (v >= 1000 && unit < units.length - 1) {
            v /= 1000;
            unit++;
        }
        if (unit >= units.length - 1 && v >= 1000) {
            return String.format(Locale.ROOT, "%.2e", value);
        }
        return String.format(Locale.ROOT, "%.2f%s", v, units[Math.max(0, unit)]);
    }

    @Override
    protected void onPause() {
        ticking = false;
        handler.removeCallbacks(ticker);
        save();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyOfflineOnResume();
        startTicker();
    }

    @Override
    protected void onDestroy() {
        ticking = false;
        handler.removeCallbacksAndMessages(null);
        save();
        super.onDestroy();
    }
}
