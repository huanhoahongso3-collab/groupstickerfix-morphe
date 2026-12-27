package dhp.tpl.groupstickerfix.morphe

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructionsOrNull
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchAvailability
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.FiveRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.RegisterRangeInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference
import org.w3c.dom.Element

private const val SPOTIFY_EXT_CLASS_PREFIX = "Ldhp/tpl/groupstickerfix/spotify/"
private const val WEB_APP_CLASS_PREFIX = "Lapp/morphe/extension/spotify/"

private const val SPOTIFY_RUNTIME_CLASS = "Ldhp/tpl/groupstickerfix/spotify/SpotifyRuntime;"
private const val SPOTIFY_MONET_CLASS = "Ldhp/tpl/groupstickerfix/spotify/SpotifyMonet;"
private const val SPOTIFY_ROUNDY_CLASS = "Ldhp/tpl/groupstickerfix/spotify/SpotifyRoundy;"
private const val SPOTIFY_GUARDS_CLASS = "Ldhp/tpl/groupstickerfix/spotify/SpotifyGuards;"
private const val SPOTIFY_HTTP_CLASS = "Ldhp/tpl/groupstickerfix/spotify/SpotifyHttp;"
private const val SPOTIFY_COLOR_DRAWABLE_CLASS = "Ldhp/tpl/groupstickerfix/spotify/SpotifyColorDrawable;"
private const val SPOTIFY_PORTER_DUFF_CLASS = "Ldhp/tpl/groupstickerfix/spotify/SpotifyPorterDuffColorFilter;"
private const val SPOTIFY_WEB_DIALOG_CLASS = "Ldhp/tpl/groupstickerfix/spotify/SpotifyWebDialog;"

private const val SPOTIFY_LOGOUT_SERVICE_CLASS = "Lp/ahj0;"

private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
private const val SPOTIFY_PLAYBACK_SERVICE_CLASS =
    "dhp.tpl.groupstickerfix.spotify.SpotifyPlaybackService"
private val SPOTIFY_PLAYBACK_PERMISSIONS = listOf(
    "android.permission.WAKE_LOCK",
    "android.permission.ACCESS_NETWORK_STATE",
    "android.permission.ACCESS_WIFI_STATE",
    "android.permission.CHANGE_WIFI_STATE",
    "android.permission.FOREGROUND_SERVICE",
    "android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK",
)

private const val SPOTIFY_APPLICATION_CLASS = "Lcom/spotify/music/SpotifyApplication;"
private const val MATERIAL_CARD_VIEW_CLASS = "Lcom/google/android/material/card/MaterialCardView;"
private const val ENCORE_CARD_CLASS = "Lcom/spotify/encoremobile/component/card/EncoreCard;"

private const val ARTWORK_VIEW_CONSUMER_CLASS = "Lcom/spotify/encoreconsumermobile/elements/artwork/ArtworkView;"
private const val ARTWORK_VIEW_CREATIVE_CLASS = "Lcom/spotify/creativeworkplatform/encore/elements/ArtworkView;"

private const val CONTEXT_DESCRIPTOR = "Landroid/content/Context;"
private const val VIEW_DESCRIPTOR = "Landroid/view/View;"

private data class WrapperSpec(
    val wrapperReference: String,
    val allowDirect: Boolean = false,
)

private fun wrapper(
    originalReference: String,
    wrapperReference: String,
    allowDirect: Boolean = false,
): Pair<String, WrapperSpec> = originalReference to WrapperSpec(wrapperReference, allowDirect)

private val MONET_WRAPPERS: Map<String, WrapperSpec> = listOf(
    // Monet color hooks.
    wrapper(
        "Landroid/graphics/drawable/ColorDrawable;->setColor(I)V",
        "${SPOTIFY_MONET_CLASS}->colorDrawableSetColor(Landroid/graphics/drawable/ColorDrawable;I)V",
    ),
    wrapper(
        "Landroid/graphics/drawable/ColorDrawable;->getColor()I",
        "${SPOTIFY_MONET_CLASS}->colorDrawableGetColor(Landroid/graphics/drawable/ColorDrawable;)I",
    ),
    wrapper(
        "Landroid/graphics/drawable/ColorDrawable;->draw(Landroid/graphics/Canvas;)V",
        "${SPOTIFY_MONET_CLASS}->colorDrawableDraw(Landroid/graphics/drawable/ColorDrawable;Landroid/graphics/Canvas;)V",
    ),
    wrapper(
        "Landroid/content/res/ColorStateList;->getColorForState([II)I",
        "${SPOTIFY_MONET_CLASS}->colorStateListGetColorForState(Landroid/content/res/ColorStateList;[II)I",
    ),
    wrapper(
        "Landroid/graphics/Color;->parseColor(Ljava/lang/String;)I",
        "${SPOTIFY_MONET_CLASS}->parseColor(Ljava/lang/String;)I",
    ),
    wrapper(
        "Landroid/graphics/Paint;->setColor(I)V",
        "${SPOTIFY_MONET_CLASS}->paintSetColor(Landroid/graphics/Paint;I)V",
    ),
    wrapper(
        "Landroid/graphics/Paint;->setColor(J)V",
        "${SPOTIFY_MONET_CLASS}->paintSetColorLong(Landroid/graphics/Paint;J)V",
    ),
    wrapper(
        "Landroid/view/View;->setBackgroundColor(I)V",
        "${SPOTIFY_MONET_CLASS}->viewSetBackgroundColor(Landroid/view/View;I)V",
    ),
    wrapper(
        "Landroid/view/View;->setBackgroundDrawable(Landroid/graphics/drawable/Drawable;)V",
        "${SPOTIFY_MONET_CLASS}->viewSetBackgroundDrawable(Landroid/view/View;Landroid/graphics/drawable/Drawable;)V",
    ),
    wrapper(
        "Landroid/graphics/drawable/GradientDrawable;->setColors([I)V",
        "${SPOTIFY_MONET_CLASS}->gradientSetColors(Landroid/graphics/drawable/GradientDrawable;[I)V",
    ),
    wrapper(
        "Landroid/graphics/drawable/GradientDrawable;->setColor(I)V",
        "${SPOTIFY_MONET_CLASS}->gradientSetColor(Landroid/graphics/drawable/GradientDrawable;I)V",
    ),
    wrapper(
        "Landroid/graphics/drawable/GradientDrawable;->setStroke(II)V",
        "${SPOTIFY_MONET_CLASS}->gradientSetStroke(Landroid/graphics/drawable/GradientDrawable;II)V",
    ),
    wrapper(
        "Landroid/graphics/drawable/GradientDrawable;->draw(Landroid/graphics/Canvas;)V",
        "${SPOTIFY_MONET_CLASS}->gradientDraw(Landroid/graphics/drawable/GradientDrawable;Landroid/graphics/Canvas;)V",
    ),
    wrapper(
        "Landroid/graphics/Canvas;->drawColor(I)V",
        "${SPOTIFY_MONET_CLASS}->canvasDrawColor(Landroid/graphics/Canvas;I)V",
    ),
    wrapper(
        "Landroid/graphics/Canvas;->drawColor(ILandroid/graphics/PorterDuff\$Mode;)V",
        "${SPOTIFY_MONET_CLASS}->canvasDrawColorMode(Landroid/graphics/Canvas;ILandroid/graphics/PorterDuff\$Mode;)V",
    ),
    wrapper(
        "Landroid/graphics/Canvas;->drawColor(J)V",
        "${SPOTIFY_MONET_CLASS}->canvasDrawColorLong(Landroid/graphics/Canvas;J)V",
    ),
    wrapper(
        "Landroid/graphics/Canvas;->drawColor(JLandroid/graphics/BlendMode;)V",
        "${SPOTIFY_MONET_CLASS}->canvasDrawColorLongMode(Landroid/graphics/Canvas;JLandroid/graphics/BlendMode;)V",
    ),
    wrapper(
        "Landroid/graphics/Canvas;->drawRGB(III)V",
        "${SPOTIFY_MONET_CLASS}->canvasDrawRGB(Landroid/graphics/Canvas;III)V",
    ),
    wrapper(
        "Landroid/graphics/Canvas;->drawARGB(IIII)V",
        "${SPOTIFY_MONET_CLASS}->canvasDrawARGB(Landroid/graphics/Canvas;IIII)V",
    ),
    wrapper(
        "Landroid/view/Window;->setBackgroundDrawable(Landroid/graphics/drawable/Drawable;)V",
        "${SPOTIFY_MONET_CLASS}->windowSetBackgroundDrawable(Landroid/view/Window;Landroid/graphics/drawable/Drawable;)V",
    ),
    wrapper(
        "Landroid/view/Window;->setStatusBarColor(I)V",
        "${SPOTIFY_MONET_CLASS}->windowSetStatusBarColor(Landroid/view/Window;I)V",
    ),
    wrapper(
        "Landroid/view/Window;->setNavigationBarColor(I)V",
        "${SPOTIFY_MONET_CLASS}->windowSetNavigationBarColor(Landroid/view/Window;I)V",
    ),
    wrapper(
        "Landroid/widget/TextView;->setTextColor(I)V",
        "${SPOTIFY_MONET_CLASS}->textViewSetTextColor(Landroid/widget/TextView;I)V",
    ),
    wrapper(
        "Landroid/widget/TextView;->setHighlightColor(I)V",
        "${SPOTIFY_MONET_CLASS}->textViewSetHighlightColor(Landroid/widget/TextView;I)V",
    ),
    wrapper(
        "Landroid/content/res/Resources;->getColor(I)I",
        "${SPOTIFY_MONET_CLASS}->resourcesGetColor(Landroid/content/res/Resources;I)I",
    ),
    wrapper(
        "Landroid/content/res/Resources;->getColor(ILandroid/content/res/Resources\$Theme;)I",
        "${SPOTIFY_MONET_CLASS}->resourcesGetColorTheme(Landroid/content/res/Resources;ILandroid/content/res/Resources\$Theme;)I",
    ),
    wrapper(
        "Landroid/content/res/TypedArray;->getColor(II)I",
        "${SPOTIFY_MONET_CLASS}->typedArrayGetColor(Landroid/content/res/TypedArray;II)I",
    ),
).toMap()

private val ROUNDY_WRAPPERS: Map<String, WrapperSpec> = listOf(
    // RoundyUI drawable/view/shape hooks.
    wrapper(
        "Landroid/graphics/drawable/GradientDrawable;->setCornerRadius(F)V",
        "${SPOTIFY_ROUNDY_CLASS}->gradientSetCornerRadius(Landroid/graphics/drawable/GradientDrawable;F)V",
    ),
    wrapper(
        "Landroid/graphics/drawable/GradientDrawable;->setCornerRadii([F)V",
        "${SPOTIFY_ROUNDY_CLASS}->gradientSetCornerRadii(Landroid/graphics/drawable/GradientDrawable;[F)V",
    ),
    wrapper(
        "Landroid/widget/ImageView;->setImageDrawable(Landroid/graphics/drawable/Drawable;)V",
        "${SPOTIFY_ROUNDY_CLASS}->imageViewSetImageDrawable(Landroid/widget/ImageView;Landroid/graphics/drawable/Drawable;)V",
    ),
    wrapper(
        "Landroidx/appcompat/widget/AppCompatImageView;->setImageDrawable(Landroid/graphics/drawable/Drawable;)V",
        "${SPOTIFY_ROUNDY_CLASS}->imageViewSetImageDrawable(Landroid/widget/ImageView;Landroid/graphics/drawable/Drawable;)V",
    ),
    wrapper(
        "${ARTWORK_VIEW_CONSUMER_CLASS}->setImageDrawable(Landroid/graphics/drawable/Drawable;)V",
        "${SPOTIFY_ROUNDY_CLASS}->imageViewSetImageDrawable(Landroid/widget/ImageView;Landroid/graphics/drawable/Drawable;)V",
    ),
    wrapper(
        "${ARTWORK_VIEW_CREATIVE_CLASS}->setImageDrawable(Landroid/graphics/drawable/Drawable;)V",
        "${SPOTIFY_ROUNDY_CLASS}->imageViewSetImageDrawable(Landroid/widget/ImageView;Landroid/graphics/drawable/Drawable;)V",
    ),
    wrapper(
        "Landroidx/cardview/widget/CardView;->setRadius(F)V",
        "${SPOTIFY_ROUNDY_CLASS}->cardSetRadius(Ljava/lang/Object;F)V",
    ),
    wrapper(
        "${MATERIAL_CARD_VIEW_CLASS}->setRadius(F)V",
        "${SPOTIFY_ROUNDY_CLASS}->cardSetRadius(Ljava/lang/Object;F)V",
    ),
    wrapper(
        "${ARTWORK_VIEW_CONSUMER_CLASS}->getRadius()F",
        "${SPOTIFY_ROUNDY_CLASS}->artworkGetRadius(Ljava/lang/Object;)F",
    ),
    wrapper(
        "${ARTWORK_VIEW_CREATIVE_CLASS}->getRadius()F",
        "${SPOTIFY_ROUNDY_CLASS}->artworkGetRadius(Ljava/lang/Object;)F",
    ),
    wrapper(
        "${ARTWORK_VIEW_CONSUMER_CLASS}->getContentRadius()F",
        "${SPOTIFY_ROUNDY_CLASS}->artworkGetContentRadius(Ljava/lang/Object;)F",
        allowDirect = true,
    ),
    wrapper(
        "Landroid/graphics/Outline;->setRoundRect(IIIIF)V",
        "${SPOTIFY_ROUNDY_CLASS}->outlineSetRoundRect(Landroid/graphics/Outline;IIIIF)V",
    ),
    wrapper(
        "Landroid/graphics/Outline;->setRoundRect(Landroid/graphics/Rect;F)V",
        "${SPOTIFY_ROUNDY_CLASS}->outlineSetRoundRectRect(Landroid/graphics/Outline;Landroid/graphics/Rect;F)V",
    ),
    wrapper(
        "Landroid/graphics/Outline;->setRect(IIII)V",
        "${SPOTIFY_ROUNDY_CLASS}->outlineSetRect(Landroid/graphics/Outline;IIII)V",
    ),
    wrapper(
        "Landroid/graphics/Outline;->setRect(Landroid/graphics/Rect;)V",
        "${SPOTIFY_ROUNDY_CLASS}->outlineSetRectRect(Landroid/graphics/Outline;Landroid/graphics/Rect;)V",
    ),
    wrapper(
        "Landroid/graphics/Canvas;->drawRect(FFFFLandroid/graphics/Paint;)V",
        "${SPOTIFY_ROUNDY_CLASS}->canvasDrawRect(Landroid/graphics/Canvas;FFFFLandroid/graphics/Paint;)V",
    ),
    wrapper(
        "Landroid/graphics/Canvas;->drawRect(Landroid/graphics/RectF;Landroid/graphics/Paint;)V",
        "${SPOTIFY_ROUNDY_CLASS}->canvasDrawRect(Landroid/graphics/Canvas;Landroid/graphics/RectF;Landroid/graphics/Paint;)V",
    ),
    wrapper(
        "Landroid/graphics/Canvas;->drawRoundRect(FFFFFFLandroid/graphics/Paint;)V",
        "${SPOTIFY_ROUNDY_CLASS}->canvasDrawRoundRect(Landroid/graphics/Canvas;FFFFFFLandroid/graphics/Paint;)V",
    ),
    wrapper(
        "Landroid/graphics/Canvas;->drawRoundRect(Landroid/graphics/RectF;FFLandroid/graphics/Paint;)V",
        "${SPOTIFY_ROUNDY_CLASS}->canvasDrawRoundRect(Landroid/graphics/Canvas;Landroid/graphics/RectF;FFLandroid/graphics/Paint;)V",
    ),
    wrapper(
        "Landroid/graphics/Path;->addRoundRect(FFFFFFLandroid/graphics/Path\$Direction;)V",
        "${SPOTIFY_ROUNDY_CLASS}->pathAddRoundRect(Landroid/graphics/Path;FFFFFFLandroid/graphics/Path\$Direction;)V",
    ),
    wrapper(
        "Landroid/graphics/Path;->addRoundRect(Landroid/graphics/RectF;[FLandroid/graphics/Path\$Direction;)V",
        "${SPOTIFY_ROUNDY_CLASS}->pathAddRoundRect(Landroid/graphics/Path;Landroid/graphics/RectF;[FLandroid/graphics/Path\$Direction;)V",
    ),
    wrapper(
        "Landroid/graphics/Path;->addRoundRect(Landroid/graphics/RectF;FFLandroid/graphics/Path\$Direction;)V",
        "${SPOTIFY_ROUNDY_CLASS}->pathAddRoundRect(Landroid/graphics/Path;Landroid/graphics/RectF;FFLandroid/graphics/Path\$Direction;)V",
    ),
).toMap()

private val ANTI_DETECTION_WRAPPERS: Map<String, WrapperSpec> = listOf(
    // Always-on anti-detection guards.
    wrapper(
        "Ljava/lang/Class;->forName(Ljava/lang/String;)Ljava/lang/Class;",
        "${SPOTIFY_GUARDS_CLASS}->forName(Ljava/lang/String;)Ljava/lang/Class;",
    ),
    wrapper(
        "Ljava/lang/Class;->forName(Ljava/lang/String;ZLjava/lang/ClassLoader;)Ljava/lang/Class;",
        "${SPOTIFY_GUARDS_CLASS}->forName(Ljava/lang/String;ZLjava/lang/ClassLoader;)Ljava/lang/Class;",
    ),
    wrapper(
        "Ljava/net/InetAddress;->getAllByName(Ljava/lang/String;)[Ljava/net/InetAddress;",
        "${SPOTIFY_GUARDS_CLASS}->getAllByName(Ljava/lang/String;)[Ljava/net/InetAddress;",
    ),
    wrapper(
        "Ljava/net/InetAddress;->getByName(Ljava/lang/String;)Ljava/net/InetAddress;",
        "${SPOTIFY_GUARDS_CLASS}->getByName(Ljava/lang/String;)Ljava/net/InetAddress;",
    ),
    wrapper(
        "Landroid/content/SharedPreferences\$Editor;->remove(Ljava/lang/String;)Landroid/content/SharedPreferences\$Editor;",
        "${SPOTIFY_GUARDS_CLASS}->remove(Landroid/content/SharedPreferences\$Editor;Ljava/lang/String;)Landroid/content/SharedPreferences\$Editor;",
    ),
).toMap()

private val SCREENSHOT_WRAPPERS: Map<String, WrapperSpec> = listOf(
    // Pref-gated screenshot restriction bypass wrappers.
    wrapper(
        "Landroid/view/Window;->setFlags(II)V",
        "${SPOTIFY_GUARDS_CLASS}->setFlags(Landroid/view/Window;II)V",
    ),
    wrapper(
        "Landroid/view/Window;->addFlags(I)V",
        "${SPOTIFY_GUARDS_CLASS}->addFlags(Landroid/view/Window;I)V",
    ),
    wrapper(
        "Landroid/view/SurfaceView;->setSecure(Z)V",
        "${SPOTIFY_GUARDS_CLASS}->setSecure(Landroid/view/SurfaceView;Z)V",
    ),
).toMap()

private val WEB_PLAYER_WRAPPERS: Map<String, WrapperSpec> = listOf(
    // Keeps volume local while the Web Player device-ID spoof is enabled.
    wrapper(
        "Landroid/media/session/MediaSession;->setPlaybackToRemote(Landroid/media/VolumeProvider;)V",
        "${SPOTIFY_GUARDS_CLASS}->setPlaybackToRemote(Landroid/media/session/MediaSession;Landroid/media/VolumeProvider;)V",
    ),
).toMap()

private val REWRITABLE_OPCODES = setOf(
    Opcode.INVOKE_VIRTUAL,
    Opcode.INVOKE_VIRTUAL_RANGE,
    Opcode.INVOKE_INTERFACE,
    Opcode.INVOKE_INTERFACE_RANGE,
    Opcode.INVOKE_STATIC,
    Opcode.INVOKE_STATIC_RANGE,
    Opcode.INVOKE_DIRECT,
    Opcode.INVOKE_DIRECT_RANGE,
)

private val CONSTRUCTOR_SUBCLASSES = mapOf(
    "Landroid/graphics/drawable/ColorDrawable;" to SPOTIFY_COLOR_DRAWABLE_CLASS,
    "Landroid/graphics/PorterDuffColorFilter;" to SPOTIFY_PORTER_DUFF_CLASS,
)

private val SUPPORTED_CONSTRUCTOR_DESCRIPTORS = mapOf(
    "Landroid/graphics/drawable/ColorDrawable;" to setOf("()V", "(I)V"),
    "Landroid/graphics/PorterDuffColorFilter;" to setOf("(ILandroid/graphics/PorterDuff\$Mode;)V"),
)

private val CARD_CONSTRUCTOR_HOOKS = mapOf(
    MATERIAL_CARD_VIEW_CLASS to "${SPOTIFY_ROUNDY_CLASS}->afterMaterialCardInit(Landroid/view/View;)V",
    ENCORE_CARD_CLASS to "${SPOTIFY_ROUNDY_CLASS}->afterEncoreCardInit(Landroid/view/View;)V",
)

private val spotifyPlaybackPermissionsPatch = resourcePatch {
    execute {
        document("AndroidManifest.xml").use { doc ->
            val manifest = doc.documentElement
            val applications = doc.getElementsByTagName("application")
            val application = if (applications.length > 0) applications.item(0) as? Element else null
            val declared = HashSet<String>()
            val existing = doc.getElementsByTagName("uses-permission")
            for (index in 0 until existing.length) {
                val node = existing.item(index) as? Element ?: continue
                val name = node.getAttributeNS(ANDROID_NS, "name")
                    .ifEmpty { node.getAttribute("android:name") }
                if (name.isNotEmpty()) declared.add(name)
            }
            for (permission in SPOTIFY_PLAYBACK_PERMISSIONS) {
                if (permission in declared) continue
                val permissionEl = doc.createElement("uses-permission")
                permissionEl.setAttribute("android:name", permission)
                if (application != null) {
                    manifest.insertBefore(permissionEl, application)
                } else {
                    manifest.appendChild(permissionEl)
                }
            }
            if (application != null) {
                application.setAttributeNS(ANDROID_NS, "android:largeHeap", "true")
                application.setAttributeNS(ANDROID_NS, "android:hardwareAccelerated", "true")
                val services = doc.getElementsByTagName("service")
                var serviceDeclared = false
                for (index in 0 until services.length) {
                    val node = services.item(index) as? Element ?: continue
                    val name = node.getAttributeNS(ANDROID_NS, "name")
                        .ifEmpty { node.getAttribute("android:name") }
                    if (name == SPOTIFY_PLAYBACK_SERVICE_CLASS) {
                        serviceDeclared = true
                        break
                    }
                }
                if (!serviceDeclared) {
                    val serviceEl = doc.createElement("service")
                    serviceEl.setAttribute("android:name", SPOTIFY_PLAYBACK_SERVICE_CLASS)
                    serviceEl.setAttribute("android:exported", "false")
                    serviceEl.setAttribute("android:foregroundServiceType", "mediaPlayback")
                    application.appendChild(serviceEl)
                }
            }
        }
    }
}

@Suppress("unused")
val spotifyRuntimePatch = bytecodePatch(
    name = "Spotify Runtime",
    description = "REQUIRED and forced selected in Morphe Manager (cannot be deselected). Shared Spotify 9.2.14.22 runtime bootstrap: registers lifecycle callbacks, initializes Monet colors, handles Web Player startup and volume keys, injects playback wake/Wi-Fi/foreground-service permissions and manifest service, and loads the injected Spotify helper classes. All Spotify mods require this patch to work.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_SPOTIFY)
    category("Spotify")

    availability { _, _ -> PatchAvailability.REQUIRED }

    dependsOn(spotifyPlaybackPermissionsPatch)
    extendWith("extensions/spotify.mpe")

    execute {
        injectSpotifyBootstrap()
    }
}

@Suppress("unused")
val spotifyMonetPatch = bytecodePatch(
    name = "Spotify Monet Theme",
    description = "Applies wallpaper-based Monet colors to Spotify 9.2.14.22 via direct callsite wrappers, ColorDrawable/PorterDuffColorFilter subclass rewrites, and View attach hooks.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_SPOTIFY)
    category("Spotify")
    dependsOn(spotifyRuntimePatch)

    execute {
        applyCallsiteRewrites(MONET_WRAPPERS)
        rewriteConstructors()
        injectViewAttachHook("${SPOTIFY_MONET_CLASS}->onViewAttached(${VIEW_DESCRIPTOR})V")
    }
}

@Suppress("unused")
val spotifyRoundyPatch = bytecodePatch(
    name = "Spotify RoundyUI",
    description = "Rounds Spotify 9.2.14.22 cards, artwork, outlines, bottom sheets, and custom-drawn shapes via direct callsite wrappers, constructor hooks, and View attach hooks.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_SPOTIFY)
    category("Spotify")
    dependsOn(spotifyRuntimePatch)

    execute {
        applyCallsiteRewrites(ROUNDY_WRAPPERS)
        injectCardConstructorHooks()
        injectViewAttachHook("${SPOTIFY_ROUNDY_CLASS}->onViewAttached(${VIEW_DESCRIPTOR})V")
        injectBottomSheetHook()
    }
}

@Suppress("unused")
val spotifyAdBlockPatch = bytecodePatch(
    name = "Spotify AdBlock",
    description = "Blocks Spotify 9.2.14.22 ad and tracking HTTP requests in NativeHttpConnection.send.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_SPOTIFY)
    category("Spotify")
    dependsOn(spotifyRuntimePatch)

    execute {
        injectNativeHttpHook("processAdBlock", returnsBoolean = true)
    }
}

@Suppress("unused")
val spotifyWebPlayerPatch = bytecodePatch(
    name = "Spotify Web Player",
    description = "Enables Spotify 9.2.14.22 Web Player device-ID spoofing in HTTP requests, keeps playback volume local, automatically opens the WebView login at startup, persists/restores per-origin WebView login cookies across app restarts, enables Google password autofill in the Activity-context login/popup WebViews (including fullscreen focus for Spotify and Google login hosts), clears all saved WebView login data automatically when Spotify logs out, and keeps WebView playback alive across app/system switches with a media foreground service, wake/Wi-Fi locks, visibility-proof/detach-suppressing WebView subclass, JS visibility/focus/blur spoofing, active-playback/progress-based media unmute/volume forcing and Web Audio context resume, system/network/audio hooks, config-change/host-handoff/detached host-destroy WebView preservation, and renderer recovery.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_SPOTIFY)
    category("Spotify")
    dependsOn(spotifyRuntimePatch)

    execute {
        applyCallsiteRewrites(WEB_PLAYER_WRAPPERS)
        injectApplicationCall("${SPOTIFY_RUNTIME_CLASS}->enableWebPlayer()V", includeContext = false)
        injectNativeHttpHook("processWebPlayback", returnsBoolean = false)
        injectNativeLogoutHook()
    }
}

@Suppress("unused")
val spotifyNetworkLoggerPatch = bytecodePatch(
    name = "Spotify Network Logger",
    description = "Logs Spotify 9.2.14.22 HTTP requests from NativeHttpConnection.send.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_SPOTIFY)
    category("Spotify")
    dependsOn(spotifyRuntimePatch)

    execute {
        injectNativeHttpHook("processNetworkLogger", returnsBoolean = false)
    }
}

@Suppress("unused")
val spotifyScreenshotPatch = bytecodePatch(
    name = "Spotify Screenshot Restriction Bypass",
    description = "Removes FLAG_SECURE and secure SurfaceView protection from Spotify 9.2.14.22 so screenshots and screen recordings work.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_SPOTIFY)
    category("Spotify")
    dependsOn(spotifyRuntimePatch)

    execute {
        applyCallsiteRewrites(SCREENSHOT_WRAPPERS)
    }
}

private fun isPatchableClassType(type: String): Boolean {
    return !type.startsWith(SPOTIFY_EXT_CLASS_PREFIX) && !type.startsWith(WEB_APP_CLASS_PREFIX)
}

private fun methodDescriptor(reference: MethodReference): String {
    return reference.parameterTypes.joinToString(prefix = "(", postfix = ")") { it.toString() } +
        reference.returnType
}

internal fun sameMethodSignature(first: Method, second: Method): Boolean {
    if (first.name != second.name || first.returnType != second.returnType) return false
    val firstParams = first.parameterTypes
    val secondParams = second.parameterTypes
    if (firstParams.size != secondParams.size) return false
    for (index in firstParams.indices) {
        if (firstParams[index].toString() != secondParams[index].toString()) return false
    }
    return true
}

internal fun MutableClass.mutableMethodFor(original: Method): MutableMethod? {
    return methods.firstOrNull { sameMethodSignature(it, original) }
}

private fun isRangeInvoke(opcode: Opcode): Boolean {
    return opcode == Opcode.INVOKE_VIRTUAL_RANGE ||
        opcode == Opcode.INVOKE_DIRECT_RANGE ||
        opcode == Opcode.INVOKE_STATIC_RANGE ||
        opcode == Opcode.INVOKE_INTERFACE_RANGE
}

private fun registerListText(instruction: Instruction): String {
    return when (instruction) {
        is FiveRegisterInstruction -> {
            val count = instruction.registerCount
            val registers = when (count) {
                0 -> emptyList()
                1 -> listOf(instruction.registerC)
                2 -> listOf(instruction.registerC, instruction.registerD)
                3 -> listOf(instruction.registerC, instruction.registerD, instruction.registerE)
                4 -> listOf(instruction.registerC, instruction.registerD, instruction.registerE, instruction.registerF)
                5 -> listOf(
                    instruction.registerC,
                    instruction.registerD,
                    instruction.registerE,
                    instruction.registerF,
                    instruction.registerG,
                )
                else -> throw PatchException("Unsupported register count $count")
            }
            "{${registers.joinToString(", ") { "v$it" }}}"
        }

        is RegisterRangeInstruction -> {
            val start = instruction.startRegister
            val count = instruction.registerCount.coerceAtLeast(1)
            "{v$start .. v${start + count - 1}}"
        }

        else -> throw PatchException("Unsupported invoke instruction: ${instruction.opcode}")
    }
}

private fun firstRegister(instruction: Instruction): Int? {
    return when (instruction) {
        is FiveRegisterInstruction -> if (instruction.registerCount > 0) instruction.registerC else null
        is RegisterRangeInstruction -> if (instruction.registerCount > 0) instruction.startRegister else null
        else -> null
    }
}

private fun staticInvokeText(registers: List<Int>, target: String): String {
    if (registers.isEmpty()) return "invoke-static {}, $target"
    val needsRange = registers.size > 5 || registers.any { it > 15 }
    val contiguous = registers.zipWithNext().all { (first, second) -> second == first + 1 }
    if (needsRange && !contiguous) {
        throw PatchException("Non-contiguous registers for static invoke: $registers -> $target")
    }
    return if (needsRange) {
        "invoke-static/range {v${registers.first()} .. v${registers.last()}}, $target"
    } else {
        "invoke-static {${registers.joinToString(", ") { "v$it" }}}, $target"
    }
}

private data class InstructionReplacement(
    val index: Int,
    val smali: String,
)

private data class MethodReplacements(
    val method: Method,
    val replacements: List<InstructionReplacement>,
)

private data class MethodInsertions(
    val method: Method,
    val insertions: List<InstructionReplacement>,
)

private data class ConstructorCandidate(
    val invokeIndex: Int,
    val definingClass: String,
    val descriptor: String,
    val receiver: Int,
    val isRange: Boolean,
)

private fun BytecodePatchContext.applyInstructionReplacements(
    classDef: ClassDef,
    pending: List<MethodReplacements>,
) {
    val mutableClass = mutableClassDefBy(classDef)
    for ((originalMethod, replacements) in pending) {
        val method = mutableClass.mutableMethodFor(originalMethod) ?: continue
        for ((index, smali) in replacements) {
            method.replaceInstruction(index, smali)
        }
    }
}

private fun buildWrapperLookup(wrappers: Map<String, WrapperSpec>): Map<String, Map<String, WrapperSpec>> {
    val result = HashMap<String, MutableMap<String, WrapperSpec>>()
    for ((key, spec) in wrappers) {
        val separator = key.indexOf("->")
        if (separator <= 0) continue
        val definingClass = key.substring(0, separator)
        val methodPart = key.substring(separator + 2)
        result.getOrPut(definingClass) { HashMap() }[methodPart] = spec
    }
    return result
}

private fun BytecodePatchContext.applyCallsiteRewrites(wrappers: Map<String, WrapperSpec>) {
    if (wrappers.isEmpty()) return
    val wrappersByDefiningClass = buildWrapperLookup(wrappers)

    classDefForEach { classDef ->
        if (!isPatchableClassType(classDef.type)) return@classDefForEach
        var pending: MutableList<MethodReplacements>? = null

        for (method in classDef.methods) {
            val instructions = method.instructionsOrNull ?: continue
            var replacements: MutableList<InstructionReplacement>? = null
            for ((index, instruction) in instructions.withIndex()) {
                if (instruction.opcode !in REWRITABLE_OPCODES) continue
                val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference ?: continue
                val candidates = wrappersByDefiningClass[reference.definingClass] ?: continue
                val spec = candidates["${reference.name}${methodDescriptor(reference)}"] ?: continue
                if (isDirectInvoke(instruction.opcode) && !spec.allowDirect) continue
                val opcode = if (isRangeInvoke(instruction.opcode)) "invoke-static/range" else "invoke-static"
                val replacement = "$opcode ${registerListText(instruction)}, ${spec.wrapperReference}"
                val list = replacements ?: ArrayList<InstructionReplacement>().also { replacements = it }
                list.add(InstructionReplacement(index, replacement))
            }
            val methodReplacements = replacements ?: continue
            val classPending = pending ?: ArrayList<MethodReplacements>().also { pending = it }
            classPending.add(MethodReplacements(method, methodReplacements))
        }

        pending?.let { applyInstructionReplacements(classDef, it) }
    }
}

internal fun BytecodePatchContext.applyAntiDetectionCallsiteRewrites() {
    applyCallsiteRewrites(ANTI_DETECTION_WRAPPERS)
}

private fun isDirectInvoke(opcode: Opcode): Boolean {
    return opcode == Opcode.INVOKE_DIRECT || opcode == Opcode.INVOKE_DIRECT_RANGE
}

private fun BytecodePatchContext.rewriteConstructors() {
    classDefForEach { classDef ->
        if (!isPatchableClassType(classDef.type)) return@classDefForEach
        var pending: MutableList<MethodReplacements>? = null

        for (method in classDef.methods) {
            val instructions = method.instructionsOrNull ?: continue
            var candidates: MutableList<ConstructorCandidate>? = null
            for ((index, instruction) in instructions.withIndex()) {
                if (!isDirectInvoke(instruction.opcode)) continue
                val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference ?: continue
                if (reference.name != "<init>") continue
                val definingClass = reference.definingClass
                if (definingClass !in CONSTRUCTOR_SUBCLASSES) continue
                val descriptor = methodDescriptor(reference)
                if (descriptor !in SUPPORTED_CONSTRUCTOR_DESCRIPTORS[definingClass].orEmpty()) {
                    continue
                }
                val receiver = firstRegister(instruction) ?: continue
                val candidate = ConstructorCandidate(
                    invokeIndex = index,
                    definingClass = definingClass,
                    descriptor = descriptor,
                    receiver = receiver,
                    isRange = isRangeInvoke(instruction.opcode),
                )
                val list = candidates ?: ArrayList<ConstructorCandidate>().also { candidates = it }
                list.add(candidate)
            }
            val methodCandidates = candidates ?: continue

            // Only matching methods are materialized, so methods without these constructors
            // never copy their instructions into builder objects.
            val instructionSnapshot = instructions.toList()
            val replacements = ArrayList<InstructionReplacement>(methodCandidates.size * 2)
            for (candidate in methodCandidates) {
                val newInstanceIndex = findMatchingNewInstance(
                    instructions = instructionSnapshot,
                    invokeIndex = candidate.invokeIndex,
                    receiver = candidate.receiver,
                    expectedType = candidate.definingClass,
                ) ?: continue
                val subclass = CONSTRUCTOR_SUBCLASSES.getValue(candidate.definingClass)
                val invokeOpcode = if (candidate.isRange) "invoke-direct/range" else "invoke-direct"
                val invokeInstruction = instructionSnapshot[candidate.invokeIndex]
                replacements.add(
                    InstructionReplacement(newInstanceIndex, "new-instance v${candidate.receiver}, $subclass")
                )
                replacements.add(
                    InstructionReplacement(
                        candidate.invokeIndex,
                        "$invokeOpcode ${registerListText(invokeInstruction)}, $subclass-><init>${candidate.descriptor}",
                    )
                )
            }
            if (replacements.isEmpty()) continue
            val classPending = pending ?: ArrayList<MethodReplacements>().also { pending = it }
            classPending.add(MethodReplacements(method, replacements))
        }

        pending?.let { applyInstructionReplacements(classDef, it) }
    }
}

private fun findMatchingNewInstance(
    instructions: List<Instruction>,
    invokeIndex: Int,
    receiver: Int,
    expectedType: String,
): Int? {
    for (index in invokeIndex - 1 downTo 0) {
        val candidate = instructions[index]
        if (candidate.opcode != Opcode.NEW_INSTANCE) continue
        val destination = (candidate as? OneRegisterInstruction)?.registerA ?: continue
        if (destination != receiver) continue
        val type = ((candidate as? ReferenceInstruction)?.reference as? TypeReference)?.type ?: return null
        return if (type == expectedType) index else null
    }
    return null
}

private fun BytecodePatchContext.injectCardConstructorHooks() {
    classDefForEach { classDef ->
        if (!isPatchableClassType(classDef.type)) return@classDefForEach
        var pending: MutableList<MethodInsertions>? = null

        for (method in classDef.methods) {
            val instructions = method.instructionsOrNull ?: continue
            var insertions: MutableList<InstructionReplacement>? = null
            for ((index, instruction) in instructions.withIndex()) {
                if (!isDirectInvoke(instruction.opcode)) continue
                val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference ?: continue
                if (reference.name != "<init>") continue
                val hook = CARD_CONSTRUCTOR_HOOKS[reference.definingClass] ?: continue
                val receiver = firstRegister(instruction) ?: continue
                val list = insertions ?: ArrayList<InstructionReplacement>().also { insertions = it }
                list.add(InstructionReplacement(index + 1, staticInvokeText(listOf(receiver), hook)))
            }
            val methodInsertions = insertions ?: continue
            methodInsertions.sortByDescending { it.index }
            val classPending = pending ?: ArrayList<MethodInsertions>().also { pending = it }
            classPending.add(MethodInsertions(method, methodInsertions))
        }

        val classPending = pending ?: return@classDefForEach
        val mutableClass = mutableClassDefBy(classDef)
        for ((originalMethod, insertions) in classPending) {
            val method = mutableClass.mutableMethodFor(originalMethod) ?: continue
            for ((index, smali) in insertions) {
                method.addInstructions(index, smali)
            }
        }
    }
}

private fun BytecodePatchContext.injectSpotifyBootstrap() {
    injectApplicationCall(
        target = "${SPOTIFY_RUNTIME_CLASS}->init(${CONTEXT_DESCRIPTOR})V",
        includeContext = true,
    )
}

internal fun BytecodePatchContext.injectApplicationCall(
    target: String,
    includeContext: Boolean,
) {
    val bootstrap = findMethodInHierarchy(
        startType = SPOTIFY_APPLICATION_CLASS,
        name = "attachBaseContext",
        params = listOf(CONTEXT_DESCRIPTOR),
    )?.let { it to "attachBaseContext" } ?: findMethodInHierarchy(
        startType = SPOTIFY_APPLICATION_CLASS,
        name = "onCreate",
        params = emptyList(),
    )?.let { it to "onCreate" } ?: throw PatchException(
        "Could not find Spotify Application attachBaseContext(Context) or onCreate()"
    )

    val method = bootstrap.first
    val methodName = bootstrap.second
    if (methodContainsInvoke(method, target)) return
    val insertIndex = findAfterSuperCall(method, methodName) ?: 0
    val registers = parameterRegisters(method)
    val args = if (includeContext) {
        if (registers.isEmpty()) {
            throw PatchException("Could not locate Application instance register in $methodName()")
        }
        listOf(registers[0])
    } else {
        emptyList()
    }
    method.addInstructions(insertIndex, staticInvokeText(args, target))
}

private fun methodContainsInvoke(method: Method, target: String): Boolean {
    val separator = target.indexOf("->")
    if (separator <= 0) return false
    val definingClass = target.substring(0, separator)
    val name = target.substring(separator + 2).substringBefore("(")
    val instructions = method.instructionsOrNull ?: return false
    return instructions.any { instruction ->
        val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
        reference?.definingClass == definingClass && reference.name == name
    }
}

private fun methodSignatureMatches(
    method: Method,
    name: String,
    returnType: String,
    params: List<String>,
): Boolean {
    if (method.name != name || method.returnType != returnType) return false
    val parameterTypes = method.parameterTypes
    if (parameterTypes.size != params.size) return false
    for (index in params.indices) {
        if (parameterTypes[index].toString() != params[index]) return false
    }
    return true
}

private fun BytecodePatchContext.findMethodInHierarchy(
    startType: String,
    name: String,
    params: List<String>,
): MutableMethod? {
    var currentType: String? = startType
    val visited = mutableSetOf<String>()
    while (currentType != null && currentType !in visited) {
        visited.add(currentType)
        if (currentType == "Landroid/app/Application;" || currentType == "Ljava/lang/Object;") {
            return null
        }
        val classDef = classDefByOrNull(currentType) ?: return null
        val match = classDef.methods.firstOrNull { method ->
            methodSignatureMatches(method, name, "V", params)
        }
        if (match != null) {
            val mutableClass = mutableClassDefBy(classDef)
            return mutableClass.mutableMethodFor(match)
        }
        currentType = classDef.superclass
    }
    return null
}

private fun findAfterSuperCall(method: Method, methodName: String): Int? {
    val instructions = method.instructionsOrNull ?: return null
    for ((index, instruction) in instructions.withIndex()) {
        if (instruction.opcode != Opcode.INVOKE_SUPER && instruction.opcode != Opcode.INVOKE_SUPER_RANGE) {
            continue
        }
        val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
        if (reference?.name == methodName) return index + 1
    }
    return null
}

private fun parameterRegisters(method: Method): IntArray {
    val implementation = method.implementation ?: return IntArray(0)
    val isStatic = (method.accessFlags and 0x8) != 0
    val widths = mutableListOf<Int>()
    if (!isStatic) widths.add(1)
    for (parameter in method.parameterTypes) {
        val type = parameter.toString()
        widths.add(if (type == "J" || type == "D") 2 else 1)
    }
    val totalParameterWords = widths.sum()
    var register = implementation.registerCount - totalParameterWords
    val result = IntArray(widths.size)
    for (index in widths.indices) {
        result[index] = register
        register += widths[index]
    }
    return result
}

private fun BytecodePatchContext.injectViewAttachHook(hookReference: String) {
    classDefForEach { classDef ->
        if (!isPatchableClassType(classDef.type)) return@classDefForEach
        val original = classDef.methods.firstOrNull { method ->
            method.name == "onAttachedToWindow" &&
                method.returnType == "V" &&
                method.parameterTypes.isEmpty() &&
                method.instructionsOrNull != null
        } ?: return@classDefForEach
        if (!isViewClass(classDef.type)) return@classDefForEach
        val registers = parameterRegisters(original)
        if (registers.isEmpty()) return@classDefForEach
        val mutableClass = mutableClassDefBy(classDef)
        val method = mutableClass.mutableMethodFor(original) ?: return@classDefForEach
        method.addInstructions(0, staticInvokeText(listOf(registers[0]), hookReference))
    }
}

private fun BytecodePatchContext.isViewClass(type: String): Boolean {
    var current: String? = type
    val visited = mutableSetOf<String>()
    while (current != null && visited.add(current)) {
        if (current == VIEW_DESCRIPTOR) return true
        if (current == "Ljava/lang/Object;" ||
            current == "Landroid/app/Dialog;" ||
            current == "Landroid/app/Activity;" ||
            current == "Landroid/app/Service;" ||
            current == "Landroid/content/Context;"
        ) {
            return false
        }
        if (current.startsWith("Landroid/view/") ||
            current.startsWith("Landroid/widget/") ||
            current.startsWith("Landroid/webkit/")
        ) {
            return true
        }
        val classDef = classDefByOrNull(current) ?: return false
        current = classDef.superclass
    }
    return false
}

private fun BytecodePatchContext.injectBottomSheetHook() {
    val classDef = classDefByOrNull("Lcom/google/android/material/bottomsheet/BottomSheetBehavior;") ?: return
    val params = listOf(
        "Landroidx/coordinatorlayout/widget/CoordinatorLayout;",
        VIEW_DESCRIPTOR,
        "I",
    )
    val original = classDef.methods.firstOrNull { method ->
        methodSignatureMatches(method, "h", "Z", params) &&
            method.instructionsOrNull != null
    } ?: return
    val registers = parameterRegisters(original)
    if (registers.size < 3) return
    val mutableClass = mutableClassDefBy(classDef)
    val method = mutableClass.mutableMethodFor(original) ?: return
    val target = "${SPOTIFY_ROUNDY_CLASS}->afterBottomSheetChild(Ljava/lang/Object;Ljava/lang/Object;${VIEW_DESCRIPTOR})V"
    method.addInstructions(0, staticInvokeText(listOf(registers[0], registers[1], registers[2]), target))
}

private fun BytecodePatchContext.injectNativeLogoutHook() {
    injectMethodEntryHook(
        className = SPOTIFY_LOGOUT_SERVICE_CLASS,
        methodName = "c",
        returnType = "V",
        params = listOf("Lp/i49;", "I"),
        target = "${SPOTIFY_WEB_DIALOG_CLASS}->onNativeLogout()V",
    )
}

private fun BytecodePatchContext.injectMethodEntryHook(
    className: String,
    methodName: String,
    returnType: String,
    params: List<String>,
    target: String,
) {
    val classDef = classDefByOrNull(className) ?: throw PatchException(
        "Could not find Spotify logout service class $className; " +
            "rediscover it and update SPOTIFY_LOGOUT_SERVICE_CLASS"
    )
    val original = classDef.methods.firstOrNull { method ->
        methodSignatureMatches(method, methodName, returnType, params) &&
            method.instructionsOrNull != null
    } ?: throw PatchException(
        "Could not find Spotify logout service method " +
            "$className->$methodName(${params.joinToString("")})$returnType"
    )
    if (methodContainsInvoke(original, target)) return
    val mutableClass = mutableClassDefBy(classDef)
    val method = mutableClass.mutableMethodFor(original) ?: throw PatchException(
        "Could not rewrite Spotify logout service method $className->$methodName"
    )
    method.addInstructions(0, staticInvokeText(emptyList(), target))
}

private fun BytecodePatchContext.injectNativeHttpHook(
    methodName: String,
    returnsBoolean: Boolean,
) {
    val classDef = classDefByOrNull("Lcom/spotify/core/http/NativeHttpConnection;") ?: return
    val params = listOf(
        "Lcom/spotify/core/http/HttpRequest;",
        "Lcom/spotify/core/http/HttpOptions;",
    )
    val original = classDef.methods.firstOrNull { method ->
        methodSignatureMatches(method, "send", "V", params) &&
            method.instructionsOrNull != null
    } ?: return
    val originalInstructions = original.instructionsOrNull ?: return
    val alreadyHooked = originalInstructions.any { instruction ->
        val reference = (instruction as? ReferenceInstruction)?.reference as? MethodReference
        reference?.definingClass == SPOTIFY_HTTP_CLASS && reference.name == methodName
    }
    if (alreadyHooked) return
    val registers = parameterRegisters(original)
    if (registers.size < 3) return
    val mutableClass = mutableClassDefBy(classDef)
    val method = mutableClass.mutableMethodFor(original) ?: return
    val returnType = if (returnsBoolean) "Z" else "V"
    val target = "${SPOTIFY_HTTP_CLASS}->$methodName(Ljava/lang/Object;Ljava/lang/Object;)$returnType"
    val call = staticInvokeText(listOf(registers[1], registers[2]), target)
    val snippet = if (returnsBoolean) {
        """
            $call
            move-result v0
            if-eqz v0, :morphe_http_continue
            return-void
            :morphe_http_continue
        """.trimIndent()
    } else {
        call
    }
    method.addInstructions(0, snippet)
}
