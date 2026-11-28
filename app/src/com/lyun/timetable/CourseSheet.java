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
import android.widget.ScrollView;
import android.widget.TextView;

public class CourseSheet {

    public interface Callback {
        void onChanged();
    }

    public static void show(Activity activity, Course course, Callback callback) {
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
        header.setPadding(0, Ui.dp(activity, 18), 0, Ui.dp(activity, 16));
        root.addView(header);

        TextView initial = Ui.text(activity, course.name.isEmpty() ? "课" : course.name.substring(0, 1),
                22, Ui.COURSE_TEXT[course.color % Ui.COURSE_TEXT.length], true);
        initial.setGravity(Gravity.CENTER);
        initial.setBackground(Ui.round(Ui.COURSE_BG[course.color % Ui.COURSE_BG.length], Ui.dp(activity, 16)));
        header.addView(initial, new LinearLayout.LayoutParams(Ui.dp(activity, 54), Ui.dp(activity, 54)));

        LinearLayout titles = new LinearLayout(activity);
        titles.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dp(activity, 14);
        header.addView(titles, tlp);
        TextView name = Ui.title(activity, course.name, 19);
        name.setMaxLines(2);
        titles.addView(name);
        TextView meta = Ui.text(activity, joinNonEmpty(" · ", course.teacher, shortRoom(course.location)),
                12.5f, Ui.MUTED, false);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = Ui.dp(activity, 5);
        titles.addView(meta, mlp);

        View close = new IconView(activity, IconView.Kind.CLOSE, Ui.MUTED);
        close.setBackground(Ui.ripple(0xFFF4F6FA, 99, 0x1A000000));
        close.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 8), Ui.dp(activity, 8), Ui.dp(activity, 8));
        close.setOnClickListener(v -> dialog.dismiss());
        header.addView(close, new LinearLayout.LayoutParams(Ui.dp(activity, 36), Ui.dp(activity, 36)));

        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.round(0xFFF7F9FD, Ui.dp(activity, 18)));
        card.setPadding(Ui.dp(activity, 16), Ui.dp(activity, 6), Ui.dp(activity, 16), Ui.dp(activity, 6));
        root.addView(card);

        addRow(activity, card, IconView.Kind.CLOCK, "上课时间",
                course.timeText() + " · " + course.clockText());
        addRow(activity, card, IconView.Kind.PLACE, "上课地点", course.locationOr("地点待定"));
        addRow(activity, card, IconView.Kind.CALENDAR, "上课周次", course.weeksText());
        if (course.note != null && !course.note.isEmpty()) {
            addRow(activity, card, IconView.Kind.INFO, "课程备注", course.note);
        }

        LinearLayout actions = new LinearLayout(activity);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(activity, 50));
        alp.topMargin = Ui.dp(activity, 18);
        actions.setLayoutParams(alp);

        TextView edit = Ui.text(activity, "编辑课程", 14.5f, Ui.PRIMARY, true);
        edit.setGravity(Gravity.CENTER);
        edit.setBackground(Ui.ripple(0xFFEDF3FF, Ui.dp(activity, 14), 0x25356DF3));
        edit.setOnClickListener(v -> {
            dialog.dismiss();
            EditCourseActivity.start(activity, course.id);
        });
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        elp.rightMargin = Ui.dp(activity, 10);
        actions.addView(edit, elp);

        TextView delete = Ui.text(activity, "删除", 14.5f, Ui.RED, true);
        delete.setGravity(Gravity.CENTER);
        delete.setBackground(Ui.ripple(0xFFFFEEF0, Ui.dp(activity, 14), 0x25E05260));
        delete.setOnClickListener(v -> new AlertDialog.Builder(activity)
                .setTitle("删除这个时段？")
                .setMessage(course.name + "\n" + course.timeText())
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", (d, which) -> {
                    store.delete(course.id);
                    dialog.dismiss();
                    if (callback != null) callback.onChanged();
                }).show());
        actions.addView(delete, new LinearLayout.LayoutParams(Ui.dp(activity, 92),
                ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(actions);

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

    private static void addRow(Activity activity, LinearLayout parent, IconView.Kind icon,
                               String label, String value) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(activity, 11), 0, Ui.dp(activity, 11));
        IconView ic = new IconView(activity, icon, Ui.MUTED);
        row.addView(ic, new LinearLayout.LayoutParams(Ui.dp(activity, 19), Ui.dp(activity, 19)));
        TextView l = Ui.text(activity, label, 12, Ui.MUTED, false);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        llp.leftMargin = Ui.dp(activity, 11);
        row.addView(l, llp);
        TextView v = Ui.text(activity, value, 12.5f, Ui.TEXT_SOFT, true);
        v.setGravity(Gravity.END);
        v.setMaxWidth(Ui.dp(activity, 230));
        row.addView(v);
        parent.addView(row);
    }

    private static String shortRoom(String s) {
        if (s == null) return "";
        return s.replace("东肖校区", "").trim();
    }

    private static String joinNonEmpty(String sep, String... values) {
        StringBuilder sb = new StringBuilder();
        for (String v : values) {
            if (v != null && !v.trim().isEmpty()) {
                if (sb.length() > 0) sb.append(sep);
                sb.append(v.trim());
            }
        }
        return sb.toString();
    }
}
