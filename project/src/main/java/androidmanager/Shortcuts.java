package androidmanager;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.os.Build;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Shortcuts {

    public static final String EXTRA = "androidmanager.shortcut";

    private static String pending = null;
    private static boolean checkedLaunch = false;

    private static ShortcutManager manager() {
        if (Build.VERSION.SDK_INT < 25)
            return null;
        Context ctx = Utils.context();
        return ctx != null ? ctx.getSystemService(ShortcutManager.class) : null;
    }

    public static boolean isSupported() {
        return manager() != null;
    }

    public static int getMaxCount() {
        ShortcutManager sm = manager();
        if (sm == null)
            return 0;
        try {
            return sm.getMaxShortcutCountPerActivity();
        } catch (Exception e) {
            return 0;
        }
    }

    private static Intent launchIntent(String id) {
        Context ctx = Utils.context();
        Intent intent = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
        if (intent == null)
            intent = new Intent();
        intent.setAction(Intent.ACTION_MAIN);
        intent.putExtra(EXTRA, id);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return intent;
    }

    private static ShortcutInfo build(String id, String shortLabel, String longLabel, int rank) {
        if (Build.VERSION.SDK_INT < 25)
            return null;
        Context ctx = Utils.context();
        ShortcutInfo.Builder builder = new ShortcutInfo.Builder(ctx, id)
                .setShortLabel(shortLabel == null || shortLabel.isEmpty() ? id : shortLabel)
                .setLongLabel(longLabel == null || longLabel.isEmpty() ? (shortLabel == null || shortLabel.isEmpty() ? id : shortLabel) : longLabel)
                .setIntent(launchIntent(id))
                .setRank(Math.max(0, rank));
        int icon = ctx.getApplicationInfo().icon;
        if (icon != 0)
            builder.setIcon(Icon.createWithResource(ctx, icon));
        return builder.build();
    }

    public static boolean add(String id, String shortLabel, String longLabel, int rank) {
        ShortcutManager sm = manager();
        if (sm == null || id == null || id.isEmpty())
            return false;
        try {
            List<ShortcutInfo> list = new ArrayList<>();
            list.add(build(id, shortLabel, longLabel, rank));
            if (Build.VERSION.SDK_INT >= 30) {
                sm.pushDynamicShortcut(list.get(0));
                return true;
            }
            for (ShortcutInfo info : sm.getDynamicShortcuts())
                if (info.getId().equals(id))
                    return sm.updateShortcuts(list);
            return sm.addDynamicShortcuts(list);
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean remove(String id) {
        ShortcutManager sm = manager();
        if (sm == null || id == null)
            return false;
        try {
            sm.removeDynamicShortcuts(Collections.singletonList(id));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean removeAll() {
        ShortcutManager sm = manager();
        if (sm == null)
            return false;
        try {
            sm.removeAllDynamicShortcuts();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static String getIds() {
        JSONArray array = new JSONArray();
        ShortcutManager sm = manager();
        if (sm != null) {
            try {
                for (ShortcutInfo info : sm.getDynamicShortcuts())
                    array.put(info.getId());
            } catch (Exception e) {
            }
        }
        return array.toString();
    }

    public static void reportUsed(String id) {
        ShortcutManager sm = manager();
        if (sm == null || id == null)
            return;
        try {
            sm.reportShortcutUsed(id);
        } catch (Exception e) {
        }
    }

    public static boolean isPinSupported() {
        if (Build.VERSION.SDK_INT < 26)
            return false;
        ShortcutManager sm = manager();
        try {
            return sm != null && sm.isRequestPinShortcutSupported();
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean requestPin(String id, String shortLabel, String longLabel) {
        if (!isPinSupported() || id == null || id.isEmpty())
            return false;
        try {
            return manager().requestPinShortcut(build(id, shortLabel, longLabel, 0), null);
        } catch (Exception e) {
            return false;
        }
    }

    public static synchronized void handleIntent(Intent intent) {
        if (intent == null)
            return;
        String id = intent.getStringExtra(EXTRA);
        if (id != null && !id.isEmpty()) {
            pending = id;
            intent.removeExtra(EXTRA);
            reportUsed(id);
        }
    }

    public static synchronized String consumeLaunch() {
        if (!checkedLaunch) {
            checkedLaunch = true;
            Activity activity = Utils.activity();
            if (activity != null && pending == null)
                handleIntent(activity.getIntent());
        }
        String id = pending;
        pending = null;
        return id == null ? "" : id;
    }
}
