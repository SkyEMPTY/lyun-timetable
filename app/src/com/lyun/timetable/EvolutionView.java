package com.lyun.timetable;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Original canvas artwork for the evolution mini-game. */
public class EvolutionView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();
    private final long started = System.currentTimeMillis();
    private int era;
    private long pulseUntil;

    public EvolutionView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    public void setEra(int era) {
        int next = Math.max(0, Math.min(9, era));
        if (this.era == next) return;
        this.era = next;
        animate().scaleX(0.92f).scaleY(0.92f).setDuration(120)
                .withEndAction(() -> animate().scaleX(1f).scaleY(1f)
                        .setDuration(260).start()).start();
        invalidate();
    }

    public void pulse() {
        pulseUntil = System.currentTimeMillis() + 260;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(width, Ui.dp(getContext(), 220));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        long now = System.currentTimeMillis();
        float t = (now - started) / 1000f;
        float pulse = 1f + 0.025f * (float) Math.sin(t * 2.2);
        if (now < pulseUntil) pulse += 0.08f;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float unit = Math.min(getWidth(), getHeight()) / 220f;

        glow.setColor(0x223D7BFF);
        canvas.drawCircle(cx, cy, 86 * unit * pulse, glow);

        paint.setStyle(Paint.Style.FILL);
        switch (era) {
            case 0:
                drawCell(canvas, cx, cy, unit * pulse, t);
                break;
            case 1:
                drawCluster(canvas, cx, cy, unit * pulse);
                break;
            case 2:
                drawFish(canvas, cx, cy, unit * pulse);
                break;
            case 3:
                drawAmphibian(canvas, cx, cy, unit * pulse);
                break;
            case 4:
                drawReptile(canvas, cx, cy, unit * pulse);
                break;
            case 5:
                drawMammal(canvas, cx, cy, unit * pulse);
                break;
            case 6:
                drawPrimate(canvas, cx, cy, unit * pulse);
                break;
            case 7:
                drawHuman(canvas, cx, cy, unit * pulse);
                break;
            case 8:
                drawCivilization(canvas, cx, cy, unit * pulse);
                break;
            default:
                drawSingularity(canvas, cx, cy, unit * pulse, t);
                break;
        }
        postInvalidateOnAnimation();
    }

    private void drawCell(Canvas canvas, float cx, float cy, float u, float t) {
        paint.setColor(0xFF6E9BFF);
        canvas.drawCircle(cx, cy, 58 * u, paint);
        paint.setColor(0xFFDDEAFF);
        canvas.drawCircle(cx, cy, 42 * u, paint);
        paint.setColor(0xFF2F5FD0);
        canvas.drawCircle(cx + 8 * u, cy - 5 * u, 15 * u, paint);
        paint.setColor(0xFF9FC1FF);
        for (int i = 0; i < 5; i++) {
            float a = (float) (t * 0.45 + i * 1.25);
            canvas.drawCircle(cx + (float) Math.cos(a) * 26 * u,
                    cy + (float) Math.sin(a) * 22 * u, 5 * u, paint);
        }
    }

    private void drawCluster(Canvas canvas, float cx, float cy, float u) {
        paint.setColor(0xFF6E9BFF);
        int[][] cells = {{0, 0}, {-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, 1}};
        for (int[] c : cells) {
            canvas.drawCircle(cx + c[0] * 34 * u, cy + c[1] * 30 * u, 24 * u, paint);
        }
        paint.setColor(0xFFDDEAFF);
        for (int[] c : cells) {
            canvas.drawCircle(cx + c[0] * 34 * u, cy + c[1] * 30 * u, 11 * u, paint);
        }
    }

    private void drawFish(Canvas canvas, float cx, float cy, float u) {
        paint.setColor(0xFF4B8DE8);
        rect.set(cx - 66 * u, cy - 34 * u, cx + 48 * u, cy + 34 * u);
        canvas.drawOval(rect, paint);
        path.reset();
        path.moveTo(cx + 40 * u, cy);
        path.lineTo(cx + 78 * u, cy - 30 * u);
        path.lineTo(cx + 78 * u, cy + 30 * u);
        path.close();
        canvas.drawPath(path, paint);
        paint.setColor(0xFFFFFFFF);
        canvas.drawCircle(cx - 38 * u, cy - 9 * u, 7 * u, paint);
        paint.setColor(0xFF173A72);
        canvas.drawCircle(cx - 38 * u, cy - 9 * u, 3 * u, paint);
    }

    private void drawAmphibian(Canvas canvas, float cx, float cy, float u) {
        paint.setColor(0xFF5BAE72);
        rect.set(cx - 52 * u, cy - 28 * u, cx + 42 * u, cy + 26 * u);
        canvas.drawOval(rect, paint);
        canvas.drawCircle(cx - 44 * u, cy - 34 * u, 11 * u, paint);
        canvas.drawCircle(cx - 22 * u, cy - 38 * u, 11 * u, paint);
        paint.setColor(0xFF2F6B44);
        canvas.drawCircle(cx - 44 * u, cy - 34 * u, 4 * u, paint);
        canvas.drawCircle(cx - 22 * u, cy - 38 * u, 4 * u, paint);
        paint.setColor(0xFF7ED095);
        rect.set(cx - 48 * u, cy + 14 * u, cx - 18 * u, cy + 32 * u);
        canvas.drawOval(rect, paint);
        rect.set(cx + 4 * u, cy + 14 * u, cx + 34 * u, cy + 32 * u);
        canvas.drawOval(rect, paint);
    }

    private void drawReptile(Canvas canvas, float cx, float cy, float u) {
        paint.setColor(0xFF5A9B58);
        rect.set(cx - 58 * u, cy - 20 * u, cx + 34 * u, cy + 22 * u);
        canvas.drawOval(rect, paint);
        canvas.drawCircle(cx + 42 * u, cy - 16 * u, 17 * u, paint);
        paint.setColor(0xFF2C5D32);
        canvas.drawCircle(cx + 48 * u, cy - 20 * u, 4 * u, paint);
        path.reset();
        path.moveTo(cx - 54 * u, cy + 5 * u);
        path.lineTo(cx - 92 * u, cy + 28 * u);
        path.lineTo(cx - 50 * u, cy + 22 * u);
        path.close();
        canvas.drawPath(path, paint);
        paint.setColor(0xFF7FC57C);
        for (int i = 0; i < 4; i++) {
            canvas.drawRect(cx - 42 * u + i * 20 * u, cy + 17 * u,
                    cx - 32 * u + i * 20 * u, cy + 34 * u, paint);
        }
    }

    private void drawMammal(Canvas canvas, float cx, float cy, float u) {
        paint.setColor(0xFFC58A5A);
        rect.set(cx - 54 * u, cy - 22 * u, cx + 38 * u, cy + 18 * u);
        canvas.drawOval(rect, paint);
        canvas.drawCircle(cx + 45 * u, cy - 24 * u, 21 * u, paint);
        paint.setColor(0xFF7A4B2B);
        canvas.drawCircle(cx + 55 * u, cy - 28 * u, 4 * u, paint);
        canvas.drawRect(cx - 42 * u, cy + 8 * u, cx - 30 * u, cy + 42 * u, paint);
        canvas.drawRect(cx + 14 * u, cy + 8 * u, cx + 26 * u, cy + 42 * u, paint);
    }

    private void drawPrimate(Canvas canvas, float cx, float cy, float u) {
        paint.setColor(0xFF8C6546);
        canvas.drawCircle(cx, cy - 30 * u, 34 * u, paint);
        rect.set(cx - 40 * u, cy + 2 * u, cx + 40 * u, cy + 54 * u);
        canvas.drawOval(rect, paint);
        paint.setColor(0xFFD7A87A);
        canvas.drawCircle(cx, cy - 24 * u, 21 * u, paint);
        paint.setColor(0xFF5B3B27);
        canvas.drawCircle(cx - 8 * u, cy - 28 * u, 3 * u, paint);
        canvas.drawCircle(cx + 8 * u, cy - 28 * u, 3 * u, paint);
        canvas.drawRect(cx - 58 * u, cy + 6 * u, cx - 38 * u, cy + 48 * u, paint);
        canvas.drawRect(cx + 38 * u, cy + 6 * u, cx + 58 * u, cy + 48 * u, paint);
    }

    private void drawHuman(Canvas canvas, float cx, float cy, float u) {
        paint.setColor(0xFF3D5C8F);
        canvas.drawCircle(cx, cy - 50 * u, 21 * u, paint);
        rect.set(cx - 24 * u, cy - 28 * u, cx + 24 * u, cy + 26 * u);
        canvas.drawRoundRect(rect, 14 * u, 14 * u, paint);
        canvas.drawRect(cx - 42 * u, cy - 22 * u, cx - 25 * u, cy + 18 * u, paint);
        canvas.drawRect(cx + 25 * u, cy - 22 * u, cx + 42 * u, cy + 18 * u, paint);
        canvas.drawRect(cx - 18 * u, cy + 22 * u, cx - 4 * u, cy + 66 * u, paint);
        canvas.drawRect(cx + 4 * u, cy + 22 * u, cx + 18 * u, cy + 66 * u, paint);
        paint.setColor(0xFF9EC2FF);
        canvas.drawCircle(cx, cy - 8 * u, 8 * u, paint);
    }

    private void drawCivilization(Canvas canvas, float cx, float cy, float u) {
        paint.setColor(0xFF6D83A8);
        int[] heights = {58, 86, 70, 104, 78};
        for (int i = 0; i < heights.length; i++) {
            float left = cx - 95 * u + i * 40 * u;
            float top = cy + 54 * u - heights[i] * u;
            canvas.drawRect(left, top, left + 28 * u, cy + 54 * u, paint);
            paint.setColor(0xFFBFD4FF);
            for (int r = 0; r < 3; r++) {
                canvas.drawRect(left + 6 * u, top + 12 * u + r * 16 * u,
                        left + 12 * u, top + 18 * u + r * 16 * u, paint);
            }
            paint.setColor(0xFF6D83A8);
        }
        paint.setColor(0xFF3D7BFF);
        canvas.drawCircle(cx, cy - 60 * u, 9 * u, paint);
    }

    private void drawSingularity(Canvas canvas, float cx, float cy, float u, float t) {
        paint.setColor(0xFF3D7BFF);
        canvas.drawCircle(cx, cy, 38 * u, paint);
        paint.setColor(0xFFFFFFFF);
        canvas.drawCircle(cx, cy, 18 * u, paint);
        paint.setColor(0xFF9EC2FF);
        for (int i = 0; i < 12; i++) {
            float a = (float) (t * 0.7 + i * Math.PI / 6);
            float r = 62 * u;
            canvas.drawCircle(cx + (float) Math.cos(a) * r,
                    cy + (float) Math.sin(a) * r, 4 * u, paint);
        }
    }
}
