package androidmanager.os;

#if android
import androidmanager.jni.JNICache;
#end
import haxe.Json;

enum abstract ColorCorrection(Int) from Int to Int {
	var NONE = -1;
	var MONOCHROMACY = 0;
	var PROTANOMALY = 11;
	var DEUTERANOMALY = 12;
	var TRITANOMALY = 13;
}

typedef AccessibilityInfo = {
	var enabled:Bool;
	var screenReader:Bool;
	var fontScale:Float;
	var boldText:Bool;
	var animatorScale:Float;
	var transitionScale:Float;
	var reduceMotion:Bool;
	var highContrastText:Bool;
	var colorInversion:Bool;
	var colorCorrection:Bool;
	var colorCorrectionMode:Int;
}

class Accessibility {
	private static inline final CLASS:String = "androidmanager/Accessibility";

	public static var enabled(get, never):Bool;
	public static var screenReader(get, never):Bool;
	public static var fontScale(get, never):Float;
	public static var boldText(get, never):Bool;
	public static var animatorScale(get, never):Float;
	public static var transitionScale(get, never):Float;
	public static var reduceMotion(get, never):Bool;
	public static var highContrastText(get, never):Bool;
	public static var colorInversion(get, never):Bool;
	public static var colorCorrection(get, never):ColorCorrection;

	public static function announce(text:String):Void
		invoke("announce", "(Ljava/lang/String;)V", [text]);

	public static function recommendedTimeout(originalMs:Int, visual:Bool = true, text:Bool = true, controls:Bool = false):Int
		return invoke("getRecommendedTimeout", "(IZZZ)I", [originalMs, visual, text, controls], originalMs);

	public static function getInfo():Null<AccessibilityInfo> {
		var raw:Null<String> = invoke("getInfo", "()Ljava/lang/String;", [], null);
		if (raw == null || raw == "" || raw == "{}")
			return null;
		try {
			return cast Json.parse(raw);
		} catch (e:Dynamic) {
			return null;
		}
	}

	private static function get_enabled():Bool
		return invoke("isEnabled", "()Z", [], false);

	private static function get_screenReader():Bool
		return invoke("isScreenReaderEnabled", "()Z", [], false);

	private static function get_fontScale():Float
		return invoke("getFontScale", "()F", [], 1.0);

	private static function get_boldText():Bool
		return invoke("isBoldText", "()Z", [], false);

	private static function get_animatorScale():Float
		return invoke("getAnimatorScale", "()F", [], 1.0);

	private static function get_transitionScale():Float
		return invoke("getTransitionScale", "()F", [], 1.0);

	private static function get_reduceMotion():Bool
		return invoke("isReduceMotion", "()Z", [], false);

	private static function get_highContrastText():Bool
		return invoke("isHighContrastText", "()Z", [], false);

	private static function get_colorInversion():Bool
		return invoke("isColorInversion", "()Z", [], false);

	private static function get_colorCorrection():ColorCorrection
		return invoke("getColorCorrectionMode", "()I", [], NONE);

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
