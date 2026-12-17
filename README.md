# Phone Guardian

Aplikasi Android untuk memantau kondisi perangkat dan mengelola aplikasi lewat
**Shizuku** tanpa root. Semua tampilan dan pesan menggunakan Bahasa Indonesia.

Fitur utama:

- **Dasbor** — status Shizuku, baterai (persentase, suhu, pengisian), status termal,
  RAM/swap, pemakaian CPU, waktu aktif, dan daftar proses teratas (`top`).
- **Aplikasi** — daftar aplikasi pengguna/sistem, pencarian, filter status, lalu
  hentikan paksa / nonaktifkan / aktifkan dengan dialog konfirmasi.
- **Log** — riwayat tindakan (maksimal 300 entri, tersimpan lokal), status
  berhasil/gagal, pulihkan satu tindakan, pulihkan semua aplikasi yang
  dinonaktifkan lewat Phone Guardian, dan bersihkan log.
- **Setelan** — interval pembaruan data, ambang peringatan suhu, daftar paket inti
  yang dilindungi, dan informasi aplikasi.

Aplikasi **tidak meminta izin internet** dan tidak memakai iklan/analitik. Semua
data tersimpan di perangkat (`SharedPreferences`), dan `allowBackup` dimatikan.

## Prasyarat

- Android 12+ (minSdk 31, targetSdk 36).
- Aplikasi [Shizuku](https://shizuku.rikka.app/download/) terpasang dan sedang
  berjalan (lewat Wireless debugging/ADB atau root). Sui (Magisk) juga didukung
  otomatis oleh `ShizukuProvider`.
- JDK 21 dan Android SDK dengan platform **37** (compileSdk 37).
- Android Studio terbaru, atau build lewat CLI.

Buat `local.properties` (di-ignore Git, jangan di-commit):

```properties
sdk.dir=/absolute/path/to/Android/Sdk
```

Jika `sdk.dir` tidak diisi, Gradle memakai environment variable `ANDROID_HOME`.

## Menjalankan Shizuku

1. Instal dan buka aplikasi Shizuku.
2. Aktifkan **Wireless debugging** (opsi Pengembang), lalu jalankan Shizuku dari
   dalam aplikasinya (atau jalankan lewat `adb`/root).
3. Buka **Phone Guardian**.
4. Di kartu Shizuku pada Dasbor, tekan **Minta izin** lalu izinkan permintaan
   Shizuku. Jika Shizuku belum terdeteksi, tekan **Buka Shizuku** untuk
   menjalankannya terlebih dahulu.

Phone Guardian menjalankan perintah shell melalui **Shizuku UserService**
(`GuardianUserService`) yang berjalan sebagai proses terpisah dengan UID shell
(2000) atau root, tergantung bagaimana Shizuku dijalankan. Binder antara aplikasi
dan service ditulis manual di `data/IGuardianService.kt`, sehingga build tidak
memerlukan compiler AIDL.

## Keamanan dan peringatan

- Aksi **Hentikan paksa** dan **Nonaktifkan** membutuhkan izin Shizuku dan
  mengubah status aplikasi di perangkat. Gunakan dengan hati-hati.
- Paket inti (SystemUI, telepon, launcher, package installer, provider penting,
  Shizuku, Termux, dan Phone Guardian sendiri) dilindungi di
  `data/CriticalPackages.kt`: keduanya tidak bisa dihentikan paksa atau
  dinonaktifkan. Paket yang sedang nonaktif tetap bisa **diaktifkan** kembali.
- Menonaktifkan aplikasi sistem di luar daftar dilindungi bisa membuat sebagian
  fitur perangkat tidak berfungsi. Log dan tombol **Pulihkan** disediakan untuk
  membatalkan tindakan.
- Tombol **Pulihkan semua** hanya mengaktifkan kembali paket yang dinonaktifkan
  lewat Phone Guardian berdasarkan riwayat log.
- `GuardianUserService` dan interface bindernya di-keep oleh aturan R8 di
  `app/proguard-rules.pro`; jangan hapus aturan tersebut saat mengaktifkan minify.
- Jangan pernah commit `local.properties`, file keystore (`*.jks`), atau password.

## Perintah umum

```bash
# Build debug (applicationId com.ehan.phoneguardian.debug)
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug           # install ke device/emulator

# Test
./gradlew testDebugUnitTest      # unit test
./gradlew verifyRoborazziDebug   # unit test + verifikasi golden screenshot
./gradlew recordRoborazziDebug   # rekam/update golden setelah UI berubah
./gradlew connectedDebugAndroidTest  # instrumented test (butuh device)

# Lainnya
./gradlew lint
./gradlew assembleRelease        # butuh signing release, lihat di bawah
./gradlew bundleRelease          # AAB
```

Golden screenshot berada di `app/src/test/screenshots/` dan **di-commit** ke Git.
Jangan mengaktifkan mode record di `gradle.properties`; CI harus memverifikasi,
bukan menulis ulang golden. Pada push pertama setelah screenshot test ditambahkan,
CI akan merekam golden sekali dan mengunggahnya sebagai artifact untuk di-commit.

## Signing release

`assembleRelease`, `bundleRelease`, dan task packaging release lainnya membutuhkan
**empat** nilai berikut (set semua atau tidak sama sekali):

```properties
RELEASE_STORE_FILE=/absolute/path/to/release.jks
RELEASE_STORE_PASSWORD=...
RELEASE_KEY_ALIAS=...
RELEASE_KEY_PASSWORD=...
```

Sumber dibaca berurutan: environment variable → `~/.gradle/gradle.properties` →
`local.properties`. Path relatif diselesaikan dari root repository. Lihat
`local.properties.example`.

Membuat keystore baru:

```bash
keytool -genkeypair -v -keystore release.jks -alias upload \
  -keyalg RSA -keysize 2048 -validity 10000
```

Catatan:

- Jika signing release belum lengkap, build debug/test tetap jalan. Task packaging
  release akan gagal dengan pesan yang jelas supaya tidak menghasilkan APK unsigned.
- Android Studio **Generate Signed Bundle / APK** tetap didukung (signing di-inject
  oleh IDE).
- Untuk CI release, siapkan repository secrets:
  `RELEASE_KEYSTORE_BASE64`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`,
  `RELEASE_KEY_PASSWORD`. Isi keystore dengan `base64 -w0 release.jks`.

## Struktur proyek

```text
app/src/main/java/com/ehan/phoneguardian/
  MainActivity.kt              # entry point Compose
  GuardianViewModel.kt         # state UI, izin Shizuku, aksi, revert, restore all
  data/
    Models.kt                  # model state, AppEntry, ActionEntry, dll.
    ShizukuShell.kt            # bind UserService + eksekusi shell
    IGuardianService.kt        # binder manual + proxy
    GuardianUserService.kt     # service yang berjalan di proses Shizuku
    SystemMonitor.kt           # baterai, termal, RAM/swap, CPU, top processes
    PackageRepository.kt       # daftar aplikasi, status disabled, icon
    CriticalPackages.kt        # denylist paket inti
    ActionLogRepository.kt     # log JSON di SharedPreferences (maks. 300)
    SettingsRepository.kt      # interval refresh & ambang suhu
  ui/
    MainScreen.kt              # scaffold + bottom navigation 4 tab
    DashboardScreen.kt
    AppsScreen.kt
    LogScreen.kt
    SettingsScreen.kt
    Components.kt / Format.kt
    theme/                     # warna, tipografi, tema light/dark + dynamic color
app/src/main/res/values/strings.xml   # seluruh teks UI (Bahasa Indonesia)
app/src/debug/res/values/strings.xml   # override label build debug
app/src/test/                  # unit test, Robolectric, screenshot Roborazzi
app/src/androidTest/           # instrumented test
gradle/libs.versions.toml      # version catalog
.github/workflows/             # build-debug.yml, build-release.yml
```

## CI

- `.github/workflows/build-debug.yml` — berjalan otomatis saat push ke
  `main`/`master` atau manual. Menjalankan unit test/screenshot verification, lalu
  meng-upload APK debug.
- `.github/workflows/build-release.yml` — manual (`workflow_dispatch`). Membutuhkan
  secrets signing, memverifikasi signature APK dengan `apksigner`, dan meng-upload
  APK + `mapping.txt`.

Jika golden screenshot belum ada, workflow debug akan merekamnya sekali dan
meng-upload sebagai artifact. Unduh, commit ke `app/src/test/screenshots/`, lalu
run berikutnya akan memverifikasi.

## Catatan Robolectric di Termux/ARM

Robolectric 4.16 belum mendukung native runtime di Linux **aarch64** (Termux).
Unit/screenshot test akan gagal dengan pesan `native runtime is not supported` atau
`UnsatisfiedLinkError` di perangkat tersebut. Build APK (`assembleDebug`) tetap jalan.
Jalankan test di CI (Ubuntu x86_64) atau desktop x86_64.

## Troubleshooting

- **Shizuku tidak aktif** — pastikan Shizuku sudah dijalankan setelah reboot;
  wireless debugging mati setelah perangkat restart.
- **Izin ditolak** — buka aplikasi Shizuku → menu aplikasi terotorisasi, aktifkan
  izin untuk Phone Guardian.
- **Aksi gagal dengan "Layanan shell Shizuku belum terhubung"** — coba lagi setelah
  Shizuku stabil; service proses pertama kali butuh beberapa detik untuk start.
  Jika Shizuku di-restart, Phone Guardian akan menyambung ulang saat aksi berikutnya.
- **Status nonaktif tidak akurat** — tanpa izin Shizuku, daftar paket disabled tidak
  bisa dibaca lewat `pm list packages -d`; berikan izin lalu muat ulang tab Aplikasi.
