package androidmanager.view;

#if android
import androidmanager.jni.JNICache;
#end
import androidmanager.tools.Poller;
import lime.app.Event;

class ScreenRecording {
	private static inline final CLASS:String = "androidmanager/ScreenRecording";

	public static var onChange(default, null):Event<Bool->Void> = new Event<Bool->Void>();
	public static var supported(get, never):Bool;
	public static var recording(get, never):Bool;
	public static var watching(default, null):Bool = false;

	private static var polling:Bool = false;

	public static function start():Bool {
		watching = invoke("start", "()Z", [], false);
		if (watching && !polling) {
			polling = true;
			var last:Bool = recording;
			if (last)
				onChange.dispatch(true);
			Poller.add(function():Bool {
				if (!watching) {
					polling = false;
					return true;
				}
				if (invoke("pollChanges", "()I", [], 0) > 0) {
					var current:Bool = recording;
					if (current != last) {
						last = current;
						onChange.dispatch(current);
					}
				}
				return false;
			});
		}
		return watching;
	}

	public static function stop():Void {
		watching = false;
		invoke("stop", "()V", []);
	}

	private static function get_supported():Bool
		return invoke("isSupported", "()Z", [], false);

	private static function get_recording():Bool
		return invoke("isRecording", "()Z", [], false);

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
