package androidmanager;

import android.app.ActivityManager;
import android.app.ApplicationExitInfo;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.os.Process;
import android.util.Log;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONObject;

public class Crashes {

    private static final int MAX_BREADCRUMBS = 64;
    private static final int MAX_REPORTS = 20;
    private static final int MAX_TRACE = 512 * 1024;
    private static final Charset UTF8 = Charset.forName("UTF-8");

    private static final Object lock = new Object();
    private static final ArrayDeque<String> breadcrumbs = new ArrayDeque<String>();
    private static JSONObject keys = new JSONObject();
    private static Thread.UncaughtExceptionHandler previous = null;
    private static boolean installed = false;
    private static String state = "";

    private static File folder() {
        Context ctx = Utils.context();
        if (ctx == null)
            return null;
        File dir = new File(ctx.getFilesDir(), "android-manager/crashes");
        if (!dir.exists())
            dir.mkdirs();
        return dir;
    }

    public static boolean install() {
        synchronized (lock) {
            if (installed)
                return true;

            previous = Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
                @Override
                public void uncaughtException(Thread thread, Throwable error) {
                    try {
                        write("java", thread != null ? thread.getName() : "", String.valueOf(error), Log.getStackTraceString(error));
                    } catch (Throwable ignored) {
                    }

                    if (previous != null) {
                        previous.uncaughtException(thread, error);
                    } else {
                        Process.killProcess(Process.myPid());
                        System.exit(10);
                    }
                }
            });

            installed = true;
            return true;
        }
    }

    public static boolean isInstalled() {
        return installed;
    }

    public static void breadcrumb(String text) {
        if (text == null)
            return;
        synchronized (lock) {
            breadcrumbs.addLast(timeStamp(System.currentTimeMillis()) + " " + text);
            while (breadcrumbs.size() > MAX_BREADCRUMBS)
                breadcrumbs.removeFirst();
        }
    }

    public static String getBreadcrumbs() {
        synchronized (lock) {
            return new JSONArray(breadcrumbs).toString();
        }
    }

    public static void clearBreadcrumbs() {
        synchronized (lock) {
            breadcrumbs.clear();
        }
    }

    public static void setKey(String key, String value) {
        if (key == null)
            return;
        synchronized (lock) {
            try {
                if (value == null)
                    keys.remove(key);
                else
                    keys.put(key, value);
            } catch (Exception e) {
            }
        }
    }

    public static void clearKeys() {
        synchronized (lock) {
            keys = new JSONObject();
        }
    }

    public static boolean setState(String value) {
        state = value != null ? value : "";
        if (Build.VERSION.SDK_INT < 30)
            return false;

        try {
            ActivityManager am = activityManager();
            if (am == null)
                return false;
            byte[] bytes = state.getBytes(UTF8);
            if (bytes.length > 128)
                bytes = Arrays.copyOf(bytes, 128);
            am.setProcessStateSummary(bytes);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static String report(String type, String message, String stack) {
        return write(type != null ? type : "custom", Thread.currentThread().getName(), message, stack);
    }

    private static String write(String type, String thread, String message, String stack) {
        File dir = folder();
        if (dir == null)
            return "";

        long now = System.currentTimeMillis();
        File file = new File(dir, "crash-" + now + "-" + type + ".json");

        try {
            JSONObject json = new JSONObject();
            json.put("type", type);
            json.put("thread", thread != null ? thread : "");
            json.put("message", message != null ? message : "");
            json.put("stack", stack != null ? stack : "");
            json.put("time", now);
            json.put("date", isoDate(now));
            json.put("file", file.getName());
            json.put("state", state);
            json.put("sdk", Build.VERSION.SDK_INT);
            json.put("release", Build.VERSION.RELEASE);
            json.put("device", Build.MANUFACTURER + " " + Build.MODEL);
            json.put("abi", Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "");

            Runtime runtime = Runtime.getRuntime();
            json.put("javaMemoryUsed", runtime.totalMemory() - runtime.freeMemory());
            json.put("javaMemoryMax", runtime.maxMemory());

            Context ctx = Utils.context();
            if (ctx != null) {
                try {
                    PackageInfo info = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0);
                    json.put("appVersion", info.versionName);
                    json.put("appVersionCode", Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : versionCode(info));
                } catch (Exception e) {
                }
            }

            synchronized (lock) {
                json.put("breadcrumbs", new JSONArray(breadcrumbs));
                json.put("keys", new JSONObject(keys.toString()));
            }

            FileOutputStream output = new FileOutputStream(file);
            output.write(json.toString(2).getBytes(UTF8));
            output.flush();
            output.close();
            prune(dir);
            return file.getAbsolutePath();
        } catch (Throwable e) {
            return "";
        }
    }

    @SuppressWarnings("deprecation")
    private static long versionCode(PackageInfo info) {
        return info.versionCode;
    }

    private static File[] files() {
        File dir = folder();
        if (dir == null)
            return new File[0];
        File[] list = dir.listFiles();
        if (list == null)
            return new File[0];
        Arrays.sort(list, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return Long.compare(b.lastModified(), a.lastModified());
            }
        });
        return list;
    }

    private static void prune(File dir) {
        File[] list = files();
        for (int i = MAX_REPORTS; i < list.length; i++)
            list[i].delete();
    }

    public static int count() {
        int total = 0;
        for (File file : files())
            if (file.getName().endsWith(".json"))
                total++;
        return total;
    }

    public static String getReports() {
        JSONArray result = new JSONArray();
        for (File file : files()) {
            if (!file.getName().endsWith(".json"))
                continue;
            try {
                result.put(new JSONObject(readFile(file, MAX_TRACE)));
            } catch (Exception e) {
            }
        }
        return result.toString();
    }

    public static String getLastReport() {
        for (File file : files()) {
            if (file.getName().endsWith(".json"))
                return readFile(file, MAX_TRACE);
        }
        return "";
    }

    public static boolean deleteReport(String name) {
        File dir = folder();
        if (dir == null || name == null || name.contains("/"))
            return false;
        return new File(dir, name).delete();
    }

    public static int clearReports() {
        int removed = 0;
        for (File file : files())
            if (file.delete())
                removed++;
        return removed;
    }

    private static ActivityManager activityManager() {
        Context ctx = Utils.context();
        return ctx != null ? (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE) : null;
    }

    public static String reasonName(int reason) {
        switch (reason) {
            case 1: return "exit_self";
            case 2: return "signaled";
            case 3: return "low_memory";
            case 4: return "crash";
            case 5: return "crash_native";
            case 6: return "anr";
            case 7: return "initialization_failure";
            case 8: return "permission_change";
            case 9: return "excessive_resource_usage";
            case 10: return "user_requested";
            case 11: return "user_stopped";
            case 12: return "dependency_died";
            case 13: return "other";
            case 14: return "freezer";
            case 15: return "package_state_change";
            case 16: return "package_updated";
            default: return "unknown";
        }
    }

    public static String getExitReasons(int max) {
        JSONArray result = new JSONArray();
        if (Build.VERSION.SDK_INT < 30)
            return result.toString();

        try {
            ActivityManager am = activityManager();
            Context ctx = Utils.context();
            if (am == null || ctx == null)
                return result.toString();

            List<ApplicationExitInfo> list = am.getHistoricalProcessExitReasons(ctx.getPackageName(), 0, Math.max(0, max));
            for (ApplicationExitInfo info : list) {
                JSONObject json = new JSONObject();
                json.put("reason", info.getReason());
                json.put("name", reasonName(info.getReason()));
                json.put("description", info.getDescription() != null ? info.getDescription() : "");
                json.put("importance", info.getImportance());
                json.put("pss", info.getPss());
                json.put("rss", info.getRss());
                json.put("status", info.getStatus());
                json.put("time", info.getTimestamp());
                json.put("id", String.valueOf(info.getTimestamp()));
                json.put("date", isoDate(info.getTimestamp()));
                json.put("process", info.getProcessName());
                json.put("pid", info.getPid());
                byte[] summary = info.getProcessStateSummary();
                json.put("state", summary != null ? new String(summary, UTF8) : "");
                int reason = info.getReason();
                json.put("hasTrace", reason == ApplicationExitInfo.REASON_ANR || reason == ApplicationExitInfo.REASON_CRASH_NATIVE);
                result.put(json);
            }
        } catch (Exception e) {
        }

        return result.toString();
    }

    public static String getExitTrace(String time) {
        if (Build.VERSION.SDK_INT < 30)
            return "";

        try {
            long timestamp = Long.parseLong(time);
            ActivityManager am = activityManager();
            Context ctx = Utils.context();
            if (am == null || ctx == null)
                return "";

            for (ApplicationExitInfo info : am.getHistoricalProcessExitReasons(ctx.getPackageName(), 0, 0)) {
                if (info.getTimestamp() != timestamp)
                    continue;
                InputStream stream = info.getTraceInputStream();
                if (stream == null)
                    return "";
                byte[] bytes = readAll(stream, MAX_TRACE);
                stream.close();
                if (info.getReason() == ApplicationExitInfo.REASON_CRASH_NATIVE)
                    return android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP);
                return new String(bytes, UTF8);
            }
        } catch (Exception e) {
        }

        return "";
    }

    public static String logcat(int lines, String level, boolean ownProcess) {
        StringBuilder result = new StringBuilder();
        try {
            java.util.ArrayList<String> command = new java.util.ArrayList<String>();
            command.add("logcat");
            command.add("-d");
            command.add("-v");
            command.add("threadtime");
            if (lines > 0) {
                command.add("-t");
                command.add(String.valueOf(lines));
            }
            if (ownProcess && Build.VERSION.SDK_INT >= 24)
                command.add("--pid=" + Process.myPid());
            command.add("*:" + (level != null && level.length() > 0 ? level.substring(0, 1).toUpperCase(Locale.US) : "V"));

            java.lang.Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), UTF8));
            String line;
            while ((line = reader.readLine()) != null && result.length() < MAX_TRACE)
                result.append(line).append('\n');
            reader.close();
            process.destroy();
        } catch (Exception e) {
            result.append(e.toString());
        }
        return result.toString();
    }

    public static void log(int priority, String tag, String message) {
        Log.println(Math.max(Log.VERBOSE, Math.min(Log.ASSERT, priority)), tag != null ? tag : Utils.LOG_TAG, message != null ? message : "");
    }

    private static String readFile(File file, int max) {
        try {
            FileInputStream input = new FileInputStream(file);
            byte[] bytes = readAll(input, max);
            input.close();
            return new String(bytes, UTF8);
        } catch (Exception e) {
            return "";
        }
    }

    private static byte[] readAll(InputStream input, int max) throws java.io.IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = input.read(buffer)) != -1 && output.size() < max)
            output.write(buffer, 0, Math.min(read, max - output.size()));
        return output.toByteArray();
    }

    private static String isoDate(long time) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new Date(time));
    }

    private static String timeStamp(long time) {
        return new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date(time));
    }
}
