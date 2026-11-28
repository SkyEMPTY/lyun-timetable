package com.lyun.timetable;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.View;
import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Native layered renderer for Coopanion's whale/DeepSeek figure. */
public class WhaleCanvasView extends View {

    public static final int CALM = 0, HAPPY = 1, SAD = 2, ANGRY = 3;

    private static class Part {
        String id;
        float x, y, w, h, z;
        int gx = 4, gy = 4;
        Bitmap bmp;
        boolean multiply;
    }

    private final List<Part> parts = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint eyePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private Bitmap eyeL, eyeR, eyeLLash, eyeRLash, irisL, irisR, hlL, hlR;
    private Bitmap happyEyeL, happyEyeR, happyMouth, sleepEyeL, sleepEyeR, neutralMouth;
    private Bitmap surprisedEyeL, surprisedEyeR;
    private RectF eyeLRect, eyeRRect, mouthRect, happyMouthRect;
    private float breath = 1f;
    private long startAt = SystemClock.uptimeMillis();
    private long blinkAt = 0;
    private boolean blinking;
    private int emotion = CALM;
    private static class Particle {
        float x, y, vy, life, max;
        int kind;
        Particle(float x, float y, float vy, float life, int kind) {
            this.x = x; this.y = y; this.vy = vy; this.life = life; this.max = life; this.kind = kind;
        }
    }
    private final List<Particle> particles = new ArrayList<>();
    private File baseDir;
    private float dragX, dragY, downX, downY, velX, velY, lastMoveX, lastMoveY;
    private long lastMoveAt, pulseAt;
    private boolean dragging, settling;

    public WhaleCanvasView(Context c) {
        super(c);
        setLayerType(LAYER_TYPE_HARDWARE, null);
        load();
        setClickable(true);
    }

    public void setEmotion(int e) {
        if (e != emotion) {
            if (e == HAPPY) {
                for (int i = 0; i < 4; i++) {
                    particles.add(new Particle(118 + i * 9, 120 + (i % 2) * 8,
                            -14 - i * 2, 1.2f, 1));
                }
            } else if (e == SAD) {
                particles.add(new Particle(116, 118, 18, 1.1f, 2));
                particles.add(new Particle(160, 118, 18, 1.3f, 2));
            } else if (e == ANGRY) {
                for (int i = 0; i < 3; i++) {
                    particles.add(new Particle(170 + i * 7, 92 - i * 5, -8, 0.9f, 3));
                }
            }
        }
        emotion = e;
        invalidate();
    }

    public void poke() {
        pulseAt = SystemClock.uptimeMillis();
        invalidate();
    }

    private void ensureExtracted() {
        baseDir = new File(getContext().getFilesDir(), "live2d_whale");
        File marker = new File(baseDir, "model.json");
        if (marker.exists()) return;
        baseDir.mkdirs();
        try (ZipInputStream zin = new ZipInputStream(
                getContext().getAssets().open("live2d.zip"))) {
            ZipEntry entry;
            byte[] buf = new byte[16384];
            while ((entry = zin.getNextEntry()) != null) {
                String name = entry.getName().replace('\\', '/');
                if (name.startsWith("schemes/") || name.startsWith("thumbs/")
                        || name.startsWith("outfits/")) continue;
                File f = new File(baseDir, name);
                if (entry.isDirectory()) {
                    f.mkdirs();
                    continue;
                }
                File parent = f.getParentFile();
                if (parent != null) parent.mkdirs();
                try (FileOutputStream out = new FileOutputStream(f)) {
                    int n;
                    while ((n = zin.read(buf)) > 0) out.write(buf, 0, n);
                }
            }
        } catch (Exception e) {
            android.util.Log.d("Whale", "unzip failed " + e);
        }
        android.util.Log.d("Whale", "model=" + marker.length());
    }

    private Bitmap load(String path) {
        File f = new File(baseDir, path);
        try (InputStream in = new FileInputStream(f)) {
            Bitmap b = BitmapFactory.decodeStream(in);
            if (b == null) android.util.Log.d("Whale", "decode null " + path + " len=" + f.length());
            return b;
        } catch (Exception e) {
            android.util.Log.d("Whale", "texfail " + path + " " + e + " len=" + f.length());
            return null;
        }
    }

    private RectF rect(JSONArray a, float scale) {
        try {
            return new RectF((float) a.getDouble(0) * scale, (float) a.getDouble(1) * scale,
                    (float) (a.getDouble(0) + a.getDouble(2)) * scale,
                    (float) (a.getDouble(1) + a.getDouble(3)) * scale);
        } catch (Exception e) {
            return new RectF();
        }
    }

    private RectF faceBox = new RectF(100, 74, 175, 156);
    private float unitS = .19f, unitX0 = 650f, unitFeet = 1363f;

    private RectF featRect(JSONArray a, float ignored) {
        try {
            return new RectF(
                    128f + ((float) a.getDouble(0) - unitX0) * unitS,
                    256f - (unitFeet - (float) a.getDouble(1)) * unitS,
                    128f + ((float) a.getDouble(2) - unitX0) * unitS,
                    256f - (unitFeet - (float) a.getDouble(3)) * unitS);
        } catch (Exception e) {
            return new RectF();
        }
    }

    private void load() {
        ensureExtracted();
        if (baseDir == null) return;
        try (InputStream in = new FileInputStream(new File(baseDir, "model.json"))) {
            byte[] buf = new byte[32768];
            int n;
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            JSONObject model = new JSONObject(out.toString("UTF-8"));
            JSONArray arr = model.getJSONArray("parts");
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Part p = new Part();
                p.id = o.optString("id");
                p.z = (float) o.optDouble("z", 0);
                JSONArray box = o.optJSONArray("box");
                if (box == null) continue;
                p.x = (float) box.getDouble(0);
                p.y = (float) box.getDouble(1);
                p.w = (float) box.getDouble(2);
                p.h = (float) box.getDouble(3);
                if ("skirt_sit".equals(p.id) || "waist_bow_sit_front".equals(p.id)) continue;
                JSONArray grid = o.optJSONArray("grid");
                if (grid != null && grid.length() >= 2) {
                    p.gx = Math.max(1, Math.min(16, grid.optInt(0, 4)));
                    p.gy = Math.max(1, Math.min(16, grid.optInt(1, 4)));
                }
                p.multiply = "multiply".equals(o.optString("blend"));
                if ("face".equals(p.id)) faceBox = new RectF(p.x, p.y, p.x + p.w, p.y + p.h);
                p.bmp = load(o.optString("src", "tex/" + o.optString("tex", p.id) + ".png"));
                if (p.bmp != null) parts.add(p);
            }
            Collections.sort(parts, Comparator.comparingDouble(p -> p.z));
            android.util.Log.d("Whale", "parts=" + parts.size() + " base=" + baseDir);
            JSONObject units = model.optJSONObject("units");
            if (units != null) {
                unitS = (float) units.optDouble("S", .19);
                unitX0 = (float) units.optDouble("X0", 650);
                unitFeet = (float) units.optDouble("FEET", 1363);
            }
            JSONObject feat = model.getJSONObject("feat");
            JSONObject eyes = feat.getJSONObject("eyes");
            JSONObject sprites = feat.getJSONObject("sprites");
            JSONObject eL = eyes.getJSONObject("eyeL"), eR = eyes.getJSONObject("eyeR");
            eyeL = load("feat/eyeL_ball.png");
            eyeR = load("feat/eyeR_ball.png");
            eyeLLash = load("feat/eyeL_lash.png");
            eyeRLash = load("feat/eyeR_lash.png");
            irisL = load("feat/eyeL_iris.png");
            irisR = load("feat/eyeR_iris.png");
            hlL = load("feat/eyeL_hl.png");
            hlR = load("feat/eyeR_hl.png");
            happyEyeL = load("feat/happy_eyeL.png");
            happyEyeR = load("feat/happy_eyeR.png");
            happyMouth = load("feat/happy_mouth.png");
            sleepEyeL = load("feat/sleep_eyeL.png");
            sleepEyeR = load("feat/sleep_eyeR.png");
            neutralMouth = load("feat/neutral_mouth.png");
            surprisedEyeL = load("feat/surprised_eyeL.png");
            surprisedEyeR = load("feat/surprised_eyeR.png");
            eyeLRect = featRect(eL.getJSONArray("ball"), 0);
            eyeRRect = featRect(eR.getJSONArray("ball"), 0);
            mouthRect = featRect(sprites.getJSONArray("neutral_mouth"), 0);
            happyMouthRect = featRect(sprites.getJSONArray("happy_mouth"), 0);
        } catch (Exception e) {
            android.util.Log.d("Whale", "parse failed " + e);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (parts.isEmpty()) return;
        long now = SystemClock.uptimeMillis();
        float t = (now - startAt) / 1000f;
        breath = 1f + 0.012f * (float) Math.sin(t * 1.8);
        if (now - blinkAt > 4200) {
            blinkAt = now;
            blinking = true;
        }
        if (blinking && now - blinkAt > 130) blinking = false;

        float scale = Math.min(getWidth(), getHeight()) / 256f;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        if (settling) {
            dragX += velX;
            dragY += velY;
            velX *= 0.82f;
            velY *= 0.82f;
            if (Math.abs(velX) < 0.15f && Math.abs(velY) < 0.15f) {
                dragX = dragY = 0;
                settling = false;
            }
        }
        float pulse = 1f;
        long sincePoke = now - pulseAt;
        if (sincePoke < 260) {
            float k = sincePoke / 260f;
            pulse = 1f + 0.035f * (float) Math.sin(k * Math.PI) * (1f - k);
        }
        canvas.save();
        canvas.translate(cx + dragX, cy + dragY);
        canvas.scale(breath * scale * pulse, breath * scale * pulse);
        canvas.translate(-128, -128);

        for (Part p : parts) {
            Paint pt = paint;
            if (p.multiply) {
                pt.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.MULTIPLY));
            } else {
                pt.setXfermode(null);
            }
            pt.setAlpha(255);
            drawMesh(canvas, p, pt, t);
        }
        drawFeatures(canvas);
        long last = now;
        for (int i = particles.size() - 1; i >= 0; i--) {
            Particle p = particles.get(i);
            p.y += p.vy * 0.016f;
            p.life -= 0.016f;
            if (p.life <= 0) {
                particles.remove(i);
                continue;
            }
            Paint pp = new Paint(Paint.ANTI_ALIAS_FLAG);
            pp.setAlpha((int) (255 * Math.min(1f, p.life / p.max * 1.8f)));
            if (p.kind == 1) {
                pp.setColor(0xFFFF6F93);
                pp.setTextSize(9);
                canvas.drawText("♥", p.x, p.y, pp);
            } else if (p.kind == 2) {
                pp.setColor(0xFF6EC8FF);
                canvas.drawOval(new RectF(p.x, p.y, p.x + 3, p.y + 6), pp);
            } else {
                pp.setColor(0xFFE04A4A);
                pp.setTextSize(11);
                pp.setFakeBoldText(true);
                canvas.drawText("!", p.x, p.y, pp);
            }
        }
        canvas.restore();
        postInvalidateOnAnimation();
    }

    /** Port of rig.js's grid mesh: each part is a deforming quad grid, not a flat bitmap. */
    private void drawMesh(Canvas c, Part p, Paint pt, float t) {
        int nx = p.gx, ny = p.gy;
        float[] verts = new float[(nx + 1) * (ny + 1) * 2];
        float sway = 0f;
        if (p.id.startsWith("hair") || "tail".equals(p.id) || "ahoge".equals(p.id)) {
            sway = 1.6f;
        } else if (p.z >= 8f) {
            sway = 0.8f;
        }
        int k = 0;
        for (int j = 0; j <= ny; j++) {
            for (int i = 0; i <= nx; i++) {
                float u = i / (float) nx, v = j / (float) ny;
                float x = p.x + u * p.w;
                float y = p.y + v * p.h;
                float wave = (float) Math.sin(t * 1.6 + p.z + u * 1.4) * sway * v;
                verts[k++] = x + wave;
                verts[k++] = y + Math.abs(wave) * 0.15f;
            }
        }
        c.drawBitmapMesh(p.bmp, nx, ny, verts, 0, null, 0, pt);
    }

    @Override
    public boolean onTouchEvent(android.view.MotionEvent e) {
        switch (e.getActionMasked()) {
            case android.view.MotionEvent.ACTION_DOWN:
                downX = lastMoveX = e.getX();
                downY = lastMoveY = e.getY();
                lastMoveAt = SystemClock.uptimeMillis();
                dragX = dragY = velX = velY = 0;
                dragging = settling = false;
                return true;
            case android.view.MotionEvent.ACTION_MOVE:
                float dx = e.getX() - downX, dy = e.getY() - downY;
                if (Math.abs(dx) + Math.abs(dy) > 12) dragging = true;
                dragX = Math.max(-40, Math.min(40, dx * 0.35f));
                dragY = Math.max(-30, Math.min(30, dy * 0.25f));
                long mt = SystemClock.uptimeMillis();
                long dt = Math.max(1, mt - lastMoveAt);
                velX = (e.getX() - lastMoveX) / dt * 0.35f;
                velY = (e.getY() - lastMoveY) / dt * 0.25f;
                lastMoveX = e.getX();
                lastMoveY = e.getY();
                lastMoveAt = mt;
                invalidate();
                return true;
            case android.view.MotionEvent.ACTION_UP:
                if (!dragging) {
                    performClick();
                } else {
                    settling = true;
                }
                return true;
        }
        return true;
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void drawFeatures(Canvas c) {
        boolean closed = blinking || emotion == SAD;
        if (emotion == HAPPY) {
            draw(c, happyEyeL, eyeLRect);
            draw(c, happyEyeR, eyeRRect);
            draw(c, happyMouth, happyMouthRect);
        } else if (emotion == ANGRY) {
            draw(c, surprisedEyeL, eyeLRect);
            draw(c, surprisedEyeR, eyeRRect);
            draw(c, happyMouth, happyMouthRect);
        } else if (closed) {
            draw(c, sleepEyeL, eyeLRect);
            draw(c, sleepEyeR, eyeRRect);
            draw(c, neutralMouth, mouthRect);
        } else {
            draw(c, eyeLLash, eyeLRect);
            draw(c, eyeL, eyeLRect);
            draw(c, irisL, eyeLRect);
            draw(c, hlL, eyeLRect);
            draw(c, eyeRLash, eyeRRect);
            draw(c, eyeR, eyeRRect);
            draw(c, irisR, eyeRRect);
            draw(c, hlR, eyeRRect);
            draw(c, happyMouth, happyMouthRect);
        }
        if (emotion == SAD) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(0xFF4A6FA5);
            p.setStrokeWidth(1.4f);
            c.drawArc(new RectF(mouthRect.left + 1, mouthRect.top,
                    mouthRect.right - 1, mouthRect.bottom + 3), 200, 140, false, p);
            p.setColor(0xAA6EC8FF);
            c.drawCircle(eyeLRect.left + 2, eyeLRect.bottom + 1, 1.6f, p);
        }
    }

    private void draw(Canvas c, Bitmap b, RectF r) {
        if (b != null) c.drawBitmap(b, null, r, eyePaint);
    }
}
