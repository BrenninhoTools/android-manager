package androidmanager.app;

import androidmanager.tools.Poller;
#if android
import androidmanager.jni.JNICache;
#end
import lime.app.Event;

enum abstract InstallStatus(Int) from Int to Int {
	var UNKNOWN = 0;
	var PENDING = 1;
	var DOWNLOADING = 2;
	var INSTALLING = 3;
	var INSTALLED = 4;
	var FAILED = 5;
	var CANCELED = 6;
	var DOWNLOADED = 11;
	var REQUIRES_UI_INTENT = 10;
}

typedef UpdateInfo = {
	var ok:Bool;
	var error:String;
	var available:Bool;
	var inProgress:Bool;
	var versionCode:Int;
	var stalenessDays:Int;
	var priority:Int;
	var immediateAllowed:Bool;
	var flexibleAllowed:Bool;
	var installStatus:InstallStatus;
	var downloaded:Float;
	var total:Float;
}

typedef InstallProgress = {
	var status:InstallStatus;
	var downloaded:Float;
	var total:Float;
	var errorCode:Int;
	var readyToInstall:Bool;
}

class PlayStore {
	private static inline final CLASS:String = "androidmanager/PlayStore";

	public static var onReview(default, null):Event<(Bool, String) -> Void> = new Event<(Bool, String) -> Void>();
	public static var onUpdateInfo(default, null):Event<UpdateInfo->Void> = new Event<UpdateInfo->Void>();
	public static var onUpdateStarted(default, null):Event<(Bool, String) -> Void> = new Event<(Bool, String) -> Void>();
	public static var onInstallProgress(default, null):Event<InstallProgress->Void> = new Event<InstallProgress->Void>();
	public static var onReadyToInstall(default, null):Event<Void->Void> = new Event<Void->Void>();

	public static var available(get, never):Bool;
	public static var lastUpdate(default, null):Null<UpdateInfo> = null;
	public static var autoCompleteFlexible:Bool = false;

	private static var polling:Bool = false;
	private static var waiting:Int = 0;
	private static var tracking:Bool = false;

	public static function requestReview(?callback:(Bool, String) -> Void):Bool {
		if (!invoke("requestReview", "()Z", [], false))
			return false;

		if (callback != null)
			once(onReview, callback);

		watch();
		return true;
	}

	public static function checkUpdate(?callback:UpdateInfo->Void):Bool {
		if (!invoke("checkUpdate", "()Z", [], false))
			return false;

		if (callback != null) {
			var listener:UpdateInfo->Void = null;
			listener = function(info:UpdateInfo):Void {
				onUpdateInfo.remove(listener);
				callback(info);
			};
			onUpdateInfo.add(listener);
		}

		watch();
		return true;
	}

	public static function startUpdate(immediate:Bool = false, ?callback:(Bool, String) -> Void):Bool {
		if (!invoke("startUpdate", "(Z)Z", [immediate], false))
			return false;

		if (callback != null)
			once(onUpdateStarted, callback);

		watch();
		return true;
	}

	public static function updateIfAvailable(minimumPriority:Int = 0, immediateFromPriority:Int = 4, staleDaysForImmediate:Int = -1):Bool {
		return checkUpdate(function(info:UpdateInfo):Void {
			if (info == null || !info.ok)
				return;

			if (info.installStatus == DOWNLOADED) {
				completeUpdate();
				return;
			}

			if (info.inProgress) {
				startUpdate(true);
				return;
			}

			if (!info.available || info.priority < minimumPriority)
				return;

			var immediate:Bool = info.priority >= immediateFromPriority || (staleDaysForImmediate >= 0 && info.stalenessDays >= staleDaysForImmediate);
			if (immediate && !info.immediateAllowed)
				immediate = false;
			if (!immediate && !info.flexibleAllowed)
				immediate = info.immediateAllowed;

			startUpdate(immediate);
		});
	}

	public static function completeUpdate():Bool
		return invoke("completeUpdate", "()Z", [], false);

	public static function stopListening():Void {
		invoke("stopListening", "()V", []);
		waiting = 0;
		tracking = false;
	}

	public static function poll():Void {
		final content:Null<String> = invoke("pollEvents", "()Ljava/lang/String;", [], "");
		if (content == null || content.length == 0)
			return;

		var events:Array<Dynamic> = [];
		try {
			events = haxe.Json.parse(content);
		} catch (e:Dynamic) {
			return;
		}

		for (event in events) {
			switch (Std.string(event.type)) {
				case "review":
					waiting--;
					onReview.dispatch(event.ok == true, event.error);
				case "update":
					waiting--;
					final info:UpdateInfo = event;
					lastUpdate = info;
					onUpdateInfo.dispatch(info);
				case "start":
					waiting--;
					if (event.ok == true)
						tracking = true;
					onUpdateStarted.dispatch(event.ok == true, event.error);
				case "install":
					final progress:InstallProgress = event;
					switch (progress.status) {
						case INSTALLED | FAILED | CANCELED:
							tracking = false;
						default:
					}
					onInstallProgress.dispatch(progress);
					if (progress.readyToInstall) {
						onReadyToInstall.dispatch();
						if (autoCompleteFlexible)
							completeUpdate();
					}
			}
		}
	}

	private static function once(event:Event<(Bool, String) -> Void>, callback:(Bool, String) -> Void):Void {
		var listener:(Bool, String) -> Void = null;
		listener = function(ok:Bool, error:String):Void {
			event.remove(listener);
			callback(ok, error);
		};
		event.add(listener);
	}

	private static function watch():Void {
		waiting++;
		if (polling)
			return;

		polling = true;
		Poller.add(function():Bool {
			poll();
			if (waiting <= 0 && !tracking) {
				polling = false;
				waiting = 0;
				return true;
			}
			return false;
		});
	}

	private static function get_available():Bool
		return invoke("isAvailable", "()Z", [], false);

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
