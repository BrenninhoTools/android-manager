package androidmanager.view;

import androidmanager.app.Application;
import androidmanager.content.Context;
import androidmanager.content.Share;
import androidmanager.content.Storage;
import androidmanager.tools.Poller;
#if android
import androidmanager.jni.JNICache;
#end
import haxe.Json;
import haxe.Timer;
import haxe.crypto.Base64;
import lime.app.Event;
import lime.graphics.Image;

enum abstract ScreenshotFormat(String) from String to String {
	var PNG = "png";
	var JPG = "jpg";
	var WEBP = "webp";
}

typedef ScreenshotOptions = {
	@:optional var format:ScreenshotFormat;
	@:optional var quality:Int;
	@:optional var scale:Float;
	@:optional var maxSize:Int;
	@:optional var x:Int;
	@:optional var y:Int;
	@:optional var width:Int;
	@:optional var height:Int;
	@:optional var gallery:Bool;
	@:optional var album:String;
	@:optional var fileName:String;
	@:optional var base64:Bool;
	@:optional var sound:Bool;
	@:optional var delay:Int;
}

typedef GameScreenshotOptions = {
	@:optional var format:ScreenshotFormat;
	@:optional var quality:Int;
	@:optional var maxSize:Int;
	@:optional var path:String;
	@:optional var gallery:Bool;
	@:optional var album:String;
	@:optional var fileName:String;
	@:optional var share:Bool;
	@:optional var shareTitle:String;
	@:optional var sound:Bool;
}

typedef ScreenshotResult = {
	var path:Null<String>;
	var uri:Null<String>;
	var base64:Null<String>;
	var width:Int;
	var height:Int;
	var format:ScreenshotFormat;
}

class Screenshot {
	private static inline final CLASS:String = "androidmanager/Screenshot";

	public static var onCapture(default, null):Event<ScreenshotResult->Void> = new Event<ScreenshotResult->Void>();
	public static var onError(default, null):Event<String->Void> = new Event<String->Void>();
	public static var onUserScreenshot(default, null):Event<Void->Void> = new Event<Void->Void>();

	public static var supported(get, never):Bool;
	public static var busy(get, never):Bool;
	public static var detectionSupported(get, never):Bool;
	public static var detecting(default, null):Bool = false;
	public static var blocked(get, set):Bool;

	public static var defaultFormat:ScreenshotFormat = PNG;
	public static var gameBusy(default, null):Bool = false;

	private static var nextId:Int = 0;
	private static var pending:Map<Int, (Null<ScreenshotResult>, ?String) -> Void> = [];
	private static var polling:Bool = false;
	private static var detectionPolling:Bool = false;
	public static var defaultFolder:String = "screenshots";

	public static function capture(?path:String, ?options:ScreenshotOptions, ?callback:(result:Null<ScreenshotResult>, ?error:String) -> Void):Void {
		if (options == null)
			options = {};

		if (options.format == null)
			options.format = path != null ? formatFromPath(path) : defaultFormat;

		if (path == null && options.gallery != true && options.base64 != true)
			path = defaultPath(options.format);

		var delay = options.delay != null ? options.delay : 0;
		if (delay > 0) {
			Timer.delay(function() run(path, options, callback), delay);
			return;
		}

		run(path, options, callback);
	}

	public static function saveToGallery(?options:ScreenshotOptions, ?callback:(uri:Null<String>, ?error:String) -> Void):Void {
		if (options == null)
			options = {};

		options.gallery = true;
		capture(null, options, function(result, ?error) {
			if (callback != null)
				callback(result != null ? result.uri : null, error);
		});
	}

	public static function captureBase64(?options:ScreenshotOptions, callback:(data:Null<String>, ?error:String) -> Void):Void {
		if (options == null)
			options = {};

		options.base64 = true;
		capture(null, options, function(result, ?error) {
			if (callback != null)
				callback(result != null ? result.base64 : null, error);
		});
	}

	public static function captureImage(?options:ScreenshotOptions, callback:(image:Null<Image>, ?error:String) -> Void):Void {
		captureBase64(options, function(data, ?error) {
			if (callback == null)
				return;

			if (data == null) {
				callback(null, error);
				return;
			}

			try {
				var image = Image.fromBytes(Base64.decode(data));
				callback(image, image == null ? "Image could not be decoded" : null);
			} catch (e:Dynamic) {
				callback(null, Std.string(e));
			}
		});
	}

	public static var shareFolder:String = "androidmanager_share";
	public static var keepSharedFiles:Int = 3;

	public static function share(?options:ScreenshotOptions, ?shareOptions:ShareOptions, ?callback:ShareResult->Void):Void {
		if (options == null)
			options = {};
		if (shareOptions == null)
			shareOptions = {};

		var format:ScreenshotFormat = options.format != null ? options.format : defaultFormat;
		options.format = format;

		var path = sharePath(format);
		if (path == null) {
			if (callback != null)
				callback({started: false, app: null, error: "No cache directory available"});
			return;
		}

		cleanShareFolder();

		capture(path, options, function(result, ?error) {
			if (result == null || result.path == null) {
				if (callback != null)
					callback({started: false, app: null, error: error != null ? error : "Screenshot failed"});
				return;
			}

			if (shareOptions.mimeType == null)
				shareOptions.mimeType = mimeOf(result.format);

			Share.file(result.path, shareOptions, callback);
		});
	}

	public static function shareTo(target:ShareTarget, ?text:String, ?options:ScreenshotOptions, ?callback:ShareResult->Void):Void
		share(options, {target: target, text: text}, callback);

	public static function captureAndShare(chooserTitle:String = "Share", ?options:ScreenshotOptions, ?callback:(shared:Bool, ?error:String) -> Void):Void {
		share(options, {title: chooserTitle}, function(result) {
			if (callback != null)
				callback(result.started, result.error);
		});
	}

	private static function sharePath(format:ScreenshotFormat):Null<String> {
		var base = Context.cacheDir;
		if (base == null)
			return null;

		var stamp = DateTools.format(Date.now(), "%Y%m%d_%H%M%S") + "_" + Std.string(Std.int((Timer.stamp() * 1000) % 1000));
		return base + "/" + shareFolder + "/Screenshot_" + stamp + "." + format;
	}

	private static function cleanShareFolder():Void {
		#if sys
		var base = Context.cacheDir;
		if (base == null)
			return;

		var folder = base + "/" + shareFolder;
		try {
			if (!sys.FileSystem.exists(folder))
				return;

			var files = [for (name in sys.FileSystem.readDirectory(folder)) if (StringTools.startsWith(name, "Screenshot_")) name];
			files.sort(function(a, b) return a < b ? -1 : a > b ? 1 : 0);
			while (files.length > Std.int(Math.max(0, keepSharedFiles - 1)))
				sys.FileSystem.deleteFile(folder + "/" + files.shift());
		} catch (e:Dynamic) {}
		#end
	}

	public static function startDetection():Bool {
		#if android
		detecting = JNICache.call(CLASS, "startDetection", "()Z", [], false);
		if (detecting && !detectionPolling) {
			detectionPolling = true;
			Poller.add(function():Bool {
				if (!detecting) {
					detectionPolling = false;
					return true;
				}
				var count:Int = invoke("pollDetections", "()I", [], 0);
				for (_ in 0...count)
					onUserScreenshot.dispatch();
				return false;
			});
		}
		return detecting;
		#else
		return false;
		#end
	}

	public static function stopDetection():Void {
		detecting = false;
		invoke("stopDetection", "()V", []);
	}

	public static function captureGame(?options:GameScreenshotOptions, ?callback:(result:Null<ScreenshotResult>, ?error:String) -> Void):Void {
		if (options == null)
			options = {};

		if (gameBusy) {
			finishGame(null, "A screenshot is already being saved", callback);
			return;
		}

		var window = lime.app.Application.current != null ? lime.app.Application.current.window : null;
		if (window == null) {
			finishGame(null, "There is no window to capture", callback);
			return;
		}

		readGamePixels(function(image:Null<Image>) {
			if (image == null) {
				finishGame(null, "The screen could not be read", callback);
				return;
			}
			saveImage(image, options, callback);
		});
	}

	public static function readGamePixels(callback:(image:Null<Image>) -> Void, opaque:Bool = true):Void {
		var window = lime.app.Application.current != null ? lime.app.Application.current.window : null;
		if (window == null) {
			callback(null);
			return;
		}

		var done:Bool = false;
		var listener:lime.graphics.RenderContext->Void = null;
		listener = function(_) {
			if (done)
				return;
			done = true;
			window.onRender.remove(listener);
			callback(readWindow(window, opaque));
		};
		window.onRender.add(listener, false, -10000);

		var waited:Int = 0;
		Poller.add(function():Bool {
			if (done)
				return true;
			if (++waited < 6)
				return false;
			done = true;
			window.onRender.remove(listener);
			callback(readWindow(window, opaque));
			return true;
		});
	}

	private static function readWindow(window:lime.ui.Window, opaque:Bool):Null<Image> {
		try {
			#if (lime_opengl || lime_opengles)
			lime.graphics.opengl.GL.bindFramebuffer(lime.graphics.opengl.GL.FRAMEBUFFER, null);
			lime.graphics.opengl.GL.pixelStorei(lime.graphics.opengl.GL.PACK_ALIGNMENT, 4);
			#end
			var image:Null<Image> = window.readPixels();
			if (image != null && opaque)
				makeOpaque(image);
			return image;
		} catch (e:Dynamic) {
			return null;
		}
	}

	public static function makeOpaque(image:Image):Void {
		var data = image.buffer.data;
		if (data == null)
			return;
		var index:Int = 3;
		var length:Int = data.length;
		while (index < length) {
			data[index] = 255;
			index += 4;
		}
		image.buffer.transparent = false;
		image.dirty = true;
	}

	public static function saveImage(image:Image, ?options:GameScreenshotOptions, ?callback:(result:Null<ScreenshotResult>, ?error:String) -> Void):Void {
		if (options == null)
			options = {};

		if (gameBusy) {
			finishGame(null, "A screenshot is already being saved", callback);
			return;
		}

		var format:ScreenshotFormat = options.format != null ? options.format : defaultFormat;
		if (format == WEBP)
			format = PNG;

		var gallery:Bool = options.gallery != false && options.share != true;
		var target:Null<String> = options.path;
		var temporary:Bool = target == null;
		if (temporary) {
			cleanShareFolder();
			target = sharePath(format);
		}

		if (target == null) {
			finishGame(null, "No folder to save the screenshot", callback);
			return;
		}

		var maxSize:Int = options.maxSize != null ? options.maxSize : 0;
		if (maxSize > 0) {
			var largest:Int = Std.int(Math.max(image.width, image.height));
			if (largest > maxSize) {
				var ratio:Float = maxSize / largest;
				image.resize(Std.int(Math.max(1, image.width * ratio)), Std.int(Math.max(1, image.height * ratio)));
			}
		}

		if (options.sound == true)
			playShutterSound();

		gameBusy = true;
		var quality:Int = options.quality != null ? options.quality : 92;
		var path:String = target;
		var done:{error:Null<String>, finished:Bool} = {error: null, finished: false};

		var work = function() {
			var error:Null<String> = null;
			try {
				var bytes = image.encode(format == JPG ? lime.graphics.ImageFileFormat.JPEG : lime.graphics.ImageFileFormat.PNG, quality);
				if (bytes == null || bytes.length == 0)
					error = "The image could not be encoded";
				else {
					#if sys
					var folder = haxe.io.Path.directory(path);
					if (folder.length > 0 && !sys.FileSystem.exists(folder))
						sys.FileSystem.createDirectory(folder);
					sys.io.File.saveBytes(path, bytes);
					#end
				}
			} catch (e:Dynamic) {
				error = Std.string(e);
			}
			done.error = error;
			done.finished = true;
		};

		#if target.threaded
		sys.thread.Thread.create(work);
		#else
		work();
		#end

		Poller.add(function():Bool {
			if (!done.finished)
				return false;

			gameBusy = false;

			if (done.error != null) {
				finishGame(null, done.error, callback);
				return true;
			}

			var result:ScreenshotResult = {
				path: temporary ? null : path,
				uri: null,
				base64: null,
				width: image.width,
				height: image.height,
				format: format
			};

			if (options.share == true) {
				result.path = path;
				Share.file(path, {title: options.shareTitle != null ? options.shareTitle : "Share", mimeType: mimeOf(format)}, function(shared) {
					if (!shared.started)
						onError.dispatch(shared.error != null ? shared.error : "Could not share");
				});
				finishGame(result, null, callback);
				return true;
			}

			if (gallery) {
				var name:String = options.fileName != null ? options.fileName : haxe.io.Path.withoutDirectory(path);
				var saved = Storage.saveToPublic(path, PICTURES, options.album, name, mimeOf(format));
				if (saved.error != null && saved.error.length > 0) {
					finishGame(null, saved.error, callback);
					return true;
				}
				result.uri = saved.uri != null ? saved.uri : saved.path;
				#if sys
				if (temporary) {
					try {
						sys.FileSystem.deleteFile(path);
					} catch (e:Dynamic) {}
				}
				#end
			}

			finishGame(result, null, callback);
			return true;
		});
	}

	private static function finishGame(result:Null<ScreenshotResult>, error:Null<String>, callback:Null<(Null<ScreenshotResult>, ?String) -> Void>):Void {
		if (result != null)
			onCapture.dispatch(result);
		else
			onError.dispatch(error != null ? error : "Screenshot failed");
		if (callback != null)
			callback(result, error);
	}

	public static function playShutterSound():Void
		invoke("playShutterSound", "()V", []);

	@:noCompletion
	public static function __result(success:Bool, content:String, callback:(Null<ScreenshotResult>, ?String) -> Void):Void {
		var data:Dynamic = null;
		try {
			data = Json.parse(content);
		} catch (e:Dynamic) {}

		if (!success || data == null) {
			var message:String = data != null && Reflect.hasField(data, "error") ? data.error : content;
			onError.dispatch(message);
			if (callback != null)
				callback(null, message);
			return;
		}

		var result:ScreenshotResult = data;
		onCapture.dispatch(result);
		if (callback != null)
			callback(result, null);
	}

	private static function run(path:Null<String>, options:ScreenshotOptions, callback:(Null<ScreenshotResult>, ?String) -> Void):Void {
		#if android
		var id:Int = ++nextId;
		pending.set(id, callback);
		invoke("capture", "(ILjava/lang/String;Ljava/lang/String;)V", [id, path == null ? "" : path, Json.stringify(options)]);
		startPolling();
		#else
		__result(false, '{"error":"Screenshots are only available on Android"}', callback);
		#end
	}

	private static function startPolling():Void {
		#if android
		if (polling)
			return;
		polling = true;
		Poller.add(function():Bool {
			while (true) {
				var raw:Null<String> = invoke("pollResult", "()Ljava/lang/String;", [], "");
				if (raw == null || raw == "")
					break;
				try {
					var entry:Dynamic = Json.parse(raw);
					var id:Int = entry.id;
					var callback = pending.get(id);
					pending.remove(id);
					__result(entry.success == true, entry.data, callback);
				} catch (e:Dynamic) {}
			}
			if (Lambda.count(pending) == 0) {
				polling = false;
				return true;
			}
			return false;
		});
		#end
	}

	private static function defaultPath(format:ScreenshotFormat):Null<String> {
		var base = Context.getExternalFilesDir();
		if (base == null)
			base = Context.internalFilesDir;
		if (base == null)
			return null;

		var date = Date.now();
		var stamp = DateTools.format(date, "%Y%m%d_%H%M%S") + "_" + Std.string(Std.int((Timer.stamp() * 1000) % 1000));
		return base + "/" + defaultFolder + "/Screenshot_" + stamp + "." + format;
	}

	private static function formatFromPath(path:String):ScreenshotFormat {
		var lower = path.toLowerCase();
		if (StringTools.endsWith(lower, ".jpg") || StringTools.endsWith(lower, ".jpeg"))
			return JPG;
		if (StringTools.endsWith(lower, ".webp"))
			return WEBP;
		return PNG;
	}

	private static function mimeOf(format:ScreenshotFormat):String {
		return switch (format) {
			case JPG: "image/jpeg";
			case WEBP: "image/webp";
			default: "image/png";
		}
	}

	private static function get_supported():Bool
		return invoke("isSupported", "()Z", [], false);

	private static function get_busy():Bool
		return invoke("isBusy", "()Z", [], false);

	private static function get_detectionSupported():Bool
		return invoke("isDetectionSupported", "()Z", [], false);

	private static function get_blocked():Bool
		return Window.secure;

	private static function set_blocked(value:Bool):Bool
		return Window.secure = value;

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
