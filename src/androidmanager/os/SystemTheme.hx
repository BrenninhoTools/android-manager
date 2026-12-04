package androidmanager.os;

#if android
import androidmanager.jni.JNICache;
#end
import haxe.Json;

enum abstract ThemePalette(String) from String to String {
	var ACCENT1 = "accent1";
	var ACCENT2 = "accent2";
	var ACCENT3 = "accent3";
	var NEUTRAL1 = "neutral1";
	var NEUTRAL2 = "neutral2";
}

typedef ThemePaletteInfo = {
	var available:Bool;
	var dark:Bool;
	var contrast:Float;
	var ?accent1:Array<Int>;
	var ?accent2:Array<Int>;
	var ?accent3:Array<Int>;
	var ?neutral1:Array<Int>;
	var ?neutral2:Array<Int>;
}

class SystemTheme {
	private static inline final CLASS:String = "androidmanager/SystemTheme";

	public static final SHADES:Array<Int> = [0, 10, 50, 100, 200, 300, 400, 500, 600, 700, 800, 900, 1000];

	public static var dynamicColors(get, never):Bool;
	public static var darkMode(get, never):Bool;
	public static var contrast(get, never):Float;
	public static var accent(get, never):Int;
	public static var accentDark(get, never):Int;
	public static var accentLight(get, never):Int;
	public static var background(get, never):Int;

	public static function color(palette:ThemePalette, shade:Int = 500, fallback:Int = 0):Int {
		var value:Int = invoke("getColor", "(Ljava/lang/String;I)I", [palette, shade], 0);
		return value == 0 ? fallback : value;
	}

	public static function palette():Null<ThemePaletteInfo> {
		var raw:Null<String> = invoke("getPalette", "()Ljava/lang/String;", [], null);
		if (raw == null || raw == "" || raw == "{}")
			return null;
		try {
			return cast Json.parse(raw);
		} catch (e:Dynamic) {
			return null;
		}
	}

	public static function shadeIndex(shade:Int):Int {
		var best:Int = 0;
		for (i in 0...SHADES.length) {
			if (Math.abs(SHADES[i] - shade) < Math.abs(SHADES[best] - shade))
				best = i;
		}
		return best;
	}

	private static function get_dynamicColors():Bool
		return invoke("isDynamicColorAvailable", "()Z", [], false);

	private static function get_darkMode():Bool
		return invoke("isDarkMode", "()Z", [], false);

	private static function get_contrast():Float
		return invoke("getContrast", "()F", [], 0.0);

	private static function get_accent():Int
		return color(ACCENT1, darkMode ? 200 : 600);

	private static function get_accentDark():Int
		return color(ACCENT1, 800);

	private static function get_accentLight():Int
		return color(ACCENT1, 100);

	private static function get_background():Int
		return color(NEUTRAL1, darkMode ? 900 : 10);

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
