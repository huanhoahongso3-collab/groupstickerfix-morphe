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
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.util.Base64;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.webkit.ConsoleMessage;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.ProgressBar;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Combined Spotify web-player session helper for the upgraded WebView flow. */
public final class SpotifyWebDialog {
    private static final String TAG = "SpotifyWebDialog";
    private static final String LOG_TAG = "RevancedXposed";
    private static final String OPEN_SPOTIFY = "https://open.spotify.com";
    private static final String OPEN_SPOTIFY_SLASH = "https://open.spotify.com/";
    private static final String LOGIN_URL =
            "https://accounts.spotify.com/login?continue=https%3A%2F%2Fopen.spotify.com%2F&allow_password=1";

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

    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());
    private static final Runnable KEEPALIVE = new Runnable() {
        @Override
        public void run() {
            WebView view = webView;
            if (view != null) {
                view.evaluateJavascript("1+1", null);
                MAIN_HANDLER.postDelayed(this, 2000L);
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
    private static volatile boolean cookiePassed;
    private static String cachedMajor;
    private static byte[] cachedAdMp3;

    private SpotifyWebDialog() {}

    public static void show(final Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                create(activity);
            }
        });
    }

    public static void destroy() {
        runOnMain(new Runnable() {
            @Override
            public void run() {
                destroyNow();
            }
        });
    }

    /** Tears the dialog down only when it is owned by the Activity being destroyed. */
    public static void destroyIfOwnedBy(final Activity activity) {
        if (activity == null) return;
        runOnMain(new Runnable() {
            @Override
            public void run() {
                if (ownerActivity == activity) {
                    destroyNow();
                }
            }
        });
    }

    private static void destroyNow() {
        Log.i(LOG_TAG, "SpotifyWebDialog: Destroying WebView and stopping playback");
        Dialog current = dialog;
        dialog = null;
        if (current != null) {
            try {
                current.setOnDismissListener(null);
            } catch (Throwable ignored) {}
        }
        cleanupResources();
        if (current != null) {
            try {
                current.dismiss();
            } catch (Throwable ignored) {}
        }
    }

    private static void cleanupResources() {
        MAIN_HANDLER.removeCallbacks(KEEPALIVE);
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

    private static void destroyWebView(WebView view) {
        if (view == null) return;
        try {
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

    private static void create(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        Dialog existing = dialog;
        if (existing != null) {
            if (existing.isShowing()) return;
            destroyNow();
        }
        cookiePassed = false;
        WebView.setWebContentsDebuggingEnabled(true);
        final Dialog d = new Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar);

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

        final WebView view = new WebView(activity);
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
        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(view, true);
        settings.setUserAgentString(desktopUserAgent());
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportMultipleWindows(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        Context appContext = activity.getApplicationContext();
        if (appContext == null) appContext = activity;
        view.addJavascriptInterface(new WebBridge(appContext), "androidBridge");
        view.setWebChromeClient(new ChromeClient(appContext));
        view.setWebViewClient(new Client(appContext));

        root.addView(view, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        d.setContentView(root);

        Window window = d.getWindow();
        if (window != null) {
            window.setLayout(1, 1);
            window.setGravity(8388659);
            window.addFlags(16777216);
            window.setFlags(32, 32);
            window.setFlags(8, 8);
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
                if (dialog == d) {
                    dialog = null;
                    cleanupResources();
                }
            }
        });
        try {
            d.show();
        } catch (Throwable t) {
            if (dialog == d) {
                dialog = null;
                cleanupResources();
            }
            try {
                d.dismiss();
            } catch (Throwable ignored) {}
            Log.w(LOG_TAG, "SpotifyWebDialog: Failed to show dialog", t);
            return;
        }

        String saved = SpotifyPrefs.get(activity).getString(SpotifyPrefs.KEY_WEB_COOKIES, null);
        if (saved == null || saved.isEmpty()) {
            Log.i(LOG_TAG, "dhpOS: No saved cookies, loading login...");
            if (hasSession()) {
                applyUserAgent(view, OPEN_SPOTIFY_SLASH);
                view.loadUrl(OPEN_SPOTIFY_SLASH);
            } else {
                applyUserAgent(view, LOGIN_URL);
                view.loadUrl(LOGIN_URL);
            }
            return;
        }
        CookieManager cookieManager = CookieManager.getInstance();
        for (String part : saved.split(";")) {
            if (!part.trim().isEmpty()) {
                cookieManager.setCookie(OPEN_SPOTIFY, part.trim());
            }
        }
        cookieManager.flush();
        Log.i(LOG_TAG, "dhpOS: Restored cookies, loading open.spotify.com...");
        applyUserAgent(view, OPEN_SPOTIFY_SLASH);
        view.loadUrl(OPEN_SPOTIFY_SLASH);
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
                        window.clearFlags(8);
                        window.clearFlags(32);
                        window.setBackgroundDrawable(new ColorDrawable(Color.BLACK));
                        if (root != null) root.setBackgroundColor(Color.BLACK);
                        if (progress != null) progress.setVisibility(View.VISIBLE);
                    } else {
                        window.setLayout(1, 1);
                        window.setGravity(8388659);
                        window.setFlags(8, 8);
                        window.setFlags(32, 32);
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
        if (context == null || cookiePassed) return;
        try {
            CookieManager manager = CookieManager.getInstance();
            String[] urls = {
                    OPEN_SPOTIFY,
                    "https://accounts.spotify.com",
                    "https://spotify.com"
            };
            LinkedHashMap<String, String> map = new LinkedHashMap<>();
            for (String url : urls) {
                String cookie = manager.getCookie(url);
                if (cookie == null) continue;
                for (String part : cookie.split(";")) {
                    int eq = part.indexOf('=');
                    if (eq <= 0) continue;
                    String key = part.substring(0, eq).trim();
                    String value = part.substring(eq + 1).trim();
                    if (!key.isEmpty()) map.put(key, value);
                }
            }
            String spDc = map.get("sp_dc");
            if (spDc == null) spDc = "";
            if (!spDc.isEmpty() && !cookiePassed) {
                cookiePassed = true;
                StringBuilder joined = new StringBuilder();
                boolean first = true;
                for (Map.Entry<String, String> entry : map.entrySet()) {
                    if (!first) joined.append("; ");
                    first = false;
                    joined.append(entry.getKey()).append('=').append(entry.getValue());
                }
                final String cookieString = joined.toString();
                Log.i(LOG_TAG, "SpotifyWebDialog: Found sp_dc cookie, passing to WebApp via reflection");
                final Context appContext = context.getApplicationContext();
                Thread thread = new Thread(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            Class<?> webApp = Class.forName(
                                    "app.morphe.extension.spotify.misc.fix.WebApp");
                            Method method = webApp.getDeclaredMethod(
                                    "onCookiesCaptured", String.class);
                            method.setAccessible(true);
                            method.invoke(null, cookieString);
                        } catch (Throwable t) {
                            Log.w(LOG_TAG, "SpotifyWebDialog: Failed to call WebApp.onCookiesCaptured via reflection: "
                                    + t.getMessage());
                            try {
                                SharedPreferences prefs = SpotifyPrefs.get(appContext);
                                prefs.edit().putString(SpotifyPrefs.KEY_WEB_COOKIES, cookieString).commit();
                            } catch (Throwable ignored) {}
                        }
                    }
                }, "SpotifyCookieCapture");
                thread.start();
            }
        } catch (Throwable t) {
            Log.w(LOG_TAG, "SpotifyWebDialog: Cookie capture failed: " + t.getMessage());
        }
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
                || endsWithDomain(host, "gstatic.com")
                || endsWithDomain(host, "recaptcha.net");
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

    private static void injectSessionJs(WebView view) {
        if (view == null) return;
        String sessionJs = "(function(){if(!window.chrome)window.chrome={app:{isInstalled:false},runtime:{}};if(window.__morpheSessionHooked)return;window.__morpheSessionHooked=true;var AB=window.androidBridge;var DBG=function(m){try{AB.onIdNotFound('[W]'+m);}catch(e){}};DBG('init');function chkPlay(){try{var p=document.querySelector('[data-testid=\"control-button-playpause\"]');if(p&&p.getAttribute('aria-label')&&p.getAttribute('aria-label').indexOf('Pause')>=0){DBG('play:ok');return;}}catch(e){}chkPlay._r=(chkPlay._r||0)+1;if(chkPlay._r<30)setTimeout(chkPlay,1000);else DBG('play:nf');}setTimeout(chkPlay,3000);DBG('hooks_done');})();";
        view.evaluateJavascript(sessionJs, null);
        view.evaluateJavascript(spoofJs(), null);
    }

    private static void injectHideCss(WebView view) {
        if (view == null) return;
        view.evaluateJavascript("(function() {   var style = document.createElement('style');   style.innerHTML = 'html, body, #main, .Root, #app-mount, .main-view-container { display: none !important; }';   document.head.appendChild(style); })();", null);
        view.evaluateJavascript("(function(){try{var s=document.createElement('style');s.innerHTML='div[role=\"dialog\"][aria-modal=\"true\"],div[data-testid=\"modal-container\"],.GenericModal{display:none!important;}';document.head.appendChild(s);}catch(e){}})();", null);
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
            editor.putBoolean(SpotifyPrefs.KEY_WEB_PLAYBACK, true);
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
            fixLoginUserAgent(view, url);
            lastUrl = url == null ? "" : url;
            captureCookies(context);
            if (url != null && (url.contains("accounts.spotify.com") || url.contains("/login"))) {
                toggleLayout(true);
            }
            if (url != null && url.startsWith(OPEN_SPOTIFY)) {
                toggleLayout(false);
                injectSessionJs(view);
                injectHideCss(view);
            } else {
                injectSessionJs(view);
            }
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            lastUrl = url == null ? "" : url;
            if (url != null && url.startsWith(OPEN_SPOTIFY)) {
                toggleLayout(false);
                injectHideCss(view);
            }
            captureCookies(context);
            CookieManager.getInstance().flush();
            startKeepalive();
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
            final WebView child = new WebView(view.getContext());
            synchronized (CHILD_WEBVIEWS) {
                CHILD_WEBVIEWS.add(child);
            }
            WebSettings childSettings = child.getSettings();
            childSettings.setJavaScriptEnabled(true);
            childSettings.setDomStorageEnabled(true);
            childSettings.setUserAgentString(desktopUserAgent());
            childSettings.setSupportMultipleWindows(true);
            childSettings.setJavaScriptCanOpenWindowsAutomatically(true);
            CookieManager cookies = CookieManager.getInstance();
            cookies.setAcceptCookie(true);
            cookies.setAcceptThirdPartyCookies(child, true);
            child.setWebViewClient(new WebViewClient() {
                @Override
                public void onPageStarted(WebView v, String url, Bitmap favicon) {
                    super.onPageStarted(v, url, favicon);
                    captureCookies(context);
                }

                @Override
                public void onPageFinished(WebView v, String url) {
                    super.onPageFinished(v, url);
                    captureCookies(context);
                }

                @Override
                public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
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
