package dhp.tpl.groupstickerfix.spotify;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;

/** Shared preference access and defaults for the Spotify patches. */
public final class SpotifyPrefs {
    public static final String NAME = "spotify_prefs";

    /** Process-wide cache so hot hooks never re-resolve SharedPreferences per frame/draw. */
    private static volatile SharedPreferences cachedPrefs;

    public static final String KEY_ADBLOCK = "enable_adblock";
    public static final String KEY_MONET = "enable_monet";
    public static final String KEY_ROUNDY = "enable_round_ui";
    public static final String KEY_SCREENSHOT = "enable_screenshot";
    public static final String KEY_WEB_PLAYBACK = "enable_web_playback";
    public static final String KEY_NETWORK_LOGGER = "enable_network_logger";
    public static final String KEY_WEB_DEVICE_ID = "web_device_id";
    public static final String KEY_WEB_COOKIES = "web_cookies";

    private SpotifyPrefs() {}

    public static SharedPreferences get(Context context) {
        SharedPreferences prefs = cachedPrefs;
        if (prefs != null) return prefs;
        synchronized (SpotifyPrefs.class) {
            prefs = cachedPrefs;
            if (prefs == null) {
                Context app = context.getApplicationContext();
                if (app == null) app = context;
                prefs = app.getSharedPreferences(NAME, Context.MODE_PRIVATE);
                cachedPrefs = prefs;
            }
            return prefs;
        }
    }

    public static void writeDefaults(Context context) {
        try {
            SharedPreferences prefs = get(context);
            SharedPreferences.Editor editor = prefs.edit();
            boolean changed = false;
            changed |= putDefaultBoolean(editor, prefs, KEY_ADBLOCK, true);
            changed |= putDefaultBoolean(editor, prefs, KEY_MONET, true);
            changed |= putDefaultBoolean(editor, prefs, KEY_ROUNDY, true);
            changed |= putDefaultBoolean(editor, prefs, KEY_SCREENSHOT, true);
            changed |= putDefaultBoolean(editor, prefs, KEY_WEB_PLAYBACK, false);
            changed |= putDefaultBoolean(editor, prefs, KEY_NETWORK_LOGGER, false);
            if (changed) {
                editor.commit();
            }
            // Keep the old preference present for compatibility with imported settings,
            // but it is intentionally not exposed in the settings UI.
            if (!prefs.contains("enable_premium")) {
                prefs.edit().putBoolean("enable_premium", true).commit();
            }
            makeWorldReadable(context);
        } catch (Throwable ignored) {}
    }

    private static boolean putDefaultBoolean(
            SharedPreferences.Editor editor,
            SharedPreferences prefs,
            String key,
            boolean value
    ) {
        if (prefs.contains(key)) return false;
        editor.putBoolean(key, value);
        return true;
    }

    public static boolean adBlockEnabled(Context context) {
        return get(context).getBoolean(KEY_ADBLOCK, true);
    }

    public static boolean monetEnabled(Context context) {
        return get(context).getBoolean(KEY_MONET, true);
    }

    public static boolean roundyEnabled(Context context) {
        return get(context).getBoolean(KEY_ROUNDY, true);
    }

    public static boolean screenshotEnabled(Context context) {
        return get(context).getBoolean(KEY_SCREENSHOT, true);
    }

    public static boolean webPlaybackEnabled(Context context) {
        return get(context).getBoolean(KEY_WEB_PLAYBACK, false);
    }

    public static boolean networkLoggerEnabled(Context context) {
        return get(context).getBoolean(KEY_NETWORK_LOGGER, false);
    }

    public static void makeWorldReadable(Context context) {
        try {
            File file = new File(context.getApplicationInfo().dataDir, "shared_prefs/" + NAME + ".xml");
            if (file.exists()) {
                file.setReadable(true, false);
            }
        } catch (Throwable ignored) {}
    }
}
