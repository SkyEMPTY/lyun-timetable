package com.lyun.timetable;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

/** Non-interactive blue edge glow used while overdrive is active. */
public class OverdriveGlowView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean active;
    private long flashUntil;

    public OverdriveGlowView(Context context) {
        super(context);
        setClickable(false);
        setFocusable(false);
    }

    public void setActive(boolean active) {
        if (this.active == active) {
            if (active) invalidate();
            return;
        }
        this.active = active;
        invalidate();
    }

    public void flash() {
        flashUntil = System.currentTimeMillis() + 650;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        long now = System.currentTimeMillis();
        boolean show = active || now < flashUntil;
        if (!show) return;
        float pulse = 0.55f + 0.45f * (float) Math.sin(now / 180.0);
        float w = getWidth();
        float h = getHeight();
        int alpha = (int) (70 * pulse);
        paint.setShader(new LinearGradient(0, 0, 0, h * 0.24f,
                new int[]{0xAA3D7BFF, 0x003D7BFF}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h * 0.24f, paint);
        paint.setShader(new LinearGradient(0, h, 0, h * 0.76f,
                new int[]{0xAA3D7BFF, 0x003D7BFF}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, h * 0.76f, w, h, paint);
        paint.setShader(null);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Ui.dp(getContext(), 3));
        paint.setColor(Color.argb(alpha, 90, 160, 255));
        canvas.drawRect(Ui.dp(getContext(), 2), Ui.dp(getContext(), 2),
                w - Ui.dp(getContext(), 2), h - Ui.dp(getContext(), 2), paint);
        paint.setStyle(Paint.Style.FILL);

        paint.setColor(Color.argb((int) (alpha * 0.9), 170, 210, 255));
        for (int i = 0; i < 6; i++) {
            float x = w * (i + 0.5f) / 6f;
            float len = Ui.dp(getContext(), 10 + (i % 3) * 6);
            canvas.drawRect(x, Ui.dp(getContext(), 6), x + Ui.dp(getContext(), 1.5f),
                    Ui.dp(getContext(), 6) + len, paint);
            canvas.drawRect(x, h - Ui.dp(getContext(), 6) - len,
                    x + Ui.dp(getContext(), 1.5f), h - Ui.dp(getContext(), 6), paint);
        }
        postInvalidateOnAnimation();
    }
}
