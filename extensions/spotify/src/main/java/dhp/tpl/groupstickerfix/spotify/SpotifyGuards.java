package dhp.tpl.groupstickerfix.spotify;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.VolumeProvider;
import android.media.session.MediaSession;
import android.util.Log;
import android.view.SurfaceView;
import android.view.Window;

import java.lang.reflect.Field;
import java.net.InetAddress;

/** Always-on anti-detection guards and screenshot/playback wrappers. */
public final class SpotifyGuards {
    private static final String TAG = "RevancedXposed";

    private SpotifyGuards() {}

    public static Class<?> forName(String name) throws ClassNotFoundException {
        if (isBlockedClassName(name)) {
            Log.i(TAG, "[W]xph:" + name);
            throw new ClassNotFoundException(name);
        }
        return Class.forName(name);
    }

    public static Class<?> forName(String name, boolean initialize, ClassLoader loader)
            throws ClassNotFoundException {
        if (isBlockedClassName(name)) {
            Log.i(TAG, "[W]xph:" + name);
            throw new ClassNotFoundException(name);
        }
        return Class.forName(name, initialize, loader);
    }

    private static boolean isBlockedClassName(String name) {
        return name != null && (name.contains("xposed")
                || name.contains("lsposed")
                || name.contains("lspatch"));
    }

    public static InetAddress[] getAllByName(String host) throws java.net.UnknownHostException {
        if (isBlockedDnsHost(host)) {
            Log.i(TAG, "[W]dns_blk:" + host);
            return new InetAddress[]{InetAddress.getByAddress(new byte[]{127, 0, 0, 1})};
        }
        return InetAddress.getAllByName(host);
    }

    public static InetAddress getByName(String host) throws java.net.UnknownHostException {
        if (isBlockedDnsHost(host)) {
            Log.i(TAG, "[W]dns_blk:" + host);
            return InetAddress.getByAddress(new byte[]{127, 0, 0, 1});
        }
        return InetAddress.getByName(host);
    }

    private static boolean isBlockedDnsHost(String host) {
        return host != null && (host.contains("log.spotify.com")
                || host.contains("ads.spotify.com")
                || host.contains("audio2.spotify.com")
                || host.contains("analytics.spotify.com")
                || host.contains("events.spotify.com")
                || host.contains("crashlytics.com")
                || host.contains("branch.io")
                || host.contains("app-measurement.com")
                || host.contains("scorecardresearch.com")
                || host.contains("firebaseremoteconfig.googleapis.com"));
    }

    public static SharedPreferences.Editor remove(SharedPreferences.Editor editor, String key) {
        if (editor == null) return null;
        try {
            Field outerField = findField(editor.getClass(), "this$0");
            outerField.setAccessible(true);
            Object impl = outerField.get(editor);
            if (impl != null) {
                Field fileField = findField(impl.getClass(), "mFile");
                fileField.setAccessible(true);
                Object file = fileField.get(impl);
                if (file != null && file.toString().contains("com.spotify.music")) {
                    Log.i(TAG, "[W]lp_block_rm:" + (key == null ? "(null)" : key));
                    return editor;
                }
            }
        } catch (Throwable ignored) {}
        return editor.remove(key);
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        Class<?> current = type;
        while (current != null) {
            try {
                return current.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }

    private static boolean screenshotEnabled(Context context) {
        if (context == null) context = SpotifyRuntime.getContext();
        return context != null && SpotifyPrefs.screenshotEnabled(context);
    }

    public static void setFlags(Window window, int flags, int mask) {
        if (window == null) return;
        Context context = window.getContext();
        if (!screenshotEnabled(context)) {
            window.setFlags(flags, mask);
            return;
        }
        if ((mask & 0x2000) != 0) {
            flags &= ~0x2000;
        }
        window.setFlags(flags, mask);
    }

    public static void addFlags(Window window, int flags) {
        if (window == null) return;
        Context context = window.getContext();
        if (!screenshotEnabled(context)) {
            window.addFlags(flags);
            return;
        }
        if ((flags & 0x2000) != 0) {
            flags &= ~0x2000;
        }
        window.addFlags(flags);
    }

    public static void setSecure(SurfaceView view, boolean secure) {
        if (view == null) return;
        Context context = view.getContext();
        view.setSecure(!screenshotEnabled(context) && secure);
    }

    public static void setPlaybackToRemote(MediaSession session, VolumeProvider provider) {
        if (session == null) return;
        Context context = SpotifyRuntime.getContext();
        if (context != null && SpotifyPrefs.webPlaybackEnabled(context)) {
            Log.i(TAG, "MediaSession: Bloccato passaggio a controllo remoto, manteniamo STREAM_MUSIC locale");
            return;
        }
        session.setPlaybackToRemote(provider);
    }
}
