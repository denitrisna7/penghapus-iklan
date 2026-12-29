package id.deni.perisai

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import id.deni.perisai.ui.MainScreen
import kotlinx.coroutines.delay

private val PerisaiColorScheme = lightColorScheme(
    primary = Color(0xFF059669),
    onPrimary = Color.White,
    secondary = Color(0xFF0F172A),
    onSecondary = Color.White,
    background = Color(0xFFF8FAFC),
    surface = Color.White
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme(colorScheme = PerisaiColorScheme) {
                val lifecycleOwner = this@MainActivity
                val viewModel: PerisaiViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsState()

                val apkPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    if (uri != null) {
                        Toast.makeText(
                            this@MainActivity,
                            "Memindai file APK...",
                            Toast.LENGTH_SHORT
                        ).show()
                        viewModel.scanApkUri(uri) { errorMessage ->
                            Toast.makeText(
                                this@MainActivity,
                                errorMessage,
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }

                // Auto-refresh recent events every 2.5 seconds only while app is visible (STARTED)
                LaunchedEffect(lifecycleOwner) {
                    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                        while (true) {
                            viewModel.refreshPopupEvents()
                            delay(2500L)
                        }
                    }
                }

                // Refresh when returning from Settings or other apps
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            viewModel.refreshPopupEvents()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                // Listen for package install / uninstall / update events to automatically update list
                DisposableEffect(Unit) {
                    val pkgReceiver = object : BroadcastReceiver() {
                        override fun onReceive(context: Context?, intent: Intent?) {
                            val pkg = intent?.data?.schemeSpecificPart
                            val isReplacing = intent?.getBooleanExtra(Intent.EXTRA_REPLACING, false) == true
                            val isReplacingRemoval = intent?.action == Intent.ACTION_PACKAGE_REMOVED && isReplacing
                            viewModel.onPackageChanged(pkg, isReplacingRemoval)
                        }
                    }
                    val filter = IntentFilter().apply {
                        addAction(Intent.ACTION_PACKAGE_ADDED)
                        addAction(Intent.ACTION_PACKAGE_REMOVED)
                        addAction(Intent.ACTION_PACKAGE_REPLACED)
                        addAction(Intent.ACTION_PACKAGE_CHANGED)
                        addDataScheme("package")
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        registerReceiver(pkgReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                    } else {
                        registerReceiver(pkgReceiver, filter)
                    }
                    onDispose {
                        unregisterReceiver(pkgReceiver)
                    }
                }

                MainScreen(
                    isScanning = uiState.isScanning,
                    isScanningApk = uiState.isScanningApk,
                    scanProgressCurrent = uiState.scanProgressCurrent,
                    scanProgressTotal = uiState.scanProgressTotal,
                    scanCurrentAppName = uiState.scanCurrentAppName,
                    scannedApps = uiState.scannedApps,
                    scanSummary = uiState.scanSummary,
                    apkFileScanResult = uiState.apkFileScanResult,
                    onDismissApkScanResult = { viewModel.dismissApkScanResult() },
                    hasUsageAccess = uiState.hasUsageAccess,
                    recentEvents = uiState.recentEvents,
                    lastRefreshedAt = uiState.lastRefreshedAt,
                    selectedTab = uiState.selectedTab,
                    onSelectTab = { viewModel.selectTab(it) },
                    selectedFilter = uiState.selectedFilter,
                    onFilterSelected = { viewModel.selectFilter(it) },
                    searchQuery = uiState.searchQuery,
                    onSearchQueryChanged = { viewModel.updateSearchQuery(it) },
                    hideSystemApps = uiState.hideSystemApps,
                    onHideSystemAppsChanged = { viewModel.setHideSystemApps(it) },
                    inspectedApp = uiState.inspectedApp,
                    onInspectApp = { viewModel.inspectApp(it) },
                    onTriggerRescan = { viewModel.performFullScan() },
                    onPickApkFileToScan = {
                        try {
                            apkPickerLauncher.launch(
                                arrayOf("application/vnd.android.package-archive", "*/*")
                            )
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(
                                this@MainActivity,
                                "Pengelola file tidak ditemukan di perangkat ini.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    onRefreshRecentPopupEvents = { viewModel.refreshPopupEvents() },
                    onRequestUsageAccessSettings = { openUsageAccessSettings() },
                    onUninstallApp = { pkg -> uninstallPackage(pkg) },
                    onOpenAppSettings = { pkg -> openAppDetailsSettings(pkg) },
                    onOpenOverlaySettings = { pkg -> openOverlayPermissionSettings(pkg) }
                )
            }
        }
    }

    private fun uninstallPackage(packageName: String) {
        try {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        } catch (_: Exception) {
            openAppDetailsSettings(packageName)
        }
    }

    private fun openAppDetailsSettings(packageName: String) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "Tidak dapat membuka pengaturan aplikasi.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openOverlayPermissionSettings(packageName: String) {
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        } catch (_: Exception) {
            openAppDetailsSettings(packageName)
        }
    }

    private fun openUsageAccessSettings() {
        try {
            val intent = Intent(
                Settings.ACTION_USAGE_ACCESS_SETTINGS,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(
                    this,
                    "Buka Pengaturan > Keamanan > Akses Penggunaan secara manual.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
