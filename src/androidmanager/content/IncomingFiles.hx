package androidmanager.content;

import androidmanager.app.Application;
import androidmanager.callback.Callback;
import lime.app.Event;

using StringTools;

typedef IncomingFile = {
	var uri:String;
	var name:String;
	var extension:String;
	var mimeType:String;
	var size:Float;
	var action:String;
	var fromLaunch:Bool;
}

class IncomingFiles {
	public static var onFiles(default, null):Event<Array<IncomingFile>->Void> = new Event<Array<IncomingFile>->Void>();
	public static var onLink(default, null):Event<String->Void> = new Event<String->Void>();
	public static var onText(default, null):Event<String->Void> = new Event<String->Void>();

	public static var started(default, null):Bool = false;
	public static var actions:Array<String> = [
		"android.intent.action.VIEW",
		"android.intent.action.SEND",
		"android.intent.action.SEND_MULTIPLE",
		"android.intent.action.EDIT"
	];

	private static var files:Array<IncomingFile> = [];
	private static var links:Array<String> = [];
	private static var texts:Array<String> = [];
	private static var seen:Map<String, Bool> = new Map();

	public static function start():Void {
		if (started)
			return;

		started = true;
		Callback.init();
		Callback.onNewIntent.add(intent -> handle(intent, false));

		#if android
		var launch = Application.launchIntent;
		if (launch != null)
			handle(launch, true);
		#end
	}

	public static function handle(intent:Null<IntentData>, fromLaunch:Bool = false):Array<IncomingFile> {
		var result:Array<IncomingFile> = [];
		if (intent == null || intent.action == null || !actions.contains(intent.action))
			return result;

		var newLinks:Array<String> = [];
		var uris:Array<String> = intent.uris != null ? intent.uris : [];
		if (uris.length == 0 && intent.data != null)
			uris.push(intent.data);

		for (uri in uris) {
			if (uri == null || uri.length == 0)
				continue;

			var key = intent.action + "|" + uri;
			if (seen.exists(key))
				continue;
			seen.set(key, true);

			if (isFileUri(uri)) {
				var file = describe(uri, intent.action, fromLaunch, intent.type);
				files.push(file);
				result.push(file);
			} else {
				links.push(uri);
				newLinks.push(uri);
			}
		}

		var text = extractText(intent);
		if (text != null && !seen.exists("text|" + text)) {
			seen.set("text|" + text, true);
			texts.push(text);
			onText.dispatch(text);
		}

		for (link in newLinks)
			onLink.dispatch(link);

		if (result.length > 0)
			onFiles.dispatch(result);

		return result;
	}

	public static function pending(?extensions:Array<String>):Array<IncomingFile>
		return [for (file in files) if (extensions == null || hasExtension(file, extensions)) file];

	public static function consume(?extensions:Array<String>):Array<IncomingFile> {
		var taken = pending(extensions);
		for (file in taken)
			files.remove(file);
		return taken;
	}

	public static function pendingLinks():Array<String>
		return links.copy();

	public static function consumeLinks(?scheme:String):Array<String> {
		var taken = [for (link in links) if (scheme == null || link.toLowerCase().startsWith(scheme.toLowerCase() + ":")) link];
		for (link in taken)
			links.remove(link);
		return taken;
	}

	public static function consumeTexts():Array<String> {
		var taken = texts;
		texts = [];
		return taken;
	}

	public static function clear():Void {
		files = [];
		links = [];
		texts = [];
	}

	public static function forget():Void {
		clear();
		seen.clear();
	}

	public static function hasExtension(file:IncomingFile, extensions:Array<String>):Bool {
		for (ext in extensions)
			if (file.extension == normalizeExtension(ext))
				return true;
		return false;
	}

	public static function isZip(file:IncomingFile):Bool {
		if (file.extension == "zip")
			return true;
		var mime = file.mimeType != null ? file.mimeType.toLowerCase() : "";
		return mime == "application/zip" || mime == "application/x-zip-compressed" || mime == "application/x-zip";
	}

	public static function copyTo(file:IncomingFile, folder:String, ?name:String):Null<String> {
		var target = folder;
		if (!target.endsWith("/"))
			target += "/";
		target += sanitize(name != null ? name : file.name);

		#if sys
		try {
			if (!sys.FileSystem.exists(folder))
				sys.FileSystem.createDirectory(folder);
		} catch (e:Dynamic) {
			return null;
		}
		#end

		if (file.uri.startsWith("file://") || file.uri.startsWith("/")) {
			#if sys
			try {
				sys.io.File.copy(localPath(file.uri), target);
				return target;
			} catch (e:Dynamic) {
				return null;
			}
			#else
			return null;
			#end
		}

		return FileManager.copyUriToFile(file.uri, target) ? target : null;
	}

	public static function describe(uri:String, action:String = "android.intent.action.VIEW", fromLaunch:Bool = false, ?type:String):IncomingFile {
		var name = "";
		var mime = type != null ? type : "";
		var size = -1.0;

		if (uri.startsWith("file://") || uri.startsWith("/")) {
			var path = localPath(uri);
			name = path.substr(path.lastIndexOf("/") + 1);
			#if sys
			try {
				size = sys.FileSystem.stat(path).size;
			} catch (e:Dynamic) {}
			#end
		} else {
			var info = FileManager.getUriInfo(uri);
			if (info != null) {
				if (info.name != null)
					name = info.name;
				if (info.mimeType != null && info.mimeType.length > 0)
					mime = info.mimeType;
				size = info.size;
			}
		}

		if (name.length == 0) {
			var clean = uri.split("?")[0];
			name = StringTools.urlDecode(clean.substr(clean.lastIndexOf("/") + 1));
			if (name.indexOf(":") >= 0)
				name = name.substr(name.lastIndexOf(":") + 1);
			if (name.length == 0)
				name = "file";
		}

		return {
			uri: uri,
			name: name,
			extension: extensionOf(name),
			mimeType: mime,
			size: size,
			action: action,
			fromLaunch: fromLaunch
		};
	}

	public static function extensionOf(name:String):String {
		var dot = name.lastIndexOf(".");
		return dot < 0 ? "" : name.substr(dot + 1).toLowerCase();
	}

	private static function extractText(intent:IntentData):Null<String> {
		if (intent.extras == null || intent.action == "android.intent.action.VIEW")
			return null;
		var value:Dynamic = Reflect.field(intent.extras, "android.intent.extra.TEXT");
		if (value == null || !Std.isOfType(value, String))
			return null;
		var text:String = value;
		return text.trim().length > 0 ? text : null;
	}

	private static function isFileUri(uri:String):Bool {
		var lower = uri.toLowerCase();
		return lower.startsWith("content:") || lower.startsWith("file:") || lower.startsWith("/");
	}

	private static function localPath(uri:String):String
		return uri.startsWith("file://") ? StringTools.urlDecode(uri.substr(7)) : uri;

	private static function normalizeExtension(ext:String):String {
		var lower = ext.toLowerCase();
		return lower.startsWith(".") ? lower.substr(1) : lower;
	}

	private static function sanitize(name:String):String {
		var result = new StringBuf();
		for (i in 0...name.length) {
			var c = name.charAt(i);
			result.add(c == "/" || c == "\\" || c == ":" || c == "*" || c == "?" || c == "\"" || c == "<" || c == ">" || c == "|" ? "_" : c);
		}
		var out = result.toString().trim();
		return out.length == 0 || out == "." || out == ".." ? "file" : out;
	}
}
