package androidmanager.location;

#if android
import androidmanager.jni.JNICache;
#end
import androidmanager.callback.Callback;
import androidmanager.tools.Jobs;
import androidmanager.tools.PermissionUtils;
import androidmanager.tools.Poller;
import haxe.Json;
import haxe.Timer;
import lime.app.Event;

typedef LocationData = {
	var latitude:Float;
	var longitude:Float;
	var altitude:Null<Float>;
	var accuracy:Null<Float>;
	var speed:Null<Float>;
	var bearing:Null<Float>;
	var provider:String;
	var time:Float;
	var age:Float;
	@:optional var verticalAccuracy:Null<Float>;
	@:optional var speedAccuracy:Null<Float>;
	var mock:Bool;
}

typedef LocationProvider = {
	var name:String;
	var enabled:Bool;
}

typedef LocationOptions = {
	@:optional var interval:Int;
	@:optional var minDistance:Float;
	@:optional var highAccuracy:Bool;
}

typedef GeoAddress = {
	var address:String;
	var latitude:Null<Float>;
	var longitude:Null<Float>;
	var country:String;
	var countryCode:String;
	var state:String;
	var city:String;
	var district:String;
	var street:String;
	var number:String;
	var postalCode:String;
	var feature:String;
}

class Location {
	private static inline final CLASS:String = "androidmanager/GeoLocation";

	public static inline final COARSE:String = "android.permission.ACCESS_COARSE_LOCATION";
	public static inline final FINE:String = "android.permission.ACCESS_FINE_LOCATION";

	public static var onUpdate(default, null):Event<LocationData->Void> = new Event<LocationData->Void>();

	public static var hasPermission(get, never):Bool;
	public static var hasPrecisePermission(get, never):Bool;
	public static var enabled(get, never):Bool;
	public static var running(get, never):Bool;
	public static var geocoderAvailable(get, never):Bool;
	public static var latest(default, null):Null<LocationData> = null;

	private static var lastUpdate:Int = 0;
	private static var watching:Bool = false;
	private static var resumeOptions:Null<LocationOptions> = null;
	private static var currentOptions:Null<LocationOptions> = null;
	private static var lifecycleBound:Bool = false;

	public static function requestPermission(precise:Bool = true, ?callback:Bool->Void):Void {
		var permissions:Array<String> = precise ? [COARSE, FINE] : [COARSE];
		PermissionUtils.requestPermissions(permissions, function(_) {
			if (callback != null)
				callback(hasPermission);
		});
	}

	public static function getProviders():Array<LocationProvider> {
		var parsed:Dynamic = parse(invoke("getProviders", "()Ljava/lang/String;", [], "[]"));
		return parsed == null ? [] : cast parsed;
	}

	public static function getLastKnown():Null<LocationData>
		return parse(invoke("getLastKnown", "()Ljava/lang/String;", [], "null"));

	public static function start(?options:LocationOptions):Bool {
		if (options == null)
			options = {};

		var interval:Int = options.interval != null ? options.interval : 1000;
		var distance:Float = options.minDistance != null ? options.minDistance : 0;
		var high:Bool = options.highAccuracy != false;

		var started:Bool = invoke("start", "(DFZ)Z", [interval * 1.0, distance, high], false);
		if (started) {
			currentOptions = {interval: interval, minDistance: distance, highAccuracy: high};
			resumeOptions = null;
			bindLifecycle();
			watch();
		}
		return started;
	}

	public static function stop():Void {
		currentOptions = null;
		resumeOptions = null;
		invoke("stop", "()V", []);
	}

	public static function getCurrent(callback:Null<LocationData>->Void, timeout:Int = 15000, maxAge:Int = 30000):Void {
		var cached:Null<LocationData> = getLastKnown();
		if (cached != null && cached.age <= maxAge) {
			if (callback != null)
				callback(cached);
			return;
		}

		var wasRunning:Bool = running;
		if (!wasRunning && !start({interval: 500, highAccuracy: true})) {
			if (callback != null)
				callback(cached);
			return;
		}

		var done:Bool = false;
		var timer:Null<Timer> = null;
		var handler:LocationData->Void = null;

		var finish = function(value:Null<LocationData>) {
			if (done)
				return;

			done = true;
			onUpdate.remove(handler);
			if (timer != null)
				timer.stop();
			if (!wasRunning)
				stop();
			if (callback != null)
				callback(value);
		};

		handler = function(data:LocationData) finish(data);
		onUpdate.add(handler);
		timer = Timer.delay(function() finish(getLastKnown()), timeout);
	}

	public static function distanceBetween(lat1:Float, lon1:Float, lat2:Float, lon2:Float):Float
		return invoke("distanceBetween", "(DDDD)D", [lat1, lon1, lat2, lon2], haversine(lat1, lon1, lat2, lon2));

	public static function bearingBetween(lat1:Float, lon1:Float, lat2:Float, lon2:Float):Float
		return invoke("bearingBetween", "(DDDD)D", [lat1, lon1, lat2, lon2], 0.0);

	public static function reverseGeocode(latitude:Float, longitude:Float, callback:Array<GeoAddress>->Void, maxResults:Int = 1, ?language:String):Void {
		var id:Int = invoke("reverseGeocode", "(DDILjava/lang/String;)I", [latitude, longitude, maxResults, language == null ? "" : language], -1);
		awaitAddresses(id, callback);
	}

	public static function geocode(query:String, callback:Array<GeoAddress>->Void, maxResults:Int = 1, ?language:String):Void {
		var id:Int = invoke("geocode", "(Ljava/lang/String;ILjava/lang/String;)I", [query, maxResults, language == null ? "" : language], -1);
		awaitAddresses(id, callback);
	}

	public static function openSettings(?callback:Bool->Void):Void {
		#if android
		var requestCode:Int = Callback.nextRequestCode();
		Callback.waitForActivityResult(requestCode, function(_) {
			if (callback != null)
				callback(enabled);
		});

		if (!invoke("openSettings", "(I)Z", [requestCode], false)) {
			Callback.cancelWait(requestCode);
			if (callback != null)
				callback(enabled);
		}
		#else
		if (callback != null)
			callback(false);
		#end
	}

	private static function awaitAddresses(id:Int, callback:Array<GeoAddress>->Void):Void {
		Jobs.await(id, function(data:Dynamic) {
			if (callback != null)
				callback(Std.isOfType(data, Array) ? cast data : []);
		});
	}

	private static function bindLifecycle():Void {
		if (lifecycleBound)
			return;

		lifecycleBound = true;
		Callback.onPause.add(function() {
			if (currentOptions != null && running) {
				resumeOptions = currentOptions;
				invoke("stop", "()V", []);
			}
		});
		Callback.onResume.add(function() {
			if (resumeOptions != null) {
				var options:LocationOptions = resumeOptions;
				resumeOptions = null;
				start(options);
			}
		});
	}

	private static function watch():Void {
		if (watching)
			return;

		watching = true;
		Poller.add(function():Bool {
			var count:Int = invoke("getUpdateCount", "()I", [], 0);
			if (count != lastUpdate) {
				lastUpdate = count;
				var data:Null<LocationData> = parse(invoke("getLatest", "()Ljava/lang/String;", [], "null"));
				if (data != null) {
					latest = data;
					onUpdate.dispatch(data);
				}
			}

			if (!running) {
				watching = false;
				return true;
			}
			return false;
		});
	}

	private static function haversine(lat1:Float, lon1:Float, lat2:Float, lon2:Float):Float {
		var rad:Float = Math.PI / 180;
		var dLat:Float = (lat2 - lat1) * rad;
		var dLon:Float = (lon2 - lon1) * rad;
		var a:Float = Math.sin(dLat / 2) * Math.sin(dLat / 2) + Math.cos(lat1 * rad) * Math.cos(lat2 * rad) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
		return 6371000 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
	}

	private static function parse(content:Null<String>):Dynamic {
		if (content == null || content == "null")
			return null;

		try {
			return Json.parse(content);
		} catch (e:Dynamic) {
			return null;
		}
	}

	private static function get_hasPermission():Bool
		return invoke("hasPermission", "()Z", [], false);

	private static function get_hasPrecisePermission():Bool
		return invoke("hasPrecisePermission", "()Z", [], false);

	private static function get_enabled():Bool
		return invoke("isEnabled", "()Z", [], false);

	private static function get_running():Bool
		return invoke("isRunning", "()Z", [], false);

	private static function get_geocoderAvailable():Bool
		return invoke("isGeocoderAvailable", "()Z", [], false);

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
