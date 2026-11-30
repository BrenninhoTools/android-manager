package androidmanager;

import android.content.Context;
import android.hardware.BatteryState;
import android.hardware.input.InputManager;
import android.hardware.lights.Light;
import android.hardware.lights.LightState;
import android.hardware.lights.LightsManager;
import android.hardware.lights.LightsRequest;
import android.os.Build;
import android.os.CombinedVibration;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.view.InputDevice;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

public class Gamepads {

    private static final int MAX_EVENTS = 128;
    private static final Object lock = new Object();
    private static JSONArray pending = new JSONArray();
    private static InputManager.InputDeviceListener listener = null;
    private static final Map<Integer, Object> lightSessions = new HashMap<>();

    private static InputManager inputManager() {
        Context ctx = Utils.context();
        return ctx != null ? (InputManager) ctx.getSystemService(Context.INPUT_SERVICE) : null;
    }

    public static boolean isGamepad(InputDevice device) {
        if (device == null || device.isVirtual())
            return false;
        int sources = device.getSources();
        return (sources & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD || (sources & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK;
    }

    private static InputDevice gamepad(int id) {
        InputDevice device = InputDevice.getDevice(id);
        return isGamepad(device) ? device : null;
    }

    private static JSONObject describe(InputDevice device) throws Exception {
        JSONObject json = new JSONObject();
        json.put("id", device.getId());
        json.put("name", device.getName());
        json.put("descriptor", device.getDescriptor());
        json.put("vendorId", device.getVendorId());
        json.put("productId", device.getProductId());
        json.put("controllerNumber", device.getControllerNumber());
        json.put("external", Build.VERSION.SDK_INT >= 29 ? device.isExternal() : true);
        json.put("vibrators", vibratorCount(device));

        JSONArray axes = new JSONArray();
        for (InputDevice.MotionRange range : device.getMotionRanges())
            axes.put(android.view.MotionEvent.axisToString(range.getAxis()).replace("AXIS_", ""));
        json.put("axes", axes);

        json.put("battery", battery(device));
        json.put("lights", lightCount(device));
        return json;
    }

    private static int vibratorCount(InputDevice device) {
        try {
            if (Build.VERSION.SDK_INT >= 31)
                return device.getVibratorManager().getVibratorIds().length;
            Vibrator vibrator = device.getVibrator();
            return vibrator != null && vibrator.hasVibrator() ? 1 : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    private static JSONObject battery(InputDevice device) throws Exception {
        JSONObject json = new JSONObject();
        json.put("present", false);
        json.put("level", -1);
        json.put("status", "unknown");
        if (Build.VERSION.SDK_INT < 31)
            return json;

        BatteryState state = device.getBatteryState();
        if (state == null || !state.isPresent())
            return json;

        float capacity = state.getCapacity();
        json.put("present", true);
        json.put("level", Float.isNaN(capacity) ? -1 : Math.round(capacity * 100));
        switch (state.getStatus()) {
            case BatteryState.STATUS_CHARGING: json.put("status", "charging"); break;
            case BatteryState.STATUS_DISCHARGING: json.put("status", "discharging"); break;
            case BatteryState.STATUS_FULL: json.put("status", "full"); break;
            case BatteryState.STATUS_NOT_CHARGING: json.put("status", "not_charging"); break;
            default: json.put("status", "unknown"); break;
        }
        return json;
    }

    private static int lightCount(InputDevice device) {
        if (Build.VERSION.SDK_INT < 33)
            return 0;
        try {
            return device.getLightsManager().getLights().size();
        } catch (Exception e) {
            return 0;
        }
    }

    public static String getGamepads() {
        JSONArray list = new JSONArray();
        for (int id : InputDevice.getDeviceIds()) {
            InputDevice device = gamepad(id);
            if (device == null)
                continue;
            try {
                list.put(describe(device));
            } catch (Exception e) {
            }
        }
        return list.toString();
    }

    public static String getGamepad(int id) {
        InputDevice device = gamepad(id);
        if (device == null)
            return "";
        try {
            return describe(device).toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static int getCount() {
        int count = 0;
        for (int id : InputDevice.getDeviceIds()) {
            if (gamepad(id) != null)
                count++;
        }
        return count;
    }

    public static boolean isConnected() {
        return getCount() > 0;
    }

    public static String getBattery(int id) {
        InputDevice device = gamepad(id);
        try {
            return device != null ? battery(device).toString() : "";
        } catch (Exception e) {
            return "";
        }
    }

    private static VibrationEffect effect(long ms, int amplitude) {
        int value = amplitude <= 0 ? VibrationEffect.DEFAULT_AMPLITUDE : Math.min(255, amplitude);
        return VibrationEffect.createOneShot(Math.max(1, ms), value);
    }

    @SuppressWarnings("deprecation")
    public static boolean vibrate(int id, int ms, int amplitude) {
        InputDevice device = gamepad(id);
        if (device == null)
            return false;

        try {
            if (Build.VERSION.SDK_INT >= 31) {
                VibratorManager manager = device.getVibratorManager();
                if (manager.getVibratorIds().length == 0)
                    return false;
                manager.vibrate(CombinedVibration.createParallel(effect(ms, amplitude)));
                return true;
            }

            Vibrator vibrator = device.getVibrator();
            if (vibrator == null || !vibrator.hasVibrator())
                return false;
            if (Build.VERSION.SDK_INT >= 26)
                vibrator.vibrate(effect(ms, amplitude));
            else
                vibrator.vibrate(ms);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean vibrateDual(int id, int ms, int left, int right) {
        InputDevice device = gamepad(id);
        if (device == null)
            return false;

        if (Build.VERSION.SDK_INT < 31)
            return vibrate(id, ms, Math.max(left, right));

        try {
            VibratorManager manager = device.getVibratorManager();
            int[] ids = manager.getVibratorIds();
            if (ids.length == 0)
                return false;
            if (ids.length == 1)
                return vibrate(id, ms, Math.max(left, right));

            CombinedVibration.ParallelCombination combination = CombinedVibration.startParallel();
            if (left > 0)
                combination.addVibrator(ids[0], effect(ms, left));
            if (right > 0)
                combination.addVibrator(ids[1], effect(ms, right));
            if (left <= 0 && right <= 0)
                return false;
            manager.vibrate(combination.combine());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static void cancelVibration(int id) {
        InputDevice device = gamepad(id);
        if (device == null)
            return;
        try {
            if (Build.VERSION.SDK_INT >= 31)
                device.getVibratorManager().cancel();
            else if (device.getVibrator() != null)
                device.getVibrator().cancel();
        } catch (Exception e) {
        }
    }

    public static boolean setLightColor(int id, int color) {
        if (Build.VERSION.SDK_INT < 33)
            return false;
        InputDevice device = gamepad(id);
        if (device == null)
            return false;

        try {
            LightsManager manager = device.getLightsManager();
            LightsRequest.Builder request = new LightsRequest.Builder();
            boolean any = false;
            for (Light light : manager.getLights()) {
                if (!light.hasRgbControl())
                    continue;
                request.addLight(light, new LightState.Builder().setColor(color).build());
                any = true;
            }
            if (!any)
                return false;
            session(id, manager).requestLights(request.build());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean setPlayerLight(int id, int player) {
        if (Build.VERSION.SDK_INT < 33)
            return false;
        InputDevice device = gamepad(id);
        if (device == null)
            return false;

        try {
            LightsManager manager = device.getLightsManager();
            LightsRequest.Builder request = new LightsRequest.Builder();
            boolean any = false;
            for (Light light : manager.getLights()) {
                if (light.getType() != Light.LIGHT_TYPE_PLAYER_ID)
                    continue;
                request.addLight(light, new LightState.Builder().setPlayerId(player).build());
                any = true;
            }
            if (!any)
                return false;
            session(id, manager).requestLights(request.build());
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static void resetLights(int id) {
        if (Build.VERSION.SDK_INT < 33)
            return;
        Object session;
        synchronized (lock) {
            session = lightSessions.remove(id);
        }
        if (session != null) {
            try {
                ((LightsManager.LightsSession) session).close();
            } catch (Exception e) {
            }
        }
    }

    private static LightsManager.LightsSession session(int id, LightsManager manager) {
        synchronized (lock) {
            Object existing = lightSessions.get(id);
            if (existing != null)
                return (LightsManager.LightsSession) existing;
            LightsManager.LightsSession created = manager.openSession();
            lightSessions.put(id, created);
            return created;
        }
    }

    private static void queue(String type, int id) {
        try {
            JSONObject json = new JSONObject();
            json.put("type", type);
            json.put("id", id);
            json.put("time", SystemClock.uptimeMillis());
            InputDevice device = InputDevice.getDevice(id);
            if (device != null) {
                json.put("name", device.getName());
                json.put("gamepad", isGamepad(device));
            } else {
                json.put("name", "");
                json.put("gamepad", true);
            }
            synchronized (lock) {
                if (pending.length() < MAX_EVENTS)
                    pending.put(json);
            }
        } catch (Exception e) {
        }
    }

    public static boolean startListening() {
        final InputManager manager = inputManager();
        if (manager == null)
            return false;
        if (listener != null)
            return true;

        listener = new InputManager.InputDeviceListener() {
            @Override
            public void onInputDeviceAdded(int deviceId) {
                queue("added", deviceId);
            }

            @Override
            public void onInputDeviceRemoved(int deviceId) {
                if (Build.VERSION.SDK_INT >= 33)
                    resetLights(deviceId);
                queue("removed", deviceId);
            }

            @Override
            public void onInputDeviceChanged(int deviceId) {
                queue("changed", deviceId);
            }
        };

        try {
            manager.registerInputDeviceListener(listener, new Handler(Looper.getMainLooper()));
            return true;
        } catch (Exception e) {
            listener = null;
            return false;
        }
    }

    public static void stopListening() {
        InputManager manager = inputManager();
        if (manager != null && listener != null) {
            try {
                manager.unregisterInputDeviceListener(listener);
            } catch (Exception e) {
            }
        }
        listener = null;
        synchronized (lock) {
            pending = new JSONArray();
        }
    }

    public static String pollEvents() {
        synchronized (lock) {
            if (pending.length() == 0)
                return "";
            String content = pending.toString();
            pending = new JSONArray();
            return content;
        }
    }
}
