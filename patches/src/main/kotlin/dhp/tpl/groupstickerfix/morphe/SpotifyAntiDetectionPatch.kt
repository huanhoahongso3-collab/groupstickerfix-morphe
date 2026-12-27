package dhp.tpl.groupstickerfix.morphe

import app.morphe.patcher.StringComparisonType
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.instructionsOrNull
import app.morphe.patcher.patch.BytecodePatchContext
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.iface.ClassDef
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

private const val PLAY_STORE_PACKAGE = "com.android.vending"
private const val CONTEXT_TYPE = "Landroid/content/Context;"
private const val BOOLEAN_TYPE = "Ljava/lang/Boolean;"
private const val STRING_TYPE = "Ljava/lang/String;"
private const val BIOMETRIC_TYPE = "Lcom/ravelin/core/model/BiometricProperties;"

/** Matches colon-separated certificate digests such as the SHA-256 pinned by Spotify. */
private val COLON_HEX_DIGEST = Regex("^([0-9A-Fa-f]{2}:){15,}[0-9A-Fa-f]{2}$")

/**
 * Hides root, hooking, emulator, debugger, ADB, developer-option, install-source and
 * code-integrity detection from Spotify's Ravelin anti-fraud SDK, and makes the
 * app's own signing-certificate check treat a repackaged APK as the official build.
 *
 * Most checks funnel into Ravelin's DeviceProperties model and a few helper
 * classes. The patch neutralizes the helpers as well as the final model and uses
 * structural fingerprints instead of hardcoded obfuscated class names so it keeps
 * working across Spotify updates.
 */
@Suppress("unused")
val spotifyAntiDetectionPatch = bytecodePatch(
    name = "Spotify Anti-Detection (Root / Hook / Integrity Bypass)",
    description = "Bypasses Spotify/Ravelin root, Xposed/Pine hook, emulator, debugger, ADB, developer-option, code-integrity, install-source and app-signature checks, and guards Xposed class lookups, telemetry DNS, and preference clearing.",
    default = true
) {
    compatibleWith(Constants.COMPATIBILITY_SPOTIFY)
    category("Spotify")
    dependsOn(spotifyRuntimePatch)

    execute {
        applyAntiDetectionCallsiteRewrites()
        patchDeviceProperties()
        patchRootDetector()
        patchInstallSourceAndCodeIntegrity()
        patchIntegrityFeatureFlags()
        patchRootCheckerNative()
        patchAppSignatureChecks()
        patchAppSignatureTelemetry()
    }
}

private fun BytecodePatchContext.patchDeviceProperties() {
    val classDef = classDefByOrNull("Lcom/ravelin/core/model/DeviceProperties;")
        ?: requireClassContainingAll(
            "DeviceProperties(isEmulator=",
            "isHookedUp=",
            "isCodeIntegrityBreached="
        )

    val candidates = classDef.methods.mapNotNull { method ->
        if (method.name != "<init>" || method.instructionsOrNull == null) return@mapNotNull null
        val params = method.parameterTypes.map { it.toString() }
        val biometricIndex = params.indexOf(BIOMETRIC_TYPE)
        // Prefer the primary constructor (the one taking BiometricProperties) and,
        // within that group, the one with the fewest parameters (the synthetic
        // default/copy constructors add extra mask/marker parameters).
        val priority = if (biometricIndex > 0) 0 else if (params.contains(BOOLEAN_TYPE) && params.contains(STRING_TYPE)) 1 else return@mapNotNull null
        Triple(method, priority, biometricIndex)
    }
    val (originalConstructor, _, biometricIndex) = candidates.minWithOrNull(
        compareBy<Triple<Method, Int, Int>>({ it.second }, { it.first.parameterTypes.size })
    ) ?: throw PatchException("Could not find Ravelin DeviceProperties primary constructor")

    val paramTypes = originalConstructor.parameterTypes.map { it.toString() }
    val securityEnd = if (biometricIndex > 0) biometricIndex else paramTypes.size
    // installationSource is the String whose following parameter is
    // isSupportedOsVersion. In the current model it is the only String before
    // BiometricProperties.
    val sourceIndex = (0 until securityEnd).firstOrNull { paramTypes[it] == STRING_TYPE } ?: -1
    val supportedOsIndex = if (sourceIndex >= 0 && sourceIndex + 1 < paramTypes.size && paramTypes[sourceIndex + 1] == BOOLEAN_TYPE) {
        sourceIndex + 1
    } else {
        -1
    }

    val smali = StringBuilder()
    for (index in paramTypes.indices) {
        when (paramTypes[index]) {
            BOOLEAN_TYPE -> {
                // Force every boolean property benign (root, hook, emulator, debugger,
                // ADB, developer options, multi-user, advanced protection, ...), except
                // isSupportedOsVersion which must stay true.
                val value = if (index == supportedOsIndex) "TRUE" else "FALSE"
                smali.appendLine("sget-object p${index + 1}, Ljava/lang/Boolean;->$value:Ljava/lang/Boolean;")
            }
            STRING_TYPE -> {
                if (index == sourceIndex) {
                    smali.appendLine("const-string p${index + 1}, \"Google Play Store\"")
                }
            }
            // Leave BiometricProperties, numeric telemetry and markers untouched.
        }
    }

    if (smali.isNotEmpty()) {
        val mutableClass = mutableClassDefBy(classDef)
        val constructor = mutableClass.mutableMethodFor(originalConstructor)
            ?: throw PatchException("Could not find Ravelin DeviceProperties primary constructor")
        constructor.addInstructions(0, smali.toString().trimEnd())
    }
}

private fun BytecodePatchContext.patchRootDetector() {
    val classDef = requireClassContainingAll(
        "ROOT management application detected",
        "magisk"
    )
    val original = classDef.methods.firstOrNull { method ->
        method.name != "<init>" &&
            method.returnType == "Z" &&
            method.parameterTypes.size == 1 &&
            method.parameterTypes[0].toString() == "Z" &&
            method.instructionsOrNull != null
    } ?: classDef.methods.firstOrNull { method ->
        method.name != "<init>" &&
            method.returnType == "Z" &&
            method.instructionsOrNull != null
    } ?: throw PatchException("Could not find Ravelin root-check method")
    val mutableClass = mutableClassDefBy(classDef)
    val rootCheck = mutableClass.mutableMethodFor(original)
        ?: throw PatchException("Could not find Ravelin root-check method")

    forceEarlyReturn(rootCheck, "const/4 v0, 0x0\nreturn v0")
}

private fun BytecodePatchContext.patchInstallSourceAndCodeIntegrity() {
    val classDef = classDefByStrings("com.sec.android.app.samsungapps", StringComparisonType.CONTAINS)
        .firstOrNull { cls ->
            cls.methods.any { method ->
                method.returnType == "Z" &&
                    methodHasParameters(method, "Landroid/app/Application;")
            }
        } ?: throw PatchException("Could not find Ravelin install-source/code-integrity helper class")

    val originalTrustedSource = classDef.methods.firstOrNull { method ->
        method.name != "<init>" &&
            method.returnType == "Z" &&
            methodHasParameters(method, "Landroid/app/Application;")
    } ?: throw PatchException("Could not find install-source trust check (Application)Z")

    val originalInstallSource = classDef.methods.firstOrNull { method ->
        method.name != "<init>" &&
            method.returnType == "Ljava/lang/String;" &&
            methodHasParameters(method, "Landroid/app/Application;")
    } ?: throw PatchException("Could not find install-source lookup (Application)String")

    val mutableClass = mutableClassDefBy(classDef)
    val isTrustedSource = mutableClass.mutableMethodFor(originalTrustedSource)
        ?: throw PatchException("Could not find install-source trust check (Application)Z")
    forceEarlyReturn(isTrustedSource, "const/4 v0, 0x1\nreturn v0")

    val installSource = mutableClass.mutableMethodFor(originalInstallSource)
        ?: throw PatchException("Could not find install-source lookup (Application)String")
    forceEarlyReturn(installSource, "const-string v0, \"$PLAY_STORE_PACKAGE\"\nreturn-object v0")
}

private fun BytecodePatchContext.patchIntegrityFeatureFlags() {
    // In current Spotify builds cv4 owns the three no-arg getters while xs4 parses the
    // remote-config properties. Patch every no-arg boolean getter on the class (or
    // classes) that owns these flag names, and zero out matching constructor booleans
    // too in case a future build reads the fields directly.
    val candidateClasses = classDefByStrings("employee_validation_enabled", StringComparisonType.CONTAINS)
        .filter { cls ->
            classDefContainsString(cls, "time_tracking_enabled") &&
                classDefContainsString(cls, "validation_enabled")
        }

    val flagMethodsByClass = LinkedHashMap<ClassDef, MutableList<Method>>()
    val seenFlagKeys = HashSet<String>()
    for (classDef in candidateClasses) {
        for (method in classDef.methods) {
            if (method.name == "<init>" ||
                method.returnType != "Z" ||
                method.parameterTypes.isNotEmpty() ||
                method.name == "equals" ||
                method.name == "hashCode" ||
                method.name == "toString" ||
                method.instructionsOrNull == null
            ) {
                continue
            }
            val key = "${method.definingClass}->${method.name}()Z"
            if (!seenFlagKeys.add(key)) continue
            flagMethodsByClass.getOrPut(classDef) { ArrayList() }.add(method)
        }
    }

    if (flagMethodsByClass.isEmpty()) {
        throw PatchException("Could not find Spotify integrity feature flag methods")
    }
    for ((classDef, flagMethods) in flagMethodsByClass) {
        val mutableClass = mutableClassDefBy(classDef)
        for (originalMethod in flagMethods) {
            val method = mutableClass.mutableMethodFor(originalMethod)
                ?: throw PatchException("Could not find Spotify integrity feature flag methods")
            forceEarlyReturn(method, "const/4 v0, 0x0\nreturn v0")
        }
    }

    for (classDef in candidateClasses) {
        val originalConstructor = classDef.methods.firstOrNull { method ->
            if (method.name != "<init>") return@firstOrNull false
            val types = method.parameterTypes.map { it.toString() }
            types.size <= 8 &&
                types.any { it == "Z" } &&
                types.all { it == "Z" || it.startsWith("L") } &&
                method.instructionsOrNull != null
        } ?: continue
        val mutableClass = mutableClassDefBy(classDef)
        val constructor = mutableClass.mutableMethodFor(originalConstructor) ?: continue
        val booleanParams = originalConstructor.parameterTypes.mapIndexedNotNull { index, type ->
            if (type.toString() == "Z") index + 1 else null
        }
        val smali = booleanParams.joinToString("\n") { "const/4 p$it, 0x0" }
        if (smali.isNotEmpty()) {
            constructor.addInstructions(0, smali)
        }
    }
}

private fun BytecodePatchContext.patchRootCheckerNative() {
    val classDef = classDefByOrNull("Lcom/ravelin/core/util/security/RootCheckerNative;") ?: return
    val original = classDef.methods.firstOrNull { candidate ->
        candidate.returnType == "Z" &&
            methodHasParameters(candidate, "[Ljava/lang/Object;") &&
            candidate.instructionsOrNull != null
    } ?: classDef.methods.firstOrNull { candidate ->
        candidate.returnType == "Z" && candidate.instructionsOrNull != null
    } ?: return
    val mutableClass = mutableClassDefBy(classDef)
    val method = mutableClass.mutableMethodFor(original) ?: return
    forceEarlyReturn(method, "const/4 v0, 0x0\nreturn v0")
}

private fun BytecodePatchContext.patchAppSignatureChecks() {
    // Spotify pins its own signing-certificate digest and checks Context.getPackageName().
    // The check class is R8-obfuscated and can be merged with unrelated classes, so find
    // it by structure: a (Context)Z method that reads the own package name and compares
    // it with a pinned colon-separated certificate digest or hasSigningCertificate().
    var foundClass: ClassDef? = null
    var foundMethod: Method? = null

    classDefForEach { classDef ->
        if (foundClass != null) return@classDefForEach
        val match = classDef.methods.firstOrNull { method ->
            method.returnType == "Z" &&
                methodHasParameters(method, CONTEXT_TYPE) &&
                methodContainsOwnSignatureCheck(method)
        }
        if (match != null) {
            foundClass = classDef
            foundMethod = match
        }
    }

    val classDef = foundClass ?: return
    val original = foundMethod ?: return
    val mutableClass = mutableClassDefBy(classDef)
    val method = mutableClass.mutableMethodFor(original) ?: return

    forceEarlyReturn(method, "const/4 v0, 0x1\nreturn v0")
}

private fun BytecodePatchContext.patchAppSignatureTelemetry() {
    // Spotify telemetry serializes the APK's signing-certificate SHA-1 list. Report an
    // empty list (the same fallback the app uses when PackageManager lookup fails) so a
    // repackaged signing key is not shipped to the backend.
    val classDef = classDefByStrings("Failed to get the application signatures", StringComparisonType.CONTAINS)
        .firstOrNull { cls ->
            cls.methods.any { method ->
                method.name == "invoke" &&
                    method.returnType == "Ljava/lang/Object;" &&
                    method.parameterTypes.isEmpty() &&
                    method.instructionsOrNull != null
            }
        } ?: return
    val originalInvoke = classDef.methods.firstOrNull { method ->
        method.name == "invoke" &&
            method.returnType == "Ljava/lang/Object;" &&
            method.parameterTypes.isEmpty() &&
            method.instructionsOrNull != null
    } ?: return
    val mutableClass = mutableClassDefBy(classDef)
    val invoke = mutableClass.mutableMethodFor(originalInvoke) ?: return

    var byteField: FieldReference? = null
    for (instruction in invoke.implementation!!.instructions) {
        val reference = (instruction as? ReferenceInstruction)?.reference as? FieldReference ?: continue
        if (reference.definingClass == classDef.type && reference.type == "B") {
            byteField = reference
            break
        }
    }
    val field = byteField ?: return
    val fieldRef = "${field.definingClass}->${field.name}:B"

    // Lambda instance has two branches selected by its byte tag: 0 returns UiModeManager,
    // non-zero collects signatures. Only override the signature branch.
    invoke.addInstructions(
        0,
        """
            iget-byte v0, p0, $fieldRef
            if-eqz v0, :morphe_signature_original
            const-string v0, ""
            return-object v0
            :morphe_signature_original
        """.trimIndent()
    )
}

private fun methodContainsOwnSignatureCheck(method: Method): Boolean {
    val instructions = method.instructionsOrNull ?: return false
    var readsOwnPackageName = false
    var hasSignatureComparison = false
    var hasPinnedDigest = false

    for (instruction in instructions) {
        val reference = (instruction as? ReferenceInstruction)?.reference ?: continue
        when (reference) {
            is MethodReference -> {
                when (reference.name) {
                    "getPackageName" -> readsOwnPackageName = true
                    "hasSigningCertificate" -> hasSignatureComparison = true
                }
            }
            is StringReference -> {
                if (!hasPinnedDigest && COLON_HEX_DIGEST.matches(reference.string)) {
                    hasPinnedDigest = true
                }
            }
        }
        if (readsOwnPackageName && (hasSignatureComparison || hasPinnedDigest)) return true
    }

    return false
}

private fun methodHasParameters(method: Method, vararg params: String): Boolean {
    val parameterTypes = method.parameterTypes
    if (parameterTypes.size != params.size) return false
    for (index in params.indices) {
        if (parameterTypes[index].toString() != params[index]) return false
    }
    return true
}

private fun BytecodePatchContext.requireClassContainingAll(vararg values: String): ClassDef {
    return classDefByStrings(values.first(), StringComparisonType.CONTAINS)
        .firstOrNull { classDef ->
            values.all { value -> classDefContainsString(classDef, value) }
        }
        ?: throw PatchException("Could not find class containing: ${values.joinToString()}")
}

private fun classDefContainsString(classDef: ClassDef, value: String): Boolean {
    return classDef.methods.any { method ->
        method.instructionsOrNull?.any { instruction ->
            instruction is ReferenceInstruction &&
                (instruction.reference as? StringReference)?.string == value
        } == true
    }
}

private fun forceEarlyReturn(method: MutableMethod, smali: String) {
    if (method.implementation == null) {
        throw PatchException("Method ${method.definingClass}->${method.name} has no implementation")
    }
    // Prepend an early return instead of clearing the original body so existing
    // try/catch ranges and debug labels in large checks stay intact.
    method.addInstructions(0, smali)
}
