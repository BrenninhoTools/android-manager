package androidmanager;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.json.JSONArray;
import org.json.JSONObject;

public class Sensors implements SensorEventListener {

    private static final Sensors instance = new Sensors();
    private static final Map<Integer, float[]> values = new ConcurrentHashMap<>();
    private static final Map<Integer, Long> timestamps = new ConcurrentHashMap<>();
    private static final Map<Integer, Integer> active = new HashMap<>();
    private static HandlerThread thread = null;
    private static Handler handler = null;
    private static boolean lifecycleRegistered = false;
    private static boolean paused = false;
    private static float shakeThreshold = 0;
    private static boolean shakeOwnsAccelerometer = false;
    private static long lastShake = 0;
    private static volatile int pendingShakes = 0;
    private static volatile float lastShakeForce = 0;

    private static SensorManager manager() {
        Context ctx = Utils.context();
        return ctx != null ? (SensorManager) ctx.getSystemService(Context.SENSOR_SERVICE) : null;
    }

    private static Handler handler() {
        if (handler == null) {
            thread = new HandlerThread("AndroidManagerSensors");
            thread.start();
            handler = new Handler(thread.getLooper());
        }
        return handler;
    }

    private static void registerLifecycle() {
        if (lifecycleRegistered)
            return;

        lifecycleRegistered = true;
        AndroidManager.addListener(new AndroidManager.Listener() {
            @Override
            public void onLifecycle(String state) {
                if ("pause".equals(state))
                    pauseAll();
                else if ("resume".equals(state))
                    resumeAll();
            }
        });
    }

    private static synchronized void pauseAll() {
        SensorManager sm = manager();
        if (sm == null || paused)
            return;

        paused = true;
        sm.unregisterListener(instance);
    }

    private static synchronized void resumeAll() {
        if (!paused)
            return;

        paused = false;
        for (Map.Entry<Integer, Integer> entry : active.entrySet())
            register(entry.getKey(), entry.getValue());
    }

    private static boolean register(int type, int delay) {
        SensorManager sm = manager();
        if (sm == null)
            return false;

        Sensor sensor = sm.getDefaultSensor(type);
        if (sensor == null)
            return false;

        try {
            return sm.registerListener(instance, sensor, delay, handler());
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean isAvailable(int type) {
        SensorManager sm = manager();
        return sm != null && sm.getDefaultSensor(type) != null;
    }

    public static synchronized boolean isActive(int type) {
        return active.containsKey(type);
    }

    public static synchronized boolean start(int type, int delayMicros) {
        registerLifecycle();

        if (type == Sensor.TYPE_ACCELEROMETER)
            shakeOwnsAccelerometer = false;

        int delay = delayMicros < 0 ? SensorManager.SENSOR_DELAY_GAME : delayMicros;
        if (active.containsKey(type) && active.get(type) == delay)
            return true;

        if (active.containsKey(type))
            unregister(type);

        if (!paused && !register(type, delay))
            return false;

        active.put(type, delay);
        return true;
    }

    private static void unregister(int type) {
        SensorManager sm = manager();
        if (sm == null)
            return;

        Sensor sensor = sm.getDefaultSensor(type);
        if (sensor != null)
            sm.unregisterListener(instance, sensor);
    }

    public static synchronized void stop(int type) {
        if (type == Sensor.TYPE_ACCELEROMETER && shakeThreshold > 0) {
            shakeOwnsAccelerometer = true;
            return;
        }

        unregister(type);
        active.remove(type);
    }

    public static synchronized void stopAll() {
        shakeThreshold = 0;
        shakeOwnsAccelerometer = false;

        SensorManager sm = manager();
        if (sm != null)
            sm.unregisterListener(instance);

        active.clear();
    }

    public static String getValues(int type) {
        float[] data = values.get(type);
        if (data == null)
            return "";

        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < data.length; i++) {
            if (i > 0)
                builder.append(',');
            builder.append(data[i]);
        }
        return builder.toString();
    }

    public static float getValue(int type, int index) {
        float[] data = values.get(type);
        return data == null || index < 0 || index >= data.length ? 0f : data[index];
    }

    public static double getTimestamp(int type) {
        Long time = timestamps.get(type);
        return time == null ? -1 : time / 1000000.0;
    }

    public static String getOrientation() {
        float[] rotation = values.get(Sensor.TYPE_ROTATION_VECTOR);
        if (rotation == null)
            rotation = values.get(Sensor.TYPE_GAME_ROTATION_VECTOR);

        float[] matrix = new float[9];
        float[] result = new float[3];

        if (rotation != null) {
            float[] vector = rotation.length > 4 ? new float[] {rotation[0], rotation[1], rotation[2], rotation[3]} : rotation;
            SensorManager.getRotationMatrixFromVector(matrix, vector);
        } else {
            float[] gravity = values.get(Sensor.TYPE_ACCELEROMETER);
            float[] magnetic = values.get(Sensor.TYPE_MAGNETIC_FIELD);
            if (gravity == null || magnetic == null || !SensorManager.getRotationMatrix(matrix, null, gravity, magnetic))
                return "";
        }

        SensorManager.getOrientation(matrix, result);
        return result[0] + "," + result[1] + "," + result[2];
    }

    public static synchronized void setShakeDetection(boolean enabled, float threshold) {
        if (!enabled) {
            shakeThreshold = 0;
            if (shakeOwnsAccelerometer) {
                shakeOwnsAccelerometer = false;
                unregister(Sensor.TYPE_ACCELEROMETER);
                active.remove(Sensor.TYPE_ACCELEROMETER);
            }
            return;
        }

        shakeThreshold = threshold > 0 ? threshold : 2.7f;

        if (!active.containsKey(Sensor.TYPE_ACCELEROMETER)) {
            start(Sensor.TYPE_ACCELEROMETER, SensorManager.SENSOR_DELAY_GAME);
            shakeOwnsAccelerometer = true;
        }
    }

    public static int consumeShakes() {
        int count = pendingShakes;
        pendingShakes = 0;
        return count;
    }

    public static float getLastShakeForce() {
        return lastShakeForce;
    }

    public static String getSensorInfo(int type) {
        SensorManager sm = manager();
        Sensor sensor = sm != null ? sm.getDefaultSensor(type) : null;
        if (sensor == null)
            return "";

        return describe(sensor).toString();
    }

    public static String listSensors() {
        JSONArray result = new JSONArray();
        SensorManager sm = manager();
        if (sm == null)
            return result.toString();

        for (Sensor sensor : sm.getSensorList(Sensor.TYPE_ALL))
            result.put(describe(sensor));

        return result.toString();
    }

    private static JSONObject describe(Sensor sensor) {
        JSONObject json = new JSONObject();
        try {
            json.put("type", sensor.getType());
            json.put("name", sensor.getName());
            json.put("vendor", sensor.getVendor());
            json.put("version", sensor.getVersion());
            json.put("maximumRange", sensor.getMaximumRange());
            json.put("resolution", sensor.getResolution());
            json.put("power", sensor.getPower());
            json.put("minDelay", sensor.getMinDelay());
            json.put("stringType", sensor.getStringType());
            json.put("wakeUp", sensor.isWakeUpSensor());
        } catch (Exception e) {
        }
        return json;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        int type = event.sensor.getType();
        values.put(type, event.values.clone());
        timestamps.put(type, event.timestamp);

        if (type != Sensor.TYPE_ACCELEROMETER || shakeThreshold <= 0)
            return;

        float x = event.values[0] / SensorManager.GRAVITY_EARTH;
        float y = event.values[1] / SensorManager.GRAVITY_EARTH;
        float z = event.values[2] / SensorManager.GRAVITY_EARTH;
        float force = (float) Math.sqrt(x * x + y * y + z * z);
        long now = SystemClock.elapsedRealtime();

        if (force >= shakeThreshold && now - lastShake > 500) {
            lastShake = now;
            lastShakeForce = force;
            pendingShakes++;
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }
}
