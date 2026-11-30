package com.anitec.platform.scanner

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R8 only runs in the release build, so no JVM test can reproduce its effect. This one guards the rule that keeps the
 * ML Kit registrars' constructors: without it the scanner screen crashed in release 0.3.0 once the camera permission was
 * granted (the debug build never shrinks and hid it). After touching `proguard-rules.pro`, or upgrading ML Kit, CameraX
 * or AGP, build the release and open "Escanear arete" with the camera permission granted (README, step 3 of the release guide).
 */
class ReleaseShrinkRulesTest {
    @Test
    fun mlKitComponentRegistrarsKeepTheirReflectiveConstructor() {
        val rules = File("proguard-rules.pro").takeIf { it.exists() } ?: File("app/proguard-rules.pro")
        val text = rules.readText().replace(Regex("""\s+"""), " ")
        assertTrue(
            "proguard-rules.pro must keep the <init>() of every com.google.firebase.components.ComponentRegistrar",
            text.contains("-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }"),
        )
    }

    @Test
    fun serializableClassesKeepTheirSerializers() {
        val rules = File("proguard-rules.pro").takeIf { it.exists() } ?: File("app/proguard-rules.pro")
        val text = rules.readText().replace(Regex("""\s+"""), " ")
        assertTrue(
            "proguard-rules.pro must keep every @Serializable class of the app: R8 removes a response class that no " +
                "code reads and Retrofit then fails before sending the request (release 0.3.2, \"Request access\")",
            text.contains("-keep @kotlinx.serialization.Serializable class com.anitec.platform.** { *; }"),
        )
    }
}
