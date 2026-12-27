package app.morphe.extension.spotify.misc.fix;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

public final class WebApp {
    private WebApp() {}

    public static void onCookiesCaptured(String cookies) {
        Context context = SpotifyContextHolder.get();
        if (context == null) {
            Log.w("SpotifyWebDialog", "WebApp.onCookiesCaptured called without application context");
            return;
        }
        onCookiesCaptured(context, cookies);
    }

    public static void onCookiesCaptured(Context context, String cookies) {
        try {
            SharedPreferences prefs = context.getSharedPreferences("spotify_prefs", Context.MODE_PRIVATE);
            prefs.edit().putString("web_cookies", cookies).commit();
            Log.i("SpotifyWebDialog", "Saved Spotify web cookies");
        } catch (Throwable t) {
            Log.w("SpotifyWebDialog", "Failed saving web cookies", t);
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
