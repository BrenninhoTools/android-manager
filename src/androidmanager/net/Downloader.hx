package androidmanager.net;

#if android
import androidmanager.jni.JNICache;
#end
import androidmanager.tools.Poller;
import haxe.Json;

enum abstract DownloadState(Int) from Int to Int {
	var UNKNOWN = -1;
	var QUEUED = 0;
	var RUNNING = 1;
	var DONE = 2;
	var FAILED = 3;
	var CANCELLED = 4;
}

typedef DownloadOptions = {
	@:optional var headers:Dynamic<String>;
	@:optional var resume:Bool;
	@:optional var onProgress:Float->Float->Void;
	@:optional var onComplete:String->Void;
	@:optional var onError:String->Void;
	@:optional var onCancel:Void->Void;
}

class Download {
	public var id(default, null):Int;
	public var url(default, null):String;

	public var state(get, never):DownloadState;
	public var loaded(get, never):Float;
	public var total(get, never):Float;
	public var progress(get, never):Float;
	public var status(get, never):Int;
	public var error(get, never):String;
	public var path(get, never):String;
	public var finished(get, never):Bool;

	public function new(id:Int, url:String) {
		this.id = id;
		this.url = url;
	}

	public function cancel():Void
		Downloader.cancel(id);

	private function get_state():DownloadState
		return Downloader.getState(id);

	private function get_loaded():Float
		return Downloader.call("getLoaded", "(I)D", [id], 0.0);

	private function get_total():Float
		return Downloader.call("getTotal", "(I)D", [id], -1.0);

	private function get_progress():Float {
		var size:Float = total;
		return size > 0 ? Math.min(1, loaded / size) : 0;
	}

	private function get_status():Int
		return Downloader.call("getStatus", "(I)I", [id], 0);

	private function get_error():String {
		var value:Null<String> = Downloader.call("getError", "(I)Ljava/lang/String;", [id], "");
		return value == null ? "" : value;
	}

	private function get_path():String {
		var value:Null<String> = Downloader.call("getPath", "(I)Ljava/lang/String;", [id], "");
		return value == null ? "" : value;
	}

	private function get_finished():Bool {
		var current:DownloadState = state;
		return current == DONE || current == FAILED || current == CANCELLED || current == UNKNOWN;
	}
}

class Downloader {
	private static inline final CLASS:String = "androidmanager/Downloader";

	public static function download(url:String, path:String, ?options:DownloadOptions):Null<Download> {
		if (options == null)
			options = {};

		var headers:String = options.headers == null ? "" : Json.stringify(options.headers);
		var id:Int = call("start", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;Z)I", [url, path, headers, options.resume == true], -1);
		if (id < 0) {
			if (options.onError != null)
				options.onError("Could not start the download");
			return null;
		}

		var task:Download = new Download(id, url);
		var lastLoaded:Float = -1;

		Poller.add(function():Bool {
			var current:DownloadState = task.state;
			if (options.onProgress != null) {
				var loaded:Float = task.loaded;
				if (loaded != lastLoaded) {
					lastLoaded = loaded;
					options.onProgress(loaded, task.total);
				}
			}

			switch (current) {
				case DONE:
					if (options.onComplete != null)
						options.onComplete(task.path);
				case FAILED:
					if (options.onError != null)
						options.onError(task.error);
				case CANCELLED:
					if (options.onCancel != null)
						options.onCancel();
				case UNKNOWN:
					if (options.onError != null)
						options.onError("Unknown download");
				default:
					return false;
			}
			forget(id);
			return true;
		});

		return task;
	}

	public static function cancel(id:Int):Void
		call("cancel", "(I)V", [id]);

	public static function cancelAll():Void
		call("cancelAll", "()V", []);

	public static function forget(id:Int):Void
		call("forget", "(I)V", [id]);

	public static function setMaxParallel(value:Int):Void
		call("setMaxParallel", "(I)V", [value]);

	public static function getState(id:Int):DownloadState
		return call("getState", "(I)I", [id], UNKNOWN);

	@:allow(androidmanager.net.Download)
	private static function call(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
