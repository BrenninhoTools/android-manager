package androidmanager.os;

#if android
import androidmanager.jni.JNICache;
#end
import androidmanager.callback.Callback;
import androidmanager.tools.Poller;
import haxe.Json;
import lime.app.Event;

typedef CoreInfo = {
	var core:Int;
	var online:Bool;
	var current:Int;
	var min:Int;
	var max:Int;
	var governor:String;
}

typedef CpuInfo = {
	var cores:Int;
	var online:Int;
	var hardware:String;
	var board:String;
	var socManufacturer:String;
	var socModel:String;
	var abi:String;
	var is64Bit:Bool;
	var clusters:Dynamic;
	var list:Array<CoreInfo>;
}

typedef ThermalZone = {
	var zone:String;
	var type:String;
	var temperature:Float;
}

typedef AppMemory = {
	var totalPss:Float;
	var javaPss:Float;
	var nativePss:Float;
	var otherPss:Float;
	var javaHeapUsed:Float;
	var javaHeapMax:Float;
	var nativeHeapUsed:Float;
	var nativeHeapSize:Float;
	var memoryClass:Int;
	var largeMemoryClass:Int;
}

typedef SystemMemory = {
	var total:Float;
	var available:Float;
	var threshold:Float;
	var lowMemory:Bool;
	@:optional var free:Float;
	@:optional var cached:Float;
	@:optional var buffers:Float;
	@:optional var swapTotal:Float;
	@:optional var swapFree:Float;
}

typedef ProcessInfo = {
	var pid:Int;
	var uid:Int;
	var cpuTime:Float;
	var startTime:Float;
	var is64Bit:Bool;
	var threads:Int;
	@:optional var nativeThreads:Int;
	@:optional var rss:Float;
	var openFiles:Int;
}

typedef KernelInfo = {
	var release:String;
	var version:String;
	var arch:String;
	var uptime:Float;
	var awakeTime:Float;
	var selinux:String;
	var loadAverage:Array<Float>;
}

typedef MonitorSample = {
	var time:Float;
	var cpuUsage:Float;
	var frequencies:Array<Int>;
	var cpuTemperature:Float;
	var gpuTemperature:Float;
	var javaHeapUsed:Float;
	var nativeHeapUsed:Float;
	@:optional var systemAvailable:Float;
	@:optional var lowMemory:Bool;
	@:optional var rss:Float;
	var thermalStatus:Int;
}

typedef GpuInfo = {
	var vendor:String;
	var renderer:String;
	var version:String;
	var shadingLanguage:String;
}

class SystemMonitor {
	private static inline final CLASS:String = "androidmanager/SystemMonitor";

	public static var onUpdate(default, null):Event<MonitorSample->Void> = new Event<MonitorSample->Void>();

	public static var coreCount(get, never):Int;
	public static var onlineCoreCount(get, never):Int;
	public static var cpuUsage(get, never):Float;
	public static var cpuTemperature(get, never):Float;
	public static var gpuTemperature(get, never):Float;
	public static var skinTemperature(get, never):Float;
	public static var running(get, never):Bool;
	public static var latest(default, null):Null<MonitorSample> = null;

	private static var lastSample:Int = 0;
	private static var watching:Bool = false;
	private static var pausedInterval:Int = -1;
	private static var interval:Int = 1000;
	private static var lifecycleBound:Bool = false;

	public static function getCpuInfo():Null<CpuInfo>
		return json(invoke("getCpuInfo", "()Ljava/lang/String;", [], "{}"));

	public static function getCoreFrequencies():Array<Int> {
		var parsed:Dynamic = json(invoke("getCoreFrequencies", "()Ljava/lang/String;", [], "[]"));
		return parsed == null ? [] : cast parsed;
	}

	public static function getThermalZones():Array<ThermalZone> {
		var parsed:Dynamic = json(invoke("getThermalZones", "()Ljava/lang/String;", [], "[]"));
		return parsed == null ? [] : cast parsed;
	}

	public static function getAppMemory():Null<AppMemory>
		return json(invoke("getAppMemory", "()Ljava/lang/String;", [], "{}"));

	public static function getSystemMemory():Null<SystemMemory>
		return json(invoke("getSystemMemory", "()Ljava/lang/String;", [], "{}"));

	public static function getProcessInfo():Null<ProcessInfo>
		return json(invoke("getProcessInfo", "()Ljava/lang/String;", [], "{}"));

	public static function getKernelInfo():Null<KernelInfo>
		return json(invoke("getKernelInfo", "()Ljava/lang/String;", [], "{}"));

	public static function getSnapshot():Null<MonitorSample>
		return json(invoke("getSnapshot", "()Ljava/lang/String;", [], "{}"));

	public static function getGpuInfo():GpuInfo {
		var info:GpuInfo = {
			vendor: "",
			renderer: "",
			version: "",
			shadingLanguage: ""
		};

		#if (lime_opengl || lime_opengles)
		try {
			info.vendor = safe(lime.graphics.opengl.GL.getString(lime.graphics.opengl.GL.VENDOR));
			info.renderer = safe(lime.graphics.opengl.GL.getString(lime.graphics.opengl.GL.RENDERER));
			info.version = safe(lime.graphics.opengl.GL.getString(lime.graphics.opengl.GL.VERSION));
			info.shadingLanguage = safe(lime.graphics.opengl.GL.getString(lime.graphics.opengl.GL.SHADING_LANGUAGE_VERSION));
		} catch (e:Dynamic) {}
		#end

		return info;
	}

	public static function start(intervalMs:Int = 1000):Void {
		interval = intervalMs;
		pausedInterval = -1;
		invoke("start", "(I)V", [intervalMs]);
		bindLifecycle();
		watch();
	}

	public static function stop():Void {
		pausedInterval = -1;
		invoke("stop", "()V", []);
	}

	private static function bindLifecycle():Void {
		if (lifecycleBound)
			return;

		lifecycleBound = true;
		Callback.onPause.add(function() {
			if (running) {
				pausedInterval = interval;
				invoke("stop", "()V", []);
			}
		});
		Callback.onResume.add(function() {
			if (pausedInterval > 0) {
				var value:Int = pausedInterval;
				pausedInterval = -1;
				invoke("start", "(I)V", [value]);
				watch();
			}
		});
	}

	private static function watch():Void {
		if (watching)
			return;

		watching = true;
		Poller.add(function():Bool {
			var count:Int = invoke("getSampleCount", "()I", [], 0);
			if (count != lastSample) {
				lastSample = count;
				var sample:Null<MonitorSample> = json(invoke("getLatest", "()Ljava/lang/String;", [], "{}"));
				if (sample != null && Reflect.hasField(sample, "time")) {
					latest = sample;
					onUpdate.dispatch(sample);
				}
			}

			if (!running) {
				watching = false;
				return true;
			}
			return false;
		});
	}

	private static function safe(value:Null<String>):String
		return value == null ? "" : value;

	private static function json(content:Null<String>):Dynamic {
		if (content == null)
			return null;

		try {
			return Json.parse(content);
		} catch (e:Dynamic) {
			return null;
		}
	}

	private static function get_coreCount():Int
		return invoke("getCoreCount", "()I", [], 1);

	private static function get_onlineCoreCount():Int
		return invoke("getOnlineCoreCount", "()I", [], 1);

	private static function get_cpuUsage():Float
		return invoke("getAppCpuUsage", "()D", [], 0.0);

	private static function get_cpuTemperature():Float
		return invoke("getCpuTemperature", "()D", [], -1.0);

	private static function get_gpuTemperature():Float
		return invoke("getGpuTemperature", "()D", [], -1.0);

	private static function get_skinTemperature():Float
		return invoke("getSkinTemperature", "()D", [], -1.0);

	private static function get_running():Bool
		return invoke("isRunning", "()Z", [], false);

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
