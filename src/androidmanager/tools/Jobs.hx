package androidmanager.tools;

#if android
import androidmanager.jni.JNICache;
#end
import haxe.Json;

class Jobs {
	private static inline final CLASS:String = "androidmanager/Jobs";

	public static function await(id:Int, callback:Dynamic->Void):Void {
		if (id <= 0) {
			if (callback != null)
				callback(null);
			return;
		}

		Poller.add(function():Bool {
			if (!invoke("isDone", "(I)Z", [id], true))
				return false;

			var raw:Null<String> = invoke("take", "(I)Ljava/lang/String;", [id], null);
			if (callback != null)
				callback(parse(raw));
			return true;
		});
	}

	public static function cancel(id:Int):Bool
		return invoke("cancel", "(I)Z", [id], false);

	public static function isDone(id:Int):Bool
		return invoke("isDone", "(I)Z", [id], true);

	public static function parse(raw:Null<String>):Dynamic {
		if (raw == null || raw.length == 0)
			return null;

		try {
			return Json.parse(raw);
		} catch (e:Dynamic) {
			return null;
		}
	}

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
