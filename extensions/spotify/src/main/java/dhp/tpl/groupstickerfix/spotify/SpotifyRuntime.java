package dhp.tpl.groupstickerfix.spotify;

import android.app.Activity;
import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.media.AudioDeviceCallback;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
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
    private static volatile boolean systemHooksRegistered;
    private static volatile WeakReference<Activity> foregroundActivityRef =
            new WeakReference<>(null);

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
        Context hooksContext = appContext != null ? appContext : application;
        if (hooksContext == null && context instanceof Application) hooksContext = context;
        if (hooksContext != null) registerSystemHooks(hooksContext);
    }

    /** Called from the Web Player patch bootstrap so the feature is active whenever selected. */
    public static void enableWebPlayer() {
        webPlayerEnabled = true;
    }

    public static boolean isWebPlayerEnabled() {
        return webPlayerEnabled;
    }

    public static Activity getForegroundActivity() {
        Activity activity = foregroundActivityRef.get();
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return null;
        return activity;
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
                    if (activity != null) {
                        foregroundActivityRef = new WeakReference<>(activity);
                    }
                    Log.i(TAG, "SpotifyRuntime: Activity ready: "
                            + (activity != null ? activity.getClass().getSimpleName() : "null")
                            + " (pkg=" + (activity != null ? activity.getPackageName() : "") + ")");
                    if (webPlayerEnabled && activity != null) {
                        SpotifyWebDialog.onHostResumed(activity);
                    }
                }

                @Override
                public void onActivityPaused(Activity activity) {
                    WeakReference<Activity> ref = foregroundActivityRef;
                    if (ref != null && ref.get() == activity) {
                        foregroundActivityRef = new WeakReference<>(null);
                    }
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
                    Activity foreground = getForegroundActivity();
                    if (foreground == activity) foreground = null;
                    if (webPlayerEnabled) {
                        SpotifyWebDialog.onHostDestroyed(activity, foreground);
                    }
                }
            };

    private static final BroadcastReceiver SYSTEM_BROADCAST_RECEIVER =
            new BroadcastReceiver() {
                @Override
                public void onReceive(Context context, Intent intent) {
                    if (!webPlayerEnabled || intent == null || intent.getAction() == null) return;
                    String action = intent.getAction();
                    String reason;
                    if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                        reason = "screen off";
                    } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                        reason = "screen on";
                    } else if (Intent.ACTION_USER_PRESENT.equals(action)) {
                        reason = "user present";
                    } else if (Intent.ACTION_CONFIGURATION_CHANGED.equals(action)) {
                        reason = "configuration changed";
                    } else if (PowerManager.ACTION_POWER_SAVE_MODE_CHANGED.equals(action)) {
                        reason = "power save mode changed";
                    } else if (Intent.ACTION_AIRPLANE_MODE_CHANGED.equals(action)) {
                        reason = "airplane mode changed";
                    } else {
                        return;
                    }
                    SpotifyWebDialog.onSystemStateChanged(reason);
                }
            };

    /** Registers system hooks so playback is re-asserted after app/system state changes. */
    private static void registerSystemHooks(final Context context) {
        synchronized (LOCK) {
            if (systemHooksRegistered) return;
            systemHooksRegistered = true;
        }
        try {
            IntentFilter filter = new IntentFilter();
            filter.addAction(Intent.ACTION_SCREEN_ON);
            filter.addAction(Intent.ACTION_SCREEN_OFF);
            filter.addAction(Intent.ACTION_USER_PRESENT);
            filter.addAction(Intent.ACTION_CONFIGURATION_CHANGED);
            filter.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
            filter.addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED);
            if (Build.VERSION.SDK_INT >= 33) {
                context.registerReceiver(
                        SYSTEM_BROADCAST_RECEIVER, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                context.registerReceiver(SYSTEM_BROADCAST_RECEIVER, filter);
            }
        } catch (Throwable t) {
            Log.w(TAG, "SpotifyRuntime: System broadcast receiver unavailable", t);
        }
        try {
            ConnectivityManager manager =
                    (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (manager != null) {
                manager.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback() {
                    @Override
                    public void onAvailable(Network network) {
                        if (webPlayerEnabled) SpotifyWebDialog.onNetworkStateChanged(true);
                    }

                    @Override
                    public void onLost(Network network) {
                        if (webPlayerEnabled) SpotifyWebDialog.onNetworkStateChanged(false);
                    }
                });
            }
        } catch (Throwable t) {
            Log.w(TAG, "SpotifyRuntime: Network callback unavailable", t);
        }
        try {
            AudioManager audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (audio != null) {
                audio.registerAudioDeviceCallback(new AudioDeviceCallback() {
                    @Override
                    public void onAudioDevicesAdded(AudioDeviceInfo[] addedDevices) {
                        if (webPlayerEnabled) {
                            SpotifyWebDialog.onSystemStateChanged("audio output added");
                        }
                    }

                    @Override
                    public void onAudioDevicesRemoved(AudioDeviceInfo[] removedDevices) {
                        if (webPlayerEnabled) {
                            SpotifyWebDialog.onSystemStateChanged("audio output removed");
                        }
                    }
                }, new Handler(Looper.getMainLooper()));
            }
        } catch (Throwable t) {
            Log.w(TAG, "SpotifyRuntime: Audio device callback unavailable", t);
        }
        try {
            context.registerComponentCallbacks(new ComponentCallbacks2() {
                @Override
                public void onConfigurationChanged(Configuration newConfig) {
                    if (webPlayerEnabled) {
                        SpotifyWebDialog.onSystemStateChanged("configuration changed");
                    }
                }

                @Override
                public void onLowMemory() {
                    if (webPlayerEnabled) SpotifyWebDialog.onMemoryPressure("low");
                }

                @Override
                public void onTrimMemory(int level) {
                    if (webPlayerEnabled) {
                        SpotifyWebDialog.onMemoryPressure("trim " + level);
                    }
                }
            });
        } catch (Throwable t) {
            Log.w(TAG, "SpotifyRuntime: Component callbacks unavailable", t);
        }
    }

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
