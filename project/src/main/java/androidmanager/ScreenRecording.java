package androidmanager;

import android.app.Activity;
import android.os.Build;
import android.util.Log;
import java.util.concurrent.atomic.AtomicInteger;

public class ScreenRecording {

    private static Object callback = null;
    private static volatile boolean recording = false;
    private static final AtomicInteger changes = new AtomicInteger(0);

    public static boolean isSupported() {
        return Build.VERSION.SDK_INT >= 35;
    }

    public static boolean start() {
        final Activity act = Utils.activity();
        if (act == null || !isSupported())
            return false;
        if (callback != null)
            return true;

        try {
            final Class<?> consumerClass = Class.forName("java.util.function.Consumer");
            Object consumer = java.lang.reflect.Proxy.newProxyInstance(consumerClass.getClassLoader(), new Class<?>[]{ consumerClass },
                new java.lang.reflect.InvocationHandler() {
                    @Override
                    public Object invoke(Object proxy, java.lang.reflect.Method method, Object[] args) {
                        String name = method.getName();
                        if (name.equals("accept")) {
                            boolean visible = args != null && args.length > 0 && args[0] instanceof Integer && (Integer) args[0] == 1;
                            if (visible != recording) {
                                recording = visible;
                                changes.incrementAndGet();
                            }
                            return null;
                        }
                        if (name.equals("hashCode"))
                            return System.identityHashCode(proxy);
                        if (name.equals("equals"))
                            return args != null && args.length > 0 && proxy == args[0];
                        if (name.equals("toString"))
                            return "AndroidManagerScreenRecordingCallback";
                        return null;
                    }
                });

            Object windowManager = act.getWindowManager();
            Object state = windowManager.getClass().getMethod("addScreenRecordingCallback", java.util.concurrent.Executor.class, consumerClass)
                .invoke(windowManager, act.getMainExecutor(), consumer);
            callback = consumer;
            boolean visible = state instanceof Integer && (Integer) state == 1;
            if (visible != recording) {
                recording = visible;
                changes.incrementAndGet();
            }
            return true;
        } catch (Throwable e) {
            Log.e(Utils.LOG_TAG, e.toString());
            return false;
        }
    }

    public static void stop() {
        Activity act = Utils.activity();
        if (act == null || callback == null)
            return;

        try {
            Class<?> consumerClass = Class.forName("java.util.function.Consumer");
            Object windowManager = act.getWindowManager();
            windowManager.getClass().getMethod("removeScreenRecordingCallback", consumerClass).invoke(windowManager, callback);
        } catch (Throwable e) {
            Log.e(Utils.LOG_TAG, e.toString());
        }
        callback = null;
        recording = false;
    }

    public static boolean isRecording() {
        return recording;
    }

    public static boolean isWatching() {
        return callback != null;
    }

    public static int pollChanges() {
        return changes.getAndSet(0);
    }
}
