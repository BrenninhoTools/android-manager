package androidmanager.hardware;

#if android
import androidmanager.jni.JNICache;
#end
import androidmanager.tools.Poller;
import haxe.Json;
import lime.app.Event;

enum abstract SensorType(Int) from Int to Int {
	var ACCELEROMETER = 1;
	var MAGNETIC_FIELD = 2;
	var GYROSCOPE = 4;
	var LIGHT = 5;
	var PRESSURE = 6;
	var PROXIMITY = 8;
	var GRAVITY = 9;
	var LINEAR_ACCELERATION = 10;
	var ROTATION_VECTOR = 11;
	var RELATIVE_HUMIDITY = 12;
	var AMBIENT_TEMPERATURE = 13;
	var GAME_ROTATION_VECTOR = 15;
	var STEP_DETECTOR = 18;
	var STEP_COUNTER = 19;
}

enum abstract SensorDelay(Int) from Int to Int {
	var FASTEST = 0;
	var GAME = 1;
	var UI = 2;
	var NORMAL = 3;
}

typedef SensorVector = {
	var x:Float;
	var y:Float;
	var z:Float;
}

typedef SensorOrientation = {
	var azimuth:Float;
	var pitch:Float;
	var roll:Float;
}

typedef SensorInfo = {
	var type:Int;
	var name:String;
	var vendor:String;
	var version:Int;
	var maximumRange:Float;
	var resolution:Float;
	var power:Float;
	var minDelay:Int;
	var stringType:String;
	var wakeUp:Bool;
}

class Sensors {
	private static inline final CLASS:String = "androidmanager/Sensors";

	public static var onShake(default, null):Event<Float->Void> = new Event<Float->Void>();

	private static var shakeListening:Bool = false;

	public static function isAvailable(type:SensorType):Bool
		return invoke("isAvailable", "(I)Z", [type], false);

	public static function isActive(type:SensorType):Bool
		return invoke("isActive", "(I)Z", [type], false);

	public static function start(type:SensorType, delay:SensorDelay = GAME):Bool
		return invoke("start", "(II)Z", [type, delay], false);

	public static function startWithRate(type:SensorType, updatesPerSecond:Float):Bool
		return invoke("start", "(II)Z", [type, updatesPerSecond > 0 ? Std.int(1000000 / updatesPerSecond) : 1], false);

	public static function stop(type:SensorType):Void
		invoke("stop", "(I)V", [type]);

	public static function stopAll():Void {
		shakeListening = false;
		invoke("stopAll", "()V", []);
	}

	public static function getValues(type:SensorType):Array<Float> {
		var raw:Null<String> = invoke("getValues", "(I)Ljava/lang/String;", [type], "");
		if (raw == null || raw.length == 0)
			return [];

		return [for (value in raw.split(",")) Std.parseFloat(value)];
	}

	public static function getValue(type:SensorType, index:Int = 0):Float
		return invoke("getValue", "(II)F", [type, index], 0.0);

	public static function getVector(type:SensorType):SensorVector {
		var values:Array<Float> = getValues(type);
		return {
			x: values.length > 0 ? values[0] : 0,
			y: values.length > 1 ? values[1] : 0,
			z: values.length > 2 ? values[2] : 0
		};
	}

	public static function getTimestamp(type:SensorType):Float
		return invoke("getTimestamp", "(I)D", [type], -1.0);

	public static function getOrientation():Null<SensorOrientation> {
		var raw:Null<String> = invoke("getOrientation", "()Ljava/lang/String;", [], "");
		if (raw == null || raw.length == 0)
			return null;

		var parts:Array<String> = raw.split(",");
		return {
			azimuth: Std.parseFloat(parts[0]),
			pitch: Std.parseFloat(parts[1]),
			roll: Std.parseFloat(parts[2])
		};
	}

	public static function enableShakeDetection(threshold:Float = 2.7):Void {
		invoke("setShakeDetection", "(ZF)V", [true, threshold]);

		if (shakeListening)
			return;

		shakeListening = true;
		Poller.add(function():Bool {
			if (!shakeListening)
				return true;

			var count:Int = invoke("consumeShakes", "()I", [], 0);
			if (count > 0) {
				var force:Float = invoke("getLastShakeForce", "()F", [], 0.0);
				for (_ in 0...count)
					onShake.dispatch(force);
			}
			return false;
		});
	}

	public static function disableShakeDetection():Void {
		shakeListening = false;
		invoke("setShakeDetection", "(ZF)V", [false, 0.0]);
	}

	public static function getInfo(type:SensorType):Null<SensorInfo> {
		var raw:Null<String> = invoke("getSensorInfo", "(I)Ljava/lang/String;", [type], "");
		return parse(raw);
	}

	public static function listSensors():Array<SensorInfo> {
		var result:Null<Array<SensorInfo>> = parse(invoke("listSensors", "()Ljava/lang/String;", [], "[]"));
		return result == null ? [] : result;
	}

	private static function parse(raw:Null<String>):Dynamic {
		if (raw == null || raw.length == 0)
			return null;

		try {
			return Json.parse(raw);
		} catch (e:Dynamic) {
			return null;
		}
	}

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
