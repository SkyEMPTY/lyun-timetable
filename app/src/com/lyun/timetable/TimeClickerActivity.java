package com.lyun.timetable;

import android.animation.ObjectAnimator;
import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Native port of the original time-clicker buildings, upgrades, and achievements. */
public class TimeClickerActivity extends Activity {

    private static final String PREFS = "time_clicker_full_v1";
    private static final String[] IDS = {
            "manual_extractor", "auto_clicker", "alarm_clock", "graphics_card", "cpu",
            "genshin_impact", "prism", "time_resistor", "grandmother_clock", "schrodinger_box",
            "recursive_copier", "js_console", "save_editor", "fourth_wall_breaker", "real_time_machine"
    };
    private static final String[] NAMES = {
            "手动提取器", "自动点击臂", "闹钟", "显卡", "CPU", "原神", "三棱镜", "时间电阻",
            "祖母钟", "薛定谔的猫箱", "递归复制机", "JavaScript Console", "存档读取器",
            "第四面墙粉碎器", "真正的时光机"
    };
    private static final String[] ICONS = {
            "👆", "🦾", "⏰", "🎮", "💻", "🎲", "🔻", "⚡", "🕰", "📦",
            "♾", "💻", "💾", "🧱", "🚀"
    };
    private static final double[] COST = {
            15, 15, 50, 500, 3_000, 50_000, 1_000_000, 20_000_000,
            400_000_000, 10_000_000_000d, 300_000_000_000d, 10_000_000_000_000d,
            100_000_000_000_000d, 10_000_000_000_000_000d, 1_000_000_000_000_000_000d
    };
    private static final double[] PROD = {
            0, 0, 1, 8, 47, 420, 5_000, 62_500, 770_000,
            11_700_000, 214_000_000, 4_500_000_000d, 29_400_000_000d,
            1_920_000_000_000d, 125_000_000_000_000d
    };
    private static final int[] TYPE = {0, 1, 2, 2, 2, 2, 2, 2, 2, 2, 3, 2, 2, 2, 2};

    private double energy;
    private double totalEnergy;
    private int manualClicks;
    private int[] counts = new int[15];
    private boolean[] bought = new boolean[64];
    private int buyAmount = 1;
    private boolean autoBuy = true;
    private long lastAutoBuy;
    private double clickMultiplier = 1;
    private double globalMultiplier = 1;
    private double clickPercentage;
    private double recursiveBoost = 1;
    private final boolean[] alarmSynergy = new boolean[15];
    private final double[] buildingMultiplier = new double[15];
    private long lastSave;
    private long lastTick;
    private long lastAutoTick;
    private double offlineGain;
    private final List<Upgrade> upgrades = new ArrayList<>();

    private FrameLayout overlay;
    private TimeClickerView clockView;
    private TextView energyText;
    private TextView rateText;
    private TextView clickButton;
    private TextView progressText;
    private ProgressBar progressBar;
    private TextView achievementText;
    private final TextView[] countsText = new TextView[15];
    private final TextView[] productionTexts = new TextView[15];
    private final TextView[] prices = new TextView[15];
    private final LinearLayout[] rows = new LinearLayout[15];
    private final LinearLayout upgradeBox;
    private final TextView[] upgradeNames = new TextView[512];
    private final TextView[] upgradePrices = new TextView[512];
    private final LinearLayout[] upgradeRows = new LinearLayout[512];
    private final LinearLayout[] buildGroupRows = new LinearLayout[15];
    private final TextView[] buildGroupNames = new TextView[15];
    private final TextView[] buildGroupPrices = new TextView[15];
    private LinearLayout globalUpgradeRow;
    private TextView globalUpgradeName;
    private TextView globalUpgradePrice;
    private final TextView[] amountChips = new TextView[4];
    private TextView autoBuyButton;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean ticking = false;
    private int lastAchievementCount = -1;
    private ObjectAnimator progressAnimator;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!ticking) return;
            long now = System.currentTimeMillis();
            double seconds = Math.max(0, (now - lastTick) / 1000.0);
            lastTick = now;
            double gain = rate() * seconds;
            energy += gain;
            totalEnergy += gain;
            if (counts[1] > 0 && now - lastAutoTick >= 10_000) {
                lastAutoTick = now;
                energy += clickPower() * counts[1];
                totalEnergy += clickPower() * counts[1];
            }
            if (autoBuy && now - lastAutoBuy >= 1000) {
                lastAutoBuy = now;
                autoPurchase();
            }
            sanitize();
            checkAchievements();
            updateUi();
            handler.postDelayed(this, 500);
        }
    };

    public TimeClickerActivity() {
        for (int i = 0; i < buildingMultiplier.length; i++) buildingMultiplier[i] = 1;
        upgradeBox = null;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loadUpgradeData();
        load();
        Ui.setStatusBar(this, 0xFFF8F9FA, true);
        Ui.setNavigationBar(this, 0xFFFFFFFF, false);
        buildUi();
        updateUi();
        if (offlineGain > 0.5) Ui.toast(this, "离线收益 +" + format(offlineGain));
        lastTick = System.currentTimeMillis();
        lastAutoTick = lastTick;
        lastSave = lastTick;
        startTicker();
    }

    private void loadUpgradeData() {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                getAssets().open("timeclicker/upgrades_native.txt"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] p = line.split("\t", -1);
                if (p.length < 7) continue;
                Upgrade u = new Upgrade();
                u.id = p[0];
                u.name = p[1];
                u.description = p[2];
                u.cost = Double.parseDouble(p[3]);
                u.requiredBuilding = indexOf(p[4]);
                u.requiredCount = p[5].isEmpty() ? 0 : Integer.parseInt(p[5]);
                u.effects = p[6];
                upgrades.add(u);
            }
        } catch (Exception ignored) {
        }
        buildDynamicUpgrades();
    }

    private void buildDynamicUpgrades() {
        int[] thresholds = {1, 5, 25, 50, 100, 150, 200, 250, 300, 350, 400, 500, 600, 700, 800, 900, 1000};
        double[] fixed = {50, 500, 3000, 50000, 1000000, 20000000, 400000000, 10000000000d,
                300000000000d, 10000000000000d, 100000000000000d, 10000000000000000d,
                1000000000000000000d};
        for (int b = 2; b < 15; b++) {
            for (int t : thresholds) {
                if (hasUpgrade(b, t)) continue;
                Upgrade u = new Upgrade();
                u.id = IDS[b] + "_auto_" + t;
                u.name = NAMES[b] + "·阶段" + t;
                u.description = NAMES[b] + "的产量翻倍";
                u.cost = bulkCostFor(fixed[b - 2], t);
                u.requiredBuilding = b;
                u.requiredCount = t;
                u.effects = "D:" + IDS[b];
                upgrades.add(u);
            }
        }
        for (int b = 3; b < 15; b++) {
            Upgrade u = new Upgrade();
            u.id = "alarm_synergy_" + IDS[b];
            u.name = "时计联动·" + NAMES[b];
            u.description = "每个闹钟使" + NAMES[b] + "产量 +1%";
            u.cost = COST[b] * 4;
            u.requiredBuilding = 1;
            u.requiredCount = 1;
            u.requiredBuilding2 = b;
            u.requiredCount2 = 10;
            u.effects = "S:" + IDS[b];
            upgrades.add(u);
        }
        Upgrade combo1 = new Upgrade();
        combo1.id = "combo_prism_resistor";
        combo1.name = "光电耦合";
        combo1.description = "三棱镜与时间电阻产量各 +50%";
        combo1.cost = 50_000_000;
        combo1.requiredBuilding = 6;
        combo1.requiredCount = 5;
        combo1.requiredBuilding2 = 7;
        combo1.requiredCount2 = 5;
        combo1.effects = "B:prism:0.5;B:time_resistor:0.5";
        upgrades.add(combo1);
        Upgrade combo2 = new Upgrade();
        combo2.id = "combo_js_save";
        combo2.name = "回溯编译";
        combo2.description = "JavaScript Console 与存档读取器产量各 +50%";
        combo2.cost = 50_000_000_000_000d;
        combo2.requiredBuilding = 11;
        combo2.requiredCount = 1;
        combo2.requiredBuilding2 = 12;
        combo2.requiredCount2 = 1;
        combo2.effects = "B:js_console:0.5;B:save_editor:0.5";
        upgrades.add(combo2);
        for (int i = 0; i < 120; i++) {
            Upgrade u = new Upgrade();
            u.id = "global_tier_" + i;
            u.cost = 1000 * Math.pow(2, i);
            int mod = i % 10;
            double factor = mod == 0 ? 1.10 : mod == 5 ? 1.05
                    : (mod == 2 || mod == 4 || mod == 6 || mod == 8) ? 1.03 : 1.02;
            String tag = factor == 1.10 ? "临界跃迁" : factor == 1.05 ? "相位进位"
                    : factor == 1.03 ? "谐波整流" : "噪声抑制";
            u.name = tag + " · x" + String.format(Locale.ROOT, "%.2f", factor);
            u.description = "所有建筑产量 ×" + String.format(Locale.ROOT, "%.2f", factor);
            u.effects = "G:" + (factor - 1);
            upgrades.add(u);
        }
        upgrades.sort((a, b) -> Double.compare(a.cost, b.cost));
    }

    private boolean hasUpgrade(int building, int count) {
        for (Upgrade u : upgrades) {
            if (u.requiredBuilding == building && u.requiredCount == count
                    && "D".equals(u.effects.substring(0, 1))) return true;
        }
        return false;
    }

    private double bulkCostFor(double base, int count) {
        return Math.max(base * 2, Math.floor(base * Math.pow(count, 1.15) * 6));
    }

    private int indexOf(String id) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i;
        return -1;
    }

    private void buildUi() {
        FrameLayout stage = new FrameLayout(this);
        stage.setBackgroundColor(0xFFF8F9FA);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        stage.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        root.addView(bar);
        View back = new IconView(this, IconView.Kind.BACK, 0xFF212529);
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
        tc.addView(Ui.text(this, "时光机修复计划", 18, 0xFF212529, true));
        tc.addView(Ui.text(this, "完整原生版 · 原版数据", 9.5f, 0xFF6C757D, false));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 24));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackground(Ui.round(0xFFFFFFFF, Ui.dp(this, 12)));
        header.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        content.addView(header);
        TextView title = Ui.text(this, "🕰️ 时光机修复计划", 20, 0xFF495057, true);
        title.setGravity(Gravity.CENTER_HORIZONTAL);
        header.addView(title);

        LinearLayout status = new LinearLayout(this);
        status.setOrientation(LinearLayout.HORIZONTAL);
        status.setPadding(0, Ui.dp(this, 10), 0, 0);
        header.addView(status);
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        status.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        left.addView(Ui.text(this, "时间能量", 9.5f, 0xFF6C757D, false));
        energyText = Ui.text(this, "0", 25, 0xFF007BFF, true);
        energyText.setSingleLine(true);
        energyText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        energyText.setAutoSizeTextTypeUniformWithConfiguration(14, 25, 1,
                android.util.TypedValue.COMPLEX_UNIT_SP);
        left.addView(energyText);
        rateText = Ui.text(this, "每秒 +0", 10, 0xFF007BFF, true);
        left.addView(rateText);
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);
        right.setGravity(Gravity.END);
        status.addView(right);
        right.addView(Ui.text(this, "修复进度", 9, 0xFF6C757D, false));
        progressText = Ui.text(this, "0.00%", 16, 0xFF495057, true);
        progressText.setGravity(Gravity.END);
        right.addView(progressText);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(10000);
        progressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(0xFF007BFF));
        progressBar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFFE9ECEF));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 8));
        plp.topMargin = Ui.dp(this, 8);
        header.addView(progressBar, plp);

        LinearLayout clickCard = new LinearLayout(this);
        clickCard.setOrientation(LinearLayout.VERTICAL);
        clickCard.setGravity(Gravity.CENTER);
        clickCard.setBackground(Ui.round(0xFFFFFFFF, Ui.dp(this, 12)));
        clickCard.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 16));
        LinearLayout.LayoutParams cclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cclp.topMargin = Ui.dp(this, 10);
        content.addView(clickCard, cclp);
        clockView = new TimeClickerView(this);
        clickCard.addView(clockView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 180)));
        clickButton = Ui.text(this, "点击时光机", 15, 0xFFFFFFFF, true);
        clickButton.setGravity(Gravity.CENTER);
        clickButton.setSingleLine(true);
        clickButton.setBackground(Ui.ripple(0xFF007BFF, Ui.dp(this, 28), 0x40FFFFFF));
        clickButton.setClickable(true);
        clickButton.setOnClickListener(v -> doClick());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 50));
        clp.topMargin = Ui.dp(this, 8);
        clickCard.addView(clickButton, clp);

        LinearLayout amountRow = new LinearLayout(this);
        amountRow.setOrientation(LinearLayout.HORIZONTAL);
        amountRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams arlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arlp.topMargin = Ui.dp(this, 10);
        content.addView(amountRow, arlp);
        amountRow.addView(Ui.text(this, "购买数量", 11, 0xFF495057, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        int[] amounts = {1, 10, 50, 100};
        for (int i = 0; i < amounts.length; i++) {
            final int amount = amounts[i];
            TextView chip = Ui.text(this, "×" + amount, 10, 0xFF6C757D, true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(Ui.dp(this, 9), Ui.dp(this, 6), Ui.dp(this, 9), Ui.dp(this, 6));
            chip.setBackground(Ui.round(0xFFE9ECEF, 99));
            chip.setClickable(true);
            chip.setOnClickListener(v -> {
                buyAmount = amount;
                updateUi();
            });
            amountChips[i] = chip;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(this, 31));
            lp.leftMargin = Ui.dp(this, 4);
            amountRow.addView(chip, lp);
        }

        autoBuyButton = Ui.text(this, "自动购买建筑：关", 10, 0xFF6C757D, true);
        autoBuyButton.setGravity(Gravity.CENTER);
        autoBuyButton.setBackground(Ui.round(0xFFE9ECEF, 99));
        autoBuyButton.setClickable(true);
        autoBuyButton.setOnClickListener(v -> {
            autoBuy = !autoBuy;
            lastAutoBuy = System.currentTimeMillis();
            updateUi();
            save();
        });
        LinearLayout.LayoutParams ablp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 34));
        ablp.topMargin = Ui.dp(this, 8);
        content.addView(autoBuyButton, ablp);

        addSection(content, "⚙️ 建筑");
        LinearLayout buildCard = card(content);
        for (int i = 0; i < NAMES.length; i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(this, 11), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
            row.setBackground(Ui.ripple(0xFFF8F9FA, Ui.dp(this, 8), 0x10007BFF));
            row.setClickable(true);
            row.setOnClickListener(v -> buyBuilding(index));
            rows[i] = row;
            buildCard.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView icon = Ui.text(this, ICONS[i], 16, 0xFF007BFF, false);
            icon.setGravity(Gravity.CENTER);
            row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 29), Ui.dp(this, 29)));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(Ui.text(this, NAMES[i], 11.5f, 0xFF495057, true));
            productionTexts[i] = Ui.text(this, productionText(i), 8.3f, 0xFF6C757D, false);
            col.addView(productionTexts[i]);
            countsText[i] = Ui.text(this, "×0", 9, 0xFF6C757D, true);
            countsText[i].setPadding(0, 0, Ui.dp(this, 5), 0);
            row.addView(countsText[i]);
            prices[i] = Ui.text(this, "", 10, 0xFF007BFF, true);
            row.addView(prices[i]);
            divider(buildCard, 0xFFE9ECEF);
        }

        addSection(content, "⬆️ 升级");
        LinearLayout upCard = card(content);
        TextView groupTitle = Ui.text(this, "建筑强化", 11, 0xFF495057, true);
        groupTitle.setPadding(Ui.dp(this, 11), Ui.dp(this, 9), Ui.dp(this, 11), Ui.dp(this, 4));
        upCard.addView(groupTitle);
        for (int b = 2; b < 15; b++) {
            final int building = b;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(this, 11), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
            row.setBackground(Ui.ripple(0xFFFFF3CD, Ui.dp(this, 8), 0x20FFC107));
            row.setClickable(true);
            row.setOnClickListener(v -> buyNextBuildingUpgrade(building));
            buildGroupRows[b] = row;
            upCard.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            buildGroupNames[b] = Ui.text(this, NAMES[b] + "强化", 11.5f, 0xFF495057, true);
            col.addView(buildGroupNames[b]);
            buildGroupPrices[b] = Ui.text(this, "", 10, 0xFF007BFF, true);
            row.addView(buildGroupPrices[b]);
        }
        TextView globalTitle = Ui.text(this, "全局优化", 11, 0xFF495057, true);
        globalTitle.setPadding(Ui.dp(this, 11), Ui.dp(this, 10), Ui.dp(this, 11), Ui.dp(this, 4));
        upCard.addView(globalTitle);
        globalUpgradeRow = new LinearLayout(this);
        globalUpgradeRow.setOrientation(LinearLayout.HORIZONTAL);
        globalUpgradeRow.setGravity(Gravity.CENTER_VERTICAL);
        globalUpgradeRow.setPadding(Ui.dp(this, 11), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
        globalUpgradeRow.setBackground(Ui.ripple(0xFFFFF3CD, Ui.dp(this, 8), 0x20FFC107));
        globalUpgradeRow.setClickable(true);
        globalUpgradeRow.setOnClickListener(v -> buyNextGlobalUpgrade());
        upCard.addView(globalUpgradeRow);
        LinearLayout globalCol = new LinearLayout(this);
        globalCol.setOrientation(LinearLayout.VERTICAL);
        globalUpgradeRow.addView(globalCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        globalUpgradeName = Ui.text(this, "全局优化", 11.5f, 0xFF495057, true);
        globalCol.addView(globalUpgradeName);
        globalUpgradePrice = Ui.text(this, "", 10, 0xFF007BFF, true);
        globalUpgradeRow.addView(globalUpgradePrice);
        TextView specialTitle = Ui.text(this, "特殊升级", 11, 0xFF495057, true);
        specialTitle.setPadding(Ui.dp(this, 11), Ui.dp(this, 10), Ui.dp(this, 11), Ui.dp(this, 4));
        upCard.addView(specialTitle);
        for (int i = 0; i < upgrades.size(); i++) {
            final int index = i;
            Upgrade u = upgrades.get(i);
            if (u.effects.startsWith("D:") || u.id.startsWith("global_tier_")) continue;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(this, 11), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
            row.setBackground(Ui.ripple(0xFFFFF3CD, Ui.dp(this, 8), 0x20FFC107));
            row.setClickable(true);
            row.setOnClickListener(v -> buyUpgrade(index));
            upgradeRows[i] = row;
            upCard.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            upgradeNames[i] = Ui.text(this, u.name, 11.5f, 0xFF495057, true);
            col.addView(upgradeNames[i]);
            col.addView(Ui.text(this, u.description, 8.3f, 0xFF6C757D, false));
            upgradePrices[i] = Ui.text(this, format(u.cost), 10, 0xFF007BFF, true);
            row.addView(upgradePrices[i]);
            divider(upCard, 0xFFFFEAA7);
        }

        addSection(content, "🏆 成就");
        LinearLayout achCard = card(content);
        achievementText = Ui.text(this, "", 9.5f, 0xFF495057, false);
        achievementText.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        achCard.addView(achievementText);

        TextView credit = Ui.text(this, "原生完整数据版；不使用 WebView，不联网、不加广告。",
                8.5f, 0xFFADB5BD, false);
        credit.setGravity(Gravity.CENTER);
        credit.setPadding(0, Ui.dp(this, 14), 0, 0);
        content.addView(credit);

        overlay = new FrameLayout(this);
        overlay.setClickable(false);
        overlay.setFocusable(false);
        stage.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(stage);
        content.setAlpha(0f);
        content.setTranslationY(Ui.dp(this, 12));
        content.animate().alpha(1f).translationY(0f).setDuration(320).start();
    }

    private String productionText(int i) {
        if (TYPE[i] == 0) return "点击 ×" + String.format(Locale.ROOT, "%.2f", Math.pow(1.02, counts[i]));
        if (TYPE[i] == 1) return "每 10 秒自动点击";
        if (TYPE[i] == 3) return "数量越多，效率越高";
        return "+" + formatPower(actualProduction(i)) + " / 秒";
    }

    private void addSection(LinearLayout parent, String title) {
        TextView header = Ui.text(this, title, 14, 0xFF495057, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 14);
        parent.addView(header, lp);
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(0xFFFFFFFF, Ui.dp(this, 12)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 6);
        parent.addView(card, lp);
        return card;
    }

    private void divider(LinearLayout parent, int color) {
        View line = new View(this);
        line.setBackgroundColor(color);
        parent.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 0.7f)));
    }

    private boolean unlocked(int i) {
        return i < 5 || totalEnergy >= COST[i];
    }

    private double buildingCost(int i) {
        return Math.floor(COST[i] * Math.pow(1.15, counts[i]));
    }

    private double bulkCost(int i) {
        double sum = 0;
        for (int n = 0; n < buyAmount; n++) {
            sum += Math.floor(COST[i] * Math.pow(1.15, counts[i] + n));
        }
        return sum;
    }

    private double actualProduction(int i) {
        double base = PROD[i];
        if (TYPE[i] == 3 && counts[i] > 0) {
            base *= 1 + (counts[i] - 1) * 0.01;
        }
        return base * buildingMultiplier[i] * globalMultiplier
                * (i == 10 ? recursiveBoost : 1)
                * (alarmSynergy[i] ? 1 + 0.01 * counts[1] : 1);
    }

    private double rate() {
        double sum = 0;
        for (int i = 0; i < counts.length; i++) {
            if (TYPE[i] == 2 || TYPE[i] == 3) sum += actualProduction(i) * counts[i];
        }
        return sum;
    }

    private double clickPower() {
        double base = 1 + rate() * clickPercentage;
        return base * clickMultiplier;
    }

    private void doClick() {
        double gain = clickPower();
        energy += gain;
        totalEnergy += gain;
        manualClicks++;
        clickButton.animate().scaleX(0.98f).scaleY(0.98f).setDuration(60)
                .withEndAction(() -> clickButton.animate().scaleX(1f).scaleY(1f)
                        .setDuration(120).start()).start();
        pulse(energyText);
        clockView.pulse();
        floatText("+" + format(gain));
        checkAchievements();
        updateUi();
        save();
    }

    private double singleCost(int i) {
        return Math.floor(COST[i] * Math.pow(1.15, counts[i]));
    }

    private void autoPurchase() {
        for (int i = 14; i >= 0; i--) {
            if (!unlocked(i) || counts[i] >= 1000) continue;
            double c = singleCost(i);
            if (energy < c) continue;
            energy -= c;
            counts[i]++;
            if (TYPE[i] == 0) clickMultiplier = Math.pow(1.02, counts[i]);
            updateUi();
            save();
            return;
        }
    }

    private void buyBuilding(int i) {
        if (!unlocked(i)) {
            Ui.toast(this, "累计时间能量达到 " + format(COST[i]) + " 后解锁");
            return;
        }
        double cost = bulkCost(i);
        if (energy < cost) {
            Ui.toast(this, "时间能量不足，还差 " + format(cost - energy));
            return;
        }
        energy -= cost;
        counts[i] += buyAmount;
        if (TYPE[i] == 0) clickMultiplier = Math.pow(1.02, counts[i]);
        rows[i].animate().translationY(-Ui.dp(this, 2)).setDuration(80)
                .withEndAction(() -> rows[i].animate().translationY(0).setDuration(150).start()).start();
        pulse(countsText[i]);
        pulse(energyText);
        updateUi();
        save();
    }

    private void buyNextBuildingUpgrade(int building) {
        for (int i = 0; i < upgrades.size(); i++) {
            Upgrade u = upgrades.get(i);
            if (!u.purchased && u.requiredBuilding == building
                    && u.requiredBuilding2 < 0 && u.effects.startsWith("D:")) {
                if (counts[building] < u.requiredCount) {
                    Ui.toast(this, "需要 " + NAMES[building] + " ×" + u.requiredCount);
                    return;
                }
                buyUpgrade(i);
                return;
            }
        }
        Ui.toast(this, "该建筑强化已全部完成");
    }

    private void buyNextGlobalUpgrade() {
        for (int i = 0; i < upgrades.size(); i++) {
            Upgrade u = upgrades.get(i);
            if (!u.purchased && u.id.startsWith("global_tier_")) {
                buyUpgrade(i);
                return;
            }
        }
    }

    private void buyUpgrade(int i) {
        Upgrade u = upgrades.get(i);
        if (u.purchased) return;
        if (u.requiredBuilding >= 0 && counts[u.requiredBuilding] < u.requiredCount) {
            Ui.toast(this, "需要 " + NAMES[u.requiredBuilding] + " ×" + u.requiredCount);
            return;
        }
        if (u.requiredBuilding2 >= 0 && counts[u.requiredBuilding2] < u.requiredCount2) {
            Ui.toast(this, "需要 " + NAMES[u.requiredBuilding2] + " ×" + u.requiredCount2);
            return;
        }
        if (energy < u.cost) {
            Ui.toast(this, "时间能量不足，还差 " + format(u.cost - energy));
            return;
        }
        energy -= u.cost;
        u.purchased = true;
        applyEffect(u);
        Ui.toast(this, "获得升级：" + u.name);
        showUpgradePop(u.name);
        updateUi();
        save();
    }

    private void applyEffect(Upgrade u) {
        if (u.effects == null) return;
        for (String effect : u.effects.split(";")) {
            String[] p = effect.split(":");
            if (p.length == 2 && "D".equals(p[0])) {
                int idx = indexOf(p[1]);
                if (idx >= 0) buildingMultiplier[idx] *= 2;
            } else if (p.length == 2 && "C".equals(p[0])) {
                clickPercentage += Double.parseDouble(p[1]);
            } else if (p.length == 2 && "G".equals(p[0])) {
                globalMultiplier *= 1 + Double.parseDouble(p[1]);
            } else if (p.length == 3 && "B".equals(p[0])) {
                int idx = indexOf(p[1]);
                if (idx >= 0) buildingMultiplier[idx] += Double.parseDouble(p[2]);
            } else if ("R".equals(p[0])) {
                recursiveBoost *= 2;
            } else if ("S".equals(p[0])) {
                int idx = indexOf(p.length > 1 ? p[1] : "");
                if (idx >= 0) alarmSynergy[idx] = true;
            }
        }
    }

    private void checkAchievements() {
        int count = 0;
        if (manualClicks >= 100) count++;
        if (manualClicks >= 1000) count++;
        if (manualClicks >= 10000) count++;
        if (totalEnergy >= 1000) count++;
        if (totalEnergy >= 1_000_000) count++;
        if (achievementText != null) {
            achievementText.setText("已解锁 " + count + " / 5\n"
                    + "首次百击 · 千击大师 · 万击传说 · 千能收集者 · 百万能量");
            if (lastAchievementCount >= 0 && count > lastAchievementCount) {
                pulse(achievementText);
                floatCenter("🏆 成就解锁");
            }
            lastAchievementCount = count;
        }
    }

    private void updateUi() {
        if (energyText == null) return;
        energyText.setText(format(energy));
        rateText.setText("每秒 +" + formatPower(rate()));
        clickButton.setText("点击时光机  +" + formatPower(clickPower()));
        checkAchievements();
        for (int i = 0; i < NAMES.length; i++) {
            countsText[i].setText("×" + counts[i]);
            if (productionTexts[i] != null) productionTexts[i].setText(productionText(i));
            boolean open = unlocked(i);
            prices[i].setText(open ? format(bulkCost(i)) : "锁");
            prices[i].setTextColor(open && energy >= bulkCost(i) ? 0xFF28A745 : 0xFFADB5BD);
            rows[i].setAlpha(open ? 1f : 0.40f);
        }
        for (int b = 2; b < 15; b++) {
            int purchased = 0;
            int next = -1;
            for (int i = 0; i < upgrades.size(); i++) {
                Upgrade u = upgrades.get(i);
                if (u.requiredBuilding != b || u.requiredBuilding2 >= 0
                        || !u.effects.startsWith("D:")) continue;
                if (u.purchased) purchased++;
                else if (next < 0) next = i;
            }
            LinearLayout row = buildGroupRows[b];
            if (row == null) continue;
            row.setVisibility(next < 0 ? View.GONE : View.VISIBLE);
            if (next >= 0) {
                Upgrade u = upgrades.get(next);
                buildGroupNames[b].setText(NAMES[b] + "强化 · 已 " + purchased + " 阶");
                buildGroupPrices[b].setText(format(u.cost));
                buildGroupPrices[b].setTextColor(energy >= u.cost ? 0xFF28A745 : 0xFFADB5BD);
            }
        }
        int totalGlobal = 0;
        int globalPurchased = 0;
        int nextGlobal = -1;
        for (int i = 0; i < upgrades.size(); i++) {
            Upgrade u = upgrades.get(i);
            if (!u.id.startsWith("global_tier_")) continue;
            totalGlobal++;
            if (u.purchased) globalPurchased++;
            else if (nextGlobal < 0) nextGlobal = i;
        }
        if (globalUpgradeRow != null) {
            globalUpgradeRow.setVisibility(nextGlobal < 0 ? View.GONE : View.VISIBLE);
            if (nextGlobal >= 0) {
                Upgrade u = upgrades.get(nextGlobal);
                globalUpgradeName.setText("全局优化 · Lv." + (globalPurchased + 1)
                        + " / " + totalGlobal + "\n" + u.description);
                globalUpgradePrice.setText(format(u.cost));
                globalUpgradePrice.setTextColor(energy >= u.cost ? 0xFF28A745 : 0xFFADB5BD);
            }
        }
        for (int i = 0; i < upgrades.size(); i++) {
            Upgrade u = upgrades.get(i);
            LinearLayout row = upgradeRows[i];
            if (row == null) continue;
            boolean available = !u.purchased;
            row.setVisibility(available ? View.VISIBLE : View.GONE);
            if (available) {
                upgradePrices[i].setText(format(u.cost));
                upgradePrices[i].setTextColor(energy >= u.cost ? 0xFF28A745 : 0xFFADB5BD);
            }
        }
        int[] amounts = {1, 10, 50, 100};
        for (int i = 0; i < amountChips.length; i++) {
            boolean selected = buyAmount == amounts[i];
            amountChips[i].setTextColor(selected ? 0xFFFFFFFF : 0xFF6C757D);
            amountChips[i].setBackground(Ui.round(selected ? 0xFF007BFF : 0xFFE9ECEF, 99));
        }
        if (autoBuyButton != null) {
            autoBuyButton.setText(autoBuy ? "自动购买建筑：开" : "自动购买建筑：关");
            autoBuyButton.setTextColor(autoBuy ? 0xFFFFFFFF : 0xFF6C757D);
            autoBuyButton.setBackground(Ui.round(autoBuy ? 0xFF007BFF : 0xFFE9ECEF, 99));
        }
        double target = COST[14];
        double progress = Math.min(100, energy / target * 100);
        int targetProgress = (int) (progress * 100);
        if (progressAnimator != null) progressAnimator.cancel();
        progressAnimator = ObjectAnimator.ofInt(progressBar, "progress",
                progressBar.getProgress(), targetProgress).setDuration(360);
        progressAnimator.start();
        progressText.setText(String.format(Locale.ROOT, "%.2f%%", progress));
    }

    private void pulse(View view) {
        if (view == null) return;
        view.animate().scaleX(1.06f).scaleY(1.06f).setDuration(90)
                .withEndAction(() -> view.animate().scaleX(1f).scaleY(1f)
                        .setDuration(170).start()).start();
    }

    private void showUpgradePop(String name) {
        if (overlay == null) return;
        TextView f = Ui.text(this, "⬆ " + name, 13, 0xFFFFFFFF, true);
        f.setGravity(Gravity.CENTER);
        f.setPadding(Ui.dp(this, 18), Ui.dp(this, 10), Ui.dp(this, 18), Ui.dp(this, 10));
        f.setBackground(Ui.round(0xFF007BFF, Ui.dp(this, 12)));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        overlay.addView(f, lp);
        f.setScaleX(0.85f);
        f.setScaleY(0.85f);
        f.setAlpha(0f);
        f.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(160)
                .withEndAction(() -> f.animate().alpha(0f).translationY(-Ui.dp(this, 36))
                        .setDuration(420).withEndAction(() -> overlay.removeView(f)).start()).start();
    }

    private void floatCenter(String text) {
        if (overlay == null) return;
        TextView f = Ui.text(this, text, 16, 0xFF8A5A00, true);
        f.setPadding(Ui.dp(this, 16), Ui.dp(this, 9), Ui.dp(this, 16), Ui.dp(this, 9));
        f.setBackground(Ui.round(0xFFFFF3CD, Ui.dp(this, 12)));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        overlay.addView(f, lp);
        f.setScaleX(0.7f);
        f.setScaleY(0.7f);
        f.animate().scaleX(1.1f).scaleY(1.1f).setDuration(220)
                .withEndAction(() -> f.animate().scaleX(1f).scaleY(1f).alpha(0f)
                        .setDuration(500).withEndAction(() -> overlay.removeView(f)).start()).start();
    }

    private void floatText(String text) {
        if (overlay == null || clickButton == null) return;
        int[] b = new int[2];
        int[] s = new int[2];
        clickButton.getLocationOnScreen(b);
        overlay.getLocationOnScreen(s);
        TextView f = Ui.text(this, text, 17, 0xFF007BFF, true);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Math.max(0, b[0] - s[0] + clickButton.getWidth() / 2
                - Ui.dp(this, 22) + (int) (Math.random() * Ui.dp(this, 42)));
        lp.topMargin = Math.max(0, b[1] - s[1] - Ui.dp(this, 8));
        overlay.addView(f, lp);
        f.animate().translationY(-Ui.dp(this, 72)).scaleX(1.25f).scaleY(1.25f)
                .alpha(0f).setDuration(620)
                .withEndAction(() -> overlay.removeView(f)).start();
    }

    private void load() {
        android.content.SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        energy = parse(sp.getString("energy", "0"));
        totalEnergy = parse(sp.getString("total", "0"));
        manualClicks = sp.getInt("clicks", 0);
        autoBuy = sp.getBoolean("autoBuy_v2", true);
        for (int i = 0; i < counts.length; i++) counts[i] = sp.getInt("b" + i, 0);
        for (int i = 0; i < upgrades.size(); i++) {
            Upgrade u = upgrades.get(i);
            boolean purchased = sp.getBoolean("p_" + u.id, false);
            u.purchased = purchased;
            if (purchased) applyEffect(u);
        }
        clickMultiplier = Math.pow(1.02, counts[0]);
        lastSave = sp.getLong("lastSave", System.currentTimeMillis());
        long seconds = Math.max(0, System.currentTimeMillis() - lastSave) / 1000;
        offlineGain = rate() * seconds;
        energy += offlineGain;
        totalEnergy += offlineGain;
        sanitize();
    }

    private void sanitize() {
        energy = finite(energy);
        totalEnergy = finite(totalEnergy);
        if (totalEnergy < energy) totalEnergy = energy;
    }

    private double finite(double value) {
        if (!Double.isFinite(value) || value < 0) return 1e300;
        return Math.min(value, 1e300);
    }

    private void save() {
        android.content.SharedPreferences.Editor e = getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString("energy", Double.toString(energy))
                .putString("total", Double.toString(totalEnergy))
                .putInt("clicks", manualClicks)
                .putBoolean("autoBuy_v2", autoBuy)
                .putLong("lastSave", System.currentTimeMillis());
        for (int i = 0; i < counts.length; i++) e.putInt("b" + i, counts[i]);
        for (Upgrade u : upgrades) if (u.purchased) e.putBoolean("p_" + u.id, true);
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
        long seconds = Math.max(0, now - lastSave) / 1000;
        if (seconds >= 5) {
            double gain = rate() * seconds;
            if (gain > 0) {
                energy += gain;
                totalEnergy += gain;
                sanitize();
                updateUi();
            }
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

    private String formatPower(double value) {
        if (!Double.isFinite(value)) return "∞";
        if (value < 10) return String.format(Locale.ROOT, "%.2f", value);
        return format(value);
    }

    private String format(double value) {
        if (!Double.isFinite(value)) return "∞";
        if (value < 1000) return String.format(Locale.ROOT, "%.0f", value);
        String[] units = {"K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No", "Dc"};
        double v = value;
        int unit = -1;
        while (v >= 1000 && unit < units.length - 1) {
            v /= 1000;
            unit++;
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

    private static class Upgrade {
        String id;
        String name;
        String description;
        double cost;
        int requiredBuilding;
        int requiredCount;
        int requiredBuilding2 = -1;
        int requiredCount2;
        String effects;
        boolean purchased;
    }
}
