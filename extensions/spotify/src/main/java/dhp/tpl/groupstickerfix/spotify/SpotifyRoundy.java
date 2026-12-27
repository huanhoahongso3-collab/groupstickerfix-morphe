package dhp.tpl.groupstickerfix.spotify;

import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.Locale;
import java.util.WeakHashMap;

/** Runtime implementation of the RoundyUI hooks. */
public final class SpotifyRoundy {
    private static final String SETTINGS_TAG = "revanced_settings";
    private static final WeakHashMap<View, Boolean> LAYOUT_LISTENERS = new WeakHashMap<>();

    // Stateless providers are shared across views so attaching/laying out views does not
    // allocate a new provider (or retain anything through a provider/closure).
    private static final ViewOutlineProvider PROVIDER_KIND0 = new OutlineProviderKind(0);
    private static final ViewOutlineProvider PROVIDER_KIND1 = new OutlineProviderKind(1);
    private static final ViewOutlineProvider PROVIDER_KIND2 = new OutlineProviderKind(2);
    private static final ViewOutlineProvider PROVIDER_CARD = new OutlineProviderCard(false, true, false);
    private static final ViewOutlineProvider PROVIDER_ARTWORK = new OutlineProviderCard(false, false, false);

    private static final View.OnLayoutChangeListener LAYOUT_LISTENER =
            new View.OnLayoutChangeListener() {
                @Override
                public void onLayoutChange(
                        View v, int left, int top, int right, int bottom,
                        int oldLeft, int oldTop, int oldRight, int oldBottom
                ) {
                    if (v == null || settingsTagged(v)) return;
                    int width = right - left;
                    int height = bottom - top;
                    if (width >= (int) dp(80f) && width <= (int) dp(210f)
                            && height >= (int) dp(35f) && height <= (int) dp(100f)) {
                        v.setClipToOutline(true);
                        v.setOutlineProvider(PROVIDER_KIND1);
                    }
                }
            };

    private SpotifyRoundy() {}

    public static boolean roundyEnabled() {
        android.content.Context context = SpotifyRuntime.getContext();
        return context != null && SpotifyPrefs.roundyEnabled(context);
    }

    private static float dp(float value) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                Resources.getSystem().getDisplayMetrics()
        );
    }

    public static float dp16() { return dp(16f); }
    public static float dp24() { return dp(24f); }
    public static float dp32() { return dp(32f); }

    private static String entryName(View view) {
        if (view == null || view.getId() <= 0) return "";
        try {
            return view.getResources().getResourceEntryName(view.getId()).toLowerCase(Locale.ROOT);
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static boolean has(String value, String needle) {
        return value != null && value.contains(needle);
    }

    private static boolean settingsTagged(View view) {
        View current = view;
        while (current != null) {
            Object tag = current.getTag();
            if (tag != null && SETTINGS_TAG.equals(String.valueOf(tag))) return true;
            Object parent = current.getParent();
            current = parent instanceof View ? (View) parent : null;
        }
        return false;
    }

    public static void onViewAttached(View view) {
        if (!roundyEnabled() || view == null || settingsTagged(view)) return;
        try {
            String entry = entryName(view);
            String cls = view.getClass().getName().toLowerCase(Locale.ROOT);
            if (has(cls, "faceview") || has(cls, "profile")
                    || has(entry, "face") || has(entry, "profile") || has(entry, "avatar")) {
                return;
            }

            if (has(entry, "now_playing") || has(entry, "nowplaying")
                    || has(entry, "mini_player") || has(entry, "miniplayer")
                    || has(entry, "player_bar") || has(entry, "npb")
                    || has(cls, "nowplaying") || has(cls, "miniplayer") || has(cls, "now_playing")) {
                boolean textLike = view instanceof TextView
                        || has(entry, "title") || has(entry, "artist") || has(entry, "text")
                        || has(entry, "info") || has(entry, "metadata") || has(entry, "subtitle")
                        || has(entry, "label") || has(entry, "track");
                boolean barLike = view instanceof ImageView || has(entry, "bar")
                        || has(entry, "container") || has(cls, "nowplaying") || has(cls, "miniplayer");
                if (textLike || !barLike) {
                    view.setClipToOutline(false);
                } else {
                    view.setClipToOutline(true);
                    view.setOutlineProvider(PROVIDER_KIND0);
                }
                return;
            }

            boolean z = has(entry, "icon") || has(entry, "btn") || has(entry, "button")
                    || has(entry, "action") || has(entry, "chevron") || has(entry, "arrow")
                    || has(entry, "more") || has(entry, "overflow") || has(entry, "heart")
                    || has(entry, "like") || has(entry, "shuffle") || has(entry, "repeat")
                    || has(entry, "skip") || has(entry, "play") || has(entry, "switch")
                    || has(entry, "toggle") || has(entry, "check");
            boolean artwork = has(cls, "artwork") || has(entry, "artwork");
            boolean header = has(entry, "header") || has(entry, "cover")
                    || has(entry, "art") || has(entry, "entity");
            boolean imageNoIcon = (view instanceof ImageView || has(cls, "imageview")) && !z;
            boolean card = has(cls, "card") || has(cls, "tile") || has(cls, "shortcut")
                    || has(cls, "recent") || has(entry, "card") || has(entry, "tile")
                    || has(entry, "shortcut") || has(entry, "recent") || has(entry, "grid")
                    || has(entry, "compact") || has(cls, "recents")
                    || has(cls, "singleartwork") || has(cls, "stackedartwork") || has(cls, "f8s");
            boolean bottomSheet = has(cls, "bottomsheet") || has(entry, "sheet") || has(entry, "queue");
            boolean search = entry.equals("browse_search_bar_container") || has(entry, "search");
            boolean seek = entry.equals("seek_frame") || has(entry, "seek");

            if (view instanceof ViewGroup && !z && !settingsTagged(view)) {
                ensureLayoutListener(view);
            }

            boolean suppress = (entry.equals("row") || entry.equals("item") || entry.equals("setting")
                    || has(entry, "row") || has(entry, "item") || has(entry, "setting")
                    || has(cls, "row") || has(cls, "item") || has(cls, "preference"));
            // Mirrors ho.a's z9 expression: true when the view should NOT be rounded.
            boolean noRound = (
                    (!has(entry, "row") && !has(entry, "item") && !has(entry, "setting")
                            && !has(cls, "row") && !has(cls, "item") && !has(cls, "preference")
                            && (view.getWidth() <= dp(210f) || view.getHeight() >= dp(90f)))
                            || imageNoIcon || bottomSheet || artwork || card
            );

            if (artwork || header || imageNoIcon || bottomSheet || card || search || seek) {
                if (noRound) {
                    view.setClipToOutline(false);
                } else {
                    view.setClipToOutline(true);
                    if (bottomSheet) {
                        view.setOutlineProvider(PROVIDER_KIND2);
                    } else if (card || search) {
                        view.setOutlineProvider(PROVIDER_CARD);
                    } else {
                        view.setOutlineProvider(PROVIDER_ARTWORK);
                    }
                }
            }
        } catch (Throwable ignored) {}
    }

    private static void ensureLayoutListener(View view) {
        synchronized (LAYOUT_LISTENERS) {
            if (LAYOUT_LISTENERS.containsKey(view)) return;
            LAYOUT_LISTENERS.put(view, Boolean.TRUE);
        }
        view.addOnLayoutChangeListener(LAYOUT_LISTENER);
    }

    private static final class OutlineProviderKind extends ViewOutlineProvider {
        private final int kind;
        OutlineProviderKind(int kind) { this.kind = kind; }

        @Override
        public void getOutline(View view, Outline outline) {
            if (view.getWidth() <= 0 || view.getHeight() <= 0) return;
            if (kind == 0) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(16f));
            } else if (kind == 1) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(24f));
            } else {
                float radius = dp(32f);
                outline.setRoundRect(0, 0, view.getWidth(),
                        view.getHeight() + (int) radius, radius);
            }
        }
    }

    private static final class OutlineProviderCard extends ViewOutlineProvider {
        private final boolean bottomSheet;
        private final boolean card;
        private final boolean search;
        OutlineProviderCard(boolean bottomSheet, boolean card, boolean search) {
            this.bottomSheet = bottomSheet;
            this.card = card;
            this.search = search;
        }

        @Override
        public void getOutline(View view, Outline outline) {
            if (view.getWidth() <= 0 || view.getHeight() <= 0) return;
            if (bottomSheet) {
                float radius = dp(32f);
                outline.setRoundRect(0, 0, view.getWidth(),
                        view.getHeight() + (int) radius, radius);
                return;
            }
            int minSide = Math.min(view.getWidth(), view.getHeight());
            float radius;
            if (card || search) {
                radius = Math.min(dp(24f), minSide / 3f);
            } else {
                float side = minSide;
                radius = side > dp(80f)
                        ? dp(32f)
                        : Math.min(dp(16f), side / 4f);
            }
            outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
        }
    }

    private static boolean stackLooksLikeSwitch() {
        StackTraceElement[] stack = Thread.currentThread().getStackTrace();
        int limit = Math.min(stack.length, 30);
        for (int i = 3; i < limit; i++) {
            String cls = stack[i].getClassName().toLowerCase(Locale.ROOT);
            if (has(cls, "switch") || has(cls, "toggle") || has(cls, "compoundbutton")
                    || has(cls, "checkbox") || has(cls, "radiobutton")) {
                return true;
            }
        }
        return false;
    }

    /** Returns true when the drawable belongs to a switch-like widget or is too large. */
    private static boolean skipDrawable(Drawable drawable) {
        Rect bounds = drawable.getBounds();
        int w = bounds.width();
        int h = bounds.height();
        int maxW = (int) dp(80f);
        int maxH = (int) dp(55f);
        if (w >= 1 && w <= maxW && h >= 1 && h <= maxH) {
            return true;
        }
        int iw = drawable.getIntrinsicWidth();
        int ih = drawable.getIntrinsicHeight();
        if (iw >= 1 && iw <= maxW && ih >= 1 && ih <= maxH) {
            return true;
        }
        Object callback = drawable.getCallback();
        for (int i = 0; callback instanceof View && i < 5; i++) {
            View view = (View) callback;
            String entry = entryName(view);
            String cls = callback.getClass().getName().toLowerCase(Locale.ROOT);
            if (callback instanceof CompoundButton
                    || has(cls, "switch") || has(cls, "toggle") || has(cls, "check")
                    || has(entry, "switch") || has(entry, "toggle") || has(entry, "check")) {
                return true;
            }
            Object parent = view.getParent();
            callback = parent;
        }
        // Stack inspection allocates; only pay for it when the drawable would be reshaped.
        return stackLooksLikeSwitch();
    }

    // --- View / ImageView / drawable hooks ---
    public static void imageViewSetImageDrawable(ImageView view, Drawable drawable) {
        if (view == null) return;
        view.setImageDrawable(drawable);
        if (roundyEnabled()) onViewAttached(view);
    }

    public static void gradientSetCornerRadius(GradientDrawable drawable, float radius) {
        if (!roundyEnabled()) {
            drawable.setCornerRadius(radius);
            return;
        }
        if (!skipDrawable(drawable) && radius >= 1f && radius <= dp(10f)) {
            radius = dp(24f);
        }
        drawable.setCornerRadius(radius);
    }

    public static void gradientSetCornerRadii(GradientDrawable drawable, float[] radii) {
        if (!roundyEnabled()) {
            drawable.setCornerRadii(radii);
            return;
        }
        if (!skipDrawable(drawable) && radii != null) {
            float max = dp(10f);
            for (int i = 0; i < radii.length; i++) {
                float value = radii[i];
                if (value >= 1f && value <= max) radii[i] = dp(24f);
            }
        }
        drawable.setCornerRadii(radii);
    }

    public static void cardSetRadius(Object card, float ignoredRadius) {
        try {
            card.getClass().getMethod("setRadius", float.class)
                    .invoke(card, roundyEnabled() ? dp(24f) : ignoredRadius);
        } catch (Throwable ignored) {}
    }

    public static void afterMaterialCardInit(View view) {
        if (roundyEnabled()) afterCardInit(view);
    }

    public static void afterEncoreCardInit(View view) {
        if (roundyEnabled()) afterCardInit(view);
    }

    private static void afterCardInit(View view) {
        if (view == null) return;
        view.setClipToOutline(true);
        try {
            view.getClass().getMethod("setRadius", float.class).invoke(view, dp(24f));
        } catch (Throwable ignored) {}
    }

    public static void afterBottomSheetChild(View child) {
        if (!roundyEnabled() || child == null) return;
        child.setClipToOutline(true);
        child.setOutlineProvider(PROVIDER_KIND2);
    }

    public static void afterBottomSheetChild(Object ignoredBehavior, Object ignoredParent, View child) {
        afterBottomSheetChild(child);
    }

    public static void afterBottomSheetChild(Object ignoredBehavior, View child) {
        afterBottomSheetChild(child);
    }

    // --- ArtworkView hooks ---
    public static float artworkGetRadius(Object self) {
        float radius = invokeFloat(self, "getRadius", false);
        if (!roundyEnabled()) return radius;
        return adjustArtworkRadius(radius, dp(24f));
    }

    public static float artworkGetContentRadius(Object self) {
        float radius = invokeFloat(self, "getContentRadius", true);
        if (!roundyEnabled()) return radius;
        return adjustArtworkRadius(radius, dp(24f));
    }

    private static float adjustArtworkRadius(float radius, float replacement) {
        if (radius >= 1f && radius <= dp(12f)) return replacement;
        return radius;
    }

    private static float invokeFloat(Object self, String method, boolean privateAccess) {
        if (self == null) return 0f;
        try {
            java.lang.reflect.Method m = privateAccess
                    ? self.getClass().getDeclaredMethod(method)
                    : self.getClass().getMethod(method);
            m.setAccessible(true);
            Object result = m.invoke(self);
            return result instanceof Float ? (Float) result : 0f;
        } catch (Throwable ignored) {
            return 0f;
        }
    }

    // --- Outline hooks ---
    private static boolean hasRoundableRadius(float[] radii, float max) {
        if (radii == null) return false;
        for (float value : radii) {
            if (value >= 1f && value <= max) return true;
        }
        return false;
    }

    public static void outlineSetRoundRect(Outline self, int left, int top, int right, int bottom, float radius) {
        if (!roundyEnabled()) {
            self.setRoundRect(left, top, right, bottom, radius);
            return;
        }
        float adjusted = radius;
        int width = right - left;
        int height = bottom - top;
        int minSide = Math.min(width, height);
        if (minSide > 0 && (width > (int) dp(80f) || height > (int) dp(55f))
                && adjusted < (minSide / 2f) - 2f) {
            if (adjusted <= dp(12f)) {
                if (width >= (int) dp(60f) && width <= (int) dp(210f)
                        && height >= (int) dp(30f) && height <= (int) dp(120f)) {
                    adjusted = Math.min(dp(24f), minSide / 3f);
                }
            }
            if (adjusted >= 1f && adjusted <= dp(12f) && width <= (int) dp(210f)) {
                adjusted = Math.min(dp(24f), minSide / 3f);
            }
        }
        if (adjusted != radius && stackLooksLikeSwitch()) {
            adjusted = radius;
        }
        self.setRoundRect(left, top, right, bottom, adjusted);
    }

    public static void outlineSetRoundRectRect(Outline self, Rect rect, float radius) {
        if (!roundyEnabled() || rect == null) {
            self.setRoundRect(rect, radius);
            return;
        }
        float adjusted = radius;
        int width = rect.width();
        int height = rect.height();
        int minSide = Math.min(width, height);
        if (minSide > 0 && (width > (int) dp(80f) || height > (int) dp(55f))
                && adjusted < (minSide / 2f) - 2f) {
            if (adjusted <= dp(12f)) {
                if (width >= (int) dp(60f) && width <= (int) dp(210f)
                        && height >= (int) dp(30f) && height <= (int) dp(120f)) {
                    adjusted = Math.min(dp(24f), minSide / 3f);
                }
            }
            if (adjusted >= 1f && adjusted <= dp(12f) && width <= (int) dp(210f)) {
                adjusted = Math.min(dp(24f), minSide / 3f);
            }
        }
        if (adjusted != radius && stackLooksLikeSwitch()) {
            adjusted = radius;
        }
        self.setRoundRect(rect, adjusted);
    }

    public static void outlineSetRect(Outline self, int left, int top, int right, int bottom) {
        if (!roundyEnabled()) {
            self.setRect(left, top, right, bottom);
            return;
        }
        int width = right - left;
        int height = bottom - top;
        if ((width > (int) dp(80f) || height > (int) dp(55f))
                && width >= (int) dp(60f) && width <= (int) dp(210f)
                && height >= (int) dp(30f) && height <= (int) dp(120f)
                && !stackLooksLikeSwitch()) {
            self.setRoundRect(left, top, right, bottom, Math.min(dp(24f), height / 3f));
            return;
        }
        self.setRect(left, top, right, bottom);
    }

    public static void outlineSetRectRect(Outline self, Rect rect) {
        if (!roundyEnabled() || rect == null) {
            self.setRect(rect);
            return;
        }
        int width = rect.width();
        int height = rect.height();
        if ((width > (int) dp(80f) || height > (int) dp(55f))
                && width >= (int) dp(60f) && width <= (int) dp(210f)
                && height >= (int) dp(30f) && height <= (int) dp(120f)
                && !stackLooksLikeSwitch()) {
            self.setRoundRect(rect, Math.min(dp(24f), height / 3f));
            return;
        }
        self.setRect(rect);
    }

    // --- Canvas hooks ---
    public static void canvasDrawRect(Canvas self, float left, float top, float right, float bottom, Paint paint) {
        if (!roundyEnabled()) {
            self.drawRect(left, top, right, bottom, paint);
            return;
        }
        float width = right - left;
        float height = bottom - top;
        if ((width > dp(80f) || height > dp(55f))
                && width >= dp(60f) && width <= dp(210f)
                && height >= dp(30f) && height <= dp(120f)
                && !stackLooksLikeSwitch()) {
            float r = Math.min(dp(24f), height / 3f);
            self.drawRoundRect(left, top, right, bottom, r, r, paint);
            return;
        }
        self.drawRect(left, top, right, bottom, paint);
    }

    public static void canvasDrawRect(Canvas self, RectF rect, Paint paint) {
        if (!roundyEnabled() || rect == null) {
            self.drawRect(rect, paint);
            return;
        }
        float width = rect.width();
        float height = rect.height();
        if ((width > dp(80f) || height > dp(55f))
                && width >= dp(60f) && width <= dp(210f)
                && height >= dp(30f) && height <= dp(120f)
                && !stackLooksLikeSwitch()) {
            float r = Math.min(dp(24f), height / 3f);
            self.drawRoundRect(rect, r, r, paint);
            return;
        }
        self.drawRect(rect, paint);
    }

    public static void canvasDrawRoundRect(
            Canvas self, float left, float top, float right, float bottom,
            float rx, float ry, Paint paint
    ) {
        if (!roundyEnabled()) {
            self.drawRoundRect(left, top, right, bottom, rx, ry, paint);
            return;
        }
        float width = right - left;
        float height = bottom - top;
        float newRx = rx;
        float newRy = ry;
        if (width > dp(80f) || height > dp(55f)) {
            if (width > dp(210f) && height >= dp(35f) && height <= dp(90f)
                    && rx >= 1f && rx <= dp(12f)) {
                newRx = dp(16f);
                newRy = dp(16f);
            } else if (rx >= 1f && rx <= dp(12f)) {
                newRx = dp(24f);
                newRy = dp(24f);
            }
        }
        if ((newRx != rx || newRy != ry) && stackLooksLikeSwitch()) {
            newRx = rx;
            newRy = ry;
        }
        self.drawRoundRect(left, top, right, bottom, newRx, newRy, paint);
    }

    public static void canvasDrawRoundRect(Canvas self, RectF rect, float rx, float ry, Paint paint) {
        if (!roundyEnabled() || rect == null) {
            self.drawRoundRect(rect, rx, ry, paint);
            return;
        }
        float width = rect.width();
        float height = rect.height();
        float newRx = rx;
        float newRy = ry;
        if (width > dp(80f) || height > dp(55f)) {
            if (width > dp(210f) && height >= dp(35f) && height <= dp(90f)
                    && rx >= 1f && rx <= dp(12f)) {
                newRx = dp(16f);
                newRy = dp(16f);
            } else if (rx >= 1f && rx <= dp(12f)) {
                newRx = dp(24f);
                newRy = dp(24f);
            }
        }
        if ((newRx != rx || newRy != ry) && stackLooksLikeSwitch()) {
            newRx = rx;
            newRy = ry;
        }
        self.drawRoundRect(rect, newRx, newRy, paint);
    }

    // --- Path hooks ---
    public static void pathAddRoundRect(
            Path self, float left, float top, float right, float bottom,
            float[] radii, Path.Direction dir
    ) {
        if (!roundyEnabled()) {
            self.addRoundRect(left, top, right, bottom, radii, dir);
            return;
        }
        float max = dp(12f);
        if (radii != null && hasRoundableRadius(radii, max)) {
            float width = right - left;
            float height = bottom - top;
            if ((width > dp(80f) || height > dp(55f)) && !stackLooksLikeSwitch()) {
                float replacement = dp(24f);
                for (int i = 0; i < radii.length; i++) {
                    if (radii[i] >= 1f && radii[i] <= max) radii[i] = replacement;
                }
            }
        }
        self.addRoundRect(left, top, right, bottom, radii, dir);
    }

    public static void pathAddRoundRect(Path self, RectF rect, float[] radii, Path.Direction dir) {
        if (!roundyEnabled()) {
            self.addRoundRect(rect, radii, dir);
            return;
        }
        float max = dp(12f);
        if (rect != null && radii != null && hasRoundableRadius(radii, max)
                && (rect.width() > dp(80f) || rect.height() > dp(55f))
                && !stackLooksLikeSwitch()) {
            float replacement = dp(24f);
            for (int i = 0; i < radii.length; i++) {
                if (radii[i] >= 1f && radii[i] <= max) radii[i] = replacement;
            }
        }
        self.addRoundRect(rect, radii, dir);
    }

    public static void pathAddRoundRect(
            Path self, float left, float top, float right, float bottom,
            float rx, float ry, Path.Direction dir
    ) {
        if (!roundyEnabled()) {
            self.addRoundRect(left, top, right, bottom, rx, ry, dir);
            return;
        }
        float newRx = rx;
        float newRy = ry;
        float width = right - left;
        float height = bottom - top;
        if ((width > dp(80f) || height > dp(55f)) && rx >= 1f && rx <= dp(12f)) {
            newRx = dp(24f);
            newRy = dp(24f);
        }
        if ((newRx != rx || newRy != ry) && stackLooksLikeSwitch()) {
            newRx = rx;
            newRy = ry;
        }
        self.addRoundRect(left, top, right, bottom, newRx, newRy, dir);
    }

    public static void pathAddRoundRect(Path self, RectF rect, float rx, float ry, Path.Direction dir) {
        if (!roundyEnabled() || rect == null) {
            self.addRoundRect(rect, rx, ry, dir);
            return;
        }
        float newRx = rx;
        float newRy = ry;
        if ((rect.width() > dp(80f) || rect.height() > dp(55f))
                && rx >= 1f && rx <= dp(12f)) {
            newRx = dp(24f);
            newRy = dp(24f);
        }
        if ((newRx != rx || newRy != ry) && stackLooksLikeSwitch()) {
            newRx = rx;
            newRy = ry;
        }
        self.addRoundRect(rect, newRx, newRy, dir);
    }
}
