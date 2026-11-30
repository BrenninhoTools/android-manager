package androidmanager.media;

import androidmanager.tools.Poller;
#if android
import androidmanager.jni.JNICache;
#end
import lime.app.Event;

enum abstract MediaAction(Int) from Int to Int {
	var PLAY_PAUSE = 1;
	var NEXT = 2;
	var PREVIOUS = 4;
	var SEEK = 8;
	var STOP = 16;
	var SKIP = 32;
	var ALL = 63;
	var DEFAULT = 31;

	@:op(A | B) static function or(a:MediaAction, b:MediaAction):MediaAction;
}

typedef MediaEvent = {
	var type:String;
	var value:Float;
	var time:Float;
}

typedef MediaInfo = {
	var title:String;
	var artist:String;
	var album:String;
	var duration:Float;
	@:optional var artwork:String;
}

class MediaSession {
	private static inline final CLASS:String = "androidmanager/MediaControls";

	public static var onPlay(default, null):Event<Void->Void> = new Event<Void->Void>();
	public static var onPause(default, null):Event<Void->Void> = new Event<Void->Void>();
	public static var onNext(default, null):Event<Void->Void> = new Event<Void->Void>();
	public static var onPrevious(default, null):Event<Void->Void> = new Event<Void->Void>();
	public static var onStop(default, null):Event<Void->Void> = new Event<Void->Void>();
	public static var onSeek(default, null):Event<Float->Void> = new Event<Float->Void>();
	public static var onForward(default, null):Event<Float->Void> = new Event<Float->Void>();
	public static var onRewind(default, null):Event<Float->Void> = new Event<Float->Void>();
	public static var onDismiss(default, null):Event<Void->Void> = new Event<Void->Void>();
	public static var onEvent(default, null):Event<MediaEvent->Void> = new Event<MediaEvent->Void>();

	public static var active(default, null):Bool = false;
	public static var playing(default, null):Bool = false;
	public static var position(default, null):Float = 0;
	public static var info(default, null):Null<MediaInfo> = null;
	public static var notificationVisible(get, never):Bool;

	private static var polling:Bool = false;

	public static function start(channelName:String = "Media", showNotification:Bool = true):Bool {
		active = invoke("start", "(Ljava/lang/String;)Z", [channelName], false);

		if (active) {
			if (showNotification)
				show();

			if (!polling) {
				polling = true;
				Poller.add(function():Bool {
					if (!active) {
						polling = false;
						return true;
					}
					poll();
					return false;
				});
			}
		}

		return active;
	}

	public static function stop():Void {
		active = false;
		playing = false;
		invoke("stop", "()V", []);
	}

	public static function setInfo(title:String, artist:String = "", album:String = "", duration:Float = -1, ?artwork:String):Void {
		info = {
			title: title,
			artist: artist,
			album: album,
			duration: duration,
			artwork: artwork
		};
		invoke("setMetadata", "(Ljava/lang/String;Ljava/lang/String;Ljava/lang/String;DLjava/lang/String;)V", [title, artist, album, duration, artwork != null ? artwork : ""]);
	}

	public static function setPlaying(value:Bool, ?positionMs:Float, speed:Float = 1):Void {
		playing = value;
		if (positionMs != null)
			position = positionMs;
		invoke("setPlaybackState", "(ZDF)V", [playing, position, speed]);
	}

	public static function setPosition(positionMs:Float, speed:Float = 1):Void {
		position = positionMs;
		invoke("setPlaybackState", "(ZDF)V", [playing, position, speed]);
	}

	public static function setActions(actions:MediaAction, skipSeconds:Int = 10):Void
		invoke("setActions", "(II)V", [actions, skipSeconds]);

	public static function show():Void
		invoke("showNotification", "(Z)V", [true]);

	public static function hide():Void
		invoke("showNotification", "(Z)V", [false]);

	public static function poll():Void {
		final content:Null<String> = invoke("pollEvents", "()Ljava/lang/String;", [], "");
		if (content == null || content.length == 0)
			return;

		var events:Array<MediaEvent> = [];
		try {
			events = haxe.Json.parse(content);
		} catch (e:Dynamic) {
			return;
		}

		for (event in events) {
			switch (event.type) {
				case "play":
					onPlay.dispatch();
				case "pause":
					onPause.dispatch();
				case "next":
					onNext.dispatch();
				case "previous":
					onPrevious.dispatch();
				case "stop":
					onStop.dispatch();
				case "seek":
					position = event.value;
					onSeek.dispatch(event.value);
				case "forward":
					onForward.dispatch(event.value);
				case "rewind":
					onRewind.dispatch(event.value);
				case "dismiss":
					onDismiss.dispatch();
			}
			onEvent.dispatch(event);
		}
	}

	private static function get_notificationVisible():Bool
		return invoke("isNotificationVisible", "()Z", [], false);

	private static function invoke(method:String, signature:String, args:Array<Dynamic>, ?fallback:Dynamic):Dynamic {
		#if android
		return JNICache.call(CLASS, method, signature, args, fallback);
		#else
		return fallback;
		#end
	}
}
