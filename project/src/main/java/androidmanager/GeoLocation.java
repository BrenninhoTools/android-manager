package androidmanager;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public class GeoLocation {

    private static final int SIGNIFICANT_AGE_MS = 2 * 60 * 1000;

    private static LocationListener listener = null;
    private static Location best = null;
    private static volatile String latest = null;
    private static volatile int updates = 0;
    private static volatile boolean running = false;
    private static final List<String> activeProviders = new ArrayList<>();

    private static LocationManager manager() {
        Context ctx = Utils.context();
        return ctx != null ? (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE) : null;
    }

    private static boolean granted(String permission) {
        Context ctx = Utils.context();
        if (ctx == null)
            return false;

        if (Build.VERSION.SDK_INT < 23)
            return true;

        return ctx.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean hasPermission() {
        return granted(Manifest.permission.ACCESS_FINE_LOCATION) || granted(Manifest.permission.ACCESS_COARSE_LOCATION);
    }

    public static boolean hasPrecisePermission() {
        return granted(Manifest.permission.ACCESS_FINE_LOCATION);
    }

    public static boolean isEnabled() {
        LocationManager lm = manager();
        if (lm == null)
            return false;

        if (Build.VERSION.SDK_INT >= 28)
            return lm.isLocationEnabled();

        try {
            return lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER);
        } catch (Exception e) {
            return false;
        }
    }

    public static String getProviders() {
        JSONArray result = new JSONArray();
        LocationManager lm = manager();
        if (lm == null)
            return result.toString();

        try {
            for (String name : lm.getAllProviders()) {
                JSONObject item = new JSONObject();
                item.put("name", name);
                boolean enabled = false;
                try {
                    enabled = lm.isProviderEnabled(name);
                } catch (Exception e) {
                }
                item.put("enabled", enabled);
                result.put(item);
            }
        } catch (Exception e) {
        }
        return result.toString();
    }

    @SuppressWarnings("deprecation")
    private static JSONObject toJson(Location location) {
        JSONObject json = new JSONObject();
        if (location == null)
            return json;

        try {
            json.put("latitude", location.getLatitude());
            json.put("longitude", location.getLongitude());
            json.put("altitude", location.hasAltitude() ? location.getAltitude() : JSONObject.NULL);
            json.put("accuracy", location.hasAccuracy() ? location.getAccuracy() : JSONObject.NULL);
            json.put("speed", location.hasSpeed() ? location.getSpeed() : JSONObject.NULL);
            json.put("bearing", location.hasBearing() ? location.getBearing() : JSONObject.NULL);
            json.put("provider", location.getProvider() == null ? "" : location.getProvider());
            json.put("time", location.getTime());

            long age = Build.VERSION.SDK_INT >= 17
                ? (SystemClock.elapsedRealtimeNanos() - location.getElapsedRealtimeNanos()) / 1000000L
                : System.currentTimeMillis() - location.getTime();
            json.put("age", Math.max(0, age));

            if (Build.VERSION.SDK_INT >= 26) {
                json.put("verticalAccuracy", location.hasVerticalAccuracy() ? location.getVerticalAccuracyMeters() : JSONObject.NULL);
                json.put("speedAccuracy", location.hasSpeedAccuracy() ? location.getSpeedAccuracyMetersPerSecond() : JSONObject.NULL);
            }

            boolean mock = false;
            if (Build.VERSION.SDK_INT >= 31)
                mock = location.isMock();
            else if (Build.VERSION.SDK_INT >= 18)
                mock = location.isFromMockProvider();
            json.put("mock", mock);
        } catch (Exception e) {
        }
        return json;
    }

    private static boolean isBetter(Location candidate, Location current) {
        if (current == null)
            return true;

        long delta = candidate.getTime() - current.getTime();
        if (delta > SIGNIFICANT_AGE_MS)
            return true;
        if (delta < -SIGNIFICANT_AGE_MS)
            return false;

        float accuracyDelta = candidate.getAccuracy() - current.getAccuracy();
        boolean sameProvider = candidate.getProvider() != null && candidate.getProvider().equals(current.getProvider());

        if (accuracyDelta < 0)
            return true;
        if (delta > 0 && accuracyDelta <= 0)
            return true;
        if (delta > 0 && accuracyDelta <= 200 && sameProvider)
            return true;
        return false;
    }

    public static String getLastKnown() {
        LocationManager lm = manager();
        if (lm == null || !hasPermission())
            return "null";

        Location result = null;
        try {
            for (String provider : lm.getProviders(true)) {
                try {
                    Location location = lm.getLastKnownLocation(provider);
                    if (location != null && isBetter(location, result))
                        result = location;
                } catch (SecurityException e) {
                }
            }
        } catch (Exception e) {
        }

        if (best != null && isBetter(best, result))
            result = best;

        return result == null ? "null" : toJson(result).toString();
    }

    private static void accept(Location location) {
        if (location == null)
            return;

        synchronized (GeoLocation.class) {
            if (!isBetter(location, best))
                return;

            best = location;
            latest = toJson(location).toString();
            updates++;
        }
    }

    public static boolean start(final double intervalMs, final float minDistance, final boolean highAccuracy) {
        final LocationManager lm = manager();
        if (lm == null || !hasPermission())
            return false;

        stop();

        return Utils.callOnUi(() -> {
            listener = new LocationListener() {
                @Override
                public void onLocationChanged(Location location) {
                    accept(location);
                }

                @Override
                public void onStatusChanged(String provider, int status, Bundle extras) {
                }

                @Override
                public void onProviderEnabled(String provider) {
                }

                @Override
                public void onProviderDisabled(String provider) {
                }
            };

            List<String> providers = new ArrayList<>();
            List<String> available = lm.getProviders(true);

            if (Build.VERSION.SDK_INT >= 31 && available.contains(LocationManager.FUSED_PROVIDER)) {
                providers.add(LocationManager.FUSED_PROVIDER);
            } else {
                if (highAccuracy && hasPrecisePermission() && available.contains(LocationManager.GPS_PROVIDER))
                    providers.add(LocationManager.GPS_PROVIDER);
                if (available.contains(LocationManager.NETWORK_PROVIDER))
                    providers.add(LocationManager.NETWORK_PROVIDER);
                if (providers.isEmpty() && available.contains(LocationManager.PASSIVE_PROVIDER))
                    providers.add(LocationManager.PASSIVE_PROVIDER);
            }

            long minTime = (long) Math.max(0, intervalMs);
            for (String provider : providers) {
                try {
                    lm.requestLocationUpdates(provider, minTime, Math.max(0, minDistance), listener, Looper.getMainLooper());
                    activeProviders.add(provider);
                } catch (SecurityException e) {
                } catch (Exception e) {
                }
            }

            running = !activeProviders.isEmpty();
            if (!running)
                listener = null;
            return running;
        }, false);
    }

    public static void stop() {
        final LocationManager lm = manager();
        final LocationListener current = listener;
        listener = null;
        running = false;
        activeProviders.clear();

        if (lm == null || current == null)
            return;

        Utils.runOnUi(() -> {
            try {
                lm.removeUpdates(current);
            } catch (Exception e) {
            }
        });
    }

    public static boolean isRunning() {
        return running;
    }

    public static String getActiveProviders() {
        return new JSONArray(activeProviders).toString();
    }

    public static int getUpdateCount() {
        return updates;
    }

    public static String getLatest() {
        String value = latest;
        return value == null ? "null" : value;
    }

    public static double distanceBetween(double lat1, double lon1, double lat2, double lon2) {
        float[] result = new float[1];
        Location.distanceBetween(lat1, lon1, lat2, lon2, result);
        return result[0];
    }

    public static double bearingBetween(double lat1, double lon1, double lat2, double lon2) {
        float[] result = new float[2];
        Location.distanceBetween(lat1, lon1, lat2, lon2, result);
        return result[1];
    }

    public static boolean isGeocoderAvailable() {
        return Geocoder.isPresent();
    }

    private static JSONArray addresses(List<Address> list) {
        JSONArray result = new JSONArray();
        if (list == null)
            return result;

        for (Address address : list) {
            try {
                JSONObject json = new JSONObject();
                StringBuilder line = new StringBuilder();
                for (int i = 0; i <= address.getMaxAddressLineIndex(); i++) {
                    if (i > 0)
                        line.append(", ");
                    line.append(address.getAddressLine(i));
                }

                json.put("address", line.toString());
                json.put("latitude", address.hasLatitude() ? address.getLatitude() : JSONObject.NULL);
                json.put("longitude", address.hasLongitude() ? address.getLongitude() : JSONObject.NULL);
                json.put("country", address.getCountryName() == null ? "" : address.getCountryName());
                json.put("countryCode", address.getCountryCode() == null ? "" : address.getCountryCode());
                json.put("state", address.getAdminArea() == null ? "" : address.getAdminArea());
                json.put("city", address.getLocality() != null ? address.getLocality() : (address.getSubAdminArea() == null ? "" : address.getSubAdminArea()));
                json.put("district", address.getSubLocality() == null ? "" : address.getSubLocality());
                json.put("street", address.getThoroughfare() == null ? "" : address.getThoroughfare());
                json.put("number", address.getSubThoroughfare() == null ? "" : address.getSubThoroughfare());
                json.put("postalCode", address.getPostalCode() == null ? "" : address.getPostalCode());
                json.put("feature", address.getFeatureName() == null ? "" : address.getFeatureName());
                result.put(json);
            } catch (Exception e) {
            }
        }
        return result;
    }

    private static Locale locale(String tag) {
        if (tag == null || tag.isEmpty() || Build.VERSION.SDK_INT < 21)
            return Locale.getDefault();
        return Locale.forLanguageTag(tag);
    }

    @SuppressWarnings("deprecation")
    public static int reverseGeocode(final double latitude, final double longitude, final int maxResults, final String language) {
        return Jobs.submit(() -> {
            Context ctx = Utils.context();
            if (ctx == null || !Geocoder.isPresent())
                return "[]";

            Geocoder geocoder = new Geocoder(ctx, locale(language));
            return addresses(geocoder.getFromLocation(latitude, longitude, Math.max(1, maxResults))).toString();
        });
    }

    @SuppressWarnings("deprecation")
    public static int geocode(final String query, final int maxResults, final String language) {
        return Jobs.submit(() -> {
            Context ctx = Utils.context();
            if (ctx == null || query == null || query.isEmpty() || !Geocoder.isPresent())
                return "[]";

            Geocoder geocoder = new Geocoder(ctx, locale(language));
            return addresses(geocoder.getFromLocationName(query, Math.max(1, maxResults))).toString();
        });
    }

    public static boolean openSettings(int requestCode) {
        return Utils.startForResult(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS), requestCode);
    }
}
