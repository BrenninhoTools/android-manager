package androidmanager;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.pm.PackageManager;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;
import android.os.PowerManager;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

public class Biometrics {

    public static final int STATUS_AVAILABLE = 0;
    public static final int STATUS_NO_HARDWARE = 1;
    public static final int STATUS_NOT_ENROLLED = 2;
    public static final int STATUS_UNAVAILABLE = 3;
    public static final int STATUS_UNSUPPORTED = 4;

    private static final Map<Integer, String> results = new ConcurrentHashMap<>();
    private static final Map<Integer, CancellationSignal> signals = new ConcurrentHashMap<>();

    public static int getStatus() {
        Context ctx = Utils.context();
        if (ctx == null || Build.VERSION.SDK_INT < 28)
            return STATUS_UNSUPPORTED;

        if (Build.VERSION.SDK_INT >= 29) {
            BiometricManager manager = (BiometricManager) ctx.getSystemService(Context.BIOMETRIC_SERVICE);
            if (manager == null)
                return STATUS_UNSUPPORTED;

            int result = Build.VERSION.SDK_INT >= 30
                ? manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
                : canAuthenticateLegacy(manager);

            switch (result) {
                case BiometricManager.BIOMETRIC_SUCCESS:
                    return STATUS_AVAILABLE;
                case BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE:
                    return STATUS_NO_HARDWARE;
                case BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED:
                    return STATUS_NOT_ENROLLED;
                default:
                    return STATUS_UNAVAILABLE;
            }
        }

        PackageManager pm = ctx.getPackageManager();
        return pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) ? STATUS_AVAILABLE : STATUS_NO_HARDWARE;
    }

    @SuppressWarnings("deprecation")
    private static int canAuthenticateLegacy(BiometricManager manager) {
        return manager.canAuthenticate();
    }

    public static String getTypes() {
        Context ctx = Utils.context();
        if (ctx == null)
            return "";

        PackageManager pm = ctx.getPackageManager();
        StringBuilder builder = new StringBuilder();
        if (pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT))
            builder.append("fingerprint,");
        if (Build.VERSION.SDK_INT >= 29 && pm.hasSystemFeature(PackageManager.FEATURE_FACE))
            builder.append("face,");
        if (Build.VERSION.SDK_INT >= 29 && pm.hasSystemFeature(PackageManager.FEATURE_IRIS))
            builder.append("iris,");
        if (builder.length() > 0)
            builder.setLength(builder.length() - 1);
        return builder.toString();
    }

    public static boolean isDeviceSecure() {
        Context ctx = Utils.context();
        if (ctx == null)
            return false;

        KeyguardManager keyguard = (KeyguardManager) ctx.getSystemService(Context.KEYGUARD_SERVICE);
        if (keyguard == null)
            return false;

        return Build.VERSION.SDK_INT >= 23 ? keyguard.isDeviceSecure() : keyguard.isKeyguardSecure();
    }

    public static boolean isLocked() {
        Context ctx = Utils.context();
        if (ctx == null)
            return false;

        KeyguardManager keyguard = (KeyguardManager) ctx.getSystemService(Context.KEYGUARD_SERVICE);
        return keyguard != null && keyguard.isKeyguardLocked();
    }

    public static boolean isScreenOn() {
        Context ctx = Utils.context();
        if (ctx == null)
            return true;

        PowerManager power = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        return power == null || power.isInteractive();
    }

    public static String getResult(int requestId) {
        String result = results.remove(requestId);
        return result == null ? "" : result;
    }

    public static void cancel(int requestId) {
        CancellationSignal signal = signals.remove(requestId);
        if (signal != null)
            signal.cancel();
    }

    public static boolean authenticate(final int requestId, final String title, final String subtitle, final String description, final String negative, final boolean allowDeviceCredential) {
        final Activity activity = Utils.activity();
        if (activity == null || Build.VERSION.SDK_INT < 28) {
            results.put(requestId, "error:unsupported:Biometric prompt needs Android 9");
            return false;
        }

        Utils.runOnUi(new Runnable() {
            @Override
            public void run() {
                try {
                    show(activity, requestId, title, subtitle, description, negative, allowDeviceCredential);
                } catch (Exception e) {
                    results.put(requestId, "error:exception:" + e.getMessage());
                }
            }
        });
        return true;
    }

    @SuppressWarnings("deprecation")
    private static void show(Activity activity, final int requestId, String title, String subtitle, String description, String negative, boolean allowDeviceCredential) {
        Executor executor = activity.getMainExecutor();
        BiometricPrompt.Builder builder = new BiometricPrompt.Builder(activity);
        builder.setTitle(title == null || title.isEmpty() ? "Authenticate" : title);

        if (subtitle != null && !subtitle.isEmpty())
            builder.setSubtitle(subtitle);
        if (description != null && !description.isEmpty())
            builder.setDescription(description);

        boolean credential = allowDeviceCredential && Build.VERSION.SDK_INT >= 29;

        if (credential && Build.VERSION.SDK_INT >= 30) {
            builder.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK | BiometricManager.Authenticators.DEVICE_CREDENTIAL);
        } else if (credential) {
            builder.setDeviceCredentialAllowed(true);
        } else {
            builder.setNegativeButton(negative == null || negative.isEmpty() ? "Cancel" : negative, executor, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    signals.remove(requestId);
                    results.put(requestId, "error:cancelled:");
                }
            });
        }

        CancellationSignal signal = new CancellationSignal();
        signals.put(requestId, signal);

        builder.build().authenticate(signal, executor, new BiometricPrompt.AuthenticationCallback() {
            @Override
            public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                signals.remove(requestId);
                results.put(requestId, "success");
            }

            @Override
            public void onAuthenticationError(int code, CharSequence message) {
                signals.remove(requestId);
                results.put(requestId, "error:" + errorName(code) + ":" + (message == null ? "" : message));
            }
        });
    }

    private static String errorName(int code) {
        switch (code) {
            case BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED:
            case BiometricPrompt.BIOMETRIC_ERROR_CANCELED:
                return "cancelled";
            case BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT:
            case BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT_PERMANENT:
                return "lockout";
            case BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS:
                return "not_enrolled";
            case BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT:
            case BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE:
                return "not_available";
            case BiometricPrompt.BIOMETRIC_ERROR_TIMEOUT:
                return "timeout";
            default:
                return "error";
        }
    }
}
