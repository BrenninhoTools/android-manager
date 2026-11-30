package androidmanager;

import android.app.Activity;
import android.os.SystemClock;
import com.google.android.gms.tasks.Task;
import com.google.android.play.core.appupdate.AppUpdateInfo;
import com.google.android.play.core.appupdate.AppUpdateManager;
import com.google.android.play.core.appupdate.AppUpdateManagerFactory;
import com.google.android.play.core.appupdate.AppUpdateOptions;
import com.google.android.play.core.install.InstallState;
import com.google.android.play.core.install.InstallStateUpdatedListener;
import com.google.android.play.core.install.model.AppUpdateType;
import com.google.android.play.core.install.model.InstallStatus;
import com.google.android.play.core.install.model.UpdateAvailability;
import com.google.android.play.core.review.ReviewInfo;
import com.google.android.play.core.review.ReviewManager;
import com.google.android.play.core.review.ReviewManagerFactory;
import org.json.JSONArray;
import org.json.JSONObject;

public class PlayStore {

    public static final int UPDATE_REQUEST_CODE = 0x5055;

    private static final int MAX_EVENTS = 64;
    private static final Object lock = new Object();
    private static JSONArray pending = new JSONArray();

    private static ReviewManager reviewManager = null;
    private static AppUpdateManager updateManager = null;
    private static InstallStateUpdatedListener installListener = null;
    private static AppUpdateInfo lastInfo = null;
    private static boolean reviewing = false;

    private static void queue(JSONObject json) {
        try {
            json.put("time", SystemClock.uptimeMillis());
            synchronized (lock) {
                if (pending.length() < MAX_EVENTS)
                    pending.put(json);
            }
        } catch (Exception e) {
        }
    }

    private static void queueResult(String type, boolean ok, String error) {
        try {
            JSONObject json = new JSONObject();
            json.put("type", type);
            json.put("ok", ok);
            json.put("error", error != null ? error : "");
            queue(json);
        } catch (Exception e) {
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

    public static boolean isAvailable() {
        return Utils.context() != null;
    }

    private static ReviewManager reviews() {
        if (reviewManager == null && Utils.context() != null)
            reviewManager = ReviewManagerFactory.create(Utils.context());
        return reviewManager;
    }

    private static AppUpdateManager updates() {
        if (updateManager == null && Utils.context() != null)
            updateManager = AppUpdateManagerFactory.create(Utils.context());
        return updateManager;
    }

    public static boolean requestReview() {
        final Activity activity = Utils.activity();
        final ReviewManager manager = reviews();
        if (activity == null || manager == null || reviewing)
            return false;

        reviewing = true;
        Utils.runOnUi(new Runnable() {
            @Override
            public void run() {
                manager.requestReviewFlow().addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        reviewing = false;
                        queueResult("review", false, String.valueOf(task.getException()));
                        return;
                    }

                    ReviewInfo info = task.getResult();
                    manager.launchReviewFlow(activity, info).addOnCompleteListener(done -> {
                        reviewing = false;
                        queueResult("review", done.isSuccessful(), done.isSuccessful() ? "" : String.valueOf(done.getException()));
                    });
                });
            }
        });
        return true;
    }

    public static boolean checkUpdate() {
        final AppUpdateManager manager = updates();
        if (manager == null)
            return false;

        listenInstallState(manager);

        manager.getAppUpdateInfo().addOnCompleteListener(task -> {
            try {
                JSONObject json = new JSONObject();
                json.put("type", "update");

                if (!task.isSuccessful()) {
                    json.put("ok", false);
                    json.put("error", String.valueOf(task.getException()));
                    queue(json);
                    return;
                }

                AppUpdateInfo info = task.getResult();
                lastInfo = info;
                Integer staleness = info.clientVersionStalenessDays();

                json.put("ok", true);
                json.put("error", "");
                json.put("available", info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE);
                json.put("inProgress", info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS);
                json.put("versionCode", info.availableVersionCode());
                json.put("stalenessDays", staleness != null ? staleness : -1);
                json.put("priority", info.updatePriority());
                json.put("immediateAllowed", info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE));
                json.put("flexibleAllowed", info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE));
                json.put("installStatus", info.installStatus());
                json.put("downloaded", info.bytesDownloaded());
                json.put("total", info.totalBytesToDownload());
                queue(json);
            } catch (Exception e) {
                queueResult("update", false, e.toString());
            }
        });
        return true;
    }

    public static boolean startUpdate(final boolean immediate) {
        final Activity activity = Utils.activity();
        final AppUpdateManager manager = updates();
        if (activity == null || manager == null)
            return false;

        listenInstallState(manager);

        manager.getAppUpdateInfo().addOnCompleteListener(task -> {
            if (!task.isSuccessful()) {
                queueResult("start", false, String.valueOf(task.getException()));
                return;
            }

            AppUpdateInfo info = task.getResult();
            int type = immediate ? AppUpdateType.IMMEDIATE : AppUpdateType.FLEXIBLE;
            int availability = info.updateAvailability();
            boolean resumable = availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS;

            if (!resumable && (availability != UpdateAvailability.UPDATE_AVAILABLE || !info.isUpdateTypeAllowed(type))) {
                queueResult("start", false, "not_allowed");
                return;
            }

            try {
                boolean started = manager.startUpdateFlowForResult(info, activity, AppUpdateOptions.newBuilder(type).build(), UPDATE_REQUEST_CODE);
                queueResult("start", started, started ? "" : "not_started");
            } catch (Exception e) {
                queueResult("start", false, e.toString());
            }
        });
        return true;
    }

    public static boolean completeUpdate() {
        AppUpdateManager manager = updates();
        if (manager == null)
            return false;
        manager.completeUpdate();
        return true;
    }

    public static void stopListening() {
        if (updateManager != null && installListener != null) {
            try {
                updateManager.unregisterListener(installListener);
            } catch (Exception e) {
            }
        }
        installListener = null;
    }

    private static void listenInstallState(AppUpdateManager manager) {
        if (installListener != null)
            return;

        installListener = new InstallStateUpdatedListener() {
            @Override
            public void onStateUpdate(InstallState state) {
                try {
                    JSONObject json = new JSONObject();
                    json.put("type", "install");
                    json.put("status", state.installStatus());
                    json.put("downloaded", state.bytesDownloaded());
                    json.put("total", state.totalBytesToDownload());
                    json.put("errorCode", state.installErrorCode());
                    json.put("readyToInstall", state.installStatus() == InstallStatus.DOWNLOADED);
                    queue(json);
                } catch (Exception e) {
                }
            }
        };

        manager.registerListener(installListener);
    }
}
