package androidmanager.security;

#if android
import androidmanager.jni.JNICache;
#end
import haxe.Json;

class SecureStorage {
	private static inline final CLASS:String = "androidmanager/SecureStorage";

	public static var supported(get, never):Bool;

	public static function set(key:String, value:Null<String>):Bool
		return invoke("set", "(Ljava/lang/String;Ljava/lang/String;)Z", [key, value], false);

	public static function get(key:String, ?fallback:String):Null<String> {
		var value:Null<String> = invoke("get", "(Ljava/lang/String;)Ljava/lang/String;", [key], null);
		return value == null ? fallback : value;
	}

	public static function setObject(key:String, value:Dynamic):Bool
		return set(key, Json.stringify(value));

	public static function getObject(key:String):Dynamic {
		var raw:Null<String> = get(key);
		if (raw == null)
			return null;
		try {
			return Json.parse(raw);
		} catch (e:Dynamic) {
			return null;
		}
	}

	public static function has(key:String):Bool
		return invoke("has", "(Ljava/lang/String;)Z", [key], false);

	public static function remove(key:String):Bool
		return invoke("remove", "(Ljava/lang/String;)Z", [key], false);

	public static function clear():Bool
		return invoke("clear", "()Z", [], false);

	public static function keys():Array<String> {
		try {
			var parsed:Dynamic = Json.parse(invoke("keys", "()Ljava/lang/String;", [], "[]"));
			return parsed == null ? [] : cast parsed;
		} catch (e:Dynamic) {
			return [];
		}
	}

	private static function get_supported():Bool
		return invoke("isSupported", "()Z", [], false);

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
