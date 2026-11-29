package androidmanager.app;

#if android
import androidmanager.jni.JNICache;
#end
import androidmanager.tools.Poller;
import haxe.Json;
import lime.app.Event;

class Shortcuts {
	private static inline final CLASS:String = "androidmanager/Shortcuts";

	public static var onLaunch(default, null):Event<String->Void> = new Event<String->Void>();

	public static var supported(get, never):Bool;
	public static var pinSupported(get, never):Bool;
	public static var maxCount(get, never):Int;
	public static var ids(get, never):Array<String>;

	private static var watching:Bool = false;

	public static function add(id:String, label:String, ?longLabel:String, rank:Int = 0):Bool
		return invoke("add", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;I)Z", [id, label, longLabel == null ? "" : longLabel, rank], false);

	public static function remove(id:String):Bool
		return invoke("remove", "(Ljava/lang/String;)Z", [id], false);

	public static function removeAll():Bool
		return invoke("removeAll", "()Z", [], false);

	public static function reportUsed(id:String):Void
		invoke("reportUsed", "(Ljava/lang/String;)V", [id]);

	public static function requestPin(id:String, label:String, ?longLabel:String):Bool
		return invoke("requestPin", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Z", [id, label, longLabel == null ? "" : longLabel], false);

	public static function consumeLaunch():Null<String> {
		var id:Null<String> = invoke("consumeLaunch", "()Ljava/lang/String;", [], "");
		return id == null || id == "" ? null : id;
	}

	public static function listen():Void {
		if (watching)
			return;
		watching = true;
		Poller.add(function():Bool {
			if (!watching)
				return true;
			var id:Null<String> = consumeLaunch();
			if (id != null)
				onLaunch.dispatch(id);
			return false;
		});
	}

	public static function stopListening():Void
		watching = false;

	private static function get_supported():Bool
		return invoke("isSupported", "()Z", [], false);

	private static function get_pinSupported():Bool
		return invoke("isPinSupported", "()Z", [], false);

	private static function get_maxCount():Int
		return invoke("getMaxCount", "()I", [], 0);

	private static function get_ids():Array<String> {
		try {
			var parsed:Dynamic = Json.parse(invoke("getIds", "()Ljava/lang/String;", [], "[]"));
			return parsed == null ? [] : cast parsed;
		} catch (e:Dynamic) {
			return [];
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
