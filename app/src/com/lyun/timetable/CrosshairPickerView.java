package com.lyun.timetable;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Full-screen draggable crosshair picker. Tap the crosshair to add the current screen point. */
public class CrosshairPickerView extends View {

    public interface Listener {
        void onPoint(int screenX, int screenY);
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<int[]> points = new ArrayList<>();
    private final RectF rect = new RectF();
    private float crossX;
    private float crossY;
    private float downX;
    private float downY;
    private boolean moved;
    private boolean initialized;
    private Listener listener;

    public CrosshairPickerView(Context context) {
        super(context);
        text.setColor(0xFFFFFFFF);
        text.setTextSize(Ui.dp(context, 12));
        text.setTextAlign(Paint.Align.CENTER);
        paint.setStrokeWidth(Ui.dp(context, 1.5f));
    }

    public void setPoints(List<int[]> list) {
        points.clear();
        if (list != null) points.addAll(list);
        invalidate();
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void moveBy(int dx, int dy) {
        crossX = Math.max(0, Math.min(getWidth(), crossX + dx));
        crossY = Math.max(0, Math.min(getHeight(), crossY + dy));
        invalidate();
    }

    public int screenX() {
        int[] loc = new int[2];
        getLocationOnScreen(loc);
        return loc[0] + (int) crossX;
    }

    public int screenY() {
        int[] loc = new int[2];
        getLocationOnScreen(loc);
        return loc[1] + (int) crossY;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (!initialized) {
            crossX = w / 2f;
            crossY = h / 2f;
            initialized = true;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(0x99000000);
        int[] loc = new int[2];
        getLocationOnScreen(loc);
        int screenX = loc[0] + (int) crossX;
        int screenY = loc[1] + (int) crossY;

        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0x55FFFFFF);
        canvas.drawLine(0, crossY, getWidth(), crossY, paint);
        canvas.drawLine(crossX, 0, crossX, getHeight(), paint);

        paint.setColor(0xCCFFFFFF);
        canvas.drawCircle(crossX, crossY, Ui.dp(getContext(), 26), paint);
        paint.setColor(0xFFFFD28A);
        canvas.drawCircle(crossX, crossY, Ui.dp(getContext(), 3), paint);
        paint.setColor(0xCCFFFFFF);
        canvas.drawLine(crossX - Ui.dp(getContext(), 42), crossY,
                crossX - Ui.dp(getContext(), 12), crossY, paint);
        canvas.drawLine(crossX + Ui.dp(getContext(), 12), crossY,
                crossX + Ui.dp(getContext(), 42), crossY, paint);
        canvas.drawLine(crossX, crossY - Ui.dp(getContext(), 42),
                crossX, crossY - Ui.dp(getContext(), 12), paint);
        canvas.drawLine(crossX, crossY + Ui.dp(getContext(), 12),
                crossX, crossY + Ui.dp(getContext(), 42), paint);

        paint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < points.size(); i++) {
            int[] p = points.get(i);
            float x = p[0] - loc[0];
            float y = p[1] - loc[1];
            paint.setColor(0xCCFF6B6B);
            canvas.drawCircle(x, y, Ui.dp(getContext(), 9), paint);
            text.setColor(0xFFFFFFFF);
            canvas.drawText(String.valueOf(i + 1), x, y + Ui.dp(getContext(), 4), text);
        }

        text.setColor(0xFFFFFFFF);
        canvas.drawText(screenX + ", " + screenY, crossX,
                crossY - Ui.dp(getContext(), 36), text);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                moved = false;
                crossX = downX;
                crossY = downY;
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (Math.abs(event.getX() - downX) > Ui.dp(getContext(), 6)
                        || Math.abs(event.getY() - downY) > Ui.dp(getContext(), 6)) {
                    moved = true;
                }
                crossX = Math.max(0, Math.min(getWidth(), event.getX()));
                crossY = Math.max(0, Math.min(getHeight(), event.getY()));
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                if (!moved) {
                    int[] loc = new int[2];
                    getLocationOnScreen(loc);
                    if (listener != null) {
                        listener.onPoint(loc[0] + (int) crossX, loc[1] + (int) crossY);
                    }
                }
                return true;
            default:
                return false;
        }
    }
}
