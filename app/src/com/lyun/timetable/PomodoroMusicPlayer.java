package com.lyun.timetable;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Small background MediaPlayer for the selected NetEase playlist. */
public final class PomodoroMusicPlayer {

    private static final PomodoroMusicPlayer INSTANCE = new PomodoroMusicPlayer();
    private static final String UA = "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 "
            + "(KHTML, like Gecko) Chrome/122.0 Mobile Safari/537.36";
    public static final int MODE_SEQUENCE = 0;
    public static final int MODE_SHUFFLE = 1;
    public static final int MODE_LOOP = 2;
    public static final int MODE_SINGLE = 3;
    public static final String[] MODE_LABELS = {"顺序播放", "随机播放", "循环播放", "单曲循环"};

    private MediaPlayer player;
    private List<NetEaseMusicRepository.Track> tracks = new ArrayList<>();
    private int index = 0;
    private boolean playing = false;
    private boolean preparing = false;
    private int consecutiveErrors = 0;
    private int generation = 0;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Runnable listener;

    private PomodoroMusicPlayer() {
    }

    public static PomodoroMusicPlayer get() {
        return INSTANCE;
    }

    public void setListener(Runnable listener) {
        this.listener = listener;
    }

    public boolean hasTracks() {
        return !tracks.isEmpty();
    }

    public boolean isPlaying() {
        return playing;
    }

    public boolean isPreparing() {
        return preparing;
    }

    public String currentTitle() {
        if (tracks.isEmpty()) return "未选择歌单";
        NetEaseMusicRepository.Track t = tracks.get(Math.max(0, Math.min(index, tracks.size() - 1)));
        return t.name + " · " + t.artist;
    }

    public void play(Context context, List<NetEaseMusicRepository.Track> list) {
        play(context, list, 0);
    }

    public void play(Context context, List<NetEaseMusicRepository.Track> list, int startIndex) {
        if (list == null || list.isEmpty()) return;
        tracks = new ArrayList<>(list);
        index = Math.max(0, Math.min(startIndex, tracks.size() - 1));
        playCurrent(context);
    }

    public void toggle(Context context) {
        if (playing) pause();
        else if (player != null && !preparing) {
            try {
                player.start();
                playing = true;
                notifyChanged();
            } catch (Exception ignored) {
            }
        } else if (player == null && !tracks.isEmpty()) {
            playCurrent(context);
        }
    }

    public void pause() {
        if (player != null && playing) {
            try {
                player.pause();
            } catch (Exception ignored) {
            }
            playing = false;
            notifyChanged();
        }
    }

    public static int getMode(Context context) {
        SharedPreferences sp = context.getApplicationContext()
                .getSharedPreferences("netease_music", Context.MODE_PRIVATE);
        return Math.max(0, Math.min(3, sp.getInt("play_mode", MODE_SEQUENCE)));
    }

    public static void setMode(Context context, int mode) {
        context.getApplicationContext().getSharedPreferences("netease_music", Context.MODE_PRIVATE)
                .edit().putInt("play_mode", Math.max(0, Math.min(3, mode))).apply();
    }

    public static String modeName(Context context) {
        return MODE_LABELS[getMode(context)];
    }

    public void next(Context context) {
        advance(context, true);
    }

    private void advance(Context context, boolean manual) {
        if (tracks.isEmpty()) return;
        int mode = getMode(context);
        if (mode == MODE_SINGLE && !manual) {
            playCurrent(context);
            return;
        }
        if (mode == MODE_SHUFFLE) {
            if (tracks.size() == 1) {
                playCurrent(context);
                return;
            }
            int next = index;
            while (next == index) next = (int) (Math.random() * tracks.size());
            index = next;
            playCurrent(context);
            return;
        }
        if (mode == MODE_SEQUENCE && !manual && index + 1 >= tracks.size()) {
            playing = false;
            releasePlayer();
            notifyChanged();
            return;
        }
        index++;
        if (index >= tracks.size()) index = 0;
        playCurrent(context);
    }

    private void playCurrent(Context context) {
        releasePlayer();
        if (tracks.isEmpty()) return;
        final NetEaseMusicRepository.Track track = tracks.get(index);
        final String cookie = NetEaseMusicRepository.cookie(context);
        final int token = ++generation;
        preparing = true;
        playing = false;
        notifyChanged();
        new Thread(() -> {
            File cached = MusicCache.find(context, track.id);
            String url = null;
            if (cached == null) {
                url = NetEaseMusicRepository.resolvePlayUrl(cookie, track);
                if (url != null && !url.isEmpty()) {
                    File downloaded = MusicCache.download(context, track.id, url, cookie);
                    if (downloaded != null) cached = downloaded;
                }
            }
            final File cachedFile = cached;
            final String streamUrl = url;
            main.post(() -> {
                if (token != generation) return;
                if (cachedFile != null) {
                    startPlayer(context, Uri.fromFile(cachedFile), token, true);
                } else if (streamUrl != null && !streamUrl.isEmpty()) {
                    startPlayer(context, Uri.parse(streamUrl), token, false);
                } else {
                    preparing = false;
                    playing = false;
                    notifyChanged();
                    advance(context, true);
                }
            });
        }, "music-cache").start();
    }

    private void startPlayer(Context context, Uri uri, int token, boolean local) {
        if (token != generation) return;
        Map<String, String> headers = new HashMap<>();
        headers.put("User-Agent", UA);
        headers.put("Referer", "https://music.163.com/");
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build());
            try {
                player.setWakeMode(context.getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
            } catch (Exception ignored) {
            }
            if (local) player.setDataSource(context, uri);
            else player.setDataSource(context, uri, headers);
            player.setOnPreparedListener(mp -> {
                if (token != generation) {
                    try {
                        mp.release();
                    } catch (Exception ignored) {
                    }
                    return;
                }
                preparing = false;
                consecutiveErrors = 0;
                try {
                    mp.start();
                    playing = true;
                } catch (Exception ignored) {
                }
                notifyChanged();
            });
            player.setOnCompletionListener(mp -> {
                if (token != generation) return;
                consecutiveErrors = 0;
                advance(context, false);
            });
            player.setOnErrorListener((mp, what, extra) -> {
                if (token != generation) return true;
                playing = false;
                preparing = false;
                consecutiveErrors++;
                notifyChanged();
                if (consecutiveErrors >= Math.max(1, tracks.size())) {
                    releasePlayer();
                    notifyChanged();
                } else {
                    advance(context, true);
                }
                return true;
            });
            player.prepareAsync();
        } catch (Exception e) {
            preparing = false;
            playing = false;
            consecutiveErrors++;
            notifyChanged();
            if (consecutiveErrors >= Math.max(1, tracks.size())) {
                releasePlayer();
            } else {
                advance(context, true);
            }
        }
    }

    private void releasePlayer() {
        generation++;
        playing = false;
        preparing = false;
        if (player != null) {
            try {
                player.reset();
                player.release();
            } catch (Exception ignored) {
            }
            player = null;
        }
    }

    public void stop() {
        releasePlayer();
        tracks = new ArrayList<>();
        index = 0;
        consecutiveErrors = 0;
        notifyChanged();
    }

    private void notifyChanged() {
        if (listener != null) listener.run();
    }
}
