package com.lyun.timetable;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

public class CourseGroupSheet {

    public static void show(Activity activity, String name, List<Course> list, CourseSheet.Callback callback) {
        if (list == null || list.isEmpty()) return;
        if (list.size() == 1) {
            CourseSheet.show(activity, list.get(0), callback);
            return;
        }
        Store store = Store.get(activity);
        Dialog dialog = new Dialog(activity, R.style.BottomDialogTheme);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(Ui.round(Ui.SURFACE, Ui.dp(activity, 26)));
        root.setPadding(Ui.dp(activity, 20), Ui.dp(activity, 10), Ui.dp(activity, 20),
                Ui.dp(activity, 18));

        View handle = new View(activity);
        handle.setBackground(Ui.round(0xFFE2E8F3, Ui.dp(activity, 3)));
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(Ui.dp(activity, 36), Ui.dp(activity, 4));
        hlp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(handle, hlp);

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, Ui.dp(activity, 18), 0, Ui.dp(activity, 10));
        root.addView(header);

        TextView initial = Ui.text(activity, name.substring(0, 1), 20,
                Ui.COURSE_TEXT[list.get(0).color % Ui.COURSE_TEXT.length], true);
        initial.setGravity(Gravity.CENTER);
        initial.setBackground(Ui.round(Ui.COURSE_BG[list.get(0).color % Ui.COURSE_BG.length], Ui.dp(activity, 15)));
        header.addView(initial, new LinearLayout.LayoutParams(Ui.dp(activity, 48), Ui.dp(activity, 48)));

        LinearLayout titles = new LinearLayout(activity);
        titles.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(activity, 13);
        header.addView(titles, tlp);
        TextView title = Ui.title(activity, name, 18);
        title.setMaxLines(2);
        titles.addView(title);
        TextView meta = Ui.text(activity, list.get(0).teacherOr("教师待定"), 12, Ui.MUTED, false);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = Ui.dp(activity, 4);
        titles.addView(meta, mlp);

        View close = new IconView(activity, IconView.Kind.CLOSE, Ui.MUTED);
        close.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 8), Ui.dp(activity, 8), Ui.dp(activity, 8));
        close.setOnClickListener(v -> dialog.dismiss());
        header.addView(close, new LinearLayout.LayoutParams(Ui.dp(activity, 36), Ui.dp(activity, 36)));

        TextView hint = Ui.text(activity, "共 " + list.size() + " 个上课时段，点击查看或编辑", 12,
                Ui.MUTED, false);
        hint.setPadding(0, Ui.dp(activity, 2), 0, Ui.dp(activity, 10));
        root.addView(hint);

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(0xFFF7F9FD, Ui.dp(activity, 18)));
        if (list.size() > 4) {
            android.widget.ScrollView listScroll = new android.widget.ScrollView(activity);
            listScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
            listScroll.setVerticalScrollBarEnabled(false);
            listScroll.addView(card, new android.widget.ScrollView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            int maxH = (int) (activity.getResources().getDisplayMetrics().heightPixels * 0.42f);
            root.addView(listScroll, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, maxH));
        } else {
            root.addView(card);
        }
        for (int i = 0; i < list.size(); i++) {
            final Course c = list.get(i);
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(Ui.dp(activity, 14), Ui.dp(activity, 12), Ui.dp(activity, 12), Ui.dp(activity, 12));
            row.setBackground(Ui.ripple(0x00000000, 0, 0x12356DF3));
            row.setOnClickListener(v -> {
                dialog.dismiss();
                CourseSheet.show(activity, c, callback);
            });
            View dot = new View(activity);
            dot.setBackground(Ui.round(Ui.COURSE_ACCENT[c.color % Ui.COURSE_ACCENT.length], 99));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Ui.dp(activity, 8), Ui.dp(activity, 8));
            dlp.rightMargin = Ui.dp(activity, 10);
            row.addView(dot, dlp);

            LinearLayout col = new LinearLayout(activity);
            col.setOrientation(LinearLayout.VERTICAL);
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView time = Ui.text(activity, c.timeText(), 13.5f, Ui.TEXT, true);
            col.addView(time);
            TextView detail = Ui.text(activity,
                    c.locationOr("地点待定") + "  ·  " + c.weeksText(), 11.5f, Ui.MUTED, false);
            LinearLayout.LayoutParams det = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            det.topMargin = Ui.dp(activity, 3);
            col.addView(detail, det);

            IconView chevron = new IconView(activity, IconView.Kind.CHEVRON, Ui.FAINT);
            row.addView(chevron, new LinearLayout.LayoutParams(Ui.dp(activity, 18), Ui.dp(activity, 18)));
            card.addView(row);
            if (i != list.size() - 1) {
                View line = new View(activity);
                line.setBackgroundColor(0xFFEDF1F7);
                LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 0.7f));
                llp.leftMargin = Ui.dp(activity, 32);
                card.addView(line, llp);
            }
        }

        TextView deleteAll = Ui.text(activity, "删除这门课的全部时段", 13, Ui.RED, true);
        deleteAll.setGravity(Gravity.CENTER);
        deleteAll.setBackground(Ui.ripple(0xFFFFEEF0, Ui.dp(activity, 14), 0x25E05260));
        LinearLayout.LayoutParams delp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 46));
        delp.topMargin = Ui.dp(activity, 14);
        root.addView(deleteAll, delp);
        deleteAll.setOnClickListener(v -> new AlertDialog.Builder(activity)
                .setTitle("删除整门课程？")
                .setMessage("将删除“" + name + "”的全部 " + list.size() + " 个时段。")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", (d, which) -> {
                    store.deleteName(name);
                    dialog.dismiss();
                    if (callback != null) callback.onChanged();
                }).show());

        dialog.setContentView(root);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setGravity(Gravity.BOTTOM);
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.dimAmount = 0.38f;
            int screen = activity.getResources().getDisplayMetrics().widthPixels;
            lp.width = Math.min(screen - Ui.dp(activity, 20), Ui.dp(activity, 560));
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            window.setAttributes(lp);
            window.setWindowAnimations(android.R.style.Animation_Dialog);
        }
        dialog.show();
    }
}
