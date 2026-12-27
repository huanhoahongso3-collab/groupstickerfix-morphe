package app.morphe.extension.spotify.misc.fix;

import android.content.Context;
import android.util.Log;

import dhp.tpl.groupstickerfix.spotify.SpotifyPrefs;

public final class WebApp {
    private static final String LOG_TAG = "SpotifyWebDialog";

    private WebApp() {}

    public static void onCookiesCaptured(String cookies) {
        onCookiesCaptured(SpotifyContextHolder.get(), cookies);
    }

    public static void onCookiesCaptured(Context context, String cookies) {
        saveCookies(context, cookies);
    }

    /** Persists the versioned per-origin cookie snapshot synchronously. */
    public static boolean saveCookies(Context context, String cookies) {
        if (context == null || cookies == null || cookies.isEmpty()) return false;
        try {
            SpotifyPrefs.get(context).edit()
                    .putString(SpotifyPrefs.KEY_WEB_COOKIES, cookies)
                    .commit();
            Log.i(LOG_TAG, "Saved Spotify web cookies");
            return true;
        } catch (Throwable t) {
            Log.w(LOG_TAG, "Failed saving web cookies", t);
            return false;
        }
    }

    /** Removes saved WebView session data (cookies and Web device ID) synchronously. */
    public static boolean clearSession(Context context) {
        if (context == null) return false;
        try {
            SpotifyPrefs.get(context).edit()
                    .remove(SpotifyPrefs.KEY_WEB_COOKIES)
                    .remove(SpotifyPrefs.KEY_WEB_DEVICE_ID)
                    .commit();
            Log.i(LOG_TAG, "Cleared saved Spotify web session data");
            return true;
        } catch (Throwable t) {
            Log.w(LOG_TAG, "Failed clearing web session data", t);
            return false;
        }
    }

    /** Tiny bridge used only to make the no-argument entry point usable by injected code. */
    public static final class SpotifyContextHolder {
        private static volatile Context sContext;
        private SpotifyContextHolder() {}
        public static void set(Context context) {
            sContext = context == null ? null : context.getApplicationContext();
        }
        public static Context get() {
            return sContext;
        }
    }
}
