package com.lyun.timetable;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.MediaMetadataRetriever;
import android.media.MediaPlayer;
import android.media.SoundPool;
import java.util.Random;

/** One channel: real click clips, plus real emotion clips that suppress clicks while playing. */
public class FishVoice {
    private final Context context;
    private final SoundPool clickPool;
    private final int[] clicks = new int[5];
    private final Random random = new Random();
    private MediaPlayer moodPlayer;
    private int clickStream;
    private long busyUntil;
    private long clickDurationMs = 500;

    public FishVoice(Context c) {
        context = c.getApplicationContext();
        clickPool = new SoundPool.Builder()
                .setMaxStreams(1)
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build())
                .build();
        long total = 0;
        int counted = 0;
        for (int i = 0; i < clicks.length; i++) {
            String path = "fish_click" + (i + 1) + ".mp3";
            clicks[i] = load(path);
            long d = duration(path);
            if (d > 0) { total += d; counted++; }
        }
        if (counted > 0) clickDurationMs = total / counted;
    }

    private long duration(String path) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        AssetFileDescriptor afd = null;
        try {
            afd = context.getAssets().openFd(path);
            r.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            String v = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            return v == null ? 0 : Long.parseLong(v);
        } catch (Exception e) {
            return 0;
        } finally {
            try { r.release(); } catch (Exception ignored) {}
            if (afd != null) try { afd.close(); } catch (Exception ignored) {}
        }
    }

    public boolean isBusy() {
        return moodPlayer != null || System.currentTimeMillis() < busyUntil;
    }

    private int load(String path) {
        try {
            return clickPool.load(context.getAssets().openFd(path), 1);
        } catch (Exception e) {
            return 0;
        }
    }

    public boolean playClick() {
        if (isBusy()) return false;
        stopClick();
        int id = clicks[random.nextInt(clicks.length)];
        if (id == 0) return false;
        clickStream = clickPool.play(id, 0.85f, 0.85f, 1, 0, 1f);
        if (clickStream != 0) {
            busyUntil = System.currentTimeMillis() + clickDurationMs + 150;
        }
        return clickStream != 0;
    }

    private void stopClick() {
        if (clickStream != 0) {
            try { clickPool.stop(clickStream); } catch (Exception ignored) {}
            clickStream = 0;
        }
    }

    public boolean playMood(int mood) {
        String file = mood == FishMoodView.HAPPY ? "fish_happy.mp3"
                : mood == FishMoodView.ANGRY ? "fish_angry.mp3"
                : mood == FishMoodView.EXCITED ? "fish_love.mp3" : null;
        if (file == null) return false;
        stopClick();
        stopMood();
        AssetFileDescriptor afd = null;
        try {
            afd = context.getAssets().openFd(file);
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            mp.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            afd.close();
            afd = null;
            mp.setOnCompletionListener(m -> {
                if (moodPlayer == m) {
                    moodPlayer = null;
                }
                m.release();
            });
            mp.prepare();
            int duration = mp.getDuration();
            mp.start();
            moodPlayer = mp;
            busyUntil = System.currentTimeMillis()
                    + (duration > 0 ? duration : 1800) + 200;
            return true;
        } catch (Exception e) {
            if (afd != null) try { afd.close(); } catch (Exception ignored) {}
            return false;
        }
    }

    public void stopMood() {
        if (moodPlayer != null) {
            try { moodPlayer.stop(); } catch (Exception ignored) {}
            moodPlayer.release();
            moodPlayer = null;
        }
        busyUntil = 0;
    }

    public void release() {
        stopMood();
        clickPool.release();
    }
}
