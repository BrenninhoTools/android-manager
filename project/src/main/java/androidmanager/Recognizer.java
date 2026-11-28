package androidmanager;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;

public class Recognizer {

    public static final int STATE_IDLE = 0;
    public static final int STATE_STARTING = 1;
    public static final int STATE_LISTENING = 2;
    public static final int STATE_SPEAKING = 3;
    public static final int STATE_PROCESSING = 4;

    private static SpeechRecognizer recognizer = null;
    private static boolean onDevice = false;

    private static volatile int state = STATE_IDLE;
    private static volatile float rms = 0f;
    private static volatile String partial = "";
    private static volatile String results = "[]";
    private static volatile int partialCount = 0;
    private static volatile int resultCount = 0;
    private static volatile int errorCount = 0;
    private static volatile int lastError = 0;

    public static boolean isAvailable() {
        Context ctx = Utils.context();
        return ctx != null && SpeechRecognizer.isRecognitionAvailable(ctx);
    }

    public static boolean isOnDeviceAvailable() {
        Context ctx = Utils.context();
        return ctx != null && Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx);
    }

    public static boolean hasPermission() {
        Context ctx = Utils.context();
        if (ctx == null)
            return false;
        if (Build.VERSION.SDK_INT < 23)
            return true;
        return ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    private static String toJson(Bundle bundle) {
        JSONArray result = new JSONArray();
        if (bundle == null)
            return result.toString();

        try {
            ArrayList<String> texts = bundle.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            float[] scores = bundle.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES);
            if (texts != null) {
                for (int i = 0; i < texts.size(); i++) {
                    JSONObject item = new JSONObject();
                    item.put("text", texts.get(i));
                    item.put("confidence", scores != null && i < scores.length ? scores[i] : -1);
                    result.put(item);
                }
            }
        } catch (Exception e) {
        }
        return result.toString();
    }

    private static String first(Bundle bundle) {
        if (bundle == null)
            return "";

        ArrayList<String> texts = bundle.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
        return texts == null || texts.isEmpty() || texts.get(0) == null ? "" : texts.get(0);
    }

    private static void create(Context ctx, boolean useOnDevice) {
        if (recognizer != null && onDevice == useOnDevice)
            return;

        destroyNow();
        onDevice = useOnDevice;
        recognizer = useOnDevice && Build.VERSION.SDK_INT >= 31
            ? SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx)
            : SpeechRecognizer.createSpeechRecognizer(ctx);

        recognizer.setRecognitionListener(new RecognitionListener() {
            @Override
            public void onReadyForSpeech(Bundle params) {
                state = STATE_LISTENING;
            }

            @Override
            public void onBeginningOfSpeech() {
                state = STATE_SPEAKING;
            }

            @Override
            public void onRmsChanged(float value) {
                rms = value;
            }

            @Override
            public void onBufferReceived(byte[] buffer) {
            }

            @Override
            public void onEndOfSpeech() {
                state = STATE_PROCESSING;
            }

            @Override
            public void onError(int error) {
                lastError = error;
                errorCount++;
                rms = 0f;
                state = STATE_IDLE;
            }

            @Override
            public void onResults(Bundle bundle) {
                results = toJson(bundle);
                String text = first(bundle);
                if (!text.isEmpty())
                    partial = text;
                resultCount++;
                rms = 0f;
                state = STATE_IDLE;
            }

            @Override
            public void onPartialResults(Bundle bundle) {
                String text = first(bundle);
                if (!text.isEmpty() && !text.equals(partial)) {
                    partial = text;
                    partialCount++;
                }
            }

            @Override
            public void onEvent(int eventType, Bundle params) {
            }
        });
    }

    public static boolean start(final String language, final boolean partialResults, final int maxResults, final boolean preferOffline, final double silenceMs) {
        final Context ctx = Utils.context();
        if (ctx == null || !isAvailable() || !hasPermission())
            return false;

        state = STATE_STARTING;
        partial = "";
        rms = 0f;

        return Utils.callOnUi(() -> {
            try {
                boolean useOnDevice = preferOffline && isOnDeviceAvailable();
                create(ctx, useOnDevice);

                Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
                intent.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.getPackageName());
                intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, partialResults);
                intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, Math.max(1, maxResults));

                if (language != null && !language.isEmpty()) {
                    intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, language);
                    intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language);
                }

                if (preferOffline && Build.VERSION.SDK_INT >= 23)
                    intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);

                if (silenceMs > 0) {
                    long value = (long) silenceMs;
                    intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, value);
                    intent.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, value);
                }

                recognizer.startListening(intent);
                return true;
            } catch (Exception e) {
                lastError = SpeechRecognizer.ERROR_CLIENT;
                errorCount++;
                state = STATE_IDLE;
                return false;
            }
        }, false);
    }

    public static void stop() {
        Utils.runOnUi(() -> {
            if (recognizer != null)
                recognizer.stopListening();
        });
    }

    public static void cancel() {
        Utils.runOnUi(() -> {
            if (recognizer != null)
                recognizer.cancel();
            state = STATE_IDLE;
            rms = 0f;
        });
    }

    private static void destroyNow() {
        if (recognizer != null) {
            try {
                recognizer.destroy();
            } catch (Exception e) {
            }
        }
        recognizer = null;
    }

    public static void destroy() {
        Utils.runOnUi(() -> {
            destroyNow();
            state = STATE_IDLE;
            rms = 0f;
        });
    }

    public static int getState() {
        return state;
    }

    public static float getRms() {
        return rms;
    }

    public static String getPartial() {
        return partial;
    }

    public static String getResults() {
        return results;
    }

    public static int getPartialCount() {
        return partialCount;
    }

    public static int getResultCount() {
        return resultCount;
    }

    public static int getErrorCount() {
        return errorCount;
    }

    public static int getLastError() {
        return lastError;
    }
}
