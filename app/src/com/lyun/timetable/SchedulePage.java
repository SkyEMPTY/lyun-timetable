package com.lyun.timetable;

import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Build;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class SchedulePage extends FrameLayout {

    private final MainActivity host;
    private final Store store;
    private final TextView subtitle;
    private final TextView weekTitle;
    private final TextView weekRange;
    private final TextView todayButton;
    private final TextView importLabel;
    private final LinearLayout importBtn;
    private final LinearLayout weekCard;
    private final ScrollView scroll;
    private final TimetableView table;
    private final LinearLayout empty;
    private int viewWeek = 0;
    private boolean weekAnimating = false;

    public SchedulePage(MainActivity host) {
        super(host);
        this.host = host;
        this.store = host.store;
        setBackgroundColor(Ui.BG);

        LinearLayout root = new LinearLayout(host);
        root.setOrientation(LinearLayout.VERTICAL);
        addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout top = new LinearLayout(host);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setPadding(Ui.dp(host, 20), Ui.dp(host, 12), Ui.dp(host, 20), Ui.dp(host, 6));
        top.setBackground(Ui.gradient(0xFFEFF4FF, 0xFFF7F9FE, 0));
        root.addView(top, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout titleRow = new LinearLayout(host);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(titleRow);

        LinearLayout titleCol = new LinearLayout(host);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleRow.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView title = Ui.title(host, "我的课表", 24);
        titleCol.addView(title);
        subtitle = Ui.text(host, "龙岩学院 · 本学期", 10.8f, Ui.MUTED, false);
        subtitle.setMaxLines(1);
        subtitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(host, 5);
        titleCol.addView(subtitle, slp);

        View addButton = new IconView(host, IconView.Kind.PLUS, Ui.PRIMARY);
        addButton.setBackground(Ui.ripple(Ui.SURFACE, 99, 0x24356DF3));
        addButton.setPadding(Ui.dp(host, 8), Ui.dp(host, 8), Ui.dp(host, 8), Ui.dp(host, 8));
        addButton.setClickable(true);
        addButton.setOnClickListener(v -> host.openAddCourse());
        LinearLayout.LayoutParams ablp = new LinearLayout.LayoutParams(Ui.dp(host, 34), Ui.dp(host, 34));
        ablp.leftMargin = Ui.dp(host, 8);
        titleRow.addView(addButton, ablp);

        importBtn = new LinearLayout(host);
        importBtn.setOrientation(LinearLayout.HORIZONTAL);
        importBtn.setGravity(Gravity.CENTER);
        importBtn.setBackground(Ui.ripple(Ui.PRIMARY, Ui.dp(host, 13), 0x40FFFFFF));
        importBtn.setClickable(true);
        importBtn.setPadding(Ui.dp(host, 10), 0, Ui.dp(host, 10), 0);
        importBtn.setOnClickListener(v -> host.openImportHub());
        IconView imp = new IconView(host, IconView.Kind.IMPORT, 0xFFFFFFFF);
        importBtn.addView(imp, new LinearLayout.LayoutParams(Ui.dp(host, 15), Ui.dp(host, 15)));
        importLabel = Ui.text(host, "登录", 11.5f, 0xFFFFFFFF, true);
        LinearLayout.LayoutParams itlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        itlp.leftMargin = Ui.dp(host, 5);
        importBtn.addView(importLabel, itlp);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                Ui.dp(host, 70), Ui.dp(host, 34));
        ilp.leftMargin = Ui.dp(host, 7);
        titleRow.addView(importBtn, ilp);

        weekCard = new LinearLayout(host);
        weekCard.setOrientation(LinearLayout.HORIZONTAL);
        weekCard.setGravity(Gravity.CENTER_VERTICAL);
        weekCard.setBackground(Ui.round(Ui.SURFACE, Ui.dp(host, 18)));
        weekCard.setElevation(Ui.dp(host, 1.2f));
        weekCard.setPadding(Ui.dp(host, 7), Ui.dp(host, 6), Ui.dp(host, 7), Ui.dp(host, 6));
        LinearLayout.LayoutParams wclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 66));
        wclp.topMargin = Ui.dp(host, 13);
        top.addView(weekCard, wclp);

        weekCard.addView(navButton(IconView.Kind.BACK, false), new LinearLayout.LayoutParams(
                Ui.dp(host, 34), Ui.dp(host, 42)));

        LinearLayout center = new LinearLayout(host);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        center.setClickable(true);
        center.setOnClickListener(v -> goCurrentWeek());
        weekCard.addView(center, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        weekTitle = Ui.text(host, "第 1 周", 17, Ui.TEXT, true);
        weekTitle.setGravity(Gravity.CENTER);
        center.addView(weekTitle);
        weekRange = Ui.text(host, "", 10.2f, Ui.MUTED, false);
        weekRange.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams wrlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wrlp.topMargin = Ui.dp(host, 3);
        center.addView(weekRange, wrlp);

        weekCard.addView(navButton(IconView.Kind.CHEVRON, true), new LinearLayout.LayoutParams(
                Ui.dp(host, 34), Ui.dp(host, 42)));

        todayButton = Ui.text(host, "本周", 10.5f, Ui.PRIMARY, true);
        todayButton.setGravity(Gravity.CENTER);
        todayButton.setBackground(Ui.round(Ui.PRIMARY_SOFT, 99));
        todayButton.setClickable(true);
        todayButton.setOnClickListener(v -> goCurrentWeek());
        LinearLayout.LayoutParams tblp = new LinearLayout.LayoutParams(Ui.dp(host, 38), Ui.dp(host, 28));
        tblp.leftMargin = Ui.dp(host, 2);
        weekCard.addView(todayButton, tblp);

        FrameLayout body = new FrameLayout(host);
        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        scroll = new ScrollView(host);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setPadding(Ui.dp(host, 14), Ui.dp(host, 10), Ui.dp(host, 14), Ui.dp(host, 18));
        body.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        table = new TimetableView(host);
        table.setListener(host::openCourse);
        scroll.addView(table, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (Build.VERSION.SDK_INT >= 29) {
            table.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
                if (v.getWidth() <= 0) return;
                int edge = Ui.dp(host, 26);
                List<Rect> rects = new ArrayList<>();
                rects.add(new Rect(0, 0, edge, v.getHeight()));
                rects.add(new Rect(v.getWidth() - edge, 0, v.getWidth(), v.getHeight()));
                v.setSystemGestureExclusionRects(rects);
            });
        }

        final boolean[] swiped = {false};
        final float[] down = {0f, 0f};
        final GestureDetector swipe = new GestureDetector(host,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDown(MotionEvent e) {
                        return true;
                    }

                    @Override
                    public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
                        if (e1 == null || e2 == null || swiped[0]) return false;
                        float dx = e2.getX() - e1.getX();
                        float dy = e2.getY() - e1.getY();
                        if (Math.abs(dx) > Math.abs(dy) * 1.4f
                                && Math.abs(dx) > Ui.dp(host, 52)) {
                            swiped[0] = true;
                            shiftWeek(dx < 0 ? 1 : -1);
                            return true;
                        }
                        return false;
                    }
                });
        table.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                swiped[0] = false;
                down[0] = event.getX();
                down[1] = event.getY();
            }
            swipe.onTouchEvent(event);
            if (action == MotionEvent.ACTION_MOVE && !swiped[0]) {
                float dx = event.getX() - down[0];
                float dy = event.getY() - down[1];
                if (Math.abs(dx) > Ui.dp(host, 30) && Math.abs(dx) > Math.abs(dy) * 1.4f) {
                    swiped[0] = true;
                    if (v.getParent() != null) {
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                    }
                    shiftWeek(dx < 0 ? 1 : -1);
                }
            }
            if (action == MotionEvent.ACTION_UP && !swiped[0]) {
                float dx = event.getX() - down[0];
                float dy = event.getY() - down[1];
                if (Math.abs(dx) > Math.abs(dy) * 1.4f && Math.abs(dx) > Ui.dp(host, 52)) {
                    swiped[0] = true;
                    shiftWeek(dx < 0 ? 1 : -1);
                }
            }
            // A completed horizontal swipe must not also open the course under the finger.
            return action == MotionEvent.ACTION_UP && swiped[0];
        });

        empty = buildEmpty();
        body.addView(empty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        refresh();
    }

    private View navButton(IconView.Kind kind, boolean right) {
        IconView icon = new IconView(host, kind, Ui.TEXT_SOFT);
        icon.setBackground(Ui.ripple(0xFFF3F6FB, 99, 0x18000000));
        icon.setPadding(Ui.dp(host, 9), Ui.dp(host, 9), Ui.dp(host, 9), Ui.dp(host, 9));
        icon.setClickable(true);
        icon.setOnClickListener(v -> shiftWeek(kind == IconView.Kind.BACK ? -1 : 1));
        return icon;
    }

    private LinearLayout buildEmpty() {
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL);
        box.setPadding(Ui.dp(host, 28), Ui.dp(host, 6), Ui.dp(host, 28), Ui.dp(host, 26));

        HeroArtView art = new HeroArtView(host);
        box.addView(art, new LinearLayout.LayoutParams(Ui.dp(host, 220), Ui.dp(host, 160)));

        TextView title = Ui.title(host, "导入你的课表", 21);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(host, 2);
        box.addView(title, tlp);

        TextView desc = Ui.text(host,
                "支持融合门户登录、JSON 文件和 PDF 课表\n识别后先预览，再写入本机", 12.5f, Ui.MUTED, false);
        desc.setGravity(Gravity.CENTER);
        desc.setLineSpacing(Ui.dp(host, 4), 1f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = Ui.dp(host, 10);
        box.addView(desc, dlp);

        LinearLayout primary = new LinearLayout(host);
        primary.setOrientation(LinearLayout.HORIZONTAL);
        primary.setGravity(Gravity.CENTER);
        primary.setBackground(Ui.ripple(Ui.PRIMARY, Ui.dp(host, 16), 0x40FFFFFF));
        primary.setClickable(true);
        primary.setOnClickListener(v -> host.openImportHub());
        IconView imp = new IconView(host, IconView.Kind.IMPORT, 0xFFFFFFFF);
        primary.addView(imp, new LinearLayout.LayoutParams(Ui.dp(host, 17), Ui.dp(host, 17)));
        TextView pt = Ui.text(host, "导入课表", 14, 0xFFFFFFFF, true);
        LinearLayout.LayoutParams ptlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ptlp.leftMargin = Ui.dp(host, 7);
        primary.addView(pt, ptlp);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(host, 52));
        plp.topMargin = Ui.dp(host, 22);
        box.addView(primary, plp);

        TextView manual = Ui.text(host, "先手动添加课程", 12.5f, Ui.PRIMARY, true);
        manual.setGravity(Gravity.CENTER);
        manual.setPadding(Ui.dp(host, 16), Ui.dp(host, 12), Ui.dp(host, 16), Ui.dp(host, 10));
        manual.setOnClickListener(v -> host.openAddCourse());
        box.addView(manual);

        TextView safe = Ui.text(host, "账号密码仅在学校官方页面输入", 10.5f, Ui.FAINT, false);
        safe.setGravity(Gravity.CENTER);
        box.addView(safe);
        return box;
    }

    public void refresh() {
        if (viewWeek == 0) viewWeek = store.semester.currentWeek();
        viewWeek = Math.max(1, Math.min(store.semester.totalWeeks, viewWeek));
        boolean has = store.hasCourses();
        scroll.setVisibility(has ? View.VISIBLE : View.GONE);
        empty.setVisibility(has ? View.GONE : View.VISIBLE);
        weekCard.setVisibility(has ? View.VISIBLE : View.GONE);
        importLabel.setText(has ? "识别课表" : "登录");
        LinearLayout.LayoutParams importLp = (LinearLayout.LayoutParams) importBtn.getLayoutParams();
        int importWidth = Ui.dp(host, has ? 92 : 70);
        if (importLp.width != importWidth) {
            importLp.width = importWidth;
            importBtn.setLayoutParams(importLp);
        }
        if (!has) {
            subtitle.setText(store.student.hasName()
                    ? store.student.name + " · " + store.semester.name
                    : "龙岩学院 · 登录后自动导入");
            return;
        }
        table.setData(store.courses, store.semester, viewWeek, store.showWeekend);
        subtitle.setText(store.semester.name);
        updateWeek();
    }

    private void updateWeek() {
        boolean has = store.hasCourses();
        if (!has) return;
        viewWeek = Math.max(1, Math.min(store.semester.totalWeeks, viewWeek));
        table.setData(store.courses, store.semester, viewWeek, store.showWeekend);
        weekTitle.setText("第 " + viewWeek + " 周");
        weekRange.setText(store.semester.rangeText(viewWeek));
        int current = store.semester.currentWeek();
        if (viewWeek == current) {
            todayButton.setText("本周");
            todayButton.setTextColor(Ui.PRIMARY);
            todayButton.setBackground(Ui.round(Ui.PRIMARY_SOFT, 99));
        } else {
            todayButton.setText("回本周");
            todayButton.setTextColor(Ui.PRIMARY);
            todayButton.setBackground(Ui.round(Ui.PRIMARY_SOFT, 99));
        }
    }

    private void shiftWeek(int delta) {
        int target = Math.max(1, Math.min(store.semester.totalWeeks, viewWeek + delta));
        if (target == viewWeek || weekAnimating) return;
        weekAnimating = true;
        boolean forward = delta > 0;
        int width = table.getWidth();
        if (width <= 0) width = Ui.dp(host, 340);
        final int slide = width;
        table.animate().cancel();
        table.animate()
                .translationX(forward ? -slide * 0.22f : slide * 0.22f)
                .alpha(0.2f)
                .setDuration(110)
                .withEndAction(() -> {
                    viewWeek = target;
                    updateWeek();
                    table.setTranslationX(forward ? slide * 0.22f : -slide * 0.22f);
                    table.setAlpha(0.25f);
                    table.animate()
                            .translationX(0f)
                            .alpha(1f)
                            .setDuration(180)
                            .withEndAction(() -> weekAnimating = false)
                            .start();
                }).start();
        table.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
    }

    private void goCurrentWeek() {
        viewWeek = store.semester.currentWeek();
        updateWeek();
        scroll.smoothScrollTo(0, 0);
    }
}
