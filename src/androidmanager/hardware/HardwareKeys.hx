package androidmanager.hardware;

import androidmanager.tools.Poller;
#if android
import androidmanager.jni.JNICache;
#end
import lime.app.Event;

enum abstract KeyCode(Int) from Int to Int {
	var BACK = 4;
	var DPAD_UP = 19;
	var DPAD_DOWN = 20;
	var DPAD_LEFT = 21;
	var DPAD_RIGHT = 22;
	var DPAD_CENTER = 23;
	var VOLUME_UP = 24;
	var VOLUME_DOWN = 25;
	var CAMERA = 27;
	var HEADSET_HOOK = 79;
	var FOCUS = 80;
	var MENU = 82;
	var SEARCH = 84;
	var MEDIA_PLAY_PAUSE = 85;
	var MEDIA_STOP = 86;
	var MEDIA_NEXT = 87;
	var MEDIA_PREVIOUS = 88;
	var BUTTON_A = 96;
	var BUTTON_B = 97;
	var BUTTON_X = 99;
	var BUTTON_Y = 100;
	var BUTTON_L1 = 102;
	var BUTTON_R1 = 103;
	var BUTTON_L2 = 104;
	var BUTTON_R2 = 105;
	var BUTTON_THUMBL = 106;
	var BUTTON_THUMBR = 107;
	var BUTTON_START = 108;
	var BUTTON_SELECT = 109;
	var BUTTON_MODE = 110;
	var MEDIA_PLAY = 126;
	var MEDIA_PAUSE = 127;
	var VOLUME_MUTE = 164;
}

typedef HardwareKeyEvent = {
	var code:Int;
	var name:String;
	var down:Bool;
	var repeat:Int;
	var longPress:Bool;
	var deviceId:Int;
	var time:Float;
}

class HardwareKeys {
	private static inline final CLASS:String = "androidmanager/HardwareKeys";

	public static var onKeyDown(default, null):Event<HardwareKeyEvent->Void> = new Event<HardwareKeyEvent->Void>();
	public static var onKeyUp(default, null):Event<HardwareKeyEvent->Void> = new Event<HardwareKeyEvent->Void>();
	public static var onVolumeStep(default, null):Event<Int->Void> = new Event<Int->Void>();
	public static var onMute(default, null):Event<Void->Void> = new Event<Void->Void>();

	public static var volumeKeysCaptured(get, set):Bool;
	public static var installed(get, never):Bool;

	private static var polling:Bool = false;
	private static var active:Bool = false;

	public static function install():Bool
		return invoke("install", "()Z", [], false);

	public static function capture(code:KeyCode, value:Bool = true):Void {
		invoke("setCaptured", "(IZ)V", [code, value]);
		if (value)
			startPolling();
	}

	public static function release(code:KeyCode):Void
		capture(code, false);

	public static function isCaptured(code:KeyCode):Bool
		return invoke("isCaptured", "(I)Z", [code], false);

	public static function watch(code:KeyCode, value:Bool = true):Void {
		invoke("setWatched", "(IZ)V", [code, value]);
		if (value)
			startPolling();
	}

	public static function isWatched(code:KeyCode):Bool
		return invoke("isWatched", "(I)Z", [code], false);

	public static function releaseAll():Void {
		invoke("releaseAll", "()V", []);
		active = false;
	}

	public static function consumeVolumeSteps():Int
		return invoke("consumeVolumeSteps", "()I", [], 0);

	public static function consumeMutePresses():Int
		return invoke("consumeMutePresses", "()I", [], 0);

	public static function keyName(code:KeyCode):String
		return invoke("keyName", "(I)Ljava/lang/String;", [code], Std.string(code));

	public static function keyCode(name:String):Int
		return invoke("keyCode", "(Ljava/lang/String;)I", [name], 0);

	public static function poll():Void {
		#if android
		final content:Null<String> = invoke("pollEvents", "()Ljava/lang/String;", [], "");
		if (content != null && content.length > 0) {
			var events:Array<HardwareKeyEvent> = [];
			try {
				events = haxe.Json.parse(content);
			} catch (e:Dynamic) {
				events = [];
			}
			for (event in events) {
				if (event.down)
					onKeyDown.dispatch(event);
				else
					onKeyUp.dispatch(event);
			}
		}

		if (onVolumeStep.__listeners.length > 0) {
			final steps:Int = consumeVolumeSteps();
			if (steps != 0)
				onVolumeStep.dispatch(steps);
		}

		if (onMute.__listeners.length > 0) {
			for (_ in 0...consumeMutePresses())
				onMute.dispatch();
		}
		#end
	}

	private static function startPolling():Void {
		active = true;
		if (polling)
			return;
		polling = true;
		Poller.add(function():Bool {
			if (!active) {
				polling = false;
				return true;
			}
			poll();
			return false;
		});
	}

	private static function get_volumeKeysCaptured():Bool
		return invoke("areVolumeKeysCaptured", "()Z", [], false);

	private static function set_volumeKeysCaptured(value:Bool):Bool {
		invoke("setVolumeKeysCaptured", "(Z)V", [value]);
		if (value)
			startPolling();
		return value;
	}

	private static function get_installed():Bool
		return invoke("isInstalled", "()Z", [], false);

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
