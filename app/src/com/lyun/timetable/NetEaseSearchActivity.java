package com.lyun.timetable;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Search NetEase songs, multi-select, then use them as the focus playlist. */
public class NetEaseSearchActivity extends Activity {

    private final List<NetEaseMusicRepository.Track> picked = new ArrayList<>();
    private EditText input;
    private LinearLayout results;
    private TextView playButton;
    private ProgressBar progress;
    private String lastQuery = "";

    public static void startForResult(Activity activity, int requestCode) {
        activity.startActivityForResult(
                new Intent(activity, NetEaseSearchActivity.class), requestCode);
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
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 6);
        bar.addView(titleCol, tlp);
        titleCol.addView(Ui.text(this, "搜索歌曲", 19, Ui.TEXT, true));
        titleCol.addView(Ui.text(this, "搜索后可以多选，专注时按顺序播放", 9.8f, Ui.MUTED, false));

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setOrientation(LinearLayout.HORIZONTAL);
        searchRow.setGravity(Gravity.CENTER_VERTICAL);
        searchRow.setPadding(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 16), Ui.dp(this, 8));
        root.addView(searchRow);

        input = new EditText(this);
        input.setSingleLine(true);
        input.setHint("歌名 / 歌手，如：晴天 周杰伦");
        input.setTextSize(14);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 13)));
        input.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        searchRow.addView(input, new LinearLayout.LayoutParams(0, Ui.dp(this, 46), 1f));
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                search();
                return true;
            }
            return false;
        });

        TextView search = Ui.text(this, "搜索", 13, 0xFFFFFFFF, true);
        search.setGravity(Gravity.CENTER);
        search.setBackground(Ui.ripple(Ui.PRIMARY, Ui.dp(this, 13), 0x40FFFFFF));
        search.setOnClickListener(v -> search());
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                Ui.dp(this, 70), Ui.dp(this, 46));
        slp.leftMargin = Ui.dp(this, 8);
        searchRow.addView(search, slp);

        FrameLayout body = new FrameLayout(this);
        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        ScrollView scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setPadding(Ui.dp(this, 16), Ui.dp(this, 2), Ui.dp(this, 16), Ui.dp(this, 10));
        body.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        results = new LinearLayout(this);
        results.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(results);

        progress = new ProgressBar(this);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                Ui.dp(this, 40), Ui.dp(this, 40));
        plp.gravity = Gravity.CENTER;
        body.addView(progress, plp);
        progress.setVisibility(View.GONE);

        playButton = Ui.text(this, "播放选中歌曲（0）", 14, Ui.MUTED, true);
        playButton.setGravity(Gravity.CENTER);
        playButton.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 15)));
        playButton.setClickable(true);
        playButton.setOnClickListener(v -> usePicked());
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 50));
        blp.setMargins(Ui.dp(this, 16), 0, Ui.dp(this, 16), Ui.dp(this, 16));
        root.addView(playButton, blp);

        setContentView(root);
        input.requestFocus();
    }

    private void search() {
        String query = input.getText().toString().trim();
        if (query.isEmpty()) {
            Ui.toast(this, "请输入歌名或歌手");
            return;
        }
        Ui.hideKeyboard(this);
        progress.setVisibility(View.VISIBLE);
        results.removeAllViews();
        picked.clear();
        updatePlayButton();
        lastQuery = query;
        new Thread(() -> {
            try {
                List<NetEaseMusicRepository.Track> list =
                        NetEaseMusicRepository.searchTracks(this, query);
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    showResults(list);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    Ui.toast(this, e.getMessage() == null ? "搜索失败" : e.getMessage());
                });
            }
        }).start();
    }

    private void showResults(List<NetEaseMusicRepository.Track> list) {
        results.removeAllViews();
        if (list.isEmpty()) {
            TextView empty = Ui.text(this, "没有搜索到歌曲", 13, Ui.MUTED, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, Ui.dp(this, 40), 0, 0);
            results.addView(empty);
            return;
        }
        for (NetEaseMusicRepository.Track track : list) {
            results.addView(resultRow(track));
        }
    }

    private View resultRow(NetEaseMusicRepository.Track track) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 12), Ui.dp(this, 11), Ui.dp(this, 10), Ui.dp(this, 11));
        row.setBackground(Ui.ripple(Ui.SURFACE, Ui.dp(this, 14), 0x12356DF3));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 6);
        row.setLayoutParams(lp);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        row.addView(col, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView name = Ui.text(this, track.name, 13.5f, Ui.TEXT, true);
        name.setMaxLines(1);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(name);
        TextView artist = Ui.text(this, track.artist, 10.2f, Ui.MUTED, false);
        artist.setMaxLines(1);
        artist.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(artist);

        TextView marker = Ui.text(this, "＋", 20, Ui.PRIMARY, false);
        marker.setGravity(Gravity.CENTER);
        row.addView(marker, new LinearLayout.LayoutParams(
                Ui.dp(this, 34), Ui.dp(this, 34)));
        final boolean[] selected = {false};
        row.setClickable(true);
        row.setOnClickListener(v -> {
            selected[0] = !selected[0];
            if (selected[0]) picked.add(track);
            else picked.remove(track);
            marker.setText(selected[0] ? "✓" : "＋");
            marker.setTextColor(selected[0] ? Ui.GREEN : Ui.PRIMARY);
            row.setBackground(selected[0]
                    ? Ui.round(Ui.PRIMARY_SOFT, Ui.dp(this, 14))
                    : Ui.ripple(Ui.SURFACE, Ui.dp(this, 14), 0x12356DF3));
            updatePlayButton();
        });
        return row;
    }

    private void updatePlayButton() {
        if (picked.isEmpty()) {
            playButton.setText("播放选中歌曲（0）");
            playButton.setTextColor(Ui.MUTED);
            playButton.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 15)));
        } else {
            playButton.setText("播放选中歌曲（" + picked.size() + "）");
            playButton.setTextColor(0xFFFFFFFF);
            playButton.setBackground(Ui.round(Ui.PRIMARY, Ui.dp(this, 15)));
        }
    }

    private void usePicked() {
        if (picked.isEmpty()) {
            Ui.toast(this, "先选择至少一首歌");
            return;
        }
        String name = lastQuery.isEmpty() ? "搜索歌曲" : "搜索：" + lastQuery;
        NetEaseMusicRepository.saveSelection(this, "search_" + System.currentTimeMillis(),
                name, picked);
        Ui.toast(this, "已选择 " + picked.size() + " 首歌曲");
        setResult(RESULT_OK);
        finish();
    }
}
