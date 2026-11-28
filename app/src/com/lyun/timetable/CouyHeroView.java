package com.lyun.timetable;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** Original pixel-fantasy battle scene for the native Couy game. */
public class CouyHeroView extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private long attackUntil;
    private int stage = 1;

    public CouyHeroView(Context context) {
        super(context);
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeWidth(Ui.dp(context, 2));
    }

    public void setStage(int stage) {
        this.stage = stage;
        invalidate();
    }

    public void attack() {
        attackUntil = System.currentTimeMillis() + 240;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), Ui.dp(getContext(), 190));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        long now = System.currentTimeMillis();
        boolean attacking = now < attackUntil;
        float w = getWidth();
        float h = getHeight();

        paint.setShader(new LinearGradient(0, 0, 0, h, 0xFF171B2B, 0xFF0B0D16,
                Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        paint.setColor(0x33A9C8FF);
        for (int i = 0; i < 26; i++) {
            float x = (i * 97 % 100) / 100f * w;
            float y = (i * 53 % 100) / 100f * h * 0.65f;
            canvas.drawCircle(x, y, i % 4 == 0 ? 1.6f : 0.9f, paint);
        }

        paint.setColor(0xFF202842);
        canvas.drawRect(0, h * 0.72f, w, h, paint);
        paint.setColor(0xFF2D3858);
        canvas.drawRect(0, h * 0.72f, w, h * 0.72f + Ui.dp(getContext(), 2), paint);

        float knightX = w * 0.27f;
        float ground = h * 0.72f;
        float bob = (float) Math.sin(now / 420.0) * Ui.dp(getContext(), 2);
        drawKnight(canvas, knightX, ground + bob, attacking);

        float monsterX = w * 0.70f;
        float monsterBob = (float) Math.sin(now / 360.0 + 1.5) * Ui.dp(getContext(), 3);
        drawMonster(canvas, monsterX, ground + monsterBob, attacking);

        if (attacking) {
            glow.setColor(0xFFFFD166);
            canvas.drawCircle(knightX + Ui.dp(getContext(), 34),
                    ground - Ui.dp(getContext(), 38), Ui.dp(getContext(), 28), glow);
        }
        postInvalidateOnAnimation();
    }

    private void drawKnight(Canvas canvas, float x, float ground, boolean attacking) {
        float u = Ui.dp(getContext(), 1);
        paint.setColor(0xFF0A0C14);
        canvas.drawOval(new RectF(x - 20 * u, ground - 6 * u, x + 20 * u, ground + 7 * u), paint);

        paint.setColor(0xFF6F8ED6);
        canvas.drawRoundRect(new RectF(x - 13 * u, ground - 44 * u, x + 13 * u, ground - 12 * u),
                5 * u, 5 * u, paint);
        paint.setColor(0xFFD9E4FF);
        canvas.drawRect(x - 10 * u, ground - 38 * u, x + 10 * u, ground - 28 * u, paint);
        paint.setColor(0xFF1A2238);
        canvas.drawRect(x - 11 * u, ground - 27 * u, x + 11 * u, ground - 18 * u, paint);

        paint.setColor(0xFFAFC4F2);
        canvas.drawRoundRect(new RectF(x - 12 * u, ground - 66 * u, x + 12 * u, ground - 44 * u),
                8 * u, 8 * u, paint);
        paint.setColor(0xFF182039);
        canvas.drawRect(x - 9 * u, ground - 58 * u, x + 9 * u, ground - 51 * u, paint);
        paint.setColor(0xFF7FA4FF);
        canvas.drawCircle(x - 4 * u, ground - 55 * u, 1.5f * u, paint);
        canvas.drawCircle(x + 4 * u, ground - 55 * u, 1.5f * u, paint);

        paint.setColor(0xFFE6EEFF);
        canvas.drawRect(x + 10 * u, ground - 48 * u, x + 14 * u, ground - 20 * u, paint);
        paint.setColor(0xFF6F8ED6);
        canvas.drawRect(x + 7 * u, ground - 22 * u, x + 17 * u, ground - 18 * u, paint);
        float blade = attacking ? 1.6f : 0.8f;
        Path sword = new Path();
        sword.moveTo(x + 17 * u, ground - 45 * u);
        sword.lineTo(x + (17 + 5 * blade) * u, ground - 68 * u);
        sword.lineTo(x + 23 * u, ground - 66 * u);
        sword.lineTo(x + 21 * u, ground - 43 * u);
        sword.close();
        paint.setColor(0xFFFFE29A);
        canvas.drawPath(sword, paint);
    }

    private void drawMonster(Canvas canvas, float x, float ground, boolean hit) {
        float u = Ui.dp(getContext(), 1);
        paint.setColor(0xFF0A0C14);
        canvas.drawOval(new RectF(x - 25 * u, ground - 7 * u, x + 25 * u, ground + 7 * u), paint);

        int body = hit ? 0xFFB84B62 : 0xFF7D354C;
        paint.setColor(body);
        Path blob = new Path();
        blob.moveTo(x - 25 * u, ground - 8 * u);
        blob.quadTo(x - 34 * u, ground - 42 * u, x - 10 * u, ground - 55 * u);
        blob.quadTo(x, ground - 64 * u, x + 10 * u, ground - 54 * u);
        blob.quadTo(x + 34 * u, ground - 40 * u, x + 25 * u, ground - 8 * u);
        blob.close();
        canvas.drawPath(blob, paint);

        paint.setColor(0xFF2B1520);
        canvas.drawOval(new RectF(x - 15 * u, ground - 46 * u, x - 4 * u, ground - 37 * u), paint);
        canvas.drawOval(new RectF(x + 4 * u, ground - 46 * u, x + 15 * u, ground - 37 * u), paint);
        paint.setColor(0xFFFFC857);
        canvas.drawCircle(x - 9 * u, ground - 42 * u, 2.5f * u, paint);
        canvas.drawCircle(x + 9 * u, ground - 42 * u, 2.5f * u, paint);

        paint.setColor(0xFFE8D8E0);
        Path fang = new Path();
        fang.moveTo(x - 10 * u, ground - 29 * u);
        fang.lineTo(x - 5 * u, ground - 20 * u);
        fang.lineTo(x, ground - 29 * u);
        fang.lineTo(x + 5 * u, ground - 20 * u);
        fang.lineTo(x + 10 * u, ground - 29 * u);
        fang.close();
        canvas.drawPath(fang, paint);

        paint.setColor(0x88FF6B8A);
        canvas.drawCircle(x, ground - 33 * u, 20 * u, paint);
        paint.setColor(0xFF2B1520);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(10 * u);
        canvas.drawText("Lv." + stage, x, ground + 2 * u, paint);
    }
}
