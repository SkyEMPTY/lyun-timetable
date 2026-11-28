package com.lyun.timetable;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Offline Collins COBUILD (CN) dictionary backed by the supplied MDX conversion. */
public class CollinsDictionaryActivity extends Activity {

    private EditText input;
    private ListView resultsView;
    private WebView detailView;
    private ProgressBar progress;
    private TextView status;
    private final List<String> results = new ArrayList<>();
    private ArrayAdapter<String> adapter;
    private String currentWord = "";
    private String currentBody;
    private int fontSizeSp = 17;

    public static void open(Activity activity, String query) {
        Intent i = new Intent(activity, CollinsDictionaryActivity.class);
        i.putExtra("query", query == null ? "" : query);
        activity.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.setStatusBar(this, Ui.BG, true);
        Ui.setNavigationBar(this, Ui.SURFACE, true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        root.addView(bar);
        View back = new IconView(this, IconView.Kind.BACK, Ui.TEXT);
        back.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
        back.setBackground(Ui.ripple(0x00000000, 99, 0x14000000));
        back.setClickable(true);
        back.setOnClickListener(v -> handleBack());
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        LinearLayout tc = new LinearLayout(this);
        tc.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 6);
        bar.addView(tc, tlp);
        tc.addView(Ui.text(this, "柯林斯词典", 18, Ui.TEXT, true));
        tc.addView(Ui.text(this, "COBUILD (CN) · 离线词库", 9.8f, Ui.MUTED, false));
        TextView fontMinus = Ui.text(this, "A-", 11, Ui.MUTED, true);
        fontMinus.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        fontMinus.setClickable(true);
        fontMinus.setOnClickListener(v -> adjustFontSize(-1));
        bar.addView(fontMinus);
        TextView fontPlus = Ui.text(this, "A+", 12, Ui.PRIMARY, true);
        fontPlus.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        fontPlus.setClickable(true);
        fontPlus.setOnClickListener(v -> adjustFontSize(1));
        bar.addView(fontPlus);
        TextView speak = Ui.text(this, "🔊", 18, Ui.PRIMARY, true);
        speak.setGravity(Gravity.CENTER);
        speak.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4));
        speak.setClickable(true);
        speak.setOnClickListener(v -> {
            String word = currentWord == null || currentWord.isEmpty()
                    ? input.getText().toString().trim() : currentWord;
            Pronunciation.speak(this, word);
        });
        bar.addView(speak);

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), Ui.dp(this, 16), Ui.dp(this, 8));
        root.addView(searchRow);
        input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("输入英文单词，例如 abandon");
        input.setTextSize(14);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 13)));
        input.setPadding(Ui.dp(this, 13), Ui.dp(this, 7), Ui.dp(this, 13), Ui.dp(this, 7));
        searchRow.addView(input, new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                runSearch(input.getText().toString());
                return true;
            }
            return false;
        });
        TextView search = Ui.text(this, "查词", 12.5f, 0xFFFFFFFF, true);
        search.setGravity(Gravity.CENTER);
        search.setBackground(Ui.ripple(Ui.PRIMARY, Ui.dp(this, 13), 0x40FFFFFF));
        search.setOnClickListener(v -> runSearch(input.getText().toString()));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                Ui.dp(this, 66), Ui.dp(this, 46));
        slp.leftMargin = Ui.dp(this, 8);
        searchRow.addView(search, slp);

        status = Ui.text(this, "输入英文单词开始查词", 10, Ui.MUTED, false);
        status.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), Ui.dp(this, 4));
        root.addView(status);

        FrameLayout body = new FrameLayout(this);
        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        resultsView = new ListView(this);
        resultsView.setDivider(null);
        resultsView.setDividerHeight(0);
        resultsView.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), Ui.dp(this, 12));
        resultsView.setClipToPadding(false);
        resultsView.setBackgroundColor(Ui.BG);
        adapter = new ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, results) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                TextView row = (TextView) super.getView(position, convertView, parent);
                row.setTextColor(Ui.TEXT);
                row.setTextSize(15);
                row.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                row.setPadding(Ui.dp(CollinsDictionaryActivity.this, 14),
                        Ui.dp(CollinsDictionaryActivity.this, 12),
                        Ui.dp(CollinsDictionaryActivity.this, 14),
                        Ui.dp(CollinsDictionaryActivity.this, 12));
                row.setBackground(Ui.ripple(Ui.SURFACE,
                        Ui.dp(CollinsDictionaryActivity.this, 12), 0x18356DF3));
                return row;
            }
        };
        resultsView.setAdapter(adapter);
        resultsView.setOnItemClickListener((parent, view, position, id) ->
                showEntry(results.get(position)));
        body.addView(resultsView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        detailView = new WebView(this);
        WebSettings ws = detailView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setBlockNetworkLoads(true);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        detailView.setBackgroundColor(Color.WHITE);
        detailView.setVisibility(View.GONE);
        body.addView(detailView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        progress = new ProgressBar(this);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                Ui.dp(this, 42), Ui.dp(this, 42));
        plp.gravity = Gravity.CENTER;
        body.addView(progress, plp);
        progress.setVisibility(View.GONE);

        setContentView(root);
        String query = getIntent() == null ? "" : getIntent().getStringExtra("query");
        if (query != null && !query.trim().isEmpty()) {
            input.setText(query);
            input.setSelection(input.length());
            currentWord = query.trim();
            runSearch(query);
        }
        Pronunciation.init(this);
    }

    private void runSearch(String query) {
        final String q = query == null ? "" : query.trim();
        if (q.isEmpty()) {
            Ui.toast(this, "请输入英文单词");
            return;
        }
        detailView.setVisibility(View.GONE);
        resultsView.setVisibility(View.VISIBLE);
        progress.setVisibility(View.VISIBLE);
        status.setText("正在查询…");
        new Thread(() -> {
            try {
                List<String> found = CollinsDatabase.search(this, q, 50);
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    results.clear();
                    results.addAll(found);
                    adapter.notifyDataSetChanged();
                    status.setText(found.isEmpty()
                            ? "没有找到 \"" + q + "\"，换个拼写试试"
                            : "找到 " + found.size() + " 条，点击查看柯林斯释义");
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    status.setText("词典准备失败：" + (e.getMessage() == null ? "未知错误" : e.getMessage()));
                });
            }
        }, "collins-search").start();
    }

    private void showEntry(String headword) {
        progress.setVisibility(View.VISIBLE);
        status.setText("正在读取「" + headword + "」…");
        new Thread(() -> {
            try {
                CollinsDatabase.Entry entry = CollinsDatabase.lookup(this, headword);
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    if (entry == null) {
                        status.setText("没有找到词条");
                        return;
                    }
                    currentWord = entry.headword;
                    currentBody = entry.html;
                    renderEntry();
                    detailView.setVisibility(View.VISIBLE);
                    resultsView.setVisibility(View.GONE);
                    status.setText("柯林斯 COBUILD · " + entry.headword);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    status.setText("释义读取失败");
                });
            }
        }, "collins-entry").start();
    }

    private void adjustFontSize(int delta) {
        fontSizeSp = Math.max(14, Math.min(23, fontSizeSp + delta));
        renderEntry();
    }

    private void renderEntry() {
        if (currentBody == null || detailView == null) return;
        String html = DictionaryRender.wrap(currentBody, fontSizeSp);
        detailView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
    }

    private void handleBack() {
        if (detailView != null && detailView.getVisibility() == View.VISIBLE) {
            detailView.setVisibility(View.GONE);
            resultsView.setVisibility(View.VISIBLE);
            status.setText("找到 " + results.size() + " 条，点击查看柯林斯释义");
        } else {
            finish();
        }
    }

    @Override
    public void onBackPressed() {
        handleBack();
    }

    @Override
    protected void onDestroy() {
        if (detailView != null) {
            detailView.stopLoading();
            detailView.destroy();
            detailView = null;
        }
        super.onDestroy();
    }
}
