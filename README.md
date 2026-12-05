## Android Manager

![RepoSize](https://img.shields.io/github/repo-size/MultiSliceCrew/android-manager
) ![Discord](https://img.shields.io/discord/1518622560214978620?logo=discord&color=blue)
 ![Licença MIT](https://img.shields.io/badge/license-MIT-green)

![Android-Manager](https://raw.githubusercontent.com/MultiSliceCrew/android-manager/refs/heads/main/docs/logo.png)

A [Haxe](https://haxe.org/)/[Lime](https://lime.openfl.org/) extension for android devices

## Installation

1. You can download the latest version of Android-Manager using haxelib install
   ```bash
   haxelib install android-manager
   ```

   Or you can download it from Github and use the current changes (which may be EXPERIMENTAL)
   ```bash
   haxelib git android-manager https://github.com/MultiSliceCrew/android-manager
   ```

2. Then, you'll need to add this code to your project's project.xml file
   ```xml
   <haxelib name="android-manager" if="android"/>
   ```

Great, now you can use the library!

## Modules

| Module | What it does |
| --- | --- |
| `androidmanager.callback.Callback` | Typed events: `onActivityResult`, `onRequestPermissionsResult`, `onPause`, `onResume`, `onBackPressed`, `onTrimMemory`, `onNewIntent`... |
| `androidmanager.tools.PermissionUtils` | Runtime permissions with result callbacks, all files access, overlays, write settings, install packages |
| `androidmanager.tools.Lifecycle` | `addOnExit`, `addOnResume`, `addOnDestroy` |
| `androidmanager.os.Device` | Root/emulator/tablet/TV/Chromebook/DeX detection, memory, storage, display and thermal info |
| `androidmanager.view.Window` | Secure mode, keep screen on, immersive, cutout, orientation, brightness, refresh rate |
| `androidmanager.os.Tablet` | Form factor (phone, tablet, foldable, desktop, TV), window size classes, physical screen size, millimeter conversion, fold posture and hinge angle, change events |
| `androidmanager.view.Input` | Touch timings and slop, unbuffered touch, input device list, physical keyboard, mouse, stylus and gamepad detection, hiding the mouse pointer |
| `androidmanager.app.Application` | App info, open URLs, share, launch packages, custom intents, restart, exit |
| `androidmanager.app.Notification` | Channels, notifications with progress, permission request |
| `androidmanager.media.AudioManager` | Stream volume, audio focus events, headphones and output devices |
| `androidmanager.os.Vibrator` | Vibration patterns, amplitudes, predefined effects, haptic feedback |
| `androidmanager.hardware.Sensors` | Accelerometer, gyroscope, magnetometer, light, proximity, pressure, gravity, rotation vector and step sensors, device orientation, shake detection, sensor list |
| `androidmanager.hardware.Flashlight` | Torch on and off with strength levels on Android 13+ |
| `androidmanager.hardware.HardwareKeys` | Capture or watch physical keys (volume, camera, media, gamepad buttons...), key events and volume steps for a custom volume bar |
| `androidmanager.hardware.Gamepad` | Connected controllers, connect and disconnect events, battery, rumble with dual motors, RGB and player lights |
| `androidmanager.media.TextToSpeech` | Speak text with language, pitch and rate, finished events |
| `androidmanager.os.SystemMonitor` | Live CPU usage, per core frequencies, clusters and governors, CPU, GPU and skin temperatures, thermal zones, app and system memory, process, kernel and GPU info |
| `androidmanager.os.Shell` | Run shell commands sync or async with timeouts and stdin, root detection and root commands, system properties and environment |
| `androidmanager.location.Location` | GPS and network location with live updates, one shot current location, geocoding and reverse geocoding, distance and bearing |
| `androidmanager.media.SpeechRecognizer` | Speech to text with partial results, confidence, on device recognition, volume level and errors |
| `androidmanager.app.Scheduler` | Local notifications scheduled for a date, a delay or every day, kept after reboots, with exact alarms and payloads |
| `androidmanager.app.Packages` | Installed apps, package info, icons, signatures, default apps, install APKs and uninstall packages |
| `androidmanager.os.Accessibility` | Screen reader, font scale, bold text, reduce motion, animation scales, high contrast text, color inversion and correction, recommended timeouts, announcements |
| `androidmanager.os.LocaleInfo` | Language, country, preferred languages, 24 hour clock, right to left, currency, time zone offset and per app language on Android 13+ |
| `androidmanager.security.SecureStorage` | Key/value storage encrypted with AES-GCM using a key kept in the Android Keystore |
| `androidmanager.app.Shortcuts` | Launcher shortcuts that open the game with an id, pinned shortcuts and launch events |
| `androidmanager.net.Downloader` | Background downloads with progress, custom headers, redirects, resume and cancel |
| `androidmanager.security.Biometrics` | Fingerprint and face authentication with device credential fallback, biometric status, lock screen and screen state |
| `androidmanager.content.FileManager` | File/folder pickers (SAF), copy between URIs and paths, list and import folders |
| `androidmanager.content.Interface` | Toasts, alerts, confirm, input, list, single/multi choice and progress dialogs |
| `androidmanager.content.Clipboard` | Read and write the clipboard |
| `androidmanager.net.Network` | Connection status, type, metered and change events |
| `androidmanager.games.PlayGames` | Google Play Games v2: sign in, player info and avatar, achievements, leaderboards, events, saved games |
| `androidmanager.content.Storage` | Volumes, SD card, space, game folder picker, public folders (Downloads, Documents...), async copy, move, delete, zip and unzip |
| `androidmanager.content.Assets` | Read, list and extract files from the APK assets, with multithreaded batch copies, progress and failed file reports |
| `androidmanager.content.Share` | Share files, multiple files and text, target specific apps and know which app was chosen |
| `androidmanager.content.IncomingFiles` | Files opened with or shared to the app, from the launch intent and later intents |
| `androidmanager.view.Screenshot` | Screenshots to file, gallery, base64 or `Image`, crop, scale, share and screenshot detection |
| `androidmanager.provider.Settings` | Read system/secure/global settings and open settings screens |
| `androidmanager.os.CrashReporter` | Crash reports for Java exceptions and Haxe critical errors with breadcrumbs, custom keys and state, why the app last closed (crash, native crash, ANR, low memory...) with ANR traces on Android 11+, logcat and Android logging |
| `androidmanager.media.MediaSession` | Lock screen, notification, Bluetooth and headset media controls with title, artist, album, artwork, position and play, pause, next, previous, seek and skip events |
| `androidmanager.app.Task` | Name and color shown in the recent apps screen, closing the game and removing it from recents, recreating the activity |
| `androidmanager.os.StorageUsage` | How much space the app, its data and its cache use, free space, folder sizes and clearing the cache |
| `androidmanager.view.ScreenRecording` | Know when the screen starts or stops being recorded on Android 15+ |
| `androidmanager.media.AudioRecorder` | Record the microphone to AAC, Opus or AMR files with pause, level meter and a time limit |
| `androidmanager.media.MediaPicker` | Pick photos, videos or audio with the system Photo Picker, and take photos or videos with the camera app |
| `androidmanager.app.PlayStore` | In-app reviews and in-app updates (flexible and immediate) from Google Play, with download progress |
| `androidmanager.os.Build`, `androidmanager.os.Environment`, `androidmanager.content.Context`, `androidmanager.battery.Battery` | Build info, directories (with `getFilesDir`, `getObbDir`, `getCacheDir` and `getExternalFilesDir` like extension-androidtools), logcat and battery |

## Java API

android-manager ships its own Java API in the `androidmanager` package, so other Lime extensions or custom Java code can use it directly.

```java
import androidmanager.AndroidManager;
import androidmanager.BuildInfo;
import androidmanager.Tools;

AndroidManager.addListener(new AndroidManager.Listener() {
    @Override
    public void onLifecycle(String state) {
        AndroidManager.d("State: " + state);
    }

    @Override
    public boolean onBackPressed() {
        return false;
    }
});

if (AndroidManager.isAtLeast(33) && !Tools.isChromebook())
    Tools.makeToast(BuildInfo.getModel(), Tools.LENGTH_SHORT);
```

| Class | What it does |
| --- | --- |
| `AndroidManager` | Version, activity and context, UI thread and background helpers, logging, info JSON and `Listener` events |
| `BuildInfo` | Every `Build` and `Build.VERSION` value with API level guards, plus `toJson()` |
| `EnvironmentManager` | Standard directories and storage state, safe on every API level |
| `Tools` | Device checks, window, launch, URL and toast helpers |

## Google Play Games

Play Games Services v2 is optional. Enable it by setting your Play Games app ID before including the library:

```xml
<set name="PLAY_GAMES_APP_ID" value="123456789012" />
<config:android minimum-sdk-version="23" />
<haxelib name="android-manager" />
```

Optionally pin the SDK version with `<set name="PLAY_GAMES_VERSION" value="22.1.0" />`.

### Connection modes

| `PLAY_GAMES_SIGN_IN` | Behavior at startup |
| --- | --- |
| `auto` (default) | Checks the silent sign in, and if the player is not signed in shows the sign in prompt automatically |
| `silent` | Only checks the silent sign in, never shows a prompt |
| `manual` | Does nothing until you call `PlayGames.connect()` |

```xml
<set name="PLAY_GAMES_SIGN_IN" value="auto" />
<set name="PLAY_GAMES_AUTO_PROMPTS" value="1" />
```

If the player cancels the automatic prompt, it is not shown again on the next launches (`PlayGames.rememberDecline`), but `PlayGames.connect()` always works and clears that. The connection is checked again silently every time the game comes back from the background (`PlayGames.checkOnResume`).

```haxe
PlayGames.onStateChange.add(function(state, error) {
	switch (state) {
		case CONNECTED: signInButton.visible = false;
		case FAILED | DISCONNECTED: signInButton.visible = true;
		default:
	}
});

signInButton.onClick = function() PlayGames.connect();
```

```haxe
PlayGames.init(function(signedIn) {
	if (!signedIn)
		PlayGames.signIn();
});

PlayGames.onSignInChanged.add(function(signedIn) {
	if (signedIn)
		PlayGames.getCurrentPlayer(function(player, ?error) Interface.showToast("Hi, " + player.displayName));
});

PlayGames.unlockAchievement("CgkI...");
PlayGames.submitScore("CgkI...", 15000);
PlayGames.showLeaderboard("CgkI...");
PlayGames.saveGame("slot1", Json.stringify(save), "Week 3");
PlayGames.loadGame("slot1", function(data, ?error) if (data != null) save = Json.parse(data));
```

## Battery

```haxe
Battery.onChange.add(function(info) {
	batteryText.text = info.level + "% " + info.chargeType + " " + info.temperature + "C " + info.powerWatts + "W";
});
Battery.onPowerConnected.add(function(connected) Interface.makeToast(connected ? "Charging" : "Unplugged"));
Battery.onThermalChange.add(function(status) if (status >= Severe) FlxG.updateFramerate = 30);
Battery.addLevelAlert(15, function(level) Interface.showToast("Battery at " + level + "%"));
Battery.startListening();

var health = Battery.getHealthPercent();
var cycles = Battery.getCycleCount();
```

`getDetails()` returns level with decimals, status, health, charge type, temperature, voltage, current (now and average), power in watts, charge and energy counters, design and estimated capacity, cycle count (Android 14+), time to full, time to empty (Android 12+), thermal status, power save and doze state.

## Window

```haxe
Window.immersive = true;
Window.setHighRefreshRate(true);
Window.setLayoutInCutout(true);

Window.onResize.add(function(width, height) resizeGame(width, height));
Window.onKeyboardChange.add(function(visible, height) moveTextField(visible ? height : 0));
Window.onFocusChange.add(function(focused) if (!focused) pauseGame());
Window.startListening();

var safe = Window.getSafeArea();
Window.captureScreen(Context.getExternalFilesDir() + "/screenshot.png", function(path, ?error) {});
```

Immersive mode is reapplied automatically when the window regains focus (`Window.autoReapplyImmersive`).

## Tablets and foldables

```haxe
Tablet.onChange.add(function(info) layoutFor(info.widthClass, info.diagonalInches));
Tablet.onPostureChange.add(function(posture, angle) if (posture == HALF_OPENED) useTabletopLayout());
Tablet.onKeyboardChange.add(function(connected) showTouchControls(!connected));
Tablet.startListening();

if (Tablet.tablet || Tablet.isAtLeast(EXPANDED))
	useWideLayout();

var buttonSize = Tablet.millimetersToPixels(12);

Input.setPointerVisible(false);
for (device in Input.getExternalDevices())
	showDevice(device.name, device.types);
```

`Tablet.formFactor` is one of `phone`, `tablet`, `foldable`, `desktop` (Chromebook, Samsung DeX and PC mode), `tv`, `watch` and `automotive`. Width classes follow the Material window size classes (`compact` under 600dp, `medium` under 840dp, `expanded` under 1200dp, `large` under 1600dp, `extra_large` above). `millimetersToPixels` uses the real panel density, so controls keep the same physical size on phones and tablets. Posture and hinge angle need a foldable with a hinge sensor (Android 11+), and the events fire on fold, unfold, multi-window resize, rotation and keyboard changes.

## Audio

```haxe
AudioManager.autoHandle(
	function() FlxG.sound.pause(),
	function() FlxG.sound.resume(),
	function(volume) FlxG.sound.volume = volume
);

AudioManager.onVolumeChange.add(function(stream, volume, max) volumeBar.value = volume / max);
AudioManager.onDeviceConnected.add(function(device) Interface.makeToast(device.name + " connected"));
AudioManager.onHeadphonesChange.add(function(connected) useHeadphoneMix(connected));

var info = AudioManager.info;
var latency = AudioManager.outputLatency;
```

`autoHandle` requests audio focus, makes the volume buttons control the game volume, pauses on focus loss, calls and when headphones are unplugged, resumes after transient losses and ducks the volume when another app plays a short sound.

## Screenshot

```haxe
Screenshot.capture();
Screenshot.capture(Context.getExternalFilesDir() + "/shot.jpg", {quality: 90, maxSize: 1280, sound: true});
Screenshot.saveToGallery({album: "My Game"}, function(uri, ?error) {});
Screenshot.share({maxSize: 1280}, {text: "My new high score!"});
Screenshot.shareTo(WHATSAPP, "Look at this");
Screenshot.captureImage({scale: 0.25}, function(image, ?error) if (image != null) preview.pixels = BitmapData.fromImage(image));

Screenshot.onUserScreenshot.add(function() Interface.makeToast("Screenshot detected"));
Screenshot.startDetection();
Screenshot.blocked = true;
```

Options: `format` (png, jpg, webp), `quality`, `scale`, `maxSize`, crop with `x`, `y`, `width` and `height`, `gallery`, `album`, `fileName`, `base64`, `sound` and `delay` in milliseconds. Detecting screenshots taken by the player requires Android 14+.

## Storage

```haxe
var dir = Storage.getGameDirectory("MyGame");
var mods = Storage.getPath(MEDIA, "mods");
var space = Storage.getSpace(dir);
Interface.makeToast(Storage.formatBytes(space.available) + " free");

var card = Storage.sdCard;
Storage.requestAccess(true, function(granted) if (granted) loadFrom(Storage.getPath(ROOT, ".MyGame")));

Storage.unzip(downloadedZip, mods, true, {
	onProgress: function(done, total, current) bar.value = done / total,
	onComplete: function(success, result) if (success) reloadMods()
});

Storage.zip(dir + "/saves", Storage.getPath(CACHE, "backup.zip"), {
	onComplete: function(success, path) if (success) Storage.saveToDownloads(path, "MyGame")
});
```

`getGameDirectory` picks the first writable folder between `/storage/emulated/0/.<name>` (only with `preferRoot` and all files access), `Android/media/<package>`, `Android/data/<package>/files` and the internal files folder. Locations: `INTERNAL`, `CACHE`, `EXTERNAL`, `EXTERNAL_CACHE`, `MEDIA`, `OBB`, `ROOT`. `saveToPublic` writes to Downloads, Documents, Pictures, Music, Movies or DCIM through MediaStore, without permissions on Android 10+. Async tasks: `copy`, `move`, `delete`, `zip`, `unzip`, `getSizeAsync`.

## Share

```haxe
Share.file(Storage.getPath(CACHE, "backup.zip"), {title: "Send backup"});
Share.files([chartPath, songPath], {target: DISCORD, text: "New chart"});
Share.text("Play my mod!", {target: WHATSAPP});
Share.onShared.add(function(app) Interface.makeToast("Shared with " + app));
```

Any file inside the app folders, `Android/media` or the shared storage can be shared. The extension includes its own read only content provider, so no `FileProvider` setup is needed. If the target app is not installed, the system share sheet opens instead, and the callback tells which app the player picked.

## Sensors, flashlight, speech and biometrics

```haxe
Sensors.start(ROTATION_VECTOR);
Sensors.enableShakeDetection();
Sensors.onShake.add(force -> trace("Shake " + force));

var orientation = Sensors.getOrientation();
var light:Float = Sensors.getValue(LIGHT);

Flashlight.setLevel(0.5);

TextToSpeech.language = "pt-BR";
TextToSpeech.speak("Boa sorte!");

if (Biometrics.available)
	Biometrics.authenticate({title: "Unlock your save", allowDeviceCredential: true}, result -> {
		if (result.success)
			Toast.makeText("Unlocked", Toast.LENGTH_SHORT);
	});
```

Sensors pause on their own when the app goes to the background and come back when it returns. Values are read when you ask for them, so call `start` once and read every frame. `STEP_COUNTER` and `STEP_DETECTOR` need the `ACTIVITY_RECOGNITION` permission on Android 10+.

## System monitor and shell

```haxe
SystemMonitor.start(500);
SystemMonitor.onUpdate.add(sample -> {
	fpsText.text = 'CPU ${sample.cpuUsage}% | ${sample.cpuTemperature} C | ${sample.rss} MB';
});

var cpu = SystemMonitor.getCpuInfo();
var gpu = SystemMonitor.getGpuInfo();

var result = Shell.exec("ls " + Context.getFilesDir());
Shell.execAsync("pm list features", result -> Interface.makeToast(result.output));

if (Shell.suAvailable)
	Shell.requestRoot(granted -> {
		if (granted)
			Shell.execRoot("cat /proc/cpuinfo", result -> Interface.makeToast(result.output));
	});

var model:String = Shell.getProp("ro.product.model");
```

The monitor samples on a background thread, pauses when the app goes to the background and resumes when it returns. Some devices block thermal zones and CPU frequencies, in that case the temperatures are `-1` and the frequencies are `0`.

## Location

Add `<set name="ANDROID_MANAGER_LOCATION" />` to your project.xml to add the location permissions.

```haxe
Location.requestPermission(true, granted -> {
	if (!granted)
		return;

	Location.getCurrent(data -> {
		if (data != null)
			Location.reverseGeocode(data.latitude, data.longitude, addresses -> {
				if (addresses.length > 0)
					Interface.makeToast(addresses[0].city);
			});
	});
});

Location.start({interval: 2000, highAccuracy: true});
Location.onUpdate.add(data -> player.setPosition(data.latitude, data.longitude));
```

Live updates pause in the background and come back on resume. `getCurrent` uses a recent cached location when one exists.

## Speech recognition

Add `<set name="ANDROID_MANAGER_MICROPHONE" />` to your project.xml to add the `RECORD_AUDIO` permission.

```haxe
SpeechRecognizer.onPartial.add(text -> subtitle.text = text);
SpeechRecognizer.onResults.add(results -> runCommand(results[0].text));
SpeechRecognizer.onError.add(error -> Interface.makeToast("Error " + error));
SpeechRecognizer.start({language: "pt-BR", preferOffline: true});

SpeechRecognizer.listen(text -> answer.text = text == null ? "" : text);
```

The permission is requested on the first `start`. `volume` gives the microphone level while listening.

## Scheduled notifications

```haxe
Notification.requestPermission();

Scheduler.scheduleIn(1, "Energy full", "Come back and play!", 2 * Scheduler.HOUR);
Scheduler.scheduleDaily(2, "Daily reward", "Your reward is waiting", 18, 30, {payload: "daily"});
Scheduler.schedule(3, "Event", "The event started", new Date(2026, 11, 25, 9, 0, 0), {exact: true});

if (Scheduler.launchPayload == "daily")
	openRewards();
```

Notifications are stored and scheduled again after reboots, app updates and time changes. Exact alarms need `<set name="ANDROID_MANAGER_EXACT_ALARMS" />` and, on Android 12+, `Scheduler.requestExactPermission`. Without them the system may deliver a bit later to save battery.

## Packages

```haxe
for (app in Packages.getLaunchableApps())
	list.add(app.name, Packages.saveIcon(app.packageName, 96));

var browser = Packages.getDefaultApp(BROWSER);
var signature = Packages.getSignatures()[0];

Packages.installApk(Context.getExternalFilesDir() + "/update.apk", installed -> {});
```

Installing and uninstalling need `<set name="ANDROID_MANAGER_INSTALL_PACKAGES" />`.

## Game screenshots

```haxe
Screenshot.captureGame({album: "MyGame", sound: true, maxSize: 1920}, (result, ?error) -> {
	if (result != null)
		Interface.showToast("Saved to the gallery");
});

Screenshot.captureGame({share: true, shareTitle: "Share screenshot"});
```

`captureGame()` reads the window from the GPU, so shaders and camera filters show up in the picture. The PNG is encoded on a background thread and the callback runs on the game thread.

## Accessibility, locale, secure storage, shortcuts and downloads

```haxe
if (Accessibility.reduceMotion)
	camera.shakeEnabled = false;

var scale = Accessibility.fontScale;
Accessibility.announce("Song cleared");

var tag = LocaleInfo.languageTag;
LocaleInfo.appLanguages = "pt-BR";

SecureStorage.set("token", token);
var saved = SecureStorage.get("token");

Shortcuts.add("freeplay", "Freeplay");
Shortcuts.onLaunch.add(id -> if (id == "freeplay") openFreeplay());
Shortcuts.listen();

Downloader.download("https://example.com/mod.zip", "mods/mod.zip", {
	resume: true,
	onProgress: (loaded, total) -> bar.value = total > 0 ? loaded / total : 0,
	onComplete: path -> Storage.unzip(path, "mods"),
	onError: error -> Interface.toast(error)
});
```

Relative download paths are saved inside the app files folder.

## Hardware keys and gamepads

```haxe
HardwareKeys.volumeKeysCaptured = true;
HardwareKeys.onVolumeStep.add(steps -> FlxG.sound.changeVolume(0.1 * steps));
HardwareKeys.onMute.add(() -> FlxG.sound.toggleMuted());

HardwareKeys.capture(CAMERA);
HardwareKeys.onKeyDown.add(event -> if (event.code == CAMERA) takeScreenshot());

Gamepad.startListening();
Gamepad.onConnect.add(pad -> {
	Gamepad.setPlayerLight(pad.id, 1);
	Gamepad.vibrateDual(pad.id, 150, 1, 0.4);
});
Gamepad.onDisconnect.add(pad -> pauseGame());

for (pad in Gamepad.list())
	trace(pad.name + " " + pad.battery.level + "%");
```

Captured keys never reach the system, so capturing the volume keys hides the Android volume panel. Watched keys are reported and still work normally. Battery needs Android 12+, lights need Android 13+.

## Crash reports, media controls and Play Store

```haxe
CrashReporter.install();
CrashReporter.setKey("song", "bopeebo");
CrashReporter.setState("PlayState");
CrashReporter.breadcrumb("Opened freeplay");

if (CrashReporter.hasReports)
	showCrashScreen(CrashReporter.formatReport(CrashReporter.last()));
if (CrashReporter.killedForMemoryLastTime())
	lowerQuality();

MediaSession.start("Music");
MediaSession.setInfo("Bopeebo", "Kawai Sprite", "Week 1", FlxG.sound.music.length, "/path/cover.png");
MediaSession.setPlaying(true, FlxG.sound.music.time);
MediaSession.onPause.add(() -> FlxG.sound.music.pause());
MediaSession.onSeek.add(ms -> FlxG.sound.music.time = ms);

PlayStore.requestReview();
PlayStore.updateIfAvailable();
```

`CrashReporter` keeps the last 20 reports in the app files folder. Exit reasons and traces need Android 11+. `MediaSession` shows a media notification, so on Android 13+ ask for the notification permission first. `PlayStore` needs `<set name="ANDROID_MANAGER_PLAY_STORE" />` and an app installed from Google Play; the library versions can be changed with `SET_PLAY_REVIEW_VERSION` and `SET_PLAY_UPDATE_VERSION`.

## Recents, storage and screen recording

```haxe
Task.setRecents("MultiSlice", 0xFF7B2CBF);

var usage = StorageUsage.stats();
Interface.showToast("Cache: " + StorageUsage.format(usage.cacheBytes));
var freed:Float = StorageUsage.clearCache();

ScreenRecording.onChange.add(recording -> hideSecrets(recording));
ScreenRecording.start();
```

`Task.close()` finishes the game and removes it from the recent apps screen without killing the process first; use `Application.exit()` to end the process. `StorageUsage` reads the exact numbers from the system on Android 8+ and walks the app folders on older versions. `ScreenRecording` needs Android 15+ and the `DETECT_SCREEN_RECORDING` permission, which the extension adds.

## Recording and media

```haxe
AudioRecorder.start(Context.internalFilesDir + "/take.m4a", {format: AAC, maxDuration: 30000}, started -> trace(started));
var meter:Float = AudioRecorder.level;
var file:Null<String> = AudioRecorder.stop();

MediaPicker.pickToFile(Context.internalFilesDir + "/avatar.png", path -> if (path != null) loadAvatar(path));
MediaPicker.pick(uris -> addToGallery(uris), IMAGE, 10);
MediaPicker.capturePhoto(Context.cacheDir + "/photo.jpg", saved -> if (saved) showPhoto());
```

`AudioRecorder` needs `<haxedef name="ANDROID_MANAGER_MICROPHONE" />` so the manifest asks for `RECORD_AUDIO`, and asks for the permission by itself before recording. `MediaPicker` uses the Photo Picker on Android 11+ when the system has it and the file picker otherwise, so it needs no storage permission. Photos and videos from the camera must be saved inside the app's own folders.

## Incoming files

```haxe
IncomingFiles.onFiles.add(files -> for (file in IncomingFiles.consume(["zip"])) importMod(IncomingFiles.copyTo(file, Context.cacheDir + "/incoming")));
IncomingFiles.start();
```

`start()` reads the launch intent and listens for new ones, so files that opened the game are not lost. Add intent filters for VIEW or SEND with the mime types you want in the project, the library does not declare them.

## Example

```haxe
PermissionUtils.requestPermissions([Permission.READ_MEDIA_AUDIO], function(result) {
	if (result.denied.length > 0)
		Interface.showToast("Permission denied");
});

FileManager.pickDirectory(function(uri) {
	if (uri != null)
		FileManager.copyDirectoryAsync(uri, Context.getExternalFilesDir() + "/mods", function(count, error) {
			Interface.showToast(count + " files imported");
		});
});

Window.immersive = true;
Callback.interceptBackButton = true;
Callback.onBackPressed.add(function() Interface.showConfirm("Exit", "Close the game?", "Yes", "No", Application.exit));
```

The extension adds the `ACCESS_NETWORK_STATE`, `VIBRATE` and `RECEIVE_BOOT_COMPLETED` permissions automatically. Define `ANDROID_MANAGER_NO_PERMISSIONS` to disable that. Notifications on Android 13+ require `POST_NOTIFICATIONS` in your project.xml.

Callbacks coming from Java are delivered on the Haxe main thread when using Lime 8 or newer.

## License
Android-Manager is free and anyone can use it, for more information, check [LICENSE](LICENSE.md)

## Migrating from extension-androidtools

| extension-androidtools | android-manager |
| --- | --- |
| `extension.androidtools.content.Context.getFilesDir()` | `androidmanager.content.Context.getFilesDir()` |
| `extension.androidtools.content.Context.getExternalFilesDir()` | `androidmanager.content.Context.getExternalFilesDir()` |
| `extension.androidtools.content.Context.getObbDir()` | `androidmanager.content.Context.getObbDir()` |
| `extension.androidtools.content.Context.getCacheDir()` | `androidmanager.content.Context.getCacheDir()` |
| `extension.androidtools.os.Build` / `Build.VERSION` / `Build.VERSION_CODES` | `androidmanager.os.Build` / `Build.VERSION` / `Build.VERSION_CODES` |
| `extension.androidtools.Tools.isTablet()` | `androidmanager.Tools.isTablet()` or `androidmanager.os.Device.tablet` |
| `extension.androidtools.Tools.isChromebook()` | `androidmanager.Tools.isChromebook()` or `androidmanager.os.Device.chromebook` |
| `extension.androidtools.Tools.isRooted()` | `androidmanager.Tools.isRooted()` or `androidmanager.os.Device.rooted` |
| `extension.androidtools.widget.Toast.makeText(text, Toast.LENGTH_SHORT)` | `androidmanager.widget.Toast.makeText(text, Toast.LENGTH_SHORT)` |
| `extension.androidtools.os.Environment.getExternalStorageDirectory()` | `androidmanager.os.Environment.getExternalStorageDirectory()` |
| `extension.androidtools.Permissions.requestPermissions(...)` | `androidmanager.tools.PermissionUtils.requestPermissions(...)` |
| `extension.androidtools.Settings.requestSetting(...)` | `androidmanager.tools.PermissionUtils.requestManageExternalStorage()` |
| `extension.androidtools.os.Build.VERSION.SDK_INT` | `androidmanager.os.Build.VERSION.SDK_INT` |

