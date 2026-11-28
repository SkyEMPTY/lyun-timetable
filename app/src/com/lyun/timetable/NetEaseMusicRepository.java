package com.lyun.timetable;

import android.content.Context;
import android.content.SharedPreferences;
import android.webkit.CookieManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Best-effort NetEase Cloud Music web integration.
 *
 * This uses the same web session as the login WebView. It is not an official
 * open API: VIP/copyright-restricted tracks may return no playable URL.
 */
public final class NetEaseMusicRepository {

    private static final String PREFS = "netease_music";
    private static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0 Safari/537.36";

    private NetEaseMusicRepository() {
    }

    public static class Playlist {
        public String id;
        public String name;
        public int trackCount;
    }

    public static class Track {
        public String id;
        public String name;
        public String artist;
    }

    public static boolean hasLogin(Context context) {
        String cookie = cookie(context);
        return cookie != null && cookie.contains("MUSIC_U=");
    }

    public static String cookie(Context context) {
        try {
            CookieManager cm = CookieManager.getInstance();
            cm.setAcceptCookie(true);
            return cm.getCookie("https://music.163.com");
        } catch (Exception e) {
            return null;
        }
    }

    public static String nickname(Context context) {
        return prefs(context).getString("nickname", "");
    }

    public static List<Playlist> fetchPlaylists(Context context) throws Exception {
        String cookie = cookie(context);
        if (cookie == null || !cookie.contains("MUSIC_U=")) throw new Exception("请先登录网易云账号");
        String account = get("https://music.163.com/api/nuser/account/get", cookie);
        JSONObject a = new JSONObject(account);
        JSONObject profile = a.optJSONObject("profile");
        JSONObject accountObj = a.optJSONObject("account");
        String uid = profile != null ? profile.optString("userId", "") : "";
        if (uid.isEmpty() && accountObj != null) uid = accountObj.optString("id", "");
        if (uid.isEmpty()) throw new Exception("没有读取到登录状态，请完成登录后重试");
        String name = profile != null ? profile.optString("nickname", "") : "";
        prefs(context).edit().putString("uid", uid).putString("nickname", name).apply();

        String body = get("https://music.163.com/api/user/playlist/?offset=0&limit=100&uid="
                + URLEncoder.encode(uid, "UTF-8"), cookie);
        JSONObject o = new JSONObject(body);
        JSONArray list = o.optJSONArray("playlist");
        List<Playlist> result = new ArrayList<>();
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                JSONObject p = list.optJSONObject(i);
                if (p == null) continue;
                Playlist item = new Playlist();
                item.id = p.optString("id");
                item.name = p.optString("name", "未命名歌单");
                item.trackCount = p.optInt("trackCount", 0);
                result.add(item);
            }
        }
        savePlaylists(context, result);
        return result;
    }

    public static void savePlaylists(Context context, List<Playlist> playlists) {
        JSONArray arr = new JSONArray();
        for (Playlist p : playlists) {
            JSONObject o = new JSONObject();
            try {
                o.put("id", p.id);
                o.put("name", p.name);
                o.put("count", p.trackCount);
                arr.put(o);
            } catch (Exception ignored) {
            }
        }
        prefs(context).edit().putString("cached_playlists", arr.toString()).apply();
    }

    public static List<Playlist> cachedPlaylists(Context context) {
        List<Playlist> result = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs(context).getString("cached_playlists", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Playlist p = new Playlist();
                p.id = o.optString("id");
                p.name = o.optString("name", "未命名歌单");
                p.trackCount = o.optInt("count", 0);
                if (!p.id.isEmpty()) result.add(p);
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    public static String selectedId(Context context) {
        return prefs(context).getString("selected_id", "");
    }

    public static int getCacheLimit(Context context) {
        return Math.max(50, prefs(context).getInt("cache_limit", 500));
    }

    public static void setCacheLimit(Context context, int limit) {
        prefs(context).edit().putInt("cache_limit", Math.max(50, limit)).apply();
        pruneCaches(context);
    }

    private static void pruneCaches(Context context) {
        int limit = getCacheLimit(context);
        SharedPreferences sp = prefs(context);
        SharedPreferences.Editor editor = null;
        for (String key : sp.getAll().keySet()) {
            if (!key.startsWith("tracks_")) continue;
            try {
                JSONArray old = new JSONArray(sp.getString(key, "[]"));
                if (old.length() <= limit) continue;
                JSONArray cut = new JSONArray();
                for (int i = 0; i < limit; i++) cut.put(old.get(i));
                if (editor == null) editor = sp.edit();
                editor.putString(key, cut.toString());
            } catch (Exception ignored) {
            }
        }
        if (editor != null) editor.apply();
    }

    public static void saveTracksCache(Context context, String key, List<Track> tracks) {
        if (key == null || key.isEmpty()) return;
        JSONArray arr = new JSONArray();
        int count = tracks.size();
        for (int i = 0; i < count; i++) {
            Track t = tracks.get(i);
            JSONObject o = new JSONObject();
            try {
                o.put("id", t.id);
                o.put("name", t.name);
                o.put("artist", t.artist);
                arr.put(o);
            } catch (Exception ignored) {
            }
        }
        prefs(context).edit().putString("tracks_" + key, arr.toString()).apply();
    }

    public static List<Track> cachedTracks(Context context, String key) {
        List<Track> result = new ArrayList<>();
        if (key == null || key.isEmpty()) return result;
        try {
            JSONArray arr = new JSONArray(prefs(context).getString("tracks_" + key, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Track t = new Track();
                t.id = o.optString("id");
                t.name = o.optString("name");
                t.artist = o.optString("artist");
                if (!t.id.isEmpty()) result.add(t);
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    /** Resolve a full playable URL using the logged-in web session. */
    public static String resolvePlayUrl(Context context, Track track) {
        return resolvePlayUrl(cookie(context), track);
    }

    /** Cookie is read on the UI thread; this method is safe on a worker thread. */
    public static String resolvePlayUrl(String cookie, Track track) {
        if (track == null || track.id == null || track.id.isEmpty()) return null;
        String url = NetEaseWebApi.resolveSongUrl(cookie == null ? "" : cookie, track.id);
        if (url != null && !url.isEmpty()) return url;
        // Last-resort public endpoint. Without a VIP session it may be a
        // 45-second preview or a 404, but it keeps free tracks playable.
        return "https://music.163.com/song/media/outer/url?id=" + track.id + ".mp3";
    }

    public static List<Track> searchTracks(Context context, String keyword) throws Exception {
        String query = keyword == null ? "" : keyword.trim();
        if (query.isEmpty()) throw new Exception("请输入歌名或歌手");
        String cookie = cookie(context);
        String body = get("https://music.163.com/api/search/get?s="
                + URLEncoder.encode(query, "UTF-8") + "&type=1&offset=0&limit=30", cookie);
        JSONObject o = new JSONObject(body);
        JSONObject result = o.optJSONObject("result");
        JSONArray songs = result == null ? null : result.optJSONArray("songs");
        List<Track> list = new ArrayList<>();
        if (songs != null) {
            for (int i = 0; i < songs.length(); i++) {
                JSONObject t = songs.optJSONObject(i);
                if (t == null) continue;
                Track track = new Track();
                track.id = t.optString("id");
                track.name = t.optString("name", "未知歌曲");
                JSONArray ar = t.optJSONArray("artists");
                if (ar == null) ar = t.optJSONArray("ar");
                StringBuilder artists = new StringBuilder();
                if (ar != null) {
                    for (int j = 0; j < ar.length(); j++) {
                        JSONObject artist = ar.optJSONObject(j);
                        if (artist == null) continue;
                        if (artists.length() > 0) artists.append(" / ");
                        artists.append(artist.optString("name", ""));
                    }
                }
                track.artist = artists.length() == 0 ? "未知歌手" : artists.toString();
                if (!track.id.isEmpty()) list.add(track);
            }
        }
        return list;
    }

    public static List<Track> fetchTracks(Context context, String playlistId) throws Exception {
        String cookie = cookie(context);
        if (cookie == null) cookie = "";
        String body = get("https://music.163.com/api/v6/playlist/detail?id="
                + URLEncoder.encode(playlistId, "UTF-8") + "&n=1000", cookie);
        JSONObject o = new JSONObject(body);
        JSONObject playlist = o.optJSONObject("playlist");
        if (playlist == null) throw new Exception("歌单读取失败");
        JSONArray tracks = playlist.optJSONArray("tracks");
        List<Track> result = new ArrayList<>();
        if (tracks != null) {
            for (int i = 0; i < tracks.length(); i++) {
                JSONObject t = tracks.optJSONObject(i);
                if (t == null) continue;
                Track track = new Track();
                track.id = t.optString("id");
                track.name = t.optString("name", "未知歌曲");
                JSONArray ar = t.optJSONArray("ar");
                if (ar == null) ar = t.optJSONArray("artists");
                StringBuilder artists = new StringBuilder();
                if (ar != null) {
                    for (int j = 0; j < ar.length(); j++) {
                        JSONObject artist = ar.optJSONObject(j);
                        if (artist == null) continue;
                        if (artists.length() > 0) artists.append(" / ");
                        artists.append(artist.optString("name", ""));
                    }
                }
                track.artist = artists.length() == 0 ? "未知歌手" : artists.toString();
                if (!track.id.isEmpty()) result.add(track);
            }
        }
        if (result.isEmpty()) throw new Exception("这个歌单没有可读取的歌曲");
        return result;
    }

    public static void saveSelection(Context context, String id, String name, List<Track> tracks) {
        saveSelection(context, id, name, tracks, 0);
    }

    public static void saveSelection(Context context, String id, String name,
                                     List<Track> tracks, int startIndex) {
        if (tracks == null || tracks.isEmpty()) return;
        int start = Math.max(0, Math.min(startIndex, tracks.size() - 1));
        JSONArray arr = new JSONArray();
        for (Track t : tracks) {
            JSONObject o = new JSONObject();
            try {
                o.put("id", t.id);
                o.put("name", t.name);
                o.put("artist", t.artist);
                arr.put(o);
            } catch (Exception ignored) {
            }
        }
        saveTracksCache(context, id, tracks);
        prefs(context).edit()
                .putString("selected_id", id)
                .putString("selected_name", name)
                .putInt("selected_start_index", start)
                .putString("selected_start_name", tracks.get(start).name)
                .putString("selected_tracks", arr.toString())
                .apply();
    }

    public static String selectedName(Context context) {
        return prefs(context).getString("selected_name", "");
    }

    public static int selectedStartIndex(Context context) {
        return Math.max(0, prefs(context).getInt("selected_start_index", 0));
    }

    public static String selectedStartName(Context context) {
        return prefs(context).getString("selected_start_name", "");
    }

    public static List<Track> selectedTracks(Context context) {
        List<Track> result = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(prefs(context).getString("selected_tracks", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Track t = new Track();
                t.id = o.optString("id");
                t.name = o.optString("name");
                t.artist = o.optString("artist");
                result.add(t);
            }
        } catch (Exception ignored) {
        }
        return result;
    }

    public static void clearSelection(Context context) {
        prefs(context).edit().remove("selected_id").remove("selected_name")
                .remove("selected_tracks").apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static String get(String url, String cookie) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(12000);
        conn.setReadTimeout(15000);
        conn.setRequestMethod("GET");
        conn.setRequestProperty("User-Agent", UA);
        conn.setRequestProperty("Referer", "https://music.163.com/");
        if (cookie != null && !cookie.isEmpty()) conn.setRequestProperty("Cookie", cookie);
        int code = conn.getResponseCode();
        InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
        if (in == null) throw new Exception("网络请求失败：" + code);
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) sb.append(line);
        reader.close();
        conn.disconnect();
        if (code < 200 || code >= 300) throw new Exception("网易云请求失败：" + code);
        return sb.toString();
    }
}
