package com.lyun.timetable;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Simple circular progress ring for the daily Pomodoro card. */
public class PomodoroRingView extends View {

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progress = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private float value = 0f;

    public PomodoroRingView(Context context) {
        super(context);
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeCap(Paint.Cap.ROUND);
        progress.setStyle(Paint.Style.STROKE);
        progress.setStrokeCap(Paint.Cap.ROUND);
        float density = context.getResources().getDisplayMetrics().density;
        track.setStrokeWidth(9 * density);
        progress.setStrokeWidth(9 * density);
        track.setColor(0x33FFFFFF);
        progress.setColor(0xFFFFB87A);
    }

    public void setProgress(float value) {
        this.value = Math.max(0f, Math.min(1f, value));
        invalidate();
    }

    public void setRingColor(int color) {
        progress.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float pad = progress.getStrokeWidth() / 2f + 1f;
        rect.set(pad, pad, getWidth() - pad, getHeight() - pad);
        canvas.drawArc(rect, -90f, 360f, false, track);
        if (value > 0.001f) {
            canvas.drawArc(rect, -90f, 360f * value, false, progress);
        }
    }
}
