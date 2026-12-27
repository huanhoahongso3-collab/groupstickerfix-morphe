package dhp.tpl.groupstickerfix.spotify;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.graphics.Rect;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.GestureDetector;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.accessibility.AccessibilityNodeInfo;

import java.lang.ref.WeakReference;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.WeakHashMap;

import app.morphe.extension.spotify.misc.fix.WebApp;

/** Runtime bootstrap, lifecycle hooks, profile long-press handling and window callback guards. */
public final class SpotifyRuntime {
    private static final String TAG = "RevancedXposed";
    private static final Object LOCK = new Object();

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile Context appContext;
    private static volatile boolean initialized;
    private static volatile boolean lifecycleRegistered;

    private static final WeakHashMap<Activity, ViewTreeObserver.OnGlobalLayoutListener> LAYOUT_LISTENERS =
            new WeakHashMap<>();
    private static final WeakHashMap<View, Boolean> HOOKED_VIEWS = new WeakHashMap<>();

    private static final String[] PROFILE_VIEW_IDS = {
            "profile_image", "profile_button", "actionbar_item_profile",
            "privacy_settings_button", "actionbar_item_settings", "avatar",
            "user_avatar", "faceview", "faceheader_image", "faceheader",
            "profile_title", "edit_picture_faceview"
    };
    private static final String[] TOUCH_PROFILE_IDS = {
            "profile_image", "avatar", "user_avatar", "faceview", "actionbar_item_profile"
    };

    // Long-press touch tracking state (mirrors the upstream va state machine).
    private static boolean swallowAfterLongPress;
    private static boolean longPressArmed;
    private static long lastEventDownTime = -1L;
    private static long lastEventTime = -1L;
    private static float downRawX;
    private static float downRawY;
    private static long touchDownTime;
    private static Rect pressTargetRect;
    private static Activity pressActivity;
    private static Runnable pressRunnable;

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
            SpotifyPrefs.writeDefaults(context);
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
        initialized = true;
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
                    installWindowCallback(activity);
                }

                @Override
                public void onActivityStarted(Activity activity) {
                    installWindowCallback(activity);
                }

                @Override
                public void onActivityResumed(final Activity activity) {
                    installWindowCallback(activity);
                    Log.i(TAG, "[REVANCED_SETTINGS] Activity ready: "
                            + activity.getClass().getSimpleName()
                            + " (pkg=" + activity.getPackageName() + ")");
                    if (activity.getClass().getName().contains("MainActivity")
                            && SpotifyPrefs.webPlaybackEnabled(activity)) {
                        activity.runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                if (!activity.isFinishing() && !activity.isDestroyed()) {
                                    SpotifyWebDialog.show(activity);
                                }
                            }
                        });
                    }
                    installLayoutScanner(activity);
                }

                @Override
                public void onActivityPaused(Activity activity) {}

                @Override
                public void onActivityStopped(Activity activity) {}

                @Override
                public void onActivitySaveInstanceState(Activity activity, Bundle outState) {}

                @Override
                public void onActivityDestroyed(Activity activity) {
                    ViewTreeObserver.OnGlobalLayoutListener listener;
                    synchronized (LAYOUT_LISTENERS) {
                        listener = LAYOUT_LISTENERS.remove(activity);
                    }
                    if (listener != null) {
                        try {
                            Window window = activity.getWindow();
                            View decor = window != null ? window.getDecorView() : null;
                            if (decor != null) {
                                ViewTreeObserver vto = decor.getViewTreeObserver();
                                if (vto != null && vto.isAlive()) {
                                    vto.removeOnGlobalLayoutListener(listener);
                                }
                            }
                        } catch (Throwable ignored) {}
                    }
                    if (pressActivity == activity) {
                        cancelPendingLongPress();
                    }
                    unwrapWindowCallback(activity);
                    SpotifySettingsDialog.dismissIfOwnedBy(activity);
                    SpotifyWebDialog.destroyIfOwnedBy(activity);
                }
            };

    // --- Window.Callback proxy ---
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
            Log.w(TAG, "[REVANCED_SETTINGS] Failed wrapping Window.Callback", t);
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
            if (args != null && args.length == 1) {
                Activity activity = activityRef.get();
                if (activity != null) {
                    if ("dispatchTouchEvent".equals(name) && args[0] instanceof MotionEvent) {
                        if (handleTouchEvent(activity, (MotionEvent) args[0])) {
                            return Boolean.TRUE;
                        }
                    } else if ("dispatchKeyEvent".equals(name) && args[0] instanceof KeyEvent) {
                        if (handleKeyEvent(activity, (KeyEvent) args[0])) {
                            return Boolean.TRUE;
                        }
                    }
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
        if (!SpotifyPrefs.webPlaybackEnabled(activity)) return false;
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

    private static boolean handleTouchEvent(Activity activity, MotionEvent event) {
        if (activity == null || event == null) return false;
        int action = event.getActionMasked();
        if (swallowAfterLongPress) {
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                swallowAfterLongPress = false;
                cancelPendingLongPress();
                Log.i(TAG, "[REVANCED_SETTINGS] Blocked ACTION_UP to isolate long press!");
                return true;
            }
            if (action == MotionEvent.ACTION_MOVE) {
                return true;
            }
            // Other events continue through the normal state machine below.
        }

        long downTime = event.getDownTime();
        long eventTime = event.getEventTime();
        if (downTime == lastEventDownTime && eventTime == lastEventTime) {
            return false;
        }
        lastEventDownTime = downTime;
        lastEventTime = eventTime;

        if (action == MotionEvent.ACTION_DOWN) {
            swallowAfterLongPress = false;
            cancelPendingLongPress();
            float rawX = event.getRawX();
            float rawY = event.getRawY();
            int x = (int) rawX;
            int y = (int) rawY;
            Rect target = findTouchTarget(activity, x, y);
            if (target != null) {
                longPressArmed = true;
                downRawX = rawX;
                downRawY = rawY;
                touchDownTime = downTime;
                pressActivity = activity;
                pressTargetRect = target;
                final Activity targetActivity = activity;
                final Rect targetRect = target;
                pressRunnable = new Runnable() {
                    @Override
                    public void run() {
                        onLongPressTimeout(targetActivity, targetRect);
                    }
                };
                MAIN.postDelayed(pressRunnable, 450L);
            }
        } else if (action == MotionEvent.ACTION_MOVE) {
            if (longPressArmed) {
                int slop = ViewConfiguration.get(activity).getScaledTouchSlop();
                float dx = Math.abs(event.getRawX() - downRawX);
                float dy = Math.abs(event.getRawY() - downRawY);
                if (dx > slop || dy > slop) {
                    cancelPendingLongPress();
                }
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            cancelPendingLongPress();
        }
        return false;
    }

    private static void cancelPendingLongPress() {
        longPressArmed = false;
        Runnable runnable = pressRunnable;
        pressRunnable = null;
        pressActivity = null;
        pressTargetRect = null;
        if (runnable != null) {
            MAIN.removeCallbacks(runnable);
        }
    }

    private static void onLongPressTimeout(final Activity activity, final Rect targetRect) {
        if (!longPressArmed || activity == null) return;
        if (activity.isFinishing() || activity.isDestroyed()) return;
        longPressArmed = false;
        pressActivity = null;
        pressTargetRect = null;
        pressRunnable = null;
        swallowAfterLongPress = true;
        Log.i(TAG, "[REVANCED_SETTINGS] Long press triggered on profile! Opening SettingsSheet...");
        try {
            MotionEvent cancel = MotionEvent.obtain(
                    touchDownTime, SystemClock.uptimeMillis(),
                    MotionEvent.ACTION_CANCEL, downRawX, downRawY, 0);
            Window window = activity.getWindow();
            if (window != null) {
                window.superDispatchTouchEvent(cancel);
            }
            cancel.recycle();
        } catch (Throwable ignored) {}
        try {
            Window window = activity.getWindow();
            View decor = window != null ? window.getDecorView() : null;
            if (decor != null) {
                decor.performHapticFeedback(0);
            }
        } catch (Throwable ignored) {}
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (!activity.isFinishing() && !activity.isDestroyed()) {
                    SpotifySettingsDialog.show(activity, targetRect, null);
                }
            }
        });
    }

    private static int getViewId(Activity activity, String name) {
        if (activity == null || name == null) return 0;
        try {
            int id = activity.getResources().getIdentifier(name, "id", "com.spotify.music");
            if (id == 0) {
                id = activity.getResources().getIdentifier(name, "id", activity.getPackageName());
            }
            return id;
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static View findViewByResourceId(Activity activity, String name) {
        int id = getViewId(activity, name);
        if (id == 0) return null;
        try {
            return activity.findViewById(id);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Rect findTouchTarget(Activity activity, int x, int y) {
        if (activity == null) return null;
        // Special profile header avatar first.
        View faceHeader = findViewByResourceId(activity, "faceheader_image");
        if (faceHeader != null && faceHeader.isShown()) {
            Rect rect = new Rect();
            if (faceHeader.getGlobalVisibleRect(rect) && rect.contains(x, y)) {
                Log.i(TAG, "[REVANCED_SETTINGS] Target faceheader image rect: " + rect);
                return rect;
            }
        }
        for (String name : TOUCH_PROFILE_IDS) {
            View candidate = findViewByResourceId(activity, name);
            if (candidate == null || !candidate.isShown()) continue;
            Rect rect = new Rect();
            if (candidate.getGlobalVisibleRect(rect) && rect.contains(x, y)) {
                Log.i(TAG, "[REVANCED_SETTINGS] Target view rect (" + name + "): " + rect);
                return rect;
            }
        }

        View compose = findViewByResourceId(activity, "compose_view");
        if (compose != null && compose.isShown()) {
            try {
                android.view.accessibility.AccessibilityNodeProvider provider =
                        compose.getAccessibilityNodeProvider();
                if (provider != null) {
                    AccessibilityNodeInfo rootNode = provider.createAccessibilityNodeInfo(-1);
                    Rect nodeRect = findAvatarNode(rootNode, x, y);
                    if (nodeRect != null) return nodeRect;
                }
            } catch (Throwable ignored) {}

            boolean onProfilePage = false;
            View headerImage = findViewByResourceId(activity, "faceheader_image");
            boolean headerShown = headerImage != null && headerImage.isShown();
            if (!headerShown) {
                if (isShownView(findViewByResourceId(activity, "page_loader_view"))
                        || isShownView(findViewByResourceId(activity, "section_heading2_title"))
                        || isShownView(findViewByResourceId(activity, "empty_section_view_title"))) {
                    onProfilePage = true;
                } else {
                    Window window = activity.getWindow();
                    View decor = window != null ? window.getDecorView() : null;
                    onProfilePage = isProfilePageMarker(decor);
                }
            }
            if (onProfilePage) {
                float density = activity.getResources().getDisplayMetrics().density;
                float rawX = x;
                float rawY = y;
                boolean xInside = rawX >= (16f * density - 15f * density)
                        && rawX <= (128f * density + 15f * density);
                boolean yInside = rawY >= (95f * density - 15f * density)
                        && rawY <= (207f * density + 15f * density);
                if (xInside && yInside) {
                    Rect rect = new Rect(
                            (int) (16f * density), (int) (95f * density),
                            (int) (128f * density), (int) (207f * density));
                    Log.i(TAG, "[REVANCED_SETTINGS] Target Profile Page avatar rect: "
                            + rect + ", center=(" + rect.centerX() + ", " + rect.centerY() + ")");
                    return rect;
                }
            }
        }

        float density = activity.getResources().getDisplayMetrics().density;
        float rawX = x;
        float rawY = y;
        if (rawX >= 10f * density && rawX <= 100f * density
                && rawY >= 25f * density && rawY <= 130f * density) {
            int size = (int) (44f * density);
            float left = rawX - size / 2f;
            if (left < 16f * density) left = 16f * density;
            float top = rawY - size / 2f;
            if (top < 35f * density) top = 35f * density;
            int leftInt = (int) left;
            int topInt = (int) top;
            Rect rect = new Rect(leftInt, topInt, leftInt + size, topInt + size);
            Log.i(TAG, "[REVANCED_SETTINGS] Target Top-Left avatar rect fallback: "
                    + rect + ", center=(" + rect.centerX() + ", " + rect.centerY() + ")");
            return rect;
        }
        return null;
    }

    private static boolean isShownView(View view) {
        return view != null && view.isShown();
    }

    private static Rect findAvatarNode(AccessibilityNodeInfo node, int x, int y) {
        if (node == null) return null;
        CharSequence description = node.getContentDescription();
        String desc = description == null ? "" : description.toString();
        boolean matches = desc.toLowerCase().contains("profil")
                || desc.toLowerCase().contains("perfil")
                || desc.toLowerCase().contains("avatar")
                || desc.toLowerCase().contains("picture")
                || desc.toLowerCase().contains("immagine");
        Rect rect = new Rect();
        node.getBoundsInScreen(rect);
        if (matches && rect.width() > 40 && rect.height() > 40 && rect.contains(x, y)) {
            Log.i(TAG, "[REVANCED_SETTINGS] Target Accessibility avatar rect: "
                    + rect + ", center=(" + rect.centerX() + ", " + rect.centerY() + ")");
            return rect;
        }
        int count = node.getChildCount();
        for (int i = 0; i < count; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            Rect found = findAvatarNode(child, x, y);
            if (found != null) return found;
        }
        return null;
    }

    private static boolean isProfilePageMarker(View view) {
        if (view == null) return false;
        if (view instanceof android.widget.TextView) {
            CharSequence textValue = ((android.widget.TextView) view).getText();
            String text = textValue == null ? "" : textValue.toString();
            String lower = text.toLowerCase();
            if (lower.contains("follower") || lower.contains("seguiti")
                    || lower.contains("following")
                    || text.equalsIgnoreCase("Modifica")
                    || text.equalsIgnoreCase("Edit profile")
                    || text.equalsIgnoreCase("Playlist")) {
                return true;
            }
        }
        CharSequence description = view.getContentDescription();
        String desc = description == null ? "" : description.toString();
        if (desc.contains("profil") && !desc.contains("impostazioni")) {
            return true;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            int count = group.getChildCount();
            for (int i = 0; i < count; i++) {
                if (isProfilePageMarker(group.getChildAt(i))) return true;
            }
        }
        return false;
    }

    // --- Profile view scanning and listeners ---
    private static void installLayoutScanner(final Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        synchronized (LAYOUT_LISTENERS) {
            if (LAYOUT_LISTENERS.containsKey(activity)) return;
        }
        Window window;
        try {
            window = activity.getWindow();
        } catch (Throwable ignored) {
            return;
        }
        final View decor = window != null ? window.getDecorView() : null;
        if (decor == null) return;
        final WeakReference<Activity> activityRef = new WeakReference<>(activity);
        ViewTreeObserver.OnGlobalLayoutListener listener =
                new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override
                    public void onGlobalLayout() {
                        Activity current = activityRef.get();
                        if (current == null || current.isFinishing() || current.isDestroyed()) return;
                        scanProfileViews(current);
                    }
                };
        synchronized (LAYOUT_LISTENERS) {
            LAYOUT_LISTENERS.put(activity, listener);
        }
        try {
            ViewTreeObserver vto = decor.getViewTreeObserver();
            if (vto != null) {
                vto.addOnGlobalLayoutListener(listener);
            }
        } catch (Throwable ignored) {}
        decor.post(new Runnable() {
            @Override
            public void run() {
                Activity current = activityRef.get();
                if (current != null && !current.isFinishing() && !current.isDestroyed()) {
                    scanProfileViews(current);
                }
            }
        });
    }

    private static void scanProfileViews(Activity activity) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        try {
            View decor = null;
            Window window = activity.getWindow();
            if (window != null) decor = window.getDecorView();
            for (String name : PROFILE_VIEW_IDS) {
                int id = getViewId(activity, name);
                if (id == 0) continue;
                View view = null;
                if (decor != null) view = decor.findViewById(id);
                if (view == null) view = activity.findViewById(id);
                if (view != null) {
                    hookProfileView(view, activity);
                }
            }
            if (decor != null) {
                hookProfileTree(decor, activity, 0);
            }
        } catch (Throwable t) {
            Log.w(TAG, "[REVANCED_SETTINGS] Profile view scan failed", t);
        }
    }

    private static boolean isProfileView(View view) {
        if (view == null) return false;
        String name = view.getClass().getName();
        CharSequence description = view.getContentDescription();
        String desc = description == null ? "" : description.toString();
        String descLower = desc.toLowerCase();
        if (name.contains("ProfileButtonView") || name.contains("FaceView")
                || name.contains("SettingsButton")
                || descLower.contains("profil") || descLower.contains("avatar")) {
            return true;
        }
        if (view.getId() != View.NO_ID) {
            try {
                String entry = view.getResources().getResourceEntryName(view.getId());
                if (entry != null) {
                    String lower = entry.toLowerCase();
                    if (lower.contains("profile") || lower.contains("avatar")) return true;
                }
            } catch (Throwable ignored) {}
        }
        return false;
    }

    private static void hookProfileTree(View view, Activity activity, int depth) {
        if (view == null || depth > 25) return;
        if (isProfileView(view)) {
            hookProfileView(view, activity);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            int count = group.getChildCount();
            for (int i = 0; i < count; i++) {
                hookProfileTree(group.getChildAt(i), activity, depth + 1);
            }
        }
    }

    private static void hookProfileView(final View view, final Activity activity) {
        if (view == null || activity == null || activity.isFinishing() || activity.isDestroyed()) {
            return;
        }
        synchronized (HOOKED_VIEWS) {
            if (Boolean.TRUE.equals(HOOKED_VIEWS.get(view))) return;
            HOOKED_VIEWS.put(view, Boolean.TRUE);
        }
        String entry = "none";
        try {
            if (view.getId() != View.NO_ID) {
                entry = view.getResources().getResourceEntryName(view.getId());
            }
        } catch (Throwable ignored) {}
        Log.i(TAG, "[REVANCED_SETTINGS] Hooked profile view: "
                + view.getClass().getSimpleName() + " (entryName=" + entry
                + ", desc=" + view.getContentDescription() + ")");
        view.setClickable(true);
        view.setLongClickable(true);
        view.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                Log.i(TAG, "[REVANCED_SETTINGS] OnLongClickListener fired on: "
                        + v.getClass().getSimpleName());
                v.performHapticFeedback(0);
                openSettings(activity, null, v);
                return true;
            }
        });
        final GestureDetector detector = new GestureDetector(activity,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public void onLongPress(MotionEvent e) {
                        Log.i(TAG, "[REVANCED_SETTINGS] GestureDetector onLongPress fired on: "
                                + view.getClass().getSimpleName());
                        view.performHapticFeedback(0);
                        openSettings(activity, null, view);
                    }
                });
        view.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                detector.onTouchEvent(event);
                return false;
            }
        });
    }

    private static void openSettings(final Activity activity, final Rect rect, final View view) {
        activity.runOnUiThread(new Runnable() {
            @Override
            public void run() {
                if (!activity.isFinishing() && !activity.isDestroyed()) {
                    SpotifySettingsDialog.show(activity, rect, view);
                }
            }
        });
    }
}
