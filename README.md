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

> **Spotify support:** Spotify uses separate direct Java bytecode patches and does **not** use Pine or the installed GroupStickerFix module. The Spotify patches are split by feature so each one can be enabled independently:
> - **Spotify Runtime** (shared dependency of the other Spotify feature patches) — bootstrap, WebView/Web Player runtime support, auto-open login, and volume keys.
> - **Spotify Monet Theme** — Monet color callsite wrappers, `ColorDrawable`/`PorterDuffColorFilter` subclass rewrites, and View attach hooks.
> - **Spotify RoundyUI** — rounded cards/artwork/outlines/bottom sheets and custom-drawn shapes.
> - **Spotify AdBlock** — blocks ad/tracking HTTP requests in `NativeHttpConnection.send`.
> - **Spotify Web Player** — Web Device ID spoofing in HTTP requests plus the MediaSession playback guard.
> - **Spotify Network Logger** — logs HTTP requests from `NativeHttpConnection.send`.
> - **Spotify Screenshot Restriction Bypass** — removes `FLAG_SECURE` and secure SurfaceView protection.
> - **Spotify Anti-Detection (Root / Hook / Integrity Bypass)** — Ravelin/signature/integrity structural patches plus Xposed class-lookup, telemetry DNS, and preference-clearing guards.
>
> Selected Spotify patches are always enabled by default; there is no in-app runtime settings sheet or feature toggle. `spotify_prefs` stores only Web Player session data (cookies and device ID). Premium-only hooks are not included. See [Spotify Hooks and Symptoms](docs/SPOTIFY_HOOKS_AND_SYMPTOMS.md) for per-hook symptoms and rediscovery steps.

> **Spotify anti-detection note:** The Spotify anti-detection patch implements its guards in injected Java helpers and bytecode callsite rewrites: Xposed/LSPosed/LSPatch class lookups are blocked, telemetry/analytics DNS hosts are redirected to localhost, `SharedPreferences.Editor.remove` clearing is blocked, and Ravelin/signature/integrity checks are bypassed. No Pine runtime is loaded into Spotify.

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
1. **Shared runtime (`Spotify Runtime`)** — `SpotifyRuntime.init(Context)` is injected after Spotify's `Application.attachBaseContext(Context)` super call (falling back to `onCreate()`). It registers activity lifecycle callbacks, initializes Monet palette colors, and manages the Web Player WebView and volume-key handling. Every other Spotify feature patch depends on this patch, and each selected feature patch runs its hook unconditionally with no runtime toggle.
2. **Direct bytecode callsite rewrites** — Each feature patch only applies its own wrappers to `extensions/spotify.mpe`:
   - **Monet Theme**: color transforms (`ColorDrawable`, `GradientDrawable`, `Paint`, `Canvas`, `Window`, `TextView`, resources/typed arrays, etc.), constructor pairs, and View attach hooks.
   - **RoundyUI**: shape/radius hooks (`ImageView`, `CardView`, `MaterialCardView`, `EncoreCard`, `Outline`, `Canvas`, `Path`, `ArtworkView`, `BottomSheetBehavior`), card constructor hooks, and View attach hooks.
   - **AdBlock / Web Player / Network Logger**: each selected patch injects its own `NativeHttpConnection.send` hook; Web Player also guards `MediaSession.setPlaybackToRemote` and auto-opens the WebView login at startup.
   - **Screenshot Restriction Bypass**: `Window.setFlags`, `Window.addFlags`, and `SurfaceView.setSecure`.
   - **Anti-Detection**: structural Ravelin/signature/integrity patches plus `Class.forName`, DNS, and preference-clearing wrappers.
3. **Runtime WebView** — When the Web Player patch is selected, the WebView login opens automatically at startup with no runtime settings step. It captures Spotify web cookies/device ID, restores sessions, and injects the Web Player session/playback hooks without Pine.
4. **Constructors & views** — Monet rewrites `ColorDrawable`/`PorterDuffColorFilter` construction pairs to injected subclasses; Monet and RoundyUI inject their own `onAttachedToWindow` hooks; RoundyUI injects card constructor and bottom-sheet layout hooks.

## Finding Spotify Hooks by Symptom

Because the Spotify patches are version-pinned direct bytecode patching, obfuscated smali class names and callsites can change between releases. Use the separate maintainer/AI rediscovery guide, which maps every hook to its symptom, log line, search strings, and decoding workflow:

**[Spotify Hooks and Symptoms (Rediscovery Guide)](docs/SPOTIFY_HOOKS_AND_SYMPTOMS.md)**

It covers:

- Bootstrap (`Application.attachBaseContext`/`onCreate`) and `NativeHttpConnection.send` (AdBlock, Web Playback spoofing, network logger).
- All 58 callsite wrappers for Monet, RoundyUI, and always-on guards, plus constructor pairs, card/artwork/BottomSheet hooks, and `onAttachedToWindow` view hooks.
- Ravelin/integrity structural fingerprints, exact strings, and early-return behavior.
- Runtime bootstrap, Web Player WebView auto-login, volume-key handling, and the WebView cookie/device-ID flow.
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
