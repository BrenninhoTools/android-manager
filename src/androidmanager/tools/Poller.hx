package androidmanager.tools;

import haxe.Timer;

class Poller {
	private static inline final INTERVAL_MS:Int = 16;

	private static var tasks:Array<Void->Bool> = [];
	private static var timer:Null<Timer> = null;

	public static function add(task:Void->Bool):Void {
		if (task == null)
			return;

		tasks.push(task);

		if (timer != null)
			return;

		timer = new Timer(INTERVAL_MS);
		timer.run = update;
	}

	private static function update():Void {
		for (task in tasks.copy()) {
			var done:Bool = true;
			try {
				done = task();
			} catch (e:Dynamic) {
				done = true;
			}

			if (done)
				tasks.remove(task);
		}

		if (tasks.length == 0 && timer != null) {
			timer.stop();
			timer = null;
		}
	}
}
