package com.lyun.timetable;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class TimetableView extends View {

    public interface OnCourseClickListener {
        void onCourseClick(Course course);
    }

    private static final int SECTIONS = SectionTimes.COUNT;
    private static final String[] DAY_SHORT = {"", "周一", "周二", "周三", "周四", "周五", "周六", "周日"};

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint blockPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint accentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint smallPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint titlePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final List<Hit> hits = new ArrayList<>();

    private List<Course> courses = new ArrayList<>();
    private Semester semester = new Semester();
    private int week = 1;
    private boolean showWeekend = false;
    private OnCourseClickListener listener;

    private float gutter;
    private float headerH;
    private float rowH;
    private float cellW;
    private int days = 7;

    public TimetableView(Context context) {
        super(context);
        linePaint.setColor(0xFFEDF1F7);
        linePaint.setStrokeWidth(Ui.dp(context, 0.8f));
        setClickable(true);
    }

    public void setListener(OnCourseClickListener listener) {
        this.listener = listener;
    }

    public void setData(List<Course> courses, Semester semester, int week, boolean showWeekend) {
        this.courses = courses == null ? new ArrayList<>() : courses;
        this.semester = semester == null ? new Semester() : semester;
        this.week = week;
        this.showWeekend = showWeekend;
        this.days = showWeekend ? 7 : 5;
        requestLayout();
        invalidate();
    }

    public int getWeek() {
        return week;
    }

    public boolean isShowWeekend() {
        return showWeekend;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        if (width == 0) width = Ui.dp(getContext(), 360);
        int height = Ui.dp(getContext(), 68) + Ui.dp(getContext(), 66) * SECTIONS + Ui.dp(getContext(), 10);
        setMeasuredDimension(width, height);
    }

    private void geometry() {
        gutter = Ui.dp(getContext(), 40);
        headerH = Ui.dp(getContext(), 68);
        rowH = Ui.dp(getContext(), 66);
        cellW = (getWidth() - gutter) / days;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (getWidth() == 0) return;
        geometry();
        LocalDate today = LocalDate.now();
        int currentWeek = semester.currentWeek();
        hits.clear();

        float fullH = headerH + rowH * SECTIONS;
        bgPaint.setColor(Ui.SURFACE);
        rect.set(0, 0, getWidth(), fullH);
        canvas.drawRoundRect(rect, Ui.dp(getContext(), 18), Ui.dp(getContext(), 18), bgPaint);

        // weekend/today column tint
        for (int d = 1; d <= days; d++) {
            LocalDate date = semester.dateOf(week, d);
            if (week == currentWeek && date.equals(today)) {
                bgPaint.setColor(0xFFF5F8FF);
                rect.set(gutter + (d - 1) * cellW, headerH, gutter + d * cellW, fullH);
                canvas.drawRect(rect, bgPaint);
            }
        }

        // lines
        for (int i = 0; i <= SECTIONS; i++) {
            float y = headerH + i * rowH;
            canvas.drawLine(0, y, getWidth(), y, linePaint);
        }
        for (int d = 0; d <= days; d++) {
            float x = gutter + d * cellW;
            canvas.drawLine(x, headerH, x, fullH, linePaint);
        }
        canvas.drawLine(gutter, headerH, gutter, fullH, linePaint);
        canvas.drawLine(0, headerH, getWidth(), headerH, linePaint);

        // header
        drawHeader(canvas, today, currentWeek);

        // section numbers + period labels
        textPaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        textPaint.setTextSize(Ui.sp(getContext(), 12.5f));
        textPaint.setColor(Ui.TEXT_SOFT);
        textPaint.setTextAlign(Paint.Align.CENTER);
        smallPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        smallPaint.setTextSize(Ui.sp(getContext(), 8.2f));
        smallPaint.setColor(Ui.FAINT);
        smallPaint.setTextAlign(Paint.Align.CENTER);
        for (int s = 1; s <= SECTIONS; s++) {
            float cy = headerH + (s - 1) * rowH + rowH / 2f;
            canvas.drawText(String.valueOf(s), gutter / 2f, cy - Ui.dp(getContext(), 2), textPaint);
            canvas.drawText(SectionTimes.startText(s), gutter / 2f,
                    cy + Ui.dp(getContext(), 12), smallPaint);
        }

        // active courses, laid out in lanes when they overlap
        for (int d = 1; d <= days; d++) {
            List<Course> active = new ArrayList<>();
            for (Course c : courses) {
                if (c.day == d && c.activeInWeek(week)) active.add(c);
            }
            Collections.sort(active, new Comparator<Course>() {
                @Override
                public int compare(Course a, Course b) {
                    if (a.start != b.start) return a.start - b.start;
                    return b.end - a.end;
                }
            });
            List<Integer> laneEnds = new ArrayList<>();
            int[] lanes = new int[active.size()];
            for (int i = 0; i < active.size(); i++) {
                Course c = active.get(i);
                int lane = -1;
                for (int l = 0; l < laneEnds.size(); l++) {
                    if (laneEnds.get(l) < c.start) {
                        lane = l;
                        laneEnds.set(l, c.end);
                        break;
                    }
                }
                if (lane < 0) {
                    lane = laneEnds.size();
                    laneEnds.add(c.end);
                }
                lanes[i] = lane;
            }
            int laneCount = Math.max(1, laneEnds.size());
            for (int i = 0; i < active.size(); i++) {
                Course c = active.get(i);
                float left = gutter + (d - 1) * cellW + Ui.dp(getContext(), 2)
                        + lanes[i] * (cellW / laneCount);
                float right = gutter + d * cellW - Ui.dp(getContext(), 2)
                        - (laneCount - 1 - lanes[i]) * (cellW / laneCount);
                float top = headerH + (c.start - 1) * rowH + Ui.dp(getContext(), 2.5f);
                float bottom = headerH + c.end * rowH - Ui.dp(getContext(), 2.5f);
                drawBlock(canvas, c, left, top, right, bottom);
                hits.add(new Hit(left, top, right, bottom, c));
            }
        }
    }

    private void drawHeader(Canvas canvas, LocalDate today, int currentWeek) {
        // corner background already white; draw weekday/date
        for (int d = 1; d <= days; d++) {
            float cx = gutter + (d - 0.5f) * cellW;
            LocalDate date = semester.dateOf(week, d);
            boolean isToday = week == currentWeek && date.equals(today);

            if (isToday) {
                float pillW = Math.min(cellW - Ui.dp(getContext(), 6), Ui.dp(getContext(), 44));
                float pillH = Ui.dp(getContext(), 46);
                bgPaint.setColor(Ui.PRIMARY);
                rect.set(cx - pillW / 2f, Ui.dp(getContext(), 9), cx + pillW / 2f,
                        Ui.dp(getContext(), 9) + pillH);
                canvas.drawRoundRect(rect, Ui.dp(getContext(), 12), Ui.dp(getContext(), 12), bgPaint);
            }

            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            textPaint.setTextSize(Ui.sp(getContext(), 11.5f));
            textPaint.setColor(isToday ? 0xFFFFFFFF : Ui.TEXT_SOFT);
            canvas.drawText(DAY_SHORT[d], cx, Ui.dp(getContext(), 29), textPaint);

            smallPaint.setTextAlign(Paint.Align.CENTER);
            smallPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            smallPaint.setTextSize(Ui.sp(getContext(), 9.6f));
            smallPaint.setColor(isToday ? 0xE6FFFFFF : Ui.FAINT);
            canvas.drawText(date.format(DateTimeFormatter.ofPattern("M/d")), cx,
                    Ui.dp(getContext(), 46), smallPaint);
        }
        smallPaint.setTextAlign(Paint.Align.CENTER);
        smallPaint.setTextSize(Ui.sp(getContext(), 8));
        smallPaint.setColor(Ui.FAINT);
        canvas.drawText("节", gutter / 2f, Ui.dp(getContext(), 28), smallPaint);
        canvas.drawText("次", gutter / 2f, Ui.dp(getContext(), 42), smallPaint);
    }

    private void drawBlock(Canvas canvas, Course c, float left, float top, float right, float bottom) {
        int bg = Ui.COURSE_BG[c.color % Ui.COURSE_BG.length];
        int accent = Ui.COURSE_ACCENT[c.color % Ui.COURSE_ACCENT.length];
        int txt = Ui.COURSE_TEXT[c.color % Ui.COURSE_TEXT.length];
        blockPaint.setStyle(Paint.Style.FILL);
        blockPaint.setColor(bg);
        rect.set(left, top, right, bottom);
        canvas.drawRoundRect(rect, Ui.dp(getContext(), 8), Ui.dp(getContext(), 8), blockPaint);

        accentPaint.setColor(accent);
        rect.set(left + Ui.dp(getContext(), 1.2f), top + Ui.dp(getContext(), 8),
                left + Ui.dp(getContext(), 3.9f), bottom - Ui.dp(getContext(), 8));
        canvas.drawRoundRect(rect, Ui.dp(getContext(), 2), Ui.dp(getContext(), 2), accentPaint);

        float padL = Ui.dp(getContext(), 5.5f);
        float padR = Ui.dp(getContext(), 2.5f);
        float contentW = Math.max(1, right - left - padL - padR);
        titlePaint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        titlePaint.setTextSize(Ui.sp(getContext(), days >= 7 ? 9.8f : 11.2f));
        titlePaint.setColor(txt);
        String title = shortName(c.name);
        StaticLayout layout = StaticLayout.Builder.obtain(title, 0, title.length(), titlePaint, (int) contentW)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .setMaxLines(bottom - top > Ui.dp(getContext(), 72) ? 3 : 2)
                .setEllipsize(TextUtils.TruncateAt.END)
                .setLineSpacing(0, 0.96f)
                .build();
        canvas.save();
        canvas.translate(left + padL, top + Ui.dp(getContext(), 5));
        canvas.clipRect(0, 0, contentW + 1, bottom - top - Ui.dp(getContext(), 6));
        layout.draw(canvas);
        canvas.restore();

        float height = bottom - top;
        smallPaint.setTextAlign(Paint.Align.LEFT);
        smallPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        smallPaint.setColor(Ui.alpha(txt, 0.78f));
        smallPaint.setTextSize(Ui.sp(getContext(), 8.8f));
        if (height > Ui.dp(getContext(), 44) && c.location != null && !c.location.isEmpty()) {
            String room = shortRoom(c.location);
            CharSequence ell = TextUtils.ellipsize(room, smallPaint, contentW, TextUtils.TruncateAt.END);
            canvas.drawText(ell.toString(), left + padL, bottom - Ui.dp(getContext(), 6), smallPaint);
        } else if (height > Ui.dp(getContext(), 66)) {
            CharSequence ell = TextUtils.ellipsize(c.weeksText(), smallPaint, contentW, TextUtils.TruncateAt.END);
            canvas.drawText(ell.toString(), left + padL, bottom - Ui.dp(getContext(), 6), smallPaint);
        }
    }

    public static String shortName(String name) {
        if (name == null) return "";
        String n = name;
        if (n.contains("毛泽东思想和中国特色社会主义理论体系概论")) return "毛概";
        if (n.contains("习近平新时代中国特色社会主义思想概论")) return "习概";
        if (n.contains("思想道德与法治")) return "思修";
        if (n.contains("数据结构与算法")) return "数据结构";
        if (n.contains("数字电路与逻辑设计")) return "数字电路";
        if (n.contains("大学物理")) return n.replace("大学物理", "大物").replace("（", "(").replace("）", ")");
        if (n.contains("大学英语")) return n.replace("大学英语", "大英");
        if (n.contains("高等数学")) return n.replace("高等数学", "高数");
        if (n.contains("线性代数")) return "线代";
        if (n.contains("离散结构")) return "离散";
        if (n.contains("数据库系统")) return "数据库";
        if (n.contains("桥牌基础")) return "桥牌";
        if (n.contains("劳动教育")) return "劳动";
        if (n.contains("武术俱乐部")) return "武术";
        if (n.length() > 10) return n.substring(0, 9) + "…";
        return n;
    }

    private String shortRoom(String location) {
        if (location == null) return "";
        String s = location;
        if (s.startsWith("东肖校区")) s = s.substring(4).trim();
        if (s.length() > 10) s = s.substring(0, 9) + "…";
        return s;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) return true;
        if (event.getAction() == MotionEvent.ACTION_UP) {
            for (int i = hits.size() - 1; i >= 0; i--) {
                Hit h = hits.get(i);
                if (h.rect.contains(event.getX(), event.getY())) {
                    performClick();
                    if (listener != null) listener.onCourseClick(h.course);
                    return true;
                }
            }
            performClick();
        }
        return true;
    }

    private static class Hit {
        final RectF rect;
        final Course course;

        Hit(float l, float t, float r, float b, Course c) {
            rect = new RectF(l, t, r, b);
            course = c;
        }
    }
}
