package dhp.tpl.groupstickerfix.spotify;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.media.AudioManager;
import android.os.Bundle;
import android.util.Log;
import android.view.KeyEvent;
import android.view.Window;

import java.lang.ref.WeakReference;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

import app.morphe.extension.spotify.misc.fix.WebApp;

/** Runtime bootstrap, lifecycle hooks, Web Player WebView launch and volume key handling. */
public final class SpotifyRuntime {
    private static final String TAG = "RevancedXposed";
    private static final Object LOCK = new Object();

    private static volatile Context appContext;
    private static volatile boolean webPlayerEnabled;
    private static volatile boolean lifecycleRegistered;

    private SpotifyRuntime() {}

    public static void init(Context context) {
        if (context == null) return;
        Context application = context.getApplicationContext();
        if (application != null) appContext = application;
        else if (context instanceof Application) appContext = context;
        try {
            WebApp.SpotifyContextHolder.set(appContext != null ? appContext : context);
        } catch (Throwable ignored) {}
        try {
            SpotifyMonet.init(context);
        } catch (Throwable ignored) {}
        synchronized (LOCK) {
            if (!lifecycleRegistered) {
                Context candidate = context instanceof Application ? context : appContext;
                if (candidate instanceof Application) {
                    try {
                        ((Application) candidate).registerActivityLifecycleCallbacks(LIFECYCLE);
                        lifecycleRegistered = true;
                    } catch (Throwable t) {
                        Log.w(TAG, "SpotifyRuntime: Failed to register lifecycle callbacks", t);
                    }
                }
            }
        }
    }

    /** Called from the Web Player patch bootstrap so the feature is active whenever selected. */
    public static void enableWebPlayer() {
        webPlayerEnabled = true;
    }

    public static boolean isWebPlayerEnabled() {
        return webPlayerEnabled;
    }

    public static Context getContext() {
        Context context = appContext;
        if (context == null) {
            try {
                context = WebApp.SpotifyContextHolder.get();
                if (context != null) appContext = context;
            } catch (Throwable ignored) {}
        }
        return context;
    }

    public static void setContext(Context context) {
        if (context != null) {
            Context application = context.getApplicationContext();
            appContext = application != null ? application : context;
            try {
                WebApp.SpotifyContextHolder.set(appContext);
            } catch (Throwable ignored) {}
        }
    }

    private static final Application.ActivityLifecycleCallbacks LIFECYCLE =
            new Application.ActivityLifecycleCallbacks() {
                @Override
                public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
                    ensureWindowCallback(activity);
                }

                @Override
                public void onActivityStarted(Activity activity) {
                    ensureWindowCallback(activity);
                }

                @Override
                public void onActivityResumed(final Activity activity) {
                    ensureWindowCallback(activity);
                    Log.i(TAG, "SpotifyRuntime: Activity ready: "
                            + activity.getClass().getSimpleName()
                            + " (pkg=" + activity.getPackageName() + ")");
                    if (webPlayerEnabled) {
                        SpotifyWebDialog.onHostForeground();
                    }
                    if (webPlayerEnabled
                            && activity.getClass().getName().contains("MainActivity")) {
                        activity.runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (!activity.isFinishing() && !activity.isDestroyed()) {
                                    SpotifyWebDialog.show(activity);
                                }
                            }
                        });
                    }
                }

                @Override
                public void onActivityPaused(Activity activity) {
                    if (webPlayerEnabled) {
                        SpotifyWebDialog.onHostBackground();
                    }
                }

                @Override
                public void onActivityStopped(Activity activity) {
                    if (webPlayerEnabled) {
                        SpotifyWebDialog.onHostBackground();
                    }
                }

                @Override
                public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}

                @Override
                public void onActivityDestroyed(Activity activity) {
                    unwrapWindowCallback(activity);
                    SpotifyWebDialog.destroyIfOwnedBy(activity);
                }
            };

    private static void ensureWindowCallback(Activity activity) {
        if (webPlayerEnabled) {
            installWindowCallback(activity);
        }
    }

    // --- Window.Callback proxy for volume keys while Web Player is active ---
    private static void installWindowCallback(final Activity activity) {
        if (activity == null) return;
        final Window window;
        try {
            window = activity.getWindow();
        } catch (Throwable ignored) {
            return;
        }
        if (window == null) return;
        final Window.Callback current;
        try {
            current = window.getCallback();
        } catch (Throwable ignored) {
            return;
        }
        if (current == null) return;
        try {
            if (Proxy.isProxyClass(current.getClass())
                    && Proxy.getInvocationHandler(current) instanceof WindowCallbackHandler) {
                return;
            }
            Window.Callback proxy = (Window.Callback) Proxy.newProxyInstance(
                    SpotifyRuntime.class.getClassLoader(),
                    new Class<?>[]{Window.Callback.class},
                    new WindowCallbackHandler(activity, current));
            window.setCallback(proxy);
        } catch (Throwable t) {
            Log.w(TAG, "SpotifyRuntime: Failed wrapping Window.Callback", t);
        }
    }

    private static void unwrapWindowCallback(Activity activity) {
        if (activity == null) return;
        try {
            Window window = activity.getWindow();
            if (window == null) return;
            Window.Callback current = window.getCallback();
            if (current != null && Proxy.isProxyClass(current.getClass())) {
                InvocationHandler handler = Proxy.getInvocationHandler(current);
                if (handler instanceof WindowCallbackHandler) {
                    Window.Callback original = ((WindowCallbackHandler) handler).original;
                    if (original != null) window.setCallback(original);
                }
            }
        } catch (Throwable ignored) {}
    }

    private static final class WindowCallbackHandler implements InvocationHandler {
        private final WeakReference<Activity> activityRef;
        private final Window.Callback original;

        WindowCallbackHandler(Activity activity, Window.Callback original) {
            this.activityRef = new WeakReference<>(activity);
            this.original = original;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            String name = method.getName();
            if (args != null && args.length == 1 && "dispatchKeyEvent".equals(name)
                    && args[0] instanceof KeyEvent) {
                Activity activity = activityRef.get();
                if (activity != null && handleKeyEvent(activity, (KeyEvent) args[0])) {
                    return Boolean.TRUE;
                }
            }
            try {
                return method.invoke(original, args);
            } catch (IllegalAccessException e) {
                try {
                    method.setAccessible(true);
                    return method.invoke(original, args);
                } catch (Throwable t) {
                    throw t;
                }
            } catch (InvocationTargetException e) {
                throw e.getTargetException();
            }
        }
    }

    private static boolean handleKeyEvent(Activity activity, KeyEvent event) {
        if (activity == null || event == null) return false;
        if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
        if (!webPlayerEnabled) return false;
        int keyCode = event.getKeyCode();
        if (keyCode != KeyEvent.KEYCODE_VOLUME_UP && keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) {
            return false;
        }
        try {
            AudioManager audio = (AudioManager) activity.getSystemService(Context.AUDIO_SERVICE);
            if (audio == null) return false;
            int direction = keyCode == KeyEvent.KEYCODE_VOLUME_UP
                    ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER;
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction,
                    AudioManager.FLAG_SHOW_UI);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
