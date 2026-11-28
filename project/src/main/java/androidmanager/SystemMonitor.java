package androidmanager;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Build;
import android.os.Debug;
import android.os.Process;
import android.os.SystemClock;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public class SystemMonitor {

    private static final double MB = 1024.0 * 1024.0;

    private static final Object cpuLock = new Object();
    private static long lastCpuTime = -1;
    private static long lastWallTime = -1;
    private static double lastCpuUsage = 0;

    private static volatile Thread thread = null;
    private static volatile boolean running = false;
    private static volatile int interval = 1000;
    private static volatile String latest = "{}";
    private static volatile int samples = 0;

    private static List<File> thermalZones = null;

    private static String readLine(String path) {
        BufferedReader reader = null;
        try {
            reader = new BufferedReader(new FileReader(path));
            String line = reader.readLine();
            return line == null ? null : line.trim();
        } catch (Exception e) {
            return null;
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Exception e) {
                }
            }
        }
    }

    private static String readAll(String path, int maxLines) {
        BufferedReader reader = null;
        StringBuilder builder = new StringBuilder();
        try {
            reader = new BufferedReader(new FileReader(path));
            String line;
            int count = 0;
            while ((line = reader.readLine()) != null && count++ < maxLines)
                builder.append(line).append('\n');
            return builder.toString();
        } catch (Exception e) {
            return null;
        } finally {
            if (reader != null) {
                try {
                    reader.close();
                } catch (Exception e) {
                }
            }
        }
    }

    private static long readLong(String path, long fallback) {
        String line = readLine(path);
        if (line == null)
            return fallback;

        try {
            return Long.parseLong(line.split("\\s+")[0]);
        } catch (Exception e) {
            return fallback;
        }
    }

    private static List<Integer> parseRange(String value) {
        List<Integer> result = new ArrayList<>();
        if (value == null || value.isEmpty())
            return result;

        for (String part : value.split(",")) {
            part = part.trim();
            if (part.isEmpty())
                continue;

            try {
                int dash = part.indexOf('-');
                if (dash < 0) {
                    result.add(Integer.parseInt(part));
                } else {
                    int from = Integer.parseInt(part.substring(0, dash));
                    int to = Integer.parseInt(part.substring(dash + 1));
                    for (int i = from; i <= to; i++)
                        result.add(i);
                }
            } catch (Exception e) {
            }
        }
        return result;
    }

    private static List<Integer> possibleCores() {
        List<Integer> cores = parseRange(readLine("/sys/devices/system/cpu/possible"));
        if (cores.isEmpty())
            for (int i = 0; i < Runtime.getRuntime().availableProcessors(); i++)
                cores.add(i);
        return cores;
    }

    private static double round(double value, int digits) {
        double scale = Math.pow(10, digits);
        return Math.round(value * scale) / scale;
    }

    public static int getCoreCount() {
        return possibleCores().size();
    }

    public static int getOnlineCoreCount() {
        List<Integer> online = parseRange(readLine("/sys/devices/system/cpu/online"));
        return online.isEmpty() ? Runtime.getRuntime().availableProcessors() : online.size();
    }

    public static String getCoreFrequencies() {
        JSONArray result = new JSONArray();
        for (int core : possibleCores()) {
            long khz = readLong("/sys/devices/system/cpu/cpu" + core + "/cpufreq/scaling_cur_freq", -1);
            result.put(khz > 0 ? (int) (khz / 1000) : 0);
        }
        return result.toString();
    }

    public static String getCpuInfo() {
        JSONObject json = new JSONObject();
        try {
            List<Integer> cores = possibleCores();
            List<Integer> online = parseRange(readLine("/sys/devices/system/cpu/online"));
            JSONArray list = new JSONArray();
            JSONObject clusters = new JSONObject();

            for (int core : cores) {
                String base = "/sys/devices/system/cpu/cpu" + core + "/cpufreq/";
                JSONObject item = new JSONObject();
                long max = readLong(base + "cpuinfo_max_freq", -1);
                item.put("core", core);
                item.put("online", online.isEmpty() || online.contains(core));
                item.put("current", Math.max(0, readLong(base + "scaling_cur_freq", 0) / 1000));
                item.put("min", Math.max(0, readLong(base + "cpuinfo_min_freq", 0) / 1000));
                item.put("max", Math.max(0, max / 1000));
                String governor = readLine(base + "scaling_governor");
                item.put("governor", governor == null ? "" : governor);
                list.put(item);

                if (max > 0) {
                    String key = String.valueOf(max / 1000);
                    clusters.put(key, clusters.optInt(key, 0) + 1);
                }
            }

            json.put("cores", cores.size());
            json.put("online", online.isEmpty() ? cores.size() : online.size());
            json.put("hardware", Build.HARDWARE);
            json.put("board", Build.BOARD);
            json.put("socManufacturer", Build.VERSION.SDK_INT >= 31 ? Build.SOC_MANUFACTURER : "");
            json.put("socModel", Build.VERSION.SDK_INT >= 31 ? Build.SOC_MODEL : "");
            json.put("abi", Build.VERSION.SDK_INT >= 21 ? Build.SUPPORTED_ABIS[0] : "");
            json.put("is64Bit", Build.VERSION.SDK_INT >= 21 && Build.SUPPORTED_64_BIT_ABIS.length > 0);
            json.put("clusters", clusters);
            json.put("list", list);
        } catch (Exception e) {
        }
        return json.toString();
    }

    public static double getAppCpuUsage() {
        synchronized (cpuLock) {
            long cpu = Process.getElapsedCpuTime();
            long wall = SystemClock.elapsedRealtime();

            if (lastCpuTime < 0) {
                lastCpuTime = cpu;
                lastWallTime = wall;
                return lastCpuUsage;
            }

            if (wall - lastWallTime >= 100) {
                double cores = Math.max(1, Runtime.getRuntime().availableProcessors());
                double usage = (cpu - lastCpuTime) * 100.0 / ((wall - lastWallTime) * cores);
                lastCpuUsage = round(Math.max(0, Math.min(100, usage)), 1);
                lastCpuTime = cpu;
                lastWallTime = wall;
            }
            return lastCpuUsage;
        }
    }

    private static synchronized List<File> zones() {
        if (thermalZones != null)
            return thermalZones;

        thermalZones = new ArrayList<>();
        File root = new File("/sys/class/thermal");
        File[] files = root.listFiles();
        if (files == null)
            return thermalZones;

        java.util.Arrays.sort(files);
        for (File file : files)
            if (file.getName().startsWith("thermal_zone") && new File(file, "temp").canRead())
                thermalZones.add(file);

        return thermalZones;
    }

    private static double celsius(long raw) {
        if (raw == Long.MIN_VALUE)
            return Double.NaN;

        double value = raw;
        if (Math.abs(value) >= 1000)
            value /= 1000.0;
        else if (Math.abs(value) >= 200)
            value /= 10.0;
        return round(value, 1);
    }

    public static String getThermalZones() {
        JSONArray result = new JSONArray();
        for (File zone : zones()) {
            try {
                double temp = celsius(readLong(new File(zone, "temp").getPath(), Long.MIN_VALUE));
                if (Double.isNaN(temp) || temp < -40 || temp > 200)
                    continue;

                String type = readLine(new File(zone, "type").getPath());
                JSONObject item = new JSONObject();
                item.put("zone", zone.getName());
                item.put("type", type == null ? zone.getName() : type);
                item.put("temperature", temp);
                result.put(item);
            } catch (Exception e) {
            }
        }
        return result.toString();
    }

    private static double findTemperature(String[] keys) {
        double best = Double.NaN;
        for (File zone : zones()) {
            String type = readLine(new File(zone, "type").getPath());
            if (type == null)
                continue;

            String lower = type.toLowerCase(Locale.ROOT);
            boolean match = false;
            for (String key : keys) {
                if (lower.contains(key)) {
                    match = true;
                    break;
                }
            }

            if (!match)
                continue;

            double temp = celsius(readLong(new File(zone, "temp").getPath(), Long.MIN_VALUE));
            if (!Double.isNaN(temp) && temp > 0 && temp < 150 && (Double.isNaN(best) || temp > best))
                best = temp;
        }
        return Double.isNaN(best) ? -1 : best;
    }

    public static double getCpuTemperature() {
        return findTemperature(new String[] { "cpu", "tsens", "mtktscpu", "soc_thermal", "apss", "cluster", "big", "little", "exynos", "tcpu" });
    }

    public static double getGpuTemperature() {
        return findTemperature(new String[] { "gpu", "mali", "adreno", "g3d" });
    }

    public static double getSkinTemperature() {
        return findTemperature(new String[] { "skin", "xo_therm", "quiet_therm", "back_therm", "shell", "case" });
    }

    public static String getAppMemory() {
        JSONObject json = new JSONObject();
        try {
            Runtime runtime = Runtime.getRuntime();
            Debug.MemoryInfo info = new Debug.MemoryInfo();
            Debug.getMemoryInfo(info);

            json.put("totalPss", round(info.getTotalPss() / 1024.0, 2));
            json.put("javaPss", round(info.dalvikPss / 1024.0, 2));
            json.put("nativePss", round(info.nativePss / 1024.0, 2));
            json.put("otherPss", round(info.otherPss / 1024.0, 2));
            json.put("javaHeapUsed", round((runtime.totalMemory() - runtime.freeMemory()) / MB, 2));
            json.put("javaHeapMax", round(runtime.maxMemory() / MB, 2));
            json.put("nativeHeapUsed", round(Debug.getNativeHeapAllocatedSize() / MB, 2));
            json.put("nativeHeapSize", round(Debug.getNativeHeapSize() / MB, 2));

            Context ctx = Utils.context();
            ActivityManager am = ctx != null ? (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE) : null;
            json.put("memoryClass", am != null ? am.getMemoryClass() : 0);
            json.put("largeMemoryClass", am != null ? am.getLargeMemoryClass() : 0);
        } catch (Exception e) {
        }
        return json.toString();
    }

    public static String getSystemMemory() {
        JSONObject json = new JSONObject();
        try {
            Context ctx = Utils.context();
            ActivityManager am = ctx != null ? (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE) : null;
            if (am != null) {
                ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(info);
                json.put("total", round(info.totalMem / MB, 2));
                json.put("available", round(info.availMem / MB, 2));
                json.put("threshold", round(info.threshold / MB, 2));
                json.put("lowMemory", info.lowMemory);
            }

            String meminfo = readAll("/proc/meminfo", 64);
            if (meminfo != null) {
                for (String line : meminfo.split("\n")) {
                    String[] parts = line.split(":");
                    if (parts.length < 2)
                        continue;

                    String key = parts[0].trim();
                    String value = parts[1].trim().split("\\s+")[0];
                    String name = null;
                    if (key.equals("Cached"))
                        name = "cached";
                    else if (key.equals("Buffers"))
                        name = "buffers";
                    else if (key.equals("SwapTotal"))
                        name = "swapTotal";
                    else if (key.equals("SwapFree"))
                        name = "swapFree";
                    else if (key.equals("MemFree"))
                        name = "free";

                    if (name != null)
                        json.put(name, round(Long.parseLong(value) / 1024.0, 2));
                }
            }
        } catch (Exception e) {
        }
        return json.toString();
    }

    public static String getProcessInfo() {
        JSONObject json = new JSONObject();
        try {
            json.put("pid", Process.myPid());
            json.put("uid", Process.myUid());
            json.put("cpuTime", Process.getElapsedCpuTime());
            json.put("startTime", Build.VERSION.SDK_INT >= 24 ? SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime() : -1);
            json.put("is64Bit", Build.VERSION.SDK_INT >= 23 && Process.is64Bit());
            json.put("threads", Thread.activeCount());

            String status = readAll("/proc/self/status", 64);
            if (status != null) {
                for (String line : status.split("\n")) {
                    if (line.startsWith("Threads:"))
                        json.put("nativeThreads", Integer.parseInt(line.substring(8).trim()));
                    else if (line.startsWith("VmRSS:"))
                        json.put("rss", round(Long.parseLong(line.substring(6).trim().split("\\s+")[0]) / 1024.0, 2));
                }
            }

            File fd = new File("/proc/self/fd");
            String[] fds = fd.list();
            json.put("openFiles", fds == null ? -1 : fds.length);
        } catch (Exception e) {
        }
        return json.toString();
    }

    public static String getKernelInfo() {
        JSONObject json = new JSONObject();
        try {
            String version = System.getProperty("os.version");
            json.put("release", version == null ? "" : version);
            String full = readLine("/proc/version");
            json.put("version", full == null ? "" : full);
            json.put("arch", System.getProperty("os.arch", ""));
            json.put("uptime", SystemClock.elapsedRealtime());
            json.put("awakeTime", SystemClock.uptimeMillis());

            String enforce = readLine("/sys/fs/selinux/enforce");
            json.put("selinux", enforce == null ? "unknown" : (enforce.equals("1") ? "enforcing" : "permissive"));

            String load = readLine("/proc/loadavg");
            JSONArray loads = new JSONArray();
            if (load != null) {
                String[] parts = load.split("\\s+");
                for (int i = 0; i < Math.min(3, parts.length); i++)
                    loads.put(Double.parseDouble(parts[i]));
            }
            json.put("loadAverage", loads);
        } catch (Exception e) {
        }
        return json.toString();
    }

    private static String sample() {
        JSONObject json = new JSONObject();
        try {
            json.put("time", System.currentTimeMillis());
            json.put("cpuUsage", getAppCpuUsage());
            json.put("frequencies", new JSONArray(getCoreFrequencies()));
            json.put("cpuTemperature", getCpuTemperature());
            json.put("gpuTemperature", getGpuTemperature());

            Runtime runtime = Runtime.getRuntime();
            json.put("javaHeapUsed", round((runtime.totalMemory() - runtime.freeMemory()) / MB, 2));
            json.put("nativeHeapUsed", round(Debug.getNativeHeapAllocatedSize() / MB, 2));

            Context ctx = Utils.context();
            ActivityManager am = ctx != null ? (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE) : null;
            if (am != null) {
                ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(info);
                json.put("systemAvailable", round(info.availMem / MB, 2));
                json.put("lowMemory", info.lowMemory);
            }

            String status = readAll("/proc/self/status", 64);
            if (status != null) {
                for (String line : status.split("\n")) {
                    if (line.startsWith("VmRSS:")) {
                        json.put("rss", round(Long.parseLong(line.substring(6).trim().split("\\s+")[0]) / 1024.0, 2));
                        break;
                    }
                }
            }

            json.put("thermalStatus", Device.getThermalStatus());
        } catch (Exception e) {
        }
        return json.toString();
    }

    public static synchronized void start(int intervalMs) {
        interval = Math.max(100, intervalMs);
        if (running)
            return;

        running = true;
        getAppCpuUsage();
        thread = new Thread(() -> {
            while (running) {
                try {
                    Thread.sleep(interval);
                } catch (InterruptedException e) {
                    break;
                }

                if (!running)
                    break;

                latest = sample();
                samples++;
            }
        }, "AndroidManager-Monitor");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    public static synchronized void stop() {
        running = false;
        if (thread != null)
            thread.interrupt();
        thread = null;
    }

    public static boolean isRunning() {
        return running;
    }

    public static int getSampleCount() {
        return samples;
    }

    public static String getLatest() {
        return latest;
    }

    public static String getSnapshot() {
        return sample();
    }
}
