package androidmanager.os;

#if android
import androidmanager.jni.JNICache;
#end
import haxe.CallStack;
import haxe.Json;

typedef CrashReport = {
	var type:String;
	var thread:String;
	var message:String;
	var stack:String;
	var time:Float;
	var date:String;
	var file:String;
	var state:String;
	var sdk:Int;
	var release:String;
	var device:String;
	var abi:String;
	var javaMemoryUsed:Float;
	var javaMemoryMax:Float;
	var appVersion:String;
	var appVersionCode:Float;
	var breadcrumbs:Array<String>;
	var keys:Dynamic;
}

enum abstract ExitReasonType(Int) from Int to Int {
	var UNKNOWN = 0;
	var EXIT_SELF = 1;
	var SIGNALED = 2;
	var LOW_MEMORY = 3;
	var CRASH = 4;
	var CRASH_NATIVE = 5;
	var ANR = 6;
	var INITIALIZATION_FAILURE = 7;
	var PERMISSION_CHANGE = 8;
	var EXCESSIVE_RESOURCE_USAGE = 9;
	var USER_REQUESTED = 10;
	var USER_STOPPED = 11;
	var DEPENDENCY_DIED = 12;
	var OTHER = 13;
	var FREEZER = 14;
	var PACKAGE_STATE_CHANGE = 15;
	var PACKAGE_UPDATED = 16;
}

typedef ExitReason = {
	var reason:ExitReasonType;
	var name:String;
	var description:String;
	var importance:Int;
	var pss:Float;
	var rss:Float;
	var status:Int;
	var time:Float;
	var id:String;
	var date:String;
	var process:String;
	var pid:Int;
	var state:String;
	var hasTrace:Bool;
}

enum abstract LogPriority(Int) from Int to Int {
	var VERBOSE = 2;
	var DEBUG = 3;
	var INFO = 4;
	var WARN = 5;
	var ERROR = 6;
	var ASSERT = 7;
}

class CrashReporter {
	private static inline final CLASS:String = "androidmanager/Crashes";

	public static var installed(get, never):Bool;
	public static var count(get, never):Int;
	public static var hasReports(get, never):Bool;
	public static var state(default, null):String = "";

	public static var onHaxeError:Null<String->Void> = null;

	private static var haxeHandler:Bool = false;

	public static function install(catchHaxeErrors:Bool = true):Bool {
		final result:Bool = invoke("install", "()Z", [], false);

		#if cpp
		if (catchHaxeErrors && !haxeHandler) {
			haxeHandler = true;
			untyped __global__.__hxcpp_set_critical_error_handler(onCriticalError);
		}
		#end

		return result;
	}

	public static function breadcrumb(text:String):Void
		invoke("breadcrumb", "(Ljava/lang/String;)V", [text]);

	public static function breadcrumbs():Array<String>
		return parse(invoke("getBreadcrumbs", "()Ljava/lang/String;", [], "[]"), []);

	public static function clearBreadcrumbs():Void
		invoke("clearBreadcrumbs", "()V", []);

	public static function setKey(key:String, value:Null<String>):Void
		invoke("setKey", "(Ljava/lang/String;Ljava/lang/String;)V", [key, value]);

	public static function clearKeys():Void
		invoke("clearKeys", "()V", []);

	public static function setState(value:String):Bool {
		state = value != null ? value : "";
		return invoke("setState", "(Ljava/lang/String;)Z", [state], false);
	}

	public static function report(message:String, ?stack:String, type:String = "haxe"):String {
		if (stack == null)
			stack = CallStack.toString(CallStack.callStack());
		return invoke("report", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;", [type, message, stack], "");
	}

	public static function reportError(error:Dynamic):String {
		var stack:String = CallStack.toString(CallStack.exceptionStack(true));
		if (stack.length == 0)
			stack = CallStack.toString(CallStack.callStack());
		return report(Std.string(error), stack, "haxe");
	}

	public static function reports():Array<CrashReport>
		return parse(invoke("getReports", "()Ljava/lang/String;", [], "[]"), []);

	public static function last():Null<CrashReport>
		return parse(invoke("getLastReport", "()Ljava/lang/String;", [], ""), null);

	public static function delete(report:CrashReport):Bool
		return report != null && invoke("deleteReport", "(Ljava/lang/String;)Z", [report.file], false);

	public static function clear():Int
		return invoke("clearReports", "()I", [], 0);

	public static function exitReasons(max:Int = 16):Array<ExitReason>
		return parse(invoke("getExitReasons", "(I)Ljava/lang/String;", [max], "[]"), []);

	public static function lastExit():Null<ExitReason> {
		final list:Array<ExitReason> = exitReasons(1);
		return list.length > 0 ? list[0] : null;
	}

	public static function crashedLastTime():Bool {
		final exit:Null<ExitReason> = lastExit();
		if (exit == null)
			return false;

		return switch (exit.reason) {
			case CRASH | CRASH_NATIVE | ANR | INITIALIZATION_FAILURE: true;
			default: false;
		}
	}

	public static function killedForMemoryLastTime():Bool {
		final exit:Null<ExitReason> = lastExit();
		return exit != null && exit.reason == LOW_MEMORY;
	}

	public static function exitTrace(exit:ExitReason):String {
		if (exit == null || !exit.hasTrace)
			return "";
		return invoke("getExitTrace", "(Ljava/lang/String;)Ljava/lang/String;", [exit.id], "");
	}

	public static function logcat(lines:Int = 300, minimumLevel:String = "V", ownProcess:Bool = true):String
		return invoke("logcat", "(ILjava/lang/String;Z)Ljava/lang/String;", [lines, minimumLevel, ownProcess], "");

	public static function log(level:LogPriority, tag:String, message:String):Void {
		#if android
		invoke("log", "(ILjava/lang/String;Ljava/lang/String;)V", [level, tag, message]);
		#else
		Sys.println('[$tag] $message');
		#end
	}

	public static function formatReport(report:CrashReport):String {
		if (report == null)
			return "";

		final lines:Array<String> = [];
		lines.push(report.type.toUpperCase() + " crash at " + report.date);
		lines.push(report.message);
		if (report.state != null && report.state.length > 0)
			lines.push("State: " + report.state);
		lines.push("App " + report.appVersion + " (" + report.appVersionCode + ") on " + report.device + ", Android " + report.release + " (SDK " + report.sdk
			+ ", " + report.abi + ")");

		if (report.keys != null)
			for (key in Reflect.fields(report.keys))
				lines.push(key + ": " + Reflect.field(report.keys, key));

		lines.push("");
		lines.push(report.stack);

		if (report.breadcrumbs != null && report.breadcrumbs.length > 0) {
			lines.push("");
			lines.push("Breadcrumbs:");
			for (crumb in report.breadcrumbs)
				lines.push("  " + crumb);
		}

		return lines.join("\n");
	}

	private static function onCriticalError(message:Dynamic):Void {
		final text:String = Std.string(message);
		report(text, CallStack.toString(CallStack.callStack()), "haxe");

		if (onHaxeError != null)
			onHaxeError(text);

		throw message;
	}

	private static function parse<T>(content:Null<String>, fallback:T):T {
		if (content == null || content.length == 0)
			return fallback;
		try {
			final result:Null<T> = Json.parse(content);
			return result != null ? result : fallback;
		} catch (e:Dynamic) {
			return fallback;
		}
	}

	private static function get_installed():Bool
		return invoke("isInstalled", "()Z", [], false);

	private static function get_count():Int
		return invoke("count", "()I", [], 0);

	private static function get_hasReports():Bool
		return count > 0;

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
