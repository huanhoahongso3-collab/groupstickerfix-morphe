# Spotify Hooks and Symptoms (Rediscovery Guide)

This document maps every Spotify hook used by the built-in direct patches to the
**observable symptom** that appears when the hook stops matching a new Spotify
version, and shows how to find the replacement smali again.

Target for the current implementation: **Spotify `com.spotify.music` 9.2.14.22**.
The implementation is split into independently selectable **direct Java bytecode
patches** that must stay that way: `Spotify Runtime` (**required, forced selected,
and non-deselectable in Morphe Manager**; shared dependency loaded by every
feature patch), `Spotify Monet Theme`, `Spotify RoundyUI`, `Spotify AdBlock`,
`Spotify Web Player`, `Spotify Network Logger`,
`Spotify Screenshot Restriction Bypass`, and `Spotify Anti-Detection`.

> **Mandatory runtime:** `Spotify Runtime` declares
> `availability { PatchAvailability.REQUIRED }`. Morphe Manager therefore locks
> it on: it is always selected and the user cannot deselect it. All Spotify
> feature patches depend on it, so **Spotify Runtime must remain selected for
> any Spotify mod to work**. When patching with CLI or another tool that does not
> enforce `REQUIRED`, explicitly include `Spotify Runtime` in the selection.

- **Do not add Pine** to Spotify.
- **Do not use `jadx`**. Decode the APK with **`apktool` only** and inspect the
  generated `smali*` trees.
- Do not modify `extensions/extension/` (that module belongs to
  Facebook/Messenger/Instagram/Zalo). Spotify helpers live in `extensions/spotify/`.
- Premium-only upstream hooks stay omitted (`UnlockPremium`, `LogOutPatch`,
  `SanitizeSharingLinks`, `FixThirdPartyLaunchersWidgets`, `PlaybackMonitor`).
  There is no runtime settings UI; selected patches are always active.

Source files referenced throughout:

| Area | File |
| --- | --- |
| Patch pipeline, 58 callsite wrappers, constructor/view/HTTP hooks, LogoutService entry hook (`Lp/ahj0;->c(Lp/i49;I)V`), manifest playback permissions/service/application attributes | `patches/src/main/kotlin/dhp/tpl/groupstickerfix/morphe/SpotifyPatch.kt` |
| Ravelin / signature / integrity structural patches | `patches/src/main/kotlin/dhp/tpl/groupstickerfix/morphe/SpotifyAntiDetectionPatch.kt` |
| Version lock | `patches/src/main/kotlin/dhp/tpl/groupstickerfix/morphe/Constants.kt` (`COMPATIBILITY_SPOTIFY`) |
| Runtime bootstrap, activity/system/network/audio/memory lifecycle, WebView auto-login, volume keys | `extensions/spotify/src/main/java/dhp/tpl/groupstickerfix/spotify/SpotifyRuntime.java` |
| Media foreground service (`mediaPlayback` notification, process keep-alive) | `extensions/spotify/src/main/java/dhp/tpl/groupstickerfix/spotify/SpotifyPlaybackService.java` |
| Monet color hooks | `extensions/spotify/src/main/java/dhp/tpl/groupstickerfix/spotify/SpotifyMonet.java` |
| RoundyUI hooks | `extensions/spotify/src/main/java/dhp/tpl/groupstickerfix/spotify/SpotifyRoundy.java` |
| Guard wrappers | `extensions/spotify/src/main/java/dhp/tpl/groupstickerfix/spotify/SpotifyGuards.java` |
| HTTP AdBlock, Web Playback spoof, logger | `extensions/spotify/src/main/java/dhp/tpl/groupstickerfix/spotify/SpotifyHttp.java` |
| Web Player session storage | `extensions/spotify/src/main/java/dhp/tpl/groupstickerfix/spotify/SpotifyPrefs.java` |
| WebView login / per-origin cookie persistence and restore / autofill / logout cleanup / device capture, playback-resilience JS/watchdog, configuration-change/host-handoff preservation, renderer probe/recovery | `extensions/spotify/src/main/java/dhp/tpl/groupstickerfix/spotify/SpotifyWebDialog.java` |
| Synchronous WebView session persistence/clear bridge called directly by `SpotifyWebDialog` | `extensions/spotify/src/main/java/app/morphe/extension/spotify/misc/fix/WebApp.java` |

---

## 1. First step: decode and confirm the log tag

```bash
apktool d -f -o /tmp/spotify-<version> /path/to/spotify-<version>.apk
```

All runtime diagnostic logs use the logcat tag **`RevancedXposed`**, except the
cookie-persistence bridge `WebApp`, whose logs use **`SpotifyWebDialog`** (for
example `Saved Spotify web cookies`). Quick live filter:

```bash
adb logcat -s RevancedXposed:* SpotifyWebDialog:* AndroidRuntime:E
```

### Log lines that prove each hook is alive

| Log line (tag) | Meaning |
| --- | --- |
| `[THEME_HOOK] Monet ThemeHook initialized successfully` (`RevancedXposed`) | `SpotifyRuntime.init()` ran and `SpotifyMonet.init()` completed. |
| `[THEME_HOOK] getMonetColor(name): ...` | One Monet system color resource was not found; fallback color is in use. |
| `[THEME_HOOK] Replaced color 0x... -> 0x...` | A Monet wrapper actually recolored a value (logged only for the first 30 changes). |
| `SpotifyRuntime: Activity ready: <Activity> (pkg=...)` | Lifecycle callbacks are registered and an Activity resumed. |
| `[W]xph:<class>` | `Class.forName` guard blocked an Xposed/LSPosed/LSPatch class name. |
| `[W]dns_blk:<host>` | DNS guard returned `127.0.0.1` for a blocked telemetry host. |
| `[W]lp_block_rm:<key>` | SharedPreferences `remove()` guard blocked deletion of a Spotify preference key. |
| `AdBlocker: Blocked -> <url>` | HTTP hook matched an ad URL and suppressed the request. |
| `WebPlaybackHook: Spoofed URL ID -> ...` | HTTP hook rewrote a `/devices/...` URL to the captured `hobs_...` ID. |
| `WebPlaybackHook: Spoof active for: <url>` | HTTP hook injected Web Player headers. |
| `WebPlaybackHook: Failed to decode headers` | Header field no longer uses the expected null-delimited `byte[]` format. |
| `SpotifyHttp.processAdBlock/processWebPlayback/processNetworkLogger failed` | A reflection field lookup or request mutation failed; stack trace follows. |
| `MediaSession: Bloccato passaggio a controllo remoto, manteniamo STREAM_MUSIC locale` | MediaSession guard blocked `setPlaybackToRemote()` while Web Playback is enabled. |
| `dhpOS: No saved cookies, loading login...` | WebView helper started without saved cookies (fresh install or after logout cleared the session). |
| `dhpOS: Restored cookies, loading <url>` | WebView helper parsed saved per-origin cookies (or a legacy merged string), restored them through `CookieManager.setCookie` callbacks, flushed, and loaded the target URL. |
| `SpotifyWebDialog: Cookie restore timed out, loading <url>` | One or more `setCookie` callbacks did not return within 4 seconds or the restore generation was invalidated; loading still proceeded after flush to avoid blocking startup. |
| `SpotifyWebDialog: Failed restoring cookie on <origin>: ...` | `CookieManager.setCookie` threw for one saved cookie; remaining cookies still restored. |
| `SpotifyWebDialog: Cookie capture failed: ...` | Reading the cookie snapshot or saving `web_cookies` threw; login may work but persistence is degraded. |
| `SpotifyWebDialog: Saved updated per-origin Spotify web cookies` (`RevancedXposed`) and `Saved Spotify web cookies` (`SpotifyWebDialog`, `WebApp`) | Cookie capture found a changed cookie snapshot with a non-empty `sp_dc` and synchronously persisted the versioned `v2` snapshot under `web_cookies`. |
| `SpotifyWebDialog: Enabled WebView autofill and password saving` | `configureAutofill` ran for a main or popup WebView: form/password saving, focusability, and API 26+ `IMPORTANT_FOR_AUTOFILL_YES`. |
| `SpotifyWebDialog: Password/form saving unavailable: ...` / `Autofill unavailable: ...` | A WebSettings/autofill API threw; login still works but Google Password Manager suggestions may be limited. |
| `SpotifyWebDialog: Native logout detected, clearing WebView session data` | `LogoutService.c(Lp/i49;I)V` entry hook reached `SpotifyWebDialog.onNativeLogout()`. |
| `Cleared saved Spotify web session data` (`SpotifyWebDialog`, `WebApp`) | `WebApp.clearSession` synchronously removed `web_cookies` and `web_device_id` from `spotify_prefs`. |
| `SpotifyWebDialog: WebView session cleared after logout` | Logout cleanup finished: active WebView destroyed, cookies removed/flushed, storage/form/auth data cleared, state reset. |
| `SpotifyWebDialog: Failed clearing WebView cookies/storage/form data: ...` / `Failed clearing web session data` | A logout cleanup API/prefs call threw; inspect the exception detail. |
| `dhpOS: Captured Device ID: hobs_...` | WebView intercepted `/connect-state/v1/devices/hobs_...` and extracted the Web device ID. |
| `dhpOS: Captured Token from Java header` | A Bearer token was present on that request. |
| `SpotifyWebConnect: Successfully saved Web Device ID: ...` | Device ID saved to `spotify_prefs`. |
| `Web Player Ready` | The WebView flow reached its ready post. |
| `AdBlock: Sniping Audio Ad -> <url>` | WebView response interception replaced a web audio ad with the silent MP3. |
| `SpotifyWebDialog: Widevine license rate limited (429 Too Many Requests)` | WebView playback limit diagnostic. |
| `SpotifyWebDialog: Connect command refused (402 COMMAND_FAILED)` | WebView connect/playback command failure diagnostic. |
| `SpotifyWebDialog: Acquired playback wake lock` / `Acquired playback Wi-Fi lock` | Background playback locks are held/reacquired while the hidden WebView is alive (re-acquired every 10 keepalive ticks). |
| `SpotifyWebDialog: Wake lock unavailable` / `Wi-Fi lock unavailable` | Lock permission/service unavailable; check manifest resource patch and logcat exception detail. |
| `SpotifyWebDialog: Foreground playback service unavailable` / `Failed to enter foreground` / `Failed to stop foreground playback service` | `SpotifyPlaybackService` could not start, enter foreground (`mediaPlayback`), or stop; check manifest permissions/service declaration and Android background-start restrictions. |
| `SpotifyWebDialog: Reasserting playback (<reason>)` | Lifecycle/system event re-applied service, locks, `onResume`/`resumeTimers`, focus, spoof/resilience/watchdog JS, and hide CSS. Reason examples: `host resumed`, `screen on`, `screen off`, `user present`, `configuration changed`, `power save mode changed`, `airplane mode changed`, `network available`, `network lost`, `audio output added`, `audio output removed`, `memory pressure (...)`, `renderer responsive`. |
| `SpotifyWebDialog: Preserving WebView across configuration change` | Old Activity is recreating (rotation/theme/etc.); the live WebView is detached from the old dialog and kept alive instead of destroyed/reloaded. |
| `SpotifyWebDialog: Migrating WebView playback to resumed Activity` / `Reattaching preserved WebView (...)` | Host Activity handoff detached the live WebView from the destroyed Activity and re-parented it into a fresh 1×1 dialog for the resumed Activity. |
| `SpotifyWebDialog: WebView detached, waiting for next Activity` / `WebView still detached after transfer timeout, keeping playback alive` | Transfer waiting for a new Activity; if none attaches within 15 seconds, the timeout only reasserts playback while the detached WebView, service, and locks stay alive waiting for a resumed Activity. |
| `SpotifyWebDialog: Creating WebView (...)` / `dhpOS: Resuming WebView URL ...` | A new WebView was built (initial start or renderer recovery); on renderer recovery the last `https://` URL is resumed instead of always reloading the root, and saved cookies are restored before loading either URL. |
| `SpotifyWebDialog: Renderer lost (<reason>), rebuilding WebView` | Android killed/crashed the WebView renderer (`gone`/`crash`) or a bounded probe timed out (`unresponsive`); the dialog is torn down with locks/service preserved and rebuilt after backoff. |
| `SpotifyWebDialog: Renderer unresponsive, probing before recovery` / `Renderer responded (...)` / `Renderer probe timed out, scheduling recovery` | API 29+ unresponsive callback ran a 1.5-second JavaScript probe; a response avoids destroying a transiently busy renderer, a timeout schedules recovery. |
| `SpotifyWebDialog: Recreating WebView after renderer loss` | The scheduled renderer rebuild ran (750 ms initial, capped 4 s backoff for repeated losses within 30 s); cookies/device ID are restored and the last URL is resumed. |
| `SpotifyWebDialog: Main frame load error <code>: <desc>` | Main-frame load failed; `mainFrameFailed` is set and the next network-available callback reloads the page if the main frame had failed. |
| `SpotifyWebDialog: No WebView after grace period, stopping playback` | No WebView attached within 30 seconds after a background-preserving teardown (renderer rebuild/config/host handoff); locks are released and the foreground service stops. |
| `SpotifyWebDialog: Render process client unavailable: ...` | API 29+ renderer responsiveness client could not be installed; WebView still works with crash/`onRenderProcessGone` recovery only. |

If **none** of the expected `RevancedXposed` logs appear at all, suspect the
bootstrap before any feature hook.

---

## 2. Symptom → likely failing hook (fast triage)

| Observable symptom | First place to inspect |
| --- | --- |
| Patched app has no Spotify tweaks at all and no `[THEME_HOOK]` logs | **Bootstrap** (`SpotifyRuntime.init`), section 3; first confirm `Spotify Runtime` is included in the patch selection (Morphe Manager locks it on and prevents deselection). |
| Ads still play or network requests appear in logcat untagged | **HTTP hook** `NativeHttpConnection.send`; if log appears but ad URL is not blocked, update URL rules. |
| Network logger stays empty despite patch selected | HTTP hook not injected or wrong `HttpRequest` field names. |
| Web Player selected but headers or device ID not spoofed | HTTP hook + missing captured `web_device_id` + field/header format changes. |
| Login WebView never opens automatically | MainActivity class check, Web Player patch enable flag injection, lifecycle bootstrap. |
| Web login does not capture device ID / cookies | `sp_dc` cookie domain/name, `/hobs_` URL interception, MainActivity auto-show. |
| Restarting Spotify asks for WebView login again despite saved login | Check `Saved updated per-origin Spotify web cookies` / `dhpOS: Restored cookies, loading ...` logs, `dhpOS: Resuming WebView URL ...` on recovery, and `web_cookies` in `spotify_prefs`. If capture never saves, `sp_dc` is missing from `COOKIE_ORIGINS` (`hasAuthCookie`); if restore times out, inspect `CookieManager.setCookie` callbacks/WebView init; if restored session is still rejected, the saved cookies may have been invalidated server-side. |
| Logout leaves the WebView logged in, or old WebView session returns on next launch | Logout hook target `Lp/ahj0;->c(Lp/i49;I)V` (`injectNativeLogoutHook` fails patch build if missing). Check `Native logout detected, clearing WebView session data` / `Cleared saved Spotify web session data` / `WebView session cleared after logout`. Extension prefs removals are not blocked by the `SharedPreferences.Editor.remove` guard because extension callsites are excluded from rewrites. |
| Google Password Manager/autofill suggestions do not appear in the login form | Check `Enabled WebView autofill and password saving` and any `Autofill unavailable` warning. The main WebView must be constructed with the host Activity context (not the application context) and popup WebViews inherit the Activity-backed WebView context; the fullscreen login window must trigger for Spotify login URLs and Google login hosts (`accounts.spotify.com`, `accounts.scdn.co`, `google.com`, `googleusercontent.com`, `gstatic.com`, `recaptcha.net`), clear `FLAG_NOT_FOCUSABLE`, `FLAG_NOT_TOUCH_MODAL`, and `FLAG_ALT_FOCUSABLE_IM`, set `SOFT_INPUT_ADJUST_RESIZE`, and focus the WebView; API 26+ needs `setImportantForAutofill(IMPORTANT_FOR_AUTOFILL_YES)` on main and popup WebViews. |
| Web Player audio cuts out for seconds after leaving app, opening song picker, switching songs, or during long sessions | WebView background resilience: foreground `mediaPlayback` service, lifecycle/system/network/audio/memory hooks, wake/Wi-Fi locks, 1-second `onResume`/`resumeTimers`/watchdog keepalive, `ResilientWebView`, visibility/blur/freeze/pagehide spoofing, in-page heartbeat, media element tracking/recovery, and `opacity:0` hide CSS. Verify `SpotifyWebDialog` logs for service start, lock acquisition, `Reasserting playback (...)`, transfer, and renderer loss. |
| Web Player audio randomly mutes while UI still shows Pause | Media watchdog (`resilienceJs`/`watchdogJs`) runs every 1 second (plus a 1-second in-page heartbeat) and force-restores `muted=false`/`volume=1` on tracked/queried media elements whenever an element is actively playing (`!paused && !ended`), even if localized play/pause labels or MediaSession state are missing/stale; progress tracking (`currentTime` advancement) and `timeupdate`/`play`/`volumechange` events are also used, and suspended Web Audio contexts are resumed. Stream `error` events trigger a throttled (5 s) `load()` + `play()` retry. |
| Web Player restarts/reloads or drops audio on rotation/config change, when another Activity opens, or when switching away destroys the host Activity | Configuration-change/host-handoff/detached-host-destroy path should detach and preserve the live WebView (`Preserving WebView across configuration change` / `Migrating WebView playback to resumed Activity` / `Keeping WebView playback alive after host Activity destroyed` / `Reattaching preserved WebView`). If no new Activity resumes within 15 s, the timeout only logs and reasserts playback; it never destroys the detached WebView. Unexpected dialog dismissal also preserves the WebView (`Dialog dismissed unexpectedly, preserving WebView playback`). |
| Playback notification never appears or service start spam | Check manifest permissions (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`), `<service ... foregroundServiceType="mediaPlayback" />`, and logs `Foreground playback service unavailable` / `Failed to enter foreground`; allow notifications for Spotify on Android 13+. |
| Renderer supposedly lost on a busy page without a real crash | Probe should log `Renderer unresponsive, probing before recovery` then `Renderer responded (...)` and keep the WebView; only `Renderer probe timed out, scheduling recovery` rebuilds it. |
| Monet selected but colors stay Spotify green / no recolor logs | Wrapper callsites not matching, constructor pairs not rewritten, or attach hook not firing. |
| Some icons/tints stay untinted while backgrounds recolor | `PorterDuffColorFilter` constructor pair, or missing wrapper for an API not in the current 58-entry map (e.g. `Drawable.setTint`). |
| RoundyUI selected but cards/images/sheets stay square | Roundy wrapper callsites, card constructor hook, `EncoreCard` class move, `onAttachedToWindow` hook, `BottomSheetBehavior` signature. |
| Only some cards stay square or some images are square | Runtime heuristics in `SpotifyRoundy.onViewAttached` (resource entry names/class names) are stale, not necessarily smali. |
| Screenshots/screen recordings are black | Screenshot guard wrappers (`Window.setFlags/addFlags`, `SurfaceView.setSecure`) missing or not injected. |
| Spotify detects root, Xposed/LSPosed, emulator, debugger, ADB, developer options, install source, or signature | Ravelin/integrity structural patches (section 7) or `Class.forName` guard. |
| Spotify clears its own preferences unexpectedly | `SharedPreferences.Editor.remove` guard stopped working (or app removed the callsite rewrite). |
| Account/login/playback rejected after repackaging | Signature check / signature telemetry / DeviceProperties patches. |
| Web Playback breaks system remote volume control | Expected when Web Player patch is selected: MediaSession guard blocks `setPlaybackToRemote`; keep local `STREAM_MUSIC`. |
| Patched app crashes immediately at launch | Bad injected register/descriptor/constructor pair; inspect `AndroidRuntime:E` stack trace and re-check bootstrap/hooks against smali. |

---

## 3. Bootstrap hook

### What is injected

`SpotifyPatch.injectSpotifyBootstrap()` injects:

```smali
invoke-static {<context-or-application-register>}, Ldhp/tpl/groupstickerfix/spotify/SpotifyRuntime;->init(Landroid/content/Context;)V
```

immediately after the `invoke-super ...->attachBaseContext(Landroid/content/Context;)V`
call, walking the class hierarchy starting at
`Lcom/spotify/music/SpotifyApplication;`.

Fallback: if no `attachBaseContext(Context)V` is found in the hierarchy, it finds
`onCreate()V` and injects after its `invoke-super ...->onCreate()V` (or at index
0 if no super call), passing the `Application` (`this`) register.

### Current 9.2.14.22 trace

- Manifest application class: `com.spotify.music.SpotifyApplication`
- Descriptor: `Lcom/spotify/music/SpotifyApplication;`
- Hierarchy: `SpotifyApplication -> p.q4i1 -> p.pbr -> android.app.Application`
- Patch lookup constants: `SPOTIFY_APPLICATION_CLASS`, `findMethodInHierarchy`,
  `findAfterSuperCall`, and `parameterRegisters` in `SpotifyPatch.kt`.

### Symptoms when stale

- No `SpotifyRuntime.init` side effects:
  - No `[THEME_HOOK] Monet ThemeHook initialized successfully`.
  - No `SpotifyRuntime: Activity ready: ...`.
  - Monet is disabled at runtime because `SpotifyRuntime.getContext()` is null.
  - Web Player auto-login and volume key handling are not enabled.
- If the bootstrap lookup itself fails, patch compilation/application throws
  `Could not find Spotify Application attachBaseContext(Context) or onCreate()`
  (or the `onCreate` instance-register error) instead of producing a broken patch.

### Rediscover it

```bash
# 1. Find the application class in the manifest (apktool output).
grep -n -A12 '<application' /tmp/spotify-<version>/AndroidManifest.xml

# 2. Find its class definition and follow .super until android/app/Application.
grep -R -n --include='*.smali' '^\.class.*Lcom/spotify/music/SpotifyApplication;' /tmp/spotify-<version>/smali*
grep -n '^\.super' /tmp/spotify-<version>/smali*/com/spotify/music/SpotifyApplication.smali
# Repeat grep '^\.super' on each obfuscated superclass.

# 3. Locate attachBaseContext or onCreate in any class of that chain.
grep -R -n --include='*.smali' -A25 '^\.method.*attachBaseContext(Landroid/content/Context;)V' \
  /tmp/spotify-<version>/smali*
grep -R -n --include='*.smali' -A25 '^\.method.*onCreate()V' \
  /tmp/spotify-<version>/smali*/com/spotify/music/ /tmp/spotify-<version>/smali*/p/ 2>/dev/null
```

Confirm the `invoke-super ...->attachBaseContext(Landroid/content/Context;)V`
or `invoke-super ...->onCreate()V` line and insert immediately **after** it.
Compute the `Context`/`Application` register from the method descriptor and
`.locals`/register count; do not hardcode `p1` if the method has wide parameters
or no locals. If the stable application class changes, update
`SPOTIFY_APPLICATION_CLASS` in `SpotifyPatch.kt`.

---

## 4. HTTP hook: AdBlock, Web Playback spoof, network logger

### What is injected

File: `patches/src/main/kotlin/dhp/tpl/groupstickerfix/morphe/SpotifyPatch.kt`
(`injectNativeHttpHook`) and
`extensions/spotify/src/main/java/dhp/tpl/groupstickerfix/spotify/SpotifyHttp.java`.

Current 9.2.14.22 trace:

- Class: `Lcom/spotify/core/http/NativeHttpConnection;`
- Method: `send(Lcom/spotify/core/http/HttpRequest;Lcom/spotify/core/http/HttpOptions;)V`
- `HttpRequest` fields observed in this target: `url` (`String`), `method`
  (`String`), `headers` (`byte[]`, current null-terminated key/value pairs),
  `body` (`byte[]`), and `sourceIdentifier`. `SpotifyHttp` reads `url`, `method`,
  `headers`, `body` (via reflection, walking superclasses).

Each selected patch injects its own hook at the start of `send` (so selecting a
patch in Morphe is the only on/off control):

```smali
# AdBlock patch only:
invoke-static {<request-reg>, <options-reg>}, Ldhp/tpl/groupstickerfix/spotify/SpotifyHttp;->processAdBlock(Ljava/lang/Object;Ljava/lang/Object;)Z
move-result v0
if-eqz v0, :morphe_http_continue
return-void
:morphe_http_continue

# Web Player / Network Logger patches:
invoke-static {<request-reg>, <options-reg>}, Ldhp/tpl/groupstickerfix/spotify/SpotifyHttp;->processWebPlayback(Ljava/lang/Object;Ljava/lang/Object;)V
invoke-static {<request-reg>, <options-reg>}, Ldhp/tpl/groupstickerfix/spotify/SpotifyHttp;->processNetworkLogger(Ljava/lang/Object;Ljava/lang/Object;)V
```

`processAdBlock` returns `true` only when the request was blocked. Web Playback
spoofing and network logging mutate/log the request and return normally so the
original `send` body still executes.

**Register safety:** the current `send` has `.locals 1`, so `v0` is the safe
scratch local. If a future version has `.locals 0`, either increase `.locals`
by one (preserving all parameter registers) or use a verified spare register;
never clobber `p` registers. Keep the label unique and do not remove the
original body.

### Symptoms and exact checks

| Symptom | Diagnosis / fix |
| --- | --- |
| Ad requests are not blocked and there is no `AdBlocker: Blocked ->` log | Hook not injected: `NativeHttpConnection` class/method/parameter descriptors changed, or `.locals`/register injection invalid. Re-find the class/method and update `injectNativeHttpHook(methodName, returnsBoolean)`. |
| `AdBlocker: Blocked -> <url>` logs appear but ads still play | The ad request is not matching `SpotifyHttp.AD_SUBSTRINGS` / `AD_PREFIXES` (or the ad is served through WebView, handled by `SpotifyWebDialog` lists), or the URL uses a different field. Capture a full URL with the network logger and add a rule. |
| Network logger logs nothing despite patch selected | Hook missing, or `HttpRequest.method`/`headers`/`body` fields renamed; `SpotifyHttp` catches exceptions and logs `SpotifyHttp.processNetworkLogger failed`. |
| `WebPlaybackHook: Spoof active` never appears despite Web Player selected | First confirm `web_device_id` exists in `spotify_prefs` (capture Web Player first). `applyWebPlayback` only runs for URLs containing `spclient.spotify.com`, `spclient.wg.spotify.com`, or `track-playback` and not `/offline/`. |
| `WebPlaybackHook: Failed to decode headers` | `HttpRequest.headers` changed from the null-delimited UTF-8 `key\0value\0` byte layout. Inspect the field in smali and update `decodeHeaders`/`encodeHeaders` in `SpotifyHttp.java`. |
| `WebPlaybackHook: Spoofed URL ID -> ...` absent, but `Spoof active` present | URL no longer has `/devices/<id>` path or the regex `DEVICE_PATH`/endpoint path changed; update `applyWebPlayback`. |
| `SpotifyHttp.processAdBlock/processWebPlayback/processNetworkLogger failed` with `NoSuchFieldException` | `url`, `headers`, `method`, or `body` was renamed or moved in a way reflection cannot see (field lookup walks superclasses only). Inspect `HttpRequest.smali` and update `SpotifyHttp.findField` names or the request class if the hook now receives another type. |

### Rediscover it

```bash
# Locate the connection class and its send method.
find /tmp/spotify-<version>/smali* -name 'NativeHttpConnection.smali'
grep -n -A55 '^\.method public send(Lcom/spotify/core/http/HttpRequest;Lcom/spotify/core/http/HttpOptions;)V' \
  /tmp/spotify-<version>/smali*/com/spotify/core/http/NativeHttpConnection.smali

# Verify fields of HttpRequest (including inherited fields).
find /tmp/spotify-<version>/smali* -path '*spotify/core/http/HttpRequest.smali'
grep -n '^\.field' /tmp/spotify-<version>/smali*/com/spotify/core/http/HttpRequest.smali

# If the method signature changed, find methods that use HttpRequest/HttpOptions.
grep -R -n --include='*.smali' 'Lcom/spotify/core/http/HttpRequest;' /tmp/spotify-<version>/smali* | head -40
```

Also check the `.locals` line and the parameter register numbers in `send`.
If `HttpRequest`/`HttpOptions` moved to different packages, update the lookup
in `injectNativeHttpHook()` and the helper's reflection field names if needed.
The injection helper passes both parameters as `Object`, so parameter class
renames do not change `SpotifyHttp`'s Java descriptor, only the smali method
picker's exact parameter types.

---

## 5. Monet color hooks

### Shared behavior and symptoms

File: `SpotifyMonet.java`; wrapper map entries **1–27** (`MONET_WRAPPERS` in `SpotifyPatch.kt`).
Monet runs whenever the Monet patch is selected; there is no runtime preference gate.
`SpotifyRuntime.init()` initializes:

- `neutral900` ← `system_neutral1_900` (fallback `0xFF000000`)
- `neutral800` ← `system_neutral1_800` (fallback `0xFF121212`)
- `accent200` ← `system_accent1_200` (fallback `0xFF1DB954`)
- `accent400` ← `system_accent1_400` (fallback `0xFF1ABC54`)

`SpotifyMonet.transformColor()` short-circuits only when the palette is not initialized or the
input is `0`. It returns the original for non-green colors (`green <= 100`), uses
`accent200` as the initial result, and applies the upstream vivid-green/neutral
rules; a color equal to its transform is not logged. Therefore:

- `Monet ThemeHook initialized successfully` but no `Replaced color` lines is
  **not proof the hook failed**: colors may already be green/neutral/non-green,
  or the first-30 replacement log cap was reached.
- If only certain controls stay unthemed, look for a framework API used there
  that is not in the 27-entry monet list (for example `Drawable.setTint`,
  `ImageView.setImageTintList`, `CompoundButton.setButtonTintList`, or
  `ColorStateList.valueOf`); add a wrapper + Java helper if coverage is desired.

### Complete Monet wrapper table (entries 1–27)

| # | Original callsite key | Injected helper | Symptom if callsite is missed |
| --- | --- | --- | --- |
| 1 | `Landroid/graphics/drawable/ColorDrawable;->setColor(I)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->colorDrawableSetColor(Landroid/graphics/drawable/ColorDrawable;I)V` | Solid `ColorDrawable` backgrounds keep source color. |
| 2 | `Landroid/graphics/drawable/ColorDrawable;->getColor()I` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->colorDrawableGetColor(Landroid/graphics/drawable/ColorDrawable;)I` | Code reading a solid color back sees untransformed color; downstream UI uses original. |
| 3 | `Landroid/graphics/drawable/ColorDrawable;->draw(Landroid/graphics/Canvas;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->colorDrawableDraw(Landroid/graphics/drawable/ColorDrawable;Landroid/graphics/Canvas;)V` | Solid drawables drawn without recoloring even if constructed before Monet boot. |
| 4 | `Landroid/content/res/ColorStateList;->getColorForState([II)I` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->colorStateListGetColorForState(Landroid/content/res/ColorStateList;[II)I` | Pressed/focused/selected state colors (accent400 alpha 77 / accent200) and other state colors stay unthemed. |
| 5 | `Landroid/graphics/Color;->parseColor(Ljava/lang/String;)I` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->parseColor(Ljava/lang/String;)I` | Hardcoded `Color.parseColor` colors (including Spotify green) stay original. |
| 6 | `Landroid/graphics/Paint;->setColor(I)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->paintSetColor(Landroid/graphics/Paint;I)V` | Custom-drawn text/shapes/backgrounds drawn through `Paint` stay original. |
| 7 | `Landroid/graphics/Paint;->setColor(J)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->paintSetColorLong(Landroid/graphics/Paint;J)V` | Same as #6 for long color overload. |
| 8 | `Landroid/view/View;->setBackgroundColor(I)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->viewSetBackgroundColor(Landroid/view/View;I)V` | View background colors set directly stay original. |
| 9 | `Landroid/view/View;->setBackgroundDrawable(Landroid/graphics/drawable/Drawable;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->viewSetBackgroundDrawable(Landroid/view/View;Landroid/graphics/drawable/Drawable;)V` | `ColorDrawable` backgrounds assigned through this API stay original. |
| 10 | `Landroid/graphics/drawable/GradientDrawable;->setColors([I)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->gradientSetColors(Landroid/graphics/drawable/GradientDrawable;[I)V` | Gradient fills keep original colors. |
| 11 | `Landroid/graphics/drawable/GradientDrawable;->setColor(I)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->gradientSetColor(Landroid/graphics/drawable/GradientDrawable;I)V` | Solid `GradientDrawable` fills stay original. |
| 12 | `Landroid/graphics/drawable/GradientDrawable;->setStroke(II)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->gradientSetStroke(Landroid/graphics/drawable/GradientDrawable;II)V` | Outlined shapes keep original stroke color. |
| 13 | `Landroid/graphics/drawable/GradientDrawable;->draw(Landroid/graphics/Canvas;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->gradientDraw(Landroid/graphics/drawable/GradientDrawable;Landroid/graphics/Canvas;)V` | Gradient/state-list drawables rendered without color transform. |
| 14 | `Landroid/graphics/Canvas;->drawColor(I)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->canvasDrawColor(Landroid/graphics/Canvas;I)V` | Full-canvas fills keep original color. |
| 15 | `Landroid/graphics/Canvas;->drawColor(ILandroid/graphics/PorterDuff$Mode;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->canvasDrawColorMode(Landroid/graphics/Canvas;ILandroid/graphics/PorterDuff$Mode;)V` | Same as #14 with PorterDuff mode. |
| 16 | `Landroid/graphics/Canvas;->drawColor(J)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->canvasDrawColorLong(Landroid/graphics/Canvas;J)V` | Same as #14 for long color overload. |
| 17 | `Landroid/graphics/Canvas;->drawColor(JLandroid/graphics/BlendMode;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->canvasDrawColorLongMode(Landroid/graphics/Canvas;JLandroid/graphics/BlendMode;)V` | Same as #14 with BlendMode. |
| 18 | `Landroid/graphics/Canvas;->drawRGB(III)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->canvasDrawRGB(Landroid/graphics/Canvas;III)V` | Raw RGB canvas fills stay original. |
| 19 | `Landroid/graphics/Canvas;->drawARGB(IIII)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->canvasDrawARGB(Landroid/graphics/Canvas;IIII)V` | Raw ARGB canvas fills stay original. |
| 20 | `Landroid/view/Window;->setBackgroundDrawable(Landroid/graphics/drawable/Drawable;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->windowSetBackgroundDrawable(Landroid/view/Window;Landroid/graphics/drawable/Drawable;)V` | Window backgrounds stay original. |
| 21 | `Landroid/view/Window;->setStatusBarColor(I)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->windowSetStatusBarColor(Landroid/view/Window;I)V` | Status bar keeps original color. |
| 22 | `Landroid/view/Window;->setNavigationBarColor(I)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->windowSetNavigationBarColor(Landroid/view/Window;I)V` | Navigation bar keeps original color. |
| 23 | `Landroid/widget/TextView;->setTextColor(I)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->textViewSetTextColor(Landroid/widget/TextView;I)V` | Text colors set through this overload stay original. |
| 24 | `Landroid/widget/TextView;->setHighlightColor(I)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->textViewSetHighlightColor(Landroid/widget/TextView;I)V` | Text selection highlight stays original. |
| 25 | `Landroid/content/res/Resources;->getColor(I)I` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->resourcesGetColor(Landroid/content/res/Resources;I)I` | Colors loaded from resources keep original values. |
| 26 | `Landroid/content/res/Resources;->getColor(ILandroid/content/res/Resources$Theme;)I` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->resourcesGetColorTheme(Landroid/content/res/Resources;ILandroid/content/res/Resources$Theme;)I` | Same as #25 with theme overload. |
| 27 | `Landroid/content/res/TypedArray;->getColor(II)I` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->typedArrayGetColor(Landroid/content/res/TypedArray;II)I` | Theme/styled attributes (TypedArray colors) stay original. |

### Additional Monet hooks (not in the 58 wrapper list)

| Hook | Location | Symptom if missing |
| --- | --- | --- |
| `ColorDrawable.<init>()V` / `(I)V` → `SpotifyColorDrawable` | `CONSTRUCTOR_SUBCLASSES` / `rewriteConstructors` | Solid drawables constructed by app code bypass Monet even if `setColor` wrapper exists (constructor color enters object before wrapper). |
| `PorterDuffColorFilter.<init>(ILandroid/graphics/PorterDuff$Mode;)V` → `SpotifyPorterDuffColorFilter` | same | Icon/vector tint filters constructed with Spotify green stay original; many icons remain untinted. |
| `SpotifyMonet.onViewAttached(View)` injected at entry of `onAttachedToWindow()V` in app View subclasses | `injectViewAttachHook` | `ColorDrawable` backgrounds attached earlier are not recolored; plain views with resource entry names containing `shadow`/`fade`/`gradient` are not hidden; RecyclerView fading edges stay enabled. |

#### Constructor-pair rediscovery

```bash
# Find all ColorDrawable / PorterDuffColorFilter constructions and constructor calls.
grep -R -n --include='*.smali' -B3 -A3 'invoke-direct.*ColorDrawable;-><init>' /tmp/spotify-<version>/smali*
grep -R -n --include='*.smali' -B3 -A3 'invoke-direct.*PorterDuffColorFilter;-><init>' /tmp/spotify-<version>/smali*
```

Rules implemented in `rewriteConstructors()`:

1. Only `invoke-direct`/`invoke-direct/range` calls with name `<init>` are
   candidates.
2. Only supported descriptors are rewritten: `ColorDrawable` `()V` and `(I)V`;
   `PorterDuffColorFilter` `(I, Landroid/graphics/PorterDuff$Mode;)V`.
3. Walk backwards to the nearest `new-instance` using the **same receiver
   register**; its type **must equal** the constructor defining class. If not
   (the current known Lottie mismatch: `new-instance v1, Lp/yuf1` near a
   `PorterDuffColorFilter.<init>` call), the callsite is deliberately skipped.
   Do not blindly rewrite mismatched pairs or you corrupt unrelated objects.
4. If Spotify adds a new constructor overload, add the matching Java
   constructor to `SpotifyColorDrawable`/`SpotifyPorterDuffColorFilter` and add
   the descriptor to `SUPPORTED_CONSTRUCTOR_DESCRIPTORS`.

#### Attach-hook rediscovery

```bash
# Find all app classes overriding onAttachedToWindow()V.
grep -R -n --include='*.smali' -A12 '^\.method public onAttachedToWindow()V' /tmp/spotify-<version>/smali*
```

`injectViewAttachHook` only injects into classes that pass `isViewClass()`
(walks `.super` to `Landroid/view/View;`, excluding Dialog/Activity/Service/Context)
and that have an actual `onAttachedToWindow()V` with implementation. It prepends:

```smali
invoke-static {<this-reg>}, Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;->onViewAttached(Landroid/view/View;)V
invoke-static {<this-reg>}, Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->onViewAttached(Landroid/view/View;)V
```

If an app class extends a View class but its superclass chain is missing from
the decoded dex or `isViewClass` returns false, those hooks are skipped.

### General wrapper rediscovery

```bash
# Find app callsites of any framework methods (search all smali* trees).
grep -R -n --include='*.smali' -E 'invoke-(virtual|interface|static|direct)(/range)? .*Landroid/graphics/|Landroid/view/|Landroid/widget/|Landroid/content/res/|java/lang/Class;|java/net/InetAddress;' \
  /tmp/spotify-<version>/smali* > /tmp/spotify-callsites.txt

# Example: locate all ColorDrawable.setColor callsites.
grep -n 'ColorDrawable;->setColor(I)V' /tmp/spotify-callsites.txt
```

For a new or changed key, add to the matching feature wrapper map
(`MONET_WRAPPERS`, `ROUNDY_WRAPPERS`, `ANTI_DETECTION_WRAPPERS`,
`SCREENSHOT_WRAPPERS`, or `WEB_PLAYER_WRAPPERS`):

- Key: exact `Ldefining/Class;->name(descriptor)return` string as it appears in
  the target smali. Framework static methods have no receiver parameter in the
  helper; virtual/interface methods get the receiver prepended to the helper
  descriptor.
- Value: `static helper reference` and `allowDirect = true` only when a direct
  invoke of an app method must be wrapped (currently only consumer
  `ArtworkView.getContentRadius`). Super calls are never rewritten.
- Verify the helper's Java method descriptor with `javap -s`; a mismatch fails
  only on device at runtime.
- The injector rewrites callsites to `invoke-static` or `invoke-static/range`,
  preserves the original register list, skips extension package callsites to
  prevent recursion, and raises
  `Non-contiguous registers for static invoke` if a new callsite cannot be
  expressed as a range and has non-contiguous registers or more than five
  registers.

---

## 6. RoundyUI hooks

### Shared behavior and symptoms

File: `SpotifyRoundy.java`; wrapper map entries **28–49**. Helpers run
unconditionally whenever the RoundyUI patch is selected.

Important: RoundyUI is a **heuristic runtime hook**, not a guarantee that every
surface is rounded. `SpotifyRoundy.onViewAttached` intentionally:

- Skips any view tagged `revanced_settings` (legacy tag retained for safety).
- Skips views whose class/entry name contains `faceview`, `profile`, `face`,
  `avatar`, or similar.
- Handles now-playing/mini-player text vs bar differently, disabling clipping
  on text-like views.
- Skips small rows/items/settings and many non-card surfaces.
- Skips drawable radius remap when the drawable is switch-like (checks stack
  for `switch`/`toggle`/`compoundbutton`/`checkbox`/`radiobutton`) or too large
  (bounds/intrinsic > 80dp × 55dp unless a switch-like callback is found).
- Uses resource entry names and class names (`card`, `tile`, `artwork`, `sheet`,
  `search`, `seek`, etc.) to decide rounding. If Spotify renames IDs/classes so
  these clues disappear, fix the heuristics in `SpotifyRoundy.java`, not the
  smali wrappers.

### Complete RoundyUI wrapper table (entries 28–49)

| # | Original callsite key | Injected helper | Symptom if callsite is missed |
| --- | --- | --- | --- |
| 28 | `Landroid/graphics/drawable/GradientDrawable;->setCornerRadius(F)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->gradientSetCornerRadius(Landroid/graphics/drawable/GradientDrawable;F)V` | Small-radius drawable shapes (chips/fields/buttons) stay less rounded; eligible radius `1..10dp` should become `24dp`. |
| 29 | `Landroid/graphics/drawable/GradientDrawable;->setCornerRadii([F)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->gradientSetCornerRadii(Landroid/graphics/drawable/GradientDrawable;[F)V` | Per-corner radii keep original values instead of eligible values becoming `24dp`. |
| 30 | `Landroid/widget/ImageView;->setImageDrawable(Landroid/graphics/drawable/Drawable;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->imageViewSetImageDrawable(Landroid/widget/ImageView;Landroid/graphics/drawable/Drawable;)V` | Images/artwork loaded via ImageView are not re-evaluated for clipping/outline after drawable set. |
| 31 | `Landroidx/appcompat/widget/AppCompatImageView;->setImageDrawable(Landroid/graphics/drawable/Drawable;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->imageViewSetImageDrawable(Landroid/widget/ImageView;Landroid/graphics/drawable/Drawable;)V` | Same as #30 for AppCompatImageView callsites. |
| 32 | `Lcom/spotify/encoreconsumermobile/elements/artwork/ArtworkView;->setImageDrawable(Landroid/graphics/drawable/Drawable;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->imageViewSetImageDrawable(Landroid/widget/ImageView;Landroid/graphics/drawable/Drawable;)V` | Consumer artwork tiles are not re-rounded after image load. |
| 33 | `Lcom/spotify/creativeworkplatform/encore/elements/ArtworkView;->setImageDrawable(Landroid/graphics/drawable/Drawable;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->imageViewSetImageDrawable(Landroid/widget/ImageView;Landroid/graphics/drawable/Drawable;)V` | Creative/platform artwork tiles are not re-rounded after image load. |
| 34 | `Landroidx/cardview/widget/CardView;->setRadius(F)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->cardSetRadius(Ljava/lang/Object;F)V` | CardView radii stay original instead of `24dp` when RoundyUI is enabled. |
| 35 | `Lcom/google/android/material/card/MaterialCardView;->setRadius(F)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->cardSetRadius(Ljava/lang/Object;F)V` | Material card radii stay original. |
| 36 | `Lcom/spotify/encoreconsumermobile/elements/artwork/ArtworkView;->getRadius()F` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->artworkGetRadius(Ljava/lang/Object;)F` | Artwork radius queries return original radius; rounded artwork sizing wrong. |
| 37 | `Lcom/spotify/creativeworkplatform/encore/elements/ArtworkView;->getRadius()F` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->artworkGetRadius(Ljava/lang/Object;)F` | Same as #36 for creative artwork. |
| 38 | `Lcom/spotify/encoreconsumermobile/elements/artwork/ArtworkView;->getContentRadius()F` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->artworkGetContentRadius(Ljava/lang/Object;)F` | Consumer artwork content radius stays original; `allowDirect=true` allows private/direct callsites. |
| 39 | `Landroid/graphics/Outline;->setRoundRect(IIIIF)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->outlineSetRoundRect(Landroid/graphics/Outline;IIIIF)V` | Outline clipping corners stay too small; cards/clipped views may look square even with clipToOutline. |
| 40 | `Landroid/graphics/Outline;->setRoundRect(Landroid/graphics/Rect;F)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->outlineSetRoundRectRect(Landroid/graphics/Outline;Landroid/graphics/Rect;F)V` | Same as #39 for Rect overload. |
| 41 | `Landroid/graphics/Outline;->setRect(IIII)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->outlineSetRect(Landroid/graphics/Outline;IIII)V` | Rectangular outlines of card-sized views remain sharp instead of becoming rounded. |
| 42 | `Landroid/graphics/Outline;->setRect(Landroid/graphics/Rect;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->outlineSetRectRect(Landroid/graphics/Outline;Landroid/graphics/Rect;)V` | Same as #41 for Rect overload. |
| 43 | `Landroid/graphics/Canvas;->drawRect(FFFFLandroid/graphics/Paint;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->canvasDrawRect(Landroid/graphics/Canvas;FFFFLandroid/graphics/Paint;)V` | Custom-drawn card-sized rectangles keep square corners. |
| 44 | `Landroid/graphics/Canvas;->drawRect(Landroid/graphics/RectF;Landroid/graphics/Paint;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->canvasDrawRect(Landroid/graphics/Canvas;Landroid/graphics/RectF;Landroid/graphics/Paint;)V` | Same as #43 for RectF overload. |
| 45 | `Landroid/graphics/Canvas;->drawRoundRect(FFFFFFLandroid/graphics/Paint;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->canvasDrawRoundRect(Landroid/graphics/Canvas;FFFFFFLandroid/graphics/Paint;)V` | Existing rounded rectangles keep small radius instead of 16/24dp remap. |
| 46 | `Landroid/graphics/Canvas;->drawRoundRect(Landroid/graphics/RectF;FFLandroid/graphics/Paint;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->canvasDrawRoundRect(Landroid/graphics/Canvas;Landroid/graphics/RectF;FFLandroid/graphics/Paint;)V` | Same as #45 for RectF overload. |
| 47 | `Landroid/graphics/Path;->addRoundRect(FFFFFFLandroid/graphics/Path$Direction;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->pathAddRoundRect(Landroid/graphics/Path;FFFFFFLandroid/graphics/Path$Direction;)V` | Custom Path clip/background shapes keep small corner radii. |
| 48 | `Landroid/graphics/Path;->addRoundRect(Landroid/graphics/RectF;[FLandroid/graphics/Path$Direction;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->pathAddRoundRect(Landroid/graphics/Path;Landroid/graphics/RectF;[FLandroid/graphics/Path$Direction;)V` | Same as #47 for per-corner radii array overload. |
| 49 | `Landroid/graphics/Path;->addRoundRect(Landroid/graphics/RectF;FFLandroid/graphics/Path$Direction;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->pathAddRoundRect(Landroid/graphics/Path;Landroid/graphics/RectF;FFLandroid/graphics/Path$Direction;)V` | Same as #47 for fixed rx/ry overload. |

### Additional RoundyUI hooks (not in the 58 wrapper list)

| Hook | Location | Symptom if missing |
| --- | --- | --- |
| `MaterialCardView` constructor callsites → `SpotifyRoundy.afterMaterialCardInit(View)` | `CARD_CONSTRUCTOR_HOOKS` + `injectCardConstructorHooks` | New Material cards start with default radius/clipping; `setRadius` calls may still correct radius when explicitly invoked, but cards are not clipped to outline on creation. |
| `EncoreCard` constructor callsites → `SpotifyRoundy.afterEncoreCardInit(View)` | same; constant `ENCORE_CARD_CLASS = L.../EncoreCard;` | Spotify's own Encore cards appear square / unclipped; if class moved, update the constant or no callsites match. |
| Every app `onAttachedToWindow()V` override → `SpotifyRoundy.onViewAttached(View)` | `injectViewAttachHook` | Container/card/artwork/view-group heuristics never run on attach; many non-card outlines/rounding disappear. |
| `BottomSheetBehavior.h(CoordinatorLayout, View, I)Z` entry → `SpotifyRoundy.afterBottomSheetChild(Object,Object,View)` | `injectBottomSheetHook` | Bottom sheets keep square top corners and wrong outline clipping. |

Notes on the helper behavior:

- **Card radius** reflection calls public `setRadius(float)`; if Spotify/Material
  changes the method name/signature or hidden class, `cardSetRadius` catches and
  ignores the error. `afterCardInit` clips to outline and sets radius `24dp`.
- **Artwork radius**: current code remaps **any artwork radius `1..12dp` to
  `24dp`** for both `getRadius()` and `getContentRadius()` (see
  `adjustArtworkRadius`). Older notes about upstream `6 -> dp16`, `7 -> dp24`
  are **not** what this implementation does; update the constants/logic here if
  upstream behavior changes. `artworkGetContentRadius` uses
  `getDeclaredMethod` with `setAccessible(true)` specifically because it may be
  private; keep `allowDirect=true` for that key while direct callsites exist.
- **ImageView wrapper type safety**: wrappers #30–#33 pass the receiver to a
  helper whose Java parameter is `android.widget.ImageView`. If a future
  `AppCompatImageView`/`ArtworkView` no longer extends `ImageView`, static
  verification fails; change the helper parameter accordingly.
- **GradientDrawable corner remap**: only `1dp <= radius <= 10dp` (not 12dp) in
  `gradientSetCornerRadius`/`gradientSetCornerRadii`; eligible values become
  `24dp`, subject to `skipDrawable`.
- **Outline/Canvas/Path remaps** apply to large shapes and skip switch-like
  views/stack traces; thresholds are in dp in `SpotifyRoundy.java`.
- **BottomSheetBehavior lookup**: the current patch expects material class
  `Lcom/google/android/material/bottomsheet/BottomSheetBehavior;`, method name
  `h`, returns `Z`, params `(Landroidx/coordinatorlayout/widget/CoordinatorLayout;Landroid/view/View;I)`.
  It computes parameter registers and calls the 3-arg overload with
  `(behavior, parent, child)`. If the method is missing it silently returns (no
  patch error), so a future Material upgrade can drop the hook silently.

### Rediscover it

```bash
# Find app classes named ArtworkView and EncoreCard.
find /tmp/spotify-<version>/smali* \( -name 'ArtworkView.smali' -o -name 'EncoreCard.smali' \)
grep -R -n --include='*.smali' '^\.class.*ArtworkView;' /tmp/spotify-<version>/smali*
grep -R -n --include='*.smali' '^\.class.*EncoreCard;' /tmp/spotify-<version>/smali*

# Find BottomSheetBehavior layout-child method by signature (not just line numbers).
grep -R -n -A8 '^\.method.* h(Landroidx/coordinatorlayout/widget/CoordinatorLayout;Landroid/view/View;I)Z' \
  /tmp/spotify-<version>/smali*/com/google/android/material/bottomsheet/BottomSheetBehavior.smali

# Find every app card constructor callsite.
grep -R -n --include='*.smali' -B2 -A4 'invoke-direct.*MaterialCardView;-><init>' /tmp/spotify-<version>/smali*
grep -R -n --include='*.smali' -B2 -A4 'invoke-direct.*EncoreCard;-><init>' /tmp/spotify-<version>/smali*

# Check ArtworkView inheritance (must still be assignable to ImageView for #32/#33).
grep -n '^\.super' /tmp/spotify-<version>/smali*/com/spotify/encoreconsumermobile/elements/artwork/ArtworkView.smali
grep -n '^\.super' /tmp/spotify-<version>/smali*/com/spotify/creativeworkplatform/encore/elements/ArtworkView.smali
```

If a card/artwork class moved or was renamed, update
`ARTWORK_VIEW_CONSUMER_CLASS`, `ARTWORK_VIEW_CREATIVE_CLASS`,
`MATERIAL_CARD_VIEW_CLASS`, or `ENCORE_CARD_CLASS` in `SpotifyPatch.kt`, then
update the corresponding wrapper keys in `ROUNDY_WRAPPERS`. Also check the
`.locals`/register injection in the card constructor hook:

```smali
invoke-static {<card-instance-reg>}, Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;->afterMaterialCardInit(Landroid/view/View;)V
```

The receiver register must be live immediately after the `<init>` invoke and
before any instruction overwrites/reuses it. Store card instances are passed as
`View` because both `MaterialCardView` and `EncoreCard` extend `View`; if a
future card is not a `View`, change the hook parameter and helper descriptor.

---

## 7. Always-on guards, screenshots, playback, and Ravelin bypasses

### 7.1 Guard callsite wrappers (entries 50–58)

File: `SpotifyGuards.java`; wrapper map entries **50–58**.

| # | Original callsite key | Injected helper | Symptom if callsite is missed / callsite-rewrite notes |
| --- | --- | --- | --- |
| 50 | `Ljava/lang/Class;->forName(Ljava/lang/String;)Ljava/lang/Class;` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyGuards;->forName(Ljava/lang/String;)Ljava/lang/Class;` | Spotify may detect Xposed/LSPosed/LSPatch by resolving class names; check for `[W]xph:` logs. |
| 51 | `Ljava/lang/Class;->forName(Ljava/lang/String;ZLjava/lang/ClassLoader;)Ljava/lang/Class;` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyGuards;->forName(Ljava/lang/String;ZLjava/lang/ClassLoader;)Ljava/lang/Class;` | Same as #50 for 3-arg overload. |
| 52 | `Ljava/net/InetAddress;->getAllByName(Ljava/lang/String;)[Ljava/net/InetAddress;` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyGuards;->getAllByName(Ljava/lang/String;)[Ljava/net/InetAddress;` | Telemetry/analytics DNS hosts resolve normally; check `[W]dns_blk:` logs. |
| 53 | `Ljava/net/InetAddress;->getByName(Ljava/lang/String;)Ljava/net/InetAddress;` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyGuards;->getByName(Ljava/lang/String;)Ljava/net/InetAddress;` | Same as #52. |
| 54 | `Landroid/content/SharedPreferences$Editor;->remove(Ljava/lang/String;)Landroid/content/SharedPreferences$Editor;` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyGuards;->remove(Landroid/content/SharedPreferences$Editor;Ljava/lang/String;)Landroid/content/SharedPreferences$Editor;` | Spotify's app-side preference clearing stops being blocked (log `[W]lp_block_rm:<key>` disappears). Note the guard is called only for app callsites; extension/helper prefs calls are not rewritten. |
| 55 | `Landroid/view/Window;->setFlags(II)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyGuards;->setFlags(Landroid/view/Window;II)V` | `FLAG_SECURE` bit `0x2000` is no longer stripped from passed flags; screenshots can be black. |
| 56 | `Landroid/view/Window;->addFlags(I)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyGuards;->addFlags(Landroid/view/Window;I)V` | Same as #55 for additive flag calls. |
| 57 | `Landroid/view/SurfaceView;->setSecure(Z)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyGuards;->setSecure(Landroid/view/SurfaceView;Z)V` | Secure video/DRM surface stays secure; screenshots/screen recordings show black surface. |
| 58 | `Landroid/media/session/MediaSession;->setPlaybackToRemote(Landroid/media/VolumeProvider;)V` | `Ldhp/tpl/groupstickerfix/spotify/SpotifyGuards;->setPlaybackToRemote(Landroid/media/session/MediaSession;Landroid/media/VolumeProvider;)V` | Spotify can hand volume to a remote provider and break local Web Playback volume/controls; log `MediaSession: Bloccato...` disappears. |

Guard behavior details:

- `forName` blocks names containing (case-sensitive) `xposed`, `lsposed`, or
  `lspatch`, throws `ClassNotFoundException`, and logs `[W]xph:<name>`.
  If Spotify changes case/obfuscation or uses another classloader path, update
  `isBlockedClassName`.
- DNS guard matches host substrings:
  `log.spotify.com`, `ads.spotify.com`, `audio2.spotify.com`,
  `analytics.spotify.com`, `events.spotify.com`, `crashlytics.com`,
  `branch.io`, `app-measurement.com`, `scorecardresearch.com`,
  `firebaseremoteconfig.googleapis.com`. Blocked hosts log
  `[W]dns_blk:<host>` and resolve to `127.0.0.1`. If ads/telemetry still reach
  a new host, add it to `isBlockedDnsHost` (this only covers Java
  `InetAddress` callsites).
- `SharedPreferences.Editor.remove` reflection looks for `this$0` on the
  editor implementation, then `mFile` on inner prefs implementation, and blocks
  removal when the file path contains `com.spotify.music`. This depends on
  Android framework implementation field names; if a future OS/framework or
  Spotify uses a different prefs implementation, reflection fails silently
  (no `lp_block_rm` log). Rediscover/redo this guard in Java; there is no
  Spotify smali signature beyond the `Editor.remove` callsite itself.
- Screenshot guard expects `FLAG_SECURE = 0x2000` (8192). When the Screenshot
  patch is selected, it strips the bit in `setFlags`/`addFlags` and calls
  `SurfaceView.setSecure(false)`.
- MediaSession guard is injected only by the Web Player patch and always blocks
  `setPlaybackToRemote`, keeping `STREAM_MUSIC` local.

### 7.2 Ravelin / integrity structural patches

File: `patches/src/main/kotlin/dhp/tpl/groupstickerfix/morphe/SpotifyAntiDetectionPatch.kt`.
These deliberately avoid hardcoded obfuscated class names where possible and
use **stable strings or structure**. They are applied at patch time, not runtime.

| Patch function | Stable fingerprint(s) | What it forces | Symptoms if stale / rediscovery |
| --- | --- | --- | --- |
| `patchDeviceProperties()` | Direct class `Lcom/ravelin/core/model/DeviceProperties;`, else class containing all strings `DeviceProperties(isEmulator=`, `isHookedUp=`, `isCodeIntegrityBreached=`. Primary constructor preferred if it has `Lcom/ravelin/core/model/BiometricProperties;`; otherwise fallback constructor priority with `Boolean` + `String`. | Inserts at constructor entry: every `Boolean` param becomes `Boolean.FALSE` except `isSupportedOsVersion` (the `Boolean` immediately after the install-source `String`) becomes `TRUE`; the first `String` before `BiometricProperties` becomes `"Google Play Store"`. Leaves objects/numerics/markers untouched. | Emulator/hook/root/integrity flags leak to Ravelin if matching fails; if class/constructor missing the patch **throws** `Could not find Ravelin DeviceProperties primary constructor` or `Could not find class containing: DeviceProperties(...)`. Re-find by string search. |
| `patchRootDetector()` | Class containing both `ROOT management application detected` and `magisk`. Prefers non-`<init>` `(Z)Z`, else any non-`<init>` boolean method. | Prepends `const/4 v0, 0x0; return v0` to the chosen check. | Root/Magisk check returns true if class strings changed/method shape changed; patch **throws** if class or method missing. |
| `patchInstallSourceAndCodeIntegrity()` | Class containing `com.sec.android.app.samsungapps` and having `(Landroid/app/Application;)Z`. | `(Application)Z` forced `true`; `(Application)String` forced `"com.android.vending"`. | Side-loaded / Samsung install source reported and code integrity flagged; patch **throws** if class or either method is missing. |
| `patchIntegrityFeatureFlags()` | Class(es) containing `employee_validation_enabled`, `time_tracking_enabled`, and `validation_enabled`. | All no-arg boolean getters (excluding `<init>`, `equals`, `hashCode`, `toString`) forced `false`; constructor boolean parameters (for constructors with ≤8 params, all `Z`/object, at least one `Z`) zeroed. | Employee/time/validation flags activated; patch **throws** `Could not find Spotify integrity feature flag methods` if no matching class/getter. Be careful: any no-arg `Z` getter on a matched class is forced false. |
| `patchRootCheckerNative()` | Exact class `Lcom/ravelin/core/util/security/RootCheckerNative;`; prefers boolean `(Object[])Z`, else any boolean method. | Forced `false` via early return. | Native root check leaks if class renamed/moved; currently **optional/silent skip** if class or boolean method absent. Update path or structural search if Ravelin repackages it. |
| `patchAppSignatureChecks()` | Structural: first class with a `(Landroid/content/Context;)Z` method that reads `getPackageName` **and** calls `hasSigningCertificate` or contains a pinned colon-separated hex digest matching `^([0-9A-Fa-f]{2}:){15,}[0-9A-Fa-f]{2}$`. | Forced `true` via early return. | Repackaged app signature mismatch if check changed; **optional/silent skip** if not found. Re-scan decoded smali for `hasSigningCertificate` and colon-digest strings. If Spotify changes digest format (e.g. no colons / base64), update `COLON_HEX_DIGEST`. |
| `patchAppSignatureTelemetry()` | Class containing `Failed to get the application signatures`, with an `invoke()Ljava/lang/Object;` method (Kotlin lambda) and a `B` byte field used by that `invoke`. | Prepends branch: if byte field is non-zero, return `""` (empty signature list); if zero, fall through to original branch (preserves other lambda behavior). | Backend receives repackaged signing certificates; **optional/silent skip** if string/lambda/byte-field shape changes. Do not blanket-return `""` for the zero branch with other lambda behavior unless verified. |

#### Structural rediscovery commands

```bash
# DeviceProperties and its constructor.
grep -R -n --include='*.smali' -F 'DeviceProperties(isEmulator=' /tmp/spotify-<version>/smali*
grep -R -n --include='*.smali' -F 'isHookedUp=' /tmp/spotify-<version>/smali*
find /tmp/spotify-<version>/smali* -path '*ravelin*DeviceProperties.smali'

# Root detector strings.
grep -R -n --include='*.smali' -F 'ROOT management application detected' /tmp/spotify-<version>/smali*
grep -R -n --include='*.smali' -F 'magisk' /tmp/spotify-<version>/smali*

# Install-source / integrity strings and methods.
grep -R -n --include='*.smali' -F 'com.sec.android.app.samsungapps' /tmp/spotify-<version>/smali*
grep -R -n --include='*.smali' -E 'employee_validation_enabled|time_tracking_enabled|validation_enabled' /tmp/spotify-<version>/smali*

# RootCheckerNative class.
find /tmp/spotify-<version>/smali* -path '*ravelin*RootCheckerNative.smali'

# Signature checks and pinned digests.
grep -R -n --include='*.smali' -F 'hasSigningCertificate' /tmp/spotify-<version>/smali*
grep -R -n --include='*.smali' -E '([0-9A-Fa-f]{2}:){15,}[0-9A-Fa-f]{2}' /tmp/spotify-<version>/smali*
grep -R -n --include='*.smali' -F 'getPackageName' /tmp/spotify-<version>/smali* | head -80

# Signature telemetry lambda.
grep -R -n --include='*.smali' -F 'Failed to get the application signatures' /tmp/spotify-<version>/smali*
```

For a class found by a string, inspect its constructor/field/method signatures
with `grep -n '^\.method\|^\.field' file.smali` and verify which constructor
the patch should target. Remember: `DeviceProperties`, root detector, install
source, and integrity flags **fail the patch loudly** if missing; the native
root checker, app signature check, and signature telemetry are **best-effort
and skip silently**.

---

## 8. Runtime lifecycle, WebView auto-login flow

These hooks do not have a single obfuscated smali method to rewrite (the
WebView code is injected into the extension), but they fail when the app's
activity/URL names change.

`SpotifyRuntime.java` has no settings UI, no profile long-press handlers, and
no feature preference gates. Each selected Morphe patch injects its own hooks
and is always active at runtime.

### 8.1 Lifecycle and Window.Callback proxy

File: `SpotifyRuntime.java`.

- `SpotifyRuntime.init()` registers `Application.ActivityLifecycleCallbacks` on
  the Application (only if `context instanceof Application`, or
  `getApplicationContext()` resolves to one), initializes Monet palette colors,
  and registers one-time system hooks via `registerSystemHooks(context)`.
- System hooks registered once per process:
  - Broadcast receiver for `ACTION_SCREEN_ON`, `ACTION_SCREEN_OFF`,
    `ACTION_USER_PRESENT`, `ACTION_CONFIGURATION_CHANGED`,
    `ACTION_POWER_SAVE_MODE_CHANGED`, and `ACTION_AIRPLANE_MODE_CHANGED`
    (uses `Context.RECEIVER_NOT_EXPORTED` on API 33+) calling
    `SpotifyWebDialog.onSystemStateChanged(reason)`.
  - Default network callback (`onAvailable`/`onLost`) calling
    `SpotifyWebDialog.onNetworkStateChanged(true/false)`.
  - `AudioDeviceCallback` (`onAudioDevicesAdded`/`Removed`) calling
    `onSystemStateChanged("audio output added/removed")`.
  - `ComponentCallbacks2` (`onConfigurationChanged`, `onLowMemory`,
    `onTrimMemory`) calling `onSystemStateChanged("configuration changed")`
    and `SpotifyWebDialog.onMemoryPressure(...)`; memory pressure flushes
    cookies, reasserts playback for low/complete signals, and otherwise only
    evaluates the media watchdog.
  - Missing permission/API failures are caught and logged as
    `SpotifyRuntime: System broadcast receiver unavailable`,
    `Network callback unavailable`, `Audio device callback unavailable`, or
    `Component callbacks unavailable`, so one OEM restriction does not disable
    the rest of the runtime.
- The Web Player patch injects `SpotifyRuntime.enableWebPlayer()` into the
  Application bootstrap. This flag enables the WebView auto-launch, playback
  hooks, and the volume-key `Window.Callback` proxy; it is compile-time
  selected, not a user preference.
- On `onActivityCreated/Started/Resumed`, when Web Player is enabled, it installs
  a dynamic `Window.Callback` proxy wrapping `dispatchKeyEvent(KeyEvent)` for
  volume keys. On resume it records the foreground Activity in
  `foregroundActivityRef`, logs `SpotifyRuntime: Activity ready: ...`, and calls
  `SpotifyWebDialog.onHostResumed(activity)`. That method either reattaches a
  preserved/transferred WebView to the resumed Activity, recreates a lost
  WebView if playback had started or the Activity is `MainActivity`, or
  reasserts playback with `Reasserting playback (host resumed)`.
- On `onActivityPaused`/`onActivityStopped` it clears the foreground reference
  for the paused Activity and calls `SpotifyWebDialog.onHostBackground()`:
  cookies are flushed, locks/service stay held, `WebView.onResume()`/
  `resumeTimers()` are called, and visibility spoof/watchdog are re-injected.
  This prevents Android from pausing/throttling the hidden WebView while
  switching apps or opening the song picker Activity.
- On `onActivityDestroyed` it unwraps the callback and calls
  `SpotifyWebDialog.onHostDestroyed(activity, foreground)`:
  - `activity.isChangingConfigurations()` -> logs `Preserving WebView across
    configuration change`, detaches the live WebView from the old dialog window
    without destroying it (the `ResilientWebView` suppresses detach teardown),
    and waits for the recreated Activity to resume and reattach it
    (`Reattaching preserved WebView (...)`). The 15-second transfer-timeout
    check only reasserts detached playback and keeps waiting.
  - Another usable foreground Activity exists -> logs `Migrating WebView
    playback to resumed Activity`, detaches and immediately re-parents the live
    WebView into a fresh 1x1 Dialog owned by that Activity.
  - No next Activity (including a finishing host when switching away) -> logs
    `Keeping WebView playback alive after host Activity destroyed` and detaches
    the live WebView while keeping the foreground service, wake/Wi-Fi locks,
    keepalive, and JS watchdog running; the next resumed Activity reattaches it.
    Another Activity (for example the song picker) starting/stopping does not
    destroy the MainActivity-owned WebView unless ownership actually transfers.
- `SpotifyPlaybackService` is started as a `mediaPlayback` foreground service
  with a low-importance ongoing notification (`Web Player playback` channel,
  title `Spotify Web Player`, text `Background playback active`, tap launches
  the app). It returns `START_NOT_STICKY`, and start/stop failures are caught
  and logged. It keeps the process alive on Android 12+ so the hidden WebView
  is not frozen/cached while audio continues.
- The shared runtime resource patch declares `WAKE_LOCK`,
  `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`,
  `FOREGROUND_SERVICE`, and `FOREGROUND_SERVICE_MEDIA_PLAYBACK` in
  `AndroidManifest.xml`, inserts the non-exported
  `dhp.tpl.groupstickerfix.spotify.SpotifyPlaybackService` service with
  `android:foregroundServiceType="mediaPlayback"` when `<application>` exists,
  and sets `android:largeHeap="true"` and `android:hardwareAccelerated="true"`
  on `<application>`.

Symptoms and diagnosis:

| Symptom | Check |
| --- | --- |
| No `SpotifyRuntime: Activity ready` log | Bootstrap failed (section 3) or Application not available for lifecycle registration. |
| Web Player auto-dialog never opens | Check Activity class still contains `MainActivity`, verify the Web Player patch was selected (it injects `enableWebPlayer()`), and check lifecycle bootstrap. |
| Volume keys don't control `STREAM_MUSIC` while Web Playback enabled | Check Web Player patch selected/enable flag, proxy installed, and key events reaching the Window.Callback. The proxy intercepts `ACTION_DOWN` volume up/down only when Web Player is enabled. |
| Playback stops when screen turns off / app switches | Check `Reasserting playback (screen on/off)` logs and system hook registration warnings; confirm battery optimization/background limits are disabled. |
| Playback dies on rotation, opening another Activity, or switching away | Check `Preserving WebView across configuration change`, `Migrating WebView playback to resumed Activity`, `Keeping WebView playback alive after host Activity destroyed`, `Reattaching preserved WebView`, `WebView detached, waiting for next Activity`, and `WebView still detached after transfer timeout, keeping playback alive` log sequence. If transfer times out, playback should remain alive detached until the next Activity resumes; a destroy log here indicates an unexpected teardown (dialog dismissal, explicit destroy, logout, or renderer recovery). |
| Audio mutes or app process is frozen in background | Check `Foreground playback service unavailable` / `Failed to enter foreground`; verify manifest `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `<service ... foregroundServiceType="mediaPlayback" />`, and Android 13+ notification permission. |
| Renderer probe/rebuild loop | `Renderer unresponsive, probing before recovery` followed by `Renderer responded (...)` means no rebuild; `Renderer probe timed out, scheduling recovery` -> `Renderer lost (...), rebuilding WebView` -> `Recreating WebView after renderer loss` with increasing delay means repeated renderer kills/crashes; inspect memory pressure and OEM WebView limits. |

Resource-ID/smali rediscovery:

```bash
# Find the MainActivity class if renamed/moved.
grep -R -n --include='*.smali' '^\.class.*MainActivity' /tmp/spotify-<version>/smali* | head
```

### 8.2 Preferences

`spotify_prefs` is storage only for Web Player session data:

| Key | Default | Used by |
| --- | --- | --- |
| `web_device_id` | absent | populated by WebView; `SpotifyHttp.processWebPlayback` |
| `web_cookies` | absent | populated by WebView/`WebApp.saveCookies`; `SpotifyWebDialog` restore; removed by `WebApp.clearSession` on native logout |

`web_cookies` is a versioned per-origin cookie snapshot: the string starts with
`v2\n` followed by repeated `origin\ncookieString\n` pairs for `COOKIE_ORIGINS`
(`https://open.spotify.com`, `https://accounts.spotify.com`,
`https://spotify.com`). A legacy single merged `name=value; ...` string is still
accepted and restored to every `COOKIE_ORIGINS` entry. Snapshots are written
synchronously with `SharedPreferences.Editor.commit()` through
`WebApp.saveCookies` only when the snapshot changes and contains a non-empty
`sp_dc`; `WebApp.clearSession` synchronously removes both `web_cookies` and
`web_device_id` on native logout. `SpotifyPrefs` caches the prefs instance.

There are no feature toggle keys, no defaults writer, no settings sheet, and no
`SpotifySettingsDialog`. Selecting patches in Morphe is the only feature
control; Premium-only hooks are omitted.

### 8.3 WebView login / cookie / device ID helper

File: `SpotifyWebDialog.java` (plus `WebApp.java`).

The WebView flow is almost entirely self-contained extension Java; it does not
require app smali callsite rewrites beyond:

1. Bootstrap/lifecycle auto-show: when the Web Player patch is selected,
   `SpotifyRuntime` calls `SpotifyWebDialog.show(activity)` on resume for
   activities whose class name contains `MainActivity`, with no runtime
   preference or settings step.
2. Extension class `app.morphe.extension.spotify.misc.fix.WebApp` is bundled in
   `extensions/spotify`; `SpotifyWebDialog` calls `WebApp.saveCookies`,
   `WebApp.clearSession`, and `WebApp.SpotifyContextHolder.get()` directly (no
   reflection and no app smali invocation to patch for `WebApp`).

Key behaviors and symptoms:

| Behavior | Strings/routes used | Symptom if Spotify/web changes |
| --- | --- | --- |
| Create a 1×1 `ResilientWebView` dialog (debugging enabled, Activity-context WebView, JS/dom storage/cookies/desktop UA, JS bridge `androidBridge`, `RENDERER_PRIORITY_IMPORTANT`, `setOffscreenPreRaster(true)`, API 29+ renderer process client); switches fullscreen for Spotify/Google login hosts and `/login` URLs and back to 1×1 on `open.spotify.com` | `new ResilientWebView(activity)`, `isLoginUrl`, `setRendererPriorityPolicy`, `setOffscreenPreRaster`, `Api29.configureRenderProcessClient`, `showDialog`, `toggleLayout(true/false)` | Dialog appears at wrong size or not at all; inspect `showDialog()`, `toggleLayout`, and lifecycle auto-show condition. `ResilientWebView` overrides `getVisibility()`, `getWindowVisibility()`, and `isShown()` to report visible, forces `onWindowVisibilityChanged`, `onVisibilityChanged`, and `onWindowFocusChanged` to visible/focused values, and suppresses `onDetachedFromWindow` teardown unless it is being destroyed. Renderer may be waived/killed in background if priority/offscreen pre-raster is unavailable. |
| Restore saved cookies or load login/open.spotify.com | Cookie snapshot stored under `web_cookies` (`v2` per-origin pairs or legacy merged string); URLs `https://open.spotify.com`, `https://accounts.spotify.com/login?continue=...` | Log `dhpOS: No saved cookies...` vs `dhpOS: Restored cookies, loading ...` tells path. `restoreSavedCookiesAndLoad` parses the snapshot, issues one `CookieManager.setCookie(origin, part, callback)` per cookie, counts callbacks with an `AtomicInteger`, waits at most 4 seconds (`COOKIE_RESTORE_TIMEOUT_MS`), invalidates stale restores via `cookieRestoreGeneration`/`view != webView`, then `flush()`es before loading; failures log `Cookie restore timed out, loading ...` or `Failed restoring cookie on <origin>`. If login page changes URL/markers, update `LOGIN_URL`, `OPEN_SPOTIFY`, `COOKIE_ORIGINS`, UA rules. On renderer recovery log `dhpOS: Resuming WebView URL ...` shows last-URL resume; `lastUrl` must start with `https://`, and restored cookies load before the resumed URL. |
| Capture Spotify cookies | `CookieManager.getCookie` for `COOKIE_ORIGINS` (`https://open.spotify.com`, `https://accounts.spotify.com`, `https://spotify.com`); `readCookieSnapshot` builds the `v2\n` per-origin format; requires non-empty `sp_dc` in `hasAuthCookie` and a changed snapshot | No `Saved updated per-origin Spotify web cookies` / `Saved Spotify web cookies` log and `web_cookies` not updated; inspect whether cookie name/domain changed, update `COOKIE_ORIGINS`/`hasAuthCookie`. Snapshots save synchronously via `WebApp.saveCookies` on page start/finish, URL overrides (`doUpdateVisitedHistory`), background, memory pressure, detach/destroy (`flushCookies`), and every 5th keepalive tick. Logs `Cookie capture failed: ...` if capture throws. |
| Configure Google password autofill | `configureAutofill` on the main WebView in `create` and on popup child WebViews in `onCreateWindow`: `WebSettings.setSaveFormData(true)`, `setSavePassword(true)`, `setFocusable(true)`, `setFocusableInTouchMode(true)`, and API 26+ `setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_YES)`. Main WebView is constructed with the host Activity context so Autofill is associated with the Activity window; popup children use `new WebView(view.getContext())` with that Activity-backed context, enable database/form saving, and call `configureAutofill`/`applyUserAgent`. Fullscreen login dialog clears `FLAG_NOT_FOCUSABLE`, `FLAG_NOT_TOUCH_MODAL`, `FLAG_ALT_FOCUSABLE_IM`, sets `SOFT_INPUT_ADJUST_RESIZE`, and calls `webView.requestFocus()`; `isLoginUrl` switches fullscreen for `accounts.spotify.com`, `accounts.scdn.co`, `google.com`, `googleusercontent.com`, `gstatic.com`, `recaptcha.net`, and `/login`/`/signin` paths in both main and popup WebViewClients. | Logs `Enabled WebView autofill and password saving`; warnings `Password/form saving unavailable: ...` / `Autofill unavailable: ...` if an API throws. If suggestions still don't appear, verify Activity-context WebView creation, API 26+ autofill flag, login-host fullscreen detection/window focus flags, and WebView focusability/popup client setup. |
| Clear WebView session on native logout | LogoutService entry hook `Lp/ahj0;->c(Lp/i49;I)V` injects `SpotifyWebDialog.onNativeLogout()` at method entry (section 8.4). `onNativeLogout` sets `clearingSession`, bumps `cookieRestoreGeneration`, synchronously calls `WebApp.clearSession` to remove `web_cookies`/`web_device_id`, then on main stops/clears main and popup WebViews, calls `destroyNow(false, "native logout")`, `CookieManager.removeAllCookies` + `flush`, `WebStorage.deleteAllData()`, `WebViewDatabase.clearFormData`/`clearHttpAuthUsernamePassword`/`clearUsernamePassword`, and resets `lastCapturedCookieSnapshot`/`lastUrl`/`wasStarted`/`mainFrameFailed`. | Old login survives logout or returns on next launch; inspect `Native logout detected...`, `Cleared saved Spotify web session data`, `Destroying WebView (native logout)`, `WebView session cleared after logout`, and `Failed clearing ...` warnings. Missing LogoutService class/method fails patch compilation with `PatchException` (check `SPOTIFY_LOGOUT_SERVICE_CLASS`/`injectNativeLogoutHook`). |
| Intercept device ID | URL check `url.contains("/connect-state/v1/devices/hobs_")`; `handleDeviceCapture` looks for marker `/hobs_`, extracts ID, saves `web_device_id`, logs `Captured Device ID` and `Web Player Ready` | Web Player selected but no Web device ID: inspect logged network URLs/traffic; update URL marker/path. Existing `onIdFound` JS bridge can also save an ID if JS calls it. |
| Capture Bearer token | Request header `Authorization: Bearer ...` on intercepted device URL | `Captured Token from Java header` absent; token is logged only (not persisted). |
| Inject session/desktop JS and hide page | JS hooks `__morpheSessionHooked`, selector `[data-testid="control-button-playpause"]`, `spoofJs`, `injectHideCss` (`opacity:0` / `pointer-events:none`, not `display:none`, with duplicate style guard `__morphe_hide_css` and `__morphe_hide_dialog_css`) | WebView becomes visible/ugly or playback test logs `[W]play:nf`; update JS selectors/CSS in `SpotifyWebDialog.java`. `display:none` can make Chromium suspend media pipelines, so keep opacity hiding. |
| Keep WebView media alive in background / across song changes / long sessions | `resilienceJs()` defines `setVis()` and exposes `window.__morpheReapplyVisibility`, spoofs `document.hidden=false`, `visibilityState='visible'`, `hasFocus()=true`, suppresses `visibilitychange`/`webkitvisibilitychange` and on `open.spotify.com` suppresses `blur`/`freeze`/`pagehide`/`beforeunload` (the latter two only while `__morpheShouldPlay()` is true), starts a 1-second in-page heartbeat (reapply visibility + watchdog), tracks `Audio`/`createElement`/`play`/queried media elements, adds `error` listener/throttled (5 s) `load()` + `play()` recovery, hooks media `play`/`timeupdate`/`playing`/`volumechange`/`pause`/stalled/waiting/seeking/seeked/canplay/canplaythrough/durationchange/loadedmetadata` events, hooks `volume`/`muted` setters to block zero/mute while active or playing, tracks `currentTime` progress (`__morpheProgressAt`) plus `__morpheIntentAt` from `play()`, hooks `navigator.mediaSession.playbackState`, and wraps `AudioContext`/`webkitAudioContext` to track suspended contexts; `watchdogJs()` runs every keepalive tick (and JS heartbeat), re-applies visibility, determines `shouldPlay` from localized pause label, any active media element (`!paused && !ended`), or MediaSession state, force-unmutes/restores volume whenever an element is active or `wantSound` (shouldPlay/recent progress), resumes suspended AudioContexts, calls `play()` after 2 stalled ticks and after 4 non-progress ticks (~4 s), and recovers media with `error` state | Audio cuts out, stays muted, or doesn't resume after app/song switch; inspect page selector/label localization, active media element state, progress tracking, or MediaSession state, and verify `resilienceJs`/`watchdogJs` are injected on page start/finish, foreground/background, and every 5th keepalive tick. |
| Recover unresponsive/killed renderer | API 29+ `onRenderProcessUnresponsive` logs `Renderer unresponsive, probing before recovery` and runs a 1.5-second `evaluateJavascript` probe; `onRenderProcessResponsive` or JS callback logs `Renderer responded (...)` and avoids rebuild. `onRenderProcessGone` logs `Renderer lost (...), rebuilding WebView`, destroys the dead dialog with locks/service preserved, and schedules rebuild after 750 ms (capped 4 s backoff for repeated losses within 30 s), logging `Recreating WebView after renderer loss` and resuming the last `https://` URL | WebView disappears after renderer kill or rebuild loops constantly; check logcat and `probeRenderer`, `onRendererProbeResult`, `RENDERER_PROBE_TIMEOUT`, `handleRendererGone`, `rendererRebuildScheduled`, `RENDERER_REBUILD` handling in `SpotifyWebDialog.java`. |
| Preserve WebView across configuration change / host handoff / host destroy | On Activity destroy with `isChangingConfigurations()` logs `Preserving WebView across configuration change`; when another usable Activity exists logs `Migrating WebView playback to resumed Activity`; when no next Activity exists (including a finishing host) logs `Keeping WebView playback alive after host Activity destroyed`. Live WebView is detached from the old dialog (not destroyed, with `ResilientWebView` suppressing detach teardown) via `transferWebView`; the 15-second timeout only logs `WebView still detached after transfer timeout, keeping playback alive` and reasserts playback; `attachExisting` reattaches it (`Reattaching preserved WebView (...)`) into a fresh 1×1 Dialog for the new Activity. Unexpected dialog dismissal triggers `Dialog dismissed unexpectedly, preserving WebView playback` and detaches/reattaches or keeps the WebView detached instead of destroying it (`destroyNow` is only called for explicit destroy, native logout, renderer loss/recovery, or failed dialog show). | Playback restarts/reloads on rotation, when another Activity takes over, or when switching away destroys the host Activity; inspect `transferWebView`, `attachExisting`, `onHostDestroyed`, `onHostResumed`, `onDismiss`, `TRANSFER_TIMEOUT`, `ownerActivity`, and `dialog` state. |
| Reassert playback after system/network/audio/memory changes | `SpotifyRuntime` calls `SpotifyWebDialog.onSystemStateChanged(reason)` (screen on/off, user present, configuration changed, power save mode changed, airplane mode changed, audio output added/removed), `onNetworkStateChanged(available)` (reassert, dispatch JS `online` event, reload if `mainFrameFailed` and `lastUrl` non-empty), and `onMemoryPressure(reason)` (flush cookies, low/complete -> reassert); logs `Reasserting playback (<reason>)`; main-frame errors log `Main frame load error <code>: <desc>` | Playback doesn't recover after screen/network/audio changes; inspect system hook registration warnings in `SpotifyRuntime` and `onSystemStateChanged`/`onNetworkStateChanged`/`onMemoryPressure` in `SpotifyWebDialog.java`. |
| Foreground playback service | `SpotifyPlaybackService.start()` from `showDialog`/`reassertPlayback`/keepalive; `mediaPlayback` foreground service with low-importance channel `groupstickerfix_web_playback`, ongoing notification `Spotify Web Player` / `Background playback active`; stopped on `destroyNow(false)` and after 30 s idle grace when no WebView is attached (`No WebView after grace period, stopping playback`) | Playback dies when app backgrounded on Android 12+; check manifest `FOREGROUND_SERVICE`/`FOREGROUND_SERVICE_MEDIA_PLAYBACK`/`<service>` and logs `Foreground playback service unavailable`/`Failed to enter foreground`/`Failed to stop foreground playback service`. |
| Block Web ads/telemetry/assets | `AUDIO_AD_PREFIXES` (`adstudio`, `/ads/`, `/mp3-ad/`), `TELEMETRY_MARKERS`, `EVENT_PATHS`, `BLOCKED_ASSET_EXTENSIONS`, CSS hide | Web audio ads play or telemetry loads; logs `AdBlock: Sniping Audio Ad -> <url>` confirm audio path. Add new markers in Java. |
| Widevine/connect diagnostics | HTTP 429 on URL containing `widevine-license`; HTTP 402 on URL containing `player/command` | Logs show rate-limit/command refusal; adjust if endpoints change. |
| Keepalive | Every 1 second calls `WebView.onResume()`, `resumeTimers()`, and evaluates the media watchdog; every 5th tick captures cookies, re-injects `spoofJs`/`resilienceJs`, and hides CSS on Spotify pages; every 10th tick re-acquires `PARTIAL_WAKE_LOCK` and `WIFI_MODE_FULL_HIGH_PERF` Wi-Fi lock; foreground service stays running for the WebView lifetime | Web playback stops/idles or gets throttled if keepalive/locks/service are removed; cookie updates late if 5th-tick capture removed; not a smali hook. Lock logs appear when acquired (and reacquired only if released), and are released on clean teardown or 30 s after a background-preserving teardown with no WebView. |

WebView logcat smoke sequence (fresh login, then next launch):

```text
# Fresh login:
SpotifyWebDialog: Enabled WebView autofill and password saving
dhpOS: No saved cookies, loading login...
SpotifyWebDialog: Saved updated per-origin Spotify web cookies
Saved Spotify web cookies                       # tag: SpotifyWebDialog (WebApp)
dhpOS: Captured Device ID: hobs_...             # after open.spotify.com loads and calls connect-state
SpotifyWebConnect: Successfully saved Web Device ID: hobs_...
Web Player Ready

# Later launch with saved cookies:
SpotifyWebDialog: Enabled WebView autofill and password saving
SpotifyWebDialog: Acquired playback wake lock
SpotifyWebDialog: Acquired playback Wi-Fi lock
dhpOS: Restored cookies, loading https://open.spotify.com/
SpotifyRuntime: Activity ready: MainActivity (pkg=com.spotify.music)
SpotifyWebDialog: Reasserting playback (host resumed)

# Native logout (user-initiated / forced / account switch / login takeover):
Cleared saved Spotify web session data         # tag: SpotifyWebDialog (WebApp)
SpotifyWebDialog: Native logout detected, clearing WebView session data
SpotifyWebDialog: Destroying WebView (native logout)
SpotifyWebDialog: WebView session cleared after logout

# Rotation / Activity handoff (no reload):
SpotifyWebDialog: Preserving WebView across configuration change
SpotifyWebDialog: Reattaching preserved WebView (host resumed)
SpotifyWebDialog: Reasserting playback (host resumed)

# Renderer unresponsive but still alive:
SpotifyWebDialog: Renderer unresponsive, probing before recovery
SpotifyWebDialog: Renderer responded (javascript probe)

# Renderer truly dead/crashed:
SpotifyWebDialog: Renderer lost (crash), rebuilding WebView
SpotifyWebDialog: Recreating WebView after renderer loss
dhpOS: Resuming WebView URL https://open.spotify.com/...
```

If `Saved updated per-origin Spotify web cookies` / `Saved Spotify web cookies`
appears but device ID is never captured, the login/cookie part works; focus on
the `/connect-state/v1/devices/hobs_` request interception and the
`HttpRequest`/WebView URL changes. If device ID is saved but app HTTP
requests are not spoofed, focus on the `NativeHttpConnection` hook (section 4)
and `web_device_id` presence.

### 8.4 Native logout clearing (`LogoutService` hook)

Files: `SpotifyPatch.kt` (`SPOTIFY_LOGOUT_SERVICE_CLASS = "Lp/ahj0;"`,
`injectNativeLogoutHook`, `injectMethodEntryHook`), `SpotifyWebDialog.onNativeLogout()`,
`WebApp.clearSession`.

- `SpotifyPatch.kt` injects `Ldhp/tpl/groupstickerfix/spotify/SpotifyWebDialog;->onNativeLogout()V`
  at entry of `Lp/ahj0;->c(Lp/i49;I)V` (`c` takes the logout state enum and an
  int reason). `Lp/ahj0;` is Spotify's central `LogoutService` class; `p/i49` is
  its logout-state enum.
- Current 9.2.14.22 callers reach `c(Lp/i49;I)V` for user-initiated logout,
  forced/remote logout, account switching, login takeover, and user graduation
  states (`Lp/i49` fields include `USER_INITIATED`, `FORCED_LOGOUT`,
  `REMOTE_LOGOUT`, `ACCOUNT_SWITCHING`, `LOGIN_TAKEOVER`, `USER_GRADUATION`).
  The enum also has `APP_SHUTDOWN`, which `c` handles, though current callers do
  not invoke `c` with that state.
- If `Lp/ahj0;`, `c(Lp/i49;I)V`, or the mutable method lookup is missing,
  `injectMethodEntryHook` throws `PatchException` and fails patch compilation
  loudly (it does not silently skip). The injection is idempotent if the target
  call is already present.
- `onNativeLogout()` runs synchronously on the calling thread for the prefs
  removal: it sets `clearingSession`, bumps `cookieRestoreGeneration` (cancelling
  any in-flight cookie restore), and calls `WebApp.clearSession(context)` to
  remove `web_cookies` and `web_device_id` before any WebView teardown. On the
  main thread it logs, retries `clearSession` if no context was resolved,
  stops/clears cache+history on the main and popup WebViews, calls
  `destroyNow(false, "native logout")` (which skips cookie flush while
  `clearingSession`, releases playback locks, and stops `SpotifyPlaybackService`),
  calls `CookieManager.removeAllCookies` + `flush`,
  `WebStorage.deleteAllData()`, and `WebViewDatabase.clearFormData` /
  `clearHttpAuthUsernamePassword` / `clearUsernamePassword`, resets
  `lastCapturedCookieSnapshot`/`lastUrl`/`wasStarted`/`mainFrameFailed`, and
  clears `clearingSession` in `finally`. The next WebView starts from the saved
  prefs being absent (login page) unless `hasSession()` finds an existing WebView
  cookie.
- Extension prefs calls (`WebApp.clearSession`) are not blocked by the
  `SharedPreferences.Editor.remove` guard because extension callsites are
  excluded from the callsite wrappers.

Symptoms when stale: native logout leaves the WebView logged in, the next launch
restores the old session, or the old WebView keeps playing after logout.

Rediscovery commands:

```bash
# Find the LogoutService class and its state-change method callers.
grep -R -n --include='*.smali' 'LogoutNonAuth' /tmp/spotify-<version>/smali* | head
grep -R -n --include='*.smali' 'Lp/ahj0;->c(Lp/i49;I)V' /tmp/spotify-<version>/smali* | head -20
find /tmp/spotify-<version>/smali* -path '*/p/i49.smali' \
  -exec grep -n 'const-string' {} \;

# Confirm the target method still exists in the service class.
find /tmp/spotify-<version>/smali* -path '*/p/ahj0.smali' \
  -exec grep -n '^\.method.*c(Lp/i49;I)V' {} \;
```

If the class or method signature is renamed, update
`SPOTIFY_LOGOUT_SERVICE_CLASS`/`injectNativeLogoutHook` in `SpotifyPatch.kt` and
re-add/update `SPOTIFY_WEB_DIALOG_CLASS`, then rebuild and verify the three
logout log lines above.

---

## 9. Intentionally omitted / unmapped upstream hooks

Do **not** assume these are implemented just because they existed in upstream
`upgraded-disco`. The current direct port has no helper or callsite mapping for:

- `LoadedFlags.get` — upstream feature/loaded-flag hook; no direct helper in
  this module (no `PlaybackState`/`nativeIsPlaying` hook implementation either).
- `AdsSettings.isAdsEnabled`
- `CountdownBarView.onMeasure`
- `MaterialShapeDrawable`
- `p.iv21.e`
- `p.iqu.a`
- Premium-only hooks: `UnlockPremium`, `LogOutPatch`, `SanitizeSharingLinks`,
  `FixThirdPartyLaunchersWidgets`, `PlaybackMonitor`.

The previous maintainer notes also listed upstream `zx`/`zy`/`zz`/`zza`/`ay`;
do not treat those class names as proof of a specific current helper mapping
without re-checking the source. Current guard behavior is exactly what is
implemented in `SpotifyGuards.java` and `SpotifyAntiDetectionPatch.kt` as listed
above. If a future port needs one of these omitted hooks, rediscover it from its
symptom:

1. Identify the user-visible failure (ads enabled flag ignored, premium gating,
   playback state not updated, countdown bar measuring incorrectly, share link
   sanitization missing, etc.).
2. Search decoded smali for surviving strings and framework APIs around that
   feature (never rely only on old obfuscated class names).
3. Check `upgraded-disco` upstream only as a behavior reference, then translate
   to a wrapper/structural patch in `SpotifyPatch.kt`/`SpotifyAntiDetectionPatch.kt`
   plus extension Java. Do not add Pine for Spotify and do not port the
   Premium-only list unless intentionally changing product scope.

---

## 10. Version-port checklist

1. Decode the new APK with `apktool` into a fresh temp directory. Keep the
   Spotify manifest resource patch that adds `WAKE_LOCK`, `ACCESS_NETWORK_STATE`,
   `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `FOREGROUND_SERVICE`, and
   `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, inserts the `SpotifyPlaybackService`
   `<service android:name="dhp.tpl.groupstickerfix.spotify.SpotifyPlaybackService"
   android:exported="false" android:foregroundServiceType="mediaPlayback" />`
   under `<application>`, and sets `android:largeHeap="true"` /
   `android:hardwareAccelerated="true"` if the new manifest does not already
   declare them.
2. Use the symptom table above to identify which groups changed.
3. Re-find every failing key with the grep/`new-instance`/hierarchy recipes and
   update constants/keys in `SpotifyPatch.kt` and structural fingerprints in
   `SpotifyAntiDetectionPatch.kt`.
4. Confirm Java helper descriptors match every original key:
   ```bash
   javac --release 17 -cp /path/to/android.jar -d /tmp/spotify-classes \
     $(find extensions/spotify/src/main/java -name '*.java')
   javap -classpath /tmp/spotify-classes -s \
     dhp.tpl.groupstickerfix.spotify.SpotifyMonet \
     dhp.tpl.groupstickerfix.spotify.SpotifyRoundy \
     dhp.tpl.groupstickerfix.spotify.SpotifyGuards \
     dhp.tpl.groupstickerfix.spotify.SpotifyHttp \
     dhp.tpl.groupstickerfix.spotify.SpotifyWebDialog \
     dhp.tpl.groupstickerfix.spotify.SpotifyPrefs \
     app.morphe.extension.spotify.misc.fix.WebApp
   ```
5. Verify the wrapper-map original keys (`MONET_WRAPPERS`, `ROUNDY_WRAPPERS`,
   `ANTI_DETECTION_WRAPPERS`, `SCREENSHOT_WRAPPERS`, `WEB_PLAYER_WRAPPERS`)
   actually appear in the decoded smali and every helper method exists.
6. Re-verify the WebView login/logout hooks against the new APK:
   - `SPOTIFY_LOGOUT_SERVICE_CLASS` (`Lp/ahj0;`) and
     `c(Lp/i49;I)V` still exist in decoded smali (see section 8.4; missing
     target fails patch compilation).
   - `LOGIN_URL`, `OPEN_SPOTIFY`, `COOKIE_ORIGINS`, and `hasAuthCookie` (`sp_dc`)
     still match the login/cookie domains and names.
   - `SpotifyWebDialog`/`WebApp` descriptors match the extension Java; no
     `WebApp` reflection bridge is needed (direct calls).
   - Autofill flags (`setSaveFormData`/`setSavePassword`/
     `IMPORTANT_FOR_AUTOFILL_YES`) and fullscreen focus flags still allow
     Google Password Manager suggestions; `onNativeLogout` still clears
     `web_cookies`/`web_device_id` plus cookies/storage/form data.
7. Compile Kotlin:
   ```bash
   ./gradlew :patches:compileKotlin --no-daemon --console=plain
   ```
   Full bundle build (CI or local Android SDK):
   ```bash
   ./gradlew :patches:buildAndroid --no-daemon --console=plain
   ```
8. Update `COMPATIBILITY_SPOTIFY` (`Constants.kt`) target version/description if
   porting to a new Spotify version. Keep `extensions/extension` untouched.
9. Test the built `.mpp` on a clean target APK/device; use
   `adb logcat -s RevancedXposed:* SpotifyWebDialog:* AndroidRuntime:E` and the
   symptom checks. Keep temporary APKs, decoded trees, SDKs, caches, and build
   outputs out of git/clean them up after verification.
