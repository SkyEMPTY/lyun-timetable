package com.lyun.timetable;

import android.content.Context;
import android.content.Intent;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;

import java.util.Locale;

/** Shared English TTS helper. Picks an installed English voice when possible. */
public final class Pronunciation {

    private static TextToSpeech tts;
    private static boolean initialized = false;
    private static boolean englishReady = false;
    private static boolean warned = false;
    private static String pending;

    private Pronunciation() {
    }

    public static void init(Context context) {
        if (tts != null) return;
        final Context app = context.getApplicationContext();
        tts = new TextToSpeech(app, status -> {
            initialized = true;
            if (status != TextToSpeech.SUCCESS) {
                englishReady = false;
                return;
            }
            chooseEnglishVoiceAndLanguage();
            tts.setSpeechRate(0.88f);
            tts.setPitch(1.0f);
            if (pending != null) {
                String word = pending;
                pending = null;
                speakNow(app, word);
            }
        });
    }

    private static void chooseEnglishVoiceAndLanguage() {
        englishReady = false;
        try {
            Voice fallback = null;
            for (Voice voice : tts.getVoices()) {
                Locale locale = voice.getLocale();
                if (locale == null || !"en".equals(locale.getLanguage())) continue;
                if (!voice.isNetworkConnectionRequired()) {
                    tts.setVoice(voice);
                    englishReady = true;
                    break;
                }
                if (fallback == null) fallback = voice;
            }
            if (!englishReady && fallback != null) {
                tts.setVoice(fallback);
                englishReady = true;
            }
            if (!englishReady) {
                int result = tts.setLanguage(Locale.US);
                if (result == TextToSpeech.LANG_MISSING_DATA
                        || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    result = tts.setLanguage(Locale.UK);
                }
                if (result == TextToSpeech.LANG_MISSING_DATA
                        || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    result = tts.setLanguage(Locale.ENGLISH);
                }
                englishReady = result != TextToSpeech.LANG_MISSING_DATA
                        && result != TextToSpeech.LANG_NOT_SUPPORTED;
            }
        } catch (Exception ignored) {
            englishReady = false;
        }
    }

    public static void speak(Context context, String word) {
        if (word == null || word.trim().isEmpty()) return;
        init(context);
        if (!initialized) {
            pending = word.trim();
            return;
        }
        if (!englishReady) {
            chooseEnglishVoiceAndLanguage();
        }
        if (!englishReady && !warned) {
            warned = true;
            Ui.toast(context, "系统没有可用的英文语音包；已使用默认发音，可在语音设置中安装英文语音");
        }
        speakNow(context, word);
    }

    private static void speakNow(Context context, String word) {
        if (tts == null) return;
        try {
            tts.speak(word.trim(), TextToSpeech.QUEUE_FLUSH, null, "word");
        } catch (Exception e) {
            Ui.toast(context, "发音失败：" + e.getMessage());
        }
    }

    public static void openSettings(Context context) {
        try {
            Intent i = new Intent("com.android.settings.TTS_SETTINGS");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(i);
        } catch (Exception e) {
            try {
                Intent i = new Intent(android.provider.Settings.ACTION_SETTINGS);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(i);
            } catch (Exception ignored) {
            }
        }
    }
}
