package dhp.tpl.groupstickerfix.spotify;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Base64;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebViewDatabase;
import android.webkit.WebViewRenderProcess;
import android.webkit.WebViewRenderProcessClient;
import android.widget.LinearLayout;
import android.widget.ProgressBar;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import app.morphe.extension.spotify.misc.fix.WebApp;

/** Combined Spotify web-player session helper for the upgraded WebView flow. */
public final class SpotifyWebDialog {
    private static final String TAG = "SpotifyWebDialog";
    private static final String LOG_TAG = "RevancedXposed";
    private static final String OPEN_SPOTIFY = "https://open.spotify.com";
    private static final String OPEN_SPOTIFY_SLASH = "https://open.spotify.com/";
    private static final String LOGIN_URL =
            "https://accounts.spotify.com/login?continue=https%3A%2F%2Fopen.spotify.com%2F&allow_password=1";
    private static final String COOKIE_SNAPSHOT_HEADER = "v2\n";
    private static final String[] COOKIE_ORIGINS = {
            OPEN_SPOTIFY,
            "https://accounts.spotify.com",
            "https://spotify.com"
    };
    private static final long COOKIE_RESTORE_TIMEOUT_MS = 4000L;

    private static final String AD_MP3_BASE64 =
            "SUQzBAAAAAAAI1RTU0UAAAAPAAADTGF2ZjU5LjI3LjEwMAAAAAAAAAAAAAAA/+NAwAAAAAAAAAAAAEluZm8AAAAPAAAAFgAACcsAHx8fHyoqKioqNTU1NT8/Pz8/SkpKSlVVVVVVX19fX2pqampqdXV1dX9/f39/ioqKipWVlZWVn5+fn5+qqqqqtbW1tbW/v7+/ysrKysrV1dXV39/f39/q6urq9fX19fX/////AAAAAExhdmM1OS4zNwAAAAAAAAAAAAAAACQELwAAAAAAAAnLdlkTZAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAP/jIMQAAAADSAAAAABMQU1FMy4xMDBVVVVVVVVVVVVVTEFNRTMuMTAwVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVV/+MixFsAAANIAAAAAFVVVVVVVVVVVVVVVVVVVVVVVVVVTEFNRTMuMTAwVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVV/+MgxKQAAANIAAAAAFVVVVVVVVVVVVVVVVVVVVVVVVVMQU1FMy4xMDBVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVX/4yLEowAAA0gAAAAAVVVVVVVVVVVVVVVVVVVVVVVVVVVMQU1FMy4xMDBVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVX/4yDEpAAAA0gAAAAAVVVVVVVVVVVVVVVVVVVVVVVVVUxBTUUzLjEwMFVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVf/jIsSjAAADSAAAAABVVVVVVVVVVVVVVVVVVVVVVVVVVUxBTUUzLjEwMFVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVf/jIMSkAAADSAAAAABVVVVVVVVVVVVVVVVVVVVVVVVVTEFNRTMuMTAwVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVV/+MixKMAAANIAAAAAFVVVVVVVVVVVVVVVVVVVVVVVVVVTEFNRTMuMTAwVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVV/+MgxKQAAANIAAAAAFVVVVVVVVVVVVVVVVVVVVVVVVVMQU1FMy4xMDBVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVX/4yLEowAAA0gAAAAAVVVVVVVVVVVVVVVVVVVVVVVVVVVMQU1FMy4xMDBVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVX/4yDEpAAAA0gAAAAAVVVVVVVVVVVVVVVVVVVVVVVVVUxBTUUzLjEwMFVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVf/jIsSjAAADSAAAAABVVVVVVVVVVVVVVVVVVVVVVVVVVUxBTUUzLjEwMFVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVVf";

    private static final String[] AUDIO_AD_PREFIXES = {"adstudio", "/ads/", "/mp3-ad/"};
    private static final String[] TELEMETRY_MARKERS = {
            "google-analytics", "googletagmanager", "doubleclick", "partnerad", "analytics",
            "telemetry", "sentry", "bugsnag", "log-client", "event-tracker", "facebook.net",
            "twitter.com", "crashlytics", "amplitude", "optimizely", "ads-sdk", "ad-logic",
            "ad-engine", "googleads", "amazon-adsystem", "adnxs", "adsystem", "pubads",
            "securepubads", "advertising", "adserver"
    };
    private static final String[] EVENT_PATHS = {
            "/event/", "/events/", "/log/", "/stats/", "/telemetry/", "/error/", "/feedback/"
    };
    private static final Set<String> BLOCKED_ASSET_EXTENSIONS = new HashSet<>(Arrays.asList(
            "png", "jpg", "jpeg", "webp", "gif", "svg", "ico", "woff", "woff2", "ttf", "eot"
    ));

    private static final long KEEPALIVE_INTERVAL_MS = 1000L;
    private static final long IDLE_RELEASE_DELAY_MS = 30000L;
    private static final long TRANSFER_TIMEOUT_MS = 15000L;
    private static final long RENDERER_LOSS_WINDOW_MS = 30000L;
    private static final long RENDERER_PROBE_TIMEOUT_MS = 1500L;
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static int keepaliveTicks;
    private static final Runnable KEEPALIVE = new Runnable() {
        @Override
        public void run() {
            WebView view = webView;
            if (view != null) {
                keepaliveTicks++;
                Context context = view.getContext();
                Context app = context.getApplicationContext();
                Context lockContext = app != null ? app : context;
                if (keepaliveTicks % 10 == 0) {
                    acquirePlaybackLocks(lockContext);
                }
                if (keepaliveTicks % 5 == 0) {
                    captureCookies(lockContext);
                }
                try {
                    view.onResume();
                } catch (Throwable ignored) {}
                try {
                    view.resumeTimers();
                } catch (Throwable ignored) {}
                try {
                    if (keepaliveTicks % 5 == 0) {
                        view.evaluateJavascript(spoofJs(), null);
                        view.evaluateJavascript(resilienceJs(), null);
                        if (lastUrl.startsWith(OPEN_SPOTIFY)) injectHideCss(view);
                    }
                    view.evaluateJavascript(watchdogJs(), null);
                } catch (Throwable ignored) {}
                MAIN_HANDLER.postDelayed(this, KEEPALIVE_INTERVAL_MS);
            } else {
                keepaliveTicks = 0;
            }
        }
    };

    private static volatile Dialog dialog;
    private static volatile WebView webView;
    private static volatile LinearLayout layout;
    private static volatile ProgressBar progressBar;
    private static volatile Activity ownerActivity;
    private static final List<WebView> CHILD_WEBVIEWS = new ArrayList<>();
    private static volatile String lastUrl = "";
    private static volatile String lastCapturedCookieSnapshot;
    private static volatile boolean clearingSession;
    private static volatile int cookieRestoreGeneration;
    private static volatile PowerManager.WakeLock wakeLock;
    private static volatile WifiManager.WifiLock wifiLock;
    private static volatile boolean wasStarted;
    private static volatile boolean mainFrameFailed;
    private static volatile boolean rendererRebuildScheduled;
    private static volatile Activity rendererRebuildActivity;
    private static volatile boolean transferPending;
    private static volatile boolean rendererProbeInFlight;
    private static volatile long rendererLossWindowStart;
    private static volatile int rendererLossCount;
    private static final Runnable RENDERER_REBUILD = new Runnable() {
        @Override
        public void run() {
            rendererRebuildScheduled = false;
            Activity activity = resolveRebuildActivity();
            rendererRebuildActivity = null;
            if (activity != null) {
                Log.i(LOG_TAG, "SpotifyWebDialog: Recreating WebView after renderer loss");
                create(activity, true, "renderer recovery");
            }
        }
    };
    private static final Runnable RENDERER_PROBE_TIMEOUT = new Runnable() {
        @Override
        public void run() {
            if (!rendererProbeInFlight) return;
            rendererProbeInFlight = false;
            Log.w(LOG_TAG, "SpotifyWebDialog: Renderer probe timed out, scheduling recovery");
            handleRendererGone("unresponsive");
        }
    };
    private static final Runnable TRANSFER_TIMEOUT = new Runnable() {
        @Override
        public void run() {
            if (!transferPending) return;
            transferPending = false;
            if (webView == null || dialog != null) return;
            Log.w(LOG_TAG, "SpotifyWebDialog: WebView still detached after transfer timeout, keeping playback alive");
            reassertPlayback("detached transfer timeout", false);
        }
    };
    private static final Runnable IDLE_RELEASE = new Runnable() {
        @Override
        public void run() {
            if (webView != null) return;
            Log.i(LOG_TAG, "SpotifyWebDialog: No WebView after grace period, stopping playback");
            releasePlaybackLocks();
            Context context = SpotifyRuntime.getContext();
            if (context != null) SpotifyPlaybackService.stop(context);
        }
    };
    private static String cachedMajor;
    private static byte[] cachedAdMp3;

    private SpotifyWebDialog() {}

    private static boolean isUsable(Activity activity) {
        return activity != null && !activity.isFinishing() && !activity.isDestroyed();
    }

    private static boolean isMainActivity(Activity activity) {
        return activity != null && activity.getClass().getName().contains("MainActivity");
    }

    private static Activity resolveRebuildActivity() {
        Activity activity = rendererRebuildActivity;
        if (isUsable(activity)) return activity;
        activity = SpotifyRuntime.getForegroundActivity();
        if (isUsable(activity)) return activity;
        activity = ownerActivity;
        return isUsable(activity) ? activity : null;
    }

    public static void show(final Activity activity) {
        if (!isUsable(activity)) return;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                create(activity);
            }
        });
    }

    /** Called on every Activity resume: keeps playback alive, reattaches transferred WebView, or recreates a lost one. */
    public static void onHostResumed(final Activity activity) {
        if (!isUsable(activity)) return;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                if (!isUsable(activity)) return;
                WebView view = webView;
                if (view == null) {
                    if (wasStarted || isMainActivity(activity)) {
                        boolean resume = rendererRebuildScheduled && lastUrl != null
                                && lastUrl.startsWith("https://");
                        create(activity, resume,
                                resume ? "resume after renderer loss" : null);
                    }
                    return;
                }
                Dialog current = dialog;
                if (current == null || !isUsable(ownerActivity)) {
                    attachExisting(activity, "host resumed");
                    return;
                }
                reassertPlayback("host resumed", true);
            }
        });
    }

    /** Keeps playback alive while the host Activity is paused/stopped or another Activity opens. */
    public static void onHostBackground() {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                WebView view = webView;
                if (view == null) return;
                flushCookies(view.getContext());
                reassertPlayback(null, false);
            }
        });
    }

    /** Backwards-compatible foreground entry point. */
    public static void onHostForeground() {
        onHostResumed(SpotifyRuntime.getForegroundActivity());
    }

    /** Re-asserts playback after screen, configuration, power or audio route changes. */
    public static void onSystemStateChanged(final String reason) {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                reassertPlayback(reason, true);
            }
        });
    }

    /** Reconnects the page/media pipeline after network changes without reloading unless needed. */
    public static void onNetworkStateChanged(final boolean available) {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                WebView view = webView;
                if (view == null) return;
                if (available) {
                    reassertPlayback("network available", true);
                    evaluateJs(view, "(function(){try{window.dispatchEvent(new Event('online'));}catch(e){}})();");
                    if (mainFrameFailed && !lastUrl.isEmpty()) {
                        mainFrameFailed = false;
                        try {
                            view.reload();
                        } catch (Throwable ignored) {}
                    }
                } else {
                    reassertPlayback("network lost", false);
                }
            }
        });
    }

    /** Flushes session cookies on low-memory signals and keeps the watchdog alive. */
    public static void onMemoryPressure(final String reason) {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                WebView view = webView;
                if (view == null) return;
                flushCookies(view.getContext());
                if (reason != null && (reason.contains("low") || reason.contains("complete"))) {
                    reassertPlayback("memory pressure (" + reason + ")", false);
                } else {
                    evaluateJs(view, watchdogJs());
                }
            }
        });
    }

    public static void destroy() {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                destroyNow(false, "destroy requested");
            }
        });
    }

    /** Tears the dialog down only when it is owned by the Activity being destroyed. */
    public static void destroyIfOwnedBy(final Activity activity) {
        if (activity == null) return;
        onHostDestroyed(activity, SpotifyRuntime.getForegroundActivity());
    }

    /**
     * Preserves the background service/locks across configuration changes, migrates playback
     * to another resumed Activity when the old host finishes, and stops cleanly when the app exits.
     */
    public static void onHostDestroyed(final Activity activity, final Activity nextActivity) {
        if (activity == null) return;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                if (ownerActivity != activity) return;
                Activity next = nextActivity != null && nextActivity != activity ? nextActivity : null;
                if (!isUsable(next)) {
                    Activity foreground = SpotifyRuntime.getForegroundActivity();
                    if (isUsable(foreground) && foreground != activity) next = foreground;
                    else next = null;
                }
                if (activity.isChangingConfigurations()) {
                    Log.i(LOG_TAG, "SpotifyWebDialog: Preserving WebView across configuration change");
                    Activity target = next != null && next != activity && isUsable(next)
                            ? next : null;
                    transferWebView(target, "configuration change");
                    return;
                }
                if (next != null) {
                    Log.i(LOG_TAG, "SpotifyWebDialog: Migrating WebView playback to resumed Activity");
                    transferWebView(next, "host handoff");
                    return;
                }
                Log.i(LOG_TAG, "SpotifyWebDialog: Keeping WebView playback alive after host Activity destroyed");
                transferWebView(null, activity.isFinishing() ? "host finishing" : "host destroyed");
            }
        });
    }

    /** Removes the live WebView from the dying Activity dialog without destroying it. */
    private static void transferWebView(Activity target, String reason) {
        WebView view = webView;
        Dialog current = dialog;
        dialog = null;
        if (current != null) {
            try {
                current.setOnDismissListener(null);
            } catch (Throwable ignored) {}
        }
        if (view != null) {
            try {
                ViewParent parent = view.getParent();
                if (parent instanceof ViewGroup) {
                    ((ViewGroup) parent).removeView(view);
                }
            } catch (Throwable ignored) {}
            flushCookies(view.getContext());
            try {
                view.onResume();
                view.resumeTimers();
            } catch (Throwable ignored) {}
        }
        if (current != null) {
            try {
                current.dismiss();
            } catch (Throwable ignored) {}
        }
        layout = null;
        progressBar = null;
        ownerActivity = null;
        if (view == null) return;
        if (target != null && isUsable(target)) {
            attachExisting(target, reason);
            return;
        }
        MAIN_HANDLER.removeCallbacks(TRANSFER_TIMEOUT);
        transferPending = true;
        MAIN_HANDLER.postDelayed(TRANSFER_TIMEOUT, TRANSFER_TIMEOUT_MS);
        Log.i(LOG_TAG, "SpotifyWebDialog: WebView detached, waiting for next Activity");
    }

    /** Re-parents the preserved WebView into a fresh 1x1 Dialog owned by the new Activity. */
    private static void attachExisting(final Activity activity, String reason) {
        if (!isUsable(activity)) return;
        WebView existing = webView;
        if (existing == null) {
            create(activity);
            return;
        }
        MAIN_HANDLER.removeCallbacks(IDLE_RELEASE);
        MAIN_HANDLER.removeCallbacks(TRANSFER_TIMEOUT);
        MAIN_HANDLER.removeCallbacks(RENDERER_REBUILD);
        transferPending = false;
        rendererRebuildScheduled = false;
        rendererRebuildActivity = null;
        Dialog current = dialog;
        if (current != null) {
            if (current.isShowing() && ownerActivity == activity && isUsable(ownerActivity)) {
                reassertPlayback(reason, true);
                return;
            }
            try {
                current.setOnDismissListener(null);
            } catch (Throwable ignored) {}
            try {
                current.dismiss();
            } catch (Throwable ignored) {}
            dialog = null;
        }
        try {
            ViewParent parent = existing.getParent();
            if (parent instanceof ViewGroup) {
                ((ViewGroup) parent).removeView(existing);
            }
        } catch (Throwable ignored) {}
        Log.i(LOG_TAG, "SpotifyWebDialog: Reattaching preserved WebView (" + reason + ")");
        final LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.TRANSPARENT);
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        final ProgressBar progress = new ProgressBar(
                activity, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        progress.setVisibility(View.GONE);
        root.addView(progress);
        root.addView(existing, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Context appContext = activity.getApplicationContext();
        if (appContext == null) appContext = activity;
        showDialog(activity, root, progress, existing, appContext);
        if (lastUrl != null && lastUrl.startsWith(OPEN_SPOTIFY)) {
            toggleLayout(false);
        } else if (lastUrl != null && (lastUrl.contains("accounts.spotify.com")
                || lastUrl.contains("/login"))) {
            toggleLayout(true);
        }
        reassertPlayback(reason, true);
    }

    private static void reassertPlayback(String reason, boolean bringFocus) {
        WebView view = webView;
        if (view == null) return;
        Context context = view.getContext();
        Context app = context.getApplicationContext();
        Context appContext = app != null ? app : context;
        ensurePlaybackService(appContext);
        acquirePlaybackLocks(appContext);
        try {
            view.onResume();
        } catch (Throwable ignored) {}
        try {
            view.resumeTimers();
        } catch (Throwable ignored) {}
        if (bringFocus) {
            try {
                view.requestFocus();
            } catch (Throwable ignored) {}
        }
        evaluateJs(view, spoofJs());
        evaluateJs(view, resilienceJs());
        evaluateJs(view, watchdogJs());
        if (lastUrl.startsWith(OPEN_SPOTIFY)) {
            injectHideCss(view);
        }
        startKeepalive();
        if (reason != null) {
            Log.i(LOG_TAG, "SpotifyWebDialog: Reasserting playback (" + reason + ")");
        }
    }

    private static void ensurePlaybackService(Context context) {
        if (context == null) return;
        Context app = context.getApplicationContext();
        if (app == null) app = context;
        SpotifyPlaybackService.start(app);
    }

    private static void flushCookies(Context context) {
        if (context == null) return;
        try {
            if (!clearingSession) captureCookies(context);
            CookieManager.getInstance().flush();
        } catch (Throwable ignored) {}
    }

    /**
     * Called from Spotify's central LogoutService when the native session logs out.
     * Synchronously wipes saved WebView session data, the WebView cookie/storage/form state,
     * and tears down any active playback WebView; the next WebView starts at the login page.
     */
    @SuppressWarnings("deprecation")
    public static void onNativeLogout() {
        final Context context = resolveAppContext();
        clearingSession = true;
        cookieRestoreGeneration++;
        if (context != null) {
            WebApp.clearSession(context);
        }
        runOnMain(new Runnable() {
            @Override
            public void run() {
                try {
                    Log.i(LOG_TAG, "SpotifyWebDialog: Native logout detected, clearing WebView session data");
                    Context ctx = context != null ? context : resolveAppContext();
                    if (ctx != null && context == null) {
                        WebApp.clearSession(ctx);
                    }
                    WebView mainView = webView;
                    if (mainView != null) {
                        try {
                            mainView.stopLoading();
                            mainView.clearCache(true);
                            mainView.clearHistory();
                        } catch (Throwable ignored) {}
                    }
                    List<WebView> children;
                    synchronized (CHILD_WEBVIEWS) {
                        children = new ArrayList<>(CHILD_WEBVIEWS);
                    }
                    for (WebView child : children) {
                        if (child == null) continue;
                        try {
                            child.stopLoading();
                            child.clearCache(true);
                            child.clearHistory();
                        } catch (Throwable ignored) {}
                    }
                    destroyNow(false, "native logout");
                    try {
                        CookieManager manager = CookieManager.getInstance();
                        manager.removeAllCookies(null);
                        manager.flush();
                    } catch (Throwable t) {
                        Log.w(LOG_TAG, "SpotifyWebDialog: Failed clearing WebView cookies: " + t.getMessage());
                    }
                    try {
                        WebStorage.getInstance().deleteAllData();
                    } catch (Throwable t) {
                        Log.w(LOG_TAG, "SpotifyWebDialog: Failed clearing WebView storage: " + t.getMessage());
                    }
                    if (ctx != null) {
                        try {
                            WebViewDatabase database = WebViewDatabase.getInstance(ctx);
                            database.clearFormData();
                            database.clearHttpAuthUsernamePassword();
                            database.clearUsernamePassword();
                        } catch (Throwable t) {
                            Log.w(LOG_TAG, "SpotifyWebDialog: Failed clearing WebView form data: " + t.getMessage());
                        }
                    }
                    lastCapturedCookieSnapshot = null;
                    lastUrl = "";
                    wasStarted = false;
                    mainFrameFailed = false;
                    Log.i(LOG_TAG, "SpotifyWebDialog: WebView session cleared after logout");
                } finally {
                    clearingSession = false;
                }
            }
        });
    }

    private static Context resolveAppContext() {
        Context context = SpotifyRuntime.getContext();
        if (context != null) return context;
        try {
            context = WebApp.SpotifyContextHolder.get();
            if (context != null) return context;
        } catch (Throwable ignored) {}
        Activity activity = ownerActivity;
        if (activity != null) return activity.getApplicationContext();
        return null;
    }

    private static void destroyNow(boolean keepBackground, String reason) {
        Log.i(LOG_TAG, "SpotifyWebDialog: Destroying WebView (" + reason + ")");
        WebView mainView = webView;
        if (mainView != null && !clearingSession) {
            flushCookies(mainView.getContext());
        }
        Dialog current = dialog;
        dialog = null;
        if (current != null) {
            try {
                current.setOnDismissListener(null);
            } catch (Throwable ignored) {}
        }
        cleanupResources(keepBackground);
        if (current != null) {
            try {
                current.dismiss();
            } catch (Throwable ignored) {}
        }
    }

    private static void cleanupResources(boolean keepBackground) {
        MAIN_HANDLER.removeCallbacks(KEEPALIVE);
        MAIN_HANDLER.removeCallbacks(RENDERER_REBUILD);
        MAIN_HANDLER.removeCallbacks(RENDERER_PROBE_TIMEOUT);
        MAIN_HANDLER.removeCallbacks(TRANSFER_TIMEOUT);
        MAIN_HANDLER.removeCallbacks(IDLE_RELEASE);
        keepaliveTicks = 0;
        rendererRebuildScheduled = false;
        rendererRebuildActivity = null;
        transferPending = false;
        rendererProbeInFlight = false;
        if (!keepBackground) {
            releasePlaybackLocks();
            Context context = SpotifyRuntime.getContext();
            if (context != null) SpotifyPlaybackService.stop(context);
        } else {
            MAIN_HANDLER.postDelayed(IDLE_RELEASE, IDLE_RELEASE_DELAY_MS);
        }
        WebView mainView = webView;
        webView = null;
        layout = null;
        progressBar = null;
        ownerActivity = null;
        List<WebView> children;
        synchronized (CHILD_WEBVIEWS) {
            children = new ArrayList<>(CHILD_WEBVIEWS);
            CHILD_WEBVIEWS.clear();
        }
        for (WebView child : children) {
            destroyWebView(child);
        }
        destroyWebView(mainView);
    }

    private static void acquirePlaybackLocks(Context context) {
        if (context == null) return;
        try {
            PowerManager.WakeLock existing = wakeLock;
            if (existing == null || !existing.isHeld()) {
                PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
                if (pm != null) {
                    PowerManager.WakeLock lock = pm.newWakeLock(
                            PowerManager.PARTIAL_WAKE_LOCK, "groupstickerfix:spotify-web");
                    lock.setReferenceCounted(false);
                    lock.acquire();
                    wakeLock = lock;
                    Log.i(LOG_TAG, "SpotifyWebDialog: Acquired playback wake lock");
                }
            }
        } catch (Throwable t) {
            Log.w(LOG_TAG, "SpotifyWebDialog: Wake lock unavailable: " + t.getMessage());
        }
        try {
            WifiManager.WifiLock existing = wifiLock;
            if (existing == null || !existing.isHeld()) {
                WifiManager wm = (WifiManager) context.getSystemService(Context.WIFI_SERVICE);
                if (wm != null) {
                    WifiManager.WifiLock lock = wm.createWifiLock(
                            WifiManager.WIFI_MODE_FULL_HIGH_PERF,
                            "groupstickerfix:spotify-web-wifi");
                    lock.setReferenceCounted(false);
                    lock.acquire();
                    wifiLock = lock;
                    Log.i(LOG_TAG, "SpotifyWebDialog: Acquired playback Wi-Fi lock");
                }
            }
        } catch (Throwable t) {
            Log.w(LOG_TAG, "SpotifyWebDialog: Wi-Fi lock unavailable: " + t.getMessage());
        }
    }

    private static void releasePlaybackLocks() {
        PowerManager.WakeLock currentWake = wakeLock;
        wakeLock = null;
        if (currentWake != null) {
            try {
                if (currentWake.isHeld()) currentWake.release();
            } catch (Throwable ignored) {}
        }
        WifiManager.WifiLock currentWifi = wifiLock;
        wifiLock = null;
        if (currentWifi != null) {
            try {
                if (currentWifi.isHeld()) currentWifi.release();
            } catch (Throwable ignored) {}
        }
    }

    private static void handleRendererGone() {
        handleRendererGone("gone");
    }

    private static void handleRendererGone(final String reason) {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                if (rendererRebuildScheduled) return;
                final Activity activity = resolveRebuildActivity();
                Log.w(LOG_TAG, "SpotifyWebDialog: Renderer lost (" + reason + "), rebuilding WebView");
                long now = SystemClock.elapsedRealtime();
                if (now - rendererLossWindowStart > RENDERER_LOSS_WINDOW_MS) {
                    rendererLossWindowStart = now;
                    rendererLossCount = 0;
                }
                rendererLossCount++;
                long delay = rendererLossCount > 2
                        ? Math.min(750L * rendererLossCount, 4000L)
                        : 750L;
                destroyNow(true, "renderer lost: " + reason);
                if (activity == null) return;
                rendererRebuildScheduled = true;
                rendererRebuildActivity = activity;
                MAIN_HANDLER.postDelayed(RENDERER_REBUILD, delay);
            }
        });
    }

    private static void destroyWebView(WebView view) {
        if (view == null) return;
        try {
            if (view instanceof ResilientWebView) {
                ((ResilientWebView) view).setDestroying(true);
            }
            ViewParent parent = view.getParent();
            if (parent instanceof ViewGroup) {
                ((ViewGroup) parent).removeView(view);
            }
            view.stopLoading();
            view.loadUrl("about:blank");
            view.onPause();
            view.removeAllViews();
            view.destroy();
        } catch (Throwable ignored) {}
    }

    private static void probeRenderer(final WebView view) {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                if (view == null || view != webView) return;
                if (rendererProbeInFlight || rendererRebuildScheduled) return;
                rendererProbeInFlight = true;
                MAIN_HANDLER.removeCallbacks(RENDERER_PROBE_TIMEOUT);
                MAIN_HANDLER.postDelayed(RENDERER_PROBE_TIMEOUT, RENDERER_PROBE_TIMEOUT_MS);
                try {
                    view.evaluateJavascript("(function(){return 'pong';})()",
                            new ValueCallback<String>() {
                                @Override
                                public void onReceiveValue(String value) {
                                    onRendererProbeResult(view, "javascript probe");
                                }
                            });
                } catch (Throwable t) {
                    Log.w(LOG_TAG, "SpotifyWebDialog: Renderer probe failed: " + t.getMessage());
                }
            }
        });
    }

    private static void onRendererProbeResult(final WebView view, final String source) {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                if (!rendererProbeInFlight) return;
                if (view != null && view != webView) return;
                rendererProbeInFlight = false;
                MAIN_HANDLER.removeCallbacks(RENDERER_PROBE_TIMEOUT);
                Log.i(LOG_TAG, "SpotifyWebDialog: Renderer responded (" + source + ")");
                reassertPlayback("renderer responsive", true);
            }
        });
    }

    /** API 29+ renderer responsiveness callbacks, isolated so older Android never verifies them. */
    private static final class Api29 {
        private Api29() {}

        static void configureRenderProcessClient(WebView view) {
            view.setWebViewRenderProcessClient(new WebViewRenderProcessClient() {
                @Override
                public void onRenderProcessResponsive(
                        WebView webView, WebViewRenderProcess rendererProcess
                ) {
                    onRendererProbeResult(webView, "responsive callback");
                }

                @Override
                public void onRenderProcessUnresponsive(
                        WebView webView, WebViewRenderProcess rendererProcess
                ) {
                    Log.w(LOG_TAG, "SpotifyWebDialog: Renderer unresponsive, probing before recovery");
                    probeRenderer(webView);
                }
            });
        }
    }

    /**
     * WebView that keeps telling Chromium it is visible and focused when the host Activity is
     * backgrounded, occluded by another app, or its window visibility is toggled by the system.
     */
    private static final class ResilientWebView extends WebView {
        private boolean destroying;

        ResilientWebView(Context context) {
            super(context);
        }

        void setDestroying(boolean value) {
            destroying = value;
        }

        @Override
        public int getVisibility() {
            return View.VISIBLE;
        }

        @Override
        public int getWindowVisibility() {
            return View.VISIBLE;
        }

        @Override
        public boolean isShown() {
            return true;
        }

        @Override
        protected void onWindowVisibilityChanged(int visibility) {
            super.onWindowVisibilityChanged(View.VISIBLE);
        }

        @Override
        protected void onVisibilityChanged(View changedView, int visibility) {
            super.onVisibilityChanged(changedView, View.VISIBLE);
        }

        @Override
        public void onWindowFocusChanged(boolean hasWindowFocus) {
            super.onWindowFocusChanged(true);
        }

        @Override
        protected void onDetachedFromWindow() {
            if (!destroying) return;
            try {
                super.onDetachedFromWindow();
            } catch (Throwable ignored) {}
        }
    }

    private static void create(Activity activity) {
        create(activity, false, null);
    }

    private static void create(Activity activity, boolean resumeLastUrl, String reason) {
        if (!isUsable(activity)) return;
        Dialog existing = dialog;
        if (existing != null) {
            if (existing.isShowing() && isUsable(ownerActivity)) return;
            destroyNow(true, "replacing stale dialog");
        }
        MAIN_HANDLER.removeCallbacks(IDLE_RELEASE);
        MAIN_HANDLER.removeCallbacks(TRANSFER_TIMEOUT);
        MAIN_HANDLER.removeCallbacks(RENDERER_PROBE_TIMEOUT);
        MAIN_HANDLER.removeCallbacks(RENDERER_REBUILD);
        transferPending = false;
        rendererRebuildScheduled = false;
        rendererRebuildActivity = null;
        rendererProbeInFlight = false;
        mainFrameFailed = false;
        keepaliveTicks = 0;
        wasStarted = true;
        String resumeUrl = "";
        if (resumeLastUrl && lastUrl != null && lastUrl.startsWith("https://")) {
            resumeUrl = lastUrl;
        }
        if (resumeUrl.isEmpty()) {
            lastUrl = OPEN_SPOTIFY_SLASH;
        }
        if (reason != null) {
            Log.i(LOG_TAG, "SpotifyWebDialog: Creating WebView (" + reason + ")");
        }
        WebView.setWebContentsDebuggingEnabled(true);
        final LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.TRANSPARENT);
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final ProgressBar progress = new ProgressBar(
                activity, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        progress.setVisibility(View.GONE);
        root.addView(progress);

        Context appContext = activity.getApplicationContext();
        if (appContext == null) appContext = activity;
        final WebView view = new ResilientWebView(activity);
        view.setFocusable(true);
        view.setFocusableInTouchMode(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                view.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false);
            } catch (Throwable t) {
                Log.w(LOG_TAG, "SpotifyWebDialog: Renderer priority unavailable: " + t.getMessage());
            }
        }
        WebSettings settings = view.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccess(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        if (Build.VERSION.SDK_INT >= 23) {
            try {
                settings.setOffscreenPreRaster(true);
            } catch (Throwable ignored) {}
        }
        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(view, true);
        settings.setUserAgentString(desktopUserAgent());
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportMultipleWindows(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        configureAutofill(view);
        view.addJavascriptInterface(new WebBridge(appContext), "androidBridge");
        view.setWebChromeClient(new ChromeClient(appContext));
        view.setWebViewClient(new Client(appContext));
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                Api29.configureRenderProcessClient(view);
            } catch (Throwable t) {
                Log.w(LOG_TAG, "SpotifyWebDialog: Render process client unavailable: " + t.getMessage());
            }
        }
        root.addView(view, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (!showDialog(activity, root, progress, view, appContext)) return;

        String saved = SpotifyPrefs.get(activity).getString(SpotifyPrefs.KEY_WEB_COOKIES, null);
        if (!resumeUrl.isEmpty()) {
            Log.i(LOG_TAG, "dhpOS: Resuming WebView URL " + resumeUrl);
            restoreSavedCookiesAndLoad(view, saved, resumeUrl);
            return;
        }

        if (saved == null || saved.isEmpty()) {
            Log.i(LOG_TAG, "dhpOS: No saved cookies, loading login...");
            if (hasSession()) {
                loadWebViewUrl(view, OPEN_SPOTIFY_SLASH);
            } else {
                loadWebViewUrl(view, LOGIN_URL);
            }
            return;
        }
        restoreSavedCookiesAndLoad(view, saved, OPEN_SPOTIFY_SLASH);
    }

    private static void loadWebViewUrl(WebView view, String url) {
        if (view == null || url == null || url.isEmpty()) return;
        applyUserAgent(view, url);
        if (isLoginUrl(url)) {
            toggleLayout(true);
        } else if (url.startsWith(OPEN_SPOTIFY)) {
            toggleLayout(false);
        }
        view.loadUrl(url);
    }

    private static void restoreSavedCookiesAndLoad(
            final WebView view, final String saved, final String targetUrl
    ) {
        if (view == null) return;
        final String urlToLoad = targetUrl == null || targetUrl.isEmpty()
                ? OPEN_SPOTIFY_SLASH : targetUrl;
        final LinkedHashMap<String, LinkedHashSet<String>> grouped = parseSavedCookies(saved);
        int total = 0;
        for (LinkedHashSet<String> parts : grouped.values()) total += parts.size();
        if (total == 0) {
            loadWebViewUrl(view, urlToLoad);
            return;
        }
        final CookieManager manager = CookieManager.getInstance();
        manager.setAcceptCookie(true);
        final int generation = ++cookieRestoreGeneration;
        final AtomicInteger remaining = new AtomicInteger(total);
        final AtomicBoolean loaded = new AtomicBoolean(false);
        final Runnable finish = new Runnable() {
            @Override
            public void run() {
                if (!loaded.compareAndSet(false, true)) return;
                if (generation != cookieRestoreGeneration) return;
                if (view != webView) return;
                try {
                    manager.flush();
                } catch (Throwable ignored) {}
                Log.i(LOG_TAG, "dhpOS: Restored cookies, loading " + urlToLoad);
                loadWebViewUrl(view, urlToLoad);
            }
        };
        MAIN_HANDLER.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (loaded.get()) return;
                Log.w(LOG_TAG, "SpotifyWebDialog: Cookie restore timed out, loading " + urlToLoad);
                runOnMain(finish);
            }
        }, COOKIE_RESTORE_TIMEOUT_MS);
        for (Map.Entry<String, LinkedHashSet<String>> entry : grouped.entrySet()) {
            for (String part : entry.getValue()) {
                boolean issued = false;
                try {
                    manager.setCookie(entry.getKey(), part, new ValueCallback<Boolean>() {
                        @Override
                        public void onReceiveValue(Boolean value) {
                            if (remaining.decrementAndGet() <= 0) runOnMain(finish);
                        }
                    });
                    issued = true;
                } catch (Throwable t) {
                    Log.w(LOG_TAG, "SpotifyWebDialog: Failed restoring cookie on "
                            + entry.getKey() + ": " + t.getMessage());
                }
                if (!issued && remaining.decrementAndGet() <= 0) {
                    runOnMain(finish);
                }
            }
        }
    }

    private static LinkedHashMap<String, LinkedHashSet<String>> parseSavedCookies(String saved) {
        LinkedHashMap<String, LinkedHashSet<String>> result = new LinkedHashMap<>();
        if (saved == null || saved.isEmpty()) return result;
        if (saved.startsWith(COOKIE_SNAPSHOT_HEADER)) {
            String body = saved.substring(COOKIE_SNAPSHOT_HEADER.length());
            String[] lines = body.split("\n", -1);
            for (int index = 0; index + 1 < lines.length; index += 2) {
                String origin = lines[index].trim();
                String cookie = lines[index + 1].trim();
                if (origin.isEmpty() || cookie.isEmpty()) continue;
                if (!isSupportedCookieOrigin(origin)) continue;
                addCookieParts(result, origin, cookie);
            }
            return result;
        }
        // Legacy format: one merged "name=value; name=value" string.
        for (String origin : COOKIE_ORIGINS) {
            addCookieParts(result, origin, saved);
        }
        return result;
    }

    private static boolean isSupportedCookieOrigin(String origin) {
        String host = host(origin);
        return host.equals("open.spotify.com")
                || host.equals("accounts.spotify.com")
                || endsWithDomain(host, "spotify.com");
    }

    private static void addCookieParts(
            LinkedHashMap<String, LinkedHashSet<String>> target,
            String origin,
            String cookie
    ) {
        if (cookie == null || cookie.isEmpty()) return;
        LinkedHashSet<String> parts = target.get(origin);
        if (parts == null) {
            parts = new LinkedHashSet<>();
            target.put(origin, parts);
        }
        for (String raw : cookie.split(";")) {
            String part = raw.trim();
            if (part.isEmpty()) continue;
            int eq = part.indexOf('=');
            if (eq <= 0) continue;
            parts.add(part);
        }
    }

    private static String readCookieSnapshot(CookieManager manager) {
        StringBuilder builder = new StringBuilder(COOKIE_SNAPSHOT_HEADER);
        boolean any = false;
        for (String origin : COOKIE_ORIGINS) {
            String cookie;
            try {
                cookie = manager.getCookie(origin);
            } catch (Throwable ignored) {
                continue;
            }
            if (cookie == null) continue;
            cookie = cookie.replace('\r', ' ').replace('\n', ' ').trim();
            if (cookie.isEmpty()) continue;
            builder.append(origin).append('\n').append(cookie).append('\n');
            any = true;
        }
        return any ? builder.toString() : "";
    }

    @SuppressWarnings("deprecation")
    @SuppressLint("NewApi")
    private static void configureAutofill(WebView view) {
        if (view == null) return;
        try {
            WebSettings settings = view.getSettings();
            settings.setSaveFormData(true);
            settings.setSavePassword(true);
        } catch (Throwable t) {
            Log.w(LOG_TAG, "SpotifyWebDialog: Password/form saving unavailable: " + t.getMessage());
        }
        view.setFocusable(true);
        view.setFocusableInTouchMode(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                view.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_YES);
            } catch (Throwable t) {
                Log.w(LOG_TAG, "SpotifyWebDialog: Autofill unavailable: " + t.getMessage());
            }
        }
        Log.i(LOG_TAG, "SpotifyWebDialog: Enabled WebView autofill and password saving");
    }

    private static boolean showDialog(
            final Activity activity,
            final LinearLayout root,
            final ProgressBar progress,
            final WebView view,
            final Context appContext
    ) {
        final Dialog d = new Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar);
        d.setContentView(root);
        Window window = d.getWindow();
        if (window != null) {
            window.setLayout(1, 1);
            window.setGravity(8388659);
            window.addFlags(16777216);
            window.setFlags(32, 32);
            window.setFlags(8, 8);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setDimAmount(0f);
        }
        webView = view;
        layout = root;
        progressBar = progress;
        dialog = d;
        ownerActivity = activity;
        d.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface dlg) {
                if (dialog != d) return;
                dialog = null;
                WebView preserved = webView;
                if (preserved == null || !wasStarted) {
                    layout = null;
                    progressBar = null;
                    ownerActivity = null;
                    cleanupResources(false);
                    return;
                }
                Activity fallback = resolveRebuildActivity();
                Log.w(LOG_TAG, "SpotifyWebDialog: Dialog dismissed unexpectedly, preserving WebView playback");
                try {
                    ViewParent parent = preserved.getParent();
                    if (parent instanceof ViewGroup) {
                        ((ViewGroup) parent).removeView(preserved);
                    }
                } catch (Throwable ignored) {}
                flushCookies(preserved.getContext());
                try {
                    preserved.onResume();
                    preserved.resumeTimers();
                } catch (Throwable ignored) {}
                layout = null;
                progressBar = null;
                ownerActivity = null;
                reassertPlayback("dialog dismissed", false);
                if (fallback != null && isUsable(fallback)) {
                    final Activity target = fallback;
                    MAIN_HANDLER.post(new Runnable() {
                        @Override
                        public void run() {
                            attachExisting(target, "dialog dismissed");
                        }
                    });
                } else {
                    MAIN_HANDLER.removeCallbacks(TRANSFER_TIMEOUT);
                    transferPending = true;
                    MAIN_HANDLER.postDelayed(TRANSFER_TIMEOUT, TRANSFER_TIMEOUT_MS);
                }
            }
        });
        try {
            d.show();
        } catch (Throwable t) {
            if (dialog == d) {
                dialog = null;
            }
            try {
                d.dismiss();
            } catch (Throwable ignored) {}
            Log.w(LOG_TAG, "SpotifyWebDialog: Failed to show dialog", t);
            cleanupResources(false);
            return false;
        }
        acquirePlaybackLocks(appContext);
        ensurePlaybackService(appContext);
        startKeepalive();
        return true;
    }

    private static void runOnMain(Runnable action) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action.run();
        } else {
            MAIN_HANDLER.post(action);
        }
    }

    private static void toggleLayout(final boolean fullscreen) {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                Dialog d = dialog;
                if (d == null || !d.isShowing()) return;
                try {
                    Window window = d.getWindow();
                    if (window == null) return;
                    LinearLayout root = layout;
                    ProgressBar progress = progressBar;
                    if (fullscreen) {
                        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT);
                        window.setGravity(Gravity.CENTER);
                        window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
                        window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL);
                        window.clearFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
                        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                                | WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED);
                        window.setBackgroundDrawable(new ColorDrawable(Color.BLACK));
                        if (root != null) root.setBackgroundColor(Color.BLACK);
                        if (progress != null) progress.setVisibility(View.VISIBLE);
                        WebView view = webView;
                        if (view != null) {
                            view.requestFocus();
                        }
                    } else {
                        window.setLayout(1, 1);
                        window.setGravity(8388659);
                        window.setFlags(8, 8);
                        window.setFlags(32, 32);
                        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
                        window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                        if (root != null) root.setBackgroundColor(Color.TRANSPARENT);
                        if (progress != null) progress.setVisibility(View.GONE);
                    }
                } catch (Exception e) {
                    Log.w(LOG_TAG, "SpotifyWebDialog: Failed to update layout: " + e.getMessage());
                }
            }
        });
    }

    private static void startKeepalive() {
        MAIN_HANDLER.removeCallbacks(KEEPALIVE);
        MAIN_HANDLER.post(KEEPALIVE);
    }

    private static void captureCookies(final Context context) {
        if (context == null || clearingSession) return;
        try {
            CookieManager manager = CookieManager.getInstance();
            String snapshot = readCookieSnapshot(manager);
            if (snapshot.isEmpty() || !hasAuthCookie(snapshot)) return;
            Context appContext = context.getApplicationContext();
            if (appContext == null) appContext = context;
            SharedPreferences prefs = SpotifyPrefs.get(appContext);
            String existing = prefs.getString(SpotifyPrefs.KEY_WEB_COOKIES, null);
            if (snapshot.equals(existing)) {
                lastCapturedCookieSnapshot = snapshot;
                return;
            }
            if (snapshot.equals(lastCapturedCookieSnapshot)) return;
            if (WebApp.saveCookies(appContext, snapshot)) {
                lastCapturedCookieSnapshot = snapshot;
                Log.i(LOG_TAG, "SpotifyWebDialog: Saved updated per-origin Spotify web cookies");
            }
        } catch (Throwable t) {
            Log.w(LOG_TAG, "SpotifyWebDialog: Cookie capture failed: " + t.getMessage());
        }
    }

    private static boolean hasAuthCookie(String snapshot) {
        if (snapshot == null || snapshot.isEmpty()) return false;
        for (String line : snapshot.split("\n")) {
            for (String part : line.split(";")) {
                int eq = part.indexOf('=');
                if (eq <= 0) continue;
                if ("sp_dc".equals(part.substring(0, eq).trim())) {
                    String value = part.substring(eq + 1).trim();
                    if (!value.isEmpty()) return true;
                }
            }
        }
        return false;
    }

    private static boolean hasSession() {
        try {
            String cookie = CookieManager.getInstance().getCookie(OPEN_SPOTIFY);
            return cookie != null && cookie.contains("sp_dc=");
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String host(String url) {
        if (url == null) return "";
        try {
            String host = Uri.parse(url).getHost();
            return host == null ? "" : host;
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static boolean endsWithDomain(String host, String domain) {
        return host.equals(domain) || host.endsWith("." + domain);
    }

    private static boolean isLoginHost(String host) {
        return endsWithDomain(host, "accounts.spotify.com")
                || endsWithDomain(host, "accounts.scdn.co")
                || endsWithDomain(host, "google.com")
                || endsWithDomain(host, "googleusercontent.com")
                || endsWithDomain(host, "gstatic.com")
                || endsWithDomain(host, "recaptcha.net");
    }

    private static boolean isLoginUrl(String url) {
        if (url == null) return false;
        if (isLoginHost(host(url))) return true;
        String lower = url.toLowerCase(Locale.ROOT);
        return lower.contains("/login")
                || lower.contains("/signin")
                || lower.contains("accounts.spotify.com");
    }

    private static boolean shouldSkip(String url, String previousUrl) {
        return isLoginHost(host(url))
                || endsWithDomain(host(previousUrl), "accounts.spotify.com");
    }

    private static String userAgentForUrl(String url) {
        String host = host(url);
        if (endsWithDomain(host, "open.spotify.com")) return desktopUserAgent();
        if (isLoginHost(host)) return mobileUserAgent();
        return null;
    }

    private static void applyUserAgent(WebView view, String url) {
        if (view == null) return;
        String ua = userAgentForUrl(url);
        if (ua == null) return;
        WebSettings settings = view.getSettings();
        if (!ua.equals(settings.getUserAgentString())) {
            settings.setUserAgentString(ua);
        }
    }

    private static void fixLoginUserAgent(WebView view, String url) {
        if (view == null) return;
        if (!endsWithDomain(host(url), "accounts.spotify.com")) return;
        String ua = userAgentForUrl(url);
        if (ua == null) return;
        WebSettings settings = view.getSettings();
        if (ua.equals(settings.getUserAgentString())) return;
        settings.setUserAgentString(ua);
        view.stopLoading();
        view.loadUrl(url);
    }

    static String currentWebViewMajor() {
        String cached = cachedMajor;
        if (cached != null) return cached;
        String major = "142";
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                PackageInfo info = WebView.getCurrentWebViewPackage();
                if (info != null && info.versionName != null) {
                    int dot = info.versionName.indexOf('.');
                    if (dot > 0) major = info.versionName.substring(0, dot);
                }
            }
        } catch (Throwable ignored) {}
        cachedMajor = major;
        return major;
    }

    static String desktopUserAgent() {
        return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/"
                + currentWebViewMajor() + ".0.0.0 Safari/537.36";
    }

    static String mobileUserAgent() {
        return "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/"
                + currentWebViewMajor() + ".0.0.0 Mobile Safari/537.36";
    }

    static String spoofJs() {
        String js = "(function(){try{if(window.__uaSpoofed)return;window.__uaSpoofed=true;var V='@@V@@';var N=Navigator.prototype;function def(k,v){try{Object.defineProperty(N,k,{get:function(){return v;},configurable:true,enumerable:true});}catch(e){}}def('platform','Win32');def('maxTouchPoints',0);var uad={brands:[{brand:'Not A(Brand',version:'99'},{brand:'Google Chrome',version:V},{brand:'Chromium',version:V}],mobile:false,platform:'Windows'};uad.getHighEntropyValues=function(h){return Promise.resolve({brands:uad.brands,mobile:false,platform:'Windows',platformVersion:'10.0.0',architecture:'x86',bitness:'64',uaFullVersion:V+'.0.0.0'});};uad.toJSON=function(){return {brands:uad.brands,mobile:false,platform:'Windows'};};def('userAgentData',uad);try{delete window.androidBridge;}catch(e){}}catch(e){}})();";
        return js.replace("@@V@@", currentWebViewMajor());
    }

    private static void evaluateJs(WebView view, String js) {
        if (view == null || js == null) return;
        try {
            view.evaluateJavascript(js, null);
        } catch (Throwable ignored) {}
    }

    static String resilienceJs() {
        return "(function(){try{\n"
                 + "var doc=document,win=window;\n"
                 + "var setVis=function(){\n"
                 + "  try{\n"
                 + "    var dp=Document.prototype;\n"
                 + "    ['hidden','webkitHidden'].forEach(function(k){\n"
                 + "      try{Object.defineProperty(dp,k,{get:function(){return false;},configurable:true});}catch(e){}\n"
                 + "      try{Object.defineProperty(doc,k,{get:function(){return false;},configurable:true});}catch(e){}\n"
                 + "    });\n"
                 + "    ['visibilityState','webkitVisibilityState'].forEach(function(k){\n"
                 + "      try{Object.defineProperty(dp,k,{get:function(){return 'visible';},configurable:true});}catch(e){}\n"
                 + "      try{Object.defineProperty(doc,k,{get:function(){return 'visible';},configurable:true});}catch(e){}\n"
                 + "    });\n"
                 + "  }catch(e){}\n"
                 + "  try{dp.hasFocus=function(){return true;};}catch(e){}\n"
                 + "  try{doc.hasFocus=function(){return true;};}catch(e){}\n"
                 + "};\n"
                 + "setVis();\n"
                 + "win.__morpheReapplyVisibility=setVis;\n"
                 + "if(!win.__morpheResilience){\n"
                 + "  win.__morpheResilience=true;\n"
                 + "  if(!win.__morpheHeartbeat){\n"
                 + "    win.__morpheHeartbeat=setInterval(function(){\n"
                 + "      try{setVis();}catch(e){}\n"
                 + "      try{if(win.__morpheWatchdog)win.__morpheWatchdog();}catch(e){}\n"
                 + "    },1000);\n"
                 + "  }\n"
                 + "  try{\n"
                 + "    var stop=function(e){try{e.stopImmediatePropagation();}catch(x){}};\n"
                 + "    win.addEventListener('visibilitychange',stop,true);\n"
                 + "    win.addEventListener('webkitvisibilitychange',stop,true);\n"
                 + "    doc.addEventListener('visibilitychange',stop,true);\n"
                 + "    doc.addEventListener('webkitvisibilitychange',stop,true);\n"
                 + "    if(/(^|\\.)open\\.spotify\\.com$/.test(location.hostname)){\n"
                 + "      win.addEventListener('blur',stop,true);\n"
                 + "      doc.addEventListener('blur',stop,true);\n"
                 + "      win.addEventListener('freeze',stop,true);\n"
                 + "      doc.addEventListener('freeze',stop,true);\n"
                 + "      ['pagehide','beforeunload'].forEach(function(ev){\n"
                 + "        var guard=function(e){try{if(win.__morpheShouldPlay&&win.__morpheShouldPlay()){e.stopImmediatePropagation();}}catch(x){}};\n"
                 + "        win.addEventListener(ev,guard,true);\n"
                 + "        doc.addEventListener(ev,guard,true);\n"
                 + "      });\n"
                 + "    }\n"
                 + "  }catch(e){}\n"
                 + "  try{\n"
                 + "    var kick=function(){try{if(win.__morpheWatchdog)win.__morpheWatchdog();}catch(e){}};\n"
                 + "    win.addEventListener('online',function(){setTimeout(kick,400);},true);\n"
                 + "    win.addEventListener('offline',function(){setTimeout(kick,800);},true);\n"
                 + "  }catch(e){}\n"
                 + "  win.__morpheMedia=win.__morpheMedia||[];\n"
                 + "  var media=win.__morpheMedia;\n"
                 + "  var isActive=function(m){\n"
                 + "    try{return !!(m&&!m.paused&&!m.ended);}catch(e){return false;}\n"
                 + "  };\n"
                 + "  var wantsSound=function(m){\n"
                 + "    try{\n"
                 + "      if(isActive(m))return true;\n"
                 + "      if(win.__morpheShouldPlay&&win.__morpheShouldPlay())return true;\n"
                 + "      var now=Date.now();\n"
                 + "      if(win.__morpheProgressAt&&now-win.__morpheProgressAt<3000)return true;\n"
                 + "      return false;\n"
                 + "    }catch(e){return false;}\n"
                 + "  };\n"
                 + "  var fix=function(m,force){\n"
                 + "    try{\n"
                 + "      if(!m)return;\n"
                 + "      if(force||wantsSound(m)){\n"
                 + "        try{if(m.volume<0.01)m.volume=1;}catch(e){}\n"
                 + "        try{if(m.muted)m.muted=false;}catch(e){}\n"
                 + "      }\n"
                 + "    }catch(e){}\n"
                 + "  };\n"
                 + "  win.__morpheFixMedia=fix;\n"
                 + "  var recover=function(m){\n"
                 + "    try{\n"
                 + "      if(!m)return;\n"
                 + "      if(!wantsSound(m))return;\n"
                 + "      var now=Date.now();\n"
                 + "      if(m.__morpheRecoverAt&&now-m.__morpheRecoverAt<5000)return;\n"
                 + "      m.__morpheRecoverAt=now;\n"
                 + "      m.__morpheStuck=0;\n"
                 + "      try{m.load();}catch(e){}\n"
                 + "      try{var p=m.play();if(p&&p.catch)p.catch(function(){});}catch(e){}\n"
                 + "    }catch(e){}\n"
                 + "  };\n"
                 + "  win.__morpheRecoverMedia=recover;\n"
                 + "  var track=function(m){\n"
                 + "    try{\n"
                 + "      if(!m||media.indexOf(m)>=0)return;\n"
                 + "      media.push(m);\n"
                 + "      ['playing','play','volumechange','pause','stalled','waiting','seeking','seeked','timeupdate','canplay','canplaythrough','durationchange','loadedmetadata'].forEach(function(ev){\n"
                 + "        try{\n"
                 + "          m.addEventListener(ev,function(){\n"
                 + "            try{if(ev==='playing'||ev==='play')fix(m,true);else fix(m);}catch(e){}\n"
                 + "          },true);\n"
                 + "        }catch(e){}\n"
                 + "      });\n"
                 + "      try{m.addEventListener('error',function(){recover(m);},true);}catch(e){}\n"
                 + "    }catch(e){}\n"
                 + "  };\n"
                 + "  win.__morpheTrackMedia=track;\n"
                 + "  try{\n"
                 + "    var p=HTMLMediaElement.prototype;\n"
                 + "    if(p&&!p.__morphePlayHooked){\n"
                 + "      p.__morphePlayHooked=true;\n"
                 + "      var op=p.play;\n"
                 + "      p.play=function(){\n"
                 + "        try{track(this);fix(this,true);win.__morpheIntentAt=Date.now();}catch(e){}\n"
                 + "        return op.apply(this,arguments);\n"
                 + "      };\n"
                 + "    }\n"
                 + "  }catch(e){}\n"
                 + "  try{\n"
                 + "    if(win.Audio&&!win.Audio.__morpheHooked){\n"
                 + "      var OA=win.Audio;\n"
                 + "      var NA=function(src){var a=new OA(src);try{track(a);}catch(e){}return a;};\n"
                 + "      NA.prototype=OA.prototype;\n"
                 + "      NA.__morpheHooked=true;\n"
                 + "      win.Audio=NA;\n"
                 + "    }\n"
                 + "  }catch(e){}\n"
                 + "  try{\n"
                 + "    if(!Document.prototype.__morpheCreateHooked){\n"
                 + "      Document.prototype.__morpheCreateHooked=true;\n"
                 + "      var oc=Document.prototype.createElement;\n"
                 + "      Document.prototype.createElement=function(tag,opt){\n"
                 + "        var el=oc.call(this,tag,opt);\n"
                 + "        try{\n"
                 + "          var t=String(tag).toLowerCase();\n"
                 + "          if(t==='audio'||t==='video')track(el);\n"
                 + "        }catch(e){}\n"
                 + "        return el;\n"
                 + "      };\n"
                 + "    }\n"
                 + "  }catch(e){}\n"
                 + "  try{\n"
                 + "    var vs=Object.getOwnPropertyDescriptor(HTMLMediaElement.prototype,'volume');\n"
                 + "    if(vs&&vs.set&&!HTMLMediaElement.prototype.__morpheVolumeHooked){\n"
                 + "      HTMLMediaElement.prototype.__morpheVolumeHooked=true;\n"
                 + "      Object.defineProperty(HTMLMediaElement.prototype,'volume',{\n"
                 + "        configurable:true,\n"
                 + "        get:vs.get,\n"
                 + "        set:function(v){\n"
                 + "          try{\n"
                 + "            if(v===0||v<0.01){\n"
                 + "              if(isActive(this)||(win.__morpheShouldPlay&&win.__morpheShouldPlay()))v=1;\n"
                 + "            }\n"
                 + "          }catch(e){}\n"
                 + "          return vs.set.call(this,v);\n"
                 + "        }\n"
                 + "      });\n"
                 + "    }\n"
                 + "  }catch(e){}\n"
                 + "  try{\n"
                 + "    var mdes=Object.getOwnPropertyDescriptor(HTMLMediaElement.prototype,'muted');\n"
                 + "    if(mdes&&mdes.set&&!HTMLMediaElement.prototype.__morpheMutedHooked){\n"
                 + "      HTMLMediaElement.prototype.__morpheMutedHooked=true;\n"
                 + "      Object.defineProperty(HTMLMediaElement.prototype,'muted',{\n"
                 + "        configurable:true,\n"
                 + "        get:mdes.get,\n"
                 + "        set:function(v){\n"
                 + "          try{\n"
                 + "            if(v&&(isActive(this)||(win.__morpheShouldPlay&&win.__morpheShouldPlay())))v=false;\n"
                 + "          }catch(e){}\n"
                 + "          return mdes.set.call(this,v);\n"
                 + "        }\n"
                 + "      });\n"
                 + "    }\n"
                 + "  }catch(e){}\n"
                 + "  try{\n"
                 + "    var ms=window.navigator&&navigator.mediaSession;\n"
                 + "    if(ms){\n"
                 + "      var d=Object.getOwnPropertyDescriptor(Object.getPrototypeOf(ms),'playbackState');\n"
                 + "      if(d&&d.set&&!ms.__morpheHooked){\n"
                 + "        ms.__morpheHooked=true;\n"
                 + "        Object.defineProperty(ms,'playbackState',{\n"
                 + "          configurable:true,\n"
                 + "          get:d.get,\n"
                 + "          set:function(v){win.__morphePlaybackState=v;return d.set.call(this,v);}\n"
                 + "        });\n"
                 + "      }\n"
                 + "    }\n"
                 + "  }catch(e){}\n"
                 + "  try{\n"
                 + "    var AC=win.AudioContext||win.webkitAudioContext;\n"
                 + "    if(AC&&!AC.__morpheHooked){\n"
                 + "      var OAC=AC;\n"
                 + "      var NAC=function(){\n"
                 + "        var args=Array.prototype.slice.call(arguments);\n"
                 + "        var ctx=new (Function.prototype.bind.apply(OAC,[null].concat(args)))();\n"
                 + "        try{\n"
                 + "          win.__morpheAudioContexts=win.__morpheAudioContexts||[];\n"
                 + "          win.__morpheAudioContexts.push(ctx);\n"
                 + "          ctx.addEventListener('statechange',function(){\n"
                 + "            try{if(ctx.state==='suspended'&&win.__morpheShouldPlay&&win.__morpheShouldPlay())ctx.resume();}catch(e){}\n"
                 + "          });\n"
                 + "        }catch(e){}\n"
                 + "        return ctx;\n"
                 + "      };\n"
                 + "      NAC.prototype=OAC.prototype;\n"
                 + "      try{Object.setPrototypeOf(NAC,OAC);}catch(e){}\n"
                 + "      NAC.__morpheHooked=true;\n"
                 + "      win.AudioContext=NAC;\n"
                 + "      if(win.webkitAudioContext)win.webkitAudioContext=NAC;\n"
                 + "    }\n"
                 + "  }catch(e){}\n"
                 + "}\n"
                 + "win.__morpheShouldPlay=function(){\n"
                 + "  try{\n"
                 + "    var btn=doc.querySelector('[data-testid=\"control-button-playpause\"]');\n"
                 + "    var label=btn?((btn.getAttribute('aria-label')||'')+' '+(btn.getAttribute('title')||'')):'';\n"
                 + "    if(/(paus|jeda|pozastav|tauko|sz\\u00fcnet|t\\u1ea1m d\\u1eebng|d\\u1eebng|duraklat|\\u043f\\u0430\\u0443\\u0437\\u0430|\\u4e00\\u6642\\u505c\\u6b62|\\uc77c\\uc2dc\\uc911\\uc9c0|\\u6682\\u505c|\\u66ab\\u505c|\\u0625\\u064a\\u0642\\u0627\\u0641|\\u0930\\u094b\\u0915\\u0947\\u0902|\\u03c0\\u03b1\\u03cd\\u03c3\\u03b7|\\u05d4\\u05e9\\u05d4\\u05d4|\\u0e2b\\u0e22\\u0e38\\u0e14\\u0e0a\\u0e31\\u0e48\\u0e27\\u0e04\\u0e23\\u0e32\\u0e27)/i.test(label))return true;\n"
                 + "  }catch(e){}\n"
                 + "  try{\n"
                 + "    var arr=win.__morpheMedia||[];\n"
                 + "    for(var i=0;i<arr.length;i++){\n"
                 + "      var m=arr[i];\n"
                 + "      if(m&&!m.paused&&!m.ended)return true;\n"
                 + "    }\n"
                 + "  }catch(e){}\n"
                 + "  try{\n"
                 + "    var btn2=doc.querySelector('[data-testid=\"control-button-playpause\"]');\n"
                 + "    var label2=btn2?((btn2.getAttribute('aria-label')||'')+' '+(btn2.getAttribute('title')||'')):'';\n"
                 + "    if(/(play|reproduc|reproduz|abspiel|wiedergabe|lecture|\\u00f6rat|ch\\u01a1i|ph\\u00e1t|\\u0441\\u043b\\u0443\\u0448\\u0430\\u0442\\u044c|\\u518d\\u751f|\\uc7ac\\uc0dd|\\u64ad\\u653e|\\u062a\\u0634\\u063a\\u064a\\u0644|\\u091a\\u0932\\u093e\\u090f\\u0902)/i.test(label2))return false;\n"
                 + "  }catch(e){}\n"
                 + "  try{\n"
                 + "    if(win.__morphePlaybackState==='playing')return true;\n"
                 + "    if(win.__morphePlaybackState==='paused')return false;\n"
                 + "    if(window.navigator&&navigator.mediaSession){\n"
                 + "      var st=navigator.mediaSession.playbackState;\n"
                 + "      if(st==='playing')return true;\n"
                 + "      if(st==='paused')return false;\n"
                 + "    }\n"
                 + "  }catch(e){}\n"
                 + "  return false;\n"
                 + "};\n"
                 + "win.__morpheWatchdog=function(){\n"
                 + "  try{\n"
                 + "    try{if(win.__morpheReapplyVisibility)win.__morpheReapplyVisibility();}catch(e){}\n"
                 + "    var media=win.__morpheMedia=win.__morpheMedia||[];\n"
                 + "    try{\n"
                 + "      var nodes=doc.querySelectorAll('audio,video');\n"
                 + "      for(var n=0;n<nodes.length;n++)win.__morpheTrackMedia(nodes[n]);\n"
                 + "    }catch(e){}\n"
                 + "    var shouldPlay=win.__morpheShouldPlay();\n"
                 + "    var anyPlaying=false,candidate=false,audible=false,now=Date.now();\n"
                 + "    for(var i=0;i<media.length;i++){\n"
                 + "      var m=media[i];\n"
                 + "      if(!m)continue;\n"
                 + "      try{\n"
                 + "        var active=!m.paused&&!m.ended;\n"
                 + "        if(active){\n"
                 + "          anyPlaying=true;\n"
                 + "          var t=m.currentTime;\n"
                 + "          if(typeof m.__morpheTime==='number'){\n"
                 + "            if(t>m.__morpheTime+0.05){m.__morpheProgressAt=now;win.__morpheProgressAt=now;m.__morpheStuck=0;}\n"
                 + "            else m.__morpheStuck=(m.__morpheStuck||0)+1;\n"
                 + "          }\n"
                 + "          m.__morpheTime=t;\n"
                 + "          if(!m.__morpheProgressAt)m.__morpheProgressAt=now;\n"
                 + "          if(m.volume<0.01||m.muted)win.__morpheFixMedia(m,true);\n"
                 + "          else if(shouldPlay)win.__morpheFixMedia(m,false);\n"
                 + "          if(m.error&&win.__morpheRecoverMedia)win.__morpheRecoverMedia(m);\n"
                 + "          if(!m.muted&&m.volume>0.01)audible=true;\n"
                 + "          if(m.__morpheStuck>=4){\n"
                 + "            m.__morpheStuck=0;\n"
                 + "            try{var sp=m.play();if(sp&&sp.catch)sp.catch(function(){});}catch(e){}\n"
                 + "          }\n"
                 + "        }else{\n"
                 + "          if(shouldPlay)win.__morpheFixMedia(m,false);\n"
                 + "          m.__morpheTime=undefined;\n"
                 + "          m.__morpheStuck=0;\n"
                 + "        }\n"
                 + "        if(m.readyState>=2&&!m.ended&&(m.currentSrc||m.src))candidate=true;\n"
                 + "      }catch(e){}\n"
                 + "    }\n"
                 + "    try{\n"
                 + "      var ctxs=win.__morpheAudioContexts||[];\n"
                 + "      for(var c=0;c<ctxs.length;c++){\n"
                 + "        var ctx=ctxs[c];\n"
                 + "        if(ctx&&ctx.state==='suspended'&&shouldPlay){try{ctx.resume();}catch(e){}}\n"
                 + "      }\n"
                 + "    }catch(e){}\n"
                 + "    if(shouldPlay&&(!anyPlaying||!audible)&&candidate)win.__morpheStall=(win.__morpheStall||0)+1;\n"
                 + "    else if(shouldPlay&&anyPlaying&&!audible)win.__morpheStall=1;\n"
                 + "    else win.__morpheStall=0;\n"
                 + "    if(win.__morpheStall>=2){\n"
                 + "      win.__morpheStall=0;\n"
                 + "      for(var j=0;j<media.length;j++){\n"
                 + "        var x=media[j];\n"
                 + "        try{\n"
                 + "          if(shouldPlay&&x&&x.ended===false&&x.readyState>=2&&(x.currentSrc||x.src)){\n"
                 + "            if(x.volume<0.01)x.volume=1;\n"
                 + "            if(x.muted)x.muted=false;\n"
                 + "            if(x.paused){\n"
                 + "              var pr=x.play();\n"
                 + "              if(pr&&pr.catch)pr.catch(function(){});\n"
                 + "            }\n"
                 + "          }\n"
                 + "        }catch(e){}\n"
                 + "      }\n"
                 + "    }\n"
                 + "  }catch(e){}\n"
                 + "};\n"
                 + "}catch(e){}\n"
                 + "})();\n";
    }

    static String watchdogJs() {
        return "(function(){try{if(window.__morpheWatchdog)window.__morpheWatchdog();}catch(e){}})();";
    }

    private static void injectSessionJs(WebView view) {
        if (view == null) return;
        String sessionJs = "(function(){if(!window.chrome)window.chrome={app:{isInstalled:false},runtime:{}};if(window.__morpheSessionHooked)return;window.__morpheSessionHooked=true;var AB=window.androidBridge;var DBG=function(m){try{AB.onIdNotFound('[W]'+m);}catch(e){}};DBG('init');function chkPlay(){try{var p=document.querySelector('[data-testid=\"control-button-playpause\"]');if(p&&p.getAttribute('aria-label')&&p.getAttribute('aria-label').indexOf('Pause')>=0){DBG('play:ok');return;}}catch(e){}chkPlay._r=(chkPlay._r||0)+1;if(chkPlay._r<30)setTimeout(chkPlay,1000);else DBG('play:nf');}setTimeout(chkPlay,3000);DBG('hooks_done');})();";
        view.evaluateJavascript(sessionJs, null);
        evaluateJs(view, spoofJs());
        evaluateJs(view, resilienceJs());
        evaluateJs(view, watchdogJs());
    }

    private static void injectHideCss(WebView view) {
        if (view == null) return;
        evaluateJs(view, "(function(){try{if(document.getElementById('__morphe_hide_css'))return;var style=document.createElement('style');style.id='__morphe_hide_css';style.innerHTML='html, body, #main, .Root, #app-mount, .main-view-container { opacity: 0 !important; pointer-events: none !important; background: transparent !important; }';document.head.appendChild(style);}catch(e){}})();");
        evaluateJs(view, "(function(){try{if(document.getElementById('__morphe_hide_dialog_css'))return;var s=document.createElement('style');s.id='__morphe_hide_dialog_css';s.innerHTML='div[role=\"dialog\"][aria-modal=\"true\"],div[data-testid=\"modal-container\"],.GenericModal{display:none!important;}';document.head.appendChild(s);}catch(e){}})();");
    }

    private static WebResourceResponse emptyResponse(String mime) {
        return new WebResourceResponse(mime, "UTF-8", 200, "OK", null,
                new ByteArrayInputStream(new byte[0]));
    }

    private static byte[] adMp3() {
        byte[] cached = cachedAdMp3;
        if (cached != null) return cached;
        synchronized (SpotifyWebDialog.class) {
            if (cachedAdMp3 == null) {
                cachedAdMp3 = Base64.decode(AD_MP3_BASE64, Base64.DEFAULT);
            }
            return cachedAdMp3;
        }
    }

    private static WebResourceResponse audioAdResponse() {
        byte[] bytes = adMp3();
        LinkedHashMap<String, String> headers = new LinkedHashMap<>();
        headers.put("Access-Control-Allow-Origin", "*");
        headers.put("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
        headers.put("Access-Control-Allow-Headers", "*");
        headers.put("Content-Length", String.valueOf(bytes.length));
        return new WebResourceResponse("audio/mpeg", "UTF-8", 200, "OK", headers,
                new ByteArrayInputStream(bytes));
    }

    private static void handleDeviceCapture(Context context, WebResourceRequest request, String url) {
        if (clearingSession) return;
        int marker = url.indexOf("/hobs_");
        if (marker < 0) return;
        String rest = url.substring(marker + "/hobs_".length());
        int end = rest.length();
        int question = rest.indexOf('?');
        if (question >= 0) end = Math.min(end, question);
        int slash = rest.indexOf('/');
        if (slash >= 0) end = Math.min(end, slash);
        if (end <= 0) return;
        String deviceId = "hobs_" + rest.substring(0, end);
        Log.i(LOG_TAG, "dhpOS: Captured Device ID: " + deviceId);
        try {
            SharedPreferences.Editor editor = SpotifyPrefs.get(context).edit();
            editor.putString(SpotifyPrefs.KEY_WEB_DEVICE_ID, deviceId);
            editor.commit();
        } catch (Throwable ignored) {}
        Log.i(LOG_TAG, "SpotifyWebConnect: Successfully saved Web Device ID: " + deviceId);
        postWebPlayerReady();
    }

    private static void postWebPlayerReady() {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                Log.i(LOG_TAG, "Web Player Ready");
            }
        });
    }

    private static final class Client extends WebViewClient {
        private final Context context;

        Client(Context context) {
            this.context = context;
        }

        @Override
        public void onPageStarted(WebView view, String url, Bitmap favicon) {
            super.onPageStarted(view, url, favicon);
            mainFrameFailed = false;
            fixLoginUserAgent(view, url);
            lastUrl = url == null ? "" : url;
            captureCookies(context);
            evaluateJs(view, resilienceJs());
            if (isLoginUrl(url)) {
                toggleLayout(true);
            } else if (url != null && url.startsWith(OPEN_SPOTIFY)) {
                toggleLayout(false);
                injectSessionJs(view);
                injectHideCss(view);
            } else {
                injectSessionJs(view);
            }
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            mainFrameFailed = false;
            lastUrl = url == null ? "" : url;
            if (isLoginUrl(url)) {
                toggleLayout(true);
            } else if (url != null && url.startsWith(OPEN_SPOTIFY)) {
                toggleLayout(false);
                injectHideCss(view);
            }
            injectSessionJs(view);
            evaluateJs(view, resilienceJs());
            evaluateJs(view, watchdogJs());
            captureCookies(context);
            CookieManager.getInstance().flush();
            startKeepalive();
        }

        @Override
        public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            handleRendererGone(detail != null && detail.didCrash() ? "crash" : "gone");
            return true;
        }

        @SuppressWarnings("deprecation")
        @Override
        public void onReceivedError(
                WebView view, int errorCode, String description, String failingUrl
        ) {
            super.onReceivedError(view, errorCode, description, failingUrl);
            if (failingUrl != null && (failingUrl.startsWith(OPEN_SPOTIFY)
                    || failingUrl.startsWith("https://accounts.spotify.com"))) {
                mainFrameFailed = true;
                Log.w(LOG_TAG, "SpotifyWebDialog: Main frame load error " + errorCode
                        + ": " + description);
            }
        }

        @Override
        public void onReceivedError(
                WebView view, WebResourceRequest request, WebResourceError error
        ) {
            super.onReceivedError(view, request, error);
            if (request != null && request.isForMainFrame()) {
                mainFrameFailed = true;
                int code = error != null ? error.getErrorCode() : 0;
                CharSequence desc = error != null ? error.getDescription() : "";
                Log.w(LOG_TAG, "SpotifyWebDialog: Main frame load error " + code
                        + ": " + desc);
            }
        }

        @Override
        public void onReceivedHttpError(
                WebView view,
                WebResourceRequest request,
                WebResourceResponse errorResponse
        ) {
            super.onReceivedHttpError(view, request, errorResponse);
            if (errorResponse == null) return;
            int code = errorResponse.getStatusCode();
            String url = "";
            if (request != null && request.getUrl() != null) {
                url = request.getUrl().toString();
            }
            if (code == 429 && url.contains("widevine-license")) {
                Log.i(LOG_TAG, "SpotifyWebDialog: Widevine license rate limited (429 Too Many Requests)");
            } else if (code == 402 && url.contains("player/command")) {
                Log.i(LOG_TAG, "SpotifyWebDialog: Connect command refused (402 COMMAND_FAILED)");
            }
        }

        @SuppressLint("NewApi")
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            if (request == null || request.getUrl() == null) {
                return super.shouldInterceptRequest(view, request);
            }
            String url = request.getUrl().toString();
            if (url == null) return super.shouldInterceptRequest(view, request);
            if (request.isForMainFrame()) lastUrl = url;
            if (shouldSkip(url, lastUrl)) {
                return super.shouldInterceptRequest(view, request);
            }

            String lower = url.toLowerCase(Locale.ROOT);
            boolean audioAd = false;
            for (String prefix : AUDIO_AD_PREFIXES) {
                if (lower.contains(prefix)) {
                    if (lower.contains(".mp3") || lower.contains("audio")) audioAd = true;
                    break;
                }
            }
            if (audioAd) {
                Log.i(LOG_TAG, "AdBlock: Sniping Audio Ad -> " + url);
                return audioAdResponse();
            }

            if (url.contains("/connect-state/v1/devices/hobs_")) {
                handleDeviceCapture(context, request, url);
            }

            for (String marker : TELEMETRY_MARKERS) {
                if (lower.contains(marker)) return emptyResponse("text/javascript");
            }
            for (String marker : EVENT_PATHS) {
                if (lower.contains(marker)) return emptyResponse("application/json");
            }
            if (lastUrl.startsWith(OPEN_SPOTIFY)) {
                int dot = lower.lastIndexOf('.');
                String extension = dot < 0 ? "" : lower.substring(dot + 1);
                if (BLOCKED_ASSET_EXTENSIONS.contains(extension)) {
                    return emptyResponse("image/png");
                }
                if (lower.contains(".css")) return emptyResponse("text/css");
            }
            return super.shouldInterceptRequest(view, request);
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            if (request != null && request.getUrl() != null) {
                String url = request.getUrl().toString();
                applyUserAgent(view, url);
                captureCookies(context);
            }
            return false;
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, String url) {
            if (url != null) applyUserAgent(view, url);
            captureCookies(context);
            return false;
        }
    }

    private static final class WebBridge {
        private final Context context;

        WebBridge(Context context) {
            this.context = context;
        }

        @JavascriptInterface
        public void onIdFound(String raw) {
            if (clearingSession) return;
            String id = raw == null ? "" : raw.replace("\"", "");
            try {
                SharedPreferences.Editor editor = SpotifyPrefs.get(context).edit();
                editor.putString(SpotifyPrefs.KEY_WEB_DEVICE_ID, id);
                editor.commit();
            } catch (Throwable ignored) {}
            Log.i(LOG_TAG, "SpotifyWebConnect: Successfully saved Web Device ID: " + id);
            postWebPlayerReady();
        }

        @JavascriptInterface
        public void onIdNotFound(String message) {
            Log.i(LOG_TAG, message == null ? "" : message);
        }
    }

    private static final class ChromeClient extends WebChromeClient {
        private final Context context;

        ChromeClient(Context context) {
            this.context = context;
        }

        @Override
        public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
            return true;
        }

        @Override
        public boolean onCreateWindow(
                WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg
        ) {
            Context childContext = isUsable(ownerActivity) ? ownerActivity : view.getContext();
            final WebView child = new WebView(childContext);
            synchronized (CHILD_WEBVIEWS) {
                CHILD_WEBVIEWS.add(child);
            }
            WebSettings childSettings = child.getSettings();
            childSettings.setJavaScriptEnabled(true);
            childSettings.setDomStorageEnabled(true);
            childSettings.setDatabaseEnabled(true);
            childSettings.setSaveFormData(true);
            childSettings.setUserAgentString(desktopUserAgent());
            childSettings.setSupportMultipleWindows(true);
            childSettings.setJavaScriptCanOpenWindowsAutomatically(true);
            childSettings.setMediaPlaybackRequiresUserGesture(false);
            configureAutofill(child);
            CookieManager cookies = CookieManager.getInstance();
            cookies.setAcceptCookie(true);
            cookies.setAcceptThirdPartyCookies(child, true);
            child.setWebViewClient(new WebViewClient() {
                @Override
                public void onPageStarted(WebView v, String url, Bitmap favicon) {
                    super.onPageStarted(v, url, favicon);
                    applyUserAgent(v, url);
                    if (isLoginUrl(url)) {
                        toggleLayout(true);
                    }
                    captureCookies(context);
                }

                @Override
                public void onPageFinished(WebView v, String url) {
                    super.onPageFinished(v, url);
                    if (isLoginUrl(url)) {
                        toggleLayout(true);
                    } else if (url != null && url.startsWith(OPEN_SPOTIFY)) {
                        toggleLayout(false);
                    }
                    captureCookies(context);
                }

                @Override
                public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                    if (request != null && request.getUrl() != null) {
                        applyUserAgent(v, request.getUrl().toString());
                    }
                    captureCookies(context);
                    return false;
                }
            });
            child.setWebChromeClient(new WebChromeClient() {
                @Override
                public void onCloseWindow(WebView v) {
                    if (v == null) return;
                    synchronized (CHILD_WEBVIEWS) {
                        CHILD_WEBVIEWS.remove(v);
                    }
                    destroyWebView(v);
                }
            });
            ViewParent parent = view.getParent();
            if (parent instanceof ViewGroup) {
                ((ViewGroup) parent).addView(child, new ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                child.bringToFront();
                child.requestFocus();
            }
            Object obj = resultMsg != null ? resultMsg.obj : null;
            if (obj instanceof WebView.WebViewTransport) {
                ((WebView.WebViewTransport) obj).setWebView(child);
            }
            if (resultMsg != null) resultMsg.sendToTarget();
            return true;
        }

        @Override
        public void onPermissionRequest(PermissionRequest request) {
            if (request != null) {
                request.grant(request.getResources());
            }
        }
    }
}
