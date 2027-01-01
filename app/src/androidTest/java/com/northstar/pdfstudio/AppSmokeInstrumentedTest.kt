package com.northstar.pdfstudio

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Minimal on-device smoke test so the instrumentation source set stays wired up.
 * Run with: ./gradlew connectedDebugAndroidTest (needs a connected device or emulator).
 */
@RunWith(AndroidJUnit4::class)
class AppSmokeInstrumentedTest {

    @Test
    fun appContextUsesExpectedPackage() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        assertTrue(
            "Unexpected package: ${context.packageName}",
            context.packageName == "com.northstar.pdfstudio" || context.packageName.startsWith("com.northstar.pdfstudio."),
        )
    }
}
