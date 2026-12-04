package androidmanager;

import android.app.UiModeManager;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

public class SystemTheme {

    private static final int[] SHADES = {0, 10, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000};

    private static final String[] PALETTES = {"accent1", "accent2", "accent3", "neutral1", "neutral2"};

    public static boolean isDynamicColorAvailable() {
        return Build.VERSION.SDK_INT >= 31 && colorId("accent1", 500) != 0;
    }

    private static int colorId(String palette, int shade) {
        try {
            return Resources.getSystem().getIdentifier("system_" + palette + "_" + shade, "color", "android");
        } catch (Exception e) {
            return 0;
        }
    }

    private static int nearestShade(int shade) {
        int best = SHADES[0];
        for (int value : SHADES) {
            if (Math.abs(value - shade) < Math.abs(best - shade))
                best = value;
        }
        return best;
    }

    public static int getColor(String palette, int shade) {
        if (Build.VERSION.SDK_INT < 31)
            return 0;
        Context ctx = Utils.context();
        if (ctx == null)
            return 0;
        int id = colorId(palette, nearestShade(shade));
        if (id == 0)
            return 0;
        try {
            return ctx.getResources().getColor(id, ctx.getTheme());
        } catch (Exception e) {
            Log.w(Utils.LOG_TAG, "SystemTheme color failed: " + e);
            return 0;
        }
    }

    public static boolean isDarkMode() {
        Context ctx = Utils.context();
        if (ctx == null)
            return false;
        Configuration config = ctx.getResources().getConfiguration();
        return (config.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    public static float getContrast() {
        if (Build.VERSION.SDK_INT < 34)
            return 0f;
        Context ctx = Utils.context();
        if (ctx == null)
            return 0f;
        try {
            UiModeManager manager = (UiModeManager) ctx.getSystemService(Context.UI_MODE_SERVICE);
            return manager != null ? manager.getContrast() : 0f;
        } catch (Exception e) {
            return 0f;
        }
    }

    public static String getPalette() {
        try {
            JSONObject json = new JSONObject();
            json.put("available", isDynamicColorAvailable());
            json.put("dark", isDarkMode());
            json.put("contrast", (double) getContrast());
            if (isDynamicColorAvailable()) {
                for (String palette : PALETTES) {
                    JSONArray colors = new JSONArray();
                    for (int shade : SHADES)
                        colors.put(getColor(palette, shade));
                    json.put(palette, colors);
                }
            }
            return json.toString();
        } catch (Exception e) {
            Log.e(Utils.LOG_TAG, e.toString());
            return "{}";
        }
    }
}
