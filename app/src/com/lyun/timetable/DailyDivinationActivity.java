package com.lyun.timetable;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

/**
 * Daily sixty-four hexagram reading. The hexagram is stable per device per day,
 * but different installs get different readings.
 */
public class DailyDivinationActivity extends Activity {

    private static final String PREFS = "daily_divination";
    private static final String[] TRI_NAMES = {"乾", "兑", "离", "震", "巽", "坎", "艮", "坤"};
    private static final String[] TRI_SYMBOLS = {"☰", "☱", "☲", "☳", "☴", "☵", "☶", "☷"};
    private static final String[] TRI_IMAGES = {"天", "泽", "火", "雷", "风", "水", "山", "地"};
    // bottom-to-top, 1 = yang, 0 = yin
    private static final int[][] TRI_LINES = {
            {1, 1, 1}, {1, 1, 0}, {1, 0, 1}, {1, 0, 0},
            {0, 1, 1}, {0, 1, 0}, {0, 0, 1}, {0, 0, 0}
    };
    private static final String[] TRI_VERSES = {
            "天行健，君子以自强不息。", "丽泽，兑；君子以朋友讲习。",
            "明两作，离；大人以继明照于四方。", "洊雷，震；君子以恐惧修省。",
            "随风，巽；君子以申命行事。", "水洊至，习坎；君子以常德行。",
            "兼山，艮；君子以思不出其位。", "地势坤，君子以厚德载物。"
    };
    private static final String[] TRI_READINGS = {
            "刚健、启动、决断", "悦纳、沟通、分享", "表达、洞察、展示",
            "行动、突破、惊醒", "顺势、沟通、渗透", "谨慎、蓄力、反复",
            "停止、收尾、边界", "承载、整理、配合"
    };
    private static final String[] TRI_GOOD = {
            "启动、决断、运动", "社交、分享、请教", "表达、展示、创作", "复盘、行动、断舍离",
            "沟通、学习、推进", "蓄力、阅读、存钱", "静心、整理、早睡", "整理、协作、收尾"
    };
    private static final String[] TRI_BAD = {
            "骄傲、硬碰硬", "口舌、过度承诺", "情绪化、熬夜", "冲动、争执",
            "犹豫、反复", "冒险、借贷", "拖延、固执", "逞强、急躁"
    };
    private static final String[] HEX_NAMES = {
            "乾为天", "坤为地", "水雷屯", "山水蒙", "水天需", "天水讼", "地水师", "水地比",
            "风天小畜", "天泽履", "地天泰", "天地否", "天火同人", "火天大有", "地山谦", "雷地豫",
            "泽雷随", "山风蛊", "地泽临", "风地观", "火雷噬嗑", "山火贲", "山地剥", "地雷复",
            "天雷无妄", "山天大畜", "山雷颐", "泽风大过", "坎为水", "离为火", "泽山咸", "雷风恒",
            "天山遁", "雷天大壮", "火地晋", "地火明夷", "风火家人", "火泽睽", "水山蹇", "雷水解",
            "山泽损", "风雷益", "泽天夬", "天风姤", "泽地萃", "地风升", "泽水困", "水风井",
            "泽火革", "火风鼎", "震为雷", "艮为山", "风山渐", "雷泽归妹", "雷火丰", "火山旅",
            "巽为风", "兑为泽", "风水涣", "水泽节", "风泽中孚", "雷山小过", "水火既济", "火水未济"
    };
    // rows: upper 乾兑离震巽坎艮坤; columns: lower 乾兑离震巽坎艮坤
    private static final int[][] KING_WEN = {
            {1, 10, 13, 25, 44, 6, 33, 12},
            {43, 58, 49, 17, 28, 47, 31, 45},
            {14, 38, 30, 21, 50, 64, 56, 35},
            {34, 54, 55, 51, 32, 40, 62, 16},
            {9, 61, 37, 42, 57, 59, 53, 20},
            {5, 60, 63, 3, 48, 29, 39, 8},
            {26, 41, 22, 27, 18, 4, 52, 23},
            {11, 19, 36, 24, 46, 7, 15, 2}
    };

    private TextView resultBox;
    private TextView revealButton;
    private int upper;
    private int lower;
    private int kingWen;
    private String today;
    private String seed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.setStatusBar(this, 0xFF111C24, false);
        Ui.setNavigationBar(this, 0xFF111C24, false);

        android.content.SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        today = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        seed = sp.getString("device_seed", "");
        if (seed.isEmpty()) {
            seed = UUID.randomUUID().toString();
            sp.edit().putString("device_seed", seed).apply();
        }
        int choice = Math.floorMod((today + "|" + seed).hashCode(), 64);
        upper = choice / 8;
        lower = choice % 8;
        kingWen = KING_WEN[upper][lower];

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(Ui.gradient(0xFF111C24, 0xFF28332F, 0));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        root.addView(bar);
        View back = new IconView(this, IconView.Kind.BACK, 0xFFF2E2BE);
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
        tc.addView(Ui.text(this, "每日占卜", 18, 0xFFF2E2BE, true));
        tc.addView(Ui.text(this, "以日取卦 · 六十四卦", 9.8f, 0x99F2E2BE, false));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(Ui.dp(this, 22), Ui.dp(this, 8), Ui.dp(this, 22), Ui.dp(this, 26));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        scroll.addView(content);

        TextView date = Ui.text(this, LocalDate.now().format(
                DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.CHINA)),
                10.5f, 0x99F2E2BE, false);
        content.addView(date);

        TextView taiji = Ui.text(this, "☯", 68, 0xFFFFD28A, false);
        taiji.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp2.topMargin = Ui.dp(this, 6);
        content.addView(taiji, tlp2);

        TextView intro = Ui.text(this, "静心，听自己的呼吸。\n今日只取一卦，不急，不贪。",
                11.5f, 0xCCF2E2BE, false);
        intro.setGravity(Gravity.CENTER);
        intro.setLineSpacing(Ui.dp(this, 4), 1f);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = Ui.dp(this, 8);
        content.addView(intro, ilp);

        resultBox = Ui.text(this, "", 12, 0xFFF2E2BE, false);
        resultBox.setGravity(Gravity.CENTER);
        resultBox.setLineSpacing(Ui.dp(this, 5), 1f);
        resultBox.setVisibility(View.GONE);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(this, 12);
        content.addView(resultBox, rlp);

        revealButton = Ui.text(this, "诚心求卦", 15, 0xFF2A2113, true);
        revealButton.setGravity(Gravity.CENTER);
        revealButton.setBackground(Ui.ripple(0xFFFFD28A, Ui.dp(this, 15), 0x55FFFFFF));
        revealButton.setClickable(true);
        revealButton.setOnClickListener(v -> reveal());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 52));
        blp.topMargin = Ui.dp(this, 22);
        content.addView(revealButton, blp);

        TextView note = Ui.text(this, "传统卦象仅供娱乐与自省，不构成任何决策建议。",
                9.2f, 0x77F2E2BE, false);
        note.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = Ui.dp(this, 16);
        content.addView(note, nlp);

        setContentView(root);
        if ((today + "|" + seed).equals(sp.getString("revealed_key", ""))) {
            showResult(false);
        }
    }

    private void reveal() {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString("revealed_key", today + "|" + seed).apply();
        showResult(true);
    }

    private void showResult(boolean animate) {
        revealButton.setVisibility(View.GONE);
        resultBox.setVisibility(View.VISIBLE);
        String text = "第" + kingWen + "卦 · " + HEX_NAMES[kingWen - 1]
                + "\n上卦 " + TRI_SYMBOLS[upper] + TRI_NAMES[upper] + " · " + TRI_IMAGES[upper]
                + "　下卦 " + TRI_SYMBOLS[lower] + TRI_NAMES[lower] + " · " + TRI_IMAGES[lower]
                + "\n六爻（上 → 下）\n" + linesText()
                + "\n" + TRI_VERSES[upper]
                + "\n\n" + TRI_READINGS[upper] + "；" + TRI_READINGS[lower]
                + "\n\n宜：" + TRI_GOOD[upper] + "、" + TRI_GOOD[lower]
                + "\n忌：" + TRI_BAD[upper] + "、" + TRI_BAD[lower];
        resultBox.setText(text);
        if (animate) {
            resultBox.setAlpha(0f);
            resultBox.setTranslationY(Ui.dp(this, 14));
            resultBox.setScaleX(0.96f);
            resultBox.setScaleY(0.96f);
            resultBox.animate().alpha(1f).translationY(0f)
                    .scaleX(1f).scaleY(1f).setDuration(460).start();
            revealButton.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
        }
    }

    private String linesText() {
        StringBuilder b = new StringBuilder();
        for (int pos = 5; pos >= 0; pos--) {
            int bit = pos >= 3 ? TRI_LINES[upper][pos - 3] : TRI_LINES[lower][pos];
            String[] numbers = {"初", "二", "三", "四", "五", "上"};
            String yinYang = bit == 1 ? "九" : "六";
            String name = pos == 0 ? "初" + yinYang
                    : pos == 5 ? "上" + yinYang : yinYang + numbers[pos];
            b.append(bit == 1 ? "▅▅▅▅▅" : "▅▅  ▅▅")
                    .append("  ").append(name);
            if (pos > 0) b.append('\n');
        }
        return b.toString();
    }
}
