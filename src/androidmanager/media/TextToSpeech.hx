package androidmanager.media;

#if android
import androidmanager.jni.JNICache;
#end
import androidmanager.tools.Poller;
import haxe.Json;
import lime.app.Event;

enum abstract SpeechState(Int) from Int to Int {
	var IDLE = 0;
	var INITIALIZING = 1;
	var READY = 2;
	var FAILED = 3;
}

class TextToSpeech {
	private static inline final CLASS:String = "androidmanager/Speech";

	public static var onFinished(default, null):Event<Void->Void> = new Event<Void->Void>();

	public static var state(get, never):SpeechState;
	public static var speaking(get, never):Bool;
	public static var pitch(default, set):Float = 1.0;
	public static var rate(default, set):Float = 1.0;
	public static var language(default, set):String = "";

	private static var lastFinished:Int = 0;
	private static var watching:Bool = false;

	public static function init():Void
		invoke("init", "()V", []);

	public static function speak(text:String, interrupt:Bool = true):Bool {
		var result:Bool = invoke("speak", "(Ljava/lang/String;Z)Z", [text == null ? "" : text, interrupt], false);
		watch();
		return result;
	}

	public static function stop():Void
		invoke("stop", "()V", []);

	public static function shutdown():Void
		invoke("shutdown", "()V", []);

	public static function getLanguages():Array<String> {
		var raw:Null<String> = invoke("getLanguages", "()Ljava/lang/String;", [], "[]");
		try {
			var parsed:Dynamic = Json.parse(raw == null ? "[]" : raw);
			return parsed == null ? [] : cast parsed;
		} catch (e:Dynamic) {
			return [];
		}
	}

	private static function watch():Void {
		if (watching)
			return;

		watching = true;
		Poller.add(function():Bool {
			var finished:Int = invoke("getFinishedCount", "()I", [], 0);
			if (finished != lastFinished) {
				lastFinished = finished;
				onFinished.dispatch();
			}

			if (!speaking) {
				watching = false;
				return true;
			}
			return false;
		});
	}

	private static function get_state():SpeechState
		return invoke("getState", "()I", [], IDLE);

	private static function get_speaking():Bool
		return invoke("isSpeaking", "()Z", [], false);

	private static function set_pitch(value:Float):Float {
		invoke("setPitch", "(F)V", [value]);
		return pitch = value;
	}

	private static function set_rate(value:Float):Float {
		invoke("setRate", "(F)V", [value]);
		return rate = value;
	}

	private static function set_language(value:String):String {
		invoke("setLanguage", "(Ljava/lang/String;)Z", [value == null ? "" : value], false);
		return language = value;
	}

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
