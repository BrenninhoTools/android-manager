package androidmanager.app;

#if android
import androidmanager.jni.JNICache;
#end
import androidmanager.callback.Callback;
import androidmanager.tools.PermissionUtils;
import haxe.Json;

typedef PackageData = {
	var packageName:String;
	var name:String;
	var versionName:String;
	var versionCode:Float;
	var firstInstallTime:Float;
	var lastUpdateTime:Float;
	var system:Bool;
	var updatedSystem:Bool;
	var debuggable:Bool;
	var enabled:Bool;
	var targetSdk:Int;
	var minSdk:Int;
	var sourceDir:String;
	var dataDir:String;
	var uid:Int;
	var isGame:Bool;
	var apkSize:Float;
	var installer:String;
	var launchable:Bool;
}

enum abstract DefaultApp(String) from String to String {
	var BROWSER = "browser";
	var LAUNCHER = "launcher";
	var DIALER = "dialer";
	var SMS = "sms";
	var EMAIL = "email";
}

class Packages {
	private static inline final CLASS:String = "androidmanager/Packages";

	public static function getLaunchableApps(includeSystem:Bool = false):Array<PackageData> {
		var parsed:Dynamic = parse(invoke("getLaunchableApps", "(Z)Ljava/lang/String;", [includeSystem], "[]"));
		return parsed == null ? [] : cast parsed;
	}

	public static function getInfo(?packageName:String):Null<PackageData>
		return parse(invoke("getPackageInfo", "(Ljava/lang/String;)Ljava/lang/String;", [packageName == null ? "" : packageName], "null"));

	public static function isInstalled(packageName:String):Bool
		return invoke("isInstalled", "(Ljava/lang/String;)Z", [packageName], false);

	public static function saveIcon(?packageName:String, size:Int = 0, ?outputPath:String):Null<String> {
		var path:Null<String> = invoke("saveIcon", "(Ljava/lang/String;ILjava/lang/String;)Ljava/lang/String;", [
			packageName == null ? "" : packageName,
			size,
			outputPath == null ? "" : outputPath
		], "");
		return path == null || path.length == 0 ? null : path;
	}

	public static function getDefaultApp(kind:DefaultApp):Null<String> {
		var value:Null<String> = invoke("getDefaultApp", "(Ljava/lang/String;)Ljava/lang/String;", [kind], "");
		return value == null || value.length == 0 ? null : value;
	}

	public static function getSignatures(?packageName:String):Array<String> {
		var parsed:Dynamic = parse(invoke("getSignatures", "(Ljava/lang/String;)Ljava/lang/String;", [packageName == null ? "" : packageName], "[]"));
		return parsed == null ? [] : cast parsed;
	}

	public static function openDetails(?packageName:String, ?callback:Void->Void):Void
		startForResult("openDetails", packageName, function(_) {
			if (callback != null)
				callback();
		});

	public static function uninstall(packageName:String, ?callback:Bool->Void):Void
		startForResult("uninstall", packageName, function(_) {
			if (callback != null)
				callback(!isInstalled(packageName));
		});

	public static function installApk(path:String, ?callback:Bool->Void):Void {
		if (!PermissionUtils.canRequestPackageInstalls()) {
			PermissionUtils.requestInstallPackages(function(allowed:Bool) {
				if (allowed)
					startForResult("installApk", path, function(resultCode:Int) {
						if (callback != null)
							callback(resultCode == -1);
					});
				else if (callback != null)
					callback(false);
			});
			return;
		}

		startForResult("installApk", path, function(resultCode:Int) {
			if (callback != null)
				callback(resultCode == -1);
		});
	}

	private static function startForResult(method:String, value:Null<String>, callback:Int->Void):Void {
		#if android
		var requestCode:Int = Callback.nextRequestCode();
		Callback.waitForActivityResult(requestCode, function(result) callback(result.resultCode));

		if (!invoke(method, "(Ljava/lang/String;I)Z", [value == null ? "" : value, requestCode], false)) {
			Callback.cancelWait(requestCode);
			callback(0);
		}
		#else
		callback(0);
		#end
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

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
