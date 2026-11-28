package com.lyun.timetable;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Minimal NetEase weapi client used only for resolving a playable URL with the
 * user's own web session (so VIP tracks are not limited by the public 45s URL).
 */
public final class NetEaseWebApi {

    private static final String MODULUS =
            "00e0b509f6259df8642dbc35662901477df22677ec152b5ff68ace615bb7b725152b3ab17a876aea8a5aa76d2e417629ec4"
                    + "ee341f56135fccf695280104e0312ecbda92557c93870114af6c9d05c4f7f0c3685b7a46bee255932575cce10b424d813c"
                    + "fe4875d3e82047b97ddef52741d546b8e289dc6935b3ece0462db0a22b8e7";
    private static final String EXPONENT = "010001";
    private static final String KEY = "0CoJUm6Qyw8W8jud";
    private static final String IV = "0102030405060708";
    private static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0 Safari/537.36";

    private NetEaseWebApi() {
    }

    public static String resolveSongUrl(String cookie, String songId) {
        String csrf = cookieValue(cookie, "__csrf");
        String[] attempts = {"320000", "999000"};
        for (String br : attempts) {
            try {
                JSONObject payload = new JSONObject();
                payload.put("ids", "[" + songId + "]");
                payload.put("br", Integer.parseInt(br));
                payload.put("csrf_token", csrf == null ? "" : csrf);
                String url = weapi(cookie, "/weapi/song/enhance/player/url", payload);
                if (url != null) return url;
            } catch (Exception ignored) {
            }
        }
        try {
            JSONObject payload = new JSONObject();
            payload.put("ids", "[" + songId + "]");
            payload.put("level", "exhigh");
            payload.put("encodeType", "mp3");
            payload.put("csrf_token", csrf == null ? "" : csrf);
            String url = weapi(cookie, "/weapi/song/enhance/player/url/v1", payload);
            if (url != null) return url;
        } catch (Exception ignored) {
        }
        return null;
    }

    private static String weapi(String cookie, String path, JSONObject payload) throws Exception {
        String text = payload.toString();
        String secret = randomSecret();
        String params = aesBase64(aesBase64(text, KEY), secret);
        String encSecKey = rsa(reverse(secret));

        String body = "params=" + URLEncoder.encode(params, "UTF-8")
                + "&encSecKey=" + URLEncoder.encode(encSecKey, "UTF-8");
        HttpURLConnection conn = (HttpURLConnection) new URL("https://music.163.com" + path).openConnection();
        conn.setConnectTimeout(12000);
        conn.setReadTimeout(15000);
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        conn.setRequestProperty("User-Agent", UA);
        conn.setRequestProperty("Referer", "https://music.163.com/");
        if (cookie != null && !cookie.isEmpty()) conn.setRequestProperty("Cookie", cookie);
        try (OutputStream out = conn.getOutputStream()) {
            out.write(body.getBytes(StandardCharsets.UTF_8));
        }
        int code = conn.getResponseCode();
        InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
        if (in == null) return null;
        BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) sb.append(line);
        reader.close();
        conn.disconnect();
        if (code < 200 || code >= 300) return null;
        JSONObject result = new JSONObject(sb.toString());
        JSONArray data = result.optJSONArray("data");
        if (data == null || data.length() == 0) return null;
        JSONObject first = data.optJSONObject(0);
        if (first == null) return null;
        String url = first.optString("url", "");
        if (url == null || url.isEmpty() || "null".equals(url)) return null;
        // A non-null freeTrialInfo means this is a 45-second preview, not a full VIP URL.
        if (first.optJSONObject("freeTrialInfo") != null) return null;
        return url;
    }

    private static String randomSecret() {
        String chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder(16);
        for (int i = 0; i < 16; i++) sb.append(chars.charAt(random.nextInt(chars.length())));
        return sb.toString();
    }

    private static String aesBase64(String text, String key) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE,
                new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "AES"),
                new IvParameterSpec(IV.getBytes(StandardCharsets.UTF_8)));
        return Base64.getEncoder().encodeToString(cipher.doFinal(text.getBytes(StandardCharsets.UTF_8)));
    }

    private static String rsa(String text) {
        BigInteger message = new BigInteger(1, text.getBytes(StandardCharsets.UTF_8));
        BigInteger result = message.modPow(new BigInteger(EXPONENT, 16), new BigInteger(MODULUS, 16));
        String hex = result.toString(16);
        StringBuilder sb = new StringBuilder(256);
        for (int i = hex.length(); i < 256; i++) sb.append('0');
        sb.append(hex);
        return sb.toString();
    }

    private static String reverse(String value) {
        return new StringBuilder(value).reverse().toString();
    }

    private static String cookieValue(String cookie, String name) {
        if (cookie == null) return null;
        for (String part : cookie.split(";")) {
            String[] pair = part.trim().split("=", 2);
            if (pair.length == 2 && name.equals(pair[0])) return pair[1];
        }
        return null;
    }
}
