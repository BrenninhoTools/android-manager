package androidmanager.app;

#if android
import androidmanager.jni.JNICache;
#end
import androidmanager.app.Notification.NotificationPriority;
import androidmanager.callback.Callback;
import haxe.Json;

typedef ScheduleOptions = {
	@:optional var repeat:Float;
	@:optional var channelId:String;
	@:optional var channelName:String;
	@:optional var priority:NotificationPriority;
	@:optional var exact:Bool;
	@:optional var payload:String;
}

typedef ScheduledNotification = {
	var id:Int;
	var title:String;
	var message:String;
	var time:Float;
	var repeat:Float;
	var channelId:String;
	var channelName:String;
	var priority:Int;
	var exact:Bool;
	var payload:String;
}

class Scheduler {
	private static inline final CLASS:String = "androidmanager/Scheduler";

	public static inline final MINUTE:Float = 60 * 1000;
	public static inline final HOUR:Float = 60 * MINUTE;
	public static inline final DAY:Float = 24 * HOUR;
	public static inline final WEEK:Float = 7 * DAY;

	public static var canScheduleExact(get, never):Bool;
	public static var launchNotificationId(get, never):Int;
	public static var launchPayload(get, never):String;

	public static function schedule(id:Int, title:String, message:String, date:Date, ?options:ScheduleOptions):Bool
		return scheduleAt(id, title, message, date.getTime(), options);

	public static function scheduleIn(id:Int, title:String, message:String, delay:Float, ?options:ScheduleOptions):Bool
		return scheduleAt(id, title, message, Date.now().getTime() + delay, options);

	public static function scheduleDaily(id:Int, title:String, message:String, hour:Int, minute:Int = 0, ?options:ScheduleOptions):Bool {
		var now:Date = Date.now();
		var target:Date = new Date(now.getFullYear(), now.getMonth(), now.getDate(), hour, minute, 0);
		var time:Float = target.getTime();
		if (time <= now.getTime())
			time += DAY;

		if (options == null)
			options = {};
		options.repeat = DAY;
		return scheduleAt(id, title, message, time, options);
	}

	public static function scheduleAt(id:Int, title:String, message:String, time:Float, ?options:ScheduleOptions):Bool {
		if (options == null)
			options = {};

		return invoke("schedule", "(ILjava/lang/String;Ljava/lang/String;DDLjava/lang/String;Ljava/lang/String;IZLjava/lang/String;)Z", [
			id,
			title == null ? "" : title,
			message == null ? "" : message,
			time,
			options.repeat != null ? options.repeat : 0.0,
			options.channelId == null ? "" : options.channelId,
			options.channelName == null ? "" : options.channelName,
			options.priority != null ? (options.priority : Int) : 0,
			options.exact == true,
			options.payload == null ? "" : options.payload
		], false);
	}

	public static function cancel(id:Int):Void
		invoke("cancel", "(I)V", [id]);

	public static function cancelAll():Void
		invoke("cancelAll", "()V", []);

	public static function isScheduled(id:Int):Bool
		return invoke("isScheduled", "(I)Z", [id], false);

	public static function getScheduled():Array<ScheduledNotification> {
		var raw:Null<String> = invoke("getScheduled", "()Ljava/lang/String;", [], "[]");
		try {
			var parsed:Dynamic = Json.parse(raw == null ? "[]" : raw);
			var list:Array<ScheduledNotification> = parsed == null ? [] : cast parsed;
			list.sort(function(a, b) return a.time < b.time ? -1 : (a.time > b.time ? 1 : 0));
			return list;
		} catch (e:Dynamic) {
			return [];
		}
	}

	public static function requestExactPermission(?callback:Bool->Void):Void {
		#if android
		if (canScheduleExact) {
			if (callback != null)
				callback(true);
			return;
		}

		var requestCode:Int = Callback.nextRequestCode();
		Callback.waitForActivityResult(requestCode, function(_) {
			if (callback != null)
				callback(canScheduleExact);
		});

		if (!invoke("requestExactAlarms", "(I)Z", [requestCode], false)) {
			Callback.cancelWait(requestCode);
			if (callback != null)
				callback(canScheduleExact);
		}
		#else
		if (callback != null)
			callback(false);
		#end
	}

	private static function get_canScheduleExact():Bool
		return invoke("canScheduleExactAlarms", "()Z", [], false);

	private static function get_launchNotificationId():Int
		return invoke("getLaunchNotificationId", "()I", [], -1);

	private static function get_launchPayload():String {
		var value:Null<String> = invoke("getLaunchPayload", "()Ljava/lang/String;", [], "");
		return value == null ? "" : value;
	}

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
