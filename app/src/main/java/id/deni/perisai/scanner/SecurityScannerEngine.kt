package id.deni.perisai.scanner

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import id.deni.perisai.model.AdSdkMatch
import id.deni.perisai.model.PermissionFinding
import id.deni.perisai.model.RiskLevel
import id.deni.perisai.model.ScanSummary
import id.deni.perisai.model.ScannedAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object SecurityScannerEngine {

    private val INVISIBLE_CHARS = setOf(
        '\u2800', '\u3164', '\u115F', '\u1160', '\uFFA0', '\u034F',
        '\u180E', '\u200B', '\u200C', '\u200D', '\uFEFF', '\u2060', '\u00A0'
    )

    private val STANDARD_INSTALLERS = setOf(
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.miui.packageinstaller",
        "com.samsung.android.packageinstaller"
    )

    /**
     * Checks whether an app label is blank or composed solely of whitespace, format,
     * control, or invisible Unicode filler characters (common stealth adware trick).
     */
    fun isBlankOrInvisibleName(rawLabel: String): Boolean {
        val cleaned = rawLabel.filterNot { ch ->
            ch.isWhitespace() ||
                Character.isSpaceChar(ch) ||
                ch.category == CharCategory.FORMAT ||
                ch.category == CharCategory.CONTROL ||
                ch in INVISIBLE_CHARS
        }
        return cleaned.isEmpty()
    }

    private fun cleanDisplayLabel(rawLabel: String): String {
        return rawLabel.filterNot { ch ->
            ch.category == CharCategory.FORMAT ||
                ch.category == CharCategory.CONTROL ||
                ch in INVISIBLE_CHARS
        }.trim()
    }

    data class HeuristicInput(
        val packageName: String,
        val appName: String,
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
        val isSideloaded: Boolean,
        val isMasqueradingPackage: Boolean,
        val detectedAdSdks: List<AdSdkMatch>,
        val dangerousPermissions: List<PermissionFinding>
    )

    data class HeuristicResult(
        val riskScore: Int,
        val riskLevel: RiskLevel,
        val riskReasons: List<String>
    )

    /**
     * Pure heuristic scoring function for adware, stealth apps, and Android malware indicators.
     */
    fun calculateHeuristicRisk(input: HeuristicInput): HeuristicResult {
        var score = 0
        val reasons = mutableListOf<String>()

        // System apps generally have lower baseline suspicion unless they contain aggressive adware SDKs
        if (input.isSystemApp) {
            if (input.detectedAdSdks.any { it.isAggressivePopUpSdk }) {
                score += 30
                reasons.add("Aplikasi sistem mengandung SDK iklan pop-up agresif (${input.detectedAdSdks.first { it.isAggressivePopUpSdk }.name}).")
            }
            val clamped = score.coerceIn(0, 100)
            return HeuristicResult(
                riskScore = clamped,
                riskLevel = scoreToLevel(clamped),
                riskReasons = if (reasons.isEmpty()) listOf("Aplikasi bawaan sistem perangkat.") else reasons
            )
        }

        // 1. Stealth / Hidden App Detection (No Launcher Icon or Blank App Name)
        if (!input.hasLauncherIcon) {
            score += 42
            reasons.add("Aplikasi Tersembunyi: Tidak memiliki ikon di layar utama (Launcher). Pola ini sangat sering dipakai aplikasi pemicu iklan pop-up siluman.")
        }
        if (input.hasBlankOrSuspiciousName) {
            score += 35
            reasons.add("Nama Aplikasi Kosong/Transparan: Menggunakan karakter kosong agar sulit ditemukan di daftar aplikasi.")
        }
        if (input.isMasqueradingPackage) {
            score += 35
            reasons.add("Nama Paket Menyerupai Sistem (${input.packageName}) padahal bukan aplikasi sistem resmi.")
        }

        // 2. Pop-up Overlay Permission (SYSTEM_ALERT_WINDOW)
        if (input.canDrawOverlays) {
            score += 26
            reasons.add("Izin Pop-up Overlay Aktif: Aplikasi ini diizinkan tampil di atas aplikasi lain (dapat memunculkan iklan pop-up kapan saja).")
        } else if (input.requestsOverlayPermission) {
            score += 14
            reasons.add("Meminta izin tampil di atas aplikasi lain (SYSTEM_ALERT_WINDOW).")
        }

        // 3. Ad SDKs & Aggressive Adware Frameworks
        val aggressiveSdks = input.detectedAdSdks.filter { it.isAggressivePopUpSdk }
        if (aggressiveSdks.isNotEmpty()) {
            score += 24 + (aggressiveSdks.size - 1) * 6
            val names = aggressiveSdks.joinToString(", ") { it.name }
            reasons.add("Terdeteksi SDK Iklan Pop-up/Interstitial Agresif: $names.")
        } else if (input.detectedAdSdks.isNotEmpty()) {
            val adCount = input.detectedAdSdks.size
            score += (adCount * 6).coerceAtMost(18)
            val names = input.detectedAdSdks.joinToString(", ") { it.name }
            reasons.add("Mengandung ${input.detectedAdSdks.size} jaringan SDK iklan ($names).")
        }

        // Combination: Ad SDK + Overlay or Boot Receiver or Hidden Icon
        if (input.detectedAdSdks.isNotEmpty() && (input.canDrawOverlays || input.requestsOverlayPermission)) {
            score += 18
            reasons.add("Kombinasi Berisiko Tinggi: Memiliki modul iklan sekaligus izin tampil di atas layar (Overlay).")
        }
        if (input.detectedAdSdks.isNotEmpty() && input.receivesBootCompleted) {
            score += 12
            reasons.add("Mengandung modul iklan dan berjalan otomatis saat HP dinyalakan (Boot Completed).")
        }

        // 4. High-Risk Malware Persistence / Privilege Abuse
        if (input.isDeviceAdminActive) {
            score += 30
            reasons.add("Administrator Perangkat (Device Admin) AKTIF — harus dinonaktifkan di Pengaturan sebelum aplikasi bisa dicopot.")
        } else if (input.isDeviceAdmin) {
            score += 25
            reasons.add("Memiliki komponen Administrator Perangkat (Device Admin) yang dapat menghalangi pencopotan aplikasi.")
        }
        if (input.isAccessibilityActive) {
            score += 28
            reasons.add("Layanan Aksesibilitas (Accessibility Service) AKTIF — aplikasi sedang memiliki akses membaca layar dan klik otomatis.")
        } else if (input.usesAccessibilityService) {
            score += 22
            reasons.add("Menggunakan Layanan Aksesibilitas (Accessibility Service) yang dapat membaca layar dan melakukan klik otomatis.")
        }
        if (input.isNotificationListenerActive) {
            score += 20
            reasons.add("Akses Baca Notifikasi (Notification Listener) AKTIF.")
        } else if (input.usesNotificationListener) {
            score += 14
            reasons.add("Dapat membaca dan memanipulasi seluruh notifikasi masuk (Notification Listener).")
        }
        if (input.canInstallPackages) {
            score += 16
            reasons.add("Meminta izin menginstal file APK lain (REQUEST_INSTALL_PACKAGES).")
        }

        // 5. Sideloaded Install Source
        if (input.isSideloaded) {
            score += 12
            reasons.add("Diinstal dari luar Google Play Store (Sideload APK / Sumber Tidak Dikenal).")
        }

        // 6. Dangerous Permissions (SMS, Calls, Full-Screen Intent, Battery, Storage)
        val smsPerms = input.dangerousPermissions.filter {
            it.permission.contains("SMS") ||
                it.permission.contains("CALL_LOG") ||
                it.permission.contains("OUTGOING_CALLS")
        }
        if (smsPerms.isNotEmpty()) {
            score += 20
            reasons.add("Meminta akses sensitif SMS/Panggilan (${smsPerms.joinToString { it.title }}) — waspadai pencurian OTP.")
        }

        val hasFullScreenIntent = input.dangerousPermissions.any {
            it.permission == "android.permission.USE_FULL_SCREEN_INTENT"
        }
        if (hasFullScreenIntent && (input.detectedAdSdks.isNotEmpty() || input.isSideloaded)) {
            score += 12
            reasons.add("Meminta izin layar penuh otomatis (USE_FULL_SCREEN_INTENT) bersama modul iklan atau sumber luar Play Store.")
        }

        val ignoresBatteryOpt = input.dangerousPermissions.any {
            it.permission == "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS"
        }
        if (ignoresBatteryOpt && input.detectedAdSdks.isNotEmpty()) {
            score += 8
            reasons.add("Mengandung modul iklan dan meminta pengecualian penghemat baterai agar tetap berjalan di latar belakang.")
        }

        val managesAllFiles = input.dangerousPermissions.any {
            it.permission == "android.permission.MANAGE_EXTERNAL_STORAGE"
        }
        if (managesAllFiles && input.isSideloaded) {
            score += 10
            reasons.add("Aplikasi dari luar Play Store meminta akses penuh ke seluruh file penyimpanan.")
        }

        val clampedScore = score.coerceIn(0, 100)
        val level = scoreToLevel(clampedScore)

        if (reasons.isEmpty()) {
            reasons.add("Tidak ditemukan indikator adware atau izin mencurigakan.")
        }

        return HeuristicResult(
            riskScore = clampedScore,
            riskLevel = level,
            riskReasons = reasons
        )
    }

    fun scoreToLevel(score: Int): RiskLevel = when {
        score >= 55 -> RiskLevel.HIGH
        score >= 30 -> RiskLevel.MEDIUM
        score >= 12 -> RiskLevel.LOW
        else -> RiskLevel.SAFE
    }

    /**
     * Performs a full device scan of all installed applications.
     */
    suspend fun scanInstalledApps(
        context: Context,
        includeSystemApps: Boolean = true,
        onProgress: (current: Int, total: Int, currentAppName: String) -> Unit = { _, _, _ -> }
    ): Pair<List<ScannedAppInfo>, ScanSummary> = withContext(Dispatchers.IO) {
        val startTime = System.currentTimeMillis()
        val pm = context.packageManager
        val selfPkg = context.packageName

        // Gather all packages that have a normal Launcher activity icon and their labels
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launcherLabels = mutableMapOf<String, String>()
        val launcherPackages: Set<String> = try {
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }
            resolveInfos.forEach { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@forEach
                if (!launcherLabels.containsKey(pkg)) {
                    val label = try {
                        ri.loadLabel(pm).toString()
                    } catch (_: Exception) {
                        ""
                    }
                    if (!isBlankOrInvisibleName(label) && label != pkg) {
                        launcherLabels[pkg] = label
                    }
                }
            }
            resolveInfos.mapNotNull { it.activityInfo?.packageName }.toSet()
        } catch (_: Exception) {
            emptySet()
        }

        val activeDeviceAdminPkgs = getActiveDeviceAdminPackages(context)
        val activeAccessibilityPkgs = getActiveAccessibilityPackages(context)
        val activeNotificationListenerPkgs = getActiveNotificationListenerPackages(context)

        // Lightweight query to avoid TransactionTooLargeException on devices with many apps
        val installedPackages: List<PackageInfo> = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(0)
            }
        } catch (_: Exception) {
            try {
                val appInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getInstalledApplications(0)
                }
                appInfos.map { ai ->
                    try {
                        getPackageInfoCompat(pm, ai.packageName, 0)
                    } catch (_: Exception) {
                        PackageInfo().apply {
                            packageName = ai.packageName
                            applicationInfo = ai
                        }
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        val total = installedPackages.size
        val scannedApps = mutableListOf<ScannedAppInfo>()

        installedPackages.forEachIndexed { index, basePkgInfo ->
            val pkgName = basePkgInfo.packageName
            if (pkgName == selfPkg) return@forEachIndexed

            val appInfo = basePkgInfo.applicationInfo ?: return@forEachIndexed
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0

            if (!includeSystemApps && isSystem) {
                return@forEachIndexed
            }

            val rawLabel = try {
                appInfo.loadLabel(pm).toString()
            } catch (_: Exception) {
                ""
            }
            val progressLabel = if (isBlankOrInvisibleName(rawLabel) || rawLabel == pkgName) {
                launcherLabels[pkgName] ?: rawLabel.ifBlank { pkgName }
            } else {
                rawLabel
            }
            onProgress(index + 1, total, progressLabel)

            val scanned = analyzePackage(
                context = context,
                pm = pm,
                basePkgInfo = basePkgInfo,
                launcherPackages = launcherPackages,
                launcherLabels = launcherLabels,
                activeDeviceAdminPkgs = activeDeviceAdminPkgs,
                activeAccessibilityPkgs = activeAccessibilityPkgs,
                activeNotificationListenerPkgs = activeNotificationListenerPkgs,
                isFromApkFile = false,
                apkFilePath = null
            )
            scannedApps.add(scanned)
        }

        // Sort: Highest risk score first, then hidden apps, then ad SDK count, then app name
        val sorted = scannedApps.sortedWith(
            compareByDescending<ScannedAppInfo> { it.riskScore }
                .thenByDescending { it.isHiddenStealthApp }
                .thenByDescending { it.canDrawOverlays }
                .thenByDescending { it.detectedAdSdks.size }
                .thenBy { it.appName.lowercase() }
        )

        val duration = System.currentTimeMillis() - startTime
        val userApps = sorted.filter { !it.isSystemApp }
        val summary = ScanSummary(
            totalScanned = sorted.size,
            userAppsCount = userApps.size,
            systemAppsCount = sorted.count { it.isSystemApp },
            highRiskCount = userApps.count { it.riskLevel == RiskLevel.HIGH },
            mediumRiskCount = userApps.count { it.riskLevel == RiskLevel.MEDIUM },
            hiddenAppsCount = userApps.count { it.isHiddenStealthApp },
            overlayAppsCount = userApps.count { it.canDrawOverlays || it.requestsOverlayPermission },
            adSdkAppsCount = userApps.count { it.detectedAdSdks.isNotEmpty() },
            sideloadedAppsCount = userApps.count { it.isSideloaded },
            scanDurationMs = duration,
            criticalAppsCount = userApps.count { it.riskLevel == RiskLevel.HIGH || it.isHiddenStealthApp }
        )

        sorted to summary
    }

    /**
     * Scans a standalone .apk file selected by the user from storage/Download before installing it.
     */
    suspend fun scanApkArchiveUri(context: Context, uri: Uri): ScannedAppInfo? = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val tempFile = File(context.cacheDir, "scan_target_${System.currentTimeMillis()}.apk")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                tempFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null

            val flags = PackageManager.GET_PERMISSIONS or
                PackageManager.GET_ACTIVITIES or
                PackageManager.GET_SERVICES or
                PackageManager.GET_RECEIVERS or
                PackageManager.GET_PROVIDERS

            val pkgInfo: PackageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(tempFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(tempFile.absolutePath, flags)
            } ?: return@withContext null

            pkgInfo.applicationInfo?.apply {
                sourceDir = tempFile.absolutePath
                publicSourceDir = tempFile.absolutePath
            }

            // Check if any activity in the archive looks like a launcher activity
            val hasActivities = !pkgInfo.activities.isNullOrEmpty()
            val fakeLauncherSet = if (hasActivities) setOf(pkgInfo.packageName) else emptySet()
            val displayFileName = resolveUriDisplayName(context, uri)
                ?: uri.lastPathSegment
                ?: tempFile.name

            analyzePackage(
                context = context,
                pm = pm,
                basePkgInfo = pkgInfo,
                launcherPackages = fakeLauncherSet,
                launcherLabels = emptyMap(),
                activeDeviceAdminPkgs = emptySet(),
                activeAccessibilityPkgs = emptySet(),
                activeNotificationListenerPkgs = emptySet(),
                isFromApkFile = true,
                apkFilePath = displayFileName
            )
        } catch (_: Exception) {
            null
        } finally {
            if (tempFile.exists()) {
                tempFile.delete()
            }
        }
    }

    private fun resolveUriDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun analyzePackage(
        context: Context,
        pm: PackageManager,
        basePkgInfo: PackageInfo,
        launcherPackages: Set<String>,
        launcherLabels: Map<String, String>,
        activeDeviceAdminPkgs: Set<String>,
        activeAccessibilityPkgs: Set<String>,
        activeNotificationListenerPkgs: Set<String>,
        isFromApkFile: Boolean,
        apkFilePath: String?
    ): ScannedAppInfo {
        val pkgName = basePkgInfo.packageName
        val appInfo = basePkgInfo.applicationInfo

        val isSystem = if (isFromApkFile) {
            false
        } else {
            appInfo != null && (
                (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                )
        }

        val rawLabel = try {
            appInfo?.loadLabel(pm)?.toString() ?: ""
        } catch (_: Exception) {
            ""
        }
        val effectiveLabel = if (!isFromApkFile && (isBlankOrInvisibleName(rawLabel) || rawLabel == pkgName)) {
            launcherLabels[pkgName] ?: rawLabel
        } else {
            rawLabel
        }
        val hasBlankName = isBlankOrInvisibleName(effectiveLabel)
        val cleanedLabel = cleanDisplayLabel(effectiveLabel)
        val displayAppName = if (hasBlankName) "(Tanpa Nama / Tersembunyi)" else cleanedLabel

        val hasLauncher = if (isFromApkFile) {
            !basePkgInfo.activities.isNullOrEmpty()
        } else {
            launcherPackages.contains(pkgName) || pm.getLaunchIntentForPackage(pkgName) != null
        }

        // Collect all component class names (Activities, Services, Receivers, Providers) & permissions
        val componentNames = mutableSetOf<String>()
        var requestedPerms: Array<String> = basePkgInfo.requestedPermissions ?: emptyArray()
        var isDeviceAdmin = false
        var usesAccessibility = false
        var usesNotificationListener = false

        fun collectFromPackageInfo(pi: PackageInfo) {
            pi.requestedPermissions?.let { perms ->
                if (perms.isNotEmpty()) {
                    requestedPerms = perms
                }
            }
            pi.activities?.forEach { act ->
                act.name?.let { componentNames.add(it) }
            }
            pi.services?.forEach { srv ->
                srv.name?.let { componentNames.add(it) }
                if (srv.permission == Manifest.permission.BIND_ACCESSIBILITY_SERVICE) {
                    usesAccessibility = true
                }
                if (srv.permission == Manifest.permission.BIND_NOTIFICATION_LISTENER_SERVICE) {
                    usesNotificationListener = true
                }
            }
            pi.receivers?.forEach { rcv ->
                rcv.name?.let { componentNames.add(it) }
                if (rcv.permission == Manifest.permission.BIND_DEVICE_ADMIN) {
                    isDeviceAdmin = true
                }
            }
            pi.providers?.forEach { prv ->
                prv.name?.let { componentNames.add(it) }
            }
        }

        if (isFromApkFile) {
            collectFromPackageInfo(basePkgInfo)
        } else {
            val combinedFlags = PackageManager.GET_PERMISSIONS or
                PackageManager.GET_ACTIVITIES or
                PackageManager.GET_SERVICES or
                PackageManager.GET_RECEIVERS or
                PackageManager.GET_PROVIDERS
            try {
                val fullInfo = getPackageInfoCompat(pm, pkgName, combinedFlags)
                collectFromPackageInfo(fullInfo)
            } catch (_: Exception) {
                // Fallback if manifest is very large (TransactionTooLargeException)
                listOf(
                    PackageManager.GET_PERMISSIONS,
                    PackageManager.GET_ACTIVITIES,
                    PackageManager.GET_SERVICES,
                    PackageManager.GET_RECEIVERS,
                    PackageManager.GET_PROVIDERS
                ).forEach { flag ->
                    try {
                        collectFromPackageInfo(getPackageInfoCompat(pm, pkgName, flag))
                    } catch (_: Exception) {
                    }
                }
            }
        }

        val isDeviceAdminActive = !isFromApkFile && pkgName in activeDeviceAdminPkgs
        val isAccessibilityActive = !isFromApkFile && pkgName in activeAccessibilityPkgs
        val isNotificationListenerActive = !isFromApkFile && pkgName in activeNotificationListenerPkgs
        if (isDeviceAdminActive) isDeviceAdmin = true
        if (isAccessibilityActive) usesAccessibility = true
        if (isNotificationListenerActive) usesNotificationListener = true

        val requestsOverlay = requestedPerms.contains(Manifest.permission.SYSTEM_ALERT_WINDOW)
        val canInstallPackages = requestedPerms.contains(Manifest.permission.REQUEST_INSTALL_PACKAGES)
        val receivesBootCompleted = requestedPerms.contains(Manifest.permission.RECEIVE_BOOT_COMPLETED)

        val canDrawOverlays = if (isFromApkFile || appInfo == null) {
            false
        } else {
            checkOverlayPermissionGranted(context, appInfo.uid, pkgName, requestsOverlay)
        }

        val (installerPkg, installerDisplay, isSideloaded) = if (isFromApkFile) {
            Triple(null, "File APK Eksternal (Belum Diinstal)", true)
        } else {
            resolveInstallerInfo(pm, pkgName, isSystem)
        }

        val detectedAdSdks = AdSignatureDatabase.detectAdSdks(componentNames)
        val dangerousPermissions = AdSignatureDatabase.evaluatePermissions(requestedPerms)
        val isMasquerading = AdSignatureDatabase.isMasqueradingPackageName(pkgName, isSystem)

        val heuristic = calculateHeuristicRisk(
            HeuristicInput(
                packageName = pkgName,
                appName = displayAppName,
                isSystemApp = isSystem,
                hasLauncherIcon = hasLauncher,
                hasBlankOrSuspiciousName = !isSystem && hasBlankName,
                canDrawOverlays = canDrawOverlays,
                requestsOverlayPermission = requestsOverlay,
                isDeviceAdmin = isDeviceAdmin,
                isDeviceAdminActive = isDeviceAdminActive,
                usesAccessibilityService = usesAccessibility,
                isAccessibilityActive = isAccessibilityActive,
                usesNotificationListener = usesNotificationListener,
                isNotificationListenerActive = isNotificationListenerActive,
                canInstallPackages = canInstallPackages,
                receivesBootCompleted = receivesBootCompleted,
                isSideloaded = isSideloaded,
                isMasqueradingPackage = isMasquerading,
                detectedAdSdks = detectedAdSdks,
                dangerousPermissions = dangerousPermissions
            )
        )

        return ScannedAppInfo(
            packageName = pkgName,
            appName = displayAppName,
            versionName = basePkgInfo.versionName ?: "1.0",
            isSystemApp = isSystem,
            hasLauncherIcon = hasLauncher,
            hasBlankOrSuspiciousName = !isSystem && hasBlankName,
            canDrawOverlays = canDrawOverlays,
            requestsOverlayPermission = requestsOverlay,
            isDeviceAdmin = isDeviceAdmin,
            isDeviceAdminActive = isDeviceAdminActive,
            usesAccessibilityService = usesAccessibility,
            isAccessibilityActive = isAccessibilityActive,
            usesNotificationListener = usesNotificationListener,
            isNotificationListenerActive = isNotificationListenerActive,
            canInstallPackages = canInstallPackages,
            receivesBootCompleted = receivesBootCompleted,
            installerPackage = installerPkg,
            installerDisplayName = installerDisplay,
            isSideloaded = isSideloaded,
            firstInstallTime = basePkgInfo.firstInstallTime,
            lastUpdateTime = basePkgInfo.lastUpdateTime,
            detectedAdSdks = detectedAdSdks,
            dangerousPermissions = dangerousPermissions,
            riskScore = heuristic.riskScore,
            riskLevel = heuristic.riskLevel,
            riskReasons = heuristic.riskReasons,
            isFromApkFile = isFromApkFile,
            apkFilePath = apkFilePath
        )
    }

    private fun getActiveDeviceAdminPackages(context: Context): Set<String> {
        return try {
            val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
                ?: return emptySet()
            dpm.activeAdmins?.mapNotNull { it.packageName }?.toSet() ?: emptySet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun getActiveAccessibilityPackages(context: Context): Set<String> {
        return try {
            val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
                ?: return emptySet()
            am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .mapNotNull { it.resolveInfo?.serviceInfo?.packageName }
                .toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun getActiveNotificationListenerPackages(context: Context): Set<String> {
        return try {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return emptySet()
            flat.split(":")
                .mapNotNull { entry -> ComponentName.unflattenFromString(entry)?.packageName }
                .toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun getPackageInfoCompat(pm: PackageManager, pkgName: String, flags: Int): PackageInfo {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(pkgName, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkgName, flags)
        }
    }

    private fun checkOverlayPermissionGranted(
        context: Context,
        uid: Int,
        pkgName: String,
        requestsOverlay: Boolean
    ): Boolean {
        if (!requestsOverlay) return false
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
                ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, uid, pkgName)
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, uid, pkgName)
            }
            when (mode) {
                AppOpsManager.MODE_ALLOWED -> true
                AppOpsManager.MODE_DEFAULT -> {
                    context.packageManager.checkPermission(
                        Manifest.permission.SYSTEM_ALERT_WINDOW,
                        pkgName
                    ) == PackageManager.PERMISSION_GRANTED
                }
                else -> false
            }
        } catch (_: Exception) {
            try {
                context.packageManager.checkPermission(
                    Manifest.permission.SYSTEM_ALERT_WINDOW,
                    pkgName
                ) == PackageManager.PERMISSION_GRANTED
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun resolveInstallerInfo(
        pm: PackageManager,
        pkgName: String,
        isSystem: Boolean
    ): Triple<String?, String, Boolean> {
        if (isSystem) {
            return Triple("system", "Bawaan Sistem (ROM)", false)
        }
        val installingPkg: String?
        var initiatingPkg: String? = null
        var originatingPkg: String? = null

        installingPkg = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val info = pm.getInstallSourceInfo(pkgName)
                initiatingPkg = info.initiatingPackageName
                originatingPkg = info.originatingPackageName
                info.installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(pkgName)
            }
        } catch (_: Exception) {
            null
        }

        val trustedStores = mapOf(
            "com.android.vending" to "Google Play Store",
            "com.sec.android.app.samsungapps" to "Samsung Galaxy Store",
            "com.xiaomi.mipicks" to "Xiaomi GetApps",
            "com.heytap.market" to "OPPO App Market",
            "com.oppo.market" to "OPPO App Market",
            "com.vivo.appstore" to "vivo V-Appstore",
            "com.bbk.appstore" to "vivo V-Appstore",
            "com.huawei.appmarket" to "Huawei AppGallery",
            "com.amazon.venezia" to "Amazon Appstore"
        )

        if (installingPkg != null && trustedStores.containsKey(installingPkg)) {
            return Triple(installingPkg, trustedStores.getValue(installingPkg), false)
        }

        val sourceCandidate = if (installingPkg == null || installingPkg in STANDARD_INSTALLERS) {
            val orig = originatingPkg?.takeIf { it !in STANDARD_INSTALLERS }
            val init = initiatingPkg?.takeIf { it !in STANDARD_INSTALLERS }
            orig ?: init ?: installingPkg
        } else {
            installingPkg
        }

        val sideloadLabel = when (sourceCandidate) {
            null -> "Tidak Diketahui (Sideload / ADB)"
            in STANDARD_INSTALLERS -> "Penginstal Paket Manual (File APK)"
            "com.whatsapp", "com.whatsapp.w4b" -> "Diinstal via WhatsApp (Sangat Berisiko!)"
            "org.telegram.messenger" -> "Diinstal via Telegram (Berisiko!)"
            "com.android.chrome" -> "Diunduh via Google Chrome"
            else -> "Sumber Eksternal ($sourceCandidate)"
        }
        return Triple(sourceCandidate, sideloadLabel, true)
    }
}
