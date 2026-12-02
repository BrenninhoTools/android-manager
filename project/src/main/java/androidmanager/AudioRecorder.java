package androidmanager;

import android.content.Context;
import android.content.pm.PackageManager;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;
import java.io.File;
import org.haxe.lime.HaxeObject;

public class AudioRecorder {
    private static MediaRecorder recorder = null;
    private static String outputPath = null;
    private static long startedAt = 0;
    private static long pausedAt = 0;
    private static long pausedTotal = 0;
    private static boolean paused = false;
    private static HaxeObject listener = null;

    public static void setListener(HaxeObject object) {
        listener = object;
    }

    public static boolean isAvailable() {
        Context context = Utils.context();
        return context != null && context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_MICROPHONE);
    }

    public static boolean hasPermission() {
        return PermissionManager.hasPermission("android.permission.RECORD_AUDIO");
    }

    public static boolean isRecording() {
        return recorder != null;
    }

    public static boolean isPaused() {
        return recorder != null && paused;
    }

    private static int audioSource(String source) {
        if ("voice".equals(source))
            return MediaRecorder.AudioSource.VOICE_RECOGNITION;
        if ("communication".equals(source))
            return MediaRecorder.AudioSource.VOICE_COMMUNICATION;
        if ("camcorder".equals(source))
            return MediaRecorder.AudioSource.CAMCORDER;
        if ("unprocessed".equals(source) && Build.VERSION.SDK_INT >= 24)
            return MediaRecorder.AudioSource.UNPROCESSED;
        if ("performance".equals(source) && Build.VERSION.SDK_INT >= 29)
            return MediaRecorder.AudioSource.VOICE_PERFORMANCE;
        return MediaRecorder.AudioSource.MIC;
    }

    @SuppressWarnings("deprecation")
    private static MediaRecorder create() {
        Context context = Utils.context();
        if (Build.VERSION.SDK_INT >= 31 && context != null)
            return new MediaRecorder(context);
        return new MediaRecorder();
    }

    public static String start(String path, String format, String source, int sampleRate, int bitRate, int channels, int maxDurationMs) {
        if (recorder != null)
            return "Already recording";
        if (!isAvailable())
            return "No microphone";
        if (!hasPermission())
            return "Permission denied";
        if (path == null || path.isEmpty())
            return "No output path";

        File file = new File(path);
        File parent = file.getParentFile();
        if (parent != null && !parent.exists())
            parent.mkdirs();

        MediaRecorder created = create();
        try {
            created.setAudioSource(audioSource(source));
            if ("amr".equals(format)) {
                created.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP);
                created.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
            } else if ("opus".equals(format) && Build.VERSION.SDK_INT >= 29) {
                created.setOutputFormat(MediaRecorder.OutputFormat.OGG);
                created.setAudioEncoder(MediaRecorder.AudioEncoder.OPUS);
            } else {
                created.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
                created.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            }
            if (!"amr".equals(format)) {
                if (sampleRate > 0)
                    created.setAudioSamplingRate(sampleRate);
                if (bitRate > 0)
                    created.setAudioEncodingBitRate(bitRate);
                if (channels > 0)
                    created.setAudioChannels(channels);
            }
            if (maxDurationMs > 0)
                created.setMaxDuration(maxDurationMs);
            created.setOutputFile(file.getAbsolutePath());
            created.setOnInfoListener((mr, what, extra) -> {
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED || what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED) {
                    String finished = stop();
                    notifyListener("onLimit", finished);
                }
            });
            created.setOnErrorListener((mr, what, extra) -> {
                cancel();
                notifyListener("onError", "Recorder error " + what);
            });
            created.prepare();
            created.start();
        } catch (Exception e) {
            Log.e(Utils.LOG_TAG, e.toString());
            try {
                created.release();
            } catch (Exception ignored) {}
            return e.getMessage() != null ? e.getMessage() : e.toString();
        }

        recorder = created;
        outputPath = file.getAbsolutePath();
        startedAt = SystemClock.elapsedRealtime();
        pausedTotal = 0;
        paused = false;
        return "";
    }

    public static String stop() {
        MediaRecorder current = recorder;
        String path = outputPath;
        recorder = null;
        outputPath = null;
        paused = false;
        if (current == null)
            return "";
        boolean ok = true;
        try {
            current.stop();
        } catch (Exception e) {
            ok = false;
        }
        try {
            current.release();
        } catch (Exception ignored) {}
        if (!ok && path != null) {
            new File(path).delete();
            return "";
        }
        return path != null ? path : "";
    }

    public static void cancel() {
        String path = outputPath;
        stop();
        if (path != null)
            new File(path).delete();
    }

    public static boolean pause() {
        if (recorder == null || paused || Build.VERSION.SDK_INT < 24)
            return false;
        try {
            recorder.pause();
            paused = true;
            pausedAt = SystemClock.elapsedRealtime();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean resume() {
        if (recorder == null || !paused || Build.VERSION.SDK_INT < 24)
            return false;
        try {
            recorder.resume();
            paused = false;
            pausedTotal += SystemClock.elapsedRealtime() - pausedAt;
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static double getLevel() {
        if (recorder == null || paused)
            return 0;
        try {
            return Math.min(1.0, recorder.getMaxAmplitude() / 32767.0);
        } catch (Exception e) {
            return 0;
        }
    }

    public static double getDuration() {
        if (recorder == null)
            return 0;
        long now = paused ? pausedAt : SystemClock.elapsedRealtime();
        return Math.max(0, now - startedAt - pausedTotal);
    }

    private static void notifyListener(String method, String value) {
        HaxeObject target = listener;
        if (target == null)
            return;
        try {
            target.call(method, new Object[]{ value });
        } catch (Exception e) {
            Log.e(Utils.LOG_TAG, e.toString());
        }
    }
}
