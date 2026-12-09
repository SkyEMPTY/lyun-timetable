package com.lyun.timetable;

import android.app.AlertDialog;
import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewDatabase;
import java.io.File;

public class ProfilePage extends FrameLayout {

    private final MainActivity host;
    private final Store store;
    private final TextView name;
    private final TextView avatar;
    private final TextView sid;
    private final TextView major;
    private final TextView importTip;

    public ProfilePage(MainActivity host) {
        super(host);
        this.host = host;
        this.store = host.store;
        setBackgroundColor(Ui.BG);

        ScrollView scroll = new ScrollView(host);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false);
        addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout root = new LinearLayout(host);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, 0, 0, Ui.dp(host, 26));
        scroll.addView(root, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout header = new LinearLayout(host);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(Ui.dp(host, 20), Ui.dp(host, 16), Ui.dp(host, 20), Ui.dp(host, 10));
        header.setBackground(Ui.gradient(0xFFEFF4FF, 0xFFF7F9FE, 0));
        root.addView(header);
        header.addView(Ui.title(host, "我的", 24));
        TextView sub = Ui.text(host, "课表仅保存在这台设备", 10.8f, Ui.MUTED, false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(host, 5);
        header.addView(sub, slp);

        LinearLayout card = new LinearLayout(host);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.gradient(0xFF2F63E8, 0xFF6D9AFF, Ui.dp(host, 22)));
        card.setPadding(Ui.dp(host, 18), Ui.dp(host, 18), Ui.dp(host, 18), Ui.dp(host, 17));
        card.setElevation(Ui.dp(host, 2));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.setMargins(Ui.dp(host, 16), Ui.dp(host, 2), Ui.dp(host, 16), 0);
        root.addView(card, clp);

        LinearLayout top = new LinearLayout(host);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(top);

        avatar = Ui.text(host, "龙", 24, 0xFFFFFFFF, true);
        avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(Ui.round(0x33FFFFFF, 99));
        top.addView(avatar, new LinearLayout.LayoutParams(Ui.dp(host, 54), Ui.dp(host, 54)));

        LinearLayout who = new LinearLayout(host);
        who.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        wlp.leftMargin = Ui.dp(host, 14);
        top.addView(who, wlp);
        name = Ui.text(host, "未登录教务", 21, 0xFFFFFFFF, true);
        who.addView(name);
        sid = Ui.text(host, "登录后自动读取姓名和学号", 11, 0xCCFFFFFF, false);
        LinearLayout.LayoutParams sidlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sidlp.topMargin = Ui.dp(host, 5);
        who.addView(sid, sidlp);

        TextView badge = Ui.text(host, "LYUN", 9, 0xFFFFFFFF, true);
        badge.setLetterSpacing(0.14f);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(Ui.round(0x2EFFFFFF, 99));
        badge.setPadding(Ui.dp(host, 8), Ui.dp(host, 4), Ui.dp(host, 8), Ui.dp(host, 4));
        top.addView(badge);

        major = Ui.text(host, "龙岩学院", 11.5f, 0xE6FFFFFF, false);
        major.setMaxLines(2);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = Ui.dp(host, 15);
        card.addView(major, mlp);

        importTip = Ui.text(host, "", 10, 0xCCFFFFFF, false);
        LinearLayout.LayoutParams itlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        itlp.topMargin = Ui.dp(host, 5);
        card.addView(importTip, itlp);

        addSection(root, "课表");
        LinearLayout menu = menu();
        menu.addView(row(IconView.Kind.IMPORT, "导入课表", "融合门户 / JSON / PDF", null,
                v -> host.openImportHub()));
        divider(menu);
        menu.addView(row(IconView.Kind.SETTING, "设置", "提醒、课表、音乐与数据", null,
                v -> host.startActivity(new Intent(host, TimetableSettingsActivity.class))));
        divider(menu);
        menu.addView(row(IconView.Kind.SETTING, "清除网页缓存", "WebView 缓存 / 大肥鱼解压资源", null,
                v -> confirmClearWebCache()));
        divider(menu);
        menu.addView(row(IconView.Kind.SHARE, "导出 JSON 到 iPhone", "用于换机或导入 Safari 版", null,
                v -> exportJson()));
        LinearLayout.LayoutParams mlp2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp2.setMargins(Ui.dp(host, 16), 0, Ui.dp(host, 16), 0);
        root.addView(menu, mlp2);

        addSection(root, "关于");
        LinearLayout about = menu();
        about.addView(row(IconView.Kind.INFO, "关于龙院课表", "版本 2.2.1 · 非官方客户端", null,
                v -> showAbout()));
        divider(about);
        about.addView(row(IconView.Kind.PLACE, "数据来源", "龙岩学院教务系统", null,
                v -> Ui.toast(host, "数据来自学校教务系统，仅作个人学习使用")));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.setMargins(Ui.dp(host, 16), 0, Ui.dp(host, 16), 0);
        root.addView(about, alp);

        TextView footer = Ui.text(host, "课表数据仅保存在本机，不上传服务器\n账号密码只在学校官方页面输入", 10.2f,
                Ui.FAINT, false);
        footer.setGravity(Gravity.CENTER);
        footer.setLineSpacing(Ui.dp(host, 3), 1f);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.topMargin = Ui.dp(host, 22);
        root.addView(footer, flp);

        refresh();
    }

    private void addSection(LinearLayout parent, String title) {
        TextView t = Ui.text(host, title, 11.5f, Ui.MUTED, true);
        t.setLetterSpacing(0.08f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dp(host, 22), Ui.dp(host, 22), 0, Ui.dp(host, 8));
        parent.addView(t, lp);
    }

    private LinearLayout menu() {
        LinearLayout menu = new LinearLayout(host);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setBackground(Ui.round(Ui.SURFACE, Ui.dp(host, 18)));
        menu.setElevation(Ui.dp(host, 0.8f));
        return menu;
    }

    private View row(IconView.Kind kind, String title, String subtitle, TextView value,
                     View.OnClickListener click) {
        LinearLayout row = new LinearLayout(host);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(host, 14), Ui.dp(host, 12), Ui.dp(host, 12), Ui.dp(host, 12));
        row.setBackground(Ui.ripple(0x00000000, 0, 0x12356DF3));
        row.setClickable(true);
        row.setOnClickListener(click);

        LinearLayout iconBox = new LinearLayout(host);
        iconBox.setGravity(Gravity.CENTER);
        iconBox.setBackground(Ui.round(Ui.PRIMARY_SOFT, Ui.dp(host, 11)));
        IconView icon = new IconView(host, kind, Ui.PRIMARY);
        iconBox.addView(icon, new LinearLayout.LayoutParams(Ui.dp(host, 18), Ui.dp(host, 18)));
        row.addView(iconBox, new LinearLayout.LayoutParams(Ui.dp(host, 36), Ui.dp(host, 36)));

        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = Ui.dp(host, 12);
        row.addView(col, clp);
        col.addView(Ui.text(host, title, 13.5f, Ui.TEXT, true));
        if (subtitle != null && !subtitle.isEmpty()) {
            TextView s = Ui.text(host, subtitle, 10.3f, Ui.MUTED, false);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = Ui.dp(host, 3);
            col.addView(s, slp);
        }
        if (value != null) row.addView(value);
        IconView chevron = new IconView(host, IconView.Kind.CHEVRON, Ui.FAINT);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                Ui.dp(host, 15), Ui.dp(host, 15));
        ilp.leftMargin = Ui.dp(host, 8);
        row.addView(chevron, ilp);
        return row;
    }

    private void divider(LinearLayout parent) {
        View line = new View(host);
        line.setBackgroundColor(0xFFEDF1F7);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 0.7f));
        lp.leftMargin = Ui.dp(host, 62);
        parent.addView(line, lp);
    }

    private void confirmClearWebCache() {
        new AlertDialog.Builder(host)
                .setTitle("清除网页缓存？")
                .setMessage("会清除 WebView 的缓存、Cookie、LocalStorage 和解压的大肥鱼资源。"
                        + "不会删除课表、功德数或皮肤选择。下次进入电子木鱼会自动重新解压。")
                .setNegativeButton("取消", null)
                .setPositiveButton("清除", (d, w) -> clearWebCache())
                .show();
    }

    private void clearWebCache() {
        try {
            WebView web = new WebView(host);
            web.clearCache(true);
            web.clearHistory();
            web.clearFormData();
            web.destroy();
        } catch (Exception ignored) {
        }
        try {
            WebStorage.getInstance().deleteAllData();
        } catch (Exception ignored) {
        }
        try {
            CookieManager.getInstance().removeAllCookies(null);
            CookieManager.getInstance().flush();
        } catch (Exception ignored) {
        }
        try {
            WebViewDatabase db = WebViewDatabase.getInstance(host);
            db.clearHttpAuthUsernamePassword();
            db.clearFormData();
        } catch (Exception ignored) {
        }
        deleteTree(new File(host.getFilesDir(), "live2d_web"));
        deleteTree(new File(host.getFilesDir(), "live2d_whale"));
        Ui.toast(host, "网页缓存已清除，重新进入电子木鱼生效");
    }

    private void deleteTree(File f) {
        if (f == null || !f.exists()) return;
        if (f.isDirectory()) {
            File[] children = f.listFiles();
            if (children != null) {
                for (File child : children) deleteTree(child);
            }
        }
        f.delete();
    }

    private void exportJson() {
        try {
            String text = store.exportJson().toString(2);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_SUBJECT, "龙院课表 JSON 备份");
            send.putExtra(Intent.EXTRA_TEXT, text);
            host.startActivity(Intent.createChooser(send, "发送课表 JSON 到 iPhone"));
        } catch (Exception e) {
            Ui.toast(host, "导出失败：" + e.getMessage());
        }
    }

    private void showAbout() {
        String msg = "龙院课表 2.2.1\n\n"
                + "一个为龙岩学院同学准备的第三方课程表工具。\n\n"
                + "• 统一导入：融合门户 / JSON / PDF\n"
                + "• 按自定义时间提前提醒课程、教师、时间和教室\n"
                + "• 支持周课表、课程详情、手动编辑和多周查看\n"
                + "• 日常模块：番茄钟 + 备忘\n"
                + "• 所有数据只保存在本机，不上传服务器\n"
                + "• 账号密码仅提交给学校官方融合门户/统一身份认证\n\n"
                + "本应用非龙岩学院官方应用。课表数据版权归学校教务系统所有。";
        new AlertDialog.Builder(host)
                .setTitle("关于龙院课表")
                .setMessage(msg)
                .setPositiveButton("知道了", null)
                .show();
    }

    public void refresh() {
        Student s = store.student;
        name.setText(s.hasName() ? s.name : "未登录教务");
        avatar.setText(s.initial());
        sid.setText(s.id == null || s.id.isEmpty() ? "登录后自动读取姓名和学号" : "学号 " + s.id);
        String detail = "";
        if (s.major != null && !s.major.isEmpty()) detail += s.major;
        if (s.className != null && !s.className.isEmpty()) {
            if (!detail.isEmpty()) detail += " · ";
            detail += s.className;
        }
        if (s.college != null && !s.college.isEmpty()) {
            if (!detail.isEmpty()) detail += "\n";
            detail += s.college;
        }
        major.setText(detail.isEmpty() ? "龙岩学院" : detail);
        importTip.setText(store.hasCourses()
                ? "已同步 " + store.courses.size() + " 个上课时段"
                : "还没有课表，点击“导入课表”");
    }
}
