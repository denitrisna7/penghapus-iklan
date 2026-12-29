package id.deni.perisai.ui

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.deni.perisai.model.RecentAppActivityEvent
import id.deni.perisai.model.RiskLevel
import id.deni.perisai.model.ScanSummary
import id.deni.perisai.model.ScannedAppInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AppFilterCategory(val label: String) {
    ALL("Semua"),
    HIGH_RISK("Risiko Tinggi"),
    MEDIUM_RISK("Waspada"),
    HIDDEN("Tanpa Ikon (Siluman)"),
    POPUP_OVERLAY("Pop-up Overlay"),
    HAS_AD_SDK("Mengandung SDK Iklan"),
    SIDELOADED("Luar Play Store"),
    RECENTLY_INSTALLED("Baru Diinstal")
}

enum class RecentEventFilter(val label: String) {
    ALL("Semua Riwayat"),
    SUSPICIOUS_ONLY("Pemicu Iklan / Mencurigakan"),
    USER_ONLY("Aplikasi Pengguna (Bukan Sistem)")
}

private val ColorDanger = Color(0xFFDC2626)
private val ColorWarning = Color(0xFFD97706)
private val ColorLowRisk = Color(0xFF2563EB)
private val ColorSafe = Color(0xFF059669)
private val ColorDarkHeader = Color(0xFF0F172A)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    isScanning: Boolean,
    isScanningApk: Boolean,
    scanProgressCurrent: Int,
    scanProgressTotal: Int,
    scanCurrentAppName: String,
    scannedApps: List<ScannedAppInfo>,
    scanSummary: ScanSummary,
    apkFileScanResult: ScannedAppInfo?,
    onDismissApkScanResult: () -> Unit,
    hasUsageAccess: Boolean,
    recentEvents: List<RecentAppActivityEvent>,
    lastRefreshedAt: Long,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    selectedFilter: AppFilterCategory,
    onFilterSelected: (AppFilterCategory) -> Unit,
    searchQuery: String,
    onSearchQueryChanged: (String) -> Unit,
    hideSystemApps: Boolean,
    onHideSystemAppsChanged: (Boolean) -> Unit,
    inspectedApp: ScannedAppInfo?,
    onInspectApp: (ScannedAppInfo?) -> Unit,
    onTriggerRescan: () -> Unit,
    onPickApkFileToScan: () -> Unit,
    onRefreshRecentPopupEvents: () -> Unit,
    onRequestUsageAccessSettings: () -> Unit,
    onUninstallApp: (String) -> Unit,
    onOpenAppSettings: (String) -> Unit,
    onOpenOverlaySettings: (String) -> Unit
) {
    val scannedByPackage = remember(scannedApps) {
        scannedApps.associateBy { it.packageName }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = Color(0xFF34D399),
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "PerisaiApp",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Detektor Malware & Pelacak Iklan Pop-up",
                                fontSize = 11.sp,
                                color = Color(0xFF94A3B8)
                            )
                        }
                    }
                },
                actions = {
                    if (isScanningApk) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .size(20.dp),
                            color = Color(0xFF34D399),
                            strokeWidth = 2.dp
                        )
                    } else {
                        IconButton(
                            onClick = onPickApkFileToScan,
                            enabled = !isScanning
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = "Pindai File APK",
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (selectedTab == 0) {
                                onRefreshRecentPopupEvents()
                            } else {
                                onTriggerRescan()
                            }
                        },
                        enabled = selectedTab == 0 || !isScanning
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Segarkan",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ColorDarkHeader
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { onSelectTab(0) },
                    icon = { Icon(Icons.Default.NotificationsActive, contentDescription = null) },
                    label = { Text("Pelacak Iklan", fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { onSelectTab(1) },
                    icon = { Icon(Icons.Default.Security, contentDescription = null) },
                    label = { Text("Ringkasan") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { onSelectTab(2) },
                    icon = { Icon(Icons.Default.BugReport, contentDescription = null) },
                    label = { Text("Detektor") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { onSelectTab(3) },
                    icon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null) },
                    label = { Text("Panduan") }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                0 -> PopupCatcherTab(
                    hasUsageAccess = hasUsageAccess,
                    recentEvents = recentEvents,
                    lastRefreshedAt = lastRefreshedAt,
                    scannedByPackage = scannedByPackage,
                    onRequestUsageAccess = onRequestUsageAccessSettings,
                    onRefresh = onRefreshRecentPopupEvents,
                    onInspectApp = { onInspectApp(it) },
                    onOpenAppSettings = onOpenAppSettings,
                    onUninstallApp = onUninstallApp
                )

                1 -> DashboardTab(
                    isScanning = isScanning,
                    scanProgressCurrent = scanProgressCurrent,
                    scanProgressTotal = scanProgressTotal,
                    scanCurrentAppName = scanCurrentAppName,
                    summary = scanSummary,
                    scannedApps = scannedApps,
                    onStartScan = onTriggerRescan,
                    onScanApkFile = onPickApkFileToScan,
                    onNavigateToFilter = { filter ->
                        onFilterSelected(filter)
                        onSelectTab(2)
                    },
                    onInspectApp = { onInspectApp(it) },
                    onUninstallApp = onUninstallApp
                )

                2 -> DetectorListTab(
                    isScanning = isScanning,
                    scannedApps = scannedApps,
                    selectedFilter = selectedFilter,
                    onFilterSelected = onFilterSelected,
                    searchQuery = searchQuery,
                    onSearchQueryChanged = onSearchQueryChanged,
                    hideSystemApps = hideSystemApps,
                    onHideSystemAppsChanged = onHideSystemAppsChanged,
                    onInspectApp = { onInspectApp(it) },
                    onUninstallApp = onUninstallApp
                )

                3 -> RemovalGuideTab(
                    onOpenDetectorWithFilter = { filter ->
                        onFilterSelected(filter)
                        onSelectTab(2)
                    }
                )
            }
        }
    }

    // Modal dialog when an installed app is clicked
    inspectedApp?.let { app ->
        AppDetailDialog(
            app = app,
            onDismiss = { onInspectApp(null) },
            onUninstall = {
                onInspectApp(null)
                onUninstallApp(app.packageName)
            },
            onOpenSettings = {
                onOpenAppSettings(app.packageName)
            },
            onOpenOverlaySettings = {
                onOpenOverlaySettings(app.packageName)
            }
        )
    }

    // Modal dialog when an external .apk file is scanned
    apkFileScanResult?.let { apkResult ->
        AppDetailDialog(
            app = apkResult,
            onDismiss = onDismissApkScanResult,
            onUninstall = {},
            onOpenSettings = {},
            onOpenOverlaySettings = {}
        )
    }
}

/**
 * Tab 0: HERO FEATURE - Popup Ad Catcher (Pelacak Aplikasi Iklan Real-Time)
 */
@Composable
private fun PopupCatcherTab(
    hasUsageAccess: Boolean,
    recentEvents: List<RecentAppActivityEvent>,
    lastRefreshedAt: Long,
    scannedByPackage: Map<String, ScannedAppInfo>,
    onRequestUsageAccess: () -> Unit,
    onRefresh: () -> Unit,
    onInspectApp: (ScannedAppInfo) -> Unit,
    onOpenAppSettings: (String) -> Unit,
    onUninstallApp: (String) -> Unit
) {
    var eventFilter by remember { mutableStateOf(RecentEventFilter.ALL) }
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    val filteredEvents = remember(recentEvents, eventFilter) {
        recentEvents.filter { ev ->
            when (eventFilter) {
                RecentEventFilter.ALL -> true
                RecentEventFilter.SUSPICIOUS_ONLY -> ev.isSuspiciousAdware || ev.isAdRelatedActivity
                RecentEventFilter.USER_ONLY -> !ev.isSystemApp
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ColorDarkHeader),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF10B981))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "PELACAK IKLAN REAL-TIME",
                                color = Color(0xFF34D399),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.sp
                            )
                        }
                        TextButton(
                            onClick = onRefresh,
                            colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Segarkan", fontSize = 12.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tangkap Basah Aplikasi Pemicu Iklan",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Ketika HP Anda tiba-tiba memunculkan iklan saat hendak membuka apapun, segera kembali ke layar ini. Aplikasi pemicu iklan akan otomatis muncul di posisi paling atas lengkap dengan ikon dan nama layarnya!",
                        color = Color(0xFFCBD5E1),
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        if (!hasUsageAccess) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = ColorWarning.copy(alpha = 0.12f)
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = ColorWarning)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Izin Pelacak Belum Aktif",
                                fontWeight = FontWeight.Bold,
                                color = ColorWarning,
                                fontSize = 15.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Agar PerisaiApp dapat membaca urutan aplikasi mana yang baru saja memunculkan iklan di layar Anda, aktifkan izin 'Akses Penggunaan (Usage Access)' di Pengaturan.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onRequestUsageAccess,
                            colors = ButtonDefaults.buttonColors(containerColor = ColorWarning),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Buka Pengaturan & Berikan Izin", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RecentEventFilter.entries.forEach { f ->
                        FilterChip(
                            selected = eventFilter == f,
                            onClick = { eventFilter = f },
                            label = { Text(f.label, fontSize = 12.sp) }
                        )
                    }
                }
            }

            if (filteredEvents.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Belum Ada Aktivitas Terdeteksi",
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Begitu iklan pop-up muncul, segera tekan tombol 'Segarkan' di atas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(filteredEvents, key = { "${it.packageName}_${it.lastTimestamp}" }) { ev ->
                    val scanned = scannedByPackage[ev.packageName]
                    val now = if (lastRefreshedAt > 0L) lastRefreshedAt else System.currentTimeMillis()
                    val secondsAgo = ((now - ev.lastTimestamp) / 1000L).coerceAtLeast(0)
                    val relTime = if (secondsAgo < 60) {
                        "$secondsAgo detik lalu"
                    } else {
                        DateUtils.getRelativeTimeSpanString(
                            ev.lastTimestamp,
                            now,
                            DateUtils.MINUTE_IN_MILLIS
                        ).toString()
                    }
                    val exactTime = timeFormat.format(Date(ev.lastTimestamp))

                    val isTopSuspicious = ev.isSuspiciousAdware || ev.isAdRelatedActivity

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (scanned != null) {
                                    onInspectApp(scanned)
                                } else {
                                    onOpenAppSettings(ev.packageName)
                                }
                            },
                        shape = RoundedCornerShape(14.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = if (isTopSuspicious) 3.dp else 1.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isTopSuspicious) {
                                ColorDanger.copy(alpha = 0.08f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // App Icon
                                AppIconImage(
                                    packageName = ev.packageName,
                                    size = 46.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ev.appName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ev.packageName,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = relTime,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = if (isTopSuspicious) ColorDanger else ColorLowRisk
                                    )
                                    Text(
                                        text = exactTime,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Activity name & 1-hour count
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = ev.eventTypeDescription,
                                        fontSize = 11.sp,
                                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (ev.foregroundCountLastHour > 1) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${ev.foregroundCountLastHour}x / 1 jam",
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (ev.suspiciousNote != null) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = ev.suspiciousNote,
                                    fontSize = 12.sp,
                                    fontWeight = if (isTopSuspicious) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isTopSuspicious) ColorDanger else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { onOpenAppSettings(ev.packageName) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Paksa Berhenti / Info", fontSize = 11.sp)
                                }

                                if (!ev.isSystemApp) {
                                    Button(
                                        onClick = { onUninstallApp(ev.packageName) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isTopSuspicious) ColorDanger else MaterialTheme.colorScheme.primary
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Copot Aplikasi", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tab 1: Dashboard Ringkasan & Status Keamanan
 */
@Composable
private fun DashboardTab(
    isScanning: Boolean,
    scanProgressCurrent: Int,
    scanProgressTotal: Int,
    scanCurrentAppName: String,
    summary: ScanSummary,
    scannedApps: List<ScannedAppInfo>,
    onStartScan: () -> Unit,
    onScanApkFile: () -> Unit,
    onNavigateToFilter: (AppFilterCategory) -> Unit,
    onInspectApp: (ScannedAppInfo) -> Unit,
    onUninstallApp: (String) -> Unit
) {
    val threats = remember(scannedApps) {
        scannedApps.filter { !it.isSystemApp && (it.riskLevel == RiskLevel.HIGH || it.riskLevel == RiskLevel.MEDIUM || it.isHiddenStealthApp) }
            .take(8)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ScanStatusBanner(
                isScanning = isScanning,
                progressCurrent = scanProgressCurrent,
                progressTotal = scanProgressTotal,
                currentAppName = scanCurrentAppName,
                summary = summary,
                onStartScan = onStartScan,
                onScanApkFile = onScanApkFile
            )
        }

        item {
            Text(
                text = "Kategori Deteksi Keamanan & Iklan",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Ketuk kartu di bawah untuk melihat daftar aplikasi pada tiap kategori:",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryStatCard(
                        modifier = Modifier.weight(1f),
                        title = "Risiko Tinggi",
                        count = summary.highRiskCount,
                        subtitle = "Adware / Berbahaya",
                        icon = Icons.Default.Warning,
                        accentColor = if (summary.highRiskCount > 0) ColorDanger else ColorSafe,
                        onClick = { onNavigateToFilter(AppFilterCategory.HIGH_RISK) }
                    )
                    SummaryStatCard(
                        modifier = Modifier.weight(1f),
                        title = "Aplikasi Siluman",
                        count = summary.hiddenAppsCount,
                        subtitle = "Tanpa Ikon Launcher",
                        icon = Icons.Default.VisibilityOff,
                        accentColor = if (summary.hiddenAppsCount > 0) ColorDanger else ColorSafe,
                        onClick = { onNavigateToFilter(AppFilterCategory.HIDDEN) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryStatCard(
                        modifier = Modifier.weight(1f),
                        title = "Pop-up Overlay",
                        count = summary.overlayAppsCount,
                        subtitle = "Tampil di Atas Layar",
                        icon = Icons.Default.Layers,
                        accentColor = if (summary.overlayAppsCount > 0) ColorWarning else ColorSafe,
                        onClick = { onNavigateToFilter(AppFilterCategory.POPUP_OVERLAY) }
                    )
                    SummaryStatCard(
                        modifier = Modifier.weight(1f),
                        title = "Berisi SDK Iklan",
                        count = summary.adSdkAppsCount,
                        subtitle = "Modul Iklan Tertanam",
                        icon = Icons.Default.BugReport,
                        accentColor = ColorLowRisk,
                        onClick = { onNavigateToFilter(AppFilterCategory.HAS_AD_SDK) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryStatCard(
                        modifier = Modifier.weight(1f),
                        title = "Sideload APK",
                        count = summary.sideloadedAppsCount,
                        subtitle = "Luar Play Store",
                        icon = Icons.Default.Android,
                        accentColor = if (summary.sideloadedAppsCount > 0) ColorWarning else ColorSafe,
                        onClick = { onNavigateToFilter(AppFilterCategory.SIDELOADED) }
                    )
                    SummaryStatCard(
                        modifier = Modifier.weight(1f),
                        title = "Total Dipindai",
                        count = summary.userAppsCount,
                        subtitle = "+${summary.systemAppsCount} Aplikasi Sistem",
                        icon = Icons.Default.CheckCircle,
                        accentColor = ColorSafe,
                        onClick = { onNavigateToFilter(AppFilterCategory.ALL) }
                    )
                }
            }
        }

        if (!isScanning && threats.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Aplikasi Paling Mencurigakan Ditemukan (${threats.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ColorDanger
                )
            }
            items(threats, key = { it.packageName }) { app ->
                ScannedAppCard(
                    app = app,
                    onClick = { onInspectApp(app) },
                    onUninstall = { onUninstallApp(app.packageName) }
                )
            }
        } else if (!isScanning && summary.totalScanned > 0) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = ColorSafe.copy(alpha = 0.1f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = ColorSafe,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Tidak Ada Adware Siluman Terdeteksi",
                                fontWeight = FontWeight.Bold,
                                color = ColorSafe
                            )
                            Text(
                                text = "Semua aplikasi pengguna memiliki ikon normal dan tidak ditemukan kombinasi adware agresif.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanStatusBanner(
    isScanning: Boolean,
    progressCurrent: Int,
    progressTotal: Int,
    currentAppName: String,
    summary: ScanSummary,
    onStartScan: () -> Unit,
    onScanApkFile: () -> Unit
) {
    val bannerColor = when {
        isScanning -> ColorDarkHeader
        summary.highRiskCount > 0 || summary.hiddenAppsCount > 0 -> Color(0xFF7F1D1D)
        summary.mediumRiskCount > 0 -> Color(0xFF78350F)
        else -> Color(0xFF064E3B)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = bannerColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            if (isScanning) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = Color(0xFF34D399),
                        strokeWidth = 3.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Memindai Aplikasi & Modul Iklan...",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Text(
                            text = "Memeriksa ($progressCurrent / $progressTotal): $currentAppName",
                            color = Color(0xFFCBD5E1),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                val progressFraction = if (progressTotal > 0) {
                    (progressCurrent.toFloat() / progressTotal.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = Color(0xFF34D399),
                    trackColor = Color.White.copy(alpha = 0.2f)
                )
            } else {
                val headline = when {
                    summary.criticalAppsCount > 0 ->
                        "Ditemukan ${summary.criticalAppsCount} Aplikasi Berbahaya / Adware!"
                    summary.mediumRiskCount > 0 ->
                        "Ditemukan ${summary.mediumRiskCount} Aplikasi Perlu Diwaspadai"
                    else ->
                        "Perangkat Anda Terpantau Aman"
                }
                Text(
                    text = headline,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${summary.userAppsCount} aplikasi pengguna & ${summary.systemAppsCount} aplikasi sistem telah dianalisis (${summary.scanDurationMs} ms).",
                    color = Color(0xFFE2E8F0),
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onStartScan,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF10B981),
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pindai Ulang", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = onScanApkFile,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cek File .APK")
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStatCard(
    modifier: Modifier = Modifier,
    title: String,
    count: Int,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = count.toString(),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    color = accentColor
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Tab 2: Detektor Semua Aplikasi dengan Filter
 */
@Composable
private fun DetectorListTab(
    isScanning: Boolean,
    scannedApps: List<ScannedAppInfo>,
    selectedFilter: AppFilterCategory,
    onFilterSelected: (AppFilterCategory) -> Unit,
    searchQuery: String,
    onSearchQueryChanged: (String) -> Unit,
    hideSystemApps: Boolean,
    onHideSystemAppsChanged: (Boolean) -> Unit,
    onInspectApp: (ScannedAppInfo) -> Unit,
    onUninstallApp: (String) -> Unit
) {
    val filteredApps = remember(scannedApps, selectedFilter, searchQuery, hideSystemApps) {
        val base = scannedApps.filter { app ->
            if (hideSystemApps && app.isSystemApp) return@filter false
            if (searchQuery.isNotBlank()) {
                val q = searchQuery.trim().lowercase()
                if (!app.appName.lowercase().contains(q) && !app.packageName.lowercase().contains(q)) {
                    return@filter false
                }
            }
            when (selectedFilter) {
                AppFilterCategory.ALL -> true
                AppFilterCategory.HIGH_RISK -> app.riskLevel == RiskLevel.HIGH
                AppFilterCategory.MEDIUM_RISK -> app.riskLevel == RiskLevel.MEDIUM
                AppFilterCategory.HIDDEN -> app.isHiddenStealthApp
                AppFilterCategory.POPUP_OVERLAY -> app.canDrawOverlays || app.requestsOverlayPermission
                AppFilterCategory.HAS_AD_SDK -> app.detectedAdSdks.isNotEmpty()
                AppFilterCategory.SIDELOADED -> app.isSideloaded
                AppFilterCategory.RECENTLY_INSTALLED -> true
            }
        }
        if (selectedFilter == AppFilterCategory.RECENTLY_INSTALLED) {
            base.sortedByDescending { it.firstInstallTime }
        } else {
            base
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChanged,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Cari nama aplikasi atau nama paket...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChanged("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Hapus")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppFilterCategory.entries.forEach { category ->
                    FilterChip(
                        selected = selectedFilter == category,
                        onClick = { onFilterSelected(category) },
                        label = { Text(category.label) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Menampilkan ${filteredApps.size} aplikasi",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Sembunyikan Sistem",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Switch(
                        checked = hideSystemApps,
                        onCheckedChange = onHideSystemAppsChanged
                    )
                }
            }
        }

        HorizontalDivider()

        if (isScanning && filteredApps.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (filteredApps.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = ColorSafe,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tidak ada aplikasi pada kategori \"${selectedFilter.label}\"",
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (hideSystemApps) {
                            "Coba ubah filter di atas atau matikan opsi 'Sembunyikan Sistem'."
                        } else {
                            "Coba ubah filter atau kata kunci pencarian di atas."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    ScannedAppCard(
                        app = app,
                        onClick = { onInspectApp(app) },
                        onUninstall = { onUninstallApp(app.packageName) }
                    )
                }
            }
        }
    }
}

/**
 * Scanned App Card with Real App Icon Image
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScannedAppCard(
    app: ScannedAppInfo,
    onClick: () -> Unit,
    onUninstall: () -> Unit
) {
    val badgeColor = when (app.riskLevel) {
        RiskLevel.HIGH -> ColorDanger
        RiskLevel.MEDIUM -> ColorWarning
        RiskLevel.LOW -> ColorLowRisk
        RiskLevel.SAFE -> ColorSafe
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Real App Icon!
                AppIconImage(
                    packageName = app.packageName,
                    size = 46.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.appName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = app.packageName,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = badgeColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "${app.riskLevel.badgeText} (${app.riskScore})",
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Warning tags row
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!app.isSystemApp && !app.hasLauncherIcon) {
                    SmallTagBadge(text = "Tanpa Ikon Launcher!", color = ColorDanger)
                }
                if (!app.isSystemApp && app.hasBlankOrSuspiciousName) {
                    SmallTagBadge(text = "Nama Kosong / Transparan!", color = ColorDanger)
                }
                if (app.canDrawOverlays) {
                    SmallTagBadge(text = "Overlay Pop-up Aktif", color = ColorDanger)
                } else if (app.requestsOverlayPermission) {
                    SmallTagBadge(text = "Izin Overlay", color = ColorWarning)
                }
                if (app.detectedAdSdks.isNotEmpty()) {
                    val adText = "${app.detectedAdSdks.size} SDK Iklan (${app.detectedAdSdks.first().name})"
                    SmallTagBadge(
                        text = adText,
                        color = if (app.detectedAdSdks.any { it.isAggressivePopUpSdk }) ColorDanger else ColorLowRisk
                    )
                }
                if (app.isSideloaded) {
                    SmallTagBadge(text = "Sideload APK", color = ColorWarning)
                }
                if (app.isDeviceAdminActive) {
                    SmallTagBadge(text = "Device Admin AKTIF", color = ColorDanger)
                } else if (app.isDeviceAdmin) {
                    SmallTagBadge(text = "Device Admin", color = ColorWarning)
                }
                if (app.isAccessibilityActive) {
                    SmallTagBadge(text = "Aksesibilitas AKTIF", color = ColorDanger)
                } else if (app.usesAccessibilityService) {
                    SmallTagBadge(text = "Aksesibilitas", color = ColorWarning)
                }
            }

            if (app.riskReasons.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "• ${app.riskReasons.first()}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sumber: ${app.installerDisplayName}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onClick) {
                        Text("Detail")
                    }
                    if (!app.isSystemApp) {
                        Button(
                            onClick = onUninstall,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (app.riskScore >= 30) ColorDanger else MaterialTheme.colorScheme.primary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteForever,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Copot", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallTagBadge(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.12f),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

/**
 * Tab 3: Panduan & Tips Pemblokiran Iklan
 */
@Composable
private fun RemovalGuideTab(
    onOpenDetectorWithFilter: (AppFilterCategory) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Panduan Mengatasi Iklan Pop-up Tiba-Tiba",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        GuideStepCard(
            number = "1",
            title = "Cek Pelacak Iklan Segera Setelah Iklan Muncul",
            description = "Saat Anda membuka aplikasi apapun lalu disela oleh iklan layar penuh, JANGAN tutup iklannya begitu saja. Segera tekan tombol Home / Recents, buka tab 'Pelacak Iklan' di aplikasi ini. Aplikasi pemicu iklan akan berada di urutan nomor satu."
        )

        GuideStepCard(
            number = "2",
            title = "Cek Aplikasi Siluman (Tanpa Ikon & Nama Kosong)",
            description = "Penyebab nomor 1 iklan pop-up yang muncul sendiri di HP adalah aplikasi APK luar Play Store yang menyembunyikan ikonnya setelah diinstal. Gunakan filter 'Tanpa Ikon (Siluman)' lalu tekan tombol Copot.",
            actionLabel = "Buka Filter Aplikasi Siluman",
            onAction = { onOpenDetectorWithFilter(AppFilterCategory.HIDDEN) }
        )

        GuideStepCard(
            number = "3",
            title = "Matikan Izin 'Tampil di Atas Aplikasi Lain' (Overlay)",
            description = "Aplikasi seperti pembersih RAM palsu, senter, atau pengunduh video sering meminta izin Overlay (SYSTEM_ALERT_WINDOW) untuk menembakkan iklan layar penuh saat Anda sedang membuka WhatsApp atau YouTube.",
            actionLabel = "Lihat Aplikasi Pemilik Izin Overlay",
            onAction = { onOpenDetectorWithFilter(AppFilterCategory.POPUP_OVERLAY) }
        )

        GuideStepCard(
            number = "4",
            title = "Gunakan DNS Pribadi Pemblokir Iklan (Tanpa Aplikasi Tambahan)",
            description = "Anda dapat memblokir server jaringan iklan dari seluruh aplikasi secara gratis melalui Pengaturan Android > Jaringan & Internet (atau Koneksi & Berbagi) > DNS Pribadi (Private DNS) > pilih 'Nama host penyedia DNS pribadi' dan ketik:\ndns.adguard-dns.com"
        )
    }
}

@Composable
private fun GuideStepCard(
    number: String,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(ColorDarkHeader),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = number,
                        color = Color(0xFF34D399),
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

/**
 * Dialog Detail Inspeksi Aplikasi
 */
@Composable
private fun AppDetailDialog(
    app: ScannedAppInfo,
    onDismiss: () -> Unit,
    onUninstall: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenOverlaySettings: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
    val badgeColor = when (app.riskLevel) {
        RiskLevel.HIGH -> ColorDanger
        RiskLevel.MEDIUM -> ColorWarning
        RiskLevel.LOW -> ColorLowRisk
        RiskLevel.SAFE -> ColorSafe
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!app.isFromApkFile) {
                    AppIconImage(packageName = app.packageName, size = 48.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Column {
                    if (app.isFromApkFile) {
                        SmallTagBadge(text = "HASIL PINDAI FILE .APK MENTAH", color = ColorLowRisk)
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Text(
                        text = app.appName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = "${app.packageName} (v${app.versionName})",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = badgeColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Skor Risiko: ${app.riskScore}/100 — ${app.riskLevel.label}",
                            color = badgeColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "Sumber Instalasi: ${app.installerDisplayName}",
                            fontSize = 12.sp
                        )
                        if (app.isFromApkFile && !app.apkFilePath.isNullOrBlank()) {
                            Text(
                                text = "File: ${app.apkFilePath}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!app.isFromApkFile && app.firstInstallTime > 0) {
                            Text(
                                text = "Diinstal: ${dateFormat.format(Date(app.firstInstallTime))}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (app.isDeviceAdminActive) {
                    Surface(
                        color = ColorDanger.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Perhatian: Device Admin sedang AKTIF pada aplikasi ini. Nonaktifkan terlebih dahulu di Pengaturan Keamanan sebelum mencopot.",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ColorDanger,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Text(
                    text = "Temuan & Alasan Analisis:",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                app.riskReasons.forEach { reason ->
                    Text(
                        text = "• $reason",
                        fontSize = 12.sp
                    )
                }

                if (app.detectedAdSdks.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = "SDK Jaringan Iklan Terdeteksi (${app.detectedAdSdks.size}):",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = ColorDanger
                    )
                    app.detectedAdSdks.forEach { sdk ->
                        Column(modifier = Modifier.padding(vertical = 2.dp)) {
                            Text(
                                text = "• ${sdk.name} (${sdk.matchedComponentCount} komponen)",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "  ${sdk.category}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (app.dangerousPermissions.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = "Izin Sensitif & Berbahaya (${app.dangerousPermissions.size}):",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    app.dangerousPermissions.forEach { perm ->
                        Column(modifier = Modifier.padding(vertical = 2.dp)) {
                            Text(
                                text = "• ${perm.title}",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "  ${perm.description}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (!app.isFromApkFile) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Info Aplikasi", fontSize = 12.sp)
                        }
                        if (app.canDrawOverlays || app.requestsOverlayPermission) {
                            OutlinedButton(
                                onClick = onOpenOverlaySettings,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Matikan Overlay", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!app.isFromApkFile && !app.isSystemApp) {
                Button(
                    onClick = onUninstall,
                    colors = ButtonDefaults.buttonColors(containerColor = ColorDanger)
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copot Aplikasi")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}
