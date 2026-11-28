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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Native Couy rewrite: equipment entries, backpack, shop, dungeons, strengthening, reforging and rebirth. */
public class CouyActivity extends Activity {

    private static final String PREFS = "couy_native_full_v1";
    private static final String[] SLOTS = {"武器", "护甲", "戒指", "项链"};
    private static final String[] QUALITY = {"破旧", "普通", "神器", "史诗", "独特"};
    private static final double[] QCOEF = {0.7, 1, 1.5, 2, 2.2};
    private static final int[] QCOLOR = {0xFFA1A1A1, 0xFFFFFFFF, 0xFFFF55FF, 0xFFF78918, 0xFFFF4444};
    private static final String[] ENTRY_NAMES = {"攻击力", "防御力", "生命值", "攻击力%", "防御力%", "生命值%", "暴击率", "暴击伤害", "格挡", "格挡%"};
    private static final String[] ENTRY_TYPES = {"ATK", "DEF", "HP", "ATKP", "DEFP", "HPP", "CRIT", "CRITDMG", "BLOC", "BLOCP"};
    private static final String[][] ITEM_NAMES = {
            {"锈蚀短剑", "勇者长剑", "月影刃", "龙牙巨剑", "创世亡命剑"},
            {"破旧皮甲", "骑士胸铠", "星辉战甲", "永恒壁垒", "不灭龙鳞"},
            {"铜制指环", "猎手之戒", "时空指环", "轮回之戒", "素盏鸣"},
            {"木制护符", "旅者项链", "灵魂吊坠", "因果之链", "神谕"}
    };
    private static final String[] TALENTS = {"生命", "攻击", "防御", "暴击"};

    private final Random random = new Random();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private double hp;
    private long gold;
    private int kills;
    private int dungeonLv = 1;
    private int bestLv = 1;
    private int wave = 1;
    private boolean endless;
    private int endlessLv = 1;
    private boolean autoSell;
    private boolean autoEquip = true;
    private boolean autoEnhance;
    private final int[] slotEnhance = new int[4];
    private int consecutiveLosses;
    private int reincPoints;
    private int reincCount;
    private final int[] talents = new int[4];
    private final Item[] gear = new Item[4];
    private final List<Item> backpack = new ArrayList<>();
    private final List<Item> shop = new ArrayList<>();
    private boolean auto;
    private final StringBuilder log = new StringBuilder();

    private CouyHeroView heroView;
    private TextView statsText;
    private TextView hpText;
    private ProgressBar hpBar;
    private TextView dungeonText;
    private TextView logText;
    private TextView autoButton;
    private TextView endlessButton;
    private TextView sellButton;
    private TextView equipButton;
    private TextView enhanceButton;
    private LinearLayout gearBox;
    private LinearLayout bagBox;
    private LinearLayout shopBox;
    private TextView reincText;

    private final Runnable autoTick = new Runnable() {
        @Override
        public void run() {
            if (auto) {
                if (autoEnhance) autoEnhanceStep();
                challenge();
                handler.postDelayed(this, 1000);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        load();
        if (kills == 0 && reincCount == 0
                && gear[0] == null && gear[1] == null && gear[2] == null && gear[3] == null) {
            gear[0] = makeItem(0, 1, 0);
            gear[1] = makeItem(1, 1, 0);
            gear[2] = makeItem(2, 1, 0);
            gear[3] = makeItem(3, 1, 0);
        }
        if (autoEquip) autoEquipBest();
        Ui.setStatusBar(this, 0xFF0F1220, false);
        Ui.setNavigationBar(this, 0xFF0F1220, false);
        buildUi();
        if (shop.isEmpty()) refreshShop();
        updateUi();
        if (auto) handler.postDelayed(autoTick, 800);
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF0F1220);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        root.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        column.addView(bar);
        View back = new IconView(this, IconView.Kind.BACK, 0xFFF1F4FF);
        back.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
        back.setBackground(Ui.ripple(0x00000000, 99, 0x22FFFFFF));
        back.setClickable(true);
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        LinearLayout title = new LinearLayout(this);
        title.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 6);
        bar.addView(title, tlp);
        title.addView(Ui.text(this, "轮回勇者传说", 18, 0xFFF1F4FF, true));
        title.addView(Ui.text(this, "原生完整系统 · 装备/词条/商店/副本/转生", 8.5f, 0xFF8E9AB8, false));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 24));
        column.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 12));
        hero.setBackground(Ui.round(0xFF1B2033, Ui.dp(this, 16)));
        content.addView(hero);
        heroView = new CouyHeroView(this);
        hero.addView(heroView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 150)));
        statsText = Ui.text(this, "", 10, 0xFFB8C2D8, false);
        hero.addView(statsText);
        hpText = Ui.text(this, "", 9, 0xFFFF9BAA, false);
        hpText.setPadding(0, Ui.dp(this, 4), 0, 0);
        hero.addView(hpText);
        hpBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        hpBar.setMax(1000);
        hpBar.setProgressTintList(android.content.res.ColorStateList.valueOf(0xFFE05757));
        hpBar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF303850));
        hero.addView(hpBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 7)));

        LinearLayout dungeon = card(content, "副本", 10);
        dungeonText = Ui.text(this, "", 10, 0xFFB8C2D8, false);
        dungeon.addView(dungeonText);
        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        dungeon.addView(buttons);
        TextView fight = button("挑战", 0xFFE05757);
        fight.setOnClickListener(v -> challenge());
        buttons.addView(fight, new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f));
        autoButton = button("自动：关", 0xFF3F63D8);
        autoButton.setOnClickListener(v -> toggleAuto());
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, Ui.dp(this, 42), 1f);
        alp.leftMargin = Ui.dp(this, 6);
        buttons.addView(autoButton, alp);
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        dungeon.addView(row2);
        TextView next = button("下一层", 0xFF3E8E6A);
        next.setOnClickListener(v -> {
            dungeonLv++;
            wave = 1;
            bestLv = Math.max(bestLv, dungeonLv);
            updateUi();
        });
        row2.addView(next, new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f));
        TextView lower = button("降一层", 0xFF4B5573);
        lower.setOnClickListener(v -> {
            dungeonLv = Math.max(1, dungeonLv - 1);
            wave = 1;
            updateUi();
        });
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, Ui.dp(this, 38), 1f);
        llp.leftMargin = Ui.dp(this, 6);
        row2.addView(lower, llp);

        LinearLayout row3 = new LinearLayout(this);
        row3.setOrientation(LinearLayout.HORIZONTAL);
        dungeon.addView(row3);
        endlessButton = button("无尽：关", 0xFF7A5BB5);
        endlessButton.setOnClickListener(v -> {
            if (bestLv < 10) {
                toast("最高到达第 10 层后解锁无尽");
                return;
            }
            endless = !endless;
            if (endless) {
                endlessLv = Math.max(1, bestLv);
                addLog("进入无尽挑战，从第 " + endlessLv + " 层开始");
            } else {
                addLog("离开无尽挑战");
            }
            updateUi();
            save();
        });
        row3.addView(endlessButton, new LinearLayout.LayoutParams(0, Ui.dp(this, 36), 1f));
        sellButton = button("自动出售：关", 0xFF3E8E6A);
        sellButton.setOnClickListener(v -> {
            autoSell = !autoSell;
            if (autoSell) {
                autoEquipBest();
                sellUnusable();
                addLog("已开启自动出售：无法换装的全部出售");
            } else {
                addLog("已关闭自动出售");
            }
            updateUi();
            save();
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(0, Ui.dp(this, 36), 1f);
        slp.leftMargin = Ui.dp(this, 6);
        row3.addView(sellButton, slp);

        LinearLayout row4 = new LinearLayout(this);
        row4.setOrientation(LinearLayout.HORIZONTAL);
        dungeon.addView(row4);
        equipButton = button("自动换装：开", 0xFF4B5573);
        equipButton.setOnClickListener(v -> {
            autoEquip = !autoEquip;
            if (autoEquip) autoEquipBest();
            addLog(autoEquip ? "已开启自动更换更优装备" : "已关闭自动换装");
            updateUi();
            save();
        });
        row4.addView(equipButton, new LinearLayout.LayoutParams(0, Ui.dp(this, 34), 1f));
        enhanceButton = button("自动强化：关", 0xFF4B5573);
        enhanceButton.setOnClickListener(v -> {
            autoEnhance = !autoEnhance;
            if (autoEnhance) autoEnhanceStep();
            addLog(autoEnhance ? "已开启自动强化（每轮最多一次）" : "已关闭自动强化");
            updateUi();
            save();
        });
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(0, Ui.dp(this, 34), 1f);
        elp.leftMargin = Ui.dp(this, 6);
        row4.addView(enhanceButton, elp);

        logText = Ui.text(this, "点击挑战开始。", 9, 0xFFB8C2D8, false);
        logText.setPadding(0, Ui.dp(this, 6), 0, 0);
        dungeon.addView(logText);

        LinearLayout gearCard = card(content, "已装备", 10);
        gearBox = new LinearLayout(this);
        gearBox.setOrientation(LinearLayout.VERTICAL);
        gearCard.addView(gearBox);
        TextView strengthenAll = button("一键强化全部槽位", 0xFF3E8E6A);
        strengthenAll.setOnClickListener(v -> strengthenAll());
        gearCard.addView(strengthenAll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 34)));
        TextView equipBest = button("自动整理并装备最强", 0xFF3F63D8);
        equipBest.setOnClickListener(v -> {
            autoEquip = true;
            autoEquipBest();
            updateUi();
            save();
        });
        gearCard.addView(equipBest, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 34)));

        LinearLayout bagCard = card(content, "背包", 10);
        bagBox = new LinearLayout(this);
        bagBox.setOrientation(LinearLayout.VERTICAL);
        bagCard.addView(bagBox);

        LinearLayout shopCard = card(content, "商店", 10);
        shopBox = new LinearLayout(this);
        shopBox.setOrientation(LinearLayout.VERTICAL);
        shopCard.addView(shopBox);
        TextView refresh = button("刷新商店（" + format(shopCost()) + " 金币）", 0xFF3F63D8);
        refresh.setOnClickListener(v -> {
            if (gold < shopCost()) {
                toast("金币不够");
                return;
            }
            gold -= shopCost();
            refreshShop();
            updateUi();
        });
        shopCard.addView(refresh, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 36)));

        LinearLayout reinc = card(content, "转生", 10);
        reincText = Ui.text(this, "", 9.5f, 0xFFB8C2D8, false);
        reinc.addView(reincText);
        TextView doReinc = button("转生", 0xFFC98BFF);
        doReinc.setOnClickListener(v -> reincarnate());
        reinc.addView(doReinc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 40)));
        LinearLayout talentRow = new LinearLayout(this);
        talentRow.setOrientation(LinearLayout.HORIZONTAL);
        reinc.addView(talentRow);
        for (int i = 0; i < TALENTS.length; i++) {
            final int t = i;
            TextView b = button(TALENTS[i] + " +", 0xFF4B5573);
            b.setTextSize(9);
            b.setOnClickListener(v -> buyTalent(t));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 34), 1f);
            if (i > 0) lp.leftMargin = Ui.dp(this, 4);
            talentRow.addView(b, lp);
        }

        setContentView(root);
        content.setAlpha(0f);
        content.animate().alpha(1f).setDuration(300).start();
    }

    private LinearLayout card(LinearLayout parent, String title, float top) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.topMargin = Ui.dp(this, 10);
        parent.addView(header, hlp);
        header.addView(Ui.text(this, title, 13, 0xFFF1F4FF, true));
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(Ui.dp(this, 11), Ui.dp(this, 9), Ui.dp(this, 11), Ui.dp(this, 10));
        card.setBackground(Ui.round(0xFF1B2033, Ui.dp(this, 14)));
        parent.addView(card);
        return card;
    }

    private TextView button(String text, int color) {
        TextView b = Ui.text(this, text, 10.5f, 0xFFFFFFFF, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Ui.ripple(color, Ui.dp(this, 9), 0x40FFFFFF));
        b.setClickable(true);
        return b;
    }

    // ---- items ----

    private Item makeItem(int slot, int lv, int forceQuality) {
        Item item = new Item();
        item.slot = slot;
        item.level = Math.max(1, lv);
        int q = forceQuality >= 0 ? forceQuality : rollQuality();
        item.quality = q;
        double qc = QCOEF[q];
        int entries = 1 + q;
        StringBuilder detail = new StringBuilder();
        item.name = ITEM_NAMES[slot][Math.min(q, 4)] + " Lv." + item.level;
        for (int i = 0; i < entries; i++) {
            int type = random.nextInt(ENTRY_TYPES.length);
            double value = entryValue(type, item.level, qc);
            int entryQuality = 1 + random.nextInt(100);
            item.entries.add(new double[]{type, value, entryQuality});
            if (detail.length() > 0) detail.append(" · ");
            detail.append(ENTRY_NAMES[type]).append(" +").append(format(value))
                    .append(ENTRY_TYPES[type].endsWith("P") || ENTRY_TYPES[type].equals("CRIT")
                            || ENTRY_TYPES[type].equals("CRITDMG") ? "%" : "")
                    .append(" [").append(entryQuality).append("%]");
        }
        item.detail = detail.toString();
        item.price = Math.max(1, (long) (item.level * item.level * (q + 1) * 8));
        return item;
    }

    private int rollQuality() {
        double r = random.nextDouble();
        if (r < 0.25) return 0;
        if (r < 0.80) return 1;
        if (r < 0.95) return 2;
        if (r < 0.99) return 3;
        return 4;
    }

    private double entryValue(int type, int lv, double qc) {
        double r = random.nextDouble();
        double v;
        switch (type) {
            case 0: v = lv * 1 + r * lv / 2 + 1; break;
            case 1: v = lv * 0.4 + r * lv / 2 + 1; break;
            case 2: v = lv * 3 + r * lv / 2 + 1; break;
            case 3: v = lv * 0.11 + r * lv / 10 + 4; break;
            case 4: v = lv * 0.10 + r * lv / 10 + 4; break;
            case 5: v = lv * 0.13 + r * lv / 10 + 4; break;
            case 6: v = 5 + r * 5; break;
            case 7: v = 12 + r * 12; break;
            case 8: v = 0.6 * lv + r * lv / 2 + 1; break;
            default: v = lv * 0.11 + r * lv / 10 + 4; break;
        }
        return Math.max(1, Math.round(v * qc * 100) / 100.0);
    }

    private double equippedBonus(String type) {
        double sum = 0;
        int code = -1;
        for (int i = 0; i < ENTRY_TYPES.length; i++) if (ENTRY_TYPES[i].equals(type)) code = i;
        for (Item item : gear) {
            if (item == null) continue;
            for (double[] e : item.entries) if ((int) e[0] == code) sum += e[1];
        }
        return sum;
    }

    private double percent(String type) {
        int code = -1;
        for (int i = 0; i < ENTRY_TYPES.length; i++) if (ENTRY_TYPES[i].equals(type)) code = i;
        double sum = 0;
        for (Item item : gear) {
            if (item == null) continue;
            for (double[] e : item.entries) if ((int) e[0] == code) sum += e[1];
        }
        return sum;
    }

    private double maxHp() {
        double base = 200 + talents[0] * 20;
        return base + equippedBonus("HP") + base * percent("HPP") / 100;
    }

    private double attack() {
        double base = 10 + talents[1] * 3;
        return base + equippedBonus("ATK") + base * percent("ATKP") / 100;
    }

    private double defense() {
        double base = 2 + talents[2];
        return base + equippedBonus("DEF") + base * percent("DEFP") / 100;
    }

    private double crit() {
        return Math.min(100, 5 + equippedBonus("CRIT") + talents[3] * 2);
    }

    private double critDmg() {
        return 150 + equippedBonus("CRITDMG");
    }

    private double dps() {
        double a = attack();
        return (1 - crit() / 100) * a + crit() / 100 * critDmg() / 100 * a;
    }

    private double reduction() {
        double armor = defense();
        return 1 - 0.05 * armor / (1 + 0.0525 * armor);
    }

    private double monsterHp(int lv) {
        return lv * Math.pow(lv, 0.95) * (7 + random.nextInt(3));
    }

    private double monsterAtk(int lv) {
        return lv * Math.pow(lv, 0.9) * (1.2 + random.nextDouble() * 0.6);
    }

    // ---- battle ----

    private void challenge() {
        if (hp <= 0) hp = maxHp();
        int level = endless ? endlessLv : dungeonLv;
        boolean boss = !endless && wave >= 5;
        double mhp = monsterHp(level) * (boss ? 1.45 : 1 + (wave - 1) * 0.05);
        double matk = monsterAtk(level) * (boss ? 1.2 : 1 + (wave - 1) * 0.03);
        if (heroView != null) heroView.attack();
        int rounds = (int) Math.ceil(mhp / Math.max(1, dps()));
        double taken = matk * reduction() * Math.max(0, rounds - 1);
        if (hp > taken) {
            hp -= taken;
            consecutiveLosses = 0;
            gold += (long) (Math.pow(level, 1.16) * (11 + random.nextInt(5)) * (boss ? 2.2 : 1));
            kills++;
            double drop = boss ? 0.85 : 0.35;
            if (random.nextDouble() < drop) {
                int q = boss && random.nextDouble() < 0.20 ? 3 : -1;
                Item item = makeItem(random.nextInt(4), level + random.nextInt(3), q);
                addItem(item);
                addLog("获得 " + item.name);
            }
            if (endless) {
                endlessLv++;
                addLog("无尽第 " + level + " 层通过");
            } else {
                addLog((boss ? "Boss" : "第 " + wave + " 波") + "通过");
                wave++;
                if (wave > 5) {
                    dungeonLv++;
                    bestLv = Math.max(bestLv, dungeonLv);
                    wave = 1;
                    addLog("通关第 " + (dungeonLv - 1) + " 层，进入下一层");
                }
            }
        } else {
            hp = maxHp();
            consecutiveLosses++;
            if (auto) {
                if (consecutiveLosses >= 2 && dungeonLv > 1) {
                    dungeonLv--;
                    wave = 1;
                    consecutiveLosses = 0;
                    addLog("战斗失败，生命已恢复；自动降层继续刷");
                } else {
                    addLog("战斗失败，生命已恢复；自动战斗继续");
                }
            } else {
                addLog("战斗失败，生命已恢复");
            }
        }
        updateUi();
        save();
    }

    private void toggleAuto() {
        auto = !auto;
        handler.removeCallbacks(autoTick);
        if (auto) handler.postDelayed(autoTick, 700);
        updateUi();
    }

    private void autoEquipBest() {
        boolean changed = false;
        for (int slot = 0; slot < 4; slot++) {
            double bestScore = loadoutScore();
            int bestIndex = -1;
            for (int i = 0; i < backpack.size(); i++) {
                Item candidate = backpack.get(i);
                if (candidate.slot != slot) continue;
                Item preview = preview(candidate);
                if (preview == null) continue;
                Item old = gear[slot];
                gear[slot] = preview;
                double score = loadoutScore();
                gear[slot] = old;
                if (score > bestScore + 0.01) {
                    bestScore = score;
                    bestIndex = i;
                }
            }
            if (bestIndex >= 0) {
                Item old = gear[slot];
                Item chosen = backpack.remove(bestIndex);
                applySlotEnhance(chosen);
                gear[slot] = chosen;
                if (old != null) {
                    if (backpack.size() < 24) backpack.add(old);
                    else gold += old.price / 2;
                }
                addLog("自动装备 " + chosen.name + "（综合战力更高）");
                changed = true;
            }
        }
        if (autoSell) sellUnusable();
        if (changed) {
            hp = Math.min(hp, maxHp());
            updateUi();
            save();
        }
    }

    /** 模拟换装后的综合战力：输出 × 有效生命，防止高攻低续航装备覆盖稳定配装。 */
    private double loadoutScore() {
        double ehp = maxHp() / Math.max(0.05, reduction());
        double block = Math.max(0, Math.min(60,
                equippedBonus("BLOC") + percent("BLOCP")));
        ehp *= 1 + block / 100 * 0.5;
        return dps() * Math.pow(ehp, 0.7);
    }

    private Item preview(Item item) {
        try {
            Item copy = Item.decode(item.encode());
            applySlotEnhance(copy);
            return copy;
        } catch (Exception e) {
            return null;
        }
    }

    private boolean isUpgrade(Item item) {
        if (item == null) return false;
        if (gear[item.slot] == null) return true;
        Item preview = preview(item);
        if (preview == null) return false;
        Item old = gear[item.slot];
        double baseline = loadoutScore();
        gear[item.slot] = preview;
        double score = loadoutScore();
        gear[item.slot] = old;
        return score > baseline + 0.01;
    }

    private void addItem(Item item) {
        if (autoEquip && isUpgrade(item)) {
            Item old = gear[item.slot];
            applySlotEnhance(item);
            gear[item.slot] = item;
            if (old != null) {
                if (backpack.size() < 24) backpack.add(old);
                else gold += old.price / 2;
            }
            addLog("自动装备 " + item.name + "（综合战力更高）");
            hp = Math.min(hp, maxHp());
            if (autoSell) sellUnusable();
            return;
        }
        if (autoSell && !isUpgrade(item)) {
            gold += item.price;
            addLog("综合战力不提升，自动出售 " + item.name + " +" + format(item.price));
            return;
        }
        if (backpack.size() < 24) {
            backpack.add(item);
            return;
        }
        gold += item.price / 2;
        addLog("背包已满，自动出售 " + item.name);
    }

    /** Compare items before slot enhancement, so inherited levels cannot mask base strength. */
    private double baseScore(Item item) {
        if (item == null) return 0;
        double factor = Math.pow(1.055, Math.pow(Math.max(0, item.enhance), 1.1));
        return item.score() / factor;
    }

    private void applySlotEnhance(Item item) {
        if (item == null) return;
        int target = slotEnhance[item.slot];
        if (target <= 0) return;
        double factor = Math.pow(1.055, Math.pow(target, 1.1))
                / Math.pow(1.055, Math.pow(Math.max(0, item.enhance), 1.1));
        for (double[] e : item.entries) e[1] = Math.round(e[1] * factor * 100) / 100;
        item.enhance = target;
        item.name = item.name.replaceAll(" \\+.*$", "") + " +" + target;
        rebuildDetail(item);
    }

    /** Sell backpack items that cannot beat the currently equipped item in their slot. */
    private void sellUnusable() {
        for (int i = backpack.size() - 1; i >= 0; i--) {
            Item item = backpack.get(i);
            if (item.locked) continue;
            Item current = gear[item.slot];
            if (current != null && !isUpgrade(item)) {
                backpack.remove(i);
                gold += item.price;
                addLog("综合战力不提升，自动出售 " + item.name + " +" + format(item.price));
            }
        }
    }

    // ---- gear/backpack/shop ----

    private void equip(Item item) {
        Item old = gear[item.slot];
        applySlotEnhance(item);
        gear[item.slot] = item;
        backpack.remove(item);
        if (old != null && backpack.size() < 24) backpack.add(old);
        updateUi();
        save();
    }

    private void unequip(int slot) {
        Item item = gear[slot];
        if (item == null) return;
        if (backpack.size() >= 24) {
            toast("背包已满");
            return;
        }
        gear[slot] = null;
        backpack.add(item);
        addLog("卸下 " + item.name);
        updateUi();
        save();
    }

    private void showItem(Item item, boolean equipped) {
        String msg = item.detail + "\n\n品质：" + QUALITY[item.quality]
                + " · 等级 " + item.level + " · 槽位强化 +" + slotEnhance[item.slot]
                + (item.locked ? "\n状态：已锁定" : "")
                + "\n售价：" + format(item.price);
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(item.name)
                .setMessage(msg)
                .setNegativeButton(equipped ? "卸下" : "关闭", (d, w) -> {
                    if (equipped) unequip(item.slot);
                });
        if (equipped) {
            b.setPositiveButton("强化槽位", (d, w) -> strengthen(item));
            b.setNeutralButton("重铸", (d, w) -> reforge(item));
        } else {
            b.setPositiveButton("装备", (d, w) -> equip(item));
            b.setNeutralButton(item.locked ? "解锁" : "出售", (d, w) -> {
                if (item.locked) {
                    item.locked = false;
                    updateUi();
                    save();
                } else {
                    gold += item.price;
                    backpack.remove(item);
                    updateUi();
                    save();
                }
            });
        }
        b.show();
    }

    private long enhanceCost(Item item, int slot) {
        return (long) (item.level * (item.quality + 1) * 20
                * Math.pow(1.15, slotEnhance[slot]));
    }

    /** 自动战斗每轮最多强化一次，优先选择当前最便宜的槽位。 */
    private void autoEnhanceStep() {
        int bestSlot = -1;
        long bestCost = Long.MAX_VALUE;
        for (int slot = 0; slot < 4; slot++) {
            Item item = gear[slot];
            if (item == null) continue;
            long cost = enhanceCost(item, slot);
            if (cost < bestCost) {
                bestCost = cost;
                bestSlot = slot;
            }
        }
        if (bestSlot < 0 || gold < bestCost) return;
        gold -= bestCost;
        slotEnhance[bestSlot]++;
        applySlotEnhance(gear[bestSlot]);
        addLog("自动强化槽位 " + (bestSlot + 1) + " 至 +" + slotEnhance[bestSlot]);
        updateUi();
        save();
    }

    private void strengthen(Item item) {
        int slot = item.slot;
        long cost = enhanceCost(item, slot);
        if (gold < cost) {
            toast("金币不够");
            return;
        }
        gold -= cost;
        slotEnhance[slot]++;
        applySlotEnhance(item);
        addLog("槽位 " + (slot + 1) + " 强化至 +" + slotEnhance[slot]);
        updateUi();
        save();
    }

    private void reforge(Item item) {
        long cost = (long) (item.level * (item.quality + 1) * 30);
        if (gold < cost) {
            toast("金币不够");
            return;
        }
        gold -= cost;
        for (int i = 0; i < item.entries.size(); i++) {
            int type = random.nextInt(ENTRY_TYPES.length);
            double[] entry = item.entries.get(i);
            entry[0] = type;
            entry[1] = entryValue(type, item.level, QCOEF[item.quality]);
            if (entry.length > 2) entry[2] = 1 + random.nextInt(100);
        }
        item.enhance = 0;
        applySlotEnhance(item);
        rebuildDetail(item);
        updateUi();
        save();
    }

    private void rebuildDetail(Item item) {
        StringBuilder d = new StringBuilder();
        for (double[] e : item.entries) {
            if (d.length() > 0) d.append(" · ");
            int t = (int) e[0];
            d.append(ENTRY_NAMES[t]).append(" +").append(format(e[1]))
                    .append(ENTRY_TYPES[t].endsWith("P") || ENTRY_TYPES[t].equals("CRIT")
                            || ENTRY_TYPES[t].equals("CRITDMG") ? "%" : "");
            if (e.length > 2) d.append(" [").append((int) e[2]).append("%]");
        }
        item.detail = d.toString();
    }

    private void refreshShop() {
        shop.clear();
        for (int i = 0; i < 4; i++) {
            int lv = Math.min(110, Math.max(1, bestLv + random.nextInt(3) - 1));
            int quality = random.nextDouble() < 0.02 ? 4 : -1;
            shop.add(makeItem(i, lv, quality));
        }
    }

    private void strengthenAll() {
        int upgraded = 0;
        for (int slot = 0; slot < 4; slot++) {
            Item item = gear[slot];
            if (item == null) continue;
            for (int n = 0; n < 20; n++) {
                long cost = enhanceCost(item, slot);
                if (gold < cost) break;
                gold -= cost;
                slotEnhance[slot]++;
                applySlotEnhance(item);
                upgraded++;
            }
        }
        if (upgraded == 0) toast("金币不足，无法强化");
        else addLog("一键强化 " + upgraded + " 次");
        updateUi();
        save();
    }

    private long shopCost() {
        return 50L * Math.max(1, bestLv);
    }

    private void buy(Item item) {
        if (gold < item.price) {
            toast("金币不够");
            return;
        }
        gold -= item.price;
        shop.remove(item);
        addItem(item);
        updateUi();
        save();
    }

    // ---- reincarnation ----

    private int reincGain() {
        return bestLv < 15 ? 0 : Math.max(1, bestLv / 5);
    }

    private void reincarnate() {
        int gain = reincGain();
        if (gain <= 0) {
            toast("达到第 15 层后才能转生");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("转生")
                .setMessage("获得 " + gain + " 转生点。装备、背包装备、金币和层数会重置；转生点永久保留。")
                .setNegativeButton("取消", null)
                .setPositiveButton("转生", (d, w) -> {
                    reincPoints += gain;
                    reincCount++;
                    gold = 0;
                    dungeonLv = 1;
                    bestLv = 1;
                    wave = 1;
                    endless = false;
                    endlessLv = 1;
                    autoSell = false;
                    autoEnhance = false;
                    java.util.Arrays.fill(gear, null);
                    java.util.Arrays.fill(slotEnhance, 0);
                    backpack.clear();
                    shop.clear();
                    refreshShop();
                    hp = maxHp();
                    addLog("转生完成，获得 " + gain + " 点");
                    updateUi();
                    save();
                })
                .show();
    }

    private void buyTalent(int t) {
        int cost = 1 + talents[t];
        if (reincPoints < cost) {
            toast("转生点不够");
            return;
        }
        reincPoints -= cost;
        talents[t]++;
        hp = maxHp();
        updateUi();
        save();
    }

    // ---- ui/load/save ----

    private void updateUi() {
        if (statsText == null) return;
        double max = maxHp();
        hp = Math.min(hp <= 0 ? max : hp, max);
        statsText.setText("攻击 " + format(attack()) + " · 防御 " + format(defense())
                + " · DPS " + format(dps()) + " · 暴击 " + format(crit()) + "%"
                + "\n金币 " + format(gold) + " · 击杀 " + kills + " · 转生点 " + reincPoints);
        hpText.setText("生命 " + format(hp) + " / " + format(max)
                + " · 减伤 " + format((1 - reduction()) * 100) + "%");
        hpBar.setProgress((int) (hp / max * 1000));
        if (heroView != null) heroView.setStage(endless ? endlessLv : dungeonLv);
        int shownLevel = endless ? endlessLv : dungeonLv;
        dungeonText.setText(endless
                ? "无尽第 " + endlessLv + " 层 · 最高 " + bestLv
                : "第 " + dungeonLv + " 层 · " + (wave >= 5 ? "Boss 波" : "事件 " + wave + " / 5")
                + " · 最高 " + bestLv
                + "\n怪物生命 " + format(monsterHp(shownLevel) * (wave >= 5 ? 1.8 : 1)));
        autoButton.setText(auto ? "自动：开" : "自动：关");
        autoButton.setBackground(Ui.ripple(auto ? 0xFF3E8E6A : 0xFF3F63D8, 9, 0x40FFFFFF));
        if (endlessButton != null) endlessButton.setText(endless ? "无尽：开" : "无尽：关");
        if (sellButton != null) sellButton.setText(autoSell ? "自动出售：开" : "自动出售：关");
        if (equipButton != null) equipButton.setText(autoEquip ? "自动换装：开" : "自动换装：关");
        if (enhanceButton != null) enhanceButton.setText(autoEnhance ? "自动强化：开" : "自动强化：关");
        logText.setText(log.length() == 0 ? "点击挑战开始。" : log.toString());
        reincText.setText("转生 " + reincCount + " 次 · 本次可获得 " + reincGain()
                + " 点\n生命 +" + talents[0] * 20 + " · 攻击 +" + talents[1] * 3
                + " · 防御 +" + talents[2] + " · 暴击 +" + talents[3] * 2 + "%");
        renderGear();
        renderBag();
        renderShop();
    }

    private void renderGear() {
        gearBox.removeAllViews();
        for (int i = 0; i < 4; i++) {
            Item item = gear[i];
            TextView row = Ui.text(this, item == null ? SLOTS[i] + " · 空"
                            : SLOTS[i] + " · " + item.name + "\n" + item.detail,
                    9, item == null ? 0xFF68738C : QCOLOR[item.quality], false);
            row.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            row.setClickable(true);
            row.setOnClickListener(v -> {
                if (item != null) showItem(item, true);
            });
            gearBox.addView(row);
        }
    }

    private void renderBag() {
        bagBox.removeAllViews();
        if (backpack.isEmpty()) {
            bagBox.addView(Ui.text(this, "背包为空", 9, 0xFF68738C, false));
            return;
        }
        for (Item item : new ArrayList<>(backpack)) {
            TextView row = Ui.text(this, (item.locked ? "🔒 " : "") + item.name + "\n" + item.detail
                    + "  ·  " + format(item.price) + " 金币", 8.5f, QCOLOR[item.quality], false);
            row.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
            row.setClickable(true);
            row.setOnClickListener(v -> showItem(item, false));
            row.setOnLongClickListener(v -> {
                item.locked = !item.locked;
                addLog(item.locked ? "已锁定 " + item.name : "已解锁 " + item.name);
                updateUi();
                save();
                return true;
            });
            bagBox.addView(row);
        }
    }

    private void renderShop() {
        shopBox.removeAllViews();
        for (Item item : new ArrayList<>(shop)) {
            TextView row = Ui.text(this, item.name + "  " + format(item.price) + " 金币\n"
                    + item.detail, 8.5f, QCOLOR[item.quality], false);
            row.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
            row.setClickable(true);
            row.setOnClickListener(v -> buy(item));
            shopBox.addView(row);
        }
    }

    private void addLog(String message) {
        if (log.length() > 0) log.append('\n');
        log.append(message);
        String[] lines = log.toString().split("\n");
        if (lines.length > 4) {
            log.setLength(0);
            for (int i = lines.length - 4; i < lines.length; i++) {
                if (log.length() > 0) log.append('\n');
                log.append(lines[i]);
            }
        }
    }

    private void toast(String msg) {
        Ui.toast(this, msg);
    }

    private void load() {
        android.content.SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        gold = sp.getLong("gold", 0);
        hp = parse(sp.getString("hp", "200"));
        kills = sp.getInt("kills", 0);
        dungeonLv = sp.getInt("dungeon", 1);
        bestLv = sp.getInt("best", 1);
        reincPoints = sp.getInt("points", 0);
        reincCount = sp.getInt("reinc", 0);
        wave = sp.getInt("wave", 1);
        endless = sp.getBoolean("endless", false);
        endlessLv = sp.getInt("endlessLv", 1);
        autoSell = sp.getBoolean("autoSell", false);
        autoEquip = sp.getBoolean("autoEquip", true);
        autoEnhance = sp.getBoolean("autoEnhance", false);
        auto = sp.getBoolean("auto", false);
        for (int i = 0; i < 4; i++) {
            talents[i] = sp.getInt("talent" + i, 0);
            String data = sp.getString("gear" + i, null);
            if (data != null) gear[i] = Item.decode(data);
            slotEnhance[i] = sp.getInt("enhanceSlot" + i,
                    gear[i] == null ? 0 : Math.max(0, gear[i].enhance));
            if (gear[i] != null) {
                gear[i].enhance = slotEnhance[i];
                gear[i].name = gear[i].name.replaceAll(" \\+.*$", "")
                        + (slotEnhance[i] > 0 ? " +" + slotEnhance[i] : "");
            }
        }
        for (int i = 0; i < 24; i++) {
            String data = sp.getString("bag" + i, null);
            if (data != null) {
                Item item = Item.decode(data);
                if (item != null) { rebuildDetail(item); backpack.add(item); }
            }
        }
        if (kills == 0 && reincCount == 0
                && gear[0] == null && gear[1] == null && gear[2] == null && gear[3] == null) {
            gear[0] = makeItem(0, 1, 0);
            gear[1] = makeItem(1, 1, 0);
            gear[2] = makeItem(2, 1, 0);
            gear[3] = makeItem(3, 1, 0);
        }
        if (hp <= 0) hp = maxHp();
    }

    private void save() {
        android.content.SharedPreferences.Editor e = getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putLong("gold", gold)
                .putString("hp", Double.toString(hp))
                .putInt("kills", kills)
                .putInt("dungeon", dungeonLv)
                .putInt("best", bestLv)
                .putInt("points", reincPoints)
                .putInt("reinc", reincCount)
                .putInt("wave", wave)
                .putBoolean("endless", endless)
                .putInt("endlessLv", endlessLv)
                .putBoolean("autoSell", autoSell)
                .putBoolean("autoEquip", autoEquip)
                .putBoolean("autoEnhance", autoEnhance)
                .putInt("enhanceSlot0", slotEnhance[0])
                .putInt("enhanceSlot1", slotEnhance[1])
                .putInt("enhanceSlot2", slotEnhance[2])
                .putInt("enhanceSlot3", slotEnhance[3])
                .putBoolean("auto", auto);
        for (int i = 0; i < 4; i++) {
            e.putInt("talent" + i, talents[i]);
            e.putString("gear" + i, gear[i] == null ? null : gear[i].encode());
        }
        for (int i = 0; i < 24; i++) {
            e.putString("bag" + i, i < backpack.size() ? backpack.get(i).encode() : null);
        }
        e.apply();
    }

    private double parse(String s) {
        try {
            return Double.parseDouble(s);
        } catch (Exception e) {
            return 0;
        }
    }

    private String format(double v) {
        if (v >= 1_000_000) return String.format(Locale.ROOT, "%.2fM", v / 1_000_000);
        if (v >= 1_000) return String.format(Locale.ROOT, "%.1fK", v / 1_000);
        return String.format(Locale.ROOT, "%.0f", v);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(autoTick);
        save();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (auto) handler.postDelayed(autoTick, 800);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        save();
        super.onDestroy();
    }

    private static class Item {
        String name;
        int slot;
        int quality;
        int level;
        int enhance;
        long price;
        boolean locked;
        String detail = "";
        final List<double[]> entries = new ArrayList<>();

        double score() {
            double s = 0;
            for (double[] e : entries) {
                int t = (int) e[0];
                double v = e[1];
                if (t == 0) s += v * 4;
                else if (t == 1) s += v * 3;
                else if (t == 2) s += v * 0.12;
                else if (t == 3) s += v * 3;
                else if (t == 4) s += v * 3;
                else if (t == 5) s += v * 0.5;
                else if (t == 6) s += v * 2;
                else if (t == 7) s += v * 0.4;
                else if (t == 8) s += v * 1.5;
                else if (t == 9) s += v * 2;
            }
            return s;
        }

        String encode() {
            StringBuilder b = new StringBuilder();
            b.append(slot).append('|').append(quality).append('|').append(level)
                    .append('|').append(enhance).append('|').append(price).append('|').append(name)
                    .append("|@").append(locked ? "1" : "0");
            for (double[] e : entries) {
                b.append('|').append((int) e[0]).append(',').append(e[1]);
                if (e.length > 2) b.append(',').append((int) e[2]);
            }
            return b.toString();
        }

        static Item decode(String s) {
            try {
                String[] p = s.split("\\|");
                Item item = new Item();
                item.slot = Integer.parseInt(p[0]);
                item.quality = Integer.parseInt(p[1]);
                item.level = Integer.parseInt(p[2]);
                item.enhance = Integer.parseInt(p[3]);
                item.price = Long.parseLong(p[4]);
                item.name = p[5];
                int start = 6;
                if (p.length > 6 && p[6].startsWith("@")) {
                    item.locked = "1".equals(p[6].substring(1));
                    start = 7;
                }
                for (int i = start; i < p.length; i++) {
                    String[] v = p[i].split(",");
                    item.entries.add(new double[]{
                            Double.parseDouble(v[0]),
                            Double.parseDouble(v[1]),
                            v.length > 2 ? Double.parseDouble(v[2]) : 50
                    });
                }
                return item;
            } catch (Exception e) {
                return null;
            }
        }
    }
}
