package com.lyun.timetable;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Small animated clock face for the time clicker game. */
public class TimeClickerView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hand = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final long started = System.currentTimeMillis();
    private long pulseUntil;

    public TimeClickerView(Context context) {
        super(context);
        hand.setStrokeCap(Paint.Cap.ROUND);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public void pulse() {
        pulseUntil = System.currentTimeMillis() + 280;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), Ui.dp(getContext(), 185));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        long now = System.currentTimeMillis();
        float t = (now - started) / 1000f;
        float pulse = 1f + 0.02f * (float) Math.sin(t * 2.4);
        if (now < pulseUntil) pulse += 0.07f;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float r = Math.min(getWidth(), getHeight()) * 0.34f * pulse;

        paint.setColor(0x223E7BFF);
        canvas.drawCircle(cx, cy, r * 1.28f, paint);
        paint.setColor(0xFFF2F6FF);
        canvas.drawCircle(cx, cy, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.dp(getContext(), 5));
        paint.setColor(0xFF3E7BFF);
        canvas.drawCircle(cx, cy, r, paint);
        paint.setStyle(Paint.Style.FILL);

        paint.setColor(0xFF8EA7C9);
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12;
            float x = cx + (float) Math.cos(a) * r * 0.82f;
            float y = cy + (float) Math.sin(a) * r * 0.82f;
            canvas.drawCircle(x, y, Ui.dp(getContext(), i % 3 == 0 ? 2.6f : 1.6f), paint);
        }

        hand.setColor(0xFF1F3A6E);
        hand.setStrokeWidth(Ui.dp(getContext(), 5));
        double minute = Math.PI * 2 * ((now / 1000 % 3600) / 3600.0) - Math.PI / 2;
        canvas.drawLine(cx, cy, cx + (float) Math.cos(minute) * r * 0.62f,
                cy + (float) Math.sin(minute) * r * 0.62f, hand);
        hand.setStrokeWidth(Ui.dp(getContext(), 4));
        double hour = Math.PI * 2 * ((now / 1000 % 43200) / 43200.0) - Math.PI / 2;
        canvas.drawLine(cx, cy, cx + (float) Math.cos(hour) * r * 0.42f,
                cy + (float) Math.sin(hour) * r * 0.42f, hand);
        hand.setColor(0xFFE05757);
        hand.setStrokeWidth(Ui.dp(getContext(), 2.5f));
        double second = Math.PI * 2 * (now % 60000) / 60000.0 - Math.PI / 2;
        canvas.drawLine(cx, cy, cx + (float) Math.cos(second) * r * 0.70f,
                cy + (float) Math.sin(second) * r * 0.70f, hand);

        paint.setColor(0xFF3E7BFF);
        canvas.drawCircle(cx, cy, Ui.dp(getContext(), 5), paint);
        postInvalidateOnAnimation();
    }
}
