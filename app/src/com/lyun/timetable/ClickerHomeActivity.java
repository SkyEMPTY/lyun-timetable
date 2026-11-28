package com.lyun.timetable;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Home for clicker projects: new clicker or new recorder. */
public class ClickerHomeActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.setStatusBar(this, Ui.BG, true);
        Ui.setNavigationBar(this, Ui.SURFACE, true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        root.addView(bar);
        View back = new IconView(this, IconView.Kind.BACK, Ui.TEXT);
        back.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
        back.setBackground(Ui.ripple(0x00000000, 99, 0x14000000));
        back.setClickable(true);
        back.setOnClickListener(v -> finish());
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 38), Ui.dp(this, 38)));
        LinearLayout title = new LinearLayout(this);
        title.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(this, 6);
        bar.addView(title, tlp);
        title.addView(Ui.text(this, "连点器", 18, Ui.TEXT, true));
        title.addView(Ui.text(this, "新建连点器或录制操作", 9.2f, Ui.MUTED, false));

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 24));
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);

        content.addView(projectCard("新建连点器", "自动点击屏幕 · 多坐标循环",
                0xFF3F63D8, 0xFFEAF0FF, "连", () -> {
                    startActivity(new Intent(this, ClickerActivity.class));
                }));
        content.addView(projectCard("新建录制器", "记录点击坐标与间隔 · 回放",
                0xFF7A5BB5, 0xFFF1ECFF, "录", () -> {
                    Intent intent = new Intent(this, ClickerActivity.class);
                    intent.putExtra(ClickerActivity.EXTRA_RECORD, true);
                    startActivity(intent);
                }));

        TextView note = Ui.text(this,
                "录制器记录的是屏幕点击坐标和时间间隔，不会读取屏幕内容。\n"
                        + "无障碍服务是模拟点击的必要权限，不联网、无广告。",
                9.5f, Ui.FAINT, false);
        note.setLineSpacing(Ui.dp(this, 4), 1f);
        note.setPadding(0, Ui.dp(this, 18), 0, 0);
        content.addView(note);

        setContentView(root);
    }

    private LinearLayout projectCard(String title, String subtitle, int accent, int bg,
                                     String mark, Runnable action) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        card.setBackground(Ui.round(bg, Ui.dp(this, 16)));
        card.setClickable(true);
        card.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 92));
        lp.topMargin = Ui.dp(this, 12);
        card.setLayoutParams(lp);
        TextView icon = Ui.text(this, mark, 22, 0xFFFFFFFF, true);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(Ui.round(accent, Ui.dp(this, 14)));
        card.addView(icon, new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 52)));
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = Ui.dp(this, 14);
        card.addView(col, clp);
        col.addView(Ui.text(this, title, 16, Ui.TEXT, true));
        col.addView(Ui.text(this, subtitle, 9.5f, Ui.MUTED, false));
        TextView arrow = Ui.text(this, "›", 26, accent, false);
        card.addView(arrow);
        return card;
    }
}
