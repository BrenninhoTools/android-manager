package androidmanager.media;

#if android
import androidmanager.jni.JNICache;
#end
import haxe.Json;
import androidmanager.media.AudioManager.AudioDevice;
import lime.app.Event;

typedef LatencyInfo = {
	var route:String;
	var routeType:Int;
	var routeName:String;
	var bluetooth:Bool;
	var usb:Bool;
	var wired:Bool;
	var speaker:Bool;
	var sampleRate:Int;
	var framesPerBuffer:Int;
	var bufferMs:Float;
	var outputLatency:Int;
	var estimatedMs:Float;
	var reported:Bool;
	var lowLatency:Bool;
	var proAudio:Bool;
}

class AudioLatency {
	static inline var CLASS:String = "androidmanager/Audio";

	public static var onRouteChange(default, null):Event<LatencyInfo->Void> = new Event<LatencyInfo->Void>();
	public static var last(default, null):Null<LatencyInfo> = null;
	public static var watching(default, null):Bool = false;

	public static var info(get, never):Null<LatencyInfo>;
	public static var estimatedMs(get, never):Float;
	public static var route(get, never):String;
	public static var bluetooth(get, never):Bool;

	public static function refresh():Null<LatencyInfo> {
		final current:Null<LatencyInfo> = info;
		final previous:Null<LatencyInfo> = last;
		last = current;
		if (current != null && (previous == null || previous.routeType != current.routeType || previous.routeName != current.routeName))
			onRouteChange.dispatch(current);
		return current;
	}

	public static function startWatching():Void {
		if (watching)
			return;
		watching = true;
		AudioManager.onDeviceConnected.add(onDeviceChange);
		AudioManager.onDeviceDisconnected.add(onDeviceChange);
		AudioManager.onHeadphonesChange.add(onHeadphonesChange);
		if (!AudioManager.listening)
			AudioManager.startListening();
		last = info;
	}

	public static function stopWatching():Void {
		if (!watching)
			return;
		watching = false;
		AudioManager.onDeviceConnected.remove(onDeviceChange);
		AudioManager.onDeviceDisconnected.remove(onDeviceChange);
		AudioManager.onHeadphonesChange.remove(onHeadphonesChange);
	}

	public static function describe(?value:LatencyInfo):String {
		final data:Null<LatencyInfo> = value != null ? value : info;
		if (data == null)
			return 'unknown';
		final name:String = data.routeName != null && data.routeName.length > 0 ? ' (${data.routeName})' : '';
		final source:String = data.reported ? '' : ' estimated';
		return '${data.route}$name ~${Math.round(data.estimatedMs)} ms$source';
	}

	static function onDeviceChange(_:AudioDevice):Void
		refresh();

	static function onHeadphonesChange(_:Bool):Void
		refresh();

	static function get_info():Null<LatencyInfo> {
		#if android
		try {
			final raw:Null<String> = JNICache.call(CLASS, "getLatencyInfo", "()Ljava/lang/String;", [], "null");
			return raw == null ? null : Json.parse(raw);
		} catch (e:Dynamic) {
			return null;
		}
		#else
		return null;
		#end
	}

	static function get_estimatedMs():Float {
		final data:Null<LatencyInfo> = info;
		return data != null ? data.estimatedMs : 0;
	}

	static function get_route():String {
		final data:Null<LatencyInfo> = info;
		return data != null ? data.route : 'unknown';
	}

	static function get_bluetooth():Bool {
		final data:Null<LatencyInfo> = info;
		return data != null && data.bluetooth;
	}
}
