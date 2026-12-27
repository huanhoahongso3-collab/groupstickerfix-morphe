package dhp.tpl.groupstickerfix.spotify;

import android.content.Context;
import android.content.SharedPreferences;

/** Shared preference storage for Spotify Web Player session data. */
public final class SpotifyPrefs {
    public static final String NAME = "spotify_prefs";

    /** Process-wide cache so hot hooks never re-resolve SharedPreferences per frame/draw. */
    private static volatile SharedPreferences cachedPrefs;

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
}
