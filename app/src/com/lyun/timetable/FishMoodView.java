package com.lyun.timetable;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Procedural facial overlays for the static DeepSeek skin. */
public class FishMoodView extends View {

    public static final int CALM = 0;
    public static final int HAPPY = 1;
    public static final int SAD = 2;
    public static final int ANGRY = 3;
    public static final int EXCITED = 4;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int mood;

    public FishMoodView(Context context) {
        super(context);
        setClickable(false);
        setFocusable(false);
        p.setStrokeWidth(Ui.dp(context, 3));
        p.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setMood(int mood) {
        this.mood = mood;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (mood == CALM) return;
        float w = getWidth();
        float h = getHeight();
        float eyeY = h * 0.54f;
        float leftX = w * 0.43f;
        float rightX = w * 0.76f;
        float mouthY = h * 0.62f;
        p.setStyle(Paint.Style.STROKE);
        if (mood == HAPPY) {
            p.setColor(0xFF17365D);
            c.drawArc(new RectF(leftX - 14, eyeY - 9, leftX + 14, eyeY + 10), 200, 140, false, p);
            c.drawArc(new RectF(rightX - 14, eyeY - 9, rightX + 14, eyeY + 10), 200, 140, false, p);
            c.drawArc(new RectF(w * 0.44f, mouthY - 4, w * 0.56f, mouthY + 18), 10, 160, false, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x55FF7BA9);
            c.drawCircle(w * 0.34f, mouthY - 6, 10, p);
            c.drawCircle(w * 0.66f, mouthY - 6, 10, p);
        } else if (mood == SAD) {
            p.setColor(0xFF17365D);
            c.drawLine(leftX - 14, eyeY - 8, leftX + 14, eyeY + 6, p);
            c.drawLine(rightX - 14, eyeY + 6, rightX + 14, eyeY - 8, p);
            c.drawArc(new RectF(w * 0.44f, mouthY + 2, w * 0.56f, mouthY + 16), 190, 160, false, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF6EC8FF);
            c.drawCircle(leftX, eyeY + 22, 7, p);
        } else if (mood == ANGRY) {
            p.setColor(0xFFB43A3A);
            c.drawLine(leftX - 18, eyeY - 22, leftX + 16, eyeY - 10, p);
            c.drawLine(rightX - 16, eyeY - 10, rightX + 18, eyeY - 22, p);
            p.setColor(0xFF17365D);
            c.drawArc(new RectF(w * 0.44f, mouthY + 8, w * 0.56f, mouthY + 20), 190, 160, false, p);
            c.drawLine(w * 0.72f, h * 0.23f, w * 0.77f, h * 0.28f, p);
            c.drawLine(w * 0.77f, h * 0.23f, w * 0.72f, h * 0.28f, p);
        } else if (mood == EXCITED) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFD34D);
            star(c, leftX, eyeY, 12);
            star(c, rightX, eyeY, 12);
            p.setColor(0xFFFF7BA9);
            c.drawCircle(w * 0.32f, mouthY - 10, 10, p);
            c.drawCircle(w * 0.68f, mouthY - 10, 10, p);
        }
    }

    private void star(Canvas c, float x, float y, float r) {
        android.graphics.Path path = new android.graphics.Path();
        for (int i = 0; i < 10; i++) {
            double a = Math.PI / 5 * i - Math.PI / 2;
            float rr = i % 2 == 0 ? r : r * 0.45f;
            float px = x + (float) Math.cos(a) * rr;
            float py = y + (float) Math.sin(a) * rr;
            if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
        }
        path.close();
        c.drawPath(path, p);
    }
}
