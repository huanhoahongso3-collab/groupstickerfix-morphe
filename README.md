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

> **Spotify support:** The Spotify patch is a separate direct Java bytecode implementation. It does **not** use Pine or the installed GroupStickerFix module. Ported features from [upgraded-disco](https://github.com/huanhoahongso3-collab/upgraded-disco) include AdBlock, Monet theme colors, RoundyUI, screenshot restriction bypass, Web Player ID / WebView login helper, network logger, always-on anti-detection guards, and a runtime settings sheet (long-press the profile avatar; the Premium toggle is intentionally hidden and premium-only hooks are not included). Runtime preferences use `spotify_prefs`. See [Spotify Hooks and Symptoms](docs/SPOTIFY_HOOKS_AND_SYMPTOMS.md) for per-hook symptoms and rediscovery steps.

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

## Finding Spotify Hooks by Symptom

Because the Spotify patch is version-pinned direct bytecode patching, obfuscated smali class names and callsites can change between releases. Use the separate maintainer/AI rediscovery guide, which maps every hook to its symptom, log line, search strings, and decoding workflow:

**[Spotify Hooks and Symptoms (Rediscovery Guide)](docs/SPOTIFY_HOOKS_AND_SYMPTOMS.md)**

It covers:

- Bootstrap (`Application.attachBaseContext`/`onCreate`) and `NativeHttpConnection.send` (AdBlock, Web Playback spoofing, network logger).
- All 58 callsite wrappers for Monet, RoundyUI, and always-on guards, plus constructor pairs, card/artwork/BottomSheet hooks, and `onAttachedToWindow` view hooks.
- Ravelin/integrity structural fingerprints, exact strings, and early-return behavior.
- Profile avatar long-press settings, Window.Callback touch/volume handling, and the WebView cookie/device-ID flow.
- Intentionally skipped/unmapped upstream hooks and a version-port checklist.

Quick rules: decode the target APK with **apktool only** (do not use `jadx`), never add Pine to Spotify, keep `extensions/extension/` untouched, and rediscover smali from the symptom, log tag, stable strings, and framework callsite patterns rather than relying on old obfuscated class names.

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
