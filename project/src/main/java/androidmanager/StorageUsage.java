package androidmanager;

import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.content.Context;
import android.os.Build;
import android.os.Environment;
import android.os.Process;
import android.os.StatFs;
import android.os.storage.StorageManager;
import java.io.File;
import org.json.JSONObject;

public class StorageUsage {

    public static String getStats() {
        Context ctx = Utils.context();
        JSONObject json = new JSONObject();
        try {
            long app = -1;
            long data = -1;
            long cache = -1;

            if (ctx != null && Build.VERSION.SDK_INT >= 26) {
                try {
                    StorageStatsManager manager = (StorageStatsManager) ctx.getSystemService(Context.STORAGE_STATS_SERVICE);
                    if (manager != null) {
                        StorageStats stats = manager.queryStatsForUid(StorageManager.UUID_DEFAULT, Process.myUid());
                        app = stats.getAppBytes();
                        data = stats.getDataBytes();
                        cache = stats.getCacheBytes();
                    }
                } catch (Exception ignored) {
                }
            }

            if (ctx != null && data < 0) {
                data = folderSize(Build.VERSION.SDK_INT >= 24 ? ctx.getDataDir() : ctx.getFilesDir().getParentFile());
                File external = ctx.getExternalFilesDir(null);
                if (external != null)
                    data += folderSize(external.getParentFile());
            }

            if (ctx != null && cache < 0)
                cache = cacheSize(ctx);

            StatFs stat = new StatFs(Environment.getDataDirectory().getPath());
            json.put("appBytes", (double) Math.max(0, app));
            json.put("dataBytes", (double) Math.max(0, data));
            json.put("cacheBytes", (double) Math.max(0, cache));
            json.put("totalBytes", (double) (Math.max(0, app) + Math.max(0, data)));
            json.put("freeBytes", (double) stat.getAvailableBytes());
            json.put("deviceBytes", (double) stat.getTotalBytes());
        } catch (Exception e) {
            return "{}";
        }
        return json.toString();
    }

    public static double getCacheBytes() {
        Context ctx = Utils.context();
        return ctx != null ? (double) cacheSize(ctx) : 0;
    }

    public static double clearCache() {
        Context ctx = Utils.context();
        if (ctx == null)
            return 0;

        long freed = clearFolder(ctx.getCacheDir());
        if (Build.VERSION.SDK_INT >= 21)
            freed += clearFolder(ctx.getCodeCacheDir());
        File[] external = ctx.getExternalCacheDirs();
        if (external != null)
            for (File dir : external)
                freed += clearFolder(dir);
        return (double) freed;
    }

    public static double getFolderSize(String path) {
        return path != null ? (double) folderSize(new File(path)) : 0;
    }

    private static long cacheSize(Context ctx) {
        long size = folderSize(ctx.getCacheDir());
        if (Build.VERSION.SDK_INT >= 21)
            size += folderSize(ctx.getCodeCacheDir());
        File[] external = ctx.getExternalCacheDirs();
        if (external != null)
            for (File dir : external)
                size += folderSize(dir);
        return size;
    }

    private static long folderSize(File file) {
        if (file == null || !file.exists())
            return 0;
        if (file.isFile())
            return file.length();

        long size = 0;
        File[] children = file.listFiles();
        if (children != null)
            for (File child : children)
                size += folderSize(child);
        return size;
    }

    private static long clearFolder(File dir) {
        if (dir == null || !dir.isDirectory())
            return 0;

        long freed = 0;
        File[] children = dir.listFiles();
        if (children == null)
            return 0;

        for (File child : children) {
            if (child.isDirectory()) {
                freed += clearFolder(child);
                child.delete();
            } else {
                long length = child.length();
                if (child.delete())
                    freed += length;
            }
        }
        return freed;
    }
}
