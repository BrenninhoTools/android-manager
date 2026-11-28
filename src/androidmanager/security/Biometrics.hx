package androidmanager.security;

#if android
import androidmanager.jni.JNICache;
#end
import androidmanager.tools.Poller;

enum abstract BiometricStatus(Int) from Int to Int {
	var AVAILABLE = 0;
	var NO_HARDWARE = 1;
	var NOT_ENROLLED = 2;
	var UNAVAILABLE = 3;
	var UNSUPPORTED = 4;
}

typedef BiometricResult = {
	var success:Bool;
	var error:String;
	var message:String;
}

typedef BiometricPromptInfo = {
	@:optional var title:String;
	@:optional var subtitle:String;
	@:optional var description:String;
	@:optional var negativeButton:String;
	@:optional var allowDeviceCredential:Bool;
}

class Biometrics {
	private static inline final CLASS:String = "androidmanager/Biometrics";

	public static var status(get, never):BiometricStatus;
	public static var available(get, never):Bool;
	public static var types(get, never):Array<String>;
	public static var deviceSecure(get, never):Bool;
	public static var locked(get, never):Bool;
	public static var screenOn(get, never):Bool;

	private static var nextId:Int = 1;

	public static function authenticate(info:BiometricPromptInfo, onResult:BiometricResult->Void):Int {
		var id:Int = nextId++;
		var started:Bool = invoke("authenticate", "(ILjava/lang/String;Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)Z", [
			id,
			info.title ?? "Authenticate",
			info.subtitle ?? "",
			info.description ?? "",
			info.negativeButton ?? "Cancel",
			info.allowDeviceCredential ?? false
		], false);

		Poller.add(function():Bool {
			var raw:Null<String> = invoke("getResult", "(I)Ljava/lang/String;", [id], started ? "" : "error:unsupported:");
			if (raw == null || raw.length == 0)
				return false;

			if (onResult != null)
				onResult(parse(raw));
			return true;
		});

		return id;
	}

	public static function cancel(id:Int):Void
		invoke("cancel", "(I)V", [id]);

	private static function parse(raw:String):BiometricResult {
		if (raw == "success")
			return {success: true, error: "", message: ""};

		var parts:Array<String> = raw.split(":");
		return {
			success: false,
			error: parts.length > 1 ? parts[1] : "error",
			message: parts.length > 2 ? parts.slice(2).join(":") : ""
		};
	}

	private static function get_status():BiometricStatus
		return invoke("getStatus", "()I", [], UNSUPPORTED);

	private static function get_available():Bool
		return status == AVAILABLE;

	private static function get_types():Array<String> {
		var raw:Null<String> = invoke("getTypes", "()Ljava/lang/String;", [], "");
		return raw == null || raw.length == 0 ? [] : raw.split(",");
	}

	private static function get_deviceSecure():Bool
		return invoke("isDeviceSecure", "()Z", [], false);

	private static function get_locked():Bool
		return invoke("isLocked", "()Z", [], false);

	private static function get_screenOn():Bool
		return invoke("isScreenOn", "()Z", [], true);

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
