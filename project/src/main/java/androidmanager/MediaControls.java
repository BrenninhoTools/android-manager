package androidmanager;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import org.json.JSONArray;
import org.json.JSONObject;

public class MediaControls {

    public static final int ACTION_PLAY_PAUSE = 1;
    public static final int ACTION_NEXT = 2;
    public static final int ACTION_PREVIOUS = 4;
    public static final int ACTION_SEEK = 8;
    public static final int ACTION_STOP = 16;
    public static final int ACTION_SKIP = 32;

    private static final String CHANNEL = "android_manager_media";
    private static final String ACTION = "androidmanager.action.MEDIA_CONTROL";
    private static final int NOTIFICATION_ID = 0x4D53;
    private static final int MAX_EVENTS = 64;
    private static final int MAX_ARTWORK = 512;

    private static final Object lock = new Object();
    private static JSONArray pending = new JSONArray();

    private static MediaSession session = null;
    private static BroadcastReceiver receiver = null;
    private static String channelName = "Media";
    private static String title = "";
    private static String artist = "";
    private static String album = "";
    private static long duration = -1;
    private static long position = 0;
    private static float speed = 1f;
    private static boolean playing = false;
    private static int actions = ACTION_PLAY_PAUSE | ACTION_NEXT | ACTION_PREVIOUS | ACTION_SEEK | ACTION_STOP;
    private static int skipSeconds = 10;
    private static Bitmap artwork = null;
    private static boolean notificationVisible = false;

    private static void queue(String type, long value) {
        try {
            JSONObject json = new JSONObject();
            json.put("type", type);
            json.put("value", value);
            json.put("time", SystemClock.uptimeMillis());
            synchronized (lock) {
                if (pending.length() < MAX_EVENTS)
                    pending.put(json);
            }
        } catch (Exception e) {
        }
    }

    public static String pollEvents() {
        synchronized (lock) {
            if (pending.length() == 0)
                return "";
            String content = pending.toString();
            pending = new JSONArray();
            return content;
        }
    }

    public static boolean start(final String name) {
        if (name != null && name.length() > 0)
            channelName = name;

        return Utils.callOnUi(new java.util.concurrent.Callable<Boolean>() {
            @Override
            public Boolean call() {
                return startOnUi();
            }
        }, false);
    }

    private static boolean startOnUi() {
        if (session != null)
            return true;

        Context ctx = Utils.context();
        if (ctx == null)
            return false;

        try {
            session = new MediaSession(ctx, "AndroidManager");
            session.setCallback(new MediaSession.Callback() {
                @Override
                public void onPlay() {
                    queue("play", 0);
                }

                @Override
                public void onPause() {
                    queue("pause", 0);
                }

                @Override
                public void onSkipToNext() {
                    queue("next", 0);
                }

                @Override
                public void onSkipToPrevious() {
                    queue("previous", 0);
                }

                @Override
                public void onStop() {
                    queue("stop", 0);
                }

                @Override
                public void onSeekTo(long pos) {
                    queue("seek", pos);
                }

                @Override
                public void onFastForward() {
                    queue("forward", skipSeconds * 1000L);
                }

                @Override
                public void onRewind() {
                    queue("rewind", skipSeconds * 1000L);
                }
            }, new Handler(Looper.getMainLooper()));

            Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
            if (launch != null) {
                launch.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                session.setSessionActivity(PendingIntent.getActivity(ctx, 0, launch, flags()));
            }

            session.setActive(true);
            registerReceiver(ctx);
            updateState();
            updateMetadata();
            return true;
        } catch (Exception e) {
            session = null;
            return false;
        }
    }

    public static void stop() {
        Utils.runOnUi(new Runnable() {
            @Override
            public void run() {
                Context ctx = Utils.context();
                hideNotificationOnUi();

                if (receiver != null && ctx != null) {
                    try {
                        ctx.unregisterReceiver(receiver);
                    } catch (Exception e) {
                    }
                }
                receiver = null;

                if (session != null) {
                    try {
                        session.setActive(false);
                        session.release();
                    } catch (Exception e) {
                    }
                }
                session = null;
            }
        });
    }

    public static boolean isActive() {
        return session != null;
    }

    public static void setMetadata(final String newTitle, final String newArtist, final String newAlbum, final double durationMs, final String artworkPath) {
        title = newTitle != null ? newTitle : "";
        artist = newArtist != null ? newArtist : "";
        album = newAlbum != null ? newAlbum : "";
        duration = durationMs >= 0 ? (long) durationMs : -1;

        Bitmap image = null;
        if (artworkPath != null && artworkPath.length() > 0)
            image = loadArtwork(artworkPath);
        artwork = image;

        Utils.runOnUi(new Runnable() {
            @Override
            public void run() {
                updateMetadata();
                refreshNotification();
            }
        });
    }

    public static void setPlaybackState(final boolean isPlaying, final double positionMs, final float playbackSpeed) {
        playing = isPlaying;
        position = Math.max(0, (long) positionMs);
        speed = playbackSpeed > 0 ? playbackSpeed : 1f;

        Utils.runOnUi(new Runnable() {
            @Override
            public void run() {
                updateState();
                refreshNotification();
            }
        });
    }

    public static void setActions(final int mask, final int skip) {
        actions = mask;
        skipSeconds = Math.max(1, skip);

        Utils.runOnUi(new Runnable() {
            @Override
            public void run() {
                updateState();
                refreshNotification();
            }
        });
    }

    public static void showNotification(final boolean show) {
        Utils.runOnUi(new Runnable() {
            @Override
            public void run() {
                if (show) {
                    notificationVisible = true;
                    refreshNotification();
                } else {
                    hideNotificationOnUi();
                }
            }
        });
    }

    public static boolean isNotificationVisible() {
        return notificationVisible;
    }

    private static int flags() {
        return PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
    }

    private static void registerReceiver(Context ctx) {
        if (receiver != null)
            return;

        receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String command = intent != null ? intent.getStringExtra("command") : null;
                if (command == null)
                    return;
                if (command.equals("dismiss"))
                    notificationVisible = false;
                if (command.equals("toggle"))
                    queue(playing ? "pause" : "play", 0);
                else
                    queue(command, 0);
            }
        };

        IntentFilter filter = new IntentFilter(ACTION);
        if (Build.VERSION.SDK_INT >= 33)
            ctx.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        else
            ctx.registerReceiver(receiver, filter);
    }

    private static PendingIntent command(Context ctx, String name, int code) {
        Intent intent = new Intent(ACTION);
        intent.setPackage(ctx.getPackageName());
        intent.putExtra("command", name);
        return PendingIntent.getBroadcast(ctx, code, intent, flags());
    }

    private static void updateMetadata() {
        if (session == null)
            return;

        MediaMetadata.Builder builder = new MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, album)
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, artist);

        if (duration >= 0)
            builder.putLong(MediaMetadata.METADATA_KEY_DURATION, duration);
        if (artwork != null) {
            builder.putBitmap(MediaMetadata.METADATA_KEY_ART, artwork);
            builder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork);
        }

        session.setMetadata(builder.build());
    }

    private static void updateState() {
        if (session == null)
            return;

        long available = 0;
        if ((actions & ACTION_PLAY_PAUSE) != 0)
            available |= PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE;
        if ((actions & ACTION_NEXT) != 0)
            available |= PlaybackState.ACTION_SKIP_TO_NEXT;
        if ((actions & ACTION_PREVIOUS) != 0)
            available |= PlaybackState.ACTION_SKIP_TO_PREVIOUS;
        if ((actions & ACTION_SEEK) != 0 && duration > 0)
            available |= PlaybackState.ACTION_SEEK_TO;
        if ((actions & ACTION_STOP) != 0)
            available |= PlaybackState.ACTION_STOP;
        if ((actions & ACTION_SKIP) != 0)
            available |= PlaybackState.ACTION_FAST_FORWARD | PlaybackState.ACTION_REWIND;

        PlaybackState state = new PlaybackState.Builder()
            .setActions(available)
            .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, position, playing ? speed : 0f, SystemClock.elapsedRealtime())
            .build();

        session.setPlaybackState(state);
    }

    @SuppressWarnings("deprecation")
    private static void refreshNotification() {
        if (!notificationVisible || session == null)
            return;

        Context ctx = Utils.context();
        NotificationManager nm = ctx != null ? (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE) : null;
        if (nm == null)
            return;

        try {
            Notification.Builder builder;
            if (Build.VERSION.SDK_INT >= 26) {
                if (nm.getNotificationChannel(CHANNEL) == null) {
                    NotificationChannel channel = new NotificationChannel(CHANNEL, channelName, NotificationManager.IMPORTANCE_LOW);
                    channel.setShowBadge(false);
                    nm.createNotificationChannel(channel);
                }
                builder = new Notification.Builder(ctx, CHANNEL);
            } else {
                builder = new Notification.Builder(ctx);
                builder.setPriority(Notification.PRIORITY_LOW);
            }

            int compact = 0;
            int[] compactIndexes = new int[3];
            int index = 0;

            if ((actions & ACTION_PREVIOUS) != 0) {
                builder.addAction(android.R.drawable.ic_media_previous, "Previous", command(ctx, "previous", 1));
                compactIndexes[compact++] = index++;
            }
            if ((actions & ACTION_PLAY_PAUSE) != 0) {
                builder.addAction(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play, playing ? "Pause" : "Play", command(ctx, "toggle", 2));
                compactIndexes[compact++] = index++;
            }
            if ((actions & ACTION_NEXT) != 0) {
                builder.addAction(android.R.drawable.ic_media_next, "Next", command(ctx, "next", 3));
                compactIndexes[compact++] = index++;
            }

            Notification.MediaStyle style = new Notification.MediaStyle().setMediaSession(session.getSessionToken());
            if (compact > 0)
                style.setShowActionsInCompactView(java.util.Arrays.copyOf(compactIndexes, compact));

            builder.setStyle(style)
                .setSmallIcon(smallIcon(ctx))
                .setContentTitle(title)
                .setContentText(artist)
                .setSubText(album)
                .setOngoing(playing)
                .setShowWhen(false)
                .setOnlyAlertOnce(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setDeleteIntent(command(ctx, "dismiss", 4));

            if (artwork != null)
                builder.setLargeIcon(artwork);

            Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
            if (launch != null) {
                launch.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                builder.setContentIntent(PendingIntent.getActivity(ctx, 0, launch, flags()));
            }

            nm.notify(NOTIFICATION_ID, builder.build());
        } catch (Exception e) {
        }
    }

    private static void hideNotificationOnUi() {
        notificationVisible = false;
        Context ctx = Utils.context();
        NotificationManager nm = ctx != null ? (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE) : null;
        if (nm != null)
            nm.cancel(NOTIFICATION_ID);
    }

    private static int smallIcon(Context ctx) {
        int icon = ctx.getResources().getIdentifier("icon", "drawable", ctx.getPackageName());
        if (icon == 0)
            icon = ctx.getApplicationInfo().icon;
        if (icon == 0)
            icon = android.R.drawable.ic_media_play;
        return icon;
    }

    private static Bitmap loadArtwork(String path) {
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, bounds);
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0)
                return null;

            int sample = 1;
            while (bounds.outWidth / (sample * 2) >= MAX_ARTWORK && bounds.outHeight / (sample * 2) >= MAX_ARTWORK)
                sample *= 2;

            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, options);
        } catch (Exception e) {
            return null;
        }
    }
}
