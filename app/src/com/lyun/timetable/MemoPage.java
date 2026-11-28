package com.lyun.timetable;

import android.app.AlertDialog;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class MemoPage extends FrameLayout {

    private final MainActivity host;
    private final Store store;
    private final LinearLayout list;
    private final LinearLayout header;
    private final TextView subtitle;
    private final ScrollView scroll;
    private final LinearLayout empty;

    public MemoPage(MainActivity host) {
        super(host);
        this.host = host;
        this.store = host.store;
        setBackgroundColor(Ui.BG);

        LinearLayout root = new LinearLayout(host);
        root.setOrientation(LinearLayout.VERTICAL);
        addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        header = new LinearLayout(host);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(Ui.dp(host, 20), Ui.dp(host, 16), Ui.dp(host, 20), Ui.dp(host, 12));
        header.setBackground(Ui.gradient(0xFFEFF4FF, 0xFFF7F9FE, 0));
        root.addView(header);

        LinearLayout titleCol = new LinearLayout(host);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        header.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        titleCol.addView(Ui.title(host, "备忘", 24));
        subtitle = Ui.text(host, "", 10.8f, Ui.MUTED, false);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(host, 5);
        titleCol.addView(subtitle, slp);

        View add = new IconView(host, IconView.Kind.PLUS, Ui.PRIMARY);
        add.setBackground(Ui.ripple(Ui.PRIMARY_SOFT, 99, 0x30356DF3));
        add.setPadding(Ui.dp(host, 9), Ui.dp(host, 9), Ui.dp(host, 9), Ui.dp(host, 9));
        add.setClickable(true);
        add.setOnClickListener(v -> host.openAddMemo());
        header.addView(add, new LinearLayout.LayoutParams(Ui.dp(host, 40), Ui.dp(host, 40)));

        FrameLayout body = new FrameLayout(host);
        root.addView(body, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        scroll = new ScrollView(host);
        scroll.setClipToPadding(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setPadding(Ui.dp(host, 14), Ui.dp(host, 4), Ui.dp(host, 14), Ui.dp(host, 22));
        body.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        list = new LinearLayout(host);
        list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        empty = buildEmpty();
        body.addView(empty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        refresh();
    }

    public void setEmbedded(boolean embedded) {
        header.setVisibility(embedded ? View.GONE : View.VISIBLE);
    }

    private LinearLayout buildEmpty() {
        LinearLayout box = new LinearLayout(host);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(Ui.dp(host, 30), 0, Ui.dp(host, 30), Ui.dp(host, 50));

        FrameLayout iconWrap = new FrameLayout(host);
        iconWrap.setBackground(Ui.round(Ui.PRIMARY_SOFT, 99));
        IconView icon = new IconView(host, IconView.Kind.NOTE, Ui.PRIMARY);
        icon.setPadding(Ui.dp(host, 24), Ui.dp(host, 24), Ui.dp(host, 24), Ui.dp(host, 24));
        iconWrap.addView(icon, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        box.addView(iconWrap, new LinearLayout.LayoutParams(Ui.dp(host, 96), Ui.dp(host, 96)));

        TextView title = Ui.title(host, "还没有备忘", 20);
        title.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(host, 16);
        box.addView(title, tlp);

        TextView desc = Ui.text(host, "记录临时事项，自定义通知时间\n到点后用系统通知提醒你", 12, Ui.MUTED, false);
        desc.setGravity(Gravity.CENTER);
        desc.setLineSpacing(Ui.dp(host, 4), 1f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.topMargin = Ui.dp(host, 9);
        box.addView(desc, dlp);

        TextView add = Ui.text(host, "添加备忘", 13.5f, 0xFFFFFFFF, true);
        add.setGravity(Gravity.CENTER);
        add.setBackground(Ui.ripple(Ui.PRIMARY, Ui.dp(host, 14), 0x40FFFFFF));
        add.setOnClickListener(v -> host.openAddMemo());
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                Ui.dp(host, 160), Ui.dp(host, 46));
        alp.topMargin = Ui.dp(host, 20);
        box.addView(add, alp);
        return box;
    }

    public void refresh() {
        int total = store.memos.size();
        int upcoming = 0;
        for (Memo m : store.memos) if (m.isUpcoming()) upcoming++;
        subtitle.setText(total == 0 ? "暂无备忘" : total + " 条备忘 · " + upcoming + " 个待提醒");
        list.removeAllViews();
        boolean has = !store.memos.isEmpty();
        scroll.setVisibility(has ? View.VISIBLE : View.GONE);
        empty.setVisibility(has ? View.GONE : View.VISIBLE);
        if (!has) return;

        for (Memo memo : store.memos) {
            list.addView(buildCard(memo));
        }
        View tail = new View(host);
        tail.setLayoutParams(new LinearLayout.LayoutParams(1, Ui.dp(host, 6)));
        list.addView(tail);
    }

    private View buildCard(Memo memo) {
        boolean hasReminder = memo.hasReminder();
        LocalDateTime dt = hasReminder ? memo.dateTime() : null;
        LinearLayout card = new LinearLayout(host);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(Ui.ripple(Ui.SURFACE, Ui.dp(host, 18), 0x12356DF3));
        card.setPadding(Ui.dp(host, 13), Ui.dp(host, 12), Ui.dp(host, 13), Ui.dp(host, 12));
        card.setElevation(Ui.dp(host, 0.8f));
        card.setClickable(true);
        card.setAlpha(memo.done ? 0.55f : 1f);
        card.setOnClickListener(v -> EditMemoActivity.start(host, memo.id));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = Ui.dp(host, 10);
        card.setLayoutParams(clp);

        LinearLayout dateBox = new LinearLayout(host);
        dateBox.setOrientation(LinearLayout.VERTICAL);
        dateBox.setGravity(Gravity.CENTER);
        dateBox.setBackground(Ui.round(Ui.COURSE_BG[memo.color % Ui.COURSE_BG.length], Ui.dp(host, 14)));
        int textColor = Ui.COURSE_TEXT[memo.color % Ui.COURSE_TEXT.length];
        TextView month = Ui.text(host, hasReminder ? dt.getMonthValue() + "月" : "普通",
                9.5f, textColor, true);
        month.setGravity(Gravity.CENTER);
        dateBox.addView(month);
        TextView day = Ui.text(host, hasReminder ? String.valueOf(dt.getDayOfMonth()) : "—",
                21, textColor, true);
        day.setGravity(Gravity.CENTER);
        day.setTypeface(android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.BOLD));
        dateBox.addView(day);
        TextView weekday = Ui.text(host,
                hasReminder ? dt.format(DateTimeFormatter.ofPattern("EEE", Locale.CHINA)) : "备忘",
                8.5f, textColor, false);
        weekday.setGravity(Gravity.CENTER);
        dateBox.addView(weekday);
        card.addView(dateBox, new LinearLayout.LayoutParams(Ui.dp(host, 54), Ui.dp(host, 66)));

        LinearLayout col = new LinearLayout(host);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        colp.leftMargin = Ui.dp(host, 12);
        card.addView(col, colp);

        TextView title = Ui.text(host, memo.title, 15.5f, Ui.TEXT, true);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if (memo.done) title.getPaint().setFlags(Paint.STRIKE_THRU_TEXT_FLAG);
        col.addView(title);

        if (memo.note != null && !memo.note.trim().isEmpty()) {
            TextView note = Ui.text(host, memo.note, 11.2f, Ui.MUTED, false);
            note.setMaxLines(1);
            note.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            nlp.topMargin = Ui.dp(host, 4);
            col.addView(note, nlp);
        }

        LinearLayout timeRow = new LinearLayout(host);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        timeRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams trlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trlp.topMargin = Ui.dp(host, 7);
        col.addView(timeRow, trlp);
        IconView clock = new IconView(host,
                hasReminder ? IconView.Kind.CLOCK : IconView.Kind.NOTE,
                memo.done ? Ui.FAINT : Ui.PRIMARY);
        timeRow.addView(clock, new LinearLayout.LayoutParams(Ui.dp(host, 13), Ui.dp(host, 13)));
        TextView time = Ui.text(host, hasReminder ? memo.dateTimeText() : "无提醒时间", 10.5f,
                memo.done ? Ui.FAINT : Ui.TEXT_SOFT, false);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = Ui.dp(host, 5);
        timeRow.addView(time, tlp);

        int priorityColor;
        int priorityBg;
        if (memo.priority == 3) {
            priorityColor = Ui.RED;
            priorityBg = Ui.RED_SOFT;
        } else if (memo.priority == 2) {
            priorityColor = 0xFFC27803;
            priorityBg = 0xFFFFF1D6;
        } else if (memo.priority == 0) {
            priorityColor = Ui.MUTED;
            priorityBg = 0xFFF1F4F9;
        } else {
            priorityColor = Ui.PRIMARY;
            priorityBg = Ui.PRIMARY_SOFT;
        }
        TextView priority = Ui.pill(host, memo.priorityLabel(), priorityColor, priorityBg, 9.5f);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.leftMargin = Ui.dp(host, 8);
        timeRow.addView(priority, plp);

        if (memo.done) {
            TextView done = Ui.pill(host, "已完成", Ui.GREEN, Ui.GREEN_SOFT, 9.5f);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.leftMargin = Ui.dp(host, 6);
            timeRow.addView(done, dlp);
        }

        TextView created = Ui.text(host,
                "创建于 " + memo.createdText(), 9.4f, Ui.FAINT, false);
        LinearLayout.LayoutParams crlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        crlp.topMargin = Ui.dp(host, 5);
        col.addView(created, crlp);

        FrameLayout check = new FrameLayout(host);
        boolean done = memo.done;
        check.setBackground(Ui.ripple(done ? Ui.GREEN_SOFT : 0xFFF4F7FD, 99, 0x20356DF3));
        check.setClickable(true);
        check.setOnClickListener(v -> {
            if (memo.done) {
                memo.done = false;
                store.addOrUpdateMemo(memo);
                MemoScheduler.scheduleAll(host);
                host.refreshAll();
                Ui.toast(host, "已恢复备忘");
                return;
            }
            new AlertDialog.Builder(host)
                    .setTitle("确认完成这条备忘？")
                    .setMessage("完成后可以选择自动删除，或者只标记完成保留在列表。")
                    .setNegativeButton("取消", null)
                    .setNeutralButton("仅标记完成", (d, w) -> {
                        memo.done = true;
                        store.addOrUpdateMemo(memo);
                        MemoScheduler.scheduleAll(host);
                        host.refreshAll();
                        Ui.toast(host, "已标记完成，相关提醒已取消");
                    })
                    .setPositiveButton("完成并删除", (d, w) -> {
                        store.deleteMemo(memo.id);
                        MemoScheduler.scheduleAll(host);
                        host.refreshAll();
                        Ui.toast(host, "已完成并删除");
                    })
                    .show();
        });
        IconView checkIcon = new IconView(host, IconView.Kind.CHECK, done ? Ui.GREEN : Ui.FAINT);
        checkIcon.setStroke(2.1f);
        FrameLayout.LayoutParams cip = new FrameLayout.LayoutParams(
                Ui.dp(host, 17), Ui.dp(host, 17));
        cip.gravity = Gravity.CENTER;
        check.addView(checkIcon, cip);
        LinearLayout.LayoutParams chlp = new LinearLayout.LayoutParams(Ui.dp(host, 38), Ui.dp(host, 38));
        chlp.leftMargin = Ui.dp(host, 6);
        card.addView(check, chlp);
        return card;
    }
}
