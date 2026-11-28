package androidmanager.os;

#if android
import androidmanager.jni.JNICache;
#end
import androidmanager.tools.Jobs;
import haxe.Json;

typedef ShellResult = {
	var command:String;
	var root:Bool;
	var exitCode:Int;
	var success:Bool;
	var timedOut:Bool;
	var output:String;
	var error:String;
	var duration:Int;
}

enum abstract RootState(Int) from Int to Int {
	var UNKNOWN = -1;
	var DENIED = 0;
	var GRANTED = 1;
}

class Shell {
	private static inline final CLASS:String = "androidmanager/Shell";

	public static var suAvailable(get, never):Bool;
	public static var rootState(get, never):RootState;

	public static function exec(command:String, ?input:String, timeout:Int = 10000):ShellResult
		return parseResult(invoke("exec", "(Ljava/lang/String;Ljava/lang/String;ZI)Ljava/lang/String;", [command, input == null ? "" : input, false, timeout], null), command, false);

	public static function execAsync(command:String, callback:ShellResult->Void, ?input:String, timeout:Int = 30000):Int
		return start(command, input, false, timeout, callback);

	public static function execRoot(command:String, callback:ShellResult->Void, ?input:String, timeout:Int = 30000):Int
		return start(command, input, true, timeout, callback);

	public static function requestRoot(callback:Bool->Void, timeout:Int = 20000):Void {
		if (!suAvailable) {
			if (callback != null)
				callback(false);
			return;
		}

		start("id", null, true, timeout, function(result:ShellResult) {
			if (callback != null)
				callback(result.success && result.output.indexOf("uid=0") != -1);
		});
	}

	public static function cancel(id:Int):Bool
		return Jobs.cancel(id);

	public static function which(binary:String):Null<String> {
		var path:Null<String> = invoke("which", "(Ljava/lang/String;)Ljava/lang/String;", [binary], "");
		return path == null || path.length == 0 ? null : path;
	}

	public static function getProp(key:String):String {
		var value:Null<String> = invoke("getProp", "(Ljava/lang/String;)Ljava/lang/String;", [key], "");
		return value == null ? "" : value;
	}

	public static function getProps():Map<String, String> {
		var map:Map<String, String> = new Map();
		var parsed:Dynamic = parse(invoke("getProps", "()Ljava/lang/String;", [], "{}"));
		if (parsed != null)
			for (field in Reflect.fields(parsed))
				map.set(field, Std.string(Reflect.field(parsed, field)));
		return map;
	}

	public static function getEnv():Map<String, String> {
		var map:Map<String, String> = new Map();
		var parsed:Dynamic = parse(invoke("getEnv", "()Ljava/lang/String;", [], "{}"));
		if (parsed != null)
			for (field in Reflect.fields(parsed))
				map.set(field, Std.string(Reflect.field(parsed, field)));
		return map;
	}

	private static function start(command:String, input:Null<String>, root:Bool, timeout:Int, callback:ShellResult->Void):Int {
		var id:Int = invoke("execAsync", "(Ljava/lang/String;Ljava/lang/String;ZI)I", [command, input == null ? "" : input, root, timeout], -1);
		if (id <= 0) {
			if (callback != null)
				callback(failed(command, root, "Shell is not available"));
			return -1;
		}

		Jobs.await(id, function(data:Dynamic) {
			if (callback != null)
				callback(normalize(data, command, root));
		});
		return id;
	}

	private static function parseResult(raw:Null<String>, command:String, root:Bool):ShellResult
		return normalize(parse(raw), command, root);

	private static function normalize(data:Dynamic, command:String, root:Bool):ShellResult {
		if (data == null || !Reflect.hasField(data, "exitCode"))
			return failed(command, root, data != null && Reflect.hasField(data, "error") ? Std.string(data.error) : "Shell is not available");

		return {
			command: command,
			root: root,
			exitCode: Std.int(data.exitCode),
			success: data.success == true,
			timedOut: data.timedOut == true,
			output: data.output == null ? "" : Std.string(data.output),
			error: data.error == null ? "" : Std.string(data.error),
			duration: data.duration == null ? 0 : Std.int(data.duration)
		};
	}

	private static function failed(command:String, root:Bool, message:String):ShellResult {
		return {
			command: command,
			root: root,
			exitCode: -1,
			success: false,
			timedOut: false,
			output: "",
			error: message,
			duration: 0
		};
	}

	private static function parse(raw:Null<String>):Dynamic {
		if (raw == null)
			return null;

		try {
			return Json.parse(raw);
		} catch (e:Dynamic) {
			return null;
		}
	}

	private static function get_suAvailable():Bool
		return invoke("hasSuBinary", "()Z", [], false);

	private static function get_rootState():RootState
		return invoke("isRootGranted", "()I", [], UNKNOWN);

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
