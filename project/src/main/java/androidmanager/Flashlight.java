package androidmanager;

import android.content.Context;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

public class Flashlight {

    private static String cameraId = null;
    private static boolean searched = false;
    private static volatile boolean enabled = false;
    private static boolean callbackRegistered = false;

    private static CameraManager manager() {
        if (Build.VERSION.SDK_INT < 23)
            return null;

        Context ctx = Utils.context();
        return ctx != null ? (CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE) : null;
    }

    private static String camera() {
        if (searched)
            return cameraId;

        searched = true;
        CameraManager cm = manager();
        if (cm == null)
            return null;

        try {
            String fallback = null;
            for (String id : cm.getCameraIdList()) {
                CameraCharacteristics info = cm.getCameraCharacteristics(id);
                Boolean flash = info.get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (flash == null || !flash)
                    continue;

                Integer facing = info.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) {
                    cameraId = id;
                    break;
                }

                if (fallback == null)
                    fallback = id;
            }

            if (cameraId == null)
                cameraId = fallback;
        } catch (Exception e) {
            cameraId = null;
        }

        registerCallback(cm);
        return cameraId;
    }

    private static void registerCallback(CameraManager cm) {
        if (callbackRegistered || cm == null || Build.VERSION.SDK_INT < 23)
            return;

        callbackRegistered = true;
        try {
            cm.registerTorchCallback(new CameraManager.TorchCallback() {
                @Override
                public void onTorchModeChanged(String id, boolean on) {
                    if (id.equals(cameraId))
                        enabled = on;
                }
            }, new Handler(Looper.getMainLooper()));
        } catch (Exception e) {
        }
    }

    public static boolean isAvailable() {
        return camera() != null;
    }

    public static boolean isOn() {
        return enabled;
    }

    public static boolean setEnabled(boolean value) {
        CameraManager cm = manager();
        String id = camera();
        if (cm == null || id == null)
            return false;

        try {
            cm.setTorchMode(id, value);
            enabled = value;
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static int getMaxStrength() {
        CameraManager cm = manager();
        String id = camera();
        if (cm == null || id == null || Build.VERSION.SDK_INT < 33)
            return 1;

        try {
            Integer max = cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_STRENGTH_MAXIMUM_LEVEL);
            return max == null ? 1 : max;
        } catch (Exception e) {
            return 1;
        }
    }

    public static int getStrength() {
        CameraManager cm = manager();
        String id = camera();
        if (cm == null || id == null || Build.VERSION.SDK_INT < 33)
            return enabled ? 1 : 0;

        try {
            return cm.getTorchStrengthLevel(id);
        } catch (Exception e) {
            return enabled ? 1 : 0;
        }
    }

    public static boolean setStrength(int level) {
        CameraManager cm = manager();
        String id = camera();
        if (cm == null || id == null)
            return false;

        if (level <= 0)
            return setEnabled(false);

        if (Build.VERSION.SDK_INT < 33 || getMaxStrength() <= 1)
            return setEnabled(true);

        try {
            cm.turnOnTorchWithStrengthLevel(id, Math.min(level, getMaxStrength()));
            enabled = true;
            return true;
        } catch (Exception e) {
            return setEnabled(true);
        }
    }
}
