package androidmanager;

import android.app.Activity;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.Window;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

public class HardwareKeys {

    private static final int MAX_EVENTS = 256;
    private static final Object lock = new Object();
    private static final Set<Integer> captured = new HashSet<>();
    private static final Set<Integer> watched = new HashSet<>();
    private static JSONArray pending = new JSONArray();
    private static volatile boolean installed = false;
    private static volatile int volumeSteps = 0;
    private static volatile int mutePresses = 0;

    private static final class KeyHandler implements InvocationHandler {
        final Window.Callback original;

        KeyHandler(Window.Callback original) {
            this.original = original;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            if ("dispatchKeyEvent".equals(method.getName()) && args != null && args.length == 1 && args[0] instanceof KeyEvent) {
                if (handle((KeyEvent) args[0]))
                    return true;
            }

            try {
                return method.invoke(original, args);
            } catch (InvocationTargetException e) {
                throw e.getCause() != null ? e.getCause() : e;
            }
        }
    }

    public static boolean install() {
        if (installed)
            return true;

        final Activity activity = Utils.activity();
        if (activity == null)
            return false;

        installed = true;
        Utils.runOnUi(new Runnable() {
            @Override
            public void run() {
                Window window = activity.getWindow();
                if (window == null) {
                    installed = false;
                    return;
                }

                Window.Callback original = window.getCallback();
                if (original == null) {
                    installed = false;
                    return;
                }

                if (Proxy.isProxyClass(original.getClass()) && Proxy.getInvocationHandler(original) instanceof KeyHandler)
                    return;

                Window.Callback wrapped = (Window.Callback) Proxy.newProxyInstance(Window.Callback.class.getClassLoader(), new Class<?>[] { Window.Callback.class }, new KeyHandler(original));
                window.setCallback(wrapped);
            }
        });
        return true;
    }

    public static boolean isInstalled() {
        return installed;
    }

    private static boolean handle(KeyEvent event) {
        final int code = event.getKeyCode();
        final boolean capture;
        final boolean report;

        synchronized (lock) {
            capture = captured.contains(code);
            report = capture || watched.contains(code);
        }

        if (!report)
            return false;

        final int action = event.getAction();
        if (action == KeyEvent.ACTION_DOWN) {
            if (code == KeyEvent.KEYCODE_VOLUME_UP)
                volumeSteps++;
            else if (code == KeyEvent.KEYCODE_VOLUME_DOWN)
                volumeSteps--;
            else if (code == KeyEvent.KEYCODE_VOLUME_MUTE && event.getRepeatCount() == 0)
                mutePresses++;
        }

        if (action == KeyEvent.ACTION_DOWN || action == KeyEvent.ACTION_UP) {
            try {
                JSONObject json = new JSONObject();
                json.put("code", code);
                json.put("name", keyName(code));
                json.put("down", action == KeyEvent.ACTION_DOWN);
                json.put("repeat", event.getRepeatCount());
                json.put("longPress", event.isLongPress());
                json.put("deviceId", event.getDeviceId());
                json.put("time", SystemClock.uptimeMillis());
                synchronized (lock) {
                    if (pending.length() < MAX_EVENTS)
                        pending.put(json);
                }
            } catch (Exception e) {
            }
        }

        return capture;
    }

    public static void setCaptured(int code, boolean value) {
        install();
        synchronized (lock) {
            if (value)
                captured.add(code);
            else
                captured.remove(code);
        }
    }

    public static boolean isCaptured(int code) {
        synchronized (lock) {
            return captured.contains(code);
        }
    }

    public static void setWatched(int code, boolean value) {
        install();
        synchronized (lock) {
            if (value)
                watched.add(code);
            else
                watched.remove(code);
        }
    }

    public static boolean isWatched(int code) {
        synchronized (lock) {
            return watched.contains(code);
        }
    }

    public static void setVolumeKeysCaptured(boolean value) {
        setCaptured(KeyEvent.KEYCODE_VOLUME_UP, value);
        setCaptured(KeyEvent.KEYCODE_VOLUME_DOWN, value);
        setCaptured(KeyEvent.KEYCODE_VOLUME_MUTE, value);
        if (!value) {
            volumeSteps = 0;
            mutePresses = 0;
        }
    }

    public static boolean areVolumeKeysCaptured() {
        return isCaptured(KeyEvent.KEYCODE_VOLUME_UP) && isCaptured(KeyEvent.KEYCODE_VOLUME_DOWN);
    }

    public static void releaseAll() {
        synchronized (lock) {
            captured.clear();
            watched.clear();
            pending = new JSONArray();
        }
        volumeSteps = 0;
        mutePresses = 0;
    }

    public static int consumeVolumeSteps() {
        int value = volumeSteps;
        volumeSteps = 0;
        return value;
    }

    public static int consumeMutePresses() {
        int value = mutePresses;
        mutePresses = 0;
        return value;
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

    public static String keyName(int code) {
        String name = KeyEvent.keyCodeToString(code);
        if (name != null && name.startsWith("KEYCODE_"))
            name = name.substring(8);
        return name != null ? name : String.valueOf(code);
    }

    public static int keyCode(String name) {
        if (name == null)
            return 0;
        String upper = name.trim().toUpperCase();
        if (!upper.startsWith("KEYCODE_"))
            upper = "KEYCODE_" + upper;
        return KeyEvent.keyCodeFromString(upper);
    }
}
