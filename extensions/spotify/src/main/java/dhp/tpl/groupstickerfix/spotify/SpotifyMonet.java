package dhp.tpl.groupstickerfix.spotify;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.TextView;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/** Runtime implementation of the Monet color hooks. */
public final class SpotifyMonet {
    private static final String TAG = "RevancedXposed";
    private static final ConcurrentHashMap<Integer, Integer> CACHE = new ConcurrentHashMap<>();
    private static volatile int neutral900 = 0xFF000000;
    private static volatile int neutral800 = 0xFF121212;
    private static volatile int accent200 = 0xFF1DB954;
    private static volatile int accent400 = 0xFF1ABC54;
    private static volatile boolean initialized = false;
    private static volatile int replacementLogCount = 0;

    private SpotifyMonet() {}

    public static void init(Context context) {
        if (context == null) return;
        try {
            Resources res = context.getResources();
            neutral900 = getColor(context, res, "system_neutral1_900", 0xFF000000);
            neutral800 = getColor(context, res, "system_neutral1_800", 0xFF121212);
            accent200 = getColor(context, res, "system_accent1_200", 0xFF1DB954);
            accent400 = getColor(context, res, "system_accent1_400", 0xFF1ABC54);
            initialized = true;
            Log.i(TAG, "[THEME_HOOK] Monet ThemeHook initialized successfully");
        } catch (Throwable t) {
            Log.w(TAG, "[THEME_HOOK] init failed", t);
        }
    }

    private static int getColor(Context context, Resources res, String name, int fallback) {
        int sysId = 0;
        int appSysId = 0;
        try {
            sysId = Resources.getSystem().getIdentifier(name, "color", "android");
        } catch (Throwable ignored) {}
        try {
            appSysId = res.getIdentifier(name, "color", "android");
        } catch (Throwable ignored) {}
        try {
            if (sysId != 0) return Resources.getSystem().getColor(sysId);
        } catch (Throwable ignored) {}
        try {
            if (appSysId != 0) return context.getColor(appSysId);
        } catch (Throwable ignored) {}
        Log.i(TAG, "[THEME_HOOK] getMonetColor(" + name + "): sysId=0x"
                + Integer.toHexString(sysId) + ", appId=0x" + Integer.toHexString(appSysId)
                + ", color=0x" + Integer.toHexString(fallback));
        return fallback;
    }

    public static boolean monetEnabled() {
        Context context = SpotifyRuntime.getContext();
        return context != null && SpotifyPrefs.monetEnabled(context);
    }

    public static int transformColor(int color) {
        if (!monetEnabled()) return color;
        if (color == 0) return 0;
        Integer cached = CACHE.get(color);
        if (cached != null) return cached;

        int alpha = Color.alpha(color);
        int red = Color.red(color);
        int green = Color.green(color);
        int blue = Color.blue(color);
        int result = accent200;

        if (green > 100) {
            if ((double) green <= (double) red * 1.1d || (double) green <= (double) blue * 1.1d) {
                if (red > 150 || Math.abs(red - green) >= 20 || Math.abs(red - blue) >= 20) {
                    if (red > 25 && green <= 25 && blue <= 25) {
                        result = neutral900;
                    } else if (!(red >= 26 && red < 71
                            && green >= 26 && green < 71
                            && blue >= 26 && blue < 71)) {
                        result = color;
                    } else {
                        result = neutral800;
                    }
                }
            }
        } else {
            result = color;
        }
        int transformed = Color.argb(alpha, Color.red(result), Color.green(result), Color.blue(result));
        CACHE.put(color, transformed);
        if (replacementLogCount < 30 && transformed != color) {
            replacementLogCount++;
            Log.i(TAG, "[THEME_HOOK] Replaced color 0x"
                    + Integer.toHexString(color) + " -> 0x" + Integer.toHexString(transformed));
        }
        return transformed;
    }

    public static ColorStateList transformColorStateList(ColorStateList list) {
        return list;
    }

    // --- ColorDrawable ---
    public static void colorDrawableSetColor(ColorDrawable self, int color) {
        self.setColor(transformColor(color));
    }

    public static int colorDrawableGetColor(ColorDrawable self) {
        return transformColor(self.getColor());
    }

    public static void colorDrawableDraw(ColorDrawable self, Canvas canvas) {
        int color = self.getColor();
        int transformed = transformColor(color);
        if (transformed != color) self.setColor(transformed);
        self.draw(canvas);
    }

    // --- ColorStateList ---
    public static int colorStateListGetColorForState(ColorStateList self, int[] stateSet, int defaultColor) {
        int result = self.getColorForState(stateSet, defaultColor);
        if (result == 0) return result;
        if (stateSet != null) {
            boolean pressed = hasState(stateSet, android.R.attr.state_pressed);
            boolean selected = hasState(stateSet, android.R.attr.state_selected);
            boolean focused = hasState(stateSet, android.R.attr.state_focused);
            if (pressed || focused) {
                int c = accent400;
                return Color.argb(77, Color.red(c), Color.green(c), Color.blue(c));
            }
            if (selected) return accent200;
        }
        return transformColor(result);
    }

    private static boolean hasState(int[] states, int state) {
        for (int value : states) if (value == state) return true;
        return false;
    }

    // --- Color / Paint ---
    public static int parseColor(String colorString) {
        return transformColor(Color.parseColor(colorString));
    }

    public static void paintSetColor(Paint paint, int color) {
        paint.setColor(transformColor(color));
    }

    public static void paintSetColorLong(Paint paint, long color) {
        int argb = Color.toArgb(color);
        int transformed = transformColor(argb);
        if (transformed != argb) {
            paint.setColor(Color.pack(transformed));
        } else {
            paint.setColor(color);
        }
    }

    // --- View ---
    public static void viewSetBackgroundColor(View view, int color) {
        view.setBackgroundColor(transformColor(color));
    }

    public static void viewSetBackgroundDrawable(View view, Drawable drawable) {
        view.setBackgroundDrawable(transformDrawable(drawable));
    }

    private static Drawable transformDrawable(Drawable drawable) {
        if (drawable instanceof ColorDrawable) {
            ColorDrawable cd = (ColorDrawable) drawable;
            int color = cd.getColor();
            int transformed = transformColor(color);
            if (transformed != color) cd.setColor(transformed);
        }
        return drawable;
    }

    public static void onViewAttached(View view) {
        if (view == null) return;
        try {
            Drawable background = view.getBackground();
            if (background instanceof ColorDrawable) {
                ColorDrawable cd = (ColorDrawable) background;
                int color = cd.getColor();
                int transformed = transformColor(color);
                if (transformed != color) cd.setColor(transformed);
            }
            if (view.getId() > 0) {
                String entryName = "";
                try {
                    entryName = view.getResources().getResourceEntryName(view.getId())
                            .toLowerCase(Locale.ROOT);
                } catch (Throwable ignored) {}
                if ((entryName.contains("shadow") || entryName.contains("fade")
                        || entryName.contains("gradient"))
                        && view.getClass().getName().equals("android.view.View")) {
                    view.setVisibility(View.GONE);
                    ViewGroup.LayoutParams lp = view.getLayoutParams();
                    if (lp != null) {
                        lp.width = 0;
                        lp.height = 0;
                    }
                }
                if (view.getClass().getName().toLowerCase(Locale.ROOT).contains("recyclerview")) {
                    view.setHorizontalFadingEdgeEnabled(false);
                    view.setVerticalFadingEdgeEnabled(false);
                }
            }
        } catch (Throwable ignored) {}
    }

    // --- GradientDrawable ---
    public static void gradientSetColors(GradientDrawable self, int[] colors) {
        if (colors != null) {
            for (int i = 0; i < colors.length; i++) colors[i] = transformColor(colors[i]);
        }
        self.setColors(colors);
    }

    public static void gradientSetColor(GradientDrawable self, int color) {
        self.setColor(transformColor(color));
    }

    public static void gradientSetStroke(GradientDrawable self, int width, int color) {
        self.setStroke(width, transformColor(color));
    }

    public static void gradientDraw(GradientDrawable self, Canvas canvas) {
        try {
            ColorStateList csl = self.getColor();
            if (csl != null) {
                int color = csl.getDefaultColor();
                int transformed = transformColor(color);
                if (transformed != color) self.setColor(transformed);
            }
        } catch (Throwable ignored) {}
        self.draw(canvas);
    }

    // --- Canvas ---
    public static void canvasDrawColor(Canvas canvas, int color) {
        canvas.drawColor(transformColor(color));
    }

    public static void canvasDrawColorMode(Canvas canvas, int color, PorterDuff.Mode mode) {
        canvas.drawColor(transformColor(color), mode);
    }

    public static void canvasDrawColorLong(Canvas canvas, long color) {
        int argb = Color.toArgb(color);
        int transformed = transformColor(argb);
        canvas.drawColor(transformed != argb ? Color.pack(transformed) : color);
    }

    public static void canvasDrawColorLongMode(Canvas canvas, long color, BlendMode mode) {
        int argb = Color.toArgb(color);
        int transformed = transformColor(argb);
        canvas.drawColor(transformed != argb ? Color.pack(transformed) : color, mode);
    }

    public static void canvasDrawRGB(Canvas canvas, int r, int g, int b) {
        int rgb = Color.rgb(r, g, b);
        int transformed = transformColor(rgb);
        if (transformed != rgb) {
            canvas.drawRGB(Color.red(transformed), Color.green(transformed), Color.blue(transformed));
        } else {
            canvas.drawRGB(r, g, b);
        }
    }

    public static void canvasDrawARGB(Canvas canvas, int a, int r, int g, int b) {
        int argb = Color.argb(a, r, g, b);
        int transformed = transformColor(argb);
        if (transformed != argb) {
            canvas.drawARGB(Color.alpha(transformed), Color.red(transformed),
                    Color.green(transformed), Color.blue(transformed));
        } else {
            canvas.drawARGB(a, r, g, b);
        }
    }

    // --- Window ---
    public static void windowSetBackgroundDrawable(Window window, Drawable drawable) {
        window.setBackgroundDrawable(transformDrawable(drawable));
    }

    public static void windowSetStatusBarColor(Window window, int color) {
        window.setStatusBarColor(transformColor(color));
    }

    public static void windowSetNavigationBarColor(Window window, int color) {
        window.setNavigationBarColor(transformColor(color));
    }

    // --- TextView ---
    public static void textViewSetTextColor(TextView view, int color) {
        view.setTextColor(transformColor(color));
    }

    public static void textViewSetHighlightColor(TextView view, int color) {
        view.setHighlightColor(transformColor(color));
    }

    // --- Resources / TypedArray ---
    public static int resourcesGetColor(Resources res, int id) {
        return transformColor(res.getColor(id));
    }

    public static int resourcesGetColorTheme(Resources res, int id, Resources.Theme theme) {
        return transformColor(res.getColor(id, theme));
    }

    public static int typedArrayGetColor(TypedArray array, int index, int defaultValue) {
        return transformColor(array.getColor(index, defaultValue));
    }
}
