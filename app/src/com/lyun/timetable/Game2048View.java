package com.lyun.timetable;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Compact 4x4 2048 board with swipe gestures and sliding tile transitions. */
public class Game2048View extends View {

    public interface Listener {
        void onState(int score, int best, boolean gameOver, boolean justWon);
    }

    private static final long MOVE_DURATION = 135L;

    private static class AnimTile {
        int fromRow, fromCol, toRow, toCol, value;
    }

    private final int[][] board = new int[4][4];
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Random random = new Random();
    private final List<AnimTile> animTiles = new ArrayList<>();

    private int score = 0;
    private int best = 0;
    private boolean gameOver = false;
    private boolean won = false;
    private boolean justWon = false;
    private boolean animating = false;
    private long animStart;
    private float downX, downY;
    private Listener listener;

    public Game2048View(Context context) {
        super(context);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(android.graphics.Typeface.create("sans-serif",
                android.graphics.Typeface.BOLD));
        setClickable(true);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setBest(int best) {
        this.best = best;
        invalidate();
        notifyState();
    }

    public void newGame() {
        for (int r = 0; r < 4; r++) for (int c = 0; c < 4; c++) board[r][c] = 0;
        score = 0;
        gameOver = false;
        won = false;
        justWon = false;
        animating = false;
        animTiles.clear();
        spawn();
        spawn();
        invalidate();
        notifyState();
    }

    private void spawn() {
        int empty = 0;
        for (int r = 0; r < 4; r++) for (int c = 0; c < 4; c++) if (board[r][c] == 0) empty++;
        if (empty == 0) return;
        int target = random.nextInt(empty);
        int n = 0;
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 4; c++) {
                if (board[r][c] != 0) continue;
                if (n == target) {
                    board[r][c] = random.nextInt(10) == 0 ? 4 : 2;
                    return;
                }
                n++;
            }
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        if (width == 0) width = Ui.dp(getContext(), 320);
        setMeasuredDimension(width, width);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float pad = Ui.dp(getContext(), 10);
        float gap = Ui.dp(getContext(), 8);
        float cell = (getWidth() - pad * 2 - gap * 3) / 4f;

        paint.setColor(0xFFBBADA0);
        rect.set(0, 0, getWidth(), getHeight());
        canvas.drawRoundRect(rect, Ui.dp(getContext(), 18), Ui.dp(getContext(), 18), paint);

        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 4; c++) {
                float left = pad + c * (cell + gap);
                float top = pad + r * (cell + gap);
                paint.setColor(0xFFCDC1B4);
                rect.set(left, top, left + cell, top + cell);
                canvas.drawRoundRect(rect, Ui.dp(getContext(), 9), Ui.dp(getContext(), 9), paint);
            }
        }

        if (animating) {
            long elapsed = System.currentTimeMillis() - animStart;
            float raw = Math.min(1f, elapsed / (float) MOVE_DURATION);
            float t = raw * raw * (3f - 2f * raw);
            for (AnimTile tile : animTiles) {
                float fromLeft = pad + tile.fromCol * (cell + gap);
                float fromTop = pad + tile.fromRow * (cell + gap);
                float toLeft = pad + tile.toCol * (cell + gap);
                float toTop = pad + tile.toRow * (cell + gap);
                drawTile(canvas, tile.value,
                        fromLeft + (toLeft - fromLeft) * t,
                        fromTop + (toTop - fromTop) * t, cell);
            }
            if (raw >= 1f) {
                animating = false;
                invalidate();
            } else {
                postInvalidateOnAnimation();
            }
            return;
        }

        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 4; c++) {
                int value = board[r][c];
                if (value == 0) continue;
                float left = pad + c * (cell + gap);
                float top = pad + r * (cell + gap);
                drawTile(canvas, value, left, top, cell);
            }
        }
    }

    private void drawTile(Canvas canvas, int value, float left, float top, float cell) {
        rect.set(left, top, left + cell, top + cell);
        paint.setColor(tileColor(value));
        canvas.drawRoundRect(rect, Ui.dp(getContext(), 9), Ui.dp(getContext(), 9), paint);
        textPaint.setColor(value <= 4 ? 0xFF776E65 : 0xFFF9F6F2);
        float size = value >= 1024 ? 22 : value >= 128 ? 25 : 31;
        textPaint.setTextSize(Ui.dp(getContext(), size));
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float baseline = top + cell / 2f - (fm.ascent + fm.descent) / 2f;
        canvas.drawText(String.valueOf(value), left + cell / 2f, baseline, textPaint);
    }

    private int tileColor(int value) {
        switch (value) {
            case 2: return 0xFFEEE4DA;
            case 4: return 0xFFEDE0C8;
            case 8: return 0xFFF2B179;
            case 16: return 0xFFF59563;
            case 32: return 0xFFF67C5F;
            case 64: return 0xFFF65E3B;
            case 128: return 0xFFEDCF72;
            case 256: return 0xFFEDCC61;
            case 512: return 0xFFEDC850;
            case 1024: return 0xFFEDC53F;
            case 2048: return 0xFFEDC22E;
            default: return 0xFFCDC1B4;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (animating) return true;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getX();
                downY = event.getY();
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_UP:
                float dx = event.getX() - downX;
                float dy = event.getY() - downY;
                if (Math.abs(dx) < Ui.dp(getContext(), 26)
                        && Math.abs(dy) < Ui.dp(getContext(), 26)) {
                    return true;
                }
                if (Math.abs(dx) > Math.abs(dy)) move(dx > 0 ? 1 : 0);
                else move(dy > 0 ? 3 : 2);
                return true;
            default:
                return true;
        }
    }

    private static class LineResult {
        final int[] values = new int[4];
        final int[] targets = new int[4];
        int gained;
    }

    private LineResult collapseLine(int[] line) {
        LineResult result = new LineResult();
        boolean[] merged = new boolean[4];
        int write = 0;
        for (int i = 0; i < 4; i++) {
            int value = line[i];
            if (value == 0) {
                result.targets[i] = -1;
                continue;
            }
            if (write > 0 && result.values[write - 1] == value && !merged[write - 1]) {
                result.values[write - 1] *= 2;
                merged[write - 1] = true;
                result.targets[i] = write - 1;
                result.gained += result.values[write - 1];
            } else {
                result.values[write] = value;
                result.targets[i] = write;
                write++;
            }
        }
        return result;
    }

    private void move(int direction) {
        if (gameOver || animating) return;
        int[][] next = new int[4][4];
        List<AnimTile> moves = new ArrayList<>();
        boolean changed = false;
        int gained = 0;

        for (int i = 0; i < 4; i++) {
            int[] line = new int[4];
            for (int j = 0; j < 4; j++) {
                if (direction == 0) line[j] = board[i][j];
                else if (direction == 1) line[j] = board[i][3 - j];
                else if (direction == 2) line[j] = board[j][i];
                else line[j] = board[3 - j][i];
            }
            LineResult result = collapseLine(line);
            gained += result.gained;
            for (int j = 0; j < 4; j++) {
                int value = line[j];
                if (value == 0) continue;
                int target = result.targets[j];
                int fr, fc, tr, tc;
                if (direction == 0) {
                    fr = i; fc = j; tr = i; tc = target;
                } else if (direction == 1) {
                    fr = i; fc = 3 - j; tr = i; tc = 3 - target;
                } else if (direction == 2) {
                    fr = j; fc = i; tr = target; tc = i;
                } else {
                    fr = 3 - j; fc = i; tr = 3 - target; tc = i;
                }
                AnimTile tile = new AnimTile();
                tile.fromRow = fr;
                tile.fromCol = fc;
                tile.toRow = tr;
                tile.toCol = tc;
                tile.value = value;
                moves.add(tile);
            }
            for (int j = 0; j < 4; j++) {
                int value = result.values[j];
                int r, c;
                if (direction == 0) { r = i; c = j; }
                else if (direction == 1) { r = i; c = 3 - j; }
                else if (direction == 2) { r = j; c = i; }
                else { r = 3 - j; c = i; }
                next[r][c] = value;
                if (board[r][c] != value) changed = true;
            }
        }

        if (!changed) return;
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 4; c++) board[r][c] = next[r][c];
        }
        score += gained;
        if (score > best) best = score;
        spawn();
        justWon = false;
        if (!won) {
            for (int r = 0; r < 4; r++) {
                for (int c = 0; c < 4; c++) {
                    if (board[r][c] == 2048) {
                        won = true;
                        justWon = true;
                    }
                }
            }
        }
        gameOver = !canMove();

        animTiles.clear();
        animTiles.addAll(moves);
        animStart = System.currentTimeMillis();
        animating = true;
        invalidate();
        notifyState();
    }

    private boolean canMove() {
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 4; c++) {
                if (board[r][c] == 0) return true;
                if (c < 3 && board[r][c] == board[r][c + 1]) return true;
                if (r < 3 && board[r][c] == board[r + 1][c]) return true;
            }
        }
        return false;
    }

    private void notifyState() {
        if (listener != null) listener.onState(score, best, gameOver, justWon);
    }
}
