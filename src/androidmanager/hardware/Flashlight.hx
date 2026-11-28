package androidmanager.hardware;

#if android
import androidmanager.jni.JNICache;
#end

class Flashlight {
	private static inline final CLASS:String = "androidmanager/Flashlight";

	public static var available(get, never):Bool;
	public static var enabled(get, set):Bool;
	public static var maxStrength(get, never):Int;
	public static var strength(get, set):Int;

	public static function turnOn():Bool
		return invoke("setEnabled", "(Z)Z", [true], false);

	public static function turnOff():Bool
		return invoke("setEnabled", "(Z)Z", [false], false);

	public static function toggle():Bool
		return enabled ? turnOff() : turnOn();

	public static function setLevel(level:Float):Bool {
		var max:Int = maxStrength;
		var value:Int = Math.round(Math.max(0, Math.min(1, level)) * max);
		if (level > 0 && value < 1)
			value = 1;
		return invoke("setStrength", "(I)Z", [value], false);
	}

	private static function get_available():Bool
		return invoke("isAvailable", "()Z", [], false);

	private static function get_enabled():Bool
		return invoke("isOn", "()Z", [], false);

	private static function set_enabled(value:Bool):Bool {
		invoke("setEnabled", "(Z)Z", [value], false);
		return value;
	}

	private static function get_maxStrength():Int
		return invoke("getMaxStrength", "()I", [], 1);

	private static function get_strength():Int
		return invoke("getStrength", "()I", [], 0);

	private static function set_strength(value:Int):Int {
		invoke("setStrength", "(I)Z", [value], false);
		return value;
	}

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
