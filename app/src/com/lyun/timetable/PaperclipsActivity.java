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
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;

/**
 * A native incremental paperclip game inspired by Universal Paperclips.
 * No assets or code from the original game are included.
 */
public class PaperclipsActivity extends Activity {

    private static final String PREFS = "paperclips_game";
    private static final long BASE_OFFLINE_SECONDS = 8 * 3600;
    private static final String[] LINE_NAMES = {
            "回收站", "手工工坊", "自动车间", "线材基地", "区域工厂", "轨道工厂", "纳米装配"
    };
    private static final String[] LINE_ICONS = {"♻", "✂", "⚙", "🧵", "🏭", "🛰", "⚛"};
    private static final double[] LINE_BASE = {2, 12, 80, 500, 3_500, 25_000, 180_000};
    private static final double[] LINE_COST = {100, 2_500, 40_000, 800_000, 15_000_000, 250_000_000, 5_000_000_000d};
    private static final int MAX_LINE = 300;
    private static final double PRESTIGE_TOTAL = 1_000_000;
    private static final int PRESTIGE_REPUTATION = 100;
    private static final int MAX_AUTO = 200;
    private static final int MAX_FACTORY = 150;
    private static final int MAX_MARKETING = 100;
    private static final int MAX_MULTIPLIER = 30;

    private double clips;
    private double totalClips;
    private int cores;
    private int prestiges;
    private double upgradeCostMultiplier = 1.0;
    private int reputation;
    private int tokens;
    private boolean perkStart, perkManager, perkOverclock;
    private int autoCount, factoryCount, marketingCount, multiplierLevel;
    private boolean rAlloy, rLine, rLogistics, rAutoClick, rGlobal, rManager;
    private long lastSave;
    private double offlineGain;
    private long offlineSeconds;
    private long lastAutoBuy;
    private int lastMilestone;
    private double nextPrestigeGoal;
    private boolean orderActive;
    private long orderNeed;
    private int orderRewardRep;
    private long orderRewardClips;
    private long orderDeadline;
    private long orderNextAt;
    private long overdriveUntil;
    private long overdriveReadyAt;
    private long lastClickAt;
    private long lastProductionFloat;
    private int combo;
    private boolean resetting;
    private double rp;
    private int labCount;
    private final int[] lineCounts = new int[7];
    private int specialization;
    private TextView specStatus;
    private TextView rpText;
    private TextView labPrice;
    private TextView labCountText;
    private PaperclipFactoryView factoryView;
    private OverdriveGlowView overdriveGlow;
    private LinearLayout orderCardView;
    private LinearLayout labRowView;
    private LinearLayout specAutoButton;
    private LinearLayout specMarketButton;

    private FrameLayout stage;
    private FrameLayout overlay;
    private TextView clipsText;
    private TextView rateText;
    private TextView clickButton;
    private TextView prestigeInfo;
    private TextView statsText;
    private TextView paperclipView;
    private TextView progressLabel;
    private ProgressBar milestoneProgress;
    private TextView prestigeButton;
    private LinearLayout contentRoot;
    private TextView orderText;
    private TextView orderButton;
    private TextView overdriveButton;
    private TextView reputationText;
    private final TextView[] upgradePrices = new TextView[4];
    private final TextView[] upgradeCounts = new TextView[4];
    private final LinearLayout[] upgradeRows = new LinearLayout[4];
    private final TextView[] researchStates = new TextView[6];
    private final LinearLayout[] researchRows = new LinearLayout[6];
    private final TextView[] linePrices = new TextView[7];
    private final TextView[] lineCountTexts = new TextView[7];
    private final LinearLayout[] lineRows = new LinearLayout[7];
    private final TextView[] milestoneStates = new TextView[8];
    private final ProgressBar[] milestoneBars = new ProgressBar[8];
    private final TextView[] perkStates = new TextView[3];
    private final Handler handler = new Handler(Looper.getMainLooper());
    private long lastTick;
    private boolean ticking = false;
    private boolean prestigePulse = false;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (!ticking) return;
            long now = System.currentTimeMillis();
            double seconds = Math.max(0, (now - lastTick) / 1000.0);
            lastTick = now;
            double gain = rate() * seconds;
            if (gain > 0) {
                clips += gain;
                totalClips += gain;
            }
            rp = finite(rp + rpRate() * seconds);
            if (gain > 0 && now - lastProductionFloat > 2600) {
                lastProductionFloat = now;
                floatText("+" + format(rate() * 2.6));
            }
            if (combo > 0 && now - lastClickAt > 1600) combo = 0;
            updateOrder(now);
            autoManage(now);
            checkMilestones();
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
        lastMilestone = milestoneIndex();
        updateUi();
        if (offlineGain > 0.5) showOfflineDialog();
        lastTick = System.currentTimeMillis();
        lastSave = lastTick;
        orderNextAt = lastTick + 3000;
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
        tc.addView(Ui.text(this, "回形针工厂", 18, Ui.TEXT, true));
        tc.addView(Ui.text(this, "离线增量 · 研究 · 上市", 9.5f, Ui.MUTED, false));
        TextView reset = Ui.text(this, "重置", 10.5f, Ui.FAINT, false);
        reset.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
        reset.setClickable(true);
        reset.setOnClickListener(v -> showResetDialog());
        bar.addView(reset);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 16), Ui.dp(this, 26));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        contentRoot = content;
        scroll.addView(content);

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setGravity(Gravity.CENTER);
        hero.setBackground(Ui.gradient(0xFFF5F8FF, 0xFFFFFFFF, Ui.dp(this, 22)));
        hero.setPadding(Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 18));
        hero.setElevation(Ui.dp(this, 1));
        content.addView(hero);

        paperclipView = Ui.text(this, "📎", 50, Ui.PRIMARY, false);
        paperclipView.setGravity(Gravity.CENTER);
        hero.addView(paperclipView);
        clipsText = Ui.text(this, "0", 38, Ui.TEXT, true);
        clipsText.setGravity(Gravity.CENTER);
        clipsText.setSingleLine(true);
        clipsText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        clipsText.setAutoSizeTextTypeUniformWithConfiguration(16, 38, 1,
                android.util.TypedValue.COMPLEX_UNIT_SP);
        hero.addView(clipsText);
        TextView label = Ui.text(this, "回形针", 10, Ui.MUTED, true);
        label.setGravity(Gravity.CENTER);
        hero.addView(label);
        rateText = Ui.text(this, "每秒 +0", 10.5f, Ui.PRIMARY, true);
        rateText.setGravity(Gravity.CENTER);
        rateText.setMaxLines(2);
        rateText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 8);
        hero.addView(rateText, rlp);
        rpText = Ui.text(this, "科研点 0 · +0 / 秒", 9.5f, Ui.MUTED, true);
        rpText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rplp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rplp.topMargin = Ui.dp(this, 3);
        hero.addView(rpText, rplp);

        milestoneProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        milestoneProgress.setMax(1000);
        milestoneProgress.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.PRIMARY));
        LinearLayout.LayoutParams mplp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 6));
        mplp.topMargin = Ui.dp(this, 10);
        mplp.leftMargin = Ui.dp(this, 12);
        mplp.rightMargin = Ui.dp(this, 12);
        hero.addView(milestoneProgress, mplp);
        progressLabel = Ui.text(this, "", 9, Ui.MUTED, false);
        progressLabel.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = Ui.dp(this, 3);
        hero.addView(progressLabel, plp);
        factoryView = new PaperclipFactoryView(this);
        LinearLayout.LayoutParams factoryLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 62));
        factoryLp.topMargin = Ui.dp(this, 4);
        hero.addView(factoryView, factoryLp);

        overdriveButton = Ui.text(this, "过载 ×5 · 20 秒", 12, Ui.PRIMARY, true);
        overdriveButton.setGravity(Gravity.CENTER);
        overdriveButton.setBackground(Ui.ripple(Ui.PRIMARY_SOFT, Ui.dp(this, 13), 0x20356DF3));
        overdriveButton.setClickable(true);
        overdriveButton.setOnClickListener(v -> startOverdrive());
        LinearLayout.LayoutParams odlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 40));
        odlp.topMargin = Ui.dp(this, 8);
        hero.addView(overdriveButton, odlp);
        clickButton = Ui.text(this, "生产回形针", 14, 0xFFFFFFFF, true);
        clickButton.setGravity(Gravity.CENTER);
        clickButton.setSingleLine(true);
        clickButton.setEllipsize(android.text.TextUtils.TruncateAt.END);
        clickButton.setBackground(Ui.ripple(Ui.PRIMARY, Ui.dp(this, 14), 0x40FFFFFF));
        clickButton.setClickable(true);
        clickButton.setOnClickListener(v -> doClick());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        clp.topMargin = Ui.dp(this, 14);
        hero.addView(clickButton, clp);

        TextView hint = Ui.text(this,
                "点击生产；设备自动生产；最多累计 " + formatDuration(offlineCap()) + "离线收益。",
                9.2f, Ui.FAINT, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, Ui.dp(this, 10), 0, 0);
        hero.addView(hint);

        addSection(content, "出口订单", "交付回形针，赚取信誉；信誉解锁研究");
        LinearLayout orderCard = new LinearLayout(this);
        orderCardView = orderCard;
        orderCard.setOrientation(LinearLayout.VERTICAL);
        orderCard.setBackground(Ui.gradient(0xFFFFF7E8, 0xFFFFE8C7, Ui.dp(this, 16)));
        orderCard.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        LinearLayout.LayoutParams oclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        oclp.topMargin = Ui.dp(this, 6);
        content.addView(orderCard, oclp);
        orderText = Ui.text(this, "等待订单…", 10.5f, 0xFF6B4A1E, false);
        orderText.setLineSpacing(Ui.dp(this, 3), 1f);
        orderCard.addView(orderText);
        reputationText = Ui.text(this, "信誉 0", 9.5f, 0xFF9A6A35, true);
        LinearLayout.LayoutParams rlp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp2.topMargin = Ui.dp(this, 4);
        orderCard.addView(reputationText, rlp2);
        orderButton = Ui.text(this, "交付订单", 12.5f, 0xFFFFFFFF, true);
        orderButton.setGravity(Gravity.CENTER);
        orderButton.setBackground(Ui.ripple(0xFFC98A2E, Ui.dp(this, 12), 0x40FFFFFF));
        orderButton.setClickable(true);
        orderButton.setOnClickListener(v -> fulfillOrder());
        LinearLayout.LayoutParams oblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
        oblp.topMargin = Ui.dp(this, 9);
        orderCard.addView(orderButton, oblp);
        addSection(content, "公司专精", "信誉达到 30 后二选一，永久生效且提高上市费用");
        LinearLayout specCard = card(content);
        specStatus = Ui.text(this, "尚未选择专精", 10.5f, Ui.MUTED, false);
        specStatus.setPadding(Ui.dp(this, 13), Ui.dp(this, 11), Ui.dp(this, 13), Ui.dp(this, 4));
        specCard.addView(specStatus);
        LinearLayout specRow = new LinearLayout(this);
        specRow.setOrientation(LinearLayout.HORIZONTAL);
        specRow.setPadding(Ui.dp(this, 11), Ui.dp(this, 4), Ui.dp(this, 11), Ui.dp(this, 11));
        specCard.addView(specRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 68)));
        specAutoButton = specButton("自动化专精", "自动 ×2 · 点击 ×0.75");
        specAutoButton.setOnClickListener(v -> chooseSpecialization(1));
        specRow.addView(specAutoButton, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        specMarketButton = specButton("营销专精", "点击 ×2 · 自动 ×0.75");
        specMarketButton.setOnClickListener(v -> chooseSpecialization(2));
        LinearLayout.LayoutParams smlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        smlp.leftMargin = Ui.dp(this, 8);
        specRow.addView(specMarketButton, smlp);

        addSection(content, "生产链", "成本 1.15 倍；买够前一级 5 个解锁下一级");
        LinearLayout linesCard = card(content);
        for (int i = 0; i < LINE_NAMES.length; i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(this, 11), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
            row.setBackground(Ui.ripple(0x00000000, 0, 0x18356DF3));
            row.setClickable(true);
            row.setOnClickListener(v -> buyLine(index));
            lineRows[i] = row;
            linesCard.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView icon = Ui.text(this, LINE_ICONS[i], 16, Ui.PRIMARY, false);
            icon.setGravity(Gravity.CENTER);
            row.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 28), Ui.dp(this, 28)));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            row.addView(col, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(Ui.text(this, LINE_NAMES[i], 12, Ui.TEXT, true));
            col.addView(Ui.text(this, "+" + format(LINE_BASE[i]) + " / 秒",
                    8.5f, Ui.MUTED, false));
            lineCountTexts[i] = Ui.text(this, "×0", 9, Ui.MUTED, true);
            lineCountTexts[i].setPadding(0, 0, Ui.dp(this, 6), 0);
            row.addView(lineCountTexts[i]);
            linePrices[i] = Ui.text(this, "", 10, Ui.PRIMARY, true);
            row.addView(linePrices[i]);
            divider(linesCard);
        }

        addSection(content, "生产升级", "回形针购买，价格会递增");
        LinearLayout upgrades = card(content);
        upgradePrices[0] = upgradeRow(upgrades, "自动回形针机", "自动 +0.5 / 秒", 0, this::buyAuto);
        upgradePrices[1] = upgradeRow(upgrades, "回形针工厂", "自动 +5 / 秒", 1, this::buyFactory);
        upgradePrices[2] = upgradeRow(upgrades, "市场营销", "点击 +1 / 次", 2, this::buyMarketing);
        upgradePrices[3] = upgradeRow(upgrades, "镀金生产线", "所有产量 ×2", 3, this::buyMultiplier);

        addSection(content, "实验室", "消耗回形针建设，持续产出科研点");
        LinearLayout labCard = card(content);
        LinearLayout labRow = new LinearLayout(this);
        labRowView = labRow;
        labRow.setOrientation(LinearLayout.HORIZONTAL);
        labRow.setGravity(Gravity.CENTER_VERTICAL);
        labRow.setPadding(Ui.dp(this, 13), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        labRow.setBackground(Ui.ripple(0x00000000, 0, 0x18356DF3));
        labRow.setClickable(true);
        labRow.setOnClickListener(v -> buyLab());
        labCard.addView(labRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout labCol = new LinearLayout(this);
        labCol.setOrientation(LinearLayout.VERTICAL);
        labRow.addView(labCol, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        labCountText = Ui.text(this, "实验室 ×0", 13, Ui.TEXT, true);
        labCol.addView(labCountText);
        labCol.addView(Ui.text(this, "科研点 +0.05 / 秒", 9.4f, Ui.MUTED, false));
        labPrice = Ui.text(this, "", 11, Ui.PRIMARY, true);
        labRow.addView(labPrice);

        addSection(content, "一次性研究", "消耗科研点，永久生效");
        LinearLayout research = card(content);
        researchStates[0] = researchRow(research, "合金模具", "点击产量 ×2", 750, 0);
        researchStates[1] = researchRow(research, "流水线", "自动产量 ×2", 7_500, 1);
        researchStates[2] = researchRow(research, "仓储物流", "离线上限 +8 小时", 40_000, 2);
        researchStates[3] = researchRow(research, "自动点击", "自动获得 50% 点击产量", 200_000, 3);
        researchStates[4] = researchRow(research, "全球营销", "全部产量 ×1.5", 750_000, 4);
        researchStates[5] = researchRow(research, "AI 管理", "每 5 秒自动购买最便宜升级", 400_000, 5);

        addSection(content, "里程碑", "按累计产量自动达成，永久保留");
        LinearLayout milestones = card(content);
        milestoneStates[0] = milestoneRow(milestones, "第一盒回形针", "累计 100", "点击 +20%", 0);
        milestoneStates[1] = milestoneRow(milestones, "小作坊", "累计 1K", "自动 +20%", 1);
        milestoneStates[2] = milestoneRow(milestones, "区域工厂", "累计 10K", "离线上限 +4 小时", 2);
        milestoneStates[3] = milestoneRow(milestones, "全国连锁", "累计 100K", "全部 +25%", 3);
        milestoneStates[4] = milestoneRow(milestones, "回形针帝国", "累计 1M", "全部 +25%", 4);
        milestoneStates[5] = milestoneRow(milestones, "跨国集团", "累计 10M", "全部 +50%", 5);
        milestoneStates[6] = milestoneRow(milestones, "回形针霸主", "累计 100M", "全部 +50%", 6);
        milestoneStates[7] = milestoneRow(milestones, "行星工厂", "累计 1B", "全部 ×2", 7);

        addSection(content, "上市融资", "不重置生产；升级成本随上市次数上升");
        LinearLayout prestigeCard = new LinearLayout(this);
        prestigeCard.setOrientation(LinearLayout.VERTICAL);
        prestigeCard.setBackground(Ui.gradient(0xFFEAF0FF, 0xFFF7F9FF, Ui.dp(this, 18)));
        prestigeCard.setPadding(Ui.dp(this, 15), Ui.dp(this, 14), Ui.dp(this, 15), Ui.dp(this, 14));
        LinearLayout.LayoutParams pclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pclp.topMargin = Ui.dp(this, 6);
        content.addView(prestigeCard, pclp);
        prestigeInfo = Ui.text(this, "", 10.5f, Ui.TEXT_SOFT, false);
        prestigeInfo.setLineSpacing(Ui.dp(this, 2), 1f);
        prestigeCard.addView(prestigeInfo);
        prestigeButton = Ui.text(this, "上市融资", 13, 0xFFFFFFFF, true);
        prestigeButton.setGravity(Gravity.CENTER);
        prestigeButton.setBackground(Ui.ripple(0xFF3F63D8, Ui.dp(this, 13), 0x40FFFFFF));
        prestigeButton.setClickable(true);
        prestigeButton.setOnClickListener(v -> confirmPrestige());
        LinearLayout.LayoutParams pblp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44));
        pblp.topMargin = Ui.dp(this, 10);
        prestigeCard.addView(prestigeButton, pblp);

        addSection(content, "永久科技", "用上市获得的科技点解锁，跨轮保留");
        LinearLayout perkCard = new LinearLayout(this);
        perkCard.setOrientation(LinearLayout.VERTICAL);
        perkCard.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 16)));
        perkCard.setElevation(Ui.dp(this, 0.8f));
        LinearLayout.LayoutParams perkLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        perkLp.topMargin = Ui.dp(this, 6);
        content.addView(perkCard, perkLp);
        perkStates[0] = perkRow(perkCard, "启动资金", "所有升级成本 -10%", 1, 0);
        perkStates[1] = perkRow(perkCard, "自动化管理", "立即解锁 AI 自动购买", 2, 1);
        perkStates[2] = perkRow(perkCard, "超频核心", "全部产量永久 ×1.5", 3, 2);
        statsText = Ui.text(this, "", 9.2f, Ui.FAINT, false);
        statsText.setGravity(Gravity.CENTER);
        statsText.setPadding(0, Ui.dp(this, 16), 0, 0);
        content.addView(statsText);
        TextView credit = Ui.text(this,
                "轻量原创增量玩法，未包含 Universal Paperclips 的代码或素材。",
                8.5f, Ui.FAINT, false);
        credit.setGravity(Gravity.CENTER);
        credit.setPadding(0, Ui.dp(this, 6), 0, 0);
        content.addView(credit);

        overdriveGlow = new OverdriveGlowView(this);
        stage.addView(overdriveGlow, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        overlay = new FrameLayout(this);
        overlay.setClickable(false);
        overlay.setFocusable(false);
        stage.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(stage);
        contentRoot.setAlpha(0f);
        contentRoot.setTranslationY(Ui.dp(this, 14));
        contentRoot.animate().alpha(1f).translationY(0f).setDuration(380).start();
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

    private TextView upgradeRow(LinearLayout parent, String title, String effect,
                                int index, Runnable buy) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 13), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        row.setBackground(Ui.ripple(0x00000000, 0, 0x18356DF3));
        row.setClickable(true);
        row.setOnClickListener(v -> buy.run());
        upgradeRows[index] = row;
        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        row.addView(col, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(Ui.text(this, title, 13, Ui.TEXT, true));
        col.addView(Ui.text(this, effect, 9.4f, Ui.MUTED, false));
        TextView count = Ui.text(this, "Lv.0", 9.5f, Ui.MUTED, true);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.rightMargin = Ui.dp(this, 9);
        row.addView(count, clp);
        upgradeCounts[index] = count;
        TextView price = Ui.text(this, "", 11, Ui.PRIMARY, true);
        row.addView(price);
        divider(parent);
        return price;
    }

    private TextView researchRow(LinearLayout parent, String title, String effect,
                                 double cost, int index) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 13), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        row.setBackground(Ui.ripple(0x00000000, 0, 0x18356DF3));
        row.setClickable(true);
        row.setOnClickListener(v -> buyResearch(index));
        researchRows[index] = row;
        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        row.addView(col, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(Ui.text(this, title, 13, Ui.TEXT, true));
        col.addView(Ui.text(this, effect, 9.4f, Ui.MUTED, false));
        TextView status = Ui.text(this, "", 11, Ui.PRIMARY, true);
        row.addView(status);
        divider(parent);
        return status;
    }

    private TextView milestoneRow(LinearLayout parent, String title, String target,
                                  String effect, int index) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(Ui.dp(this, 13), Ui.dp(this, 9), Ui.dp(this, 12), Ui.dp(this, 9));
        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(top);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        top.addView(col, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(Ui.text(this, title, 12.5f, Ui.TEXT, true));
        col.addView(Ui.text(this, target + " · " + effect, 9.2f, Ui.MUTED, false));
        TextView status = Ui.text(this, "", 10.5f, Ui.FAINT, true);
        top.addView(status);
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.GREEN));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 4));
        blp.topMargin = Ui.dp(this, 7);
        row.addView(bar, blp);
        milestoneBars[index] = bar;
        divider(parent);
        return status;
    }
    private TextView perkRow(LinearLayout parent, String title, String effect, int cost, int index) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 13), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        row.setBackground(Ui.ripple(0x00000000, 0, 0x18356DF3));
        row.setClickable(true);
        row.setOnClickListener(v -> buyPerk(index));
        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        row.addView(col, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        col.addView(Ui.text(this, title, 13, Ui.TEXT, true));
        col.addView(Ui.text(this, effect, 9.4f, Ui.MUTED, false));
        TextView state = Ui.text(this, "", 11, Ui.PRIMARY, true);
        row.addView(state);
        divider(parent);
        return state;
    }

    private int perkCost(int index) {
        return index + 1;
    }

    private boolean perkDone(int index) {
        if (index == 0) return perkStart;
        if (index == 1) return perkManager;
        if (index == 2) return perkOverclock;
        return false;
    }

    private void buyPerk(int index) {
        if (perkDone(index)) {
            Ui.toast(this, "这项永久科技已经解锁");
            return;
        }
        int cost = perkCost(index);
        if (tokens < cost) {
            Ui.toast(this, "科技点不够，需要 " + cost + " 点");
            return;
        }
        tokens -= cost;
        if (index == 0) perkStart = true;
        if (index == 1) { perkManager = true; rManager = true; }
        if (index == 2) perkOverclock = true;
        Ui.toast(this, "永久科技解锁");
        updateUi();
        save();
    }

    private LinearLayout specButton(String title, String subtitle) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        box.setBackground(Ui.ripple(Ui.PRIMARY_SOFT, Ui.dp(this, 13), 0x20356DF3));
        box.setClickable(true);
        TextView t = Ui.text(this, title, 12, Ui.PRIMARY, true);
        t.setGravity(Gravity.CENTER);
        box.addView(t);
        TextView s = Ui.text(this, subtitle, 8.2f, Ui.MUTED, false);
        s.setGravity(Gravity.CENTER);
        box.addView(s);
        return box;
    }

    private void chooseSpecialization(int type) {
        if (specialization != 0) {
            Ui.toast(this, "专精已经选择，不能更改");
            return;
        }
        if (reputation < 30) {
            Ui.toast(this, "订单信誉达到 30 后才能选择专精");
            return;
        }
        String name = type == 1 ? "自动化专精" : "营销专精";
        new AlertDialog.Builder(this)
                .setTitle(name)
                .setMessage("选择后不可更改，并会让上市费用增加 2%。\n\n"
                        + (type == 1 ? "自动产量 ×2，点击产量 ×0.75。" : "点击产量 ×2，自动产量 ×0.75。"))
                .setNegativeButton("再想想", null)
                .setPositiveButton("确认选择", (d, w) -> {
                    specialization = type;
                    Ui.toast(this, "已选择：" + name);
                    updateUi();
                    save();
                })
                .show();
    }

    private double ipoFee() {
        double rate = 0.08 + researchDoneCount() * 0.02;
        if (specialization != 0) rate += 0.02;
        double base = Math.max(50_000, clips * rate);
        double listingFee = 50_000 * Math.pow(1.8, prestiges);
        return Math.min(1e300, base + listingFee);
    }

    private String specializationName() {
        if (specialization == 1) return "自动化专精";
        if (specialization == 2) return "营销专精";
        return "未选择";
    }

    private void showResetDialog() {
        new AlertDialog.Builder(this)
                .setTitle("完全重置")
                .setMessage("会清空回形针、升级、研究、订单信誉、算力、科技点和全部进度，"
                        + "从零开始。\n\n这个按钮只用于存档异常或想彻底重开。")
                .setNegativeButton("取消", null)
                .setPositiveButton("确认重置", (d, w) -> {
                    resetting = true;
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().clear().commit();
                    recreate();
                })
                .show();
    }

    private void startOverdrive() {
        long now = System.currentTimeMillis();
        if (now < overdriveUntil) {
            Ui.toast(this, "过载还在持续");
            return;
        }
        if (now < overdriveReadyAt) {
            Ui.toast(this, "过载冷却中：" + formatDuration((overdriveReadyAt - now) / 1000 + 1));
            return;
        }
        overdriveUntil = now + 20_000;
        overdriveReadyAt = now + 180_000;
        if (factoryView != null) factoryView.pulse();
        if (overdriveGlow != null) overdriveGlow.flash();
        overdriveButton.animate().scaleX(1.05f).scaleY(1.05f).setDuration(100)
                .withEndAction(() -> overdriveButton.animate().scaleX(1f).scaleY(1f)
                        .setDuration(180).start()).start();
        overdriveButton.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        Ui.toast(this, "过载启动：20 秒内全部产量 ×5");
        floatText("过载 ×5");
        updateUi();
    }

    private double overdriveMultiplier() {
        return System.currentTimeMillis() < overdriveUntil ? 5 : 1;
    }

    private void generateOrder() {
        long now = System.currentTimeMillis();
        long production = (long) (rate() * 45);
        long base = Math.max(300, production);
        orderNeed = Math.max(base, (long) (clips * 0.08));
        orderRewardRep = 8 + Math.min(4, prestiges);
        orderRewardClips = Math.max(20, orderNeed / 4);
        orderDeadline = now + 120_000;
        orderActive = true;
    }

    private void updateOrder(long now) {
        if (!orderActive && now >= orderNextAt) {
            generateOrder();
            Ui.toast(this, "新出口订单已到达");
        }
        if (orderActive && now > orderDeadline) {
            orderActive = false;
            orderNextAt = now + 12_000;
            Ui.toast(this, "订单过期，等待新订单");
        }
    }

    private void fulfillOrder() {
        if (!orderActive) {
            Ui.toast(this, "暂时没有可交付的订单");
            return;
        }
        if (clips < orderNeed) {
            Ui.toast(this, "还差 " + format(orderNeed - clips) + " 枚回形针");
            return;
        }
        clips -= orderNeed;
        clips += orderRewardClips;
        totalClips += orderRewardClips;
        reputation += orderRewardRep;
        orderActive = false;
        orderNextAt = System.currentTimeMillis() + 5_000;
        Ui.toast(this, "订单完成：信誉 +" + orderRewardRep);
        orderButton.animate().scaleX(0.96f).scaleY(0.96f).setDuration(80)
                .withEndAction(() -> orderButton.animate().scaleX(1f).scaleY(1f)
                        .setDuration(120).start()).start();
        if (orderCardView != null) {
            orderCardView.animate().scaleX(1.015f).scaleY(1.015f).setDuration(90)
                    .withEndAction(() -> orderCardView.animate().scaleX(1f).scaleY(1f)
                            .setDuration(140).start()).start();
        }
        updateUi();
        save();
    }

    private int researchRepRequired(int index) {
        if (index >= 5) return 60;
        if (index >= 3) return 30;
        return 0;
    }

    private int researchPrereq(int index) {
        if (index == 3) return 1;
        if (index == 5) return 3;
        return -1;
    }

    private void divider(LinearLayout parent) {
        View line = new View(this);
        line.setBackgroundColor(0xFFEDF1F7);
        parent.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 0.7f)));
    }

    private void doClick() {
        long now = System.currentTimeMillis();
        if (now - lastClickAt < 1200) {
            combo = Math.min(20, combo + 1);
        } else {
            combo = 1;
        }
        lastClickAt = now;
        double gain = clickPower() * (combo > 1 ? 1 + combo * 0.02 : 1);
        clips += gain;
        totalClips += gain;
        sanitizeState();
        clickButton.animate().scaleX(0.96f).scaleY(0.96f).setDuration(60)
                .withEndAction(() -> clickButton.animate().scaleX(1f).scaleY(1f)
                        .setDuration(100).start()).start();
        clipsText.animate().scaleX(1.08f).scaleY(1.08f).setDuration(70)
                .withEndAction(() -> clipsText.animate().scaleX(1f).scaleY(1f)
                        .setDuration(120).start()).start();
        clickButton.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
        if (paperclipView != null) {
            paperclipView.animate().rotationBy(14f).setDuration(80)
                    .withEndAction(() -> paperclipView.animate().rotationBy(-14f)
                            .setDuration(130).start()).start();
        }
        if (factoryView != null) factoryView.pulse();
        floatText("+" + format(gain) + (combo > 1 ? " ×" + combo : ""));
        checkMilestones();
        updateUi();
        save();
    }

    private void floatText(String text) {
        if (overlay == null || clickButton == null) return;
        int[] b = new int[2];
        int[] s = new int[2];
        clickButton.getLocationOnScreen(b);
        stage.getLocationOnScreen(s);
        TextView floatView = Ui.text(this, text, 18, Ui.PRIMARY, true);
        floatView.setAlpha(1f);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Math.max(0, b[0] - s[0] + clickButton.getWidth() / 2
                - Ui.dp(this, 24) + (int) (Math.random() * Ui.dp(this, 48)));
        lp.topMargin = Math.max(0, b[1] - s[1] - Ui.dp(this, 8));
        overlay.addView(floatView, lp);
        floatView.animate().translationY(-Ui.dp(this, 90)).alpha(0f)
                .setDuration(720).withEndAction(() -> overlay.removeView(floatView)).start();
    }

    private void buyAuto() {
        if (autoCount >= MAX_AUTO) { Ui.toast(this, "自动回形针机已经满级"); return; }
        if (clips < autoCost()) { need(autoCost()); return; }
        clips -= autoCost();
        autoCount++;
        afterBuy("自动回形针机 +1", 0);
    }

    private void buyFactory() {
        if (factoryCount >= MAX_FACTORY) { Ui.toast(this, "回形针工厂已经满级"); return; }
        if (clips < factoryCost()) { need(factoryCost()); return; }
        clips -= factoryCost();
        factoryCount++;
        afterBuy("回形针工厂 +1", 1);
    }

    private void buyMarketing() {
        if (marketingCount >= MAX_MARKETING) { Ui.toast(this, "市场营销已经满级"); return; }
        if (clips < marketingCost()) { need(marketingCost()); return; }
        clips -= marketingCost();
        marketingCount++;
        afterBuy("市场营销 +1", 2);
    }

    private void buyMultiplier() {
        if (multiplierLevel >= MAX_MULTIPLIER) { Ui.toast(this, "镀金生产线已经满级"); return; }
        if (clips < multiplierCost()) { need(multiplierCost()); return; }
        clips -= multiplierCost();
        multiplierLevel++;
        afterBuy("镀金生产线 +1", 3);
    }

    private void need(double cost) {
        Ui.toast(this, "还差 " + format(Math.max(0, cost - clips)) + " 枚回形针");
    }

    private void afterBuy(String message, int index) {
        Ui.toast(this, message);
        if (index >= 0 && index < upgradeRows.length && upgradeRows[index] != null) {
            upgradeRows[index].animate().scaleX(1.02f).scaleY(1.02f).setDuration(90)
                    .withEndAction(() -> upgradeRows[index].animate().scaleX(1f).scaleY(1f)
                            .setDuration(120).start()).start();
        }
        updateUi();
        save();
    }

    private void autoManage(long now) {
        if (!rManager || now - lastAutoBuy < 5000) return;
        lastAutoBuy = now;
        double[] costs = {autoCost(), factoryCost(), marketingCost(), multiplierCost()};
        int best = -1;
        double cheapest = Double.MAX_VALUE;
        for (int i = 0; i < costs.length; i++) {
            if (costs[i] <= clips && costs[i] < cheapest) {
                cheapest = costs[i];
                best = i;
            }
        }
        if (best < 0) return;
        clips -= costs[best];
        switch (best) {
            case 0: autoCount++; break;
            case 1: factoryCount++; break;
            case 2: marketingCount++; break;
            case 3: multiplierLevel++; break;
            default: break;
        }
        updateUi();
        save();
    }

    private void buyResearch(int index) {
        if (researchDone(index)) {
            Ui.toast(this, "这项研究已经完成");
            return;
        }
        int prerequisite = researchPrereq(index);
        if (prerequisite >= 0 && !researchDone(prerequisite)) {
            Ui.toast(this, "需要先完成研究：" + researchName(prerequisite));
            return;
        }
        int req = researchRepRequired(index);
        if (reputation < req) {
            Ui.toast(this, "信誉不足，需要 " + req + " 信誉");
            return;
        }
        double cost = researchCost(index);
        if (rp < cost) {
            Ui.toast(this, "科研点不足，还差 " + format(cost - rp));
            return;
        }
        rp -= cost;
        switch (index) {
            case 0: rAlloy = true; break;
            case 1: rLine = true; break;
            case 2: rLogistics = true; break;
            case 3: rAutoClick = true; break;
            case 4: rGlobal = true; break;
            case 5: rManager = true; break;
            default: break;
        }
        Ui.toast(this, "研究完成：" + researchName(index));
        if (researchRows[index] != null) {
            researchRows[index].animate().scaleX(1.02f).scaleY(1.02f).setDuration(90)
                    .withEndAction(() -> researchRows[index].animate().scaleX(1f).scaleY(1f)
                            .setDuration(120).start()).start();
        }
        updateUi();
        save();
    }

    private boolean researchDone(int index) {
        switch (index) {
            case 0: return rAlloy;
            case 1: return rLine;
            case 2: return rLogistics;
            case 3: return rAutoClick;
            case 4: return rGlobal;
            case 5: return rManager;
            default: return false;
        }
    }

    private double researchCost(int index) {
        switch (index) {
            case 0: return 5;
            case 1: return 15;
            case 2: return 30;
            case 3: return 60;
            case 4: return 120;
            case 5: return 250;
            default: return Double.MAX_VALUE;
        }
    }

    private String researchName(int index) {
        switch (index) {
            case 0: return "合金模具";
            case 1: return "流水线";
            case 2: return "仓储物流";
            case 3: return "自动点击";
            case 4: return "全球营销";
            case 5: return "AI 管理";
            default: return "研究";
        }
    }

    private double clickPower() {
        double m = 1 + marketingCount;
        if (rAlloy) m *= 2;
        if (specialization == 1) m *= 0.75;
        if (specialization == 2) m *= 2;
        m *= allMultiplier();
        if (milestoneIndex() >= 1) m *= 1.2;
        m *= overdriveMultiplier();
        return m;
    }

    private double lineBaseRate() {
        double sum = 0;
        for (int i = 0; i < lineCounts.length; i++) sum += LINE_BASE[i] * lineCounts[i];
        return sum;
    }

    private boolean lineUnlocked(int index) {
        return index == 0 || lineCounts[index - 1] >= 5;
    }

    private double lineCost(int index) {
        if (lineCounts[index] >= MAX_LINE) return Double.MAX_VALUE;
        return LINE_COST[index] * Math.pow(1.15, lineCounts[index])
                * costInflation() * (perkStart ? 0.9 : 1);
    }

    private void buyLine(int index) {
        if (!lineUnlocked(index)) {
            Ui.toast(this, "需要 " + LINE_NAMES[index - 1] + " ×5 才能解锁");
            return;
        }
        if (lineCounts[index] >= MAX_LINE) {
            Ui.toast(this, "这条生产线已经满级");
            return;
        }
        if (clips < lineCost(index)) { need(lineCost(index)); return; }
        clips -= lineCost(index);
        lineCounts[index]++;
        if (lineRows[index] != null) {
            lineRows[index].animate().scaleX(1.02f).scaleY(1.02f).setDuration(80)
                    .withEndAction(() -> lineRows[index].animate().scaleX(1f).scaleY(1f)
                            .setDuration(120).start()).start();
        }
        updateUi();
        save();
    }

    private double autoRate() {
        double r = autoCount * 0.5 + factoryCount * 5 + lineBaseRate();
        if (rLine) r *= 2;
        if (specialization == 1) r *= 2;
        if (specialization == 2) r *= 0.75;
        r *= allMultiplier();
        if (milestoneIndex() >= 2) r *= 1.2;
        r *= overdriveMultiplier();
        return r;
    }

    private double rate() {
        double r = autoRate();
        if (rAutoClick) r += clickPower() * 0.5;
        return r;
    }

    private double reputationMultiplier() {
        if (reputation >= 1000) return 1.5;
        if (reputation >= 500) return 1.25;
        if (reputation >= 250) return 1.15;
        if (reputation >= 100) return 1.1;
        return 1;
    }

    private double coreMultiplier() {
        return 1 + 0.25 * (Math.log(1 + Math.max(0, cores)) / Math.log(2));
    }

    private double allMultiplier() {
        double m = coreMultiplier();
        if (rGlobal) m *= 1.5;
        m *= Math.pow(2.0, multiplierLevel);
        if (milestoneIndex() >= 4) m *= 1.25;
        if (milestoneIndex() >= 5) m *= 1.25;
        if (milestoneIndex() >= 6) m *= 1.5;
        if (milestoneIndex() >= 7) m *= 1.5;
        if (milestoneIndex() >= 8) m *= 2;
        m *= reputationMultiplier();
        if (perkOverclock) m *= 1.5;
        return m;
    }

    private double rpRate() {
        return labCount * 0.05;
    }

    private double labCost() {
        if (labCount >= 100) return Double.MAX_VALUE;
        return 2000 * Math.pow(1.35, labCount) * costInflation() * (perkStart ? 0.9 : 1);
    }

    private void buyLab() {
        if (labCount >= 100) { Ui.toast(this, "实验室已经满级"); return; }
        if (clips < labCost()) { need(labCost()); return; }
        clips -= labCost();
        labCount++;
        if (labRowView != null) {
            labRowView.animate().scaleX(1.02f).scaleY(1.02f).setDuration(90)
                    .withEndAction(() -> labRowView.animate().scaleX(1f).scaleY(1f)
                            .setDuration(120).start()).start();
        }
        Ui.toast(this, "实验室 +1");
        updateUi();
        save();
    }

    private double autoCost() {
        if (autoCount >= MAX_AUTO) return Double.MAX_VALUE;
        return 15 * Math.pow(1.14, autoCount) * costInflation() * (perkStart ? 0.9 : 1);
    }

    private double factoryCost() {
        if (factoryCount >= MAX_FACTORY) return Double.MAX_VALUE;
        return 200 * Math.pow(1.17, factoryCount) * costInflation() * (perkStart ? 0.9 : 1);
    }

    private double marketingCost() {
        if (marketingCount >= MAX_MARKETING) return Double.MAX_VALUE;
        return 120 * Math.pow(1.45, marketingCount) * costInflation() * (perkStart ? 0.9 : 1);
    }

    private double multiplierCost() {
        if (multiplierLevel >= MAX_MULTIPLIER) return Double.MAX_VALUE;
        return 1200 * Math.pow(2.2, multiplierLevel) * costInflation() * (perkStart ? 0.9 : 1);
    }

    private double costInflation() {
        if (upgradeCostMultiplier <= 0 || !Double.isFinite(upgradeCostMultiplier)) {
            upgradeCostMultiplier = Math.min(1e300, Math.pow(1.4, prestiges));
        }
        return upgradeCostMultiplier;
    }

    private int milestoneIndex() {
        if (totalClips >= 1_000_000_000) return 8;
        if (totalClips >= 100_000_000) return 7;
        if (totalClips >= 10_000_000) return 6;
        if (totalClips >= 1_000_000) return 5;
        if (totalClips >= 100_000) return 4;
        if (totalClips >= 10_000) return 3;
        if (totalClips >= 1_000) return 2;
        if (totalClips >= 100) return 1;
        return 0;
    }

    private void checkMilestones() {
        int index = milestoneIndex();
        if (index > lastMilestone) {
            lastMilestone = index;
            String[] names = {"第一盒回形针", "小作坊", "区域工厂", "全国连锁", "回形针帝国",
                    "跨国集团", "回形针霸主", "行星工厂"};
            if (factoryView != null) factoryView.pulse();
            if (overdriveGlow != null) overdriveGlow.flash();
            floatText("★ " + names[Math.min(index - 1, names.length - 1)]);
            Ui.toast(this, "达成里程碑：" + names[Math.min(index - 1, names.length - 1)]);
        }
    }

    private long offlineCap() {
        long cap = BASE_OFFLINE_SECONDS;
        if (rLogistics) cap += 8 * 3600;
        if (milestoneIndex() >= 3) cap += 4 * 3600;
        return cap;
    }

    private double prestigeGoal() {
        if (prestiges == 0) return PRESTIGE_TOTAL;
        if (nextPrestigeGoal > 0) return nextPrestigeGoal;
        return Math.min(1e300, Math.max(PRESTIGE_TOTAL * Math.pow(5, prestiges),
                totalClips * 1.5));
    }

    private int availableCores() {
        return totalClips >= prestigeGoal() ? 1 : 0;
    }

    private void confirmPrestige() {
        if (totalClips < prestigeGoal()) {
            Ui.toast(this, "累计产量需要达到 " + format(prestigeGoal()));
            return;
        }
        int gain = availableCores();
        if (gain <= 0) {
            Ui.toast(this, "暂时没有新的上市算力");
            return;
        }
        double fee = ipoFee();
        if (clips < fee) {
            Ui.toast(this, "上市费用不足，需要 " + format(fee) + " 回形针");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("上市融资")
                .setMessage("上市费用：" + format(fee) + " 回形针。\n\n"
                        + "保留生产：保住回形针和设备，升级成本 +40%，目标提高 50%。\n\n"
                        + "重置生产：清空回形针和生产升级，保留研究、实验室、信誉和永久科技；"
                        + "额外获得 1 点算力，升级成本回到基础。\n\n"
                        + "两种方式都会获得 1 点科技点。")
                .setNegativeButton("取消", null)
                .setNeutralButton("重置生产", (d, w) -> doPrestige(gain, true))
                .setPositiveButton("保留生产", (d, w) -> doPrestige(gain, false))
                .show();
    }

    private void doPrestige(int gain, boolean resetProduction) {
        double fee = ipoFee();
        if (clips < fee) return;
        clips -= fee;
        cores += gain + (resetProduction ? 1 : 0);
        prestiges++;
        tokens += 1;
        nextPrestigeGoal = Math.min(1e300, Math.max(
                PRESTIGE_TOTAL * Math.pow(5, prestiges), totalClips * 1.5));
        if (resetProduction) {
            clips = 0;
            autoCount = 0;
            factoryCount = 0;
            marketingCount = 0;
            multiplierLevel = 0;
            java.util.Arrays.fill(lineCounts, 0);
            upgradeCostMultiplier = 1.0;
            Ui.toast(this, "已重置生产：+" + (gain + 1) + " 算力，设备从零开始");
        } else {
            upgradeCostMultiplier = Math.min(1e300, costInflation() * 1.4);
            Ui.toast(this, "保留生产上市：+" + gain + " 算力，升级成本 +40%");
        }
        if (factoryView != null) factoryView.pulse();
        if (overdriveGlow != null) overdriveGlow.flash();
        lastSave = System.currentTimeMillis();
        save();
        updateUi();
    }

    private void updateOrderUi() {
        long now = System.currentTimeMillis();
        if (orderActive) {
            long left = Math.max(0, (orderDeadline - now) / 1000);
            orderText.setText("交付 " + format(orderNeed) + " 回形针\n"
                    + "奖励 " + orderRewardRep + " 信誉 + " + format(orderRewardClips) + " 回形针\n"
                    + "剩余时间 " + formatDuration(left));
            orderButton.setText(clips >= orderNeed ? "交付订单" : "还差 " + format(orderNeed - clips));
            orderButton.setAlpha(clips >= orderNeed ? 1f : 0.6f);
        } else {
            long wait = Math.max(0, (orderNextAt - now) / 1000);
            orderText.setText("等待新的出口订单…\n完成订单可以提升信誉，解锁高级研究。");
            orderButton.setText(wait > 0 ? "新订单 " + wait + " 秒" : "等待订单");
            orderButton.setAlpha(0.55f);
        }
        reputationText.setText("订单信誉 " + reputation + " · 全部 ×"
                + format(reputationMultiplier()) + " · 科技点 " + tokens);
    }

    private void updateOverdriveUi() {
        long now = System.currentTimeMillis();
        boolean active = now < overdriveUntil;
        if (overdriveGlow != null) overdriveGlow.setActive(active);
        if (factoryView != null) factoryView.setOverdrive(active);
        if (active) {
            overdriveButton.setText("过载中 ×5 · " + ((overdriveUntil - now) / 1000 + 1) + " 秒");
            overdriveButton.setAlpha(0.75f);
        } else if (now < overdriveReadyAt) {
            overdriveButton.setText("过载冷却 " + ((overdriveReadyAt - now) / 1000 + 1) + " 秒");
            overdriveButton.setAlpha(0.5f);
        } else {
            overdriveButton.setText("过载 ×5 · 20 秒（主动技能）");
            overdriveButton.setAlpha(1f);
        }
    }

    private void updateUi() {
        if (clipsText == null) return;
        clipsText.setText(format(clips));
        rateText.setText("每秒 +" + format(rate()) + " · 点击 +" + format(clickPower())
                + (combo > 1 ? " · 连击 ×" + combo : ""));
        clickButton.setText("生产回形针 +" + format(clickPower()));
        if (factoryView != null) factoryView.setRate(rate());
        rpText.setText("科研点 " + format(rp) + " · +" + format(rpRate()) + " / 秒");
        labCountText.setText("实验室 ×" + labCount);
        setPrice(labPrice, labCost());
        for (int i = 0; i < lineCounts.length; i++) {
            lineCountTexts[i].setText("×" + lineCounts[i]);
            linePrices[i].setText(lineUnlocked(i) ? format(lineCost(i)) : "锁");
            linePrices[i].setTextColor(lineUnlocked(i) && clips >= lineCost(i)
                    ? Ui.PRIMARY : Ui.FAINT);
            lineRows[i].setAlpha(lineUnlocked(i) ? 1f : 0.45f);
        }
        setPrice(upgradePrices[0], autoCost());
        setPrice(upgradePrices[1], factoryCost());
        setPrice(upgradePrices[2], marketingCost());
        setPrice(upgradePrices[3], multiplierCost());
        upgradeCounts[0].setText("Lv." + autoCount);
        upgradeCounts[1].setText("Lv." + factoryCount);
        upgradeCounts[2].setText("Lv." + marketingCount);
        upgradeCounts[3].setText("Lv." + multiplierLevel);

        for (int i = 0; i < researchStates.length; i++) {
            boolean done = researchDone(i);
            int req = researchRepRequired(i);
            int prerequisite = researchPrereq(i);
            boolean prereqMissing = prerequisite >= 0 && !researchDone(prerequisite);
            if (done) {
                researchStates[i].setText("已研究");
                researchStates[i].setTextColor(Ui.GREEN);
                researchStates[i].setAlpha(1f);
            } else if (prereqMissing) {
                researchStates[i].setText("需 " + researchName(prerequisite));
                researchStates[i].setTextColor(Ui.FAINT);
                researchStates[i].setAlpha(0.5f);
            } else if (reputation < req) {
                researchStates[i].setText("需 " + req + " 信誉");
                researchStates[i].setTextColor(Ui.FAINT);
                researchStates[i].setAlpha(0.5f);
            } else {
                researchStates[i].setText(format(researchCost(i)) + " RP");
                researchStates[i].setTextColor(rp >= researchCost(i) ? Ui.PRIMARY : Ui.FAINT);
                researchStates[i].setAlpha(rp >= researchCost(i) ? 1f : 0.55f);
            }
        }
        for (int i = 0; i < perkStates.length; i++) {
            boolean done = perkDone(i);
            perkStates[i].setText(done ? "已解锁" : perkCost(i) + " 科技点");
            perkStates[i].setTextColor(done ? Ui.GREEN : (tokens >= perkCost(i) ? Ui.PRIMARY : Ui.FAINT));
            perkStates[i].setAlpha(done ? 1f : (tokens >= perkCost(i) ? 1f : 0.55f));
        }

        String[] targets = {"100", "1K", "10K", "100K", "1M", "10M", "100M", "1B"};
        double[] targetValues = {100, 1_000, 10_000, 100_000, 1_000_000,
                10_000_000, 100_000_000, 1_000_000_000};
        for (int i = 0; i < milestoneStates.length; i++) {
            boolean done = milestoneIndex() > i;
            milestoneStates[i].setText(done ? "已达成" : format(totalClips) + " / " + targets[i]);
            milestoneStates[i].setTextColor(done ? Ui.GREEN : Ui.FAINT);
            milestoneBars[i].setProgress((int) Math.min(1000, totalClips / targetValues[i] * 1000));
        }

        double goal = prestigeGoal();
        int prestigePercent = (int) Math.min(100, totalClips / goal * 100);
        milestoneProgress.setProgress((int) Math.min(1000, totalClips / goal * 1000));
        if (totalClips >= goal) {
            progressLabel.setText("上市条件已满足 · 可以上市");
        } else {
            progressLabel.setText("上市进度 " + prestigePercent + "% · 订单信誉 " + reputation);
        }

        int gain = availableCores();
        specStatus.setText(specialization == 0
                ? "未选择专精 · 需 30 订单信誉"
                : "已选择：" + specializationName() + " · 上市费用 +2%");
        specAutoButton.setAlpha(specialization == 0 ? 1f : (specialization == 1 ? 1f : 0.45f));
        specMarketButton.setAlpha(specialization == 0 ? 1f : (specialization == 2 ? 1f : 0.45f));

        prestigeInfo.setText("累计产量 " + format(totalClips) + " / " + format(goal) + "\n"
                + "订单信誉 " + reputation + " · 科技点 " + tokens + " · " + specializationName() + "\n"
                + "永久算力 " + cores + "（全部产量 ×" + format(coreMultiplier()) + "）\n"
                + "下一次目标至少 +50% · 升级成本 +"
                + format((costInflation() - 1) * 100) + "%\n"
                + "本次上市费用 " + format(ipoFee()) + " 回形针 · 可获得 " + gain + " 点算力");
        statsText.setText("累计生产 " + format(totalClips) + " · 上市 " + prestiges
                + " 次 · 研究 " + researchDoneCount() + " / 6 · 订单信誉 " + reputation);
        updateOrderUi();
        updateOverdriveUi();
        boolean canPrestige = totalClips >= goal && gain > 0;
        if (canPrestige && !prestigePulse) {
            prestigePulse = true;
            prestigeButton.animate().scaleX(1.03f).scaleY(1.03f).setDuration(500)
                    .withEndAction(() -> {
                        prestigeButton.animate().scaleX(1f).scaleY(1f)
                                .setDuration(500).start();
                        prestigePulse = false;
                    }).start();
        }
    }

    private int researchDoneCount() {
        int n = 0;
        for (int i = 0; i < 6; i++) if (researchDone(i)) n++;
        return n;
    }

    private void setPrice(TextView button, double price) {
        if (button == null) return;
        if (price == Double.MAX_VALUE) {
            button.setText("满级");
            button.setTextColor(Ui.FAINT);
            button.setAlpha(0.65f);
            return;
        }
        boolean afford = clips >= price;
        button.setSingleLine(true);
        button.setEllipsize(android.text.TextUtils.TruncateAt.END);
        button.setText(format(price));
        button.setTextColor(afford ? Ui.PRIMARY : Ui.FAINT);
        button.setAlpha(afford ? 1f : 0.55f);
    }

    private void load() {
        android.content.SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        clips = parse(sp.getString("clips", "0"));
        totalClips = parse(sp.getString("total", "0"));
        cores = Math.min(100, sp.getInt("cores", 0));
        prestiges = sp.getInt("prestiges", 0);
        upgradeCostMultiplier = parse(sp.getString("cost_multiplier", "0"));
        autoCount = sp.getInt("auto", 0);
        factoryCount = sp.getInt("factory", 0);
        marketingCount = sp.getInt("marketing", 0);
        multiplierLevel = sp.getInt("multiplier", 0);
        rAlloy = sp.getBoolean("r_alloy", false);
        rLine = sp.getBoolean("r_line", false);
        rLogistics = sp.getBoolean("r_logistics", false);
        rAutoClick = sp.getBoolean("r_auto", false);
        rGlobal = sp.getBoolean("r_global", false);
        rManager = sp.getBoolean("r_manager", false);
        reputation = sp.getInt("reputation", 0);
        tokens = sp.getInt("tokens", 0);
        perkStart = sp.getBoolean("perk_start", false);
        perkManager = sp.getBoolean("perk_manager", false);
        perkOverclock = sp.getBoolean("perk_overclock", false);
        specialization = sp.getInt("specialization", 0);
        nextPrestigeGoal = parse(sp.getString("next_goal", "0"));
        rp = parse(sp.getString("rp", "0"));
        labCount = sp.getInt("labs", 0);
        for (int i = 0; i < lineCounts.length; i++) lineCounts[i] = sp.getInt("line" + i, 0);
        lastSave = sp.getLong("lastSave", System.currentTimeMillis());
        long elapsed = Math.max(0, System.currentTimeMillis() - lastSave);
        long seconds = Math.min(offlineCap(), elapsed / 1000);
        offlineSeconds = seconds;
        offlineGain = rate() * seconds;
        clips += offlineGain;
        totalClips += offlineGain;
        rp += rpRate() * seconds;
        sanitizeState();
        if (prestiges > 0 && nextPrestigeGoal <= 0) {
            nextPrestigeGoal = Math.min(1e300, Math.max(
                    PRESTIGE_TOTAL * Math.pow(5, prestiges), totalClips * 1.5));
        }
        lastMilestone = milestoneIndex();
    }

    private void sanitizeState() {
        clips = finite(clips);
        totalClips = finite(totalClips);
        rp = finite(rp);
        if (totalClips < clips) totalClips = clips;
    }

    private double finite(double value) {
        if (!Double.isFinite(value) || value < 0) return 1e300;
        return Math.min(value, 1e300);
    }

    private void save() {
        if (resetting) return;
        lastSave = System.currentTimeMillis();
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString("clips", Double.toString(clips))
                .putString("total", Double.toString(totalClips))
                .putInt("cores", cores)
                .putInt("prestiges", prestiges)
                .putString("cost_multiplier", Double.toString(upgradeCostMultiplier))
                .putInt("auto", autoCount)
                .putInt("factory", factoryCount)
                .putInt("marketing", marketingCount)
                .putInt("multiplier", multiplierLevel)
                .putBoolean("r_alloy", rAlloy)
                .putBoolean("r_line", rLine)
                .putBoolean("r_logistics", rLogistics)
                .putBoolean("r_auto", rAutoClick)
                .putBoolean("r_global", rGlobal)
                .putBoolean("r_manager", rManager)
                .putInt("reputation", reputation)
                .putInt("tokens", tokens)
                .putBoolean("perk_start", perkStart)
                .putBoolean("perk_manager", perkManager)
                .putBoolean("perk_overclock", perkOverclock)
                .putInt("specialization", specialization)
                .putString("next_goal", Double.toString(nextPrestigeGoal))
                .putString("rp", Double.toString(rp))
                .putInt("labs", labCount)
                .putLong("lastSave", lastSave)
                .apply();
        android.content.SharedPreferences.Editor lineEditor =
                getSharedPreferences(PREFS, MODE_PRIVATE).edit();
        for (int i = 0; i < lineCounts.length; i++) lineEditor.putInt("line" + i, lineCounts[i]);
        lineEditor.apply();
    }

    private void applyOfflineOnResume() {
        long now = System.currentTimeMillis();
        long elapsed = Math.max(0, now - lastSave);
        long seconds = Math.min(offlineCap(), elapsed / 1000);
        if (seconds < 5) {
            lastSave = now;
            return;
        }
        double gain = rate() * seconds;
        if (gain > 0) {
            clips += gain;
            totalClips += gain;
            offlineSeconds = seconds;
            offlineGain = gain;
            showOfflineDialog();
        }
        lastSave = now;
    }

    private void showOfflineDialog() {
        new AlertDialog.Builder(this)
                .setTitle("离线收益")
                .setMessage("离线 " + formatDuration(offlineSeconds) + "，工厂生产了 "
                        + format(offlineGain) + " 枚回形针。")
                .setPositiveButton("收下", null)
                .show();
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
        if (value > 1e300) value = 1e300;
        if (value < 0) return "-" + format(-value);
        if (value < 1000) {
            return value < 10
                    ? String.format(Locale.ROOT, "%.2f", value)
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

    private String formatDuration(long seconds) {
        if (seconds >= 3600) return (seconds / 3600) + " 小时";
        if (seconds >= 60) return (seconds / 60) + " 分钟";
        return seconds + " 秒";
    }

    private void startTicker() {
        ticking = true;
        handler.removeCallbacks(ticker);
        lastTick = System.currentTimeMillis();
        handler.post(ticker);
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
