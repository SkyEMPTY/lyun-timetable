package com.lyun.timetable;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * WebView login + native playlist picker for NetEase Cloud Music.
 * Only the web session and the selected playlist metadata are kept locally.
 */
public class NetEaseMusicActivity extends Activity {

    private static final int REQ_SEARCH = 721;
    private static final int REQ_TRACK = 722;

    private WebView web;
    private FrameLayout content;
    private LinearLayout loginBar;
    private LinearLayout list;
    private ScrollView listScroll;
    private ProgressBar progress;

    public static void start(Activity activity) {
        activity.startActivity(new Intent(activity, NetEaseMusicActivity.class));
    }

    public static void startForResult(Activity activity, int requestCode) {
        activity.startActivityForResult(new Intent(activity, NetEaseMusicActivity.class), requestCode);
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
        titleCol.addView(Ui.text(this, "网易云音乐", 19, Ui.TEXT, true));
        titleCol.addView(Ui.text(this, "登录后读取你的歌单，专注时播放", 9.8f, Ui.MUTED, false));

        TextView search = Ui.text(this, "搜索", 12.5f, Ui.PRIMARY, true);
        search.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
        search.setClickable(true);
        search.setOnClickListener(v ->
                NetEaseSearchActivity.startForResult(this, REQ_SEARCH));
        bar.addView(search);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        web = new WebView(this);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setUserAgentString("Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
                + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0 Safari/537.36");
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                progress.setVisibility(View.GONE);
            }

            @Override
            public void onReceivedError(WebView view, int errorCode,
                                        String description, String failingUrl) {
                progress.setVisibility(View.GONE);
                Ui.toast(NetEaseMusicActivity.this, "网易云页面加载失败：" + description);
            }
        });
        content.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        progress = new ProgressBar(this);
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                Ui.dp(this, 42), Ui.dp(this, 42));
        plp.gravity = Gravity.CENTER;
        content.addView(progress, plp);
        progress.setVisibility(View.VISIBLE);

        loginBar = new LinearLayout(this);
        loginBar.setOrientation(LinearLayout.VERTICAL);
        loginBar.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 14));
        loginBar.setBackgroundColor(0xF7FFFFFF);
        root.addView(loginBar);

        TextView tip = Ui.text(this, "在页面里扫码或登录网易云账号；登录完成后点下面按钮读取歌单。\n"
                + "非官方接口，仅个人使用；VIP/版权受限歌曲可能无法播放。", 10.2f, Ui.MUTED, false);
        tip.setLineSpacing(Ui.dp(this, 3), 1f);
        loginBar.addView(tip);
        TextView read = Ui.text(this, "我已登录，读取我的歌单", 14, 0xFFFFFFFF, true);
        read.setGravity(Gravity.CENTER);
        read.setBackground(Ui.ripple(Ui.PRIMARY, Ui.dp(this, 14), 0x40FFFFFF));
        read.setOnClickListener(v -> loadPlaylists());
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 48));
        rlp.topMargin = Ui.dp(this, 10);
        loginBar.addView(read, rlp);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 28));
        listScroll = new ScrollView(this);
        listScroll.setClipToPadding(false);
        listScroll.addView(list);
        listScroll.setVisibility(View.GONE);
        content.addView(listScroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(root);
        List<NetEaseMusicRepository.Playlist> cached =
                NetEaseMusicRepository.cachedPlaylists(this);
        if (!cached.isEmpty()) {
            progress.setVisibility(View.GONE);
            showPlaylists(cached);
        } else if (NetEaseMusicRepository.hasLogin(this)) {
            // Reuse the persisted web session instead of showing the login page again.
            progress.setVisibility(View.VISIBLE);
            loadPlaylists();
        } else {
            web.loadUrl("https://music.163.com/#/login");
        }
    }

    private void loadPlaylists() {
        CookieManager.getInstance().flush();
        if (!NetEaseMusicRepository.hasLogin(this)) {
            Ui.toast(this, "还没有读到登录状态，请先在页面完成登录");
            return;
        }
        progress.setVisibility(View.VISIBLE);
        new Thread(() -> {
            try {
                List<NetEaseMusicRepository.Playlist> playlists =
                        NetEaseMusicRepository.fetchPlaylists(this);
                runOnUiThread(() -> showPlaylists(playlists));
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    Ui.toast(this, e.getMessage() == null ? "歌单读取失败" : e.getMessage());
                    if (listScroll.getVisibility() != View.VISIBLE) showLogin();
                });
            }
        }).start();
    }

    private void showPlaylists(List<NetEaseMusicRepository.Playlist> playlists) {
        progress.setVisibility(View.GONE);
        if (playlists.isEmpty()) {
            Ui.toast(this, "没有读取到歌单");
            return;
        }
        web.setVisibility(View.GONE);
        loginBar.setVisibility(View.GONE);
        listScroll.setVisibility(View.VISIBLE);
        list.removeAllViews();

        LinearLayout headRow = new LinearLayout(this);
        headRow.setOrientation(LinearLayout.HORIZONTAL);
        headRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView head = Ui.text(this, "我的歌单", 17, Ui.TEXT, true);
        headRow.addView(head, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView refresh = Ui.text(this, "刷新", 11, Ui.PRIMARY, true);
        refresh.setPadding(Ui.dp(this, 9), Ui.dp(this, 5), Ui.dp(this, 9), Ui.dp(this, 5));
        refresh.setClickable(true);
        refresh.setOnClickListener(v -> loadPlaylists());
        headRow.addView(refresh);
        TextView relogin = Ui.text(this, "重新登录", 11, Ui.MUTED, true);
        relogin.setPadding(Ui.dp(this, 8), Ui.dp(this, 5), Ui.dp(this, 2), Ui.dp(this, 5));
        relogin.setClickable(true);
        relogin.setOnClickListener(v -> showLogin());
        headRow.addView(relogin);
        list.addView(headRow);

        String account = NetEaseMusicRepository.nickname(this);
        TextView note = Ui.text(this, account.isEmpty()
                ? "已缓存歌单，点击即可切换，不用重新登录"
                : "账号：" + account + " · 点击即可切换歌单", 10.2f, Ui.MUTED, false);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nlp.topMargin = Ui.dp(this, 3);
        nlp.bottomMargin = Ui.dp(this, 10);
        list.addView(note, nlp);
        for (NetEaseMusicRepository.Playlist playlist : playlists) {
            list.addView(playlistRow(playlist));
        }
    }

    private void showLogin() {
        web.setVisibility(View.VISIBLE);
        loginBar.setVisibility(View.VISIBLE);
        listScroll.setVisibility(View.GONE);
        progress.setVisibility(View.VISIBLE);
        web.loadUrl("https://music.163.com/#/login");
    }

    private View playlistRow(NetEaseMusicRepository.Playlist playlist) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 12), Ui.dp(this, 11), Ui.dp(this, 10), Ui.dp(this, 11));
        row.setBackground(Ui.ripple(Ui.SURFACE, Ui.dp(this, 14), 0x12356DF3));
        row.setClickable(true);
        row.setOnClickListener(v -> choosePlaylist(playlist));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 7);
        row.setLayoutParams(lp);

        LinearLayout iconBox = new LinearLayout(this);
        iconBox.setGravity(Gravity.CENTER);
        iconBox.setBackground(Ui.round(Ui.PRIMARY_SOFT, Ui.dp(this, 11)));
        iconBox.addView(new IconView(this, IconView.Kind.NOTE, Ui.PRIMARY),
                new LinearLayout.LayoutParams(Ui.dp(this, 17), Ui.dp(this, 17)));
        row.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(this, 36), Ui.dp(this, 36)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = Ui.dp(this, 12);
        row.addView(col, clp);
        col.addView(Ui.text(this, playlist.name, 13.5f, Ui.TEXT, true));
        col.addView(Ui.text(this, playlist.trackCount + " 首", 10, Ui.MUTED, false));
        row.addView(new IconView(this, IconView.Kind.CHEVRON, Ui.FAINT),
                new LinearLayout.LayoutParams(Ui.dp(this, 14), Ui.dp(this, 14)));
        return row;
    }

    private void choosePlaylist(NetEaseMusicRepository.Playlist playlist) {
        List<NetEaseMusicRepository.Track> cached =
                NetEaseMusicRepository.cachedTracks(this, playlist.id);
        if (!cached.isEmpty()) {
            NetEaseTrackPickerActivity.startForResult(this, REQ_TRACK,
                    playlist.id, playlist.name);
            return;
        }
        progress.setVisibility(View.VISIBLE);
        new Thread(() -> {
            try {
                List<NetEaseMusicRepository.Track> tracks =
                        NetEaseMusicRepository.fetchTracks(this, playlist.id);
                NetEaseMusicRepository.saveTracksCache(this, playlist.id, tracks);
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    NetEaseTrackPickerActivity.startForResult(this, REQ_TRACK,
                            playlist.id, playlist.name);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    Ui.toast(this, e.getMessage() == null ? "歌单读取失败" : e.getMessage());
                });
            }
        }).start();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if ((requestCode == REQ_SEARCH || requestCode == REQ_TRACK)
                && resultCode == RESULT_OK) {
            setResult(RESULT_OK);
            finish();
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.stopLoading();
            web.destroy();
        }
        super.onDestroy();
    }
}
