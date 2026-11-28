package com.lyun.timetable;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Vector icons drawn with the platform canvas, so the app needs no icon pack. */
public class IconView extends View {

    public enum Kind {
        CALENDAR, BOOK, USER, PLUS, BACK, CHEVRON, REFRESH, MORE, SETTING,
        IMPORT, TRASH, CLOSE, CHECK, EDIT, CLOCK, PLACE, SEARCH, SHARE, INFO, NOTE
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Kind kind;
    private int color = Ui.TEXT;
    private float stroke = 1.8f;

    public IconView(Context context) {
        this(context, Kind.CALENDAR, Ui.TEXT);
    }

    public IconView(Context context, Kind kind, int color) {
        super(context);
        this.kind = kind;
        this.color = color;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setKind(Kind kind) {
        this.kind = kind;
        invalidate();
    }

    public void setColor(int color) {
        this.color = color;
        invalidate();
    }

    public void setStroke(float stroke) {
        this.stroke = stroke;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float size = Math.min(getWidth(), getHeight());
        if (size <= 0) return;
        float scale = size / 24f;
        canvas.save();
        canvas.translate((getWidth() - size) / 2f, (getHeight() - size) / 2f);
        canvas.scale(scale, scale);
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        Path path = new Path();
        switch (kind) {
            case CALENDAR:
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawRoundRect(new RectF(3.3f, 5f, 20.7f, 20.6f), 3.2f, 3.2f, paint);
                canvas.drawLine(3.3f, 9.7f, 20.7f, 9.7f, paint);
                canvas.drawLine(8f, 3.1f, 8f, 6.7f, paint);
                canvas.drawLine(16f, 3.1f, 16f, 6.7f, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(8.2f, 14.1f, 1.05f, paint);
                canvas.drawCircle(12f, 14.1f, 1.05f, paint);
                canvas.drawCircle(15.8f, 14.1f, 1.05f, paint);
                canvas.drawCircle(8.2f, 17.6f, 1.05f, paint);
                canvas.drawCircle(12f, 17.6f, 1.05f, paint);
                break;
            case BOOK:
                path.moveTo(3.8f, 5.1f);
                path.cubicTo(7.1f, 3.9f, 10.1f, 4.8f, 12f, 6.7f);
                path.cubicTo(13.9f, 4.8f, 16.9f, 3.9f, 20.2f, 5.1f);
                path.lineTo(20.2f, 19.1f);
                path.cubicTo(17.2f, 18.1f, 14.2f, 18.7f, 12f, 20.4f);
                path.cubicTo(9.8f, 18.7f, 6.8f, 18.1f, 3.8f, 19.1f);
                path.close();
                canvas.drawPath(path, paint);
                canvas.drawLine(12f, 6.9f, 12f, 20.1f, paint);
                break;
            case USER:
                canvas.drawCircle(12f, 8.2f, 3.7f, paint);
                path.moveTo(4.9f, 20.4f);
                path.cubicTo(5.4f, 16.4f, 8.2f, 14.2f, 12f, 14.2f);
                path.cubicTo(15.8f, 14.2f, 18.6f, 16.4f, 19.1f, 20.4f);
                canvas.drawPath(path, paint);
                break;
            case PLUS:
                canvas.drawLine(12f, 4.5f, 12f, 19.5f, paint);
                canvas.drawLine(4.5f, 12f, 19.5f, 12f, paint);
                break;
            case BACK:
                path.moveTo(15f, 4.8f);
                path.lineTo(7.8f, 12f);
                path.lineTo(15f, 19.2f);
                canvas.drawPath(path, paint);
                break;
            case CHEVRON:
                path.moveTo(9.3f, 4.8f);
                path.lineTo(16.5f, 12f);
                path.lineTo(9.3f, 19.2f);
                canvas.drawPath(path, paint);
                break;
            case REFRESH:
                path.addArc(new RectF(4.2f, 4.2f, 19.8f, 19.8f), -55f, 275f);
                canvas.drawPath(path, paint);
                path.reset();
                path.moveTo(18.2f, 3.2f);
                path.lineTo(18.5f, 8.1f);
                path.lineTo(13.7f, 8.0f);
                canvas.drawPath(path, paint);
                break;
            case MORE:
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(5.3f, 12f, 1.65f, paint);
                canvas.drawCircle(12f, 12f, 1.65f, paint);
                canvas.drawCircle(18.7f, 12f, 1.65f, paint);
                break;
            case SETTING:
                canvas.drawCircle(12f, 12f, 3.2f, paint);
                canvas.drawCircle(12f, 12f, 8.4f, paint);
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI / 4 * i;
                    canvas.drawLine(12f + (float) Math.cos(a) * 8.4f, 12f + (float) Math.sin(a) * 8.4f,
                            12f + (float) Math.cos(a) * 10.2f, 12f + (float) Math.sin(a) * 10.2f, paint);
                }
                break;
            case IMPORT:
                canvas.drawLine(12f, 3.5f, 12f, 14.7f, paint);
                path.moveTo(7.3f, 10.3f);
                path.lineTo(12f, 15f);
                path.lineTo(16.7f, 10.3f);
                canvas.drawPath(path, paint);
                path.moveTo(4.4f, 17.3f);
                path.lineTo(4.4f, 19.4f);
                path.cubicTo(4.4f, 20.1f, 4.9f, 20.5f, 5.6f, 20.5f);
                path.lineTo(18.4f, 20.5f);
                path.cubicTo(19.1f, 20.5f, 19.6f, 20.1f, 19.6f, 19.4f);
                path.lineTo(19.6f, 17.3f);
                canvas.drawPath(path, paint);
                break;
            case TRASH:
                canvas.drawLine(3.8f, 6.5f, 20.2f, 6.5f, paint);
                path.moveTo(9f, 3.3f);
                path.lineTo(15f, 3.3f);
                path.moveTo(5.7f, 6.7f);
                path.lineTo(6.8f, 20.2f);
                path.cubicTo(6.9f, 20.7f, 7.2f, 21f, 7.8f, 21f);
                path.lineTo(16.2f, 21f);
                path.cubicTo(16.8f, 21f, 17.1f, 20.7f, 17.2f, 20.2f);
                path.lineTo(18.3f, 6.7f);
                canvas.drawPath(path, paint);
                canvas.drawLine(10f, 10f, 10.4f, 17.7f, paint);
                canvas.drawLine(14f, 10f, 13.6f, 17.7f, paint);
                break;
            case CLOSE:
                canvas.drawLine(5.3f, 5.3f, 18.7f, 18.7f, paint);
                canvas.drawLine(18.7f, 5.3f, 5.3f, 18.7f, paint);
                break;
            case CHECK:
                path.moveTo(4.5f, 12.4f);
                path.lineTo(9.4f, 17.3f);
                path.lineTo(19.6f, 6.5f);
                canvas.drawPath(path, paint);
                break;
            case EDIT:
                path.moveTo(4f, 20f);
                path.lineTo(4.7f, 15.3f);
                path.lineTo(15.7f, 4.3f);
                path.lineTo(19.7f, 8.3f);
                path.lineTo(8.7f, 19.3f);
                path.close();
                canvas.drawPath(path, paint);
                canvas.drawLine(13.8f, 6.2f, 17.8f, 10.2f, paint);
                break;
            case CLOCK:
                canvas.drawCircle(12f, 12f, 8.5f, paint);
                canvas.drawLine(12f, 7f, 12f, 12.3f, paint);
                canvas.drawLine(12f, 12.3f, 15.7f, 14.4f, paint);
                break;
            case PLACE:
                path.moveTo(12f, 21f);
                path.cubicTo(8f, 16.2f, 5f, 13.1f, 5f, 9.5f);
                path.cubicTo(5f, 5.4f, 8.1f, 3f, 12f, 3f);
                path.cubicTo(15.9f, 3f, 19f, 5.4f, 19f, 9.5f);
                path.cubicTo(19f, 13.1f, 16f, 16.2f, 12f, 21f);
                canvas.drawPath(path, paint);
                canvas.drawCircle(12f, 9.5f, 2.3f, paint);
                break;
            case SEARCH:
                canvas.drawCircle(10.6f, 10.6f, 6.1f, paint);
                canvas.drawLine(15.2f, 15.2f, 20.3f, 20.3f, paint);
                break;
            case SHARE:
                canvas.drawCircle(6f, 12f, 2.3f, paint);
                canvas.drawCircle(17.6f, 6f, 2.3f, paint);
                canvas.drawCircle(17.6f, 18f, 2.3f, paint);
                canvas.drawLine(8.1f, 10.9f, 15.5f, 6.9f, paint);
                canvas.drawLine(8.1f, 13.1f, 15.5f, 17.1f, paint);
                break;
            case INFO:
                canvas.drawCircle(12f, 12f, 8.7f, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(12f, 7.4f, 1.15f, paint);
                paint.setStyle(Paint.Style.STROKE);
                canvas.drawLine(12f, 10.6f, 12f, 17.4f, paint);
                break;
            case NOTE:
                path.moveTo(5f, 4f);
                path.lineTo(19f, 4f);
                path.lineTo(19f, 15.5f);
                path.lineTo(14.5f, 20f);
                path.lineTo(5f, 20f);
                path.close();
                canvas.drawPath(path, paint);
                path.reset();
                path.moveTo(14.5f, 20f);
                path.lineTo(14.5f, 15.5f);
                path.lineTo(19f, 15.5f);
                canvas.drawPath(path, paint);
                canvas.drawLine(8f, 8.5f, 16f, 8.5f, paint);
                canvas.drawLine(8f, 12f, 14f, 12f, paint);
                break;
            default:
                break;
        }
        canvas.restore();
    }
}
