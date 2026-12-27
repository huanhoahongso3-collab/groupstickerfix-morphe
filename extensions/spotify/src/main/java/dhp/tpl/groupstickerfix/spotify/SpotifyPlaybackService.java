package dhp.tpl.groupstickerfix.spotify;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.util.Log;

/**
 * Minimal mediaPlayback foreground service that keeps the patched app process alive while
 * the hidden WebView is playing audio. Without a foreground service Android 12+ can freeze
 * cached app processes, throttle WebView timers, or mute WebView audio after app switches.
 */
public final class SpotifyPlaybackService extends Service {
    private static final String TAG = "RevancedXposed";
    private static final String CHANNEL_ID = "groupstickerfix_web_playback";
    private static final String CHANNEL_NAME = "Web Player playback";
    private static final int NOTIFICATION_ID = 0x47534601;
    private static volatile boolean running;

    public static boolean isRunning() {
        return running;
    }

    public static void start(Context context) {
        if (context == null || running) return;
        Context app = context.getApplicationContext();
        if (app == null) app = context;
        try {
            Intent intent = new Intent(app, SpotifyPlaybackService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                app.startForegroundService(intent);
            } else {
                app.startService(intent);
            }
        } catch (Throwable t) {
            Log.w(TAG, "SpotifyWebDialog: Foreground playback service unavailable: " + t.getMessage());
        }
    }

    public static void stop(Context context) {
        if (context == null) return;
        Context app = context.getApplicationContext();
        if (app == null) app = context;
        running = false;
        try {
            app.stopService(new Intent(app, SpotifyPlaybackService.class));
        } catch (Throwable t) {
            Log.w(TAG, "SpotifyWebDialog: Failed to stop foreground playback service: " + t.getMessage());
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        running = true;
        try {
            Notification notification = buildNotification();
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIFICATION_ID, notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }
        } catch (Throwable t) {
            Log.w(TAG, "SpotifyWebDialog: Failed to enter foreground: " + t.getMessage());
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        try {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } catch (Throwable ignored) {}
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @SuppressWarnings("deprecation")
    private Notification buildNotification() {
        int icon = notificationIcon();
        NotificationManager manager =
                (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        Notification.Builder builder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (manager != null) {
                try {
                    NotificationChannel channel = new NotificationChannel(
                            CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_LOW);
                    channel.setDescription("Keeps Spotify Web Player audio alive in the background");
                    channel.setSound(null, null);
                    channel.enableVibration(false);
                    channel.setShowBadge(false);
                    manager.createNotificationChannel(channel);
                } catch (Throwable ignored) {}
            }
            builder = new Notification.Builder(this, CHANNEL_ID);
        } else {
            builder = new Notification.Builder(this);
        }
        PendingIntent contentIntent = contentIntent();
        builder.setSmallIcon(icon)
                .setContentTitle("Spotify Web Player")
                .setContentText("Background playback active")
                .setOngoing(true)
                .setCategory(Notification.CATEGORY_TRANSPORT)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setShowWhen(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.JELLY_BEAN) {
            builder.setPriority(Notification.PRIORITY_LOW);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setSilent(true);
        }
        if (contentIntent != null) builder.setContentIntent(contentIntent);
        return builder.build();
    }

    private int notificationIcon() {
        try {
            int icon = getApplicationInfo().icon;
            if (icon != 0) return icon;
        } catch (Throwable ignored) {}
        return android.R.drawable.ic_media_play;
    }

    private PendingIntent contentIntent() {
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage(getPackageName());
            if (launch == null) return null;
            launch.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
            return PendingIntent.getActivity(this, 0, launch, flags);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
