package id.deni.perisai.scanner

import id.deni.perisai.model.RiskLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityScannerEngineTest {

    @Test
    fun `detectAdSdks identifies aggressive and standard ad networks accurately`() {
        val components = listOf(
            "com.mbridge.msdk.reward.player.MBRewardVideoActivity",
            "com.mbridge.msdk.foundation.same.net.stack.OkHttpStack",
            "com.startapp.sdk.adsbase.activities.OverlayActivity",
            "com.google.android.gms.ads.AdActivity",
            "id.deni.normalapp.MainActivity"
        )

        val matched = AdSignatureDatabase.detectAdSdks(components)
        assertEquals(3, matched.size)

        // Aggressive SDKs should be sorted first
        val names = matched.map { it.name }
        assertTrue(names.contains("Mintegral (Mobvista)"))
        assertTrue(names.contains("Start.io (StartApp)"))
        assertTrue(names.contains("Google AdMob"))
        assertTrue(matched.first().isAggressivePopUpSdk)
    }

    @Test
    fun `stealth app without launcher icon and with overlay permission is flagged HIGH risk`() {
        val adMatches = AdSignatureDatabase.detectAdSdks(
            listOf("com.bytedance.sdk.openadsdk.activity.TTFullScreenVideoActivity")
        )
        val perms = AdSignatureDatabase.evaluatePermissions(
            arrayOf(
                "android.permission.SYSTEM_ALERT_WINDOW",
                "android.permission.RECEIVE_BOOT_COMPLETED"
            )
        )

        val input = SecurityScannerEngine.HeuristicInput(
            packageName = "com.stealth.popup.cleaner",
            appName = "(Tanpa Nama / Tersembunyi)",
            isSystemApp = false,
            hasLauncherIcon = false,
            hasBlankOrSuspiciousName = true,
            canDrawOverlays = true,
            requestsOverlayPermission = true,
            isDeviceAdmin = false,
            usesAccessibilityService = false,
            usesNotificationListener = false,
            canInstallPackages = false,
            receivesBootCompleted = true,
            isSideloaded = true,
            isMasqueradingPackage = false,
            detectedAdSdks = adMatches,
            dangerousPermissions = perms
        )

        val result = SecurityScannerEngine.calculateHeuristicRisk(input)
        assertEquals(RiskLevel.HIGH, result.riskLevel)
        assertTrue("Expected high risk score >= 80, got ${result.riskScore}", result.riskScore >= 80)
        assertTrue(result.riskReasons.any { it.contains("Aplikasi Tersembunyi") })
        assertTrue(result.riskReasons.any { it.contains("Overlay") })
    }

    @Test
    fun `sideloaded sms and accessibility malware is flagged HIGH risk`() {
        val perms = AdSignatureDatabase.evaluatePermissions(
            arrayOf(
                "android.permission.RECEIVE_SMS",
                "android.permission.READ_SMS",
                "android.permission.REQUEST_INSTALL_PACKAGES"
            )
        )

        val input = SecurityScannerEngine.HeuristicInput(
            packageName = "com.android.system.undangan.nikah",
            appName = "Undangan Digital",
            isSystemApp = false,
            hasLauncherIcon = true,
            hasBlankOrSuspiciousName = false,
            canDrawOverlays = false,
            requestsOverlayPermission = false,
            isDeviceAdmin = true,
            usesAccessibilityService = true,
            usesNotificationListener = true,
            canInstallPackages = true,
            receivesBootCompleted = true,
            isSideloaded = true,
            isMasqueradingPackage = AdSignatureDatabase.isMasqueradingPackageName(
                "com.android.system.undangan.nikah",
                isSystemApp = false
            ),
            detectedAdSdks = emptyList(),
            dangerousPermissions = perms
        )

        val result = SecurityScannerEngine.calculateHeuristicRisk(input)
        assertEquals(RiskLevel.HIGH, result.riskLevel)
        assertEquals(100, result.riskScore)
        assertTrue(result.riskReasons.any { it.contains("SMS") })
        assertTrue(result.riskReasons.any { it.contains("Device Admin") })
        assertTrue(result.riskReasons.any { it.contains("Aksesibilitas") })
    }

    @Test
    fun `normal Play Store utility app without ads or dangerous perms is SAFE`() {
        val input = SecurityScannerEngine.HeuristicInput(
            packageName = "org.calculator.simple",
            appName = "Kalkulator Sederhana",
            isSystemApp = false,
            hasLauncherIcon = true,
            hasBlankOrSuspiciousName = false,
            canDrawOverlays = false,
            requestsOverlayPermission = false,
            isDeviceAdmin = false,
            usesAccessibilityService = false,
            usesNotificationListener = false,
            canInstallPackages = false,
            receivesBootCompleted = false,
            isSideloaded = false,
            isMasqueradingPackage = false,
            detectedAdSdks = emptyList(),
            dangerousPermissions = emptyList()
        )

        val result = SecurityScannerEngine.calculateHeuristicRisk(input)
        assertEquals(RiskLevel.SAFE, result.riskLevel)
        assertEquals(0, result.riskScore)
        assertFalse(AdSignatureDatabase.isMasqueradingPackageName("org.calculator.simple", false))
    }

    @Test
    fun `isBlankOrInvisibleName detects empty and invisible unicode fillers without false positives`() {
        assertTrue(SecurityScannerEngine.isBlankOrInvisibleName(""))
        assertTrue(SecurityScannerEngine.isBlankOrInvisibleName("   \t\n  "))
        assertTrue(SecurityScannerEngine.isBlankOrInvisibleName("\u200B\u200C\u200D"))
        assertTrue(SecurityScannerEngine.isBlankOrInvisibleName("\u2800")) // Braille blank
        assertTrue(SecurityScannerEngine.isBlankOrInvisibleName("\u3164")) // Hangul filler
        assertTrue(SecurityScannerEngine.isBlankOrInvisibleName("\uFEFF")) // BOM

        assertFalse(SecurityScannerEngine.isBlankOrInvisibleName("Kalkulator"))
        assertFalse(SecurityScannerEngine.isBlankOrInvisibleName("com.example.tool"))
    }

    @Test
    fun `detectAdSdks enforces package dot boundary and avoids false positives`() {
        val components = listOf(
            "com.apptrackers.fitness.MainActivity",
            "com.apptracker.android.track.AppTracker",
            "com.ss.android.downloadlib.DownloadActivity",
            "com.google.ads.mediation.admob.AdMobAdapter"
        )

        val matched = AdSignatureDatabase.detectAdSdks(components)
        assertEquals(2, matched.size)

        val leadbolt = matched.first { it.name == "Leadbolt Adware" }
        assertEquals(1, leadbolt.matchedComponentCount)
        assertEquals("com.apptracker.android.track.AppTracker", leadbolt.sampleComponents.single())

        val admob = matched.first { it.name == "Google AdMob" }
        assertEquals(1, admob.matchedComponentCount)
        assertFalse(matched.any { it.name.contains("Pangle") })
    }

    @Test
    fun `evaluatePermissions deduplicates repeated permissions`() {
        val findings = AdSignatureDatabase.evaluatePermissions(
            arrayOf(
                "android.permission.SYSTEM_ALERT_WINDOW",
                "android.permission.SYSTEM_ALERT_WINDOW",
                "android.permission.RECEIVE_SMS",
                "android.permission.RECEIVE_SMS"
            )
        )

        assertEquals(2, findings.size)
        assertEquals("android.permission.SYSTEM_ALERT_WINDOW", findings[0].permission)
        assertEquals("android.permission.RECEIVE_SMS", findings[1].permission)
    }

    @Test
    fun `isAdActivityClassName matches expanded ad network activities and ignores normal screens`() {
        assertTrue(PopupAdTracker.isAdActivityClassName("com.facebook.ads.AudienceNetworkActivity"))
        assertTrue(PopupAdTracker.isAdActivityClassName("com.mbridge.msdk.reward.player.MBRewardVideoActivity"))
        assertTrue(PopupAdTracker.isAdActivityClassName("com.bytedance.sdk.openadsdk.activity.TTInterstitialActivity"))
        assertTrue(PopupAdTracker.isAdActivityClassName("com.google.android.gms.ads.AdActivity"))
        assertTrue(PopupAdTracker.isAdActivityClassName("com.applovin.adview.AppLovinFullscreenActivity"))
        assertTrue(PopupAdTracker.isAdActivityClassName("com.example.SplashAdActivity"))

        assertFalse(PopupAdTracker.isAdActivityClassName("com.example.MainActivity"))
        assertFalse(PopupAdTracker.isAdActivityClassName(""))
    }

    @Test
    fun `calculateHeuristicRisk scores active privileges, full screen intent, outgoing calls, and safe system apps`() {
        val declaredInput = SecurityScannerEngine.HeuristicInput(
            packageName = "com.example.util",
            appName = "Util",
            isSystemApp = false,
            hasLauncherIcon = true,
            hasBlankOrSuspiciousName = false,
            canDrawOverlays = false,
            requestsOverlayPermission = false,
            isDeviceAdmin = true,
            isDeviceAdminActive = false,
            usesAccessibilityService = true,
            isAccessibilityActive = false,
            usesNotificationListener = false,
            canInstallPackages = false,
            receivesBootCompleted = false,
            isSideloaded = false,
            isMasqueradingPackage = false,
            detectedAdSdks = emptyList(),
            dangerousPermissions = emptyList()
        )
        val activeInput = declaredInput.copy(
            isDeviceAdminActive = true,
            isAccessibilityActive = true
        )

        val declaredResult = SecurityScannerEngine.calculateHeuristicRisk(declaredInput)
        val activeResult = SecurityScannerEngine.calculateHeuristicRisk(activeInput)
        assertTrue(activeResult.riskScore > declaredResult.riskScore)
        assertTrue(activeResult.riskReasons.any { it.contains("Device Admin) AKTIF") })
        assertTrue(activeResult.riskReasons.any { it.contains("Accessibility Service) AKTIF") })

        val fullScreenWithAd = declaredInput.copy(
            isDeviceAdmin = false,
            usesAccessibilityService = false,
            detectedAdSdks = AdSignatureDatabase.detectAdSdks(listOf("com.google.android.gms.ads.AdActivity")),
            dangerousPermissions = AdSignatureDatabase.evaluatePermissions(
                arrayOf(
                    "android.permission.USE_FULL_SCREEN_INTENT",
                    "android.permission.PROCESS_OUTGOING_CALLS"
                )
            )
        )
        val fsResult = SecurityScannerEngine.calculateHeuristicRisk(fullScreenWithAd)
        assertTrue(fsResult.riskReasons.any { it.contains("USE_FULL_SCREEN_INTENT") })
        assertTrue(fsResult.riskReasons.any { it.contains("SMS/Panggilan") })
        assertTrue(fsResult.riskScore >= 38)

        val systemSafe = declaredInput.copy(
            packageName = "com.android.settings",
            appName = "Pengaturan",
            isSystemApp = true,
            isDeviceAdmin = false,
            usesAccessibilityService = false
        )
        val systemResult = SecurityScannerEngine.calculateHeuristicRisk(systemSafe)
        assertEquals(0, systemResult.riskScore)
        assertEquals(RiskLevel.SAFE, systemResult.riskLevel)
    }
}
