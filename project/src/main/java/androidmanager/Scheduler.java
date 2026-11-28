package androidmanager;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.provider.Settings;
import android.util.Log;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

public class Scheduler {

    public static final String ACTION_FIRE = "androidmanager.action.SCHEDULED_NOTIFICATION";
    public static final String EXTRA_ID = "androidmanager_notification_id";
    public static final String EXTRA_PAYLOAD = "androidmanager_notification_payload";

    private static final String PREFS = "androidmanager_scheduler";
    private static final String DEFAULT_CHANNEL = "android_manager";

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static int immutable() {
        return Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
    }

    private static PendingIntent alarmIntent(Context ctx, int id, int flags) {
        Intent intent = new Intent(ctx, SchedulerReceiver.class);
        intent.setAction(ACTION_FIRE);
        intent.putExtra(EXTRA_ID, id);
        return PendingIntent.getBroadcast(ctx, id, intent, flags | immutable());
    }

    public static boolean canScheduleExactAlarms() {
        Context ctx = Utils.context();
        if (ctx == null)
            return false;

        if (Build.VERSION.SDK_INT < 31)
            return true;

        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        return am != null && am.canScheduleExactAlarms();
    }

    public static boolean requestExactAlarms(int requestCode) {
        if (Build.VERSION.SDK_INT < 31 || canScheduleExactAlarms())
            return false;

        Intent intent = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Utils.packageUri());
        return Utils.startForResult(intent, requestCode);
    }

    private static void setAlarm(Context ctx, JSONObject item) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null)
            return;

        int id = item.optInt("id");
        long time = item.optLong("time");
        boolean exact = item.optBoolean("exact", false);
        PendingIntent intent = alarmIntent(ctx, id, PendingIntent.FLAG_UPDATE_CURRENT);

        boolean canExact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();

        try {
            if (exact && canExact) {
                if (Build.VERSION.SDK_INT >= 23)
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent);
                else
                    am.setExact(AlarmManager.RTC_WAKEUP, time, intent);
            } else {
                if (Build.VERSION.SDK_INT >= 23)
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent);
                else
                    am.set(AlarmManager.RTC_WAKEUP, time, intent);
            }
        } catch (SecurityException e) {
            if (Build.VERSION.SDK_INT >= 23)
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent);
            else
                am.set(AlarmManager.RTC_WAKEUP, time, intent);
        }
    }

    public static boolean schedule(int id, String title, String message, double time, double repeat, String channelId,
            String channelName, int priority, boolean exact, String payload) {
        Context ctx = Utils.context();
        if (ctx == null)
            return false;

        try {
            JSONObject item = new JSONObject();
            item.put("id", id);
            item.put("title", title == null ? "" : title);
            item.put("message", message == null ? "" : message);
            item.put("time", (long) time);
            item.put("repeat", (long) Math.max(0, repeat));
            item.put("channelId", channelId == null || channelId.isEmpty() ? DEFAULT_CHANNEL : channelId);
            item.put("channelName", channelName == null ? "" : channelName);
            item.put("priority", priority);
            item.put("exact", exact);
            item.put("payload", payload == null ? "" : payload);

            prefs(ctx).edit().putString(String.valueOf(id), item.toString()).apply();
            setAlarm(ctx, item);
            return true;
        } catch (Exception e) {
            Log.e(Utils.LOG_TAG, e.toString());
            return false;
        }
    }

    private static void cancel(Context ctx, int id) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        PendingIntent intent = alarmIntent(ctx, id, PendingIntent.FLAG_NO_CREATE);
        if (am != null && intent != null) {
            am.cancel(intent);
            intent.cancel();
        }
        prefs(ctx).edit().remove(String.valueOf(id)).apply();
    }

    public static void cancel(int id) {
        Context ctx = Utils.context();
        if (ctx != null)
            cancel(ctx, id);
    }

    public static void cancelAll() {
        Context ctx = Utils.context();
        if (ctx == null)
            return;

        for (String key : prefs(ctx).getAll().keySet()) {
            try {
                cancel(ctx, Integer.parseInt(key));
            } catch (Exception e) {
            }
        }
        prefs(ctx).edit().clear().apply();
    }

    public static boolean isScheduled(int id) {
        Context ctx = Utils.context();
        return ctx != null && prefs(ctx).contains(String.valueOf(id));
    }

    public static String getScheduled() {
        JSONArray result = new JSONArray();
        Context ctx = Utils.context();
        if (ctx == null)
            return result.toString();

        for (Map.Entry<String, ?> entry : prefs(ctx).getAll().entrySet()) {
            try {
                result.put(new JSONObject(String.valueOf(entry.getValue())));
            } catch (Exception e) {
            }
        }
        return result.toString();
    }

    public static String getLaunchPayload() {
        android.app.Activity act = Utils.activity();
        if (act == null || act.getIntent() == null)
            return "";

        String value = act.getIntent().getStringExtra(EXTRA_PAYLOAD);
        return value == null ? "" : value;
    }

    public static int getLaunchNotificationId() {
        android.app.Activity act = Utils.activity();
        if (act == null || act.getIntent() == null)
            return -1;

        return act.getIntent().getIntExtra(EXTRA_ID, -1);
    }

    private static int smallIcon(Context ctx) {
        int icon = ctx.getResources().getIdentifier("icon", "drawable", ctx.getPackageName());
        if (icon == 0)
            icon = ctx.getApplicationInfo().icon;
        if (icon == 0)
            icon = android.R.drawable.ic_dialog_info;
        return icon;
    }

    @SuppressWarnings("deprecation")
    private static void show(Context ctx, JSONObject item) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null)
            return;

        int id = item.optInt("id");
        int priority = item.optInt("priority", 0);
        String channel = item.optString("channelId", DEFAULT_CHANNEL);
        String message = item.optString("message");

        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(channel) == null) {
            int importance = NotificationManager.IMPORTANCE_DEFAULT;
            if (priority > 0)
                importance = NotificationManager.IMPORTANCE_HIGH;
            else if (priority < 0)
                importance = NotificationManager.IMPORTANCE_LOW;

            String label = item.optString("channelName");
            nm.createNotificationChannel(new NotificationChannel(channel, label.isEmpty() ? channel : label, importance));
        }

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(ctx, channel)
            : new Notification.Builder(ctx);

        builder.setSmallIcon(smallIcon(ctx));
        builder.setContentTitle(item.optString("title"));
        builder.setContentText(message);
        builder.setStyle(new Notification.BigTextStyle().bigText(message));
        builder.setAutoCancel(true);
        builder.setWhen(System.currentTimeMillis());
        builder.setShowWhen(true);
        builder.setPriority(Math.max(-2, Math.min(2, priority)));

        Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            launch.putExtra(EXTRA_ID, id);
            launch.putExtra(EXTRA_PAYLOAD, item.optString("payload"));
            builder.setContentIntent(PendingIntent.getActivity(ctx, id, launch, PendingIntent.FLAG_UPDATE_CURRENT | immutable()));
        }

        nm.notify(id, builder.build());
    }

    private static boolean advance(JSONObject item, long now) throws Exception {
        long repeat = item.optLong("repeat", 0);
        if (repeat <= 0)
            return false;

        long time = item.optLong("time");
        if (time <= now) {
            long steps = (now - time) / repeat + 1;
            time += steps * repeat;
        }
        item.put("time", time);
        return true;
    }

    static void fire(Context ctx, int id) {
        String raw = prefs(ctx).getString(String.valueOf(id), null);
        if (raw == null)
            return;

        try {
            JSONObject item = new JSONObject(raw);
            show(ctx, item);

            if (advance(item, System.currentTimeMillis())) {
                prefs(ctx).edit().putString(String.valueOf(id), item.toString()).apply();
                setAlarm(ctx, item);
            } else {
                prefs(ctx).edit().remove(String.valueOf(id)).apply();
            }
        } catch (Exception e) {
            Log.e(Utils.LOG_TAG, e.toString());
        }
    }

    static void restore(Context ctx) {
        long now = System.currentTimeMillis();
        for (Map.Entry<String, ?> entry : prefs(ctx).getAll().entrySet()) {
            try {
                JSONObject item = new JSONObject(String.valueOf(entry.getValue()));
                if (item.optLong("time") > now) {
                    setAlarm(ctx, item);
                } else if (item.optLong("repeat", 0) > 0) {
                    show(ctx, item);
                    advance(item, now);
                    prefs(ctx).edit().putString(entry.getKey(), item.toString()).apply();
                    setAlarm(ctx, item);
                } else {
                    show(ctx, item);
                    prefs(ctx).edit().remove(entry.getKey()).apply();
                }
            } catch (Exception e) {
                Log.e(Utils.LOG_TAG, e.toString());
            }
        }
    }
}
