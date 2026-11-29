package androidmanager;

import android.content.ContentResolver;
import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.provider.Settings;
import android.view.View;
import android.view.accessibility.AccessibilityManager;

public class Accessibility {

    private static AccessibilityManager manager() {
        Context ctx = Utils.context();
        return ctx != null ? (AccessibilityManager) ctx.getSystemService(Context.ACCESSIBILITY_SERVICE) : null;
    }

    private static Configuration configuration() {
        Context ctx = Utils.context();
        return ctx != null ? ctx.getResources().getConfiguration() : null;
    }

    private static int secureInt(String name, int fallback) {
        Context ctx = Utils.context();
        if (ctx == null)
            return fallback;
        try {
            return Settings.Secure.getInt(ctx.getContentResolver(), name, fallback);
        } catch (Exception e) {
            return fallback;
        }
    }

    private static float globalFloat(String name, float fallback) {
        Context ctx = Utils.context();
        if (ctx == null)
            return fallback;
        try {
            ContentResolver resolver = ctx.getContentResolver();
            return Settings.Global.getFloat(resolver, name, fallback);
        } catch (Exception e) {
            return fallback;
        }
    }

    public static boolean isEnabled() {
        AccessibilityManager am = manager();
        return am != null && am.isEnabled();
    }

    public static boolean isScreenReaderEnabled() {
        AccessibilityManager am = manager();
        return am != null && am.isEnabled() && am.isTouchExplorationEnabled();
    }

    public static float getFontScale() {
        Configuration config = configuration();
        return config != null ? config.fontScale : 1.0f;
    }

    public static boolean isBoldText() {
        if (Build.VERSION.SDK_INT < 31)
            return false;
        Configuration config = configuration();
        return config != null && config.fontWeightAdjustment > 0;
    }

    public static float getAnimatorScale() {
        return globalFloat(Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f);
    }

    public static float getTransitionScale() {
        return globalFloat(Settings.Global.TRANSITION_ANIMATION_SCALE, 1.0f);
    }

    public static boolean isReduceMotion() {
        return getAnimatorScale() == 0.0f;
    }

    public static boolean isHighContrastText() {
        return secureInt("high_text_contrast_enabled", 0) == 1;
    }

    public static boolean isColorInversion() {
        return secureInt("accessibility_display_inversion_enabled", 0) == 1;
    }

    public static boolean isColorCorrection() {
        return secureInt("accessibility_display_daltonizer_enabled", 0) == 1;
    }

    public static int getColorCorrectionMode() {
        return isColorCorrection() ? secureInt("accessibility_display_daltonizer", -1) : -1;
    }

    public static int getRecommendedTimeout(int originalMs, boolean visual, boolean text, boolean controls) {
        AccessibilityManager am = manager();
        if (am == null || Build.VERSION.SDK_INT < 29)
            return originalMs;
        int flags = 0;
        if (visual)
            flags |= AccessibilityManager.FLAG_CONTENT_ICONS;
        if (text)
            flags |= AccessibilityManager.FLAG_CONTENT_TEXT;
        if (controls)
            flags |= AccessibilityManager.FLAG_CONTENT_CONTROLS;
        try {
            return am.getRecommendedTimeoutMillis(originalMs, flags);
        } catch (Exception e) {
            return originalMs;
        }
    }

    public static void announce(final String text) {
        if (text == null || text.isEmpty())
            return;
        Utils.runOnUi(new Runnable() {
            @Override
            public void run() {
                try {
                    View view = Utils.activity().getWindow().getDecorView();
                    view.announceForAccessibility(text);
                } catch (Exception e) {
                }
            }
        });
    }

    public static String getInfo() {
        try {
            org.json.JSONObject json = new org.json.JSONObject();
            json.put("enabled", isEnabled());
            json.put("screenReader", isScreenReaderEnabled());
            json.put("fontScale", (double) getFontScale());
            json.put("boldText", isBoldText());
            json.put("animatorScale", (double) getAnimatorScale());
            json.put("transitionScale", (double) getTransitionScale());
            json.put("reduceMotion", isReduceMotion());
            json.put("highContrastText", isHighContrastText());
            json.put("colorInversion", isColorInversion());
            json.put("colorCorrection", isColorCorrection());
            json.put("colorCorrectionMode", getColorCorrectionMode());
            return json.toString();
        } catch (Exception e) {
            return "{}";
        }
    }
}
