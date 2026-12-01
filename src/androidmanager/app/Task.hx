package androidmanager.app;

#if android
import androidmanager.jni.JNICache;
#end

class Task {
	private static inline final CLASS:String = "androidmanager/TaskManager";

	public static var recentsLabel(get, never):String;
	public static var recentsColor(get, never):Int;
	public static var isRoot(get, never):Bool;

	public static function setRecents(label:String, color:Int = 0):Bool
		return invoke("setRecents", "(Ljava/lang/String;I)Z", [label, color], false);

	public static function close():Bool
		return invoke("close", "()Z", [], false);

	public static function recreate():Bool
		return invoke("recreate", "()Z", [], false);

	private static function get_recentsLabel():String
		return invoke("getRecentsLabel", "()Ljava/lang/String;", [], "");

	private static function get_recentsColor():Int
		return invoke("getRecentsColor", "()I", [], 0);

	private static function get_isRoot():Bool
		return invoke("isTaskRoot", "()Z", [], false);

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
