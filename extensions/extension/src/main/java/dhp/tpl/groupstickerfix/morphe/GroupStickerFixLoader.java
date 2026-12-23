package dhp.tpl.groupstickerfix.morphe;

import android.app.Application;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.util.Enumeration;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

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
    private static final Set<String> LOADED_MODULES = ConcurrentHashMap.newKeySet();

    private GroupStickerFixLoader() {}

    public static void init(Context context) {
        init(context, DEFAULT_MODULE_PKG, false);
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

            // Pine's ModuleClassLoader only sees the system native library directories
            // unless it is given a search path. Modules that bundle DexKit (or any other
            // JNI library in their APK) call System.loadLibrary from that class loader,
            // so extract the module's matching-ABI libraries into app-private storage
            // and hand that directory to Pine.
            File nativeDir = null;
            try {
                nativeDir = extractModuleNativeLibraries(context, moduleApk);
            } catch (Throwable t) {
                if (!stealth) {
                    Log.w(TAG, "Failed to extract native libraries for " + modulePkg, t);
                }
            }
            PineXposed.loadModule(moduleApk, nativeDir != null ? nativeDir.getAbsolutePath() : null, false);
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

    /**
     * Copies lib/<abi>/*.so from the module APK into an app-private directory and
     * returns that directory, or null when the APK has no native libraries for a
     * supported ABI.
     */
    private static File extractModuleNativeLibraries(Context context, File moduleApk) throws IOException {
        String[] abis = Build.SUPPORTED_ABIS;
        if (abis == null || abis.length == 0) {
            return null;
        }

        File nativeDir = new File(context.getCodeCacheDir(), "pine-module-native");
        if (nativeDir.exists()) {
            File[] stale = nativeDir.listFiles();
            if (stale != null) {
                for (File file : stale) {
                    if (file.isFile()) {
                        // Best effort; overwritten below if deletion fails.
                        file.delete();
                    }
                }
            }
        } else if (!nativeDir.mkdirs() && !nativeDir.isDirectory()) {
            throw new IOException("Could not create " + nativeDir);
        }

        try (ZipFile zip = new ZipFile(moduleApk)) {
            for (String abi : abis) {
                String prefix = "lib/" + abi + "/";
                boolean foundForAbi = false;
                Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    if (entry.isDirectory()) {
                        continue;
                    }
                    String name = entry.getName();
                    if (!name.startsWith(prefix) || !name.endsWith(".so")) {
                        continue;
                    }
                    String fileName = name.substring(prefix.length());
                    if (fileName.isEmpty() || fileName.indexOf('/') >= 0 || fileName.contains("..")) {
                        continue;
                    }
                    File output = new File(nativeDir, fileName);
                    try (InputStream in = zip.getInputStream(entry);
                         FileOutputStream out = new FileOutputStream(output)) {
                        byte[] buffer = new byte[16384];
                        int read;
                        while ((read = in.read(buffer)) != -1) {
                            out.write(buffer, 0, read);
                        }
                    }
                    foundForAbi = true;
                }
                if (foundForAbi) {
                    return nativeDir;
                }
            }
        }
        return null;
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
