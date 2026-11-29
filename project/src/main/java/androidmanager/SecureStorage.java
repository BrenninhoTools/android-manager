package androidmanager;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import org.json.JSONArray;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class SecureStorage {

    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String ALIAS = "androidmanager_secure_storage";
    private static final String PREFS = "androidmanager_secure";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;

    public static boolean isSupported() {
        return Build.VERSION.SDK_INT >= 23 && key() != null;
    }

    private static SharedPreferences prefs() {
        Context ctx = Utils.context();
        return ctx != null ? ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE) : null;
    }

    private static synchronized SecretKey key() {
        if (Build.VERSION.SDK_INT < 23)
            return null;
        try {
            KeyStore store = KeyStore.getInstance(KEYSTORE);
            store.load(null);
            if (store.containsAlias(ALIAS))
                return ((KeyStore.SecretKeyEntry) store.getEntry(ALIAS, null)).getSecretKey();

            KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
            generator.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build());
            return generator.generateKey();
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean set(String name, String value) {
        SharedPreferences prefs = prefs();
        SecretKey secret = key();
        if (prefs == null || secret == null || name == null)
            return false;
        if (value == null)
            return remove(name);
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, secret);
            byte[] iv = cipher.getIV();
            byte[] data = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
            byte[] output = new byte[iv.length + data.length];
            System.arraycopy(iv, 0, output, 0, iv.length);
            System.arraycopy(data, 0, output, iv.length, data.length);
            return prefs.edit().putString(name, Base64.encodeToString(output, Base64.NO_WRAP)).commit();
        } catch (Exception e) {
            return false;
        }
    }

    public static String get(String name) {
        SharedPreferences prefs = prefs();
        SecretKey secret = key();
        if (prefs == null || secret == null || name == null)
            return null;
        String stored = prefs.getString(name, null);
        if (stored == null)
            return null;
        try {
            byte[] input = Base64.decode(stored, Base64.NO_WRAP);
            if (input.length <= IV_LENGTH)
                return null;
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, secret, new GCMParameterSpec(128, input, 0, IV_LENGTH));
            byte[] data = cipher.doFinal(input, IV_LENGTH, input.length - IV_LENGTH);
            return new String(data, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }

    public static boolean has(String name) {
        SharedPreferences prefs = prefs();
        return prefs != null && name != null && prefs.contains(name);
    }

    public static boolean remove(String name) {
        SharedPreferences prefs = prefs();
        return prefs != null && name != null && prefs.edit().remove(name).commit();
    }

    public static boolean clear() {
        SharedPreferences prefs = prefs();
        return prefs != null && prefs.edit().clear().commit();
    }

    public static String keys() {
        JSONArray array = new JSONArray();
        SharedPreferences prefs = prefs();
        if (prefs != null)
            for (String name : prefs.getAll().keySet())
                array.put(name);
        return array.toString();
    }
}
