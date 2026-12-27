package dhp.tpl.groupstickerfix.morphe

import app.morphe.patcher.StringComparisonType
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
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

    val mutableClass = mutableClassDefBy(classDef)
    val candidates = mutableClass.methods.mapNotNull { method ->
        if (method.name != "<init>" || method.implementation == null) return@mapNotNull null
        val params = method.parameterTypes.map { it.toString() }
        val biometricIndex = params.indexOf(BIOMETRIC_TYPE)
        // Prefer the primary constructor (the one taking BiometricProperties) and,
        // within that group, the one with the fewest parameters (the synthetic
        // default/copy constructors add extra mask/marker parameters).
        val priority = if (biometricIndex > 0) 0 else if (params.contains(BOOLEAN_TYPE) && params.contains(STRING_TYPE)) 1 else return@mapNotNull null
        Triple(method, priority, biometricIndex)
    }
    val (constructor, _, biometricIndex) = candidates.minWithOrNull(
        compareBy<Triple<MutableMethod, Int, Int>>({ it.second }, { it.first.parameterTypes.size })
    ) ?: throw PatchException("Could not find Ravelin DeviceProperties primary constructor")

    val paramTypes = constructor.parameterTypes.map { it.toString() }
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
        constructor.addInstructions(0, smali.toString().trimEnd())
    }
}

private fun BytecodePatchContext.patchRootDetector() {
    val classDef = requireClassContainingAll(
        "ROOT management application detected",
        "magisk"
    )
    val mutableClass = mutableClassDefBy(classDef)
    val rootCheck = mutableClass.methods.firstOrNull { method ->
        method.name != "<init>" &&
            method.returnType == "Z" &&
            method.parameterTypes.size == 1 &&
            method.parameterTypes[0].toString() == "Z" &&
            method.implementation != null
    } ?: mutableClass.methods.firstOrNull { method ->
        method.name != "<init>" &&
            method.returnType == "Z" &&
            method.implementation != null
    } ?: throw PatchException("Could not find Ravelin root-check method")

    forceEarlyReturn(rootCheck, "const/4 v0, 0x0\nreturn v0")
}

private fun BytecodePatchContext.patchInstallSourceAndCodeIntegrity() {
    val classDef = classDefByStrings("com.sec.android.app.samsungapps", StringComparisonType.CONTAINS)
        .firstOrNull { cls ->
            cls.methods.any { method ->
                method.returnType == "Z" &&
                    method.parameterTypes.map { it.toString() } == listOf("Landroid/app/Application;")
            }
        } ?: throw PatchException("Could not find Ravelin install-source/code-integrity helper class")

    val mutableClass = mutableClassDefBy(classDef)

    val isTrustedSource = mutableClass.methods.firstOrNull { method ->
        method.name != "<init>" &&
            method.returnType == "Z" &&
            method.parameterTypes.map { it.toString() } == listOf("Landroid/app/Application;")
    } ?: throw PatchException("Could not find install-source trust check (Application)Z")
    forceEarlyReturn(isTrustedSource, "const/4 v0, 0x1\nreturn v0")

    val installSource = mutableClass.methods.firstOrNull { method ->
        method.name != "<init>" &&
            method.returnType == "Ljava/lang/String;" &&
            method.parameterTypes.map { it.toString() } == listOf("Landroid/app/Application;")
    } ?: throw PatchException("Could not find install-source lookup (Application)String")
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

    val mutableClasses = candidateClasses.map { mutableClassDefBy(it) }
    val flagMethods = mutableClasses.flatMap { cls ->
        cls.methods.filter { method ->
            method.name != "<init>" &&
                method.returnType == "Z" &&
                method.parameterTypes.isEmpty() &&
                method.implementation != null &&
                method.name != "equals" &&
                method.name != "hashCode" &&
                method.name != "toString"
        }
    }.distinctBy { "${it.definingClass}->${it.name}()Z" }

    if (flagMethods.isEmpty()) {
        throw PatchException("Could not find Spotify integrity feature flag methods")
    }
    flagMethods.forEach { method ->
        forceEarlyReturn(method, "const/4 v0, 0x0\nreturn v0")
    }

    for (cls in mutableClasses) {
        val constructor = cls.methods.firstOrNull { method ->
            val types = method.parameterTypes.map { it.toString() }
            method.name == "<init>" &&
                types.size <= 8 &&
                types.any { it == "Z" } &&
                types.all { it == "Z" || it.startsWith("L") } &&
                method.implementation != null
        } ?: continue
        val booleanParams = constructor.parameterTypes.mapIndexedNotNull { index, type ->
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
    val mutableClass = mutableClassDefBy(classDef)
    val method = mutableClass.methods.firstOrNull { candidate ->
        candidate.returnType == "Z" &&
            candidate.parameterTypes.map { it.toString() } == listOf("[Ljava/lang/Object;") &&
            candidate.implementation != null
    } ?: mutableClass.methods.firstOrNull { candidate ->
        candidate.returnType == "Z" && candidate.implementation != null
    } ?: return
    forceEarlyReturn(method, "const/4 v0, 0x0\nreturn v0")
}

private fun BytecodePatchContext.patchAppSignatureChecks() {
    // Spotify pins its own signing-certificate digest and checks Context.getPackageName().
    // The check class is R8-obfuscated and can be merged with unrelated classes, so find
    // it by structure: a (Context)Z method that reads the own package name and compares
    // it with a pinned colon-separated certificate digest or hasSigningCertificate().
    var foundClass: ClassDef? = null
    var foundName: String? = null

    classDefForEach { classDef ->
        if (foundClass != null) return@classDefForEach
        val match = classDef.methods.firstOrNull { method ->
            method.returnType == "Z" &&
                method.parameterTypes.map { it.toString() } == listOf(CONTEXT_TYPE) &&
                method.implementation != null &&
                methodContainsOwnSignatureCheck(method)
        }
        if (match != null) {
            foundClass = classDef
            foundName = match.name
        }
    }

    val classDef = foundClass ?: return
    val name = foundName ?: return
    val mutableClass = mutableClassDefBy(classDef)
    val method = mutableClass.methods.firstOrNull { candidate ->
        candidate.name == name &&
            candidate.returnType == "Z" &&
            candidate.parameterTypes.map { it.toString() } == listOf(CONTEXT_TYPE) &&
            candidate.implementation != null
    } ?: return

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
                    method.implementation != null
            }
        } ?: return
    val mutableClass = mutableClassDefBy(classDef)
    val invoke = mutableClass.methods.firstOrNull { method ->
        method.name == "invoke" &&
            method.returnType == "Ljava/lang/Object;" &&
            method.parameterTypes.isEmpty() &&
            method.implementation != null
    } ?: return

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
    var readsOwnPackageName = false
    var hasSignatureComparison = false
    var hasPinnedDigest = false

    method.implementation?.instructions?.forEach { instruction ->
        val reference = (instruction as? ReferenceInstruction)?.reference ?: return@forEach
        when (reference) {
            is MethodReference -> {
                when (reference.name) {
                    "getPackageName" -> readsOwnPackageName = true
                    "hasSigningCertificate" -> hasSignatureComparison = true
                }
            }
            is StringReference -> {
                if (COLON_HEX_DIGEST.matches(reference.string)) {
                    hasPinnedDigest = true
                }
            }
        }
    }

    return readsOwnPackageName && (hasSignatureComparison || hasPinnedDigest)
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
        method.implementation?.instructions?.any { instruction ->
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
