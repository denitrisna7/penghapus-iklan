package id.deni.perisai.scanner

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import id.deni.perisai.model.RecentAppActivityEvent
import id.deni.perisai.model.RiskLevel
import id.deni.perisai.model.ScannedAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PopupAdTracker {

    private val AD_ACTIVITY_PATTERNS = listOf(
        "adactivity",
        "interstitial",
        "rewardvideo",
        "rewardedad",
        "splashad",
        "popupad",
        "fullscreenad",
        "mbridge",
        "mobvista",
        "applovin",
        "unity3d.ads",
        "startapp",
        "openadsdk",
        "ironsource",
        "vungle",
        "chartboost",
        "inmobi",
        "airpush",
        "leadbolt",
        "facebook.ads",
        "audiencenetwork",
        "appnext",
        "adcolony",
        "fyber.inneractive",
        "yandex.mobile.ads",
        "gms.ads"
    )

    private val IGNORED_SYSTEM_PACKAGES = setOf(
        "com.android.systemui",
        "android"
    )

    /**
     * Checks whether a foreground Activity class name matches known ad screen patterns.
     */
    fun isAdActivityClassName(className: String): Boolean {
        if (className.isBlank()) return false
        val lower = className.lowercase()
        return AD_ACTIVITY_PATTERNS.any { pattern -> lower.contains(pattern) }
    }

    /**
     * Checks whether the user has granted Usage Access (PACKAGE_USAGE_STATS) in Android Settings.
     */
    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /**
     * Queries UsageStatsManager for recent foreground activity events (last 4 hours)
     * to help users immediately catch which app just triggered a sudden pop-up ad.
     */
    suspend fun getRecentForegroundApps(
        context: Context,
        scannedMap: Map<String, ScannedAppInfo>
    ): List<RecentAppActivityEvent> = withContext(Dispatchers.IO) {
        if (!hasUsageStatsPermission(context)) return@withContext emptyList()

        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return@withContext emptyList()

        val now = System.currentTimeMillis()
        val windowStart = now - (4 * 60 * 60 * 1000L) // Last 4 hours
        val oneHourStart = now - (60 * 60 * 1000L) // Last 1 hour for accurate counter
        val pm = context.packageManager
        val selfPkg = context.packageName
        val homeLauncherPackages = getHomeLauncherPackages(pm)

        val lastTimestampByPkg = mutableMapOf<String, Long>()
        val countLastHourByPkg = mutableMapOf<String, Int>()
        val lastClassByPkg = mutableMapOf<String, String>()
        val adActivityClassByPkg = mutableMapOf<String, String>()
        val adActivityTimestampByPkg = mutableMapOf<String, Long>()

        try {
            val usageEvents = usageStatsManager.queryEvents(windowStart, now)
            val event = UsageEvents.Event()
            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(event)
                val pkg = event.packageName ?: continue
                if (pkg == selfPkg || pkg in IGNORED_SYSTEM_PACKAGES) continue

                val isForegroundEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                } else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }

                if (isForegroundEvent) {
                    val eventClass = event.className
                    val prevTime = lastTimestampByPkg[pkg] ?: 0L
                    if (event.timeStamp >= prevTime) {
                        lastTimestampByPkg[pkg] = event.timeStamp
                        if (!eventClass.isNullOrBlank()) {
                            lastClassByPkg[pkg] = eventClass
                        }
                    }
                    if (!eventClass.isNullOrBlank() && isAdActivityClassName(eventClass)) {
                        val prevAdTime = adActivityTimestampByPkg[pkg] ?: 0L
                        if (event.timeStamp >= prevAdTime) {
                            adActivityTimestampByPkg[pkg] = event.timeStamp
                            adActivityClassByPkg[pkg] = eventClass
                        }
                    }
                    if (event.timeStamp >= oneHourStart) {
                        countLastHourByPkg[pkg] = (countLastHourByPkg[pkg] ?: 0) + 1
                    }
                }
            }
        } catch (_: Exception) {
            return@withContext emptyList()
        }

        lastTimestampByPkg.entries
            .sortedByDescending { it.value }
            .mapNotNull { (pkg, timestamp) ->
                val scanned = scannedMap[pkg]
                val appInfo = if (scanned == null) {
                    try {
                        pm.getApplicationInfo(pkg, 0)
                    } catch (_: Exception) {
                        null
                    }
                } else {
                    null
                }

                val isSystem = scanned?.isSystemApp ?: (
                    appInfo != null && (
                        (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                            (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                        )
                    )

                // Hide stock system home launcher noise, but keep 3rd-party/malicious launchers visible
                if (pkg in homeLauncherPackages && isSystem) {
                    return@mapNotNull null
                }

                val appName = scanned?.appName ?: try {
                    appInfo?.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() } ?: pkg
                } catch (_: Exception) {
                    pkg
                }

                val lastClass = lastClassByPkg[pkg] ?: ""
                val caughtAdClass = adActivityClassByPkg[pkg]
                val isAdActivityClass = caughtAdClass != null

                val isSuspicious = (scanned != null && (
                    scanned.isHiddenStealthApp ||
                        scanned.riskLevel == RiskLevel.HIGH ||
                        scanned.riskLevel == RiskLevel.MEDIUM ||
                        scanned.canDrawOverlays ||
                        scanned.detectedAdSdks.any { it.isAggressivePopUpSdk }
                    )) || isAdActivityClass

                val note = buildList {
                    if (caughtAdClass != null) {
                        add("🚨 TERDETEKSI MEMBUKA LAYAR IKLAN (${caughtAdClass.substringAfterLast('.')})")
                    }
                    if (scanned?.isHiddenStealthApp == true) {
                        add("Aplikasi Tersembunyi (Tanpa Ikon di Menu HP)")
                    }
                    if (scanned?.canDrawOverlays == true) {
                        add("Izin Pop-up Overlay Aktif")
                    }
                    if (scanned?.detectedAdSdks?.isNotEmpty() == true) {
                        val adNames = scanned.detectedAdSdks.take(2).joinToString { it.name }
                        add("Berisi SDK Iklan: $adNames")
                    }
                    if (scanned?.isSideloaded == true) {
                        add("Diinstal Luar Play Store (${scanned.installerDisplayName})")
                    }
                }.joinToString(" • ").ifEmpty { null }

                val eventDesc = if (lastClass.isNotBlank()) {
                    "Layar aktif: ${lastClass.substringAfterLast('.')}"
                } else {
                    "Aktif di layar depan"
                }

                RecentAppActivityEvent(
                    packageName = pkg,
                    appName = appName,
                    lastTimestamp = timestamp,
                    eventTypeDescription = eventDesc,
                    lastClassName = lastClass,
                    foregroundCountLastHour = countLastHourByPkg[pkg] ?: 0,
                    isSuspiciousAdware = isSuspicious,
                    isAdRelatedActivity = isAdActivityClass,
                    suspiciousNote = note,
                    isSystemApp = isSystem,
                    adActivityClassName = caughtAdClass
                )
            }
    }

    private fun getHomeLauncherPackages(pm: PackageManager): Set<String> {
        return try {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(homeIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(homeIntent, 0)
            }
            resolveInfos.mapNotNull { it.activityInfo?.packageName }.toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }
}
