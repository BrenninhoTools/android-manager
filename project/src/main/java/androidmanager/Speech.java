package androidmanager;

import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import org.json.JSONArray;

public class Speech {

    public static final int STATE_IDLE = 0;
    public static final int STATE_INITIALIZING = 1;
    public static final int STATE_READY = 2;
    public static final int STATE_FAILED = 3;

    private static TextToSpeech tts = null;
    private static volatile int state = STATE_IDLE;
    private static volatile boolean speaking = false;
    private static volatile int finished = 0;
    private static int counter = 0;
    private static String pendingText = null;
    private static boolean pendingFlush = true;
    private static float pitch = 1f;
    private static float rate = 1f;
    private static String language = "";

    public static synchronized void init() {
        if (tts != null || state == STATE_INITIALIZING)
            return;

        Context ctx = Utils.context();
        if (ctx == null) {
            state = STATE_FAILED;
            return;
        }

        state = STATE_INITIALIZING;
        tts = new TextToSpeech(ctx, new TextToSpeech.OnInitListener() {
            @Override
            public void onInit(int status) {
                synchronized (Speech.class) {
                    if (status != TextToSpeech.SUCCESS) {
                        state = STATE_FAILED;
                        return;
                    }

                    state = STATE_READY;
                    tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                        @Override
                        public void onStart(String id) {
                            speaking = true;
                        }

                        @Override
                        public void onDone(String id) {
                            speaking = false;
                            finished++;
                        }

                        @Override
                        @SuppressWarnings("deprecation")
                        public void onError(String id) {
                            speaking = false;
                            finished++;
                        }

                        @Override
                        public void onStop(String id, boolean interrupted) {
                            speaking = false;
                            finished++;
                        }
                    });
                    applySettings();

                    if (pendingText != null) {
                        String text = pendingText;
                        pendingText = null;
                        speakNow(text, pendingFlush);
                    }
                }
            }
        });
    }

    private static void applySettings() {
        if (tts == null || state != STATE_READY)
            return;

        tts.setPitch(pitch);
        tts.setSpeechRate(rate);

        if (language != null && language.length() > 0 && Build.VERSION.SDK_INT >= 21)
            tts.setLanguage(Locale.forLanguageTag(language));
    }

    @SuppressWarnings("deprecation")
    private static void speakNow(String text, boolean flush) {
        int mode = flush ? TextToSpeech.QUEUE_FLUSH : TextToSpeech.QUEUE_ADD;
        String id = "androidmanager_" + (++counter);
        speaking = true;

        if (Build.VERSION.SDK_INT >= 21) {
            tts.speak(text, mode, new Bundle(), id);
        } else {
            java.util.HashMap<String, String> params = new java.util.HashMap<>();
            params.put(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, id);
            tts.speak(text, mode, params);
        }
    }

    public static synchronized boolean speak(String text, boolean flush) {
        if (text == null)
            return false;

        if (tts == null)
            init();

        if (state == STATE_FAILED)
            return false;

        if (state != STATE_READY) {
            pendingText = text;
            pendingFlush = flush;
            return true;
        }

        speakNow(text, flush);
        return true;
    }

    public static synchronized void stop() {
        pendingText = null;
        if (tts != null && state == STATE_READY)
            tts.stop();
        speaking = false;
    }

    public static synchronized void shutdown() {
        if (tts != null)
            tts.shutdown();
        tts = null;
        state = STATE_IDLE;
        speaking = false;
    }

    public static int getState() {
        return state;
    }

    public static boolean isSpeaking() {
        return speaking || pendingText != null;
    }

    public static int getFinishedCount() {
        return finished;
    }

    public static synchronized void setPitch(float value) {
        pitch = Math.max(0.1f, value);
        applySettings();
    }

    public static synchronized void setRate(float value) {
        rate = Math.max(0.1f, value);
        applySettings();
    }

    public static synchronized boolean setLanguage(String tag) {
        language = tag == null ? "" : tag;
        if (tts == null || state != STATE_READY || Build.VERSION.SDK_INT < 21)
            return true;

        int result = tts.setLanguage(Locale.forLanguageTag(language));
        return result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED;
    }

    public static synchronized String getLanguages() {
        JSONArray result = new JSONArray();
        if (tts == null || state != STATE_READY || Build.VERSION.SDK_INT < 21)
            return result.toString();

        try {
            Set<String> tags = new TreeSet<>();
            Set<Locale> locales = tts.getAvailableLanguages();
            if (locales != null)
                for (Locale locale : locales)
                    tags.add(locale.toLanguageTag());
            for (String tag : tags)
                result.put(tag);
        } catch (Exception e) {
        }
        return result.toString();
    }
}
