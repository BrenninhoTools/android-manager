package androidmanager.media;

#if android
import androidmanager.jni.JNICache;
#end
import androidmanager.tools.PermissionUtils;
import androidmanager.tools.Poller;
import haxe.Json;
import lime.app.Event;

enum abstract RecognizerState(Int) from Int to Int {
	var IDLE = 0;
	var STARTING = 1;
	var LISTENING = 2;
	var SPEAKING = 3;
	var PROCESSING = 4;
}

enum abstract RecognizerError(Int) from Int to Int {
	var NONE = 0;
	var NETWORK_TIMEOUT = 1;
	var NETWORK = 2;
	var AUDIO = 3;
	var SERVER = 4;
	var CLIENT = 5;
	var SPEECH_TIMEOUT = 6;
	var NO_MATCH = 7;
	var BUSY = 8;
	var INSUFFICIENT_PERMISSIONS = 9;
	var TOO_MANY_REQUESTS = 10;
	var SERVER_DISCONNECTED = 11;
	var LANGUAGE_NOT_SUPPORTED = 12;
	var LANGUAGE_UNAVAILABLE = 13;
	var CANNOT_CHECK_SUPPORT = 14;
	var CANNOT_LISTEN_TO_DOWNLOAD_EVENTS = 15;
	var NOT_AVAILABLE = 100;
	var PERMISSION_DENIED = 101;
}

typedef RecognitionResult = {
	var text:String;
	var confidence:Float;
}

typedef RecognizerOptions = {
	@:optional var language:String;
	@:optional var partialResults:Bool;
	@:optional var maxResults:Int;
	@:optional var preferOffline:Bool;
	@:optional var silence:Int;
}

class SpeechRecognizer {
	private static inline final CLASS:String = "androidmanager/Recognizer";

	public static inline final PERMISSION:String = "android.permission.RECORD_AUDIO";

	public static var onResults(default, null):Event<Array<RecognitionResult>->Void> = new Event<Array<RecognitionResult>->Void>();
	public static var onPartial(default, null):Event<String->Void> = new Event<String->Void>();
	public static var onError(default, null):Event<RecognizerError->Void> = new Event<RecognizerError->Void>();
	public static var onStateChange(default, null):Event<RecognizerState->Void> = new Event<RecognizerState->Void>();

	public static var available(get, never):Bool;
	public static var onDeviceAvailable(get, never):Bool;
	public static var hasPermission(get, never):Bool;
	public static var state(get, never):RecognizerState;
	public static var listening(get, never):Bool;
	public static var volume(get, never):Float;
	public static var partial(get, never):String;

	private static var watching:Bool = false;
	private static var lastPartial:Int = 0;
	private static var lastResult:Int = 0;
	private static var lastError:Int = 0;
	private static var lastState:RecognizerState = IDLE;
	private static var synced:Bool = false;

	public static function requestPermission(?callback:Bool->Void):Void {
		PermissionUtils.requestPermission(PERMISSION, function(_) {
			if (callback != null)
				callback(hasPermission);
		});
	}

	public static function start(?options:RecognizerOptions):Void {
		if (!available) {
			onError.dispatch(NOT_AVAILABLE);
			return;
		}

		if (!hasPermission) {
			requestPermission(function(granted:Bool) {
				if (granted)
					begin(options);
				else
					onError.dispatch(PERMISSION_DENIED);
			});
			return;
		}

		begin(options);
	}

	public static function listen(callback:Null<String>->Void, ?options:RecognizerOptions):Void {
		var onResult:Array<RecognitionResult>->Void = null;
		var onFail:RecognizerError->Void = null;

		var finish = function(text:Null<String>) {
			onResults.remove(onResult);
			onError.remove(onFail);
			if (callback != null)
				callback(text);
		};

		onResult = function(results:Array<RecognitionResult>) finish(results.length > 0 ? results[0].text : null);
		onFail = function(_) finish(null);
		onResults.add(onResult);
		onError.add(onFail);
		start(options);
	}

	public static function stop():Void
		invoke("stop", "()V", []);

	public static function cancel():Void
		invoke("cancel", "()V", []);

	public static function destroy():Void
		invoke("destroy", "()V", []);

	public static function getLastResults():Array<RecognitionResult> {
		var raw:Null<String> = invoke("getResults", "()Ljava/lang/String;", [], "[]");
		try {
			var parsed:Dynamic = Json.parse(raw == null ? "[]" : raw);
			return parsed == null ? [] : cast parsed;
		} catch (e:Dynamic) {
			return [];
		}
	}

	private static function begin(?options:RecognizerOptions):Void {
		if (options == null)
			options = {};

		sync();

		var started:Bool = invoke("start", "(Ljava/lang/String;ZIZD)Z", [
			options.language == null ? "" : options.language,
			options.partialResults != false,
			options.maxResults != null ? options.maxResults : 5,
			options.preferOffline == true,
			options.silence != null ? options.silence * 1.0 : 0.0
		], false);

		if (!started) {
			onError.dispatch(CLIENT);
			return;
		}

		watch();
	}

	private static function sync():Void {
		lastPartial = invoke("getPartialCount", "()I", [], 0);
		lastResult = invoke("getResultCount", "()I", [], 0);
		lastError = invoke("getErrorCount", "()I", [], 0);
		synced = true;
	}

	private static function watch():Void {
		if (watching)
			return;

		watching = true;
		Poller.add(function():Bool {
			if (!synced)
				sync();

			var current:RecognizerState = state;
			if (current != lastState) {
				lastState = current;
				onStateChange.dispatch(current);
			}

			var partials:Int = invoke("getPartialCount", "()I", [], 0);
			if (partials != lastPartial) {
				lastPartial = partials;
				onPartial.dispatch(partial);
			}

			var results:Int = invoke("getResultCount", "()I", [], 0);
			if (results != lastResult) {
				lastResult = results;
				onResults.dispatch(getLastResults());
			}

			var errors:Int = invoke("getErrorCount", "()I", [], 0);
			if (errors != lastError) {
				lastError = errors;
				onError.dispatch(invoke("getLastError", "()I", [], CLIENT));
			}

			if (current == IDLE) {
				watching = false;
				return true;
			}
			return false;
		});
	}

	private static function get_available():Bool
		return invoke("isAvailable", "()Z", [], false);

	private static function get_onDeviceAvailable():Bool
		return invoke("isOnDeviceAvailable", "()Z", [], false);

	private static function get_hasPermission():Bool
		return invoke("hasPermission", "()Z", [], false);

	private static function get_state():RecognizerState
		return invoke("getState", "()I", [], IDLE);

	private static function get_listening():Bool
		return state != IDLE;

	private static function get_volume():Float
		return invoke("getRms", "()F", [], 0.0);

	private static function get_partial():String {
		var value:Null<String> = invoke("getPartial", "()Ljava/lang/String;", [], "");
		return value == null ? "" : value;
	}

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
