package androidmanager.media;

#if android
import androidmanager.jni.JNICache;
#end
import androidmanager.tools.PermissionUtils;
import lime.app.Event;

enum abstract RecordingFormat(String) from String to String {
	var AAC = "aac";
	var OPUS = "opus";
	var AMR = "amr";
}

enum abstract RecordingSource(String) from String to String {
	var MIC = "mic";
	var VOICE = "voice";
	var COMMUNICATION = "communication";
	var CAMCORDER = "camcorder";
	var UNPROCESSED = "unprocessed";
	var PERFORMANCE = "performance";
}

typedef RecordingOptions = {
	@:optional var format:RecordingFormat;
	@:optional var source:RecordingSource;
	@:optional var sampleRate:Int;
	@:optional var bitRate:Int;
	@:optional var channels:Int;
	@:optional var maxDuration:Float;
}

/**
 * Records the microphone to an audio file.
 * Needs `ANDROID_MANAGER_MICROPHONE` so the manifest asks for `RECORD_AUDIO`.
 */
class AudioRecorder {
	private static inline final CLASS:String = "androidmanager/AudioRecorder";

	public static inline final PERMISSION:String = "android.permission.RECORD_AUDIO";

	/**
	 * Dispatched with the file path when a recording stops because it reached `maxDuration`.
	 */
	public static var onLimit(default, null):Event<String->Void> = new Event<String->Void>();

	/**
	 * Dispatched when the recorder fails while recording.
	 */
	public static var onError(default, null):Event<String->Void> = new Event<String->Void>();

	public static var available(get, never):Bool;
	public static var hasPermission(get, never):Bool;
	public static var recording(get, never):Bool;
	public static var paused(get, never):Bool;

	/**
	 * The loudest level since the last read, from `0` to `1`.
	 */
	public static var level(get, never):Float;

	/**
	 * How long the current recording is, in milliseconds.
	 */
	public static var duration(get, never):Float;

	public static var lastError(default, null):String = "";

	private static var initialized:Bool = false;

	public static function requestPermission(?callback:Bool->Void):Void {
		PermissionUtils.requestPermission(PERMISSION, function(_) {
			if (callback != null)
				callback(hasPermission);
		});
	}

	/**
	 * Starts recording to a file.
	 * Asks for the microphone permission first when needed.
	 *
	 * @param path Where to save the recording, for example `.m4a` for AAC or `.ogg` for Opus.
	 * @param callback Called with whether the recording started.
	 */
	public static function start(path:String, ?options:RecordingOptions, ?callback:Bool->Void):Void {
		if (!hasPermission) {
			requestPermission(function(granted:Bool) {
				if (granted)
					begin(path, options, callback);
				else
					finishStart(false, "Permission denied", callback);
			});
			return;
		}
		begin(path, options, callback);
	}

	private static function begin(path:String, options:Null<RecordingOptions>, callback:Null<Bool->Void>):Void {
		init();
		var format:String = options != null && options.format != null ? options.format : AAC;
		var source:String = options != null && options.source != null ? options.source : MIC;
		var sampleRate:Int = options != null && options.sampleRate != null ? options.sampleRate : 44100;
		var bitRate:Int = options != null && options.bitRate != null ? options.bitRate : 128000;
		var channels:Int = options != null && options.channels != null ? options.channels : 1;
		var maxDuration:Int = options != null && options.maxDuration != null ? Std.int(options.maxDuration) : 0;
		var error:String = invoke("start", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;IIII)Ljava/lang/String;",
			[path, format, source, sampleRate, bitRate, channels, maxDuration], "AudioRecorder is only available on Android");
		finishStart(error == null || error.length == 0, error, callback);
	}

	private static function finishStart(started:Bool, error:Null<String>, callback:Null<Bool->Void>):Void {
		lastError = started ? "" : (error != null ? error : "");
		if (callback != null)
			callback(started);
	}

	/**
	 * Stops recording.
	 *
	 * @return The path of the saved file, or `null` when nothing was saved.
	 */
	public static function stop():Null<String> {
		var path:Null<String> = invoke("stop", "()Ljava/lang/String;", [], "");
		return path == null || path.length == 0 ? null : path;
	}

	/**
	 * Stops recording and deletes the file.
	 */
	public static function cancel():Void
		invoke("cancel", "()V", []);

	/**
	 * Pauses recording on Android 7+.
	 */
	public static function pause():Bool
		return invoke("pause", "()Z", [], false);

	public static function resume():Bool
		return invoke("resume", "()Z", [], false);

	private static function get_available():Bool
		return invoke("isAvailable", "()Z", [], false);

	private static function get_hasPermission():Bool
		return invoke("hasPermission", "()Z", [], false);

	private static function get_recording():Bool
		return invoke("isRecording", "()Z", [], false);

	private static function get_paused():Bool
		return invoke("isPaused", "()Z", [], false);

	private static function get_level():Float
		return invoke("getLevel", "()D", [], 0.0);

	private static function get_duration():Float
		return invoke("getDuration", "()D", [], 0.0);

	@:noCompletion
	public static function __limit(path:String):Void
		onLimit.dispatch(path);

	@:noCompletion
	public static function __error(message:String):Void {
		lastError = message;
		onError.dispatch(message);
	}

	private static function init():Void {
		#if android
		if (initialized)
			return;
		initialized = true;
		JNICache.call(CLASS, "setListener", "(Lorg/haxe/lime/HaxeObject;)V", [new RecorderHandler()]);
		#end
	}

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}

#if android
@:noCompletion
private class RecorderHandler #if (lime >= "8.0.0") implements lime.system.JNI.JNISafety #end {
	public function new() {}

	@:keep
	#if (lime >= "8.0.0") @:runOnMainThread #end
	public function onLimit(path:String):Void {
		AudioRecorder.__limit(path);
	}

	@:keep
	#if (lime >= "8.0.0") @:runOnMainThread #end
	public function onError(message:String):Void {
		AudioRecorder.__error(message);
	}
}
#end
