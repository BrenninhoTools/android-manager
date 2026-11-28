package androidmanager;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

public class Packages {

    private static PackageManager pm() {
        Context ctx = Utils.context();
        return ctx != null ? ctx.getPackageManager() : null;
    }

    @SuppressWarnings("deprecation")
    private static PackageInfo info(PackageManager pm, String packageName) throws Exception {
        if (Build.VERSION.SDK_INT >= 33)
            return pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0));
        return pm.getPackageInfo(packageName, 0);
    }

    @SuppressWarnings("deprecation")
    private static JSONObject describe(PackageManager pm, PackageInfo info) throws Exception {
        JSONObject json = new JSONObject();
        ApplicationInfo app = info.applicationInfo;

        json.put("packageName", info.packageName);
        json.put("name", app != null ? String.valueOf(app.loadLabel(pm)) : info.packageName);
        json.put("versionName", info.versionName == null ? "" : info.versionName);
        json.put("versionCode", Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode);
        json.put("firstInstallTime", info.firstInstallTime);
        json.put("lastUpdateTime", info.lastUpdateTime);

        if (app != null) {
            json.put("system", (app.flags & ApplicationInfo.FLAG_SYSTEM) != 0);
            json.put("updatedSystem", (app.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0);
            json.put("debuggable", (app.flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0);
            json.put("enabled", app.enabled);
            json.put("targetSdk", app.targetSdkVersion);
            json.put("minSdk", Build.VERSION.SDK_INT >= 24 ? app.minSdkVersion : 0);
            json.put("sourceDir", app.sourceDir == null ? "" : app.sourceDir);
            json.put("dataDir", app.dataDir == null ? "" : app.dataDir);
            json.put("uid", app.uid);
            json.put("isGame", Build.VERSION.SDK_INT >= 26 ? app.category == ApplicationInfo.CATEGORY_GAME : (app.flags & ApplicationInfo.FLAG_IS_GAME) != 0);

            long size = 0;
            if (app.sourceDir != null)
                size = new File(app.sourceDir).length();
            json.put("apkSize", size);
        }

        String installer = "";
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                String value = pm.getInstallSourceInfo(info.packageName).getInstallingPackageName();
                installer = value == null ? "" : value;
            } else {
                String value = pm.getInstallerPackageName(info.packageName);
                installer = value == null ? "" : value;
            }
        } catch (Exception e) {
        }
        json.put("installer", installer);
        json.put("launchable", pm.getLaunchIntentForPackage(info.packageName) != null);
        return json;
    }

    @SuppressWarnings("deprecation")
    public static String getLaunchableApps(boolean includeSystem) {
        JSONArray result = new JSONArray();
        PackageManager pm = pm();
        if (pm == null)
            return result.toString();

        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_LAUNCHER);

            List<ResolveInfo> list = Build.VERSION.SDK_INT >= 33
                ? pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
                : pm.queryIntentActivities(intent, 0);

            Set<String> seen = new HashSet<>();
            List<JSONObject> apps = new ArrayList<>();
            for (ResolveInfo resolve : list) {
                if (resolve.activityInfo == null)
                    continue;

                String name = resolve.activityInfo.packageName;
                if (!seen.add(name))
                    continue;

                try {
                    JSONObject json = describe(pm, info(pm, name));
                    if (!includeSystem && json.optBoolean("system") && !json.optBoolean("updatedSystem"))
                        continue;
                    apps.add(json);
                } catch (Exception e) {
                }
            }

            Collections.sort(apps, (a, b) -> a.optString("name").toLowerCase(Locale.ROOT).compareTo(b.optString("name").toLowerCase(Locale.ROOT)));
            for (JSONObject app : apps)
                result.put(app);
        } catch (Exception e) {
        }
        return result.toString();
    }

    public static String getPackageInfo(String packageName) {
        PackageManager pm = pm();
        if (pm == null || packageName == null || packageName.isEmpty())
            return "null";

        try {
            return describe(pm, info(pm, packageName)).toString();
        } catch (Exception e) {
            return "null";
        }
    }

    public static boolean isInstalled(String packageName) {
        PackageManager pm = pm();
        if (pm == null || packageName == null || packageName.isEmpty())
            return false;

        try {
            info(pm, packageName);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static String saveIcon(String packageName, int size, String outputPath) {
        Context ctx = Utils.context();
        PackageManager pm = pm();
        if (ctx == null || pm == null)
            return "";

        try {
            String target = packageName == null || packageName.isEmpty() ? ctx.getPackageName() : packageName;
            Drawable drawable = pm.getApplicationIcon(target);
            int width = size > 0 ? size : Math.max(1, drawable.getIntrinsicWidth());
            int height = size > 0 ? size : Math.max(1, drawable.getIntrinsicHeight());

            Bitmap bitmap;
            if (drawable instanceof BitmapDrawable && size <= 0) {
                bitmap = ((BitmapDrawable) drawable).getBitmap();
            } else {
                bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bitmap);
                drawable.setBounds(0, 0, width, height);
                drawable.draw(canvas);
            }

            File file;
            if (outputPath == null || outputPath.isEmpty()) {
                File dir = new File(ctx.getCacheDir(), "androidmanager_icons");
                dir.mkdirs();
                file = new File(dir, target + "_" + width + ".png");
            } else {
                file = new File(outputPath);
                if (file.getParentFile() != null)
                    file.getParentFile().mkdirs();
            }

            FileOutputStream out = new FileOutputStream(file);
            try {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out);
            } finally {
                out.close();
            }
            return file.getAbsolutePath();
        } catch (Exception e) {
            return "";
        }
    }

    public static boolean openDetails(String packageName, int requestCode) {
        String target = packageName == null || packageName.isEmpty() ? Utils.packageName() : packageName;
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", target, null));
        return Utils.startForResult(intent, requestCode);
    }

    @SuppressWarnings("deprecation")
    public static boolean uninstall(String packageName, int requestCode) {
        if (packageName == null || packageName.isEmpty())
            return false;

        Intent intent = new Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.fromParts("package", packageName, null));
        intent.putExtra(Intent.EXTRA_RETURN_RESULT, true);
        return Utils.startForResult(intent, requestCode);
    }

    @SuppressWarnings("deprecation")
    public static boolean installApk(String path, int requestCode) {
        Context ctx = Utils.context();
        if (ctx == null || path == null || path.isEmpty() || !new File(path).exists())
            return false;

        Uri uri;
        if (Build.VERSION.SDK_INT >= 24) {
            uri = ShareProvider.getUriForFile(ctx, path);
            if (uri == null)
                return false;
        } else {
            uri = Uri.fromFile(new File(path));
        }

        Intent intent = new Intent(Intent.ACTION_INSTALL_PACKAGE);
        intent.setDataAndType(uri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.putExtra(Intent.EXTRA_RETURN_RESULT, true);
        intent.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, false);
        return Utils.startForResult(intent, requestCode);
    }

    public static String getDefaultApp(String kind) {
        PackageManager pm = pm();
        if (pm == null || kind == null)
            return "";

        Intent intent;
        if (kind.equals("browser")) {
            intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"));
            intent.addCategory(Intent.CATEGORY_BROWSABLE);
        } else if (kind.equals("launcher")) {
            intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_HOME);
        } else if (kind.equals("dialer")) {
            intent = new Intent(Intent.ACTION_DIAL);
        } else if (kind.equals("sms")) {
            intent = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:"));
        } else if (kind.equals("email")) {
            intent = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"));
        } else {
            return "";
        }

        try {
            ResolveInfo resolve = pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
            if (resolve == null || resolve.activityInfo == null)
                return "";

            String name = resolve.activityInfo.packageName;
            return name == null || name.equals("android") ? "" : name;
        } catch (Exception e) {
            return "";
        }
    }

    public static String getSignatures(String packageName) {
        JSONArray result = new JSONArray();
        PackageManager pm = pm();
        if (pm == null)
            return result.toString();

        String target = packageName == null || packageName.isEmpty() ? Utils.packageName() : packageName;
        try {
            android.content.pm.Signature[] signatures;
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo info = pm.getPackageInfo(target, PackageManager.GET_SIGNING_CERTIFICATES);
                signatures = info.signingInfo == null ? null
                    : (info.signingInfo.hasMultipleSigners() ? info.signingInfo.getApkContentsSigners() : info.signingInfo.getSigningCertificateHistory());
            } else {
                @SuppressWarnings("deprecation")
                PackageInfo info = pm.getPackageInfo(target, PackageManager.GET_SIGNATURES);
                signatures = info.signatures;
            }

            if (signatures != null) {
                java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
                for (android.content.pm.Signature signature : signatures) {
                    byte[] hash = digest.digest(signature.toByteArray());
                    StringBuilder hex = new StringBuilder();
                    for (int i = 0; i < hash.length; i++) {
                        if (i > 0)
                            hex.append(':');
                        hex.append(String.format(Locale.ROOT, "%02X", hash[i]));
                    }
                    result.put(hex.toString());
                }
            }
        } catch (Exception e) {
        }
        return result.toString();
    }
}
