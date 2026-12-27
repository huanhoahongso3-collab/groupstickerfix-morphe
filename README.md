# GroupStickerFix Morphe Patches

A Morphe patch bundle (`.mpp`) that enables the [**Group Sticker Fix**](https://github.com/huanhoahongso3-collab/GroupStickerFix) LSPosed/Xposed module (`dhp.tpl.groupstickerfix`) on **non-root** Android devices, and includes built-in direct bytecode patches for **Spotify** (no Pine or external module required).

## Add to Morphe

Click the button below, or manually add this repository URL in Morphe Manager: `https://github.com/huanhoahongso3-collab/groupstickerfix-morphe`

<a href="https://morphe.software/add-source?github=huanhoahongso3-collab/groupstickerfix-morphe">
  <img src=".github/assets/add-to-morphe.svg" alt="Add to Morphe" height="48">
</a>

> **Prerequisite:** Install the **Group Sticker Fix** module APK from the [original GroupStickerFix repository](https://github.com/huanhoahongso3-collab/GroupStickerFix/releases) on your device. This Morphe bundle loads that module dynamically at runtime.

Instead of re-implementing every hook as fragile static smali patches, this bundle injects [Pine](https://github.com/canyie/pine) (`core:0.3.0` + `xposed:0.2.0`) and a lightweight runtime loader (`GroupStickerFixLoader`) into the target app's `Application` startup. When the patched app launches, it dynamically loads the **installed** `GroupStickerFix` APK from `/data/app/...` via `PineXposed` — keeping all DexKit-based hooks working across **any app version** supported by your module.

## Supported Apps

| App | Package Name | Module | Versions |
| --- | --- | --- | --- |
| Messenger | `com.facebook.orca` | `dhp.tpl.groupstickerfix` | Any (`null`) |
| Instagram | `com.instagram.android` | `dhp.tpl.groupstickerfix` | Any (`null`) |
| Zalo | `com.zing.zalo` | `dhp.tpl.groupstickerfix` | Any (`null`) |
| Spotify | `com.spotify.music` | Built-in direct patches (no Pine) | `9.2.14.22` |

> **Spotify support:** The Spotify patch is a separate direct Java bytecode implementation. It does **not** use Pine or the installed GroupStickerFix module. Ported features from [upgraded-disco](https://github.com/huanhoahongso3-collab/upgraded-disco) include AdBlock, Monet theme colors, RoundyUI, screenshot restriction bypass, Web Player ID / WebView login helper, network logger, always-on anti-detection guards, and a runtime settings sheet (long-press the profile avatar; the Premium toggle is intentionally hidden and premium-only hooks are not included). Runtime preferences use `spotify_prefs`.

> **Spotify anti-detection note:** The Spotify patch implements its guards in injected Java helpers and bytecode callsite rewrites: Xposed/LSPosed/LSPatch class lookups are blocked, telemetry/analytics DNS hosts are redirected to localhost, `SharedPreferences.Editor.remove` clearing is blocked, and Ravelin/signature/integrity checks are bypassed. No Pine runtime is loaded into Spotify.

> **Scope & combining patches:** These patches are primarily made to work for my own setup/modules. Messenger, Instagram, and Zalo inject a runtime Xposed loader targeting **any** app version; Spotify targets the specific version listed above. You can freely combine them with other Morphe patch bundles (e.g., Hush\* counterparts and similar patches) to add more features.

> Tested module targets in `GroupStickerFix`: Messenger 587–590, Instagram 458, Zalo 26.10.02 / 26.12.01. Other versions rely on GroupStickerFix's DexKit fingerprints matching at runtime.

## How It Works

### Messenger / Instagram / Zalo
1. **Resource patch (`AndroidManifest.xml` + native lib)**
   - Adds `<queries><package android:name="dhp.tpl.groupstickerfix" /></queries>` for Android 11+ (API 30+) package visibility.
   - Reads the target app's `android:name` `<application>` class.
   - Copies `libpine.so` (`arm64-v8a` / `armeabi-v7a`) into the APK's `lib/<abi>/` folder.
2. **Bytecode patch (`GroupStickerFixLoader`)**
   - Merges `extensions/extension.mpe` (Pine + `PineXposed` + `GroupStickerFixLoader`).
   - Walks the target app's `Application` class hierarchy to inject `GroupStickerFixLoader.init(context)` right after `super.attachBaseContext(base)` (falling back to `super.onCreate()`).
3. **Runtime**
   - If `dhp.tpl.groupstickerfix` is installed, `PineXposed.loadModule(moduleApk)` loads `assets/xposed_init` (`dhp.tpl.groupstickerfix.HookEntry`), calls `initZygote` with the module's APK path (so DexKit loads `libdexkit.so` directly from the installed module APK), and calls `handleLoadPackage`.
   - If `dhp.tpl.groupstickerfix` is not installed, the loader logs a warning and returns cleanly so the app starts normally.

### Spotify
1. **Bootstrap** — `SpotifyRuntime.init(Context)` is injected after Spotify's `Application.attachBaseContext(Context)` super call (falling back to `onCreate()`). It writes defaults to `spotify_prefs`, registers activity lifecycle callbacks, wraps `Window.Callback` for profile-avatar long-press and Web Player volume keys, and initializes Monet palette colors.
2. **Direct bytecode callsite rewrites** — Framework and app callsites are redirected to injected static wrappers in `extensions/spotify.mpe`:
   - Monet color transformations (`ColorDrawable`, `GradientDrawable`, `Paint`, `Canvas`, `Window`, `TextView`, resources/typed arrays, etc.).
   - RoundyUI shape/radius hooks (`ImageView`, `CardView`, `MaterialCardView`, `EncoreCard`, `Outline`, `Canvas`, `Path`, `ArtworkView`, `BottomSheetBehavior`).
   - Anti-detection guards (`Class.forName`, DNS hosts, preference clearing) and screenshot/media-session guards.
   - AdBlock, Web Player spoofing, and network logging in `NativeHttpConnection.send`.
3. **Runtime UI** — Long-pressing the profile avatar opens the programmatic settings sheet. The WebView flow captures Spotify web cookies/device ID, restores sessions, and injects the Web Player session/playback hooks without Pine.
4. **Constructors & views** — `ColorDrawable`/`PorterDuffColorFilter` construction pairs are rewritten to injected subclasses; `onAttachedToWindow` overrides of View subclasses receive Monet/RoundyUI hooks; card constructors and bottom-sheet layout hooks are injected directly.

## Finding Spotify Traces (Maintainer / AI Playbook)

The Spotify patch is version-pinned and uses **direct Java bytecode patching**. Do **not** add Pine to Spotify and do **not** use `jadx`; decode the target APK with `apktool` and inspect the produced smali. When porting to a new Spotify version or debugging a missing hook, rediscover traces with the workflow below.

### 1. Decode the APK and identify the application class

```bash
apktool d -f -o /tmp/spotify apk/base.apk
grep -n 'android:name=' /tmp/spotify/AndroidManifest.xml | head
grep -R -n '^\.class.*Lcom/spotify/music/SpotifyApplication;' /tmp/spotify/smali*
```

Follow `.super` links from the `android:name` class until `Landroid/app/Application;`. In `9.2.14.22` the chain is `SpotifyApplication -> p.q4i1 -> p.pbr -> Application`. Locate `attachBaseContext(Landroid/content/Context;)V` (preferred) or `onCreate()V`, find the `invoke-super ...->attachBaseContext` call, and insert `SpotifyRuntime.init(Context)` immediately after it. `SpotifyPatch.kt` does this dynamically with `findMethodInHierarchy`, `findAfterSuperCall`, and `parameterRegisters`; only update `SPOTIFY_APPLICATION_CLASS` if the stable app class is renamed. If the fallback `onCreate()` is used, pass the `Application` (`this`) register, not a missing local.

### 2. Find `NativeHttpConnection.send`

```bash
find /tmp/spotify/smali* -name 'NativeHttpConnection.smali'
grep -n -A45 '^\.method public send(Lcom/spotify/core/http/HttpRequest;Lcom/spotify/core/http/HttpOptions;)V' \
  /tmp/spotify/smali*/com/spotify/core/http/NativeHttpConnection.smali
grep -n '^\.field' /tmp/spotify/smali*/com/spotify/core/http/HttpRequest.smali
```

Verify `HttpRequest` field names before editing `SpotifyHttp.java` (`url`, `method`, `headers:[B`, `body:[B`, `sourceIdentifier` in the current target). Check the method's `.locals` count and parameter registers before injecting the early-return snippet; the current `send` has `.locals 1`, so `v0` is safe for the injected `move-result`/`if-eqz` branch. The injected code must be:

```smali
invoke-static {p1, p2}, Ldhp/tpl/groupstickerfix/spotify/SpotifyHttp;->processRequest(Ljava/lang/Object;Ljava/lang/Object;)Z
move-result v0
if-eqz v0, :morphe_http_continue
return-void
:morphe_http_continue
```

Keep the label unique and preserve the original body after it.

### 3. Enumerate framework callsites for wrapper rewrites

The wrapper map in `SpotifyPatch.kt` (`SPOTIFY_WRAPPERS`) rewrites **app callsites**, not framework classes. Search all decoded dex trees, not just `smali/`:

```bash
grep -R -n -E 'invoke-(virtual|interface|static|direct)(/range)? .*Landroid/.*;->' /tmp/spotify/smali* > /tmp/callsites.txt
grep -E 'ColorDrawable;->|GradientDrawable;->|Canvas;->|Outline;->|Path;->|ImageView;->setImageDrawable|Window;->(setFlags|addFlags|setBackgroundDrawable|setStatusBarColor|setNavigationBarColor)|TextView;->(setTextColor|setHighlightColor)|Class;->forName|InetAddress;->|SharedPreferences\$Editor;->remove|MediaSession;->setPlaybackToRemote' /tmp/callsites.txt
```

For each target framework method, add a pair in `SPOTIFY_WRAPPERS`: original key (`Lframework/Class;->name(args)return`) and static helper descriptor with the receiver prepended (static framework methods do **not** get a receiver). Rules:

- Rewrite virtual/interface/static callsites with `invoke-static`/`invoke-static/range`, preserving the original register list. Verify the range/non-range form and never emit a non-range invoke with more than five registers.
- Skip `invoke-direct` callsites by default; allow one only when it is an app private method that must be wrapped (for example `ArtworkView.getContentRadius`). Do not rewrite `invoke-super`.
- Exclude injected extension packages (`Ldhp/tpl/groupstickerfix/spotify/` and `Lapp/morphe/extension/spotify/`) to avoid recursive wrapper calls.
- Confirm each original key actually exists in the target APK and each helper exists in the extension classes. Compile the Java helpers (`javac --release 17 -cp android.jar`) and check descriptors with `javap -s`; a descriptor mismatch fails only at runtime.

### 4. Constructor pairs and app-defined constructor hooks

For framework constructors that need a fallback subclass (`ColorDrawable`, `PorterDuffColorFilter`):

1. Search for `new-instance` and `<init>` callsites in all `smali*` trees.
2. Match the `new-instance` to the corresponding `invoke-direct`/`invoke-direct/range` using the **same receiver register** and require the `new-instance` type to equal the constructor's defining class.
3. Rewrite only supported constructor descriptors (`ColorDrawable`: `()V`, `(I)V`; `PorterDuffColorFilter`: `(ILandroid/graphics/PorterDuff$Mode;)V`) to the injected subclass (`SpotifyColorDrawable`, `SpotifyPorterDuffColorFilter`), changing the `new-instance` too.
4. If the nearest `new-instance` has a different type than the framework `invoke-direct` (for example Lottie's `new-instance v1, Lp/yuf1` followed by `PorterDuffColorFilter.<init>`), **skip that callsite** rather than corrupting the pair.

For app constructors that need post-initialization (`MaterialCardView`, `EncoreCard`), find every `<init>` callsite and insert a static helper call right after it using that instance's receiver register. For `onAttachedToWindow()V` overrides, find all overrides and confirm the class hierarchy reaches `View` (walk `.super` links; exclude `Dialog`, `Activity`, `Service`, and non-View classes). The existing `isViewClass` check does this automatically.

For `BottomSheetBehavior`, find the layout-child method by signature rather than relying on line numbers:

```bash
grep -R -n -A4 '^\.method.* h(Landroidx/coordinatorlayout/widget/CoordinatorLayout;Landroid/view/View;I)Z' \
  /tmp/spotify/smali*/com/google/android/material/bottomsheet/BottomSheetBehavior.smali
```

Its parameters are `(behavior, parent, child)`. Inject the 3-argument helper `SpotifyRoundy.afterBottomSheetChild(Object, Object, View)` at method entry so the parameters are contiguous registers; the two-argument overload is not safe for non-contiguous parameter registers.

### 5. Anti-detection / Ravelin traces

`SpotifyAntiDetectionPatch.kt` deliberately avoids hardcoded obfuscated class names. To update it, locate classes by stable string or structure:

- `DeviceProperties`: `classDefByOrNull("Lcom/ravelin/core/model/DeviceProperties;")` or a class containing `DeviceProperties(isEmulator=`, `isHookedUp=`, `isCodeIntegrityBreached=`. Patch the primary constructor's boolean parameters to benign values and force `Google Play Store` as install source.
- Root detector: class containing `ROOT management application detected` and `magisk`; force its boolean check to return false.
- Install source / code integrity: class containing `com.sec.android.app.samsungapps` with `(Application)Z` and `(Application)String` methods; force trusted true and package name `com.android.vending`.
- Integrity flags: classes containing `employee_validation_enabled`, `time_tracking_enabled`, and `validation_enabled`; force no-arg boolean getters to false and zero boolean constructor params.
- Native root checker: `com.ravelin.core.util.security.RootCheckerNative`; force `(Object[])Z`/boolean method false when present.
- App signature checks: find structurally a `(Context)Z` method that reads `getPackageName` and either calls `hasSigningCertificate` or compares a colon-separated hex digest (`^([0-9A-Fa-f]{2}:){15,}[0-9A-Fa-f]{2}$`); force true.
- Signature telemetry: class containing `Failed to get the application signatures` with an `invoke()Object` lambda and a byte field; return `""` only on the signature branch.
- Additional runtime guards in `SpotifyGuards.java` are callsite wrappers for `Class.forName`, DNS hosts, `SharedPreferences.Editor.remove`, screenshot flags/`SurfaceView.setSecure`, and `MediaSession.setPlaybackToRemote`. Search the target for these callsites and confirm each wrapper's descriptor exists.

### 6. Upstream hook mapping (`upgraded-disco`)

Use the upstream repository only as the behavior reference; translate every Xposed method hook into either a framework callsite wrapper, an injected constructor/view hook, or a runtime lifecycle callback:

- Monet: upstream `kt.a` color mapping and `jt`/theme hooks -> `SpotifyMonet.java` and `SPOTIFY_WRAPPERS`. Preserve the upstream result initialization (`accent200`) and vivid-green mapping behavior exactly.
- RoundyUI: upstream `ho` constructor/attach/ImageView/drawable hooks and `go` before-hooks -> `SpotifyRoundy.java`; keep drawable-switch/too-large exclusions and `ArtworkView` `6 -> dp16`, `7 -> dp24` radius remapping.
- Long-press settings/volume keys: upstream `va` and Web Playback hooks -> `SpotifyRuntime.java` lifecycle/Window.Callback proxy (framework `Window.Callback` can be wrapped at runtime; `Activity.dispatchTouchEvent` cannot be rewritten directly).
- Screenshot/playback prevention: upstream screenshot hooks -> `SpotifyGuards.java`.
- WebView: upstream `bs` cookie capture/restore and newer `zub` session/device-ID flow -> `SpotifyWebDialog.java` + `WebApp.java`; call `WebApp.onCookiesCaptured` through reflection if the app class cannot link directly.
- Always-on guards: upstream `zx`/`zy`/`zz`/`zza`/`ay` -> `SpotifyGuards.java` and `SpotifyAntiDetectionPatch.kt`. `LoadedFlags.get`, `AdsSettings.isAdsEnabled`, `CountdownBarView.onMeasure`, `MaterialShapeDrawable`, `p.iv21.e`, and `p.iqu.a` were not present/identifiably mapped in `9.2.14.22` and are intentionally skipped.
- **Do not port Premium-only hooks** (`UnlockPremium`, `LogOutPatch`, `SanitizeSharingLinks`, `FixThirdPartyLaunchersWidgets`, `PlaybackMonitor`). Keep showing only the intended runtime rows in `SpotifySettingsDialog.java` (no Premium toggle).

### 7. Verification checklist

1. Compile Java helpers against an Android stub jar:
   ```bash
   javac --release 17 -cp android.jar -d /tmp/spotify-classes $(find extensions/spotify/src/main/java -name '*.java')
   javap -classpath /tmp/spotify-classes -s <helper-class>
   ```
2. Check every `SPOTIFY_WRAPPERS` helper descriptor and every original framework key against the decoded target smali.
3. Compile Kotlin patches:
   ```bash
   ./gradlew :patches:compileKotlin --no-daemon --console=plain
   ```
4. Full bundle build (CI does this; requires Android SDK with platform/build-tools or `ANDROID_HOME`):
   ```bash
   ./gradlew :patches:buildAndroid --no-daemon --console=plain
   ```
5. Confirm `extensions/extension` is unchanged, `git status --short` shows only intended Spotify/README/metadata files, and test the built `.mpp` against a clean `9.2.14.22` APK. Keep temporary APKs/SDKs/caches out of git and clean build outputs after verification.

## Non-Root Limitations

- **`XSharedPreferences`:** On non-root Android, `GroupStickerFix`'s `HookPrefs` cannot read the module's private `shared_prefs` file inside the target app process. `HookPrefs` automatically falls back to `Prefs.defaultValue(key)` (all tweaks enabled except the experimental video Instant upload). To toggle individual tweaks on non-root, you can later add a `ContentProvider` IPC bridge in `GroupStickerFix`.
- **Signature / Splits:** When patching APKM/XAPK splits, merge to a universal APK first if your manager requires a single APK.
- **Spotify version lock:** The direct Spotify patch targets `9.2.14.22` only. Premium-only upstream features (UnlockPremium, LogOutPatch, SanitizeSharingLinks, FixThirdPartyLaunchersWidgets, PlaybackMonitor) are intentionally omitted, and the Premium settings toggle is hidden.

## Build

Requires JDK 21 and Android SDK (configured automatically in `.github/workflows/release.yml` on GitHub Actions):

```bash
./gradlew :patches:buildAndroid
```

The compiled bundle is written to `patches/build/libs/patches-*.mpp`.
