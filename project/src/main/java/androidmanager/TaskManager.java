package androidmanager;

import android.app.Activity;
import android.app.ActivityManager;
import android.graphics.Color;
import android.os.Build;
import android.util.Log;

public class TaskManager {

    private static String recentsLabel = null;
    private static int recentsColor = 0;

    public static boolean setRecents(final String label, final int color) {
        final Activity act = Utils.activity();
        if (act == null || Build.VERSION.SDK_INT < 21)
            return false;

        recentsLabel = label;
        recentsColor = color;
        Utils.runOnUi(() -> {
            try {
                int opaque = color == 0 ? 0 : Color.rgb(Color.red(color), Color.green(color), Color.blue(color));
                ActivityManager.TaskDescription description;
                if (Build.VERSION.SDK_INT >= 33)
                    description = new ActivityManager.TaskDescription.Builder().setLabel(label).setPrimaryColor(opaque).build();
                else
                    description = new ActivityManager.TaskDescription(label, null, opaque);
                act.setTaskDescription(description);
            } catch (Exception e) {
                Log.e(Utils.LOG_TAG, e.toString());
            }
        });
        return true;
    }

    public static String getRecentsLabel() {
        return recentsLabel != null ? recentsLabel : "";
    }

    public static int getRecentsColor() {
        return recentsColor;
    }

    public static boolean close() {
        final Activity act = Utils.activity();
        if (act == null)
            return false;

        Utils.runOnUi(() -> {
            if (Build.VERSION.SDK_INT >= 21)
                act.finishAndRemoveTask();
            else
                act.finish();
        });
        return true;
    }

    public static boolean recreate() {
        final Activity act = Utils.activity();
        if (act == null)
            return false;

        Utils.runOnUi(act::recreate);
        return true;
    }

    public static boolean isTaskRoot() {
        Activity act = Utils.activity();
        return act != null && act.isTaskRoot();
    }
}
