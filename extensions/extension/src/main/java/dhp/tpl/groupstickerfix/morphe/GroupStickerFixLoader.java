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
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import top.canyie.pine.PineConfig;
import top.canyie.pine.xposed.PineXposed;

/**
 * Runtime loader injected into non-root patched target apps.
 *
 * When the corresponding LSPosed module APK is installed on the device, this loader
 * initializes Pine's ART hooking engine and loads the module dynamically via PineXposed
 * without requiring root or Zygote.
 */
@SuppressWarnings("unused")
public final class GroupStickerFixLoader {
    private static final String TAG = "GroupStickerFixMorphe";
    private static final String DEFAULT_MODULE_PKG = "dhp.tpl.groupstickerfix";
    private static final String SPOTIFY_MODULE_PKG = "dhp.tpl.spotify.webview";
    private static final Set<String> LOADED_MODULES = ConcurrentHashMap.newKeySet();

    private GroupStickerFixLoader() {}

    public static void init(Context context) {
        init(context, DEFAULT_MODULE_PKG, false);
    }

    public static void initSpotify(Context context) {
        init(context, SPOTIFY_MODULE_PKG, true);
    }

    public static void init(Context context, String modulePkg) {
        init(context, modulePkg, false);
    }

    public static void init(Context context, String modulePkg, boolean stealth) {
        if (context == null || modulePkg == null || modulePkg.isEmpty()) {
            return;
        }
        if (!LOADED_MODULES.add(modulePkg)) {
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
                moduleInfo = pm.getApplicationInfo(modulePkg, 0);
            } catch (PackageManager.NameNotFoundException e) {
                if (!stealth) {
                    Log.w(TAG, "Module " + modulePkg + " is not installed; skipping hooks.");
                }
                return;
            }

            String sourceDir = moduleInfo.sourceDir;
            if (sourceDir == null || sourceDir.isEmpty()) {
                return;
            }

            File moduleApk = new File(sourceDir);
            if (!moduleApk.exists() || !moduleApk.canRead()) {
                return;
            }

            PineConfig.debug = false;
            PineConfig.debuggable = false;
            PineConfig.antiChecks = stealth;
            PineConfig.disableHiddenApiPolicy = true;
            PineConfig.disableHiddenApiPolicyForPlatformDomain = true;

            if (!stealth) {
                Log.i(TAG, "Loading " + modulePkg + " from " + sourceDir + " into " + packageName);
            }
            PineXposed.loadModule(moduleApk);
            PineXposed.onPackageLoad(
                    packageName,
                    processName != null ? processName : packageName,
                    context.getApplicationInfo(),
                    true,
                    context.getClassLoader()
            );
            if (!stealth) {
                Log.i(TAG, "Loaded " + modulePkg + " into " + packageName);
            }
        } catch (Throwable t) {
            if (!stealth) {
                Log.e(TAG, "Failed to load " + modulePkg, t);
            }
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
