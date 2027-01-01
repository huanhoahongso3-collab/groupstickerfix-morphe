# GroupStickerFix Morphe Patches

A Morphe patch bundle (`.mpp`) that enables the [**Group Sticker Fix**](https://github.com/huanhoahongso3-collab/GroupStickerFix) LSPosed/Xposed module (`dhp.tpl.groupstickerfix`) on **non-root** Android devices, and includes built-in direct bytecode patches for **Spotify** (no Pine or external module required).

## Add to Morphe

Click the button below, or manually add this repository URL in Morphe Manager: `https://github.com/huanhoahongso3-collab/groupstickerfix-morphe`

<a href="https://morphe.software/add-source?github=huanhoahongso3-collab/groupstickerfix-morphe">
  <img src=".github/assets/add-to-morphe.svg" alt="Add to Morphe" height="48">
</a>

### Stable and dev (pre-release) channels

- **Stable channel (`main`)** — `patches-bundle.json` and `CHANGELOG.md` are updated for stable releases. Use the Add to Morphe button or add `https://github.com/huanhoahongso3-collab/groupstickerfix-morphe` as a source.
- **Dev channel (`dev`)** — every push to `main` publishes a new `X.Y.Z-dev.N` prerelease, updates `patches-bundle.json` on the `dev` branch, and commits a dev `CHANGELOG.md`. Dev versions always use the next version base above the latest stable release, and each stable release automatically refreshes the dev branch with a new `X.Y.Z-dev.N` build, so the pre-release toggle always resolves to a newer dev version even immediately after a stable release.
- **Enable dev patches in Morphe Manager** — add this repository using the repository URL or Add to Morphe button (not a `refs/heads/...`, pull request, or release/tag URL, which Morphe Manager keeps as a fixed source). Open **Sources**, expand **GroupStickerFix Morphe Patches**, and turn on **Pre-release patches**. Morphe Manager reads both the `main` and `dev` manifests and selects the newer version; with the toggle on, that is the `dev` build until the next stable release catches up. If the toggle is missing, remove the source and re-add it from the repository URL so Manager normalizes it to a branch endpoint.
- **Release changelogs** — `CHANGELOG.md` on both branches and every GitHub release body are generated automatically from conventional commit messages. Full history is built from repository tags down to the oldest release (`v1.0.0`), including prerelease entries in the dev changelog.

> **Prerequisite:** Install the **Group Sticker Fix** module APK from the [original GroupStickerFix repository](https://github.com/huanhoahongso3-collab/GroupStickerFix/releases) on your device. This Morphe bundle loads that module dynamically at runtime.

Instead of re-implementing every hook as fragile static smali patches, this bundle injects [Pine](https://github.com/canyie/pine) (`core:0.3.0` + `xposed:0.2.0`) and a lightweight runtime loader (`GroupStickerFixLoader`) into the target app's `Application` startup. When the patched app launches, it dynamically loads the **installed** `GroupStickerFix` APK from `/data/app/...` via `PineXposed` — keeping all DexKit-based hooks working across **any app version** supported by your module.

## Supported Apps

| App | Package Name | Module | Versions |
| --- | --- | --- | --- |
| Facebook | `com.facebook.katana` | `dhp.tpl.groupstickerfix` | Any (`null`) |
| Messenger | `com.facebook.orca` | `dhp.tpl.groupstickerfix` | Any (`null`) |
| Instagram | `com.instagram.android` | `dhp.tpl.groupstickerfix` | Any (`null`) |
| Zalo | `com.zing.zalo` | `dhp.tpl.groupstickerfix` | Any (`null`) |
| Spotify | `com.spotify.music` | Built-in direct patches (no Pine) | `9.2.14.22` |
| Any app *(opt-in)* | Any (`null`) | **Custom Xposed Module Loader (Pine)** — user-specified module package(s) | Any (`null`) |

> **Custom Xposed Module Loader (Pine):** A separate, universal, opt-in patch (`default = false`) that works on **any app and any version** (Spotify of any version, Zalo, Facebook, Messenger, Instagram, or any other Android app) without relying on any native Spotify patches or modifying the main `GroupStickerFix (Non-Root Module Loader)` patch.
> - **Xposed module packages** (`modulePackages`, required) — enter one or multiple installed LSPosed/Xposed module package names (separate multiple entries or use commas/spaces/newlines, e.g. `dhp.tpl.spotify.webview, dhp.tpl.groupstickerfix`). Each module gets its own `<queries>` entry in `AndroidManifest.xml` and its own isolated native library extraction directory under `codeCacheDir/pine-module-native/<modulePkg>/`.
> - **Stealth mode (Pine anti-checks)** (`stealthMode`, default `false`) — enables `PineConfig.antiChecks = true` and suppresses loader logcat output. Recommended for apps with root/hook detection such as Spotify.
> - All specified modules are loaded via `PineXposed.loadModule(...)`, and `PineXposed.onPackageLoad(...)` is invoked once after the batch finishes so each module receives a single `handleLoadPackage` callback.

> **Spotify support:** Spotify uses separate direct Java bytecode patches and does **not** use Pine or the installed GroupStickerFix module. The Spotify patches are split by feature so each one can be enabled independently, except **Spotify Runtime**, which is mandatory:
> - **Spotify Runtime** (**required — cannot be deselected**) — bootstrap, WebView/Web Player runtime support, media foreground service, system/network/audio/memory hooks, auto-open login, and volume keys. Morphe Manager forces this patch to stay selected (locked on) and prevents deselecting it. **Spotify Runtime must be selected for any Spotify mod to work**; every other Spotify patch depends on it.
> - **Spotify Monet Theme** — Monet color callsite wrappers, `ColorDrawable`/`PorterDuffColorFilter` subclass rewrites, and View attach hooks.
> - **Spotify RoundyUI** — rounded cards/artwork/outlines/bottom sheets and custom-drawn shapes.
> - **Spotify AdBlock** — blocks ad/tracking HTTP requests in `NativeHttpConnection.send`.
> - **Spotify Web Player** — Web Device ID spoofing in HTTP requests plus the MediaSession playback guard; persists/restores per-origin WebView login cookies across app restarts, enables Google password autofill in the login WebView, and automatically clears saved WebView login data when Spotify logs out.
> - **Spotify Network Logger** — logs HTTP requests from `NativeHttpConnection.send`.
> - **Spotify Screenshot Restriction Bypass** — removes `FLAG_SECURE` and secure SurfaceView protection.
> - **Spotify Anti-Detection (Root / Hook / Integrity Bypass)** — Ravelin/signature/integrity structural patches plus Xposed class-lookup, telemetry DNS, and preference-clearing guards.
>
> **Spotify Runtime is mandatory:** In Morphe Manager it is automatically selected, locked on, and cannot be deselected. Leave it selected whenever you patch Spotify — without it, none of the other Spotify patches work. Selected Spotify patches are always active; there is no in-app runtime settings sheet or feature toggle. `spotify_prefs` stores only Web Player session data (cookies and device ID). Premium-only hooks are not included. See [Spotify Hooks and Symptoms](docs/SPOTIFY_HOOKS_AND_SYMPTOMS.md) for per-hook symptoms and rediscovery steps.

> **Spotify anti-detection note:** The Spotify anti-detection patch implements its guards in injected Java helpers and bytecode callsite rewrites: Xposed/LSPosed/LSPatch class lookups are blocked, telemetry/analytics DNS hosts are redirected to localhost, `SharedPreferences.Editor.remove` clearing is blocked, and Ravelin/signature/integrity checks are bypassed. No Pine runtime is loaded into Spotify.

> **Scope & combining patches:** These patches are primarily made to work for my own setup/modules. Facebook, Messenger, Instagram, and Zalo inject a runtime Xposed loader targeting **any** app version; Spotify targets the specific version listed above. You can freely combine them with other Morphe patch bundles (e.g., Hush\* counterparts and similar patches) to add more features.

> Tested module targets in `GroupStickerFix`: Facebook 591.1.0.61.56, Messenger 587–590, Instagram 458, Zalo 26.10.02 / 26.12.01. Other versions rely on GroupStickerFix's DexKit fingerprints matching at runtime.

## Switch Spotify Playback to Web Player

After patching Spotify with **Spotify Runtime** (required and permanently selected in Morphe Manager) and the **Spotify Web Player** patch enabled:

1. **Launch the patched Spotify app.** The WebView login opens automatically on first run, with Google Password Manager/autofill enabled on the login fields. Sign in with your Spotify account and complete any captcha/2FA steps; the WebView minimizes itself to a hidden 1×1 view once you reach `open.spotify.com`. The login cookies (`sp_dc` and the other Spotify session cookies) are saved as a versioned, per-origin snapshot in `spotify_prefs` and restored before the WebView loads on later launches, so restarting the app keeps you logged in without prompting again.
2. **Start playing a track** in Spotify so the connect session is active.
3. Open **Now Playing** and tap the **Devices / Connect** icon (the speaker/device icon).
4. Select the **Web Player** device in the device list. It may appear as **Web Player**, **Web browser**, **Chrome**, or a computer/web device belonging to the patched app. Playback now goes through the hidden WebView.
5. **To switch back or re-select it later**, open Now Playing → **Devices** again and choose **Web Player**. You can switch between your phone and Web Player at any time; the app UI stays on your phone while the audio stream is rendered by WebView.

The WebView playback session is kept alive across app switches, screen on/off, song switches, the song picker, rotation/configuration changes, and long sessions:

- **Foreground playback service** — while WebView playback is active, `SpotifyPlaybackService` runs as an Android `mediaPlayback` foreground service so Android 12+ does not freeze the cached app process or throttle the hidden WebView. A low-importance ongoing notification titled **Spotify Web Player** with **Background playback active** is shown (tap it to return to Spotify). Partial wake lock and high-performance Wi-Fi lock are held while playback is active and released when the WebView is gone or after the 30-second idle grace period.
- **Visibility-proof WebView + JS resilience** — the hidden `ResilientWebView` overrides `getVisibility()`/`getWindowVisibility()`/`isShown()`, keeps reporting visible/focused even when the host Activity is paused, and suppresses `onDetachedFromWindow` teardown while a detached playback WebView is being preserved; JS overrides `document.hidden`/`visibilityState`/`hasFocus()`, suppresses `visibilitychange`/`webkitvisibilitychange`/`blur`/`freeze` (and `pagehide`/`beforeunload` while playing on `open.spotify.com`), and re-applies visibility from a 1-second native keepalive plus an in-page 1-second heartbeat. The media watchdog force-unmutes and restores volume whenever a tracked media element is actively playing (`!paused && !ended`), even if localized play/pause labels and MediaSession state are missing or stale, tracks playback progress and `timeupdate`/`play` events as additional detection, briefly resumes suspended Web Audio contexts, resumes paused/stalled playback, and recovers stream errors with a throttled `load()` + `play()` retry.
- **System and lifecycle reassertion** — playback is re-asserted after Activity resume/background, screen on/off, user present, configuration/power-save/airplane-mode broadcasts, network lost/available, audio output route changes, and low-memory/trim callbacks. Low-memory and trim callbacks do not tear down the WebView; cookies are flushed on memory and background events.
- **Configuration changes and host handoff / background preservation** — when an Activity is recreated (for example on rotation), another Activity takes over, or the host Activity is destroyed with no next Activity yet (for example when switching away from Spotify), the existing WebView is detached from the old dialog window instead of being destroyed or reloaded. If no Activity is ready, the WebView, foreground service, wake/Wi-Fi locks, and JS watchdog stay alive in detached mode; the transfer-timeout check only reasserts playback and keeps waiting instead of stopping it, and a resumed Activity reattaches the live WebView. Unexpected dialog dismissal also preserves the WebView instead of tearing it down. The login/player page keeps playing without restarting.
- **Renderer recovery** — if Android reports the WebView renderer unresponsive, the runtime first sends a bounded JavaScript probe (1.5-second timeout) so a transient busy renderer is not killed. A truly unresponsive or crashed renderer is rebuilt with backoff (750 ms, then capped 4 seconds for repeated losses within 30 seconds), restoring cookies/device ID and resuming the last Spotify URL so playback returns to the same page.
- **Main-frame error tracking** — main-frame load failures are logged; when the network becomes available again the WebView reloads/reconnects and dispatches an `online` event so the player reconnects.

For best results, disable aggressive battery optimization/background limits for Spotify on OEM ROMs (Xiaomi/HyperOS, Oppo/ColorOS, Vivo/OriginOS, Samsung) so the app process itself is not frozen or killed by the system. If the notification is hidden by Android 13+ notification settings, the foreground service still protects playback, but allowing notifications for Spotify is recommended so you can see that playback is active.

> If audio ever stops, gets muted, or switches back to the phone speaker after a device change, open **Now Playing → Devices** and select **Web Player** again. You do not need to log in again; cookies and device ID are saved in `spotify_prefs`.

> **Logout behavior:** Logging out in Spotify (user-initiated, forced/remote logout, account switch, or the user-graduation/login-takeover flows handled by Spotify's central LogoutService) automatically clears the saved WebView session: `web_cookies` and `web_device_id` are removed from `spotify_prefs`, the playback WebView is stopped and destroyed, WebView cookies are removed and flushed, and WebView storage/form data/auth history is deleted. The next launch opens the login page instead of restoring the old session. Clearing app data still works as before.

## How It Works

### Facebook / Messenger / Instagram / Zalo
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
1. **Shared runtime (`Spotify Runtime`)** — **Required and forced selected in Morphe Manager (locked on, non-deselectable).** `SpotifyRuntime.init(Context)` is injected after Spotify's `Application.attachBaseContext(Context)` super call (falling back to `onCreate()`). It registers activity lifecycle callbacks plus system broadcast/network/audio-device/component-memory hooks, initializes Monet palette colors, and manages the Web Player WebView, media foreground service, and volume-key handling. Every other Spotify feature patch depends on this patch, and each selected feature patch runs its hook unconditionally with no runtime toggle. If Spotify Runtime is missing, the Spotify helper classes are not loaded and none of the Spotify mods work.
2. **Direct bytecode callsite rewrites** — Each feature patch only applies its own wrappers to `extensions/spotify.mpe`:
   - **Monet Theme**: color transforms (`ColorDrawable`, `GradientDrawable`, `Paint`, `Canvas`, `Window`, `TextView`, resources/typed arrays, etc.), constructor pairs, and View attach hooks.
   - **RoundyUI**: shape/radius hooks (`ImageView`, `CardView`, `MaterialCardView`, `EncoreCard`, `Outline`, `Canvas`, `Path`, `ArtworkView`, `BottomSheetBehavior`), card constructor hooks, and View attach hooks.
   - **AdBlock / Web Player / Network Logger**: each selected patch injects its own `NativeHttpConnection.send` hook; Web Player also guards `MediaSession.setPlaybackToRemote`, injects `SpotifyWebDialog.onNativeLogout()` at the entry of Spotify's central LogoutService method (`Lp/ahj0;->c(Lp/i49;I)V`) so native logout clears the WebView session, and auto-opens the WebView login at startup.
   - **Playback permissions and service**: the shared runtime resource patch ensures `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `FOREGROUND_SERVICE`, and `FOREGROUND_SERVICE_MEDIA_PLAYBACK` are declared in the patched manifest, adds `<service android:name="dhp.tpl.groupstickerfix.spotify.SpotifyPlaybackService" android:exported="false" android:foregroundServiceType="mediaPlayback" />` under `<application>`, and sets `android:largeHeap="true"` and `android:hardwareAccelerated="true"` on `<application>` so background WebView playback and renderer work have the required manifest support.
   - **Screenshot Restriction Bypass**: `Window.setFlags`, `Window.addFlags`, and `SurfaceView.setSecure`.
   - **Anti-Detection**: structural Ravelin/signature/integrity patches plus `Class.forName`, DNS, and preference-clearing wrappers.
3. **Runtime WebView** — When the Web Player patch is selected, the WebView login opens automatically at startup with no runtime settings step. It captures Spotify web cookies/device ID, restores per-origin cookie snapshots before loading (waiting for `CookieManager.setCookie` callbacks with a 4-second timeout and flushing first), and injects the Web Player session/playback hooks without Pine. The hidden WebView is created with the host Activity context (so Android Autofill is associated with the Activity window) and uses a visibility/focus-forcing `ResilientWebView`, `RENDERER_PRIORITY_IMPORTANT`, offscreen pre-rastering, and a 1×1 dialog that switches fullscreen for Spotify/Google login hosts and returns to 1×1 on `open.spotify.com` (hiding with `opacity:0`, never `display:none`, so Chromium does not suspend the media pipeline). The login WebView (and popup child WebViews) enable form/password saving, focusability, and `IMPORTANT_FOR_AUTOFILL_YES` on API 26+; the fullscreen login window clears non-focusable/non-touch-modal/`FLAG_ALT_FOCUSABLE_IM` flags, sets `SOFT_INPUT_ADJUST_RESIZE`, and requests WebView focus so Google Password Manager autofill can appear. Main-frame navigation to `google.com`/`googleusercontent.com`/`gstatic.com`/`recaptcha.net` login pages also switches the dialog to focused fullscreen mode so Google sign-in fields can receive autofill suggestions. Cookie snapshots are saved synchronously via `WebApp.saveCookies` whenever the `sp_dc`-bearing snapshot changes (page start/finish, URL overrides, background, memory pressure, detach/destroy, and every 5th keepalive tick). A 1-second keepalive keeps `WebView.onResume()`/`resumeTimers()` active, re-injects spoof/visibility/media JS every 5 ticks, re-acquires playback locks every 10 ticks, and runs the media watchdog every tick; the foreground `mediaPlayback` service and wake/Wi-Fi locks keep the process and radio alive. On Activity configuration changes or host Activity handoff, the live WebView is detached and re-attached to the next Activity's dialog without destroying or reloading it. Renderer callbacks probe responsiveness before triggering backoff rebuilds that restore saved cookies and resume the last Spotify URL. Spotify logout hits the injected `LogoutService` entry hook and runs `SpotifyWebDialog.onNativeLogout()`, which synchronously removes `web_cookies`/`web_device_id`, destroys the WebView, and clears cookies, WebStorage, and WebView form/auth databases. All JS/media watchdog and recovery behavior (`resilienceJs`, `watchdogJs`, in-page heartbeat, visibility reapply helper, active-playback/progress-based unmute/volume forcing, `play`/`timeupdate`/`volumechange`/`muted` hooks, Web Audio context resume, media stream-error `load()+play()` recovery) is injected on page start/finish and re-asserted on lifecycle/system events. Detached WebViews are preserved across host Activity destruction (including finishing hosts with no next Activity) until a new Activity reattaches them, renderer recovery runs, logout clears the session, or the process is killed.
4. **Constructors & views** — Monet rewrites `ColorDrawable`/`PorterDuffColorFilter` construction pairs to injected subclasses; Monet and RoundyUI inject their own `onAttachedToWindow` hooks; RoundyUI injects card constructor and bottom-sheet layout hooks.

## Finding Spotify Hooks by Symptom

Because the Spotify patches are version-pinned direct bytecode patching, obfuscated smali class names and callsites can change between releases. Use the separate maintainer/AI rediscovery guide, which maps every hook to its symptom, log line, search strings, and decoding workflow:

**[Spotify Hooks and Symptoms (Rediscovery Guide)](docs/SPOTIFY_HOOKS_AND_SYMPTOMS.md)**

It covers:

- Bootstrap (`Application.attachBaseContext`/`onCreate`) and `NativeHttpConnection.send` (AdBlock, Web Playback spoofing, network logger).
- All 58 callsite wrappers for Monet, RoundyUI, and always-on guards, plus constructor pairs, card/artwork/BottomSheet hooks, and `onAttachedToWindow` view hooks.
- Ravelin/integrity structural fingerprints, exact strings, and early-return behavior.
- Runtime bootstrap, activity/system/network/audio/memory lifecycle hooks, volume-key handling, Web Player auto-login, per-origin cookie snapshot persistence/restore (with legacy fallback and callback/timeout ordering), Google password autofill, native LogoutService hook and automatic WebView session clearing, device-ID capture, and playback-resilience (media foreground service, wake/Wi-Fi locks, visibility-proof WebView, JS/media watchdog, configuration-change/host-handoff WebView preservation, renderer probe/recovery, main-frame error recovery).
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
