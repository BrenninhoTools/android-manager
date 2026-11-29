package androidmanager;

import android.content.Context;
import android.os.Build;
import android.os.LocaleList;
import android.text.TextUtils;
import android.view.View;

import org.json.JSONArray;

import java.util.Currency;
import java.util.Locale;
import java.util.TimeZone;

public class LocaleInfo {

    private static Locale current() {
        Context ctx = Utils.context();
        if (ctx != null) {
            try {
                if (Build.VERSION.SDK_INT >= 24)
                    return ctx.getResources().getConfiguration().getLocales().get(0);
                return ctx.getResources().getConfiguration().locale;
            } catch (Exception e) {
            }
        }
        return Locale.getDefault();
    }

    public static String getLanguage() {
        return current().getLanguage();
    }

    public static String getCountry() {
        return current().getCountry();
    }

    public static String getLanguageTag() {
        Locale locale = current();
        return Build.VERSION.SDK_INT >= 21 ? locale.toLanguageTag() : locale.toString().replace('_', '-');
    }

    public static String getDisplayName() {
        Locale locale = current();
        return locale.getDisplayName(locale);
    }

    public static String getPreferredLanguages() {
        JSONArray array = new JSONArray();
        if (Build.VERSION.SDK_INT >= 24) {
            LocaleList list = LocaleList.getDefault();
            for (int i = 0; i < list.size(); i++)
                array.put(list.get(i).toLanguageTag());
        } else {
            array.put(getLanguageTag());
        }
        return array.toString();
    }

    public static boolean is24HourFormat() {
        Context ctx = Utils.context();
        return ctx != null && android.text.format.DateFormat.is24HourFormat(ctx);
    }

    public static boolean isRightToLeft() {
        return TextUtils.getLayoutDirectionFromLocale(current()) == View.LAYOUT_DIRECTION_RTL;
    }

    public static String getCurrencyCode() {
        try {
            Currency currency = Currency.getInstance(current());
            return currency != null ? currency.getCurrencyCode() : "";
        } catch (Exception e) {
            return "";
        }
    }

    public static String getCurrencySymbol() {
        try {
            Currency currency = Currency.getInstance(current());
            return currency != null ? currency.getSymbol(current()) : "";
        } catch (Exception e) {
            return "";
        }
    }

    public static int getTimeZoneOffset() {
        return TimeZone.getDefault().getOffset(System.currentTimeMillis()) / 60000;
    }

    public static String getAppLanguages() {
        if (Build.VERSION.SDK_INT < 33)
            return "";
        Context ctx = Utils.context();
        if (ctx == null)
            return "";
        try {
            android.app.LocaleManager manager = ctx.getSystemService(android.app.LocaleManager.class);
            return manager != null ? manager.getApplicationLocales().toLanguageTags() : "";
        } catch (Exception e) {
            return "";
        }
    }

    public static boolean setAppLanguages(String tags) {
        if (Build.VERSION.SDK_INT < 33)
            return false;
        Context ctx = Utils.context();
        if (ctx == null)
            return false;
        try {
            android.app.LocaleManager manager = ctx.getSystemService(android.app.LocaleManager.class);
            if (manager == null)
                return false;
            manager.setApplicationLocales(LocaleList.forLanguageTags(tags == null ? "" : tags));
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
