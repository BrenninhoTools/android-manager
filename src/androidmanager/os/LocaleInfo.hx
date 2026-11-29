package androidmanager.os;

#if android
import androidmanager.jni.JNICache;
#end
import haxe.Json;

class LocaleInfo {
	private static inline final CLASS:String = "androidmanager/LocaleInfo";

	public static var language(get, never):String;
	public static var country(get, never):String;
	public static var languageTag(get, never):String;
	public static var displayName(get, never):String;
	public static var preferredLanguages(get, never):Array<String>;
	public static var use24HourFormat(get, never):Bool;
	public static var rightToLeft(get, never):Bool;
	public static var currencyCode(get, never):String;
	public static var currencySymbol(get, never):String;
	public static var timeZoneOffset(get, never):Int;
	public static var appLanguages(get, set):String;

	private static function get_language():String
		return string("getLanguage", "en");

	private static function get_country():String
		return string("getCountry", "");

	private static function get_languageTag():String
		return string("getLanguageTag", "en");

	private static function get_displayName():String
		return string("getDisplayName", "");

	private static function get_preferredLanguages():Array<String> {
		try {
			var parsed:Dynamic = Json.parse(string("getPreferredLanguages", "[]"));
			return parsed == null ? [] : cast parsed;
		} catch (e:Dynamic) {
			return [];
		}
	}

	private static function get_use24HourFormat():Bool
		return invoke("is24HourFormat", "()Z", [], true);

	private static function get_rightToLeft():Bool
		return invoke("isRightToLeft", "()Z", [], false);

	private static function get_currencyCode():String
		return string("getCurrencyCode", "");

	private static function get_currencySymbol():String
		return string("getCurrencySymbol", "");

	private static function get_timeZoneOffset():Int
		return invoke("getTimeZoneOffset", "()I", [], 0);

	private static function get_appLanguages():String
		return string("getAppLanguages", "");

	private static function set_appLanguages(value:String):String {
		invoke("setAppLanguages", "(Ljava/lang/String;)Z", [value == null ? "" : value], false);
		return value;
	}

	private static function string(method:String, fallback:String):String {
		var value:Null<String> = invoke(method, "()Ljava/lang/String;", [], fallback);
		return value == null ? fallback : value;
	}

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
