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

> **Spotify support:** Spotify uses separate direct Java bytecode patches and does **not** use Pine or the installed GroupStickerFix module. The Spotify patches are split by feature so each one can be enabled independently, except **Spotify Runtime**, which is mandatory:
> - **Spotify Runtime** (**required — cannot be deselected**) — bootstrap, WebView/Web Player runtime support, auto-open login, and volume keys. Morphe Manager forces this patch to stay selected (locked on) and prevents deselecting it. **Spotify Runtime must be selected for any Spotify mod to work**; every other Spotify patch depends on it.
> - **Spotify Monet Theme** — Monet color callsite wrappers, `ColorDrawable`/`PorterDuffColorFilter` subclass rewrites, and View attach hooks.
> - **Spotify RoundyUI** — rounded cards/artwork/outlines/bottom sheets and custom-drawn shapes.
> - **Spotify AdBlock** — blocks ad/tracking HTTP requests in `NativeHttpConnection.send`.
> - **Spotify Web Player** — Web Device ID spoofing in HTTP requests plus the MediaSession playback guard.
> - **Spotify Network Logger** — logs HTTP requests from `NativeHttpConnection.send`.
> - **Spotify Screenshot Restriction Bypass** — removes `FLAG_SECURE` and secure SurfaceView protection.
> - **Spotify Anti-Detection (Root / Hook / Integrity Bypass)** — Ravelin/signature/integrity structural patches plus Xposed class-lookup, telemetry DNS, and preference-clearing guards.
>
> **Spotify Runtime is mandatory:** In Morphe Manager it is automatically selected, locked on, and cannot be deselected. Leave it selected whenever you patch Spotify — without it, none of the other Spotify patches work. Selected Spotify patches are always active; there is no in-app runtime settings sheet or feature toggle. `spotify_prefs` stores only Web Player session data (cookies and device ID). Premium-only hooks are not included. See [Spotify Hooks and Symptoms](docs/SPOTIFY_HOOKS_AND_SYMPTOMS.md) for per-hook symptoms and rediscovery steps.

> **Spotify anti-detection note:** The Spotify anti-detection patch implements its guards in injected Java helpers and bytecode callsite rewrites: Xposed/LSPosed/LSPatch class lookups are blocked, telemetry/analytics DNS hosts are redirected to localhost, `SharedPreferences.Editor.remove` clearing is blocked, and Ravelin/signature/integrity checks are bypassed. No Pine runtime is loaded into Spotify.

> **Scope & combining patches:** These patches are primarily made to work for my own setup/modules. Messenger, Instagram, and Zalo inject a runtime Xposed loader targeting **any** app version; Spotify targets the specific version listed above. You can freely combine them with other Morphe patch bundles (e.g., Hush\* counterparts and similar patches) to add more features.

> Tested module targets in `GroupStickerFix`: Messenger 587–590, Instagram 458, Zalo 26.10.02 / 26.12.01. Other versions rely on GroupStickerFix's DexKit fingerprints matching at runtime.

## Switch Spotify Playback to Web Player

After patching Spotify with **Spotify Runtime** (required and permanently selected in Morphe Manager) and the **Spotify Web Player** patch enabled:

1. **Launch the patched Spotify app.** The WebView login opens automatically on first run. Sign in with your Spotify account and complete any captcha/2FA steps; the WebView minimizes itself to a hidden 1×1 view once you reach `open.spotify.com`.
2. **Start playing a track** in Spotify so the connect session is active.
3. Open **Now Playing** and tap the **Devices / Connect** icon (the speaker/device icon).
4. Select the **Web Player** device in the device list. It may appear as **Web Player**, **Web browser**, **Chrome**, or a computer/web device belonging to the patched app. Playback now goes through the hidden WebView.
5. **To switch back or re-select it later**, open Now Playing → **Devices** again and choose **Web Player**. You can switch between your phone and Web Player at any time; the app UI stays on your phone while the audio stream is rendered by WebView.

The WebView playback session is kept alive in the background: it acquires partial wake and Wi-Fi locks while active, keeps WebView timers resumed, spoofs page visibility so Spotify Web Player does not pause when the app is backgrounded or when you open the song picker, and runs a media watchdog that unmutes/restores volume and resumes stalled playback. If the WebView renderer is killed by Android, the hidden WebView is rebuilt automatically and restores your saved session. For best results, disable aggressive battery optimization/background limits for Spotify on OEM ROMs (Xiaomi/HyperOS, Oppo/ColorOS, Vivo/OriginOS, Samsung) so the app process itself is not frozen or killed by the system.

> If audio ever stops, gets muted, or switches back to the phone speaker after a device change, open **Now Playing → Devices** and select **Web Player** again. You do not need to log in again; cookies and device ID are saved in `spotify_prefs`.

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
1. **Shared runtime (`Spotify Runtime`)** — **Required and forced selected in Morphe Manager (locked on, non-deselectable).** `SpotifyRuntime.init(Context)` is injected after Spotify's `Application.attachBaseContext(Context)` super call (falling back to `onCreate()`). It registers activity lifecycle callbacks, initializes Monet palette colors, and manages the Web Player WebView and volume-key handling. Every other Spotify feature patch depends on this patch, and each selected feature patch runs its hook unconditionally with no runtime toggle. If Spotify Runtime is missing, the Spotify helper classes are not loaded and none of the Spotify mods work.
2. **Direct bytecode callsite rewrites** — Each feature patch only applies its own wrappers to `extensions/spotify.mpe`:
   - **Monet Theme**: color transforms (`ColorDrawable`, `GradientDrawable`, `Paint`, `Canvas`, `Window`, `TextView`, resources/typed arrays, etc.), constructor pairs, and View attach hooks.
   - **RoundyUI**: shape/radius hooks (`ImageView`, `CardView`, `MaterialCardView`, `EncoreCard`, `Outline`, `Canvas`, `Path`, `ArtworkView`, `BottomSheetBehavior`), card constructor hooks, and View attach hooks.
   - **AdBlock / Web Player / Network Logger**: each selected patch injects its own `NativeHttpConnection.send` hook; Web Player also guards `MediaSession.setPlaybackToRemote` and auto-opens the WebView login at startup.
   - **Playback permissions**: the shared runtime resource patch ensures `WAKE_LOCK`, `ACCESS_WIFI_STATE`, and `CHANGE_WIFI_STATE` are declared in the patched manifest for background WebView playback locks.
   - **Screenshot Restriction Bypass**: `Window.setFlags`, `Window.addFlags`, and `SurfaceView.setSecure`.
   - **Anti-Detection**: structural Ravelin/signature/integrity patches plus `Class.forName`, DNS, and preference-clearing wrappers.
3. **Runtime WebView** — When the Web Player patch is selected, the WebView login opens automatically at startup with no runtime settings step. It captures Spotify web cookies/device ID, restores sessions, and injects the Web Player session/playback hooks without Pine. During activity background/foreground transitions the runtime keeps WebView timers and renderer priority active, acquires playback wake/Wi-Fi locks, injects visibility spoofing and media tracking, runs a 1.5-second watchdog that restores muted/zero volume and retries paused playback while the UI still shows Pause, and rebuilds the hidden WebView if its renderer process is killed. The hidden page uses `opacity:0` instead of `display:none` so Chromium does not suspend its media pipeline.
4. **Constructors & views** — Monet rewrites `ColorDrawable`/`PorterDuffColorFilter` construction pairs to injected subclasses; Monet and RoundyUI inject their own `onAttachedToWindow` hooks; RoundyUI injects card constructor and bottom-sheet layout hooks.

## Finding Spotify Hooks by Symptom

Because the Spotify patches are version-pinned direct bytecode patching, obfuscated smali class names and callsites can change between releases. Use the separate maintainer/AI rediscovery guide, which maps every hook to its symptom, log line, search strings, and decoding workflow:

**[Spotify Hooks and Symptoms (Rediscovery Guide)](docs/SPOTIFY_HOOKS_AND_SYMPTOMS.md)**

It covers:

- Bootstrap (`Application.attachBaseContext`/`onCreate`) and `NativeHttpConnection.send` (AdBlock, Web Playback spoofing, network logger).
- All 58 callsite wrappers for Monet, RoundyUI, and always-on guards, plus constructor pairs, card/artwork/BottomSheet hooks, and `onAttachedToWindow` view hooks.
- Ravelin/integrity structural fingerprints, exact strings, and early-return behavior.
- Runtime bootstrap, background/foreground WebView lifecycle, volume-key handling, Web Player auto-login, cookie/device-ID capture, and playback-resilience (locks, watchdog, renderer recovery).
- Intentionally skipped/unmapped upstream hooks and a version-port checklist.

Quick rules: decode the target APK with **apktool only** (do not use `jadx`), never add Pine to Spotify, keep `extensions/extension/` untouched, and rediscover smali from the symptom, log tag, stable strings, and framework callsite patterns rather than relying on old obfuscated class names.

## Non-Root Limitations

- **`XSharedPreferences`:** On non-root Android, `GroupStickerFix`'s `HookPrefs` cannot read the module's private `shared_prefs` file inside the target app process. `HookPrefs` automatically falls back to `Prefs.defaultValue(key)` (all tweaks enabled except the experimental video Instant upload). To toggle individual tweaks on non-root, you can later add a `ContentProvider` IPC bridge in `GroupStickerFix`.
- **Signature / Splits:** When patching APKM/XAPK splits, merge to a universal APK first if your manager requires a single APK.
- **Spotify version lock:** The direct Spotify patches target `9.2.14.22` only. Premium-only upstream features (UnlockPremium, LogOutPatch, SanitizeSharingLinks, FixThirdPartyLaunchersWidgets, PlaybackMonitor) are intentionally omitted, and there is no runtime settings UI.

## Build

Requires JDK 21 and Android SDK (configured automatically in `.github/workflows/release.yml` on GitHub Actions):

```bash
./gradlew :patches:buildAndroid
```

The compiled bundle is written to `patches/build/libs/patches-*.mpp`.
