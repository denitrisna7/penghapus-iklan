package id.deni.perisai

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.deni.perisai.model.RecentAppActivityEvent
import id.deni.perisai.model.ScanSummary
import id.deni.perisai.model.ScannedAppInfo
import id.deni.perisai.scanner.PopupAdTracker
import id.deni.perisai.scanner.SecurityScannerEngine
import id.deni.perisai.ui.AppFilterCategory
import id.deni.perisai.ui.clearAppIconCache
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PerisaiUiState(
    val isScanning: Boolean = false,
    val isScanningApk: Boolean = false,
    val scanProgressCurrent: Int = 0,
    val scanProgressTotal: Int = 0,
    val scanCurrentAppName: String = "",
    val scannedApps: List<ScannedAppInfo> = emptyList(),
    val scanSummary: ScanSummary = ScanSummary(),
    val apkFileScanResult: ScannedAppInfo? = null,
    val hasUsageAccess: Boolean = false,
    val recentEvents: List<RecentAppActivityEvent> = emptyList(),
    val lastRefreshedAt: Long = 0L,
    val selectedTab: Int = 0,
    val selectedFilter: AppFilterCategory = AppFilterCategory.ALL,
    val searchQuery: String = "",
    val hideSystemApps: Boolean = true,
    val inspectedApp: ScannedAppInfo? = null
)

class PerisaiViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(
        PerisaiUiState(
            hasUsageAccess = PopupAdTracker.hasUsageStatsPermission(application)
        )
    )
    val uiState: StateFlow<PerisaiUiState> = _uiState.asStateFlow()

    @Volatile
    private var pendingRescan = false

    @Volatile
    private var isRefreshingEvents = false

    init {
        refreshPopupEvents()
        performFullScan()
    }

    fun selectTab(tab: Int) {
        _uiState.update { it.copy(selectedTab = tab) }
        if (tab == 0) {
            refreshPopupEvents()
        }
    }

    fun selectFilter(filter: AppFilterCategory) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setHideSystemApps(hide: Boolean) {
        _uiState.update { it.copy(hideSystemApps = hide) }
    }

    fun inspectApp(app: ScannedAppInfo?) {
        _uiState.update { it.copy(inspectedApp = app) }
    }

    fun dismissApkScanResult() {
        _uiState.update { it.copy(apkFileScanResult = null) }
    }

    fun performFullScan() {
        if (_uiState.value.isScanning) {
            pendingRescan = true
            return
        }
        val appContext = getApplication<Application>()
        _uiState.update {
            it.copy(
                isScanning = true,
                scanProgressCurrent = 0,
                scanProgressTotal = 0,
                scanCurrentAppName = "Menyiapkan pemindai..."
            )
        }

        viewModelScope.launch {
            var lastProgressEmitMs = 0L
            try {
                val (apps, summary) = SecurityScannerEngine.scanInstalledApps(
                    context = appContext,
                    includeSystemApps = true,
                    onProgress = { cur, tot, name ->
                        val now = SystemClock.elapsedRealtime()
                        if (cur == 1 || cur == tot || (now - lastProgressEmitMs) >= 50L) {
                            lastProgressEmitMs = now
                            _uiState.update {
                                it.copy(
                                    scanProgressCurrent = cur,
                                    scanProgressTotal = tot,
                                    scanCurrentAppName = name
                                )
                            }
                        }
                    }
                )
                _uiState.update { current ->
                    val updatedInspected = current.inspectedApp?.let { inspected ->
                        apps.find { it.packageName == inspected.packageName }
                    }
                    current.copy(
                        scannedApps = apps,
                        scanSummary = summary,
                        inspectedApp = updatedInspected,
                        isScanning = false
                    )
                }
                refreshPopupEvents(apps)
            } catch (_: Exception) {
                _uiState.update { it.copy(isScanning = false) }
            } finally {
                if (_uiState.value.isScanning) {
                    _uiState.update { it.copy(isScanning = false) }
                }
                if (pendingRescan) {
                    pendingRescan = false
                    performFullScan()
                }
            }
        }
    }

    fun refreshPopupEvents(currentApps: List<ScannedAppInfo> = _uiState.value.scannedApps) {
        val appContext = getApplication<Application>()
        val hasAccess = PopupAdTracker.hasUsageStatsPermission(appContext)
        if (!hasAccess) {
            _uiState.update {
                it.copy(
                    hasUsageAccess = false,
                    recentEvents = emptyList(),
                    lastRefreshedAt = System.currentTimeMillis()
                )
            }
            return
        }

        if (isRefreshingEvents) return
        isRefreshingEvents = true

        _uiState.update { it.copy(hasUsageAccess = true) }
        viewModelScope.launch {
            try {
                val map = currentApps.associateBy { it.packageName }
                val events = PopupAdTracker.getRecentForegroundApps(
                    context = appContext,
                    scannedMap = map
                )
                _uiState.update {
                    it.copy(
                        recentEvents = events,
                        lastRefreshedAt = System.currentTimeMillis()
                    )
                }
            } finally {
                isRefreshingEvents = false
            }
        }
    }

    fun scanApkUri(uri: Uri, onError: (String) -> Unit) {
        if (_uiState.value.isScanningApk) return
        val appContext = getApplication<Application>()
        _uiState.update { it.copy(isScanningApk = true) }
        viewModelScope.launch {
            try {
                val result = SecurityScannerEngine.scanApkArchiveUri(
                    context = appContext,
                    uri = uri
                )
                if (result != null) {
                    _uiState.update { it.copy(apkFileScanResult = result) }
                } else {
                    onError("Gagal membaca file APK. Pastikan file .apk valid.")
                }
            } catch (_: Exception) {
                onError("Terjadi kesalahan saat memindai file APK.")
            } finally {
                _uiState.update { it.copy(isScanningApk = false) }
            }
        }
    }

    fun onPackageChanged(packageName: String?, isReplacingRemoval: Boolean) {
        if (isReplacingRemoval) return
        clearAppIconCache(packageName)
        performFullScan()
    }
}
