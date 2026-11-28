package com.lyun.timetable;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** A simple stylized wooden fish, drawn locally without image assets. */
public class WoodenFishView extends View {

    private final Paint body = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dark = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint highlight = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mallet = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public WoodenFishView(Context context) {
        super(context);
        setClickable(true);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float cx = w / 2f;
        float cy = h / 2f + h * 0.03f;
        float r = Math.min(w, h) * 0.34f;

        // Mallet
        mallet.setColor(0xFF8D5C32);
        mallet.setStrokeWidth(Ui.dp(getContext(), 10));
        mallet.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(cx + r * 0.85f, cy - r * 1.05f,
                cx + r * 1.45f, cy - r * 0.28f, mallet);
        mallet.setColor(0xFFC58A52);
        canvas.drawCircle(cx + r * 0.85f, cy - r * 1.05f,
                Ui.dp(getContext(), 9), mallet);

        // Fish body
        body.setShader(new RadialGradient(cx - r * 0.28f, cy - r * 0.34f, r * 1.7f,
                new int[]{0xFFD79B62, 0xFFB87942, 0xFF7D4A24},
                new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
        rect.set(cx - r, cy - r * 0.78f, cx + r, cy + r * 0.82f);
        canvas.drawOval(rect, body);
        body.setShader(null);

        // Rim
        dark.setStyle(Paint.Style.STROKE);
        dark.setStrokeWidth(Ui.dp(getContext(), 3));
        dark.setColor(0x663B2412);
        canvas.drawOval(rect, dark);
        dark.setStyle(Paint.Style.FILL);

        // Slit / mouth
        Path slit = new Path();
        slit.moveTo(cx - r * 0.62f, cy + r * 0.05f);
        slit.cubicTo(cx - r * 0.28f, cy + r * 0.25f, cx + r * 0.35f, cy + r * 0.22f,
                cx + r * 0.66f, cy + r * 0.02f);
        slit.cubicTo(cx + r * 0.25f, cy + r * 0.52f, cx - r * 0.28f, cy + r * 0.48f,
                cx - r * 0.62f, cy + r * 0.05f);
        dark.setColor(0xFF4A2A15);
        canvas.drawPath(slit, dark);

        // Little carved eye / highlight
        highlight.setColor(0x66FFF1D8);
        canvas.drawCircle(cx - r * 0.5f, cy - r * 0.35f, Ui.dp(getContext(), 7), highlight);
        highlight.setStyle(Paint.Style.STROKE);
        highlight.setStrokeWidth(Ui.dp(getContext(), 4));
        highlight.setColor(0x55FFF1D8);
        canvas.drawArc(new RectF(cx - r * 0.72f, cy - r * 0.58f, cx + r * 0.22f, cy + r * 0.12f),
                200f, 80f, false, highlight);
        highlight.setStyle(Paint.Style.FILL);
    }
}
