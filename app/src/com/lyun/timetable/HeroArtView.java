package com.lyun.timetable;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Friendly calendar illustration used on the empty state and import screen. */
public class HeroArtView extends View {

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path clip = new Path();

    public HeroArtView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0) return;
        float s = Math.min(w / 220f, h / 160f);
        canvas.save();
        canvas.translate((w - 220 * s) / 2f, (h - 160 * s) / 2f);
        canvas.scale(s, s);

        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFEAF1FF);
        canvas.drawCircle(110, 80, 70, p);
        p.setColor(0x332F6BFF);
        canvas.drawCircle(188, 34, 5, p);
        p.setColor(0x55F0A23C);
        canvas.drawCircle(30, 116, 3.5f, p);
        p.setColor(0x44356DF3);
        canvas.drawCircle(196, 124, 3, p);

        // back card
        canvas.save();
        canvas.rotate(-7, 100, 80);
        p.setColor(0xFFC9DAFF);
        r.set(44, 38, 156, 133);
        canvas.drawRoundRect(r, 14, 14, p);
        canvas.restore();

        // front card shadow
        p.setColor(0x14213E7A);
        r.set(57, 30, 180, 140);
        canvas.drawRoundRect(r, 16, 16, p);
        p.setColor(0xFFFFFFFF);
        r.set(54, 24, 177, 134);
        canvas.drawRoundRect(r, 16, 16, p);

        // blue header clipped to card top
        canvas.save();
        clip.reset();
        clip.addRoundRect(new RectF(54, 24, 177, 134), 16, 16, Path.Direction.CW);
        canvas.clipPath(clip);
        p.setColor(0xFF356DF3);
        canvas.drawRect(54, 24, 177, 62, p);
        p.setColor(0xFF2A5FE0);
        canvas.drawCircle(160, 30, 22, p);
        canvas.restore();

        p.setColor(0xFFFFFFFF);
        canvas.drawRoundRect(new RectF(67, 37, 76, 48), 3, 3, p);
        p.setColor(0x99FFFFFF);
        canvas.drawRoundRect(new RectF(84, 37, 93, 48), 3, 3, p);
        p.setColor(0xFFFFFFFF);
        canvas.drawCircle(70, 58, 2f, p);
        canvas.drawCircle(80, 58, 2f, p);
        canvas.drawCircle(90, 58, 2f, p);

        // date grid
        p.setColor(0xFFEDF2FB);
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                r.set(66 + i * 32, 73 + j * 18, 88 + i * 32, 84 + j * 18);
                canvas.drawRoundRect(r, 4, 4, p);
            }
        }
        int[] colors = {0xFF356DF3, 0xFFF0A23C, 0xFF19A57D};
        for (int i = 0; i < 3; i++) {
            p.setColor(colors[i]);
            r.set(69 + i * 32, 76, 85 + i * 32, 81);
            canvas.drawRoundRect(r, 2.5f, 2.5f, p);
        }
        p.setColor(0xFFFFD16A);
        r.set(67, 109, 101, 116);
        canvas.drawRoundRect(r, 3, 3, p);
        p.setColor(0xFFBFD3FF);
        r.set(106, 109, 160, 116);
        canvas.drawRoundRect(r, 3, 3, p);

        // clock badge
        p.setColor(0xFFFFFFFF);
        canvas.drawCircle(55, 124, 21, p);
        p.setColor(0xFFE4ECFF);
        canvas.drawCircle(55, 124, 16, p);
        p.setColor(0xFF356DF3);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2);
        canvas.drawCircle(55, 124, 12, p);
        canvas.drawLine(55, 124, 55, 116, p);
        canvas.drawLine(55, 124, 61, 127, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        canvas.drawCircle(55, 124, 1.8f, p);

        // pencil
        canvas.save();
        canvas.rotate(35, 166, 104);
        p.setColor(0xFFFFC44D);
        canvas.drawRoundRect(new RectF(158, 96, 166, 126), 3, 3, p);
        p.setColor(0xFFF4A51C);
        canvas.drawRect(158, 118, 166, 126, p);
        p.setColor(0xFF6B4A2A);
        canvas.drawRect(158, 126, 166, 130, p);
        p.setColor(0xFFE8B476);
        canvas.drawRect(158, 130, 166, 134, p);
        canvas.restore();

        canvas.restore();
    }
}
