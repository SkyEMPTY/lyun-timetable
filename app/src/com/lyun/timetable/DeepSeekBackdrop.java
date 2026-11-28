package com.lyun.timetable;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/** Soft underwater stage for the DeepSeek skin; deliberately low-contrast. */
public class DeepSeekBackdrop extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final long start = SystemClock.uptimeMillis();

    public DeepSeekBackdrop(Context c) {
        super(c);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float t = (SystemClock.uptimeMillis() - start) / 1000f;
        RectF box = new RectF(0, 0, w, h);
        paint.setShader(new LinearGradient(0, 0, 0, h,
                0xFF061722, 0xFF0D2E40, Shader.TileMode.CLAMP));
        c.drawRect(box, paint);
        paint.setShader(new RadialGradient(w * .5f, h * .38f, w * .62f,
                new int[]{0x334FA8D8, 0x111E6688, 0x00000000},
                new float[]{0f, .55f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(box, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.1f);
        for (int i = 0; i < 3; i++) {
            paint.setColor(0x1A8FE3FF);
            float y = h * (.22f + i * .16f) + (float) Math.sin(t * .5 + i) * 5;
            c.drawArc(new RectF(-w * .1f, y, w * 1.1f, y + h * .22f), 200, 140, false, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 9; i++) {
            float x = (w * (.12f + i * .097f) + (float) Math.sin(t * .4 + i * 2) * 8);
            float y = h - ((t * (7 + i % 3) + i * 37) % h);
            paint.setColor(i % 2 == 0 ? 0x226EC8FF : 0x14FFFFFF);
            c.drawCircle(x, y, 1.6f + (i % 3) * .8f, paint);
        }
    }
}
