package androidmanager.media;

#if android
import androidmanager.jni.JNICache;
#end
import androidmanager.callback.Callback;
import androidmanager.content.FileManager;

enum abstract MediaKind(String) from String to String {
	var IMAGE = "image";
	var VIDEO = "video";
	var AUDIO = "audio";
	var ANY = "any";
}

/**
 * Picks photos, videos or audio with the system Photo Picker (or the file picker on older devices),
 * and takes photos or videos with the camera app.
 */
class MediaPicker {
	private static inline final CLASS:String = "androidmanager/MediaPicker";

	/**
	 * Whether the system Photo Picker is available. When it is not, the file picker is used.
	 */
	public static var photoPickerAvailable(get, never):Bool;

	/**
	 * Picks media.
	 *
	 * @param callback Called with the content URIs that were picked, empty when canceled.
	 * @param kind What can be picked.
	 * @param maxItems How many items can be picked, `0` for the system limit.
	 */
	public static function pick(callback:Array<String>->Void, kind:MediaKind = IMAGE, maxItems:Int = 1):Void {
		var requestCode = Callback.nextRequestCode();
		Callback.waitForActivityResult(requestCode, function(result) {
			if (callback != null)
				callback(urisFrom(result));
		});
		if (!invoke("pick", "(ILjava/lang/String;I)Z", [requestCode, kind, maxItems], false)) {
			Callback.cancelWait(requestCode);
			if (callback != null)
				callback([]);
		}
	}

	public static function pickImage(callback:Null<String>->Void):Void
		pick(uris -> if (callback != null) callback(uris.length > 0 ? uris[0] : null), IMAGE, 1);

	public static function pickVideo(callback:Null<String>->Void):Void
		pick(uris -> if (callback != null) callback(uris.length > 0 ? uris[0] : null), VIDEO, 1);

	public static function pickAudio(callback:Null<String>->Void):Void
		pick(uris -> if (callback != null) callback(uris.length > 0 ? uris[0] : null), AUDIO, 1);

	/**
	 * Picks one item and copies it into the app's files.
	 *
	 * @param destination The file to copy the picked item to.
	 * @param callback Called with the destination, or `null` when canceled or the copy failed.
	 */
	public static function pickToFile(destination:String, callback:Null<String>->Void, kind:MediaKind = IMAGE):Void {
		pick(function(uris) {
			var ok = uris.length > 0 && FileManager.copyUriToFile(uris[0], destination);
			if (callback != null)
				callback(ok ? destination : null);
		}, kind, 1);
	}

	/**
	 * Takes a photo with the camera app.
	 *
	 * @param path Where to save the photo, inside the app's folders (files, cache or external files).
	 * @param callback Called with whether a photo was saved.
	 */
	public static function capturePhoto(path:String, callback:Bool->Void):Void
		capture(path, false, callback);

	/**
	 * Records a video with the camera app.
	 */
	public static function captureVideo(path:String, callback:Bool->Void):Void
		capture(path, true, callback);

	private static function capture(path:String, video:Bool, callback:Bool->Void):Void {
		var requestCode = Callback.nextRequestCode();
		Callback.waitForActivityResult(requestCode, function(result) {
			invoke("finishCapture", "(Ljava/lang/String;)V", [path]);
			var ok = result != null && result.resultCode == ResultCode.OK;
			#if sys
			var saved = sys.FileSystem.exists(path) && sys.FileSystem.stat(path).size > 0;
			if (!saved && sys.FileSystem.exists(path))
				sys.FileSystem.deleteFile(path);
			ok = ok && saved;
			#end
			if (callback != null)
				callback(ok);
		});
		var error:Null<String> = invoke("capture", "(ILjava/lang/String;Z)Ljava/lang/String;", [requestCode, path, video], "Only available on Android");
		if (error != null && error.length > 0) {
			Callback.cancelWait(requestCode);
			if (callback != null)
				callback(false);
		}
	}

	private static function urisFrom(result:ActivityResult):Array<String> {
		if (result == null || result.resultCode != ResultCode.OK || result.data == null)
			return [];
		var uris = result.data.uris;
		if (uris != null && uris.length > 0)
			return uris;
		return result.data.data != null ? [result.data.data] : [];
	}

	private static function get_photoPickerAvailable():Bool
		return invoke("isPhotoPickerAvailable", "()Z", [], false);

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
