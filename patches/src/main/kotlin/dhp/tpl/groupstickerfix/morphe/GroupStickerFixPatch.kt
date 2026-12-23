package dhp.tpl.groupstickerfix.morphe

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import org.w3c.dom.Element
import java.io.File

private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
private val SUPPORTED_ABIS = listOf("arm64-v8a", "armeabi-v7a")

@Volatile
private var targetApplicationClass: String? = null

private fun createModuleResourcePatch(modulePackage: String) = resourcePatch {
    execute {
        document("AndroidManifest.xml").use { doc ->
            val manifest = doc.documentElement
            val pkg = manifest.getAttribute("package")

            val applications = doc.getElementsByTagName("application")
            if (applications.length == 0) {
                throw PatchException("AndroidManifest.xml has no <application> element")
            }
            val appEl = applications.item(0) as Element
            val rawName = appEl.getAttributeNS(ANDROID_NS, "name")
                .ifEmpty { appEl.getAttribute("android:name") }
            targetApplicationClass = when {
                rawName.isEmpty() -> null
                rawName.startsWith(".") -> "$pkg$rawName"
                rawName.contains(".") -> rawName
                else -> "$pkg.$rawName"
            }

            // Add <queries><package android:name="<modulePackage>" /></queries>
            // so Android 11+ (API 30+) allows checking whether the module APK is installed.
            val queriesNodes = manifest.getElementsByTagName("queries")
            val queriesEl: Element = if (queriesNodes.length > 0) {
                queriesNodes.item(0) as Element
            } else {
                doc.createElement("queries").also { manifest.appendChild(it) }
            }

            var alreadyDeclared = false
            val pkgNodes = queriesEl.getElementsByTagName("package")
            for (i in 0 until pkgNodes.length) {
                val node = pkgNodes.item(i) as? Element ?: continue
                val declared = node.getAttributeNS(ANDROID_NS, "name")
                    .ifEmpty { node.getAttribute("android:name") }
                if (declared == modulePackage) {
                    alreadyDeclared = true
                    break
                }
            }
            if (!alreadyDeclared) {
                val pkgEl = doc.createElement("package")
                pkgEl.setAttribute("android:name", modulePackage)
                queriesEl.appendChild(pkgEl)
            }
        }

        // Copy libpine.so into the APK's lib/<abi>/ directories.
        val libDir = get("lib", false)
        val targetAbis = if (libDir.exists() && libDir.isDirectory) {
            val present = libDir.listFiles()
                ?.filter { it.isDirectory && it.name in SUPPORTED_ABIS }
                ?.map { it.name }
                .orEmpty()
            if (present.isNotEmpty()) present else SUPPORTED_ABIS
        } else {
            SUPPORTED_ABIS
        }

        val cl = object {}.javaClass.classLoader
        for (abi in targetAbis) {
            val resourcePath = "lib/$abi/libpine.so"
            val input = cl.getResourceAsStream(resourcePath)
                ?: throw PatchException("Missing bundled native library resource: $resourcePath")
            val outFile = File(get("lib/$abi", false), "libpine.so")
            outFile.parentFile?.mkdirs()
            input.use { src ->
                outFile.outputStream().use { dst ->
                    src.copyTo(dst)
                }
            }
        }
    }
}

private val groupStickerFixResourcePatch = createModuleResourcePatch(Constants.MODULE_PACKAGE)
private val spotifyWebViewResourcePatch = createModuleResourcePatch(Constants.SPOTIFY_MODULE_PACKAGE)

@Suppress("unused")
val groupStickerFixPatch = bytecodePatch(
    name = "GroupStickerFix (Non-Root Module Loader)",
    description = "Loads the installed GroupStickerFix Xposed module (dhp.tpl.groupstickerfix) into non-root Messenger, Instagram, or Zalo using Pine. Works with any app version supported by DexKit.",
    default = true
) {
    compatibleWith(
        Constants.COMPATIBILITY_MESSENGER,
        Constants.COMPATIBILITY_INSTAGRAM,
        Constants.COMPATIBILITY_ZALO,
    )

    dependsOn(groupStickerFixResourcePatch)

    extendWith("extensions/extension.mpe")

    execute {
        injectModuleLoader(loaderMethod = "init")
    }
}

@Suppress("unused")
val spotifyWebViewPatch = bytecodePatch(
    name = "Spotify WebView (Non-Root Module Loader)",
    description = "Loads the installed Spotify WebView Xposed module (dhp.tpl.spotify.webview) into non-root Spotify using Pine with antiChecks enabled and silent logging.",
    default = true
) {
    compatibleWith(Constants.COMPATIBILITY_SPOTIFY)

    dependsOn(spotifyWebViewResourcePatch)
    dependsOn(spotifyAntiDetectionPatch)

    extendWith("extensions/extension.mpe")

    execute {
        injectModuleLoader(loaderMethod = "initSpotify")
    }
}

private fun BytecodePatchContext.injectModuleLoader(loaderMethod: String) {
    val appClassName = targetApplicationClass
        ?: throw PatchException("Target APK does not declare a custom Application class in AndroidManifest.xml")

    val appType = "L${appClassName.replace('.', '/')};"

    // Prefer attachBaseContext(Context) so the loader runs before Instrumentation.callApplicationOnCreate.
    val attachTarget = findMethodInHierarchy(
        startType = appType,
        name = "attachBaseContext",
        params = listOf("Landroid/content/Context;")
    )
    if (attachTarget != null) {
        val insertIndex = findAfterSuperCall(attachTarget, "attachBaseContext")
        attachTarget.addInstruction(
            insertIndex,
            "invoke-static {p1}, ${Constants.LOADER_CLASS}->$loaderMethod(Landroid/content/Context;)V"
        )
        return
    }

    // Fallback to onCreate()V if attachBaseContext is not overridden in the app's class hierarchy.
    val onCreateTarget = findMethodInHierarchy(
        startType = appType,
        name = "onCreate",
        params = emptyList()
    ) ?: throw PatchException(
        "Could not find attachBaseContext(Context) or onCreate() in hierarchy of $appClassName"
    )

    val insertIndex = findAfterSuperCall(onCreateTarget, "onCreate")
    onCreateTarget.addInstruction(
        insertIndex,
        "invoke-static {p0}, ${Constants.LOADER_CLASS}->$loaderMethod(Landroid/content/Context;)V"
    )
}

private fun BytecodePatchContext.findMethodInHierarchy(
    startType: String,
    name: String,
    params: List<String>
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
            method.name == name &&
                method.returnType == "V" &&
                method.parameterTypes.map { it.toString() } == params
        }
        if (match != null) {
            val mutableClass = mutableClassDefBy(currentType)
            return mutableClass.methods.first { method ->
                method.name == name &&
                    method.returnType == "V" &&
                    method.parameterTypes.map { it.toString() } == params
            }
        }
        currentType = classDef.superclass
    }
    return null
}

private fun findAfterSuperCall(method: MutableMethod, methodName: String): Int {
    val instructions = method.implementation?.instructions ?: return 0
    for ((index, instr) in instructions.withIndex()) {
        if (instr.opcode == Opcode.INVOKE_SUPER || instr.opcode == Opcode.INVOKE_SUPER_RANGE) {
            val ref = (instr as? ReferenceInstruction)?.reference as? MethodReference
            if (ref?.name == methodName) {
                return index + 1
            }
        }
    }
    return 0
}
