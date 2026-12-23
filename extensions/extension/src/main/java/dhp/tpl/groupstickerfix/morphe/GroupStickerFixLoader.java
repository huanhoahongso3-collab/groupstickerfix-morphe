package dhp.tpl.groupstickerfix.morphe;

import android.app.Application;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.concurrent.atomic.AtomicBoolean;

import top.canyie.pine.PineConfig;
import top.canyie.pine.xposed.PineXposed;

/**
 * Runtime loader injected into non-root patched target apps (Messenger, Instagram, Zalo).
 *
 * When the GroupStickerFix LSPosed module APK is installed on the device, this loader
 * initializes Pine's ART hooking engine and loads the module dynamically via PineXposed
 * without requiring root or Zygote.
 */
@SuppressWarnings("unused")
public final class GroupStickerFixLoader {
    private static final String TAG = "GroupStickerFixMorphe";
    private static final String MODULE_PKG = "dhp.tpl.groupstickerfix";
    private static final AtomicBoolean INITIALIZED = new AtomicBoolean(false);

    private GroupStickerFixLoader() {}

    public static void init(Context context) {
        if (context == null || !INITIALIZED.compareAndSet(false, true)) {
            return;
        }

        try {
            String packageName = context.getPackageName();
            String processName = getProcessName();
            if (processName != null && !processName.equals(packageName)) {
                return;
            }

            PackageManager pm = context.getPackageManager();
            ApplicationInfo moduleInfo;
            try {
                moduleInfo = pm.getApplicationInfo(MODULE_PKG, 0);
            } catch (PackageManager.NameNotFoundException e) {
                Log.w(TAG, "Module " + MODULE_PKG + " is not installed; skipping hooks.");
                return;
            }

            String sourceDir = moduleInfo.sourceDir;
            if (sourceDir == null || sourceDir.isEmpty()) {
                Log.w(TAG, "Module " + MODULE_PKG + " has no sourceDir; skipping hooks.");
                return;
            }

            File moduleApk = new File(sourceDir);
            if (!moduleApk.exists() || !moduleApk.canRead()) {
                Log.w(TAG, "Module APK is not readable at " + sourceDir + "; skipping hooks.");
                return;
            }

            PineConfig.debug = false;
            PineConfig.debuggable = false;

            Log.i(TAG, "Loading " + MODULE_PKG + " from " + sourceDir + " into " + packageName);
            PineXposed.loadModule(moduleApk);
            PineXposed.onPackageLoad(
                    packageName,
                    processName != null ? processName : packageName,
                    context.getApplicationInfo(),
                    true,
                    context.getClassLoader()
            );
            Log.i(TAG, "Loaded " + MODULE_PKG + " into " + packageName);
        } catch (Throwable t) {
            Log.e(TAG, "Failed to load " + MODULE_PKG, t);
        }
    }

    private static String getProcessName() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                return Application.getProcessName();
            } catch (Throwable ignored) {}
        }
        try (BufferedReader reader = new BufferedReader(new FileReader("/proc/self/cmdline"))) {
            String line = reader.readLine();
            if (line != null) {
                int nul = line.indexOf('\0');
                return (nul >= 0 ? line.substring(0, nul) : line).trim();
            }
        } catch (Throwable ignored) {}
        return null;
    }
}
