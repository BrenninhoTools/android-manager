package androidmanager;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class SchedulerReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null || intent.getAction() == null)
            return;

        String action = intent.getAction();
        if (Scheduler.ACTION_FIRE.equals(action)) {
            Scheduler.fire(context, intent.getIntExtra(Scheduler.EXTRA_ID, -1));
            return;
        }

        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED".equals(action))
            Scheduler.restore(context);
    }
}
