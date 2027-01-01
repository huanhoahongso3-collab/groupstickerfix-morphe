package dhp.tpl.groupstickerfix.morphe

import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.booleanOption
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.patch.resourcePatch
import app.morphe.patcher.patch.stringsOption
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import org.w3c.dom.Element
import java.io.File

private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
private val SUPPORTED_ABIS = listOf("arm64-v8a", "armeabi-v7a")
private val PACKAGE_NAME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z0-9_]+)+$")

@Volatile
private var targetApplicationClass: String? = null

private fun parseModulePackages(rawEntries: List<String>?): List<String> =
    rawEntries.orEmpty()
        .flatMap { it.split(Regex("[,;\\s]+")) }
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

private val customModulePackagesOption = stringsOption(
    key = "modulePackages",
    default = null,
    title = "Xposed module packages",
    description = "Package names of installed LSPosed/Xposed modules to load via Pine. Add multiple entries or separate with commas/newlines (e.g. dhp.tpl.spotify.webview, dhp.tpl.groupstickerfix).",
    required = true,
) { list ->
    val parsed = parseModulePackages(list)
    parsed.isNotEmpty() && parsed.all { PACKAGE_NAME_REGEX.matches(it) }
}

private val customStealthModeOption = booleanOption(
    key = "stealthMode",
    default = false,
    title = "Stealth mode (Pine anti-checks)",
    description = "Enable PineConfig.antiChecks and suppress loader logcat output. Recommended for apps with root/hook detection such as Spotify.",
)

private val pineExtensionPatch = bytecodePatch {
    extendWith("extensions/extension.mpe")
}

private val pineNativeLibResourcePatch = resourcePatch {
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

private fun createModuleResourcePatch(resolveModulePackages: () -> List<String>) = resourcePatch {
    dependsOn(pineNativeLibResourcePatch)

    execute {
        val modulePackages = resolveModulePackages()
        if (modulePackages.isEmpty()) {
            return@execute
        }

        document("AndroidManifest.xml").use { doc ->
            val manifest = doc.documentElement

            // Add <queries><package android:name="<modulePackage>" /></queries>
            // so Android 11+ (API 30+) allows checking whether each module APK is installed.
            val queriesNodes = manifest.getElementsByTagName("queries")
            val queriesEl: Element = if (queriesNodes.length > 0) {
                queriesNodes.item(0) as Element
            } else {
                doc.createElement("queries").also { manifest.appendChild(it) }
            }

            val existing = mutableSetOf<String>()
            val pkgNodes = queriesEl.getElementsByTagName("package")
            for (i in 0 until pkgNodes.length) {
                val node = pkgNodes.item(i) as? Element ?: continue
                val declared = node.getAttributeNS(ANDROID_NS, "name")
                    .ifEmpty { node.getAttribute("android:name") }
                if (declared.isNotEmpty()) {
                    existing.add(declared)
                }
            }

            for (modulePackage in modulePackages) {
                if (existing.add(modulePackage)) {
                    val pkgEl = doc.createElement("package")
                    pkgEl.setAttribute("android:name", modulePackage)
                    queriesEl.appendChild(pkgEl)
                }
            }
        }
    }
}

private val groupStickerFixResourcePatch = createModuleResourcePatch {
    listOf(Constants.MODULE_PACKAGE)
}

private val customXposedModuleResourcePatch = createModuleResourcePatch {
    val parsed = parseModulePackages(customModulePackagesOption.value)
    if (parsed.isEmpty()) {
        throw PatchException("Option 'modulePackages' must specify at least one valid Xposed module package name.")
    }
    parsed
}

@Suppress("unused")
val groupStickerFixPatch = bytecodePatch(
    name = "GroupStickerFix (Non-Root Module Loader)",
    description = "Loads the installed GroupStickerFix Xposed module (dhp.tpl.groupstickerfix) into non-root Facebook, Messenger, Instagram, or Zalo using Pine. Works with any app version supported by DexKit.",
    default = true
) {
    compatibleWith(
        Constants.COMPATIBILITY_FACEBOOK,
        Constants.COMPATIBILITY_MESSENGER,
        Constants.COMPATIBILITY_INSTAGRAM,
        Constants.COMPATIBILITY_ZALO,
    )

    dependsOn(groupStickerFixResourcePatch, pineExtensionPatch)

    execute {
        injectModuleLoader(loaderMethod = "init")
    }
}

@Suppress("unused")
val customXposedModuleLoaderPatch = bytecodePatch(
    name = "Custom Xposed Module Loader (Pine)",
    description = "Universal non-root Pine loader for any app and any version (Spotify, Zalo, Facebook, Messenger, Instagram, etc.) without relying on native app patches. Loads one or more installed LSPosed/Xposed modules specified by package name.",
    default = false
) {
    dependsOn(customXposedModuleResourcePatch, pineExtensionPatch)

    customModulePackagesOption()
    customStealthModeOption()

    execute {
        val packages = parseModulePackages(customModulePackagesOption.value)
        if (packages.isEmpty() || packages.any { !PACKAGE_NAME_REGEX.matches(it) }) {
            throw PatchException(
                "Invalid 'modulePackages' value. Provide one or more valid Android package names (e.g. dhp.tpl.spotify.webview)."
            )
        }
        val stealth = customStealthModeOption.value ?: false
        val spec = packages.joinToString(",")

        val loaderClass = mutableClassDefBy(Constants.LOADER_CLASS)
        val packagesGetter = loaderClass.methods.firstOrNull { method ->
            method.name == "getCustomModulePackages" &&
                method.parameterTypes.isEmpty() &&
                method.returnType == "Ljava/lang/String;"
        } ?: throw PatchException("Could not find GroupStickerFixLoader.getCustomModulePackages()")
        packagesGetter.addInstructions(
            0,
            """
                const-string v0, "$spec"
                return-object v0
            """.trimIndent()
        )

        val stealthGetter = loaderClass.methods.firstOrNull { method ->
            method.name == "isCustomStealth" &&
                method.parameterTypes.isEmpty() &&
                method.returnType == "Z"
        } ?: throw PatchException("Could not find GroupStickerFixLoader.isCustomStealth()")
        stealthGetter.addInstructions(
            0,
            """
                const/4 v0, ${if (stealth) "0x1" else "0x0"}
                return v0
            """.trimIndent()
        )

        injectModuleLoader(loaderMethod = "initCustom")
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
