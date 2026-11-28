package com.lyun.timetable;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

/** Short native emotion tones; independent of WebView autoplay policy. */
public class EmotionSound {
    private static final int RATE = 22050;
    private AudioTrack track;

    public void click() {
        release();
        int per = (int) (RATE * 0.055);
        short[] buf = new short[per];
        for (int i = 0; i < per; i++) {
            double t = i / (double) RATE;
            double f = 430 + 260 * (i / (double) per);
            double env = Math.min(1.0, i / (RATE * 0.004))
                    * Math.min(1.0, (per - i) / (RATE * 0.02));
            buf[i] = (short) (Math.sin(2 * Math.PI * f * t) * env * 0.16 * Short.MAX_VALUE);
        }
        playBuffer(buf);
    }

    public void play(int mood) {
        release();
        double[] notes;
        double noteDur;
        boolean saw = false;
        if (mood == FishMoodView.HAPPY) {
            notes = new double[]{523.25, 659.25, 783.99};
            noteDur = 0.11;
        } else if (mood == FishMoodView.SAD) {
            notes = new double[]{392.0, 349.23, 293.66};
            noteDur = 0.18;
        } else if (mood == FishMoodView.ANGRY) {
            notes = new double[]{155.0, 130.0};
            noteDur = 0.20;
            saw = true;
        } else {
            click();
            return;
        }
        int per = (int) (RATE * noteDur);
        short[] buf = new short[per * notes.length];
        int k = 0;
        for (double f : notes) {
            for (int i = 0; i < per; i++) {
                double t = i / (double) RATE;
                double env = Math.min(1.0, i / (RATE * 0.008))
                        * Math.min(1.0, (per - i) / (RATE * 0.035));
                double v = saw ? (2.0 * (t * f - Math.floor(t * f + 0.5)))
                        : Math.sin(2 * Math.PI * f * t);
                buf[k++] = (short) (v * env * 0.22 * Short.MAX_VALUE);
            }
        }
        playBuffer(buf);
    }

    private void playBuffer(short[] buf) {
        try {
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(buf.length * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();
            track.write(buf, 0, buf.length);
            track.play();
        } catch (Exception ignored) {
            release();
        }
    }

    public void release() {
        if (track != null) {
            try { track.stop(); } catch (Exception ignored) {}
            try { track.release(); } catch (Exception ignored) {}
            track = null;
        }
    }
}
