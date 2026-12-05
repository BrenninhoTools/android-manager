Changelog
=========

1.18.0 (??/??/2026)
-------------------

- Added `content.IncomingFiles` to receive files opened with or shared to the app (VIEW, SEND, SEND_MULTIPLE and EDIT), from the launch intent and later intents, with name, extension, mime type and size, `onFiles`, `onLink` and `onText`, `pending()`/`consume()` filtered by extension, `copyTo()` and `isZip()`
- Intent data now includes the `EXTRA_STREAM` uris of shared files

1.17.0 (??/??/2026)
-------------------

- Added `FileManager.extractZip` to extract a zip picked with the document picker straight into a folder, with progress, an optional root folder to strip and protection against entries that leave the target folder
- Added `FileManager.listZip` and `FileManager.commonRoot` to look inside a picked zip before extracting it

1.16.0 (??/??/2026)
-------------------

- Added `os.SystemTheme` with the Material You system colors on Android 12 and newer (`color(palette, shade)`, `accent`, `accentDark`, `accentLight`, `background`, `palette()`), `dynamicColors`, `darkMode` and the contrast level on Android 14 and newer

1.15.0 (??/??/2026)
-------------------

- Added `media.AudioLatency` with the active output route (Bluetooth, USB, wired, speaker or HDMI), its name, the buffer size and sample rate, the reported output latency and an estimate when the device reports none, `describe()`, and `onRouteChange` with `startWatching()`

1.14.0 (??/??/2026)
-------------------

- Added `media.AudioRecorder` to record the microphone to AAC, Opus or AMR files, with the source, sample rate, bit rate and channels, pause and resume on Android 7+, `level` and `duration`, a time limit with `onLimit` and `onError`
- Added `media.MediaPicker` to pick images, videos or audio with the system Photo Picker (or the file picker when it is missing), `pickToFile()` to copy the pick into the app, and `capturePhoto()` and `captureVideo()` with the camera app
- The share provider can now let the camera app write to files chosen by `MediaPicker`

1.13.0 (??/??/2026)
-------------------

- Added `app.Task` with the name and color shown in the recent apps screen, `close()` to finish and leave recents, `recreate()` and `isRoot`
- Added `os.StorageUsage` with app, data and cache sizes, free and total space, folder sizes, `clearCache()` and `format()`
- Added `view.ScreenRecording` with `onChange` when the screen starts or stops being recorded on Android 15+
- The manifest now asks for `DETECT_SCREEN_RECORDING`

1.12.0 (??/??/2026)
-------------------

- Added `os.CrashReporter`: Java crash reports and Haxe critical errors saved as JSON with stack, device, app version, memory, breadcrumbs, custom keys and the current state
- `CrashReporter.exitReasons()` tells why the app last closed (crash, native crash, ANR, low memory, user stopped...) on Android 11+, with ANR and native crash traces and the state set by `setState()`
- `CrashReporter.logcat()` reads the app's logcat and `log()` writes to it
- Added `media.MediaSession` for lock screen, notification, Bluetooth and headset media controls, with metadata, artwork, position, chosen actions and play, pause, next, previous, seek, fast forward, rewind and dismiss events
- Added `app.PlayStore` with Google Play in-app reviews and in-app updates (flexible and immediate, progress, `updateIfAvailable()` by priority and staleness), enabled with `ANDROID_MANAGER_PLAY_STORE`
- The manifest now asks for `POST_NOTIFICATIONS`

1.11.0 (??/??/2026)
-------------------

- Added `hardware.HardwareKeys` to capture or watch physical keys with key down and up events, long presses and repeats
- `HardwareKeys.volumeKeysCaptured` takes the volume keys away from the system so games can show their own volume bar, with `onVolumeStep`, `onMute` and `consumeVolumeSteps()`
- Added `hardware.Gamepad` with the list of connected controllers, connect, disconnect and change events, battery level and status on Android 12+, rumble with dual motors, and RGB and player lights on Android 13+
- The repository moved to MultiSliceCrew

1.10.1 (??/??/2026)
-------------------

- `Screenshot.captureGame()` reads the screen right after the game draws it, with the default framebuffer bound, which fixes black screenshots on devices such as Android 11 phones
- Screenshots are made opaque, so phones that leave the alpha channel empty no longer save transparent (black) pictures
- Added `Screenshot.readGamePixels()` and `Screenshot.makeOpaque()`

1.10.0 (??/??/2026)
-------------------

- Added `Screenshot.captureGame()`, which reads the game straight from the GPU (shaders and filters included), encodes it on a background thread and saves it to the gallery, a file or the share sheet
- Added `Screenshot.saveImage()` to save any `lime.graphics.Image` the same way
- Fixed a crash when a native screenshot finished: results now come back through a queue that the game reads on its own thread, instead of calling Haxe from an Android thread
- Screenshot detection uses the same queue, so it no longer calls Haxe from another thread
- `Screenshot.capture()` refuses views that are not a `SurfaceView` instead of crashing

1.9.0 (??/??/2026)
------------------

- Added `os.Accessibility` with screen reader, font scale, bold text, reduce motion, animation scales, high contrast text, color inversion and correction, recommended timeouts and announcements
- Added `os.LocaleInfo` with language, country, preferred languages, 24 hour clock, right to left, currency, time zone offset and per app language on Android 13+
- Added `security.SecureStorage`, key/value storage encrypted with AES-GCM and a key kept in the Android Keystore
- Added `app.Shortcuts` for launcher shortcuts, pinned shortcuts and launch events
- Added `net.Downloader` for background downloads with progress, headers, redirects, resume and cancel
- The manifest now asks for `INTERNET`

1.8.0 (??/??/2026)
------------------

- Added `os.SystemMonitor` with app CPU usage, per core frequencies, clusters and governors, CPU, GPU and skin temperatures, thermal zones, app and system memory, process info, kernel info and GPU info, plus a background monitor with `onUpdate` that pauses in the background
- Added `os.Shell` to run commands sync or async with stdin, timeouts and cancelling, root detection, root requests and root commands, `getProp`, `getProps`, `getEnv` and `which`
- Added `location.Location` with live updates (fused provider on Android 12+, GPS and network before that), one shot `getCurrent`, last known location, mock detection, geocoding, reverse geocoding, distance and bearing
- Added `media.SpeechRecognizer` with partial results, confidence scores, on device recognition on Android 12+, silence length, volume level, typed errors and `listen`
- Added `app.Scheduler` for local notifications at a date, after a delay or every day, restored after reboots, app updates and time changes, with exact alarms and payloads read on launch
- Added `app.Packages` with launchable apps, package info, icons saved as PNG, signatures, default apps, APK install and uninstall
- Added `tools.Jobs` and the Java `Jobs` class for background work polled from Haxe
- Added the `android-manager-system` dependency, so manifest queries and the scheduler receiver are merged into the app (the text to speech query was never merged before)
- New optional permission sets: `ANDROID_MANAGER_LOCATION`, `ANDROID_MANAGER_MICROPHONE`, `ANDROID_MANAGER_EXACT_ALARMS` and `ANDROID_MANAGER_INSTALL_PACKAGES`

1.7.0 (??/??/2026)
------------------

- Added `hardware.Sensors` with every common sensor, values read on a background thread, device orientation from the rotation vector or the accelerometer and magnetometer, shake detection through `onShake` and a full sensor list
- Sensors pause when the app goes to the background and resume when it comes back
- Added `hardware.Flashlight` with torch on, off, toggle and strength levels on Android 13+
- Added `media.TextToSpeech` with language, pitch and rate, queued or interrupting speech and `onFinished`
- Added `security.Biometrics` with fingerprint and face authentication, device credential fallback, cancel, status, available types, lock screen and screen state
- Added `tools.Poller` to check native results from Haxe without callbacks from other threads
- The manifest now queries the text to speech service so it works on Android 11+, and asks for `USE_BIOMETRIC`

1.6.0 (??/??/2026)
------------------

- Added `os.Tablet` with form factor detection (phone, tablet, foldable, desktop, TV, watch, automotive), Material window size classes, real screen size in inches, density and window bounds
- `Tablet.millimetersToPixels` and `pixelsToMillimeters` use the real panel density for controls with the same physical size on every screen
- Foldables: hinge angle and posture (`closed`, `half_opened`, `flat`) with `onPostureChange`
- `Tablet.startListening` reports fold, unfold, multi-window, rotation and keyboard changes through `onChange`, `onFormFactorChange`, `onSizeClassChange` and `onKeyboardChange`
- `Input` gained `physicalKeyboard`, `setPointerVisible`, `getInputDevices` and `getExternalDevices`
- `Tools.isFoldable`

1.5.0 (??/??/2026)
------------------

- Added a public Java API: `androidmanager.AndroidManager` is the entry point for Java code (version, activity, context, UI thread and background helpers, delayed posts, logging, info JSON)
- `AndroidManager.Listener` lets other Java extensions receive lifecycle, activity result, permission result, back button, memory and new intent events, all forwarded by `CallbackManager`
- Added `BuildInfo` in Java with every `Build` and `Build.VERSION` value, SoC info, ABIs and API level guards
- Added `EnvironmentManager` in Java with standard directories, storage state and API guarded checks (`isExternalStorageManager` no longer fails below Android 11)
- Added `Tools` in Java mirroring the Haxe `Tools` helpers and toasts
- `Build`, `VERSION` and `Environment` on the Haxe side now go only through android-manager's own Java classes, with no direct JNI access to Android framework classes
- `Build` gained `SOC_MANUFACTURER`, `SOC_MODEL`, `SUPPORTED_ABIS`, `IS_64_BIT`, `isAtLeast` and `toJson`, and `VERSION` gained `PREVIEW_SDK_INT`
- `VERSION_CODES` gained `BAKLAVA` and `CUR_DEVELOPMENT`
- `Environment` gained `DIRECTORY_RECORDINGS`, storage state constants, `getStorageDirectory`, `isExternalStorageMounted`, `isExternalStorageReadOnly`, `isExternalStorageEmulated` and `isExternalStorageLegacy`
- Fixed `Environment.dumpSystemLogs` passing the tag filter as a single logcat argument
- Added the Haxe `AndroidManager` class with version, readiness, logging and info
- `compileSdkVersion` and `targetSdkVersion` raised to 35

1.4.0 (??/??/2026)
------------------

- Added `Tools` with extension-androidtools style helpers (`isTablet`, `isChromebook`, `isRooted`, `isAndroidTV`, `isDeXMode`, `isDolbyAtmos`, `minimizeWindow`, `launchPackage`, `openURL`)
- Added `widget.Toast` with `makeText`, `LENGTH_SHORT` and `LENGTH_LONG`, matching extension-androidtools
- README migration table now covers `Build`, `Tools` and `Toast`

1.3.0 (??/??/2026)
------------------

- Added `Assets` to read, list, measure and extract files from the APK assets
- `Assets.batch` copies many assets or files on a native thread pool, with progress, copied bytes, elapsed time, cancelling and a list of failed jobs
- Asset copies write to a temporary file first, so a failed copy never leaves a broken file
- `Context` gained `getFilesDir`, `getCacheDir`, `getObbDir` and `getExternalMediaDir`, matching extension-androidtools so projects can switch with only an import change
- README gained a migration table from extension-androidtools

1.2.0 (??/??/2026)
------------------

- Added `Callback` with typed events for activity results, permission results, lifecycle, back button, new intents and memory trimming
- `CallbackManager` is now registered as a Lime extension, so lifecycle events actually fire
- `Lifecycle` now runs on top of `Callback` and gained `addOnResume` and `addOnDestroy`
- `PermissionUtils` gained result callbacks, granted/requested/denied lists, rationale check, all files access, overlay, write settings and install packages requests
- Added `Permission` constants
- Added `Device` (root, emulator, tablet, TV, Chromebook, DeX, Dolby Atmos, dark mode, thermal status, memory, storage and display info)
- Added `Window` (secure mode, keep screen on, immersive, cutout, orientation, brightness, refresh rate, sustained performance, bar colors)
- Added `Application` (app info, launch packages, open URLs, share, store page, custom intents, restart and exit)
- Added `Notification` with channels, priorities, progress and permission request
- Added `AudioManager` with volume control, audio focus events and output device info
- `AudioManager` gained volume, device, headphones, becoming noisy, ringer and mode events, focus helpers (`onShouldPause`, `onShouldResume`, `onDuck`, `autoHandle`), detailed devices, latency and low latency info, spatial audio, mute, volume buttons stream and system sound effects
- Added `Screenshot` with file, gallery, base64 and `Image` output, crop, scale, formats, delay, shutter sound, sharing and Android 14 screenshot detection
- Added `Storage` with volumes and SD card info, space, writability checks, game folder picker, `.nomedia`, file listing, public folders through MediaStore and async copy, move, delete, zip, unzip and size
- Added `Share` with a built in read only content provider, multiple files, text, target apps and chosen app callback
- `Screenshot.share` and `Screenshot.shareTo` share through the content provider without saving to the gallery
- Removed the `androidx.core` dependency line that had no effect
- Added `Vibrator` with patterns, amplitudes, predefined effects and haptic feedback
- `Vibrator` gained composition primitives, primitive and effect support checks, primitive durations, vibration usage attributes, resonant frequency, Q factor and vibrator count
- Added `Input` with low latency touch dispatch, touch slop, tap, double tap and long press timeouts, fling velocities, density, max touch points, input source checks and the system touch feedback setting
- Added `Performance` with Android game mode, game state hints (loading and gameplay), CPU performance hint sessions with frame time reports, a partial CPU wake lock and sustained performance support
- Added `PlayGames` (Google Play Games Services v2) with sign in, server side access, player info and avatar, achievements, leaderboards, events and saved games, enabled with `PLAY_GAMES_APP_ID`
- `PlayGames` connection modes (`auto`, `silent`, `manual`) with state events, automatic prompt limits, remembered declines and silent re-check on resume
- `Battery` rewritten: typed events (level, charging, power connected, low, power save, doze, thermal, overheat), level alerts, current, watts, capacity, health percent, cycle count, time to full and empty, thermal headroom and battery settings shortcuts
- `Window` gained resize, orientation, focus, insets and keyboard events, safe area, separate system bar control, light bars, edge to edge, show when locked, display modes, high refresh rate, surface frame rate, color mode, keyboard control and screen capture
- Added `Clipboard`
- Added `Network` with connection type and change listener
- Added `FileManager` using the Storage Access Framework (pick files and folders, create documents, copy to and from URIs, list and copy folders)
- Added `Settings` to read system, secure and global values and open settings screens
- `Interface` gained styled and native toasts, three button dialogs, input, list, single choice, multi choice and progress dialogs
- Dialog and JNI callbacks now run on the Haxe main thread (Lime 8+)
- `JNICache` gained member methods, a generic `call` helper and no longer prints traces
- Fixed `Context.getExternalFilesDir` calling a Java method that did not exist

1.1.0 (??/??/2026)
------------------

- Functions for logcat have been added
- Added function to retrieve the "Android/data" directory from the app
- Improvements to PermissionUtils.hx
- Improvements to Context.hx
- Added Lifecycle.hx

1.0.1 (06/17/2026)
------------------

- Fixed bug where permissions were not being requested
- Improvements and optimization in Java
- Readme now contains information