package androidmanager.hardware;

import androidmanager.tools.Poller;
#if android
import androidmanager.jni.JNICache;
#end
import lime.app.Event;

typedef GamepadBattery = {
	var present:Bool;
	var level:Int;
	var status:String;
}

typedef GamepadInfo = {
	var id:Int;
	var name:String;
	var descriptor:String;
	var vendorId:Int;
	var productId:Int;
	var controllerNumber:Int;
	var external:Bool;
	var vibrators:Int;
	var axes:Array<String>;
	var battery:GamepadBattery;
	var lights:Int;
}

typedef GamepadEvent = {
	var type:String;
	var id:Int;
	var name:String;
	var gamepad:Bool;
	var time:Float;
}

class Gamepad {
	private static inline final CLASS:String = "androidmanager/Gamepads";

	public static var onConnect(default, null):Event<GamepadEvent->Void> = new Event<GamepadEvent->Void>();
	public static var onDisconnect(default, null):Event<GamepadEvent->Void> = new Event<GamepadEvent->Void>();
	public static var onChange(default, null):Event<GamepadEvent->Void> = new Event<GamepadEvent->Void>();

	public static var count(get, never):Int;
	public static var connected(get, never):Bool;
	public static var listening(default, null):Bool = false;

	private static var polling:Bool = false;

	public static function list():Array<GamepadInfo>
		return parse(invoke("getGamepads", "()Ljava/lang/String;", [], "[]"), []);

	public static function get(id:Int):Null<GamepadInfo>
		return parse(invoke("getGamepad", "(I)Ljava/lang/String;", [id], ""), null);

	public static function first():Null<GamepadInfo> {
		final all:Array<GamepadInfo> = list();
		return all.length > 0 ? all[0] : null;
	}

	public static function getBattery(id:Int):Null<GamepadBattery>
		return parse(invoke("getBattery", "(I)Ljava/lang/String;", [id], ""), null);

	public static function vibrate(id:Int, duration:Int = 200, strength:Float = 1):Bool {
		if (strength <= 0) {
			cancelVibration(id);
			return false;
		}
		return invoke("vibrate", "(III)Z", [id, duration, amplitude(strength)], false);
	}

	public static function vibrateDual(id:Int, duration:Int = 200, left:Float = 1, right:Float = 1):Bool
		return invoke("vibrateDual", "(IIII)Z", [id, duration, amplitude(left), amplitude(right)], false);

	public static function vibrateAll(duration:Int = 200, strength:Float = 1):Int {
		var done:Int = 0;
		for (pad in list())
			if (vibrate(pad.id, duration, strength))
				done++;
		return done;
	}

	public static function cancelVibration(id:Int):Void
		invoke("cancelVibration", "(I)V", [id]);

	public static function setLightColor(id:Int, color:Int):Bool
		return invoke("setLightColor", "(II)Z", [id, color | 0xFF000000], false);

	public static function setPlayerLight(id:Int, player:Int):Bool
		return invoke("setPlayerLight", "(II)Z", [id, player], false);

	public static function resetLights(id:Int):Void
		invoke("resetLights", "(I)V", [id]);

	public static function startListening():Bool {
		listening = invoke("startListening", "()Z", [], false);
		if (listening && !polling) {
			polling = true;
			Poller.add(function():Bool {
				if (!listening) {
					polling = false;
					return true;
				}
				poll();
				return false;
			});
		}
		return listening;
	}

	public static function stopListening():Void {
		listening = false;
		invoke("stopListening", "()V", []);
	}

	public static function poll():Void {
		final events:Array<GamepadEvent> = parse(invoke("pollEvents", "()Ljava/lang/String;", [], ""), []);
		for (event in events) {
			switch (event.type) {
				case "added":
					if (event.gamepad)
						onConnect.dispatch(event);
				case "removed":
					onDisconnect.dispatch(event);
				default:
					if (event.gamepad)
						onChange.dispatch(event);
			}
		}
	}

	private static function amplitude(strength:Float):Int {
		if (strength <= 0)
			return 0;
		return Std.int(Math.max(1, Math.min(255, Math.round(strength * 255))));
	}

	private static function parse<T>(content:Null<String>, fallback:T):T {
		if (content == null || content.length == 0)
			return fallback;
		try {
			final result:Null<T> = haxe.Json.parse(content);
			return result != null ? result : fallback;
		} catch (e:Dynamic) {
			return fallback;
		}
	}

	private static function get_count():Int
		return invoke("getCount", "()I", [], 0);

	private static function get_connected():Bool
		return invoke("isConnected", "()Z", [], false);

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
