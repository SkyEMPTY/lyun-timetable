package com.lyun.timetable;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Pick the first song of a playlist instead of always starting at track 1. */
public class NetEaseTrackPickerActivity extends Activity {

    private static final String EXTRA_ID = "playlist_id";
    private static final String EXTRA_NAME = "playlist_name";

    private final List<NetEaseMusicRepository.Track> all = new ArrayList<>();
    private final List<NetEaseMusicRepository.Track> shown = new ArrayList<>();
    private TrackAdapter adapter;
    private TextView countText;

    public static void startForResult(Activity activity, int requestCode, String id, String name) {
        Intent i = new Intent(activity, NetEaseTrackPickerActivity.class);
        i.putExtra(EXTRA_ID, id);
        i.putExtra(EXTRA_NAME, name);
        activity.startActivityForResult(i, requestCode);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String playlistId = getIntent().getStringExtra(EXTRA_ID);
        String playlistName = getIntent().getStringExtra(EXTRA_NAME);
        all.addAll(NetEaseMusicRepository.cachedTracks(this, playlistId));
        if (all.isEmpty()) {
            Ui.toast(this, "没有缓存的歌曲，请返回重新读取歌单");
            finish();
            return;
        }
        shown.addAll(all);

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
        titleCol.addView(Ui.text(this, "选择歌曲", 19, Ui.TEXT, true));
        titleCol.addView(Ui.text(this, playlistName == null ? "选择从哪一首开始"
                : playlistName + " · 选择从哪一首开始", 9.8f, Ui.MUTED, false));

        LinearLayout searchRow = new LinearLayout(this);
        searchRow.setPadding(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 16), Ui.dp(this, 8));
        root.addView(searchRow);
        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setHint("在这个歌单里搜索歌名 / 歌手");
        search.setTextSize(13.5f);
        search.setBackground(Ui.round(Ui.SURFACE, Ui.dp(this, 13)));
        search.setPadding(Ui.dp(this, 13), Ui.dp(this, 7), Ui.dp(this, 13), Ui.dp(this, 7));
        searchRow.addView(search, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 44)));
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filter(s == null ? "" : s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        countText = Ui.text(this, all.size() + " 首 · 点一首作为第一首", 10.2f, Ui.MUTED, false);
        countText.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), Ui.dp(this, 4));
        root.addView(countText);

        ListView listView = new ListView(this);
        listView.setDivider(null);
        listView.setDividerHeight(0);
        listView.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 12), Ui.dp(this, 12));
        listView.setClipToPadding(false);
        listView.setBackgroundColor(Ui.BG);
        adapter = new TrackAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, position, id) -> choose(shown.get(position)));
        root.addView(listView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    private void filter(String query) {
        String q = query.trim().toLowerCase();
        shown.clear();
        if (q.isEmpty()) shown.addAll(all);
        else {
            for (NetEaseMusicRepository.Track t : all) {
                if (t.name.toLowerCase().contains(q) || t.artist.toLowerCase().contains(q)) {
                    shown.add(t);
                }
            }
        }
        countText.setText(shown.size() + " 首 · 点一首作为第一首");
        adapter.notifyDataSetChanged();
    }

    private void choose(NetEaseMusicRepository.Track track) {
        int index = all.indexOf(track);
        if (index < 0) index = 0;
        String name = getIntent().getStringExtra(EXTRA_NAME);
        if (name == null || name.isEmpty()) name = "歌单";
        NetEaseMusicRepository.saveSelection(this,
                getIntent().getStringExtra(EXTRA_ID), name, all, index);
        setResult(RESULT_OK);
        finish();
    }

    private class TrackAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return shown.size();
        }

        @Override
        public Object getItem(int position) {
            return shown.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            NetEaseMusicRepository.Track track = shown.get(position);
            LinearLayout row = new LinearLayout(NetEaseTrackPickerActivity.this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(NetEaseTrackPickerActivity.this, 12),
                    Ui.dp(NetEaseTrackPickerActivity.this, 10),
                    Ui.dp(NetEaseTrackPickerActivity.this, 10),
                    Ui.dp(NetEaseTrackPickerActivity.this, 10));
            row.setBackground(Ui.ripple(Ui.SURFACE,
                    Ui.dp(NetEaseTrackPickerActivity.this, 13), 0x12356DF3));

            TextView number = Ui.text(NetEaseTrackPickerActivity.this,
                    String.valueOf(all.indexOf(track) + 1), 10.5f, Ui.FAINT, true);
            number.setGravity(Gravity.CENTER);
            row.addView(number, new LinearLayout.LayoutParams(
                    Ui.dp(NetEaseTrackPickerActivity.this, 30), Ui.dp(NetEaseTrackPickerActivity.this, 34)));
            LinearLayout col = new LinearLayout(NetEaseTrackPickerActivity.this);
            col.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            clp.leftMargin = Ui.dp(NetEaseTrackPickerActivity.this, 8);
            row.addView(col, clp);
            TextView name = Ui.text(NetEaseTrackPickerActivity.this, track.name, 13.5f, Ui.TEXT, true);
            name.setMaxLines(1);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            col.addView(name);
            TextView artist = Ui.text(NetEaseTrackPickerActivity.this, track.artist, 10, Ui.MUTED, false);
            artist.setMaxLines(1);
            artist.setEllipsize(android.text.TextUtils.TruncateAt.END);
            col.addView(artist);
            TextView play = Ui.text(NetEaseTrackPickerActivity.this, "▶", 12, Ui.PRIMARY, true);
            play.setGravity(Gravity.CENTER);
            row.addView(play, new LinearLayout.LayoutParams(
                    Ui.dp(NetEaseTrackPickerActivity.this, 30), Ui.dp(NetEaseTrackPickerActivity.this, 30)));
            return row;
        }
    }
}
