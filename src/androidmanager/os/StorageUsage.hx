package androidmanager.os;

#if android
import androidmanager.jni.JNICache;
#end
import haxe.Json;

typedef StorageStats = {
	var appBytes:Float;
	var dataBytes:Float;
	var cacheBytes:Float;
	var totalBytes:Float;
	var freeBytes:Float;
	var deviceBytes:Float;
}

class StorageUsage {
	private static inline final CLASS:String = "androidmanager/StorageUsage";

	public static var cacheBytes(get, never):Float;

	public static function stats():StorageStats {
		var result:StorageStats = {
			appBytes: 0,
			dataBytes: 0,
			cacheBytes: 0,
			totalBytes: 0,
			freeBytes: 0,
			deviceBytes: 0
		};
		var raw:String = invoke("getStats", "()Ljava/lang/String;", [], "{}");
		try {
			var parsed:Dynamic = Json.parse(raw != null ? raw : "{}");
			for (field in Reflect.fields(result))
				if (Reflect.hasField(parsed, field))
					Reflect.setField(result, field, Std.parseFloat(Std.string(Reflect.field(parsed, field))));
		} catch (e:Dynamic) {}
		return result;
	}

	public static function clearCache():Float
		return invoke("clearCache", "()D", [], 0.0);

	public static function folderSize(path:String):Float
		return invoke("getFolderSize", "(Ljava/lang/String;)D", [path], 0.0);

	public static function format(bytes:Float, decimals:Int = 1):String {
		var units:Array<String> = ["B", "KB", "MB", "GB", "TB"];
		var value:Float = bytes < 0 ? 0 : bytes;
		var unit:Int = 0;
		while (value >= 1024 && unit < units.length - 1) {
			value /= 1024;
			unit++;
		}
		var scale:Float = Math.pow(10, unit == 0 ? 0 : decimals);
		return Std.string(Math.round(value * scale) / scale) + " " + units[unit];
	}

	private static function get_cacheBytes():Float
		return invoke("getCacheBytes", "()D", [], 0.0);

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
