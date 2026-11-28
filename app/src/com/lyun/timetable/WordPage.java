package com.lyun.timetable;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A small offline vocabulary trainer inspired by Word-Force.
 * Word lists are bundled from Aoi0420/Word-Force (MIT).
 */
public class WordPage extends FrameLayout {

    private static final String PREFS = "word_force";
    private static final String[] BANK_NAMES = {"默认词库", "CET-4", "CET-6", "高考", "中考"};
    private static final int[] BANK_RAW = {R.raw.wordbank_default, R.raw.wordbank_cet4,
            R.raw.wordbank_cet6, R.raw.wordbank_gaokao, R.raw.wordbank_zhongkao};

    private static class Word {
        String en;
        String pos;
        String zh;
    }

    private final MainActivity host;
    private final List<Word> words = new ArrayList<>();
    private JSONObject levels = new JSONObject();
    private final Set<String> wrong = new LinkedHashSet<>();
    private int bank = 0;
    private Word current;
    private boolean answered = false;
    private boolean reviewMode = false;
    private Word preferredWord;
    private int todayCorrect = 0;
    private int todayWrong = 0;
    private String today;

    private TextView bankButton;
    private TextView reviewButton;
    private TextView wrongBookButton;
    private TextView progressText;
    private TextView todayText;
    private TextView wordText;
    private TextView posText;
    private TextView levelText;
    private TextView feedback;
    private LinearLayout options;
    private LinearLayout wordCard;

    public WordPage(MainActivity host) {
        super(host);
        this.host = host;
        setBackgroundColor(Ui.BG);
        bank = host.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("bank", 0);
        if (bank < 0 || bank >= BANK_NAMES.length) bank = 0;
        buildUi();
        loadBank();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(host);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(Ui.dp(host, 16), Ui.dp(host, 8), Ui.dp(host, 16), Ui.dp(host, 24));
        addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout content = new LinearLayout(host);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);

        LinearLayout top = new LinearLayout(host);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(top);
        bankButton = Ui.text(host, "默认词库", 11.5f, Ui.PRIMARY, true);
        bankButton.setGravity(Gravity.CENTER);
        bankButton.setBackground(Ui.ripple(Ui.PRIMARY_SOFT, 99, 0x20356DF3));
        bankButton.setPadding(Ui.dp(host, 12), Ui.dp(host, 7), Ui.dp(host, 12), Ui.dp(host, 7));
        bankButton.setClickable(true);
        bankButton.setOnClickListener(v -> showBankPicker());
        top.addView(bankButton, new LinearLayout.LayoutParams(0, Ui.dp(host, 34), 1f));

        TextView searchButton = Ui.text(host, "搜索", 11.5f, Ui.PRIMARY, true);
        searchButton.setGravity(Gravity.CENTER);
        searchButton.setBackground(Ui.ripple(Ui.SURFACE, 99, 0x18356DF3));
        searchButton.setClickable(true);
        searchButton.setOnClickListener(v -> showWordSearch());
        LinearLayout.LayoutParams searchLp = new LinearLayout.LayoutParams(
                Ui.dp(host, 56), Ui.dp(host, 34));
        searchLp.leftMargin = Ui.dp(host, 6);
        top.addView(searchButton, searchLp);

        reviewButton = Ui.text(host, "错题复习", 11.5f, Ui.MUTED, true);
        reviewButton.setGravity(Gravity.CENTER);
        reviewButton.setBackground(Ui.ripple(Ui.SURFACE, 99, 0x18356DF3));
        reviewButton.setPadding(Ui.dp(host, 12), Ui.dp(host, 7), Ui.dp(host, 12), Ui.dp(host, 7));
        reviewButton.setClickable(true);
        reviewButton.setOnClickListener(v -> toggleReview());
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                Ui.dp(host, 82), Ui.dp(host, 34));
        rlp.leftMargin = Ui.dp(host, 6);
        top.addView(reviewButton, rlp);

        LinearLayout stats = new LinearLayout(host);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setBackground(Ui.round(Ui.SURFACE, Ui.dp(host, 16)));
        stats.setPadding(Ui.dp(host, 14), Ui.dp(host, 10), Ui.dp(host, 14), Ui.dp(host, 10));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(host, 12);
        content.addView(stats, slp);
        LinearLayout pcol = new LinearLayout(host);
        pcol.setOrientation(LinearLayout.VERTICAL);
        stats.addView(pcol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        progressText = Ui.text(host, "已掌握 0 / 0", 13, Ui.TEXT, true);
        pcol.addView(progressText);
        todayText = Ui.text(host, "今日 0 对 · 0 错", 9.8f, Ui.MUTED, false);
        pcol.addView(todayText);

        wrongBookButton = Ui.text(host, "错题本 0", 10, Ui.PRIMARY, true);
        wrongBookButton.setGravity(Gravity.CENTER);
        wrongBookButton.setPadding(Ui.dp(host, 10), Ui.dp(host, 7), Ui.dp(host, 10), Ui.dp(host, 7));
        wrongBookButton.setBackground(Ui.ripple(Ui.PRIMARY_SOFT, 99, 0x20356DF3));
        wrongBookButton.setClickable(true);
        wrongBookButton.setOnClickListener(v -> showWrongBook());
        LinearLayout.LayoutParams wbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(host, 34));
        wbLp.leftMargin = Ui.dp(host, 8);
        stats.addView(wrongBookButton, wbLp);
        reviewButton.setTag("review");

        wordCard = new LinearLayout(host);
        wordCard.setOrientation(LinearLayout.VERTICAL);
        wordCard.setGravity(Gravity.CENTER);
        wordCard.setBackground(Ui.gradient(0xFFFFFFFF, 0xFFF2F6FF, Ui.dp(host, 22)));
        wordCard.setPadding(Ui.dp(host, 18), Ui.dp(host, 22), Ui.dp(host, 18), Ui.dp(host, 20));
        wordCard.setElevation(Ui.dp(host, 1));
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 170));
        wlp.topMargin = Ui.dp(host, 14);
        content.addView(wordCard, wlp);
        levelText = Ui.text(host, "Lv.0", 9.5f, Ui.PRIMARY, true);
        levelText.setLetterSpacing(0.08f);
        wordCard.addView(levelText);
        wordText = Ui.text(host, "word", 34, Ui.TEXT, true);
        wordText.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        wordText.setGravity(Gravity.CENTER);
        wordText.setMaxLines(2);
        wordText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        wordCard.addView(wordText);
        posText = Ui.text(host, "", 11, Ui.MUTED, false);
        posText.setGravity(Gravity.CENTER);
        wordCard.addView(posText);
        TextView speak = Ui.text(host, "🔊 发音", 10.5f, Ui.PRIMARY, true);
        speak.setGravity(Gravity.CENTER);
        speak.setPadding(Ui.dp(host, 10), Ui.dp(host, 4), Ui.dp(host, 10), Ui.dp(host, 4));
        speak.setClickable(true);
        speak.setOnClickListener(v -> {
            if (current == null) return;
            speak.animate().scaleX(1.12f).scaleY(1.12f).setDuration(70)
                    .withEndAction(() -> speak.animate().scaleX(1f).scaleY(1f)
                            .setDuration(120).start()).start();
            Pronunciation.speak(host, current.en);
        });
        LinearLayout.LayoutParams speakLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        speakLp.topMargin = Ui.dp(host, 4);
        wordCard.addView(speak, speakLp);

        feedback = Ui.text(host, "选择正确的中文释义", 10.2f, Ui.MUTED, false);
        feedback.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = Ui.dp(host, 10);
        content.addView(feedback, flp);

        options = new LinearLayout(host);
        options.setOrientation(LinearLayout.VERTICAL);
        content.addView(options);

        TextView note = Ui.text(host,
                "词库来自 Word-Force · MIT License\n答对升级，答错降级；Lv.7 视为已掌握",
                8.8f, Ui.FAINT, false);
        note.setGravity(Gravity.CENTER);
        note.setLineSpacing(Ui.dp(host, 2), 1f);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = Ui.dp(host, 18);
        content.addView(note, nlp);
    }

    private void loadBank() {
        words.clear();
        try {
            StringBuilder sb = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                    host.getResources().openRawResource(BANK_RAW[bank]), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
            }
            JSONArray arr = new JSONArray(sb.toString());
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Word w = new Word();
                w.en = o.optString("en", "").trim();
                w.pos = o.optString("pos", "").trim();
                w.zh = o.optString("zh", "").trim();
                if (!w.en.isEmpty() && !w.zh.isEmpty()) words.add(w);
            }
        } catch (Exception ignored) {
        }
        if (words.isEmpty()) addFallbackWords();
        try {
            levels = new JSONObject(host.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString("levels_" + bank, "{}"));
        } catch (Exception e) {
            levels = new JSONObject();
        }
        wrong.clear();
        try {
            JSONArray arr = new JSONArray(host.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                    .getString("wrong_" + bank, "[]"));
            for (int i = 0; i < arr.length(); i++) wrong.add(arr.optString(i));
        } catch (Exception ignored) {
        }
        today = LocalDate.now().toString();
        todayCorrect = host.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt("correct_" + today, 0);
        todayWrong = host.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt("wrong_" + today, 0);
        bankButton.setText(BANK_NAMES[bank]);
        reviewMode = false;
        preferredWord = null;
        reviewButton.setText("错题复习");
        reviewButton.setTextColor(Ui.MUTED);
        current = null;
        nextWord();
    }

    private void nextWord() {
        answered = false;
        List<Word> pool = new ArrayList<>();
        for (Word w : words) {
            if (levelOf(w.en) >= 7) continue;
            if (reviewMode && !wrong.contains(w.en)) continue;
            pool.add(w);
        }
        if (pool.isEmpty()) {
            current = null;
            wordText.setText(reviewMode ? "错题已清空" : "本词库已掌握");
            posText.setText(reviewMode ? "切换词库或关闭错题复习继续学习" : "可以切换词库继续");
            levelText.setText("");
            feedback.setText("");
            options.removeAllViews();
            return;
        }
        if (preferredWord != null && pool.contains(preferredWord)) {
            current = preferredWord;
            preferredWord = null;
        } else {
            preferredWord = null;
            if (pool.size() > 1 && current != null) pool.remove(current);
            Collections.shuffle(pool);
            current = pool.get(0);
        }
        wordText.setText(current.en);
        posText.setText(current.pos);
        levelText.setText("Lv." + levelOf(current.en));
        feedback.setText("选择正确的中文释义");
        feedback.setTextColor(Ui.MUTED);
        buildOptions(current);
        wordCard.setAlpha(0f);
        wordCard.setScaleX(0.97f);
        wordCard.setScaleY(0.97f);
        wordCard.animate().alpha(1f).scaleX(1f).scaleY(1f)
                .setDuration(260).start();
        updateStats();
    }

    private void buildOptions(Word word) {
        options.removeAllViews();
        List<String> choices = new ArrayList<>();
        choices.add(word.zh);
        int guard = 0;
        while (choices.size() < 4 && guard++ < 80) {
            Word other = words.get((int) (Math.random() * words.size()));
            if (other == word || choices.contains(other.zh)) continue;
            choices.add(other.zh);
        }
        while (choices.size() < 4) choices.add("（暂无选项）" + choices.size());
        Collections.shuffle(choices);
        for (String choice : choices) {
            TextView option = Ui.text(host, choice, 13, Ui.TEXT, false);
            option.setGravity(Gravity.CENTER_VERTICAL);
            option.setPadding(Ui.dp(host, 16), Ui.dp(host, 12), Ui.dp(host, 16), Ui.dp(host, 12));
            option.setBackground(Ui.ripple(Ui.SURFACE, Ui.dp(host, 14), 0x18356DF3));
            option.setClickable(true);
            option.setOnClickListener(v -> answer(word, choice, option));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(host, 8);
            options.addView(option, lp);
        }
    }

    private void answer(Word word, String choice, TextView selected) {
        if (answered) return;
        answered = true;
        selected.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY);
        selected.animate().scaleX(1.04f).scaleY(1.04f).setDuration(80)
                .withEndAction(() -> selected.animate().scaleX(1f).scaleY(1f)
                        .setDuration(120).start()).start();
        boolean correct = word.zh.equals(choice);
        int level = levelOf(word.en);
        if (correct) {
            level = Math.min(7, level + 1);
            todayCorrect++;
            feedback.setText("答对了 · Lv." + level + (level >= 7 ? " · 已掌握" : ""));
            feedback.setTextColor(Ui.GREEN);
            selected.setBackground(Ui.round(Ui.GREEN_SOFT, Ui.dp(host, 14)));
            if (level >= 7) wrong.remove(word.en);
        } else {
            level = Math.max(0, level - 1);
            todayWrong++;
            wrong.add(word.en);
            feedback.setText("答错了 · 正确：" + word.zh);
            feedback.setTextColor(Ui.RED);
            selected.setBackground(Ui.round(Ui.RED_SOFT, Ui.dp(host, 14)));
            highlightCorrect(word.zh);
            for (int i = 0; i < options.getChildCount(); i++) {
                options.getChildAt(i).setClickable(false);
            }
            options.postDelayed(() -> showWrongAnswer(word), 180);
        }
        try {
            levels.put(word.en, level);
        } catch (Exception ignored) {
        }
        save();
        updateStats();
        if (correct) {
            for (int i = 0; i < options.getChildCount(); i++) {
                options.getChildAt(i).setClickable(false);
            }
            options.postDelayed(this::nextWord, 800);
        }
    }

    private void highlightCorrect(String correctMeaning) {
        for (int i = 0; i < options.getChildCount(); i++) {
            View child = options.getChildAt(i);
            if (child instanceof TextView
                    && correctMeaning.contentEquals(((TextView) child).getText())) {
                child.setBackground(Ui.round(Ui.GREEN_SOFT, Ui.dp(host, 14)));
                ((TextView) child).setTextColor(Ui.GREEN);
                return;
            }
        }
    }

    private void showWrongAnswer(Word word) {
        if (!isShown()) {
            nextWord();
            return;
        }
        Dialog dialog = new Dialog(host);
        FrameLayout outer = new FrameLayout(host);
        outer.setPadding(Ui.dp(host, 18), Ui.dp(host, 12), Ui.dp(host, 18), Ui.dp(host, 12));

        LinearLayout card = new LinearLayout(host);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, Ui.dp(host, 24)));
        card.setElevation(Ui.dp(host, 8));

        ScrollView scroll = new ScrollView(host);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        card.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout content = new LinearLayout(host);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Ui.dp(host, 20), Ui.dp(host, 18), Ui.dp(host, 20), Ui.dp(host, 20));
        scroll.addView(content);

        LinearLayout header = new LinearLayout(host);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(header);
        TextView badge = Ui.pill(host, "答错了", Ui.RED, Ui.RED_SOFT, 9.5f);
        header.addView(badge);
        TextView speak = Ui.text(host, "🔊 发音", 11.5f, Ui.PRIMARY, true);
        speak.setGravity(Gravity.CENTER);
        speak.setPadding(Ui.dp(host, 10), Ui.dp(host, 5), Ui.dp(host, 10), Ui.dp(host, 5));
        speak.setBackground(Ui.ripple(Ui.PRIMARY_SOFT, 99, 0x20356DF3));
        speak.setClickable(true);
        speak.setOnClickListener(v -> Pronunciation.speak(host, word.en));
        LinearLayout.LayoutParams speakLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(host, 32));
        speakLp.leftMargin = Ui.dp(host, 8);
        header.addView(speak, speakLp);

        TextView wordView = Ui.text(host, word.en, 30, Ui.TEXT, true);
        wordView.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        wordView.setPadding(0, Ui.dp(host, 14), 0, 0);
        content.addView(wordView);
        if (word.pos != null && !word.pos.isEmpty()) {
            TextView pos = Ui.text(host, word.pos, 11, Ui.MUTED, false);
            LinearLayout.LayoutParams posLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            posLp.topMargin = Ui.dp(host, 2);
            content.addView(pos, posLp);
        }

        LinearLayout answerBox = new LinearLayout(host);
        answerBox.setOrientation(LinearLayout.VERTICAL);
        answerBox.setBackground(Ui.round(Ui.GREEN_SOFT, Ui.dp(host, 16)));
        answerBox.setPadding(Ui.dp(host, 14), Ui.dp(host, 11), Ui.dp(host, 14), Ui.dp(host, 11));
        LinearLayout.LayoutParams ablp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ablp.topMargin = Ui.dp(host, 14);
        content.addView(answerBox, ablp);
        TextView answerLabel = Ui.text(host, "正确释义", 9.5f, Ui.GREEN, true);
        answerLabel.setLetterSpacing(0.08f);
        answerBox.addView(answerLabel);
        TextView answer = Ui.text(host, word.zh, 16, Ui.TEXT, false);
        answer.setTextIsSelectable(true);
        answer.setLineSpacing(Ui.dp(host, 3), 1f);
        LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        al.topMargin = Ui.dp(host, 4);
        answerBox.addView(answer, al);

        TextView note = Ui.text(host, "已自动加入错题，之后可以在“错题复习”里再练。", 9.8f, Ui.MUTED, false);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = Ui.dp(host, 8);
        content.addView(note, nlp);

        TextView dictTitle = Ui.text(host, "查看完整词典释义", 10.2f, Ui.MUTED, true);
        dictTitle.setPadding(0, Ui.dp(host, 14), 0, Ui.dp(host, 6));
        content.addView(dictTitle);

        LinearLayout dicts = new LinearLayout(host);
        dicts.setOrientation(LinearLayout.HORIZONTAL);
        content.addView(dicts, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 42)));
        TextView collins = dictButton("柯林斯");
        TextView longman = dictButton("朗文");
        dicts.addView(collins, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        llp.leftMargin = Ui.dp(host, 8);
        dicts.addView(longman, llp);

        TextView defHeader = Ui.text(host, "词典释义", 9.5f, Ui.PRIMARY, true);
        defHeader.setVisibility(View.GONE);
        defHeader.setPadding(0, Ui.dp(host, 10), 0, 0);
        content.addView(defHeader);
        TextView definition = Ui.text(host, "", 12, Ui.TEXT_SOFT, false);
        definition.setTextIsSelectable(true);
        definition.setLineSpacing(Ui.dp(host, 3), 1f);
        definition.setBackground(Ui.round(0xFFF6F8FC, Ui.dp(host, 14)));
        definition.setPadding(Ui.dp(host, 13), Ui.dp(host, 11), Ui.dp(host, 13), Ui.dp(host, 11));
        ScrollView defScroll = new ScrollView(host);
        defScroll.addView(definition);
        defScroll.setVisibility(View.GONE);
        LinearLayout.LayoutParams defLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 170));
        defLp.topMargin = Ui.dp(host, 8);
        content.addView(defScroll, defLp);

        TextView expand = Ui.text(host, "展开完整释义", 10.5f, Ui.PRIMARY, true);
        expand.setGravity(Gravity.CENTER);
        expand.setPadding(0, Ui.dp(host, 6), 0, Ui.dp(host, 2));
        expand.setVisibility(View.GONE);
        expand.setClickable(true);
        final boolean[] expanded = {false};
        expand.setOnClickListener(v -> {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) defScroll.getLayoutParams();
            expanded[0] = !expanded[0];
            lp.height = Ui.dp(host, expanded[0] ? 360 : 170);
            defScroll.setLayoutParams(lp);
            expand.setText(expanded[0] ? "收起释义" : "展开完整释义");
        });
        content.addView(expand);

        TextView voice = Ui.text(host, "发音不标准？打开系统语音设置", 9.4f, Ui.FAINT, false);
        voice.setPadding(0, Ui.dp(host, 12), 0, Ui.dp(host, 4));
        voice.setClickable(true);
        voice.setOnClickListener(v -> Pronunciation.openSettings(host));
        content.addView(voice);

        TextView next = Ui.text(host, "记住了，下一题", 14.5f, 0xFFFFFFFF, true);
        next.setGravity(Gravity.CENTER);
        next.setBackground(Ui.ripple(Ui.PRIMARY, Ui.dp(host, 15), 0x40FFFFFF));
        next.setClickable(true);
        next.setOnClickListener(v -> {
            dialog.dismiss();
            nextWord();
        });
        LinearLayout.LayoutParams nextLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 50));
        nextLp.topMargin = Ui.dp(host, 10);
        content.addView(next, nextLp);

        outer.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(outer);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.45f);
        }
        dialog.setCancelable(false);
        dialog.show();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        collins.setOnClickListener(v -> {
            defHeader.setText("柯林斯释义");
            defHeader.setVisibility(View.VISIBLE);
            expand.setVisibility(View.VISIBLE);
            loadWrongDefinition(word, "collins", definition, defScroll);
        });
        longman.setOnClickListener(v -> {
            defHeader.setText("朗文释义");
            defHeader.setVisibility(View.VISIBLE);
            expand.setVisibility(View.VISIBLE);
            loadWrongDefinition(word, "ldoce", definition, defScroll);
        });
    }

    private TextView dictButton(String text) {
        TextView button = Ui.text(host, text, 11.5f, Ui.PRIMARY, true);
        button.setGravity(Gravity.CENTER);
        button.setBackground(Ui.ripple(Ui.PRIMARY_SOFT, Ui.dp(host, 11), 0x20356DF3));
        button.setClickable(true);
        return button;
    }

    private void loadWrongDefinition(Word word, String source, TextView target, View container) {
        target.setVisibility(View.VISIBLE);
        container.setVisibility(View.VISIBLE);
        target.setText(source.equals("collins") ? "正在加载柯林斯释义…" : "正在准备朗文离线词典，首次可能较慢…");
        new Thread(() -> {
            String text;
            try {
                if (source.equals("collins")) {
                    CollinsDatabase.Entry e = CollinsDatabase.lookup(host, word.en);
                    text = e == null ? "柯林斯词典中没有找到这个词。" : LdoceDatabase.plainText(e.html);
                } else {
                    LdoceDatabase.Entry e = LdoceDatabase.lookup(host, word.en);
                    text = e == null ? "朗文词典中没有找到这个词。"
                            : LdoceDatabase.plainTextLongman(e.html);
                }
            } catch (Exception e) {
                text = "词典读取失败：" + (e.getMessage() == null ? "未知错误" : e.getMessage());
            }
            final String result = text;
            host.runOnUiThread(() -> target.setText(result));
        }, "wrong-definition").start();
    }
    private void showWrongBook() {
        List<Word> list = new ArrayList<>();
        for (Word w : words) if (wrong.contains(w.en)) list.add(w);
        if (list.isEmpty()) {
            Ui.toast(host, "当前词库还没有错题");
            return;
        }
        list.sort((a, b) -> a.en.compareToIgnoreCase(b.en));

        Dialog dialog = new Dialog(host);
        FrameLayout outer = new FrameLayout(host);
        outer.setPadding(Ui.dp(host, 18), Ui.dp(host, 14), Ui.dp(host, 18), Ui.dp(host, 14));
        LinearLayout card = new LinearLayout(host);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(Ui.SURFACE, Ui.dp(host, 22)));
        card.setElevation(Ui.dp(host, 8));
        card.setPadding(Ui.dp(host, 18), Ui.dp(host, 16), Ui.dp(host, 18), Ui.dp(host, 16));
        outer.addView(card, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        dialog.setContentView(outer);

        LinearLayout header = new LinearLayout(host);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(header);
        TextView title = Ui.text(host, "错题本 · " + list.size() + " 词", 18, Ui.TEXT, true);
        header.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView close = Ui.text(host, "关闭", 10.5f, Ui.MUTED, true);
        close.setPadding(Ui.dp(host, 8), Ui.dp(host, 6), 0, Ui.dp(host, 6));
        close.setClickable(true);
        close.setOnClickListener(v -> dialog.dismiss());
        header.addView(close);

        TextView hint = Ui.text(host, "点击词条查看释义，或点右侧“复习”单独练这个词。",
                9.2f, Ui.MUTED, false);
        hint.setPadding(0, Ui.dp(host, 4), 0, Ui.dp(host, 8));
        card.addView(hint);

        ScrollView scroll = new ScrollView(host);
        LinearLayout rows = new LinearLayout(host);
        rows.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(rows);
        card.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 390)));

        for (Word w : list) {
            LinearLayout row = new LinearLayout(host);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(host, 10), Ui.dp(host, 9), Ui.dp(host, 8), Ui.dp(host, 9));
            row.setBackground(Ui.ripple(0xFFF7F9FD, Ui.dp(host, 12), 0x18356DF3));
            row.setClickable(true);
            row.setOnClickListener(v -> showWordDetail(w));
            LinearLayout col = new LinearLayout(host);
            col.setOrientation(LinearLayout.VERTICAL);
            row.addView(col, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            col.addView(Ui.text(host, w.en + "  " + w.pos, 13, Ui.TEXT, true));
            TextView zh = Ui.text(host, w.zh, 9.8f, Ui.MUTED, false);
            zh.setMaxLines(2);
            zh.setEllipsize(android.text.TextUtils.TruncateAt.END);
            col.addView(zh);
            TextView lv = Ui.text(host, "Lv." + levelOf(w.en), 9.2f, Ui.FAINT, true);
            lv.setPadding(0, 0, Ui.dp(host, 8), 0);
            row.addView(lv);
            TextView practice = Ui.text(host, "复习", 10.2f, Ui.PRIMARY, true);
            practice.setPadding(Ui.dp(host, 8), Ui.dp(host, 5), Ui.dp(host, 8), Ui.dp(host, 5));
            practice.setBackground(Ui.round(Ui.PRIMARY_SOFT, 99));
            practice.setClickable(true);
            practice.setOnClickListener(v -> {
                dialog.dismiss();
                startReview(w);
            });
            row.addView(practice);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(host, 5);
            rows.addView(row, lp);
        }

        TextView all = Ui.text(host, "开始复习全部错题", 13.5f, 0xFFFFFFFF, true);
        all.setGravity(Gravity.CENTER);
        all.setBackground(Ui.ripple(Ui.PRIMARY, Ui.dp(host, 13), 0x40FFFFFF));
        all.setClickable(true);
        all.setOnClickListener(v -> {
            dialog.dismiss();
            startReview(null);
        });
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 46));
        alp.topMargin = Ui.dp(host, 12);
        card.addView(all, alp);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.42f);
        }
        dialog.show();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private void startReview(Word preferred) {
        if (wrong.isEmpty()) {
            Ui.toast(host, "错题本已经空了");
            return;
        }
        reviewMode = true;
        preferredWord = preferred;
        current = null;
        reviewButton.setText("退出错题");
        reviewButton.setTextColor(Ui.PRIMARY);
        nextWord();
    }

    private int levelOf(String en) {
        return Math.max(0, Math.min(7, levels.optInt(en, 0)));
    }

    private void save() {
        JSONArray arr = new JSONArray();
        for (String s : wrong) arr.put(s);
        host.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt("bank", bank)
                .putString("levels_" + bank, levels.toString())
                .putString("wrong_" + bank, arr.toString())
                .putInt("correct_" + today, todayCorrect)
                .putInt("wrong_" + today, todayWrong)
                .apply();
    }

    private void updateStats() {
        progressText.animate().scaleX(1.04f).scaleY(1.04f).setDuration(90)
                .withEndAction(() -> progressText.animate().scaleX(1f).scaleY(1f)
                        .setDuration(120).start()).start();
        int mastered = 0;
        for (Word w : words) if (levelOf(w.en) >= 7) mastered++;
        progressText.setText("已掌握 " + mastered + " / " + words.size());
        todayText.setText("今日 " + todayCorrect + " 对 · " + todayWrong + " 错");
        if (wrongBookButton != null) {
            wrongBookButton.setText(wrong.isEmpty() ? "错题本" : "错题本 " + wrong.size());
        }
    }

    private void toggleReview() {
        if (!reviewMode) {
            if (wrong.isEmpty()) {
                Ui.toast(host, "当前词库还没有错题");
                return;
            }
            reviewMode = true;
            reviewButton.setText("退出错题");
            reviewButton.setTextColor(Ui.PRIMARY);
        } else {
            reviewMode = false;
            preferredWord = null;
            reviewButton.setText("错题复习");
            reviewButton.setTextColor(Ui.MUTED);
        }
        current = null;
        nextWord();
    }

    private void showBankPicker() {
        String[] labels = BANK_NAMES;
        new AlertDialog.Builder(host)
                .setTitle("选择词库")
                .setSingleChoiceItems(labels, bank, (d, which) -> {
                    bank = which;
                    d.dismiss();
                    loadBank();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void showWordSearch() {
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(Ui.dp(host, 18), Ui.dp(host, 4), Ui.dp(host, 18), Ui.dp(host, 4));

        EditText input = new EditText(host);
        input.setSingleLine(true);
        input.setHint("输入英文或中文释义");
        input.setTextSize(14);
        input.setBackground(Ui.round(Ui.SURFACE, Ui.dp(host, 12)));
        input.setPadding(Ui.dp(host, 13), Ui.dp(host, 8), Ui.dp(host, 13), Ui.dp(host, 8));
        box.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 46)));

        TextView countView = Ui.text(host, "输入关键词搜索当前词库", 9.8f, Ui.MUTED, false);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(host, 8);
        box.addView(countView, clp);

        ScrollView scroll = new ScrollView(host);
        LinearLayout results = new LinearLayout(host);
        results.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(results);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 280));
        slp.topMargin = Ui.dp(host, 6);
        box.addView(scroll, slp);

        final String[] currentQuery = {""};
        LinearLayout dictRow = new LinearLayout(host);
        dictRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams drlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 42));
        drlp.topMargin = Ui.dp(host, 8);
        box.addView(dictRow, drlp);

        TextView collins = Ui.text(host, "柯林斯（离线）", 11, Ui.PRIMARY, true);
        collins.setGravity(Gravity.CENTER);
        collins.setBackground(Ui.ripple(Ui.PRIMARY_SOFT, Ui.dp(host, 12), 0x20356DF3));
        collins.setClickable(true);
        dictRow.addView(collins, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f));

        TextView longman = Ui.text(host, "朗文（离线）", 11, Ui.PRIMARY, true);
        longman.setGravity(Gravity.CENTER);
        longman.setBackground(Ui.ripple(Ui.PRIMARY_SOFT, Ui.dp(host, 12), 0x20356DF3));
        longman.setClickable(true);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        llp.leftMargin = Ui.dp(host, 8);
        dictRow.addView(longman, llp);

        collins.setOnClickListener(v -> {
            String q = currentQuery[0];
            if (q.isEmpty()) {
                Ui.toast(host, "先输入要查的单词");
                return;
            }
            openCollins(q);
        });
        longman.setOnClickListener(v -> {
            String q = currentQuery[0];
            if (q.isEmpty()) {
                Ui.toast(host, "先输入要查的单词");
                return;
            }
            LongmanDictionaryActivity.open(host, q);
        });

        AlertDialog dialog = new AlertDialog.Builder(host)
                .setTitle("单词搜索")
                .setView(box)
                .setNegativeButton("关闭", null)
                .create();

        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentQuery[0] = s == null ? "" : s.toString().trim();
                renderSearch(currentQuery[0], results, countView);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        dialog.show();
        input.requestFocus();
    }

    private void renderSearch(String query, LinearLayout results, TextView count) {
        results.removeAllViews();
        if (query.isEmpty()) {
            count.setText("输入关键词搜索当前词库");
            return;
        }
        String q = query.toLowerCase(Locale.ROOT);
        int found = 0;
        for (Word w : words) {
            if (!w.en.toLowerCase(Locale.ROOT).contains(q) && !w.zh.contains(query)) continue;
            found++;
            if (found > 30) break;
            TextView row = Ui.text(host,
                    w.en + (w.pos.isEmpty() ? "" : "  " + w.pos) + "\n" + w.zh,
                    12.5f, Ui.TEXT, false);
            row.setBackground(Ui.ripple(Ui.SURFACE, Ui.dp(host, 12), 0x18356DF3));
            row.setPadding(Ui.dp(host, 12), Ui.dp(host, 9), Ui.dp(host, 12), Ui.dp(host, 9));
            row.setClickable(true);
            row.setOnClickListener(v -> showWordDetail(w));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(host, 6);
            results.addView(row, lp);
        }
        if (found == 0) {
            TextView empty = Ui.text(host, "本地词库没有找到，可点下方柯林斯词典在线查询", 10.5f, Ui.MUTED, false);
            empty.setPadding(Ui.dp(host, 8), Ui.dp(host, 14), Ui.dp(host, 8), Ui.dp(host, 14));
            results.addView(empty);
            count.setText("本地 0 条结果");
        } else {
            count.setText("本地 " + found + " 条结果" + (found > 30 ? "（只显示前 30 条）" : ""));
        }
    }

    private void showWordDetail(Word word) {
        new AlertDialog.Builder(host)
                .setTitle(word.en)
                .setMessage((word.pos.isEmpty() ? "" : word.pos + "\n") + word.zh
                        + "\n\n本地词库释义；可继续查柯林斯或朗文词典。")
                .setNegativeButton("柯林斯", (d, w) -> openCollins(word.en))
                .setNeutralButton("朗文", (d, w) -> LongmanDictionaryActivity.open(host, word.en))
                .setPositiveButton("关闭", null)
                .show();
    }

    private void openCollins(String query) {
        CollinsDictionaryActivity.open(host, query);
    }

    private void addFallbackWords() {
        String[][] data = {
                {"abandon", "vt.", "丢弃；放弃"},
                {"ability", "n.", "能力；才能"},
                {"absorb", "vt.", "吸收；理解"},
                {"academic", "adj.", "学术的"},
                {"achieve", "vt.", "实现；达到"},
                {"adapt", "v.", "适应；改编"},
                {"benefit", "n./v.", "好处；受益"},
                {"capable", "adj.", "有能力的"}
        };
        for (String[] row : data) {
            Word w = new Word();
            w.en = row[0];
            w.pos = row[1];
            w.zh = row[2];
            words.add(w);
        }
    }

    public void refresh() {
        updateStats();
    }
}
