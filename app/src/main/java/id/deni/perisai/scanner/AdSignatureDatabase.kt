package id.deni.perisai.scanner

import id.deni.perisai.model.AdSdkMatch
import id.deni.perisai.model.PermissionFinding

object AdSignatureDatabase {

    data class AdSdkRule(
        val name: String,
        val category: String,
        val isAggressivePopUpSdk: Boolean,
        val prefixes: List<String>
    )

    val AD_SDK_RULES: List<AdSdkRule> = listOf(
        AdSdkRule(
            name = "AirPush / Push Adware",
            category = "Adware Pop-up & Notifikasi Agresif",
            isAggressivePopUpSdk = true,
            prefixes = listOf("com.airpush", "com.Airplay", "com.apsalar", "com.senddroid")
        ),
        AdSdkRule(
            name = "Leadbolt Adware",
            category = "Adware Overlay & Iklan Layar Penuh",
            isAggressivePopUpSdk = true,
            prefixes = listOf("com.leadbolt", "com.apptracker")
        ),
        AdSdkRule(
            name = "Start.io (StartApp)",
            category = "Jaringan Iklan Interstitial & Pop-up",
            isAggressivePopUpSdk = true,
            prefixes = listOf("com.startapp.sdk", "com.startapp.android")
        ),
        AdSdkRule(
            name = "Mintegral (Mobvista)",
            category = "Jaringan Iklan Video & Interstitial Agresif",
            isAggressivePopUpSdk = true,
            prefixes = listOf("com.mbridge.msdk", "com.mobvista.msdk")
        ),
        AdSdkRule(
            name = "Pangle (ByteDance OpenAdSDK)",
            category = "Jaringan Iklan Layar Penuh / Reward",
            isAggressivePopUpSdk = true,
            prefixes = listOf("com.bytedance.sdk.openadsdk", "com.bytedance.sdk.adnet")
        ),
        AdSdkRule(
            name = "AppNext",
            category = "Rekomendasi Aplikasi & Pop-up Iklan",
            isAggressivePopUpSdk = true,
            prefixes = listOf("com.appnext.ads", "com.appnext.core", "com.appnext.banners")
        ),
        AdSdkRule(
            name = "AppLovin MAX",
            category = "Mediasi Iklan Layar Penuh",
            isAggressivePopUpSdk = false,
            prefixes = listOf("com.applovin.sdk", "com.applovin.adview", "com.applovin.mediation")
        ),
        AdSdkRule(
            name = "IronSource (LevelPlay)",
            category = "Mediasi Iklan Interstitial",
            isAggressivePopUpSdk = false,
            prefixes = listOf("com.ironsource.mediationsdk", "com.ironsource.sdk.controller")
        ),
        AdSdkRule(
            name = "Unity Ads",
            category = "Jaringan Iklan Video",
            isAggressivePopUpSdk = false,
            prefixes = listOf("com.unity3d.services.ads", "com.unity3d.ads")
        ),
        AdSdkRule(
            name = "Vungle (Liftoff)",
            category = "Jaringan Iklan Video Layar Penuh",
            isAggressivePopUpSdk = false,
            prefixes = listOf("com.vungle.warren", "com.vungle.ads")
        ),
        AdSdkRule(
            name = "Chartboost",
            category = "Iklan Interstitial & Pop-up",
            isAggressivePopUpSdk = false,
            prefixes = listOf("com.chartboost.sdk")
        ),
        AdSdkRule(
            name = "InMobi",
            category = "Jaringan Iklan Mobile",
            isAggressivePopUpSdk = false,
            prefixes = listOf("com.inmobi.ads", "com.inmobi.rendering")
        ),
        AdSdkRule(
            name = "Meta Audience Network",
            category = "Jaringan Iklan Facebook/Meta",
            isAggressivePopUpSdk = false,
            prefixes = listOf("com.facebook.ads")
        ),
        AdSdkRule(
            name = "AdColony / Digital Turbine",
            category = "Jaringan Iklan Video",
            isAggressivePopUpSdk = false,
            prefixes = listOf("com.adcolony.sdk", "com.fyber.inneractive")
        ),
        AdSdkRule(
            name = "Yandex Mobile Ads",
            category = "Jaringan Iklan Interstitial",
            isAggressivePopUpSdk = false,
            prefixes = listOf("com.yandex.mobile.ads")
        ),
        AdSdkRule(
            name = "Google AdMob",
            category = "Jaringan Iklan Standar Google",
            isAggressivePopUpSdk = false,
            prefixes = listOf("com.google.android.gms.ads", "com.google.ads.mediation")
        )
    )

    data class PermissionRule(
        val permission: String,
        val title: String,
        val description: String,
        val weight: Int
    )

    val DANGEROUS_PERMISSIONS: Map<String, PermissionRule> = listOf(
        PermissionRule(
            permission = "android.permission.SYSTEM_ALERT_WINDOW",
            title = "Tampil di Atas Aplikasi Lain (Overlay Pop-up)",
            description = "Dapat menampilkan jendela iklan pop-up di atas layar kapan saja atau membuat layar jebakan (clickjacking).",
            weight = 22
        ),
        PermissionRule(
            permission = "android.permission.REQUEST_INSTALL_PACKAGES",
            title = "Instal Aplikasi Lain (Dropper APK)",
            description = "Dapat memicu instalasi APK tambahan (adware/malware lain) dari luar Play Store.",
            weight = 20
        ),
        PermissionRule(
            permission = "android.permission.USE_FULL_SCREEN_INTENT",
            title = "Layar Penuh Otomatis (Full-Screen Intent)",
            description = "Dapat menyalakan layar dan memunculkan tampilan layar penuh secara tiba-tiba (sering disalahgunakan untuk iklan layar kunci).",
            weight = 14
        ),
        PermissionRule(
            permission = "android.permission.RECEIVE_SMS",
            title = "Menerima & Membaca SMS Masuk (OTP)",
            description = "Berisiko menyadap kode OTP perbankan atau berlangganan SMS premium tanpa izin.",
            weight = 18
        ),
        PermissionRule(
            permission = "android.permission.READ_SMS",
            title = "Membaca Seluruh Kotak Masuk SMS",
            description = "Dapat membaca pesan SMS pribadi dan kode verifikasi rahasia.",
            weight = 18
        ),
        PermissionRule(
            permission = "android.permission.SEND_SMS",
            title = "Mengirim SMS Otomatis",
            description = "Dapat mengirim SMS ke nomor berbayar atau menyebarkan tautan phishing ke kontak.",
            weight = 18
        ),
        PermissionRule(
            permission = "android.permission.READ_CALL_LOG",
            title = "Membaca Riwayat Panggilan Telepon",
            description = "Mengakses daftar nomor yang menelepon atau dihubungi.",
            weight = 12
        ),
        PermissionRule(
            permission = "android.permission.PROCESS_OUTGOING_CALLS",
            title = "Memantau / Mengalihkan Panggilan Keluar",
            description = "Dapat mendeteksi dan membelokkan panggilan telepon keluar.",
            weight = 15
        ),
        PermissionRule(
            permission = "android.permission.RECEIVE_BOOT_COMPLETED",
            title = "Berjalan Otomatis Saat HP Menyala",
            description = "Aplikasi langsung aktif di latar belakang setiap kali perangkat di-restart.",
            weight = 8
        ),
        PermissionRule(
            permission = "android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS",
            title = "Abaikan Penghemat Baterai (Tetap Hidup di Background)",
            description = "Mencegah sistem Android menghentikan layanan latar belakang aplikasi.",
            weight = 10
        ),
        PermissionRule(
            permission = "android.permission.CAMERA",
            title = "Akses Kamera",
            description = "Dapat mengambil foto atau video.",
            weight = 6
        ),
        PermissionRule(
            permission = "android.permission.RECORD_AUDIO",
            title = "Akses Mikrofon (Rekam Suara)",
            description = "Dapat merekam percakapan atau suara di sekitar perangkat.",
            weight = 8
        ),
        PermissionRule(
            permission = "android.permission.ACCESS_FINE_LOCATION",
            title = "Lokasi GPS Presisi",
            description = "Melacak titik koordinat lokasi perangkat secara akurat.",
            weight = 6
        ),
        PermissionRule(
            permission = "android.permission.READ_CONTACTS",
            title = "Membaca Daftar Kontak",
            description = "Mengambil seluruh nomor telepon dan nama di buku kontak.",
            weight = 8
        ),
        PermissionRule(
            permission = "android.permission.MANAGE_EXTERNAL_STORAGE",
            title = "Akses Penuh Seluruh File Penyimpanan",
            description = "Dapat membaca, mengubah, atau menghapus seluruh file di memori internal.",
            weight = 15
        )
    ).associateBy { it.permission }

    /**
     * Scans component class names (Activities, Services, Receivers, Providers) against known Ad SDK prefixes.
     */
    fun detectAdSdks(componentNames: Collection<String>): List<AdSdkMatch> {
        if (componentNames.isEmpty()) return emptyList()
        val distinctComponents = componentNames.distinct()
        val results = mutableListOf<AdSdkMatch>()

        for (rule in AD_SDK_RULES) {
            val matchingComponents = distinctComponents.filter { compName ->
                rule.prefixes.any { prefix ->
                    compName.startsWith("$prefix.", ignoreCase = true) ||
                        compName.equals(prefix, ignoreCase = true)
                }
            }
            if (matchingComponents.isNotEmpty()) {
                results.add(
                    AdSdkMatch(
                        name = rule.name,
                        category = rule.category,
                        isAggressivePopUpSdk = rule.isAggressivePopUpSdk,
                        matchedComponentCount = matchingComponents.size,
                        sampleComponents = matchingComponents.take(4)
                    )
                )
            }
        }
        return results.sortedWith(
            compareByDescending<AdSdkMatch> { it.isAggressivePopUpSdk }
                .thenByDescending { it.matchedComponentCount }
        )
    }

    /**
     * Evaluates requested permissions against our dangerous permissions database.
     */
    fun evaluatePermissions(requestedPermissions: Array<String>?): List<PermissionFinding> {
        if (requestedPermissions.isNullOrEmpty()) return emptyList()
        return requestedPermissions.distinct().mapNotNull { perm ->
            DANGEROUS_PERMISSIONS[perm]?.let { rule ->
                PermissionFinding(
                    permission = rule.permission,
                    title = rule.title,
                    description = rule.description,
                    weight = rule.weight
                )
            }
        }.sortedByDescending { it.weight }
    }

    /**
     * Checks if a non-system app uses a deceptive package name that mimics core system/Google services.
     */
    fun isMasqueradingPackageName(packageName: String, isSystemApp: Boolean): Boolean {
        if (isSystemApp) return false
        val lower = packageName.lowercase()
        val deceptivePrefixes = listOf(
            "com.android.system",
            "com.google.android.system",
            "com.android.updater",
            "com.android.security",
            "com.samsung.android.security",
            "com.android.vending.billing",
            "com.google.service"
        )
        return deceptivePrefixes.any { lower.startsWith(it) }
    }
}
