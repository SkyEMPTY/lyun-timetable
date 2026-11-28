package com.lyun.timetable;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import java.util.Random;

/** Small animated conveyor belt for the paperclip factory. */
public class PaperclipFactoryView extends View {

    private final Paint beltPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rollerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint clipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Random random = new Random();
    private final long started = System.currentTimeMillis();
    private double rate;
    private long boostUntil;
    private long lastPulse;
    private boolean overdrive;

    public PaperclipFactoryView(Context context) {
        super(context);
        clipPaint.setTextAlign(Paint.Align.CENTER);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public void setRate(double rate) {
        this.rate = Math.max(0, rate);
        invalidate();
    }

    public void pulse() {
        boostUntil = System.currentTimeMillis() + 900;
        lastPulse = System.currentTimeMillis();
        invalidate();
    }

    public void setOverdrive(boolean overdrive) {
        if (this.overdrive == overdrive) return;
        this.overdrive = overdrive;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = Ui.dp(getContext(), 62);
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        long now = System.currentTimeMillis();
        boolean boosting = overdrive || now < boostUntil;
        float w = getWidth();
        float h = getHeight();
        float left = Ui.dp(getContext(), 6);
        float right = w - Ui.dp(getContext(), 6);
        float beltTop = h * 0.56f;
        float beltH = Ui.dp(getContext(), 22);
        float radius = beltH / 2f;

        beltPaint.setColor(boosting ? 0xFF294C9A : 0xFF3D4A5E);
        rect.set(left, beltTop, right, beltTop + beltH);
        canvas.drawRoundRect(rect, radius, radius, beltPaint);

        rollerPaint.setColor(0xFF98A7BD);
        for (int i = 0; i < 7; i++) {
            float x = left + (right - left) * (i + 0.5f) / 7f;
            canvas.drawCircle(x, beltTop + beltH / 2f, Ui.dp(getContext(), 3.2f), rollerPaint);
        }

        rollerPaint.setColor(0xFF6F7F97);
        float stripeOffset = ((now - started) / 20f) % Ui.dp(getContext(), 30);
        for (int i = 0; i < 12; i++) {
            float x = left + (right - left) * i / 12f + stripeOffset;
            if (x > right) x -= (right - left);
            canvas.drawRect(x, beltTop + beltH - Ui.dp(getContext(), 4), x + Ui.dp(getContext(), 9),
                    beltTop + beltH - Ui.dp(getContext(), 1), rollerPaint);
        }

        float baseSpeed = 0.000035f * (float) Math.min(14, 1 + Math.log10(1 + rate));
        if (boosting) baseSpeed *= 3.2f;

        clipPaint.setColor(boosting ? 0xFFFFD166 : 0xFFFFFFFF);
        clipPaint.setTextSize(Ui.dp(getContext(), boosting ? 25 : 22));
        int count = boosting ? 6 : 4;
        for (int i = 0; i < count; i++) {
            float phase = (now - started) * baseSpeed + i / (float) count;
            phase = phase % 1f;
            float x = left + phase * (right - left);
            float y = beltTop - Ui.dp(getContext(), 2) - (i % 2) * Ui.dp(getContext(), 2);
            canvas.drawText("📎", x, y, clipPaint);
        }

        if (boosting) {
            clipPaint.setColor(0xFFFFD166);
            clipPaint.setTextSize(Ui.dp(getContext(), 10));
            canvas.drawText("×5", left + Ui.dp(getContext(), 10), Ui.dp(getContext(), 16), clipPaint);
        }

        postInvalidateOnAnimation();
    }
}
