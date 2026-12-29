package id.deni.perisai.model

enum class RiskLevel(val label: String, val badgeText: String) {
    HIGH("Risiko Tinggi (Berbahaya / Adware)", "BAHAYA"),
    MEDIUM("Risiko Sedang (Perlu Diwaspadai)", "WASPADA"),
    LOW("Risiko Rendah (Mengandung Iklan/Izin)", "RENDAH"),
    SAFE("Aman", "AMAN")
}

data class AdSdkMatch(
    val name: String,
    val category: String,
    val isAggressivePopUpSdk: Boolean,
    val matchedComponentCount: Int,
    val sampleComponents: List<String> = emptyList()
)

data class PermissionFinding(
    val permission: String,
    val title: String,
    val description: String,
    val weight: Int
)

data class ScannedAppInfo(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val isSystemApp: Boolean,
    val hasLauncherIcon: Boolean,
    val hasBlankOrSuspiciousName: Boolean,
    val canDrawOverlays: Boolean,
    val requestsOverlayPermission: Boolean,
    val isDeviceAdmin: Boolean,
    val isDeviceAdminActive: Boolean = false,
    val usesAccessibilityService: Boolean,
    val isAccessibilityActive: Boolean = false,
    val usesNotificationListener: Boolean,
    val isNotificationListenerActive: Boolean = false,
    val canInstallPackages: Boolean,
    val receivesBootCompleted: Boolean,
    val installerPackage: String?,
    val installerDisplayName: String,
    val isSideloaded: Boolean,
    val firstInstallTime: Long,
    val lastUpdateTime: Long,
    val detectedAdSdks: List<AdSdkMatch>,
    val dangerousPermissions: List<PermissionFinding>,
    val riskScore: Int,
    val riskLevel: RiskLevel,
    val riskReasons: List<String>,
    val isFromApkFile: Boolean = false,
    val apkFilePath: String? = null
) {
    val isHiddenStealthApp: Boolean
        get() = !isSystemApp && (!hasLauncherIcon || hasBlankOrSuspiciousName)

    val isPopupAdCandidate: Boolean
        get() = !isSystemApp && (canDrawOverlays || requestsOverlayPermission || detectedAdSdks.any { it.isAggressivePopUpSdk } || isHiddenStealthApp)
}

data class RecentAppActivityEvent(
    val packageName: String,
    val appName: String,
    val lastTimestamp: Long,
    val eventTypeDescription: String,
    val lastClassName: String,
    val foregroundCountLastHour: Int,
    val isSuspiciousAdware: Boolean,
    val isAdRelatedActivity: Boolean,
    val suspiciousNote: String?,
    val isSystemApp: Boolean,
    val adActivityClassName: String? = null
)

data class ScanSummary(
    val totalScanned: Int = 0,
    val userAppsCount: Int = 0,
    val systemAppsCount: Int = 0,
    val highRiskCount: Int = 0,
    val mediumRiskCount: Int = 0,
    val hiddenAppsCount: Int = 0,
    val overlayAppsCount: Int = 0,
    val adSdkAppsCount: Int = 0,
    val sideloadedAppsCount: Int = 0,
    val scanDurationMs: Long = 0L,
    val criticalAppsCount: Int = 0
)
