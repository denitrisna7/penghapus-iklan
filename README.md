# PerisaiApp (Penghapus Iklan)

Aplikasi Android berbasis **Kotlin + Jetpack Compose** untuk melacak aplikasi pemicu iklan pop-up secara real-time, memindai aplikasi terinstal maupun file `.apk` mentah, serta mendeteksi indikasi adware, aplikasi siluman (*hidden launcher*), dan penyalahgunaan izin sensitif.

## Fitur Utama

- **Pelacak Iklan Real-Time (`PopupAdTracker`)**: Menggunakan `UsageStatsManager` untuk menampilkan urutan aplikasi terakhir yang muncul di layar depan (4 jam terakhir), mempertahankan tangkapan *Ad Activity* meskipun tertutup layar lain, menghitung frekuensi 1 jam terakhir secara akurat, dan menyaring *noise* launcher bawaan sistem / SystemUI.
- **Pemindai Keamanan & Adware (`SecurityScannerEngine`)**:
  - Deteksi aplikasi tersembunyi (tanpa ikon launcher atau nama kosong / karakter Unicode tak terlihat seperti `\u200B`, `\u2800`, `\u3164`, `\uFEFF`).
  - Deteksi SDK jaringan iklan (AirPush, Leadbolt, Start.io, Mintegral, Pangle, AppNext, AppLovin, IronSource, Unity Ads, Vungle, Chartboost, InMobi, Meta Audience Network, AdColony, Yandex, AdMob) dengan pencocokan batas paket (*dot-boundary*).
  - Deteksi hak istimewa khusus baik yang **dideklarasikan** maupun yang **aktif** (Device Admin, Accessibility Service, Notification Listener).
  - Deteksi sumber instalasi (Google Play Store, store resmi OEM, maupun *sideload* via WhatsApp, Telegram, browser, atau ADB).
  - Pemeriksaan file `.apk` eksternal sebelum diinstal melalui Storage Access Framework.
- **Detektor & Filter**: Filter berdasarkan Risiko Tinggi, Waspada, Tanpa Ikon (Siluman), Pop-up Overlay, SDK Iklan, Luar Play Store, dan Baru Diinstal.
- **Panduan Pemblokiran Iklan**: Langkah praktis mengatasi iklan pop-up dan pengaturan Private DNS.

## Izin Android yang Digunakan

| Izin | Tujuan |
|---|---|
| `QUERY_ALL_PACKAGES` | Memindai seluruh aplikasi terinstal pada Android 11+ (API 30+). |
| `REQUEST_DELETE_PACKAGES` | Membuka dialog sistem untuk mencopot aplikasi yang terdeteksi berisiko. |
| `PACKAGE_USAGE_STATS` | *(Opsional, diaktifkan manual)* Melacak aktivitas layar depan untuk menangkap aplikasi pemicu iklan pop-up. |

## Persyaratan Build

- **JDK 17 atau JDK 21** (set `JAVA_HOME` sesuai lokasi JDK di mesin Anda; jangan gunakan JDK 25 untuk Gradle 8.10.2).
- **Android SDK** dengan `compileSdk = 35` (`minSdk = 24`, `targetSdk = 35`).
- File `local.properties` lokal dengan `sdk.dir=/path/to/android-sdk` (sudah di-ignore oleh Git).

## Perintah Build, Test, & Lint

```bash
# Menjalankan unit test, Android Lint, dan build debug APK
JAVA_HOME=/path/to/jdk-21 ./gradlew test lintDebug assembleDebug --console=plain
```

Output:
- APK Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Laporan Lint: `app/build/reports/lint-results-debug.html`
- Laporan Test: `app/build/reports/tests/`

## Catatan Keamanan

- `android:allowBackup="false"` untuk mencegah pencadangan state lokal yang tidak diperlukan.
- File keystore (`*.jks`, `*.keystore`), hasil build (`*.apk`, `*.aab`), dan `local.properties` dikecualikan lewat `.gitignore`.
- Konfigurasi signing `release` saat ini masih memakai `debug` signing config untuk keperluan pengujian instalasi lokal. Sebelum distribusi produksi, gunakan keystore rilis terpisah.
