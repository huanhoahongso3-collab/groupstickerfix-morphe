package dhp.tpl.groupstickerfix.spotify;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

/** Programmatic settings sheet opened by long-pressing the profile avatar. */
public final class SpotifySettingsDialog {
    private static final String TAG = "RevancedXposed";
    private static final String SETTINGS_TAG = "revanced_settings";
    private static final int GREEN = Color.parseColor("#1DB954");
    private static final int OFF_TINT = -7829368;

    private static volatile Dialog currentDialog;
    private static volatile Activity currentOwner;

    private SpotifySettingsDialog() {}

    public static void show(final Activity activity, final Rect targetRect, final View targetView) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        Dialog existing = currentDialog;
        if (existing != null) {
            if (existing.isShowing()) return;
            currentDialog = null;
            currentOwner = null;
            try {
                existing.setOnDismissListener(null);
                existing.dismiss();
            } catch (Throwable ignored) {}
        }
        Log.i(TAG, "[REVANCED_SETTINGS] Opening SettingsSheet dialog");
        final SharedPreferences prefs = SpotifyPrefs.get(activity);
        final Activity owner = activity;

        final Dialog dialog = new Dialog(activity, android.R.style.Theme_Translucent_NoTitleBar);
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                if (currentDialog == dialog) {
                    currentDialog = null;
                    if (currentOwner == owner) currentOwner = null;
                }
            }
        });

        final float density = activity.getResources().getDisplayMetrics().density;
        final LinearLayout panel = new LinearLayout(activity);
        panel.setTag(SETTINGS_TAG);
        panel.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable panelBackground = new GradientDrawable();
        panelBackground.setColor(Color.parseColor("#202020"));
        float radius = 18f * density;
        panelBackground.setCornerRadii(new float[]{
                radius, radius, radius, radius, radius, radius, radius, radius
        });
        panel.setBackground(panelBackground);
        int pad24 = (int) (24f * density);
        panel.setPadding(pad24, pad24, pad24, pad24);
        LinearLayout.LayoutParams panelParams =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT);
        int margin20 = (int) (20f * density);
        panelParams.setMargins(margin20, 0, margin20, 0);
        panel.setLayoutParams(panelParams);
        panel.setClickable(true);
        panel.setElevation(40f);
        panel.setAlpha(0f);
        panel.setScaleX(0f);
        panel.setScaleY(0f);

        LinearLayout header = new LinearLayout(activity);
        header.setTag(SETTINGS_TAG);
        header.setOrientation(LinearLayout.VERTICAL);
        int pad8 = (int) (8f * density);
        int pad15 = (int) (15f * density);
        header.setPadding(pad8, 0, pad8, pad15);

        TextView title = new TextView(activity);
        title.setText("Revanced Xposed FE Settings");
        title.setTextSize(20f);
        title.setTypeface(null, 1);
        title.setTextColor(-1);
        title.setTag(SETTINGS_TAG);
        header.addView(title);

        TextView subtitle = new TextView(activity);
        subtitle.setText("by TheWinner02");
        subtitle.setTextSize(12f);
        subtitle.setTypeface(null, 1);
        subtitle.setTextColor(GREEN);
        subtitle.setPadding(0, (int) (2f * density), 0, 0);
        subtitle.setTag(SETTINGS_TAG);
        header.addView(subtitle);
        panel.addView(header);

        ScrollView scrollView = new ScrollView(activity);
        scrollView.setTag(SETTINGS_TAG);
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout content = new LinearLayout(activity);
        content.setTag(SETTINGS_TAG);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        content.addView(createRow(activity, "Enable AdBlock",
                "Block ads and other unwanted content", SpotifyPrefs.KEY_ADBLOCK, prefs, true));
        content.addView(createRow(activity, "Enable Monet Theme",
                "Dynamic colors based on the wallpaper", SpotifyPrefs.KEY_MONET, prefs, true));
        content.addView(createRow(activity, "Enable RoundyUI",
                "Rounded corners on cards and images", SpotifyPrefs.KEY_ROUNDY, prefs, true));
        content.addView(createRow(activity, "Disable Screenshot Restriction",
                "Allows screenshots and screen recordings", SpotifyPrefs.KEY_SCREENSHOT, prefs, true));
        content.addView(createRow(activity, "Force Web Player ID",
                "Experimental: use captured Web Device ID", SpotifyPrefs.KEY_WEB_PLAYBACK, prefs, false));
        content.addView(createRow(activity, "Enable Network Logger",
                "Log all Spotify HTTP requests (Proxyman style)", SpotifyPrefs.KEY_NETWORK_LOGGER, prefs, false));

        View spacer = new View(activity);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, margin20));
        content.addView(spacer);

        LinearLayout buttonRow = new LinearLayout(activity);
        buttonRow.setOrientation(LinearLayout.HORIZONTAL);
        buttonRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams buttonRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonRowParams.setMargins(0, 0, 0, pad15);
        buttonRow.setLayoutParams(buttonRowParams);
        int buttonWidth = (int) (140f * density);
        int buttonHeight = (int) (40f * density);
        int buttonMargin = (int) (5f * density);

        Button connectButton = new Button(activity);
        connectButton.setText("Connect Web Player");
        connectButton.setTextColor(-1);
        connectButton.setTextSize(12f);
        connectButton.setTypeface(null, 1);
        GradientDrawable connectBg = new GradientDrawable();
        connectBg.setColor(Color.parseColor("#191414"));
        connectBg.setCornerRadius(100f * density);
        connectBg.setStroke((int) (1f * density), GREEN);
        connectButton.setBackground(connectBg);
        LinearLayout.LayoutParams connectParams =
                new LinearLayout.LayoutParams(buttonWidth, buttonHeight);
        connectParams.setMargins(buttonMargin, 0, buttonMargin, 0);
        connectButton.setLayoutParams(connectParams);
        connectButton.setTag(SETTINGS_TAG);
        connectButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                SpotifyWebDialog.show(activity);
            }
        });
        buttonRow.addView(connectButton);

        Button disconnectButton = new Button(activity);
        disconnectButton.setText("Disconnect Web Player");
        disconnectButton.setTextColor(-1);
        disconnectButton.setTextSize(12f);
        disconnectButton.setTypeface(null, 1);
        GradientDrawable disconnectBg = new GradientDrawable();
        disconnectBg.setColor(Color.parseColor("#191414"));
        disconnectBg.setCornerRadius(100f * density);
        disconnectBg.setStroke((int) (1f * density), GREEN);
        disconnectButton.setBackground(disconnectBg);
        LinearLayout.LayoutParams disconnectParams =
                new LinearLayout.LayoutParams(buttonWidth, buttonHeight);
        disconnectParams.setMargins(buttonMargin, 0, buttonMargin, 0);
        disconnectButton.setLayoutParams(disconnectParams);
        disconnectButton.setTag(SETTINGS_TAG);
        disconnectButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                SpotifyWebDialog.destroy();
                CookieManager.getInstance().removeAllCookies(new ValueCallback<Boolean>() {
                    @Override
                    public void onReceiveValue(Boolean value) {
                        Log.i(TAG, "SpotifyWebDialog: Cookies cleared due to logout");
                    }
                });
                SharedPreferences.Editor editor = prefs.edit();
                editor.remove(SpotifyPrefs.KEY_WEB_DEVICE_ID);
                editor.remove(SpotifyPrefs.KEY_WEB_COOKIES);
                editor.commit();
                Log.i(TAG, "Web session cleared");
            }
        });
        buttonRow.addView(disconnectButton);
        content.addView(buttonRow);

        Button applyButton = new Button(activity);
        applyButton.setText("Apply and Restart");
        applyButton.setTextColor(-16777216);
        applyButton.setTextSize(14f);
        applyButton.setTypeface(null, 1);
        GradientDrawable applyBg = new GradientDrawable();
        applyBg.setColor(GREEN);
        applyBg.setCornerRadius(100f * density);
        applyButton.setBackground(applyBg);
        applyButton.setElevation(15f);
        LinearLayout.LayoutParams applyParams = new LinearLayout.LayoutParams(
                (int) (180f * density), (int) (45f * density));
        applyParams.gravity = Gravity.CENTER_HORIZONTAL;
        applyButton.setLayoutParams(applyParams);
        applyButton.setTag(SETTINGS_TAG);
        applyButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent launchIntent = activity.getPackageManager()
                            .getLaunchIntentForPackage(activity.getPackageName());
                    if (launchIntent != null) launchIntent.addFlags(67108864);
                    if (launchIntent != null) launchIntent.addFlags(268435456);
                    activity.startActivity(launchIntent);
                } catch (Throwable ignored) {}
                System.exit(0);
            }
        });
        content.addView(applyButton);

        scrollView.addView(content);
        panel.addView(scrollView);

        final BackdropLayout over = new BackdropLayout(activity);
        final boolean[] animateDismissed = {false};
        final Runnable dismissAction = new Runnable() {
            @Override
            public void run() {
                if (animateDismissed[0]) return;
                animateDismissed[0] = true;
                Log.i(TAG, "[REVANCED_SETTINGS] Dismissing SettingsSheet with smooth exit animation");
                over.setAlpha(1f);
                ObjectAnimator sx = ObjectAnimator.ofFloat(panel, "scaleX", panel.getScaleX(), 0f);
                ObjectAnimator sy = ObjectAnimator.ofFloat(panel, "scaleY", panel.getScaleY(), 0f);
                ObjectAnimator pa = ObjectAnimator.ofFloat(panel, "alpha", panel.getAlpha(), 0f);
                ObjectAnimator oa = ObjectAnimator.ofFloat(over, "alpha", over.getAlpha(), 0f);
                AnimatorSet set = new AnimatorSet();
                set.playTogether(sx, sy, pa, oa);
                set.setDuration(260L);
                set.setInterpolator(new AccelerateInterpolator(1.8f));
                set.addListener(new AnimatorListenerAdapter() {
                    @Override
                    public void onAnimationEnd(Animator animation) {
                        try {
                            dialog.dismiss();
                        } catch (Throwable ignored) {}
                    }
                });
                set.start();
            }
        };

        over.setDismissAction(dismissAction);
        over.setTag(SETTINGS_TAG);
        over.setGravity(Gravity.CENTER);
        over.setBackgroundColor(Color.parseColor("#B3000000"));
        over.setAlpha(0f);
        over.addView(panel);

        panel.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                panel.getViewTreeObserver().removeOnPreDrawListener(this);
                Rect rect = targetRect;
                if (rect == null && targetView != null) {
                    Rect candidate = new Rect();
                    if (targetView.getGlobalVisibleRect(candidate)
                            && candidate.width() > 0 && candidate.height() > 0) {
                        rect = candidate;
                    }
                }
                if (rect != null) {
                    float cx = rect.centerX();
                    float cy = rect.centerY();
                    panel.setPivotX(cx - panel.getLeft());
                    panel.setPivotY(cy - panel.getTop());
                    Log.i(TAG, "[REVANCED_SETTINGS] Animating from exact image center: ("
                            + cx + ", " + cy + "), root.left=" + panel.getLeft()
                            + ", root.top=" + panel.getTop() + ", pivot=("
                            + panel.getPivotX() + ", " + panel.getPivotY() + ")");
                } else {
                    panel.setPivotX(panel.getWidth() / 2f);
                    panel.setPivotY(panel.getHeight() / 2f);
                }
                over.animate().alpha(1f).setDuration(250L).start();
                panel.setAlpha(0.35f);
                panel.animate().scaleX(1f).scaleY(1f).alpha(1f)
                        .setDuration(350L)
                        .setInterpolator(new OvershootInterpolator(1.05f))
                        .start();
                return true;
            }
        });

        dialog.setOnKeyListener(new DialogInterface.OnKeyListener() {
            @Override
            public boolean onKey(DialogInterface d, int keyCode, KeyEvent event) {
                if (keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_UP) {
                    dismissAction.run();
                    return true;
                }
                return false;
            }
        });
        dialog.setContentView(over);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            window.setWindowAnimations(0);
            window.setBackgroundDrawable(new ColorDrawable(0));
            window.setDimAmount(0f);
        }
        currentDialog = dialog;
        currentOwner = owner;
        try {
            dialog.show();
        } catch (Throwable t) {
            if (currentDialog == dialog) {
                currentDialog = null;
                if (currentOwner == owner) currentOwner = null;
            }
            try {
                dialog.setOnDismissListener(null);
                dialog.dismiss();
            } catch (Throwable ignored) {}
            Log.w(TAG, "[REVANCED_SETTINGS] Failed to show SettingsSheet", t);
        }
    }

    public static void dismissIfShowing() {
        Dialog dialog = currentDialog;
        currentDialog = null;
        currentOwner = null;
        if (dialog != null) {
            try {
                dialog.setOnDismissListener(null);
                dialog.dismiss();
            } catch (Throwable ignored) {}
        }
    }

    /** Dismisses the sheet only when it is still attached to the Activity being destroyed. */
    public static void dismissIfOwnedBy(final Activity activity) {
        if (activity == null) return;
        if (currentOwner == activity) {
            dismissIfShowing();
        }
    }

    private static LinearLayout createRow(
            final Context context,
            final String titleText,
            final String descriptionText,
            final String key,
            final SharedPreferences prefs,
            final boolean defaultValue
    ) {
        final float density = context.getResources().getDisplayMetrics().density;
        final LinearLayout row = new LinearLayout(context);
        row.setTag(SETTINGS_TAG);
        row.setClipToOutline(false);
        row.setOutlineProvider(null);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int pad8 = (int) (8f * density);
        int pad12 = (int) (12f * density);
        row.setPadding(pad8, pad12, pad8, pad12);
        row.setClickable(true);
        TypedValue tv = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        row.setBackgroundResource(tv.resourceId);

        LinearLayout textContainer = new LinearLayout(context);
        textContainer.setTag(SETTINGS_TAG);
        textContainer.setOrientation(LinearLayout.VERTICAL);
        textContainer.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(context);
        title.setTag(SETTINGS_TAG);
        title.setText(titleText);
        title.setTextColor(-1);
        title.setTextSize(16f);
        title.setTypeface(null, 1);
        textContainer.addView(title);

        TextView description = new TextView(context);
        description.setTag(SETTINGS_TAG);
        description.setText(descriptionText);
        description.setTextColor(Color.parseColor("#A0A0A0"));
        description.setTextSize(12f);
        textContainer.addView(description);
        row.addView(textContainer);

        final Switch toggle = new Switch(context);
        toggle.setTag(SETTINGS_TAG);
        toggle.setChecked(prefs.getBoolean(key, defaultValue));
        Drawable thumb = toggle.getThumbDrawable();
        if (thumb != null) thumb.setTint(toggle.isChecked() ? GREEN : OFF_TINT);
        toggle.setScaleX(1.5f);
        toggle.setScaleY(1.5f);
        toggle.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, final boolean isChecked) {
                buttonView.animate().scaleX(1.3f).scaleY(1.3f).setDuration(100L)
                        .withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                buttonView.animate().scaleX(1.5f).scaleY(1.5f)
                                        .setDuration(150L)
                                        .setInterpolator(new OvershootInterpolator(2.0f))
                                        .start();
                            }
                        }).start();
                prefs.edit().putBoolean(key, isChecked).commit();
                Drawable thumb2 = toggle.getThumbDrawable();
                if (thumb2 != null) thumb2.setTint(isChecked ? GREEN : OFF_TINT);
                SpotifyPrefs.makeWorldReadable(context);
                if (SpotifyPrefs.KEY_WEB_PLAYBACK.equals(key)) {
                    if (isChecked) {
                        if (context instanceof Activity) {
                            SpotifyWebDialog.show((Activity) context);
                        }
                    } else {
                        SpotifyWebDialog.destroy();
                    }
                }
            }
        });
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(final View v) {
                v.animate().scaleX(0.97f).scaleY(0.97f).setDuration(100L)
                        .withEndAction(new Runnable() {
                            @Override
                            public void run() {
                                v.animate().scaleX(1f).scaleY(1f).setDuration(150L)
                                        .setInterpolator(new OvershootInterpolator(1.5f))
                                        .start();
                            }
                        }).start();
                toggle.setChecked(!toggle.isChecked());
            }
        });
        row.addView(toggle);
        return row;
    }

    private static final class BackdropLayout extends LinearLayout {
        private Runnable dismissAction;
        BackdropLayout(Context context) {
            super(context);
        }
        void setDismissAction(Runnable action) {
            dismissAction = action;
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_DOWN && dismissAction != null) {
                dismissAction.run();
            }
            return true;
        }
    }
}
