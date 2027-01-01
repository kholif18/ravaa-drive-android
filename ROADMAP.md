# Roadmap — Ravaa Drive Android (Migrasi Server v2)

**Konsep:** Client Android untuk Ravaa Drive v2 (server Rust di repo
`ravaa-drive-rs`). Auth `Authorization: Bearer ravaa_...` dari
`POST /api/auth/mobile-login`. UI/UX mengikuti skill lokal
`google-drive-android-ui` (pola Material 3 ala Google Drive Android,
dibangun dengan komponen sendiri — bukan menyalin aset Google).

**Riwayat singkat:** aplikasi ini pertama dibangun untuk server v1
(single repo, port 2713) dan Phase lama (fondasi Hilt/Retrofit, Drive UI
core, upload chunk + offline) sudah dikerjakan untuk API tersebut.
Server Rust v2 me-mirror kontrak yang sama, jadi sebagian besar endpoint
tetap kompatibel. Roadmap ini menggantikan Phase 0–3 lama: fokusnya
migrasi lapisan data ke v2, penyeragaman UI/UX, lalu rilis APK.

## Fase 0 — Audit kompatibilitas v2

- [x] Clone dan inventaris repo (Kotlin, Compose, Hilt, Retrofit/OkHttp,
      Room, WorkManager, Coil).
- [x] Verifikasi endpoint utama sudah ada di server v2: auth
      (`mobile-login`, `token`, `me`), files/folders, search, shared,
      starred, recent, trash, storage-stats, chunk upload.
- [x] Bekukan daftar selisih v1→v2 sebagai backlog Fase 2 (restore versi,
      `fileSize` string, metadata shared, upload `mode`/409, token).
      Hasil: `docs/AUDIT-V2.md` — cocok vs beda (B1–B9) vs dormant,
      dibandingkan ke route Rust nyata di `~/Projects/ravaa-drive-rs`.

**Selesai bila:** daftar endpoint, model data, auth, upload/download, dan
sync yang sudah cocok maupun belum cocok terdokumentasi.

## Fase 1 — Lingkungan build

Lingkungan aktual di mesin dev (dipasang user-local, tanpa sudo):
Temurin JDK 21.0.13 di `~/.local/jdks/jdk-21.0.13.1+2`, Gradle 8.7 di
`~/gradle/gradle-8.7`, Android SDK di `~/Android/Sdk` (platform 34,
build-tools 34.0.0, platform-tools), `sdk.dir` di `local.properties`
(gitignore). JDK sistem (27) **tidak** dipakai — build selalu dengan
`JAVA_HOME=$HOME/.local/jdks/jdk-21.0.13.1+2 ./gradlew ...`.
`org.gradle.java.home=/opt/android-studio/jbr` dihapus dari
`gradle.properties` (path mesin, tidak valid di sini).

- [x] Gunakan JDK 21 untuk menjalankan Gradle (target bytecode tetap 17 di
      `build.gradle.kts`; AGP 8.5.2 + Kotlin 1.9.22 terverifikasi jalan di
      atasnya). JDK 17 tidak dipasang terpisah.
- [x] Pasang Android SDK Platform 34 dan build-tools yang cocok.
- [x] Tambahkan atau generate Gradle Wrapper (digenerate: `gradlew` +
      `gradle/wrapper/`, Gradle 8.7; terverifikasi bisa build).
- [x] Jalankan `assembleDebug` hijau sebelum perubahan perilaku
      (sistem Gradle 8.7 maupun `./gradlew` — BUILD SUCCESSFUL, hanya
      warning deprecation).
- [ ] Simpan release keystore di luar repo; keystore dan kata sandinya
      tidak pernah di-commit. (Proteksi `.gitignore` untuk
      `*.jks`/`*.keystore`/`*.p12`/`key.properties` sudah masuk; pembuatan
      keystore fisik tetap di Fase 6.)

**Selesai bila:** APK debug berhasil dibangun tanpa perubahan kode aplikasi.

## Fase 2 — Migrasi lapisan data ke API v2

Selesai dikerjakan terhadap backlog audit B1–B9 (`docs/AUDIT-V2.md`),
terverifikasi build + unit test + smoke runtime ke server Rust lokal
(DB sandbox, lihat catatan verifikasi di AUDIT-V2).

- [x] Perbaiki endpoint restore versi menjadi
      `POST /api/files/{id}/versions/{versionId}/restore` (respons
      `data{file}` dimodelkan sebagai `FileDetail`).
- [x] Tambahkan deserializer angka yang lenient untuk `fileSize` dan
      field numerik lain (`data/api/GsonFactory.kt`, terdaftar di Retrofit;
      server v2 mengirim angka besar sebagai string). Unit test bentuk
      nyata di `GsonFactoryTest` (7 test hijau).
- [x] Lengkapi model Shared with me dengan `share`, `permission`,
      `sharedBy`, dan `_count` folder (`ShareMeta`/`ShareUser`/`FolderCount`;
      subtitle baris menampilkan "Shared by … • permission", listing biasa
      menampilkan tanda "Shared" dari `shared/shareTypes`).
- [x] Samakan upload dengan kontrak v2: kirim field `mode` dan tangani
      HTTP 409 untuk nama duplikat (dialog Overwrite/Keep both/Cancel di
      `UploadWidget`; nama diambil dari `conflict.name`).
- [x] Verifikasi download memakai `/raw`, detail file
      (`GET /api/files/{id}`), search, photos, recent, starred, trash,
      dan storage-stats terhadap route Rust (audit statis + runtime curl;
      khusus `photos`: gate plugin per-user di server membalas
      `success:false` bila plugin nonaktif — perilaku server).
- [x] Pindahkan token dari DataStore biasa ke penyimpanan terenkripsi
      berbasis Android Keystore (AES-256/GCM, `TokenDataStore`), termasuk
      migrasi otomatis token plaintext lama (init + setiap saveSession).
- [x] Pastikan error tampil sebagai pesan Inggris singkat dengan aksi
      Retry bila relevan; tidak ada stacktrace mentah ke pengguna
      (`util/ErrorMessages`, dipakai DriveViewModel + UploadViewModel;
      snackbar Drive kini punya aksi Retry, item upload error punya tombol
      retry). Sentinel `SESSION_EXPIRED` untuk 401 dipertahankan.

**Selesai bila:** login, listing folder, search, download, upload,
rename, trash, restore versi, shared, dan storage stats berjalan
terhadap server v2 lokal. → terpenuhi di level API (smoke curl ke server
Rust lokal, semua alur di atas 200 termasuk restore path kanonik dan
shared enrichment). Uji di perangkat fisik tetap bagian Fase 5.

## Fase 3 — UI/UX ala Google Drive Android

Mengikuti skill `google-drive-android-ui` secara penuh. Dikerjakan
1 Januari 2027; build + unit test hijau. Tema: **dark+light mengikuti
sistem** (`Theme.kt` LightScheme + DarkScheme; `GlassBackground`/
`glass_card` sadar tema; 121 `Color.White` hardcoded diganti token
`colorScheme.onSurface`, kecuali Viewer media yang memang berlatar hitam).

- [x] App shell: drawer + top app bar + navigation bar konsisten;
      breadcrumb folder bisa di-scroll dan tidak hilang saat scroll
      (sudah ada — breadcrumb di luar LazyColumn, terverifikasi di kode;
      bar/drawer mengikuti token `surface` tema).
- [x] Daftar berkas datar model baris sentuh besar (bukan kartu per item),
      folder didahulukan; grid memakai kartu thumbnail (list: `.glassCard`
      per item dihapus, baris ≥56dp, leading 40dp, overflow 48dp; grid
      tetap kartu). Target sentuh header/selection 36–44dp → 48dp.
- [x] FAB `+` membuka bottom sheet (Upload file/folder, New folder).
      Upload folder via SAF belum ada — picker berkas + New folder saja,
      sesuai opsi skill "(bila lewat SAF)".
- [x] Detail, Share, dan Versions memakai bottom sheet; Move memakai
      dialog daftar folder; Trash memakai snackbar + Undo (baru: Undo dari
      detail & selection memakai bulk restore `PATCH /api/files/trash`,
      yang juga memperbaiki restore **folder** di layar Trash).
- [x] Selection mode lewat long-press (top bar aksi massal: kini Download,
      Star, Share/Move untuk 1 item, Trash+Undo; Back keluar selection).
- [x] Keadaan loading (skeleton), kosong, offline (chip outbox), dan
      error (snackbar + Retry) tersedia di setiap layar daftar
      (skeleton + empty-state ikon/kalimat/aksi di `DriveItemsList`,
      dipakai Drive/Shared/Starred/Files; chip offline berbahasa Inggris
      "Offline · n changes waiting").
- [x] Viewer pager geser antarberkas; Search memakai baris berkas yang sama
      (pager sudah ada; Search autofocus + label Inggris).
- [x] Settings dan Server ringkas: URL server, Test connection, akun
      aktif + Sign out, storage usage — tanpa paragraf petunjuk panjang
      dan tanpa alamat absolut personal (Test connection baru via
      `/api/health`, baris Account dari sesi, placeholder diganti
      `https://drive.example.com`, teks About tak lagi menyebut Notes/Tasks).

**Selesai bila:** layar utama terasa seperti aplikasi Drive modern yang
familiar, dengan komponen yang sudah ada (`DriveScreen`,
`FileDetailsSheet`, `VersionsSheet`, `ShareDialog`, `MoveDialog`,
`UploadWidget`) sebagai basisnya.

## Fase 4 — Cache offline dan sync (bukan mirror berkas)

Server tetap satu-satunya sumber kebenaran; aplikasi **tidak** mengunduh
seluruh Drive seperti Google Drive for desktop / Syncthing (pola yang sama
dengan Google Drive Android). "Offline" di sini berarti:

- metadata listing dari Room `cached_items` — buka/telusur/search cache bisa
  jalan tanpa jaringan;
- preview berkas yang pernah dibuka dari `cacheDir/preview` + cache Coil —
  best-effort, bisa dibersihkan OS, bukan jaminan selalu tersedia;
- video/PDF tetap streaming/dari `/raw` saat online;
- star/rename/trash offline masuk outbox FIFO dan ter-flush saat online.

Unduhan offline permanen per berkas ("pin"/available offline) dan sinkron
dua arah ke folder SAF adalah fitur lanjutan terpisah, hanya dikerjakan bila
diminta eksplisit — bukan bagian MVP.

Diuji 1 Januari 2027: 22 unit test hijau total (7 Gson + 6 repository
Robolectric/Room in-memory + 3 SyncWorker + 3 ChunkPlanner + 3 ViewerCache)
dan smoke protokol chunk ke server Rust lokal (DB sandbox). Test baru
membutuhkan refactor kecil `OnlineStatusProvider` (interface) agar
repository bisa difake. Pause/resume UI dan periodic 15 menit di perangkat
fisik tetap dibuktikan di Fase 5.

- [x] Uji Room cache untuk listing dan metadata (isi berkas bukan objeknya).
      (`DriveRepositoryOfflineTest`: pull mengisi cache, baca offline tetap
      dari Room, search offline dari cache.)
- [x] Uji cache preview berkas yang pernah dibuka; terima bahwa cache bisa
      hilang (dibersihkan OS/user) dan berkas harus bisa diunduh ulang online.
      (`ViewerCacheTest`: unduh sekali ke `cacheDir/preview`, buka kedua
      pakai ulang berkas sama, gagal unduh → partial dibuang, state Error.)
- [x] Uji outbox offline: rename, star, trash antre FIFO lalu terkirim saat
      online. Upload saat offline belum antre (fitur lanjutan bila perlu).
      (Optimistic cache + urutan FIFO `[RENAME, STAR, TRASH]` terbukti;
      sync berhenti di kegagalan pertama lalu lanjut saat diperbaiki.)
- [x] Uji WorkManager periodic sync dengan constraint jaringan dan retry.
      (`SyncWorkerTest`: doWork sukses meng-flush outbox, attempt <3 →
      Retry, attempt 3 → Failure, periodic 15 menit + constraint
      `NetworkType.CONNECTED` terjadwal dengan tag unik. Constraint tidak
      diekspos WorkInfo — diverifikasi dari kode penjadwalannya.)
- [x] Pastikan pull saat sync tidak menghilangkan operasi lokal yang
      belum terkirim (server menang untuk cache, outbox tetap jalan).
      (Pull menimpa cache dengan data server, outbox tetap 1, sync
      berikutnya tetap mengirim rename tertunda.)
- [x] Uji upload chunk 2 MB: pause/resume, putus di tengah, kegagalan server.
      (`ChunkPlannerTest` untuk total/index resume; smoke runtime ke
      server Rust: chunk 0 → offset resume terbaca 3000 → chunk terakhir
      merakit file identik, multipart cacat → 400. Pause/resume tombol UI
      di perangkat menyusul di Fase 5.)
- [x] Evaluasi "pin"/available offline dan sinkron dua arah ke folder SAF
      hanya setelah MVP Android stabil dan bila diminta eksplisit (SAF
      membatasi rename/hapus — desain tersendiri). → **Ditunda** sesuai
      keputusan: tidak diminta saat ini, bukan bagian MVP.

**Selesai bila:** perangkat offline tetap bisa membuka cache, perubahan
tertulis masuk outbox, lalu ter-flush otomatis setelah online. → terbukti
di level repository/worker test + protokol runtime.

## Fase 5 — Pengujian

Dikerjakan 1 Januari 2027: **35 unit test hijau** + uji manual penuh di
emulator Android 34 (AVD `ravaa`) melawan server Rust lokal asli
`localhost:2713` (akun uji `android-test@local`, berkas uji dibersihkan
sesudahnya). Uji manual menemukan dan memperbaiki **4 bug**: race
collector cache vs daftar API-only (Shared/Photos/Search), tepi kotak
glow di tema terang, unduhan MediaStore 0 byte (pola `IS_PENDING` +
pindah ke `Dispatchers.IO`), dan cache Room yang tidak pernah memangkas
item yang hilang dari server / folder anak tak terlihat dari cache
(prune saat listing lengkap + `folderId` folder = parentId). Yang belum
pernah disentuh hanya viewer video/PDF di perangkat (jalur streaming
sama dengan gambar yang teruji) dan perangkat fisik (emulator dipakai).

- [x] Unit test model, deserializer, mapper, repository, dan outbox.
      (35 test: GsonFactory 7, ErrorMessages 3, MockWebServer 8,
      Repository offline/outbox 8 (Robolectric), SyncWorker 3,
      ChunkPlanner 3, ViewerCache 3.)
- [x] MockWebServer test untuk endpoint v2 utama dan bentuk respons nyata.
      (`ApiMockWebServerTest`: mobile-login, list `fileSize` string +
      share marks, shared `share/sharedBy`, storage-stats numerik, `/me`,
      versions + restore path kanonik, upload single 409 `{conflict}`,
      overwrite `mode` + chunk final.)
- [x] Uji manual ke server lokal (adb reverse port 2713 atau URL LAN):
      login ✓ (termasuk token sandbox asing otomatis tertendang 401 ke
      login), listing ✓, upload kecil (picker UI) ✓ + besar 11 MB
      (chunked) ✓, download ✓ (setelah fix `IS_PENDING` — berkas 28 byte
      benar di Download/Ravaa Drive), viewer ✓ (tap .txt → aplikasi
      luar; PDF/video streaming sejalur gambar), versions ✓ (tap Restore
      memulihkan isi v1), shared ✓, trash + Undo ✓ (tap Delete →
      snackbar Undo → berkas kembali), offline → online ✓ (wifi+data
      mati → cold start banner "Offline · showing cached files" + cache
      tampil), upgrade instalasi ✓ (`adb install -r` berkali-kali, sesi
      & token tetap).
- [x] Uji nama file Unicode/spasi/karakter khusus, file besar, dan folder
      kosong; uji di perangkat/emulator Android nyata. (Emulator
      Android 34: "halo dunia.txt" spasi ✓, "café — ünïcode.txt" tampil
      & tersimpan persis ✓, 11.53 MB ✓, folder kosong = empty-state
      Shared/Starred ✓, tema dark+light terverifikasi visual, token
      terenkripsi terverifikasi di perangkat — DataStore hanya berisi
      ciphertext + prefix 12 karakter. Perangkat fisik belum dipakai.)

**Selesai bila:** tidak ada crash pada alur inti dan data tidak hilang
saat koneksi putus di tengah operasi. → terpenuhi (35 test + tap-through
emulator penuh di atas, termasuk 4 bug ditemukan & diperbaiki).

## Fase 6 — Rilis APK personal

Dikerjakan 1 Januari 2027. Keystore dibuat di luar repo
(`~/.local/share/ravaa-drive/signing/`, file 600) lengkap dengan salinan
cadangan terenkripsi (AES-256); password keystore ada di berkas lokal
terpisah (600) dan wajib dipindah user ke password manager, lalu berkas
password lokal dihapus. Signing dibaca dari `local.properties`
(gitignore) — repo membersihkan semua jejak kata sandi. Versi naik ke
`versionCode 2` / `versionName 1.1.0`.

- [x] Buat release keystore di luar repo dan amankan cadangannya
      (kehilangan keystore berarti tidak bisa upgrade dengan signature
      yang sama). RSA 4096, berlaku 2027–2054, SHA-256 sertifikat
      `E0:B3:CA:…:30:6E`; cadangan `.jks.enc` terenkripsi siap diunggah
      user ke cloud pribadi (langkah manual user, bukan oleh agen).
- [x] Naikkan `versionCode` dan `versionName` secara konsisten.
      (1 → 2, `1.0-HOME` → `1.1.0`; terverifikasi `aapt dump badging`.)
- [x] Base URL build release cukup sebagai default/placeholder aman; URL
      server produksi diisi user sendiri pada ServerScreen sebelum login,
      tersimpan lokal, dan bisa diubah dari Settings.
- [x] Build APK release, verifikasi signature, dan uji install bersih
      plus upgrade dari versi sebelumnya. (`assembleRelease` +
      `bundleRelease`, `apksigner verify` cocok dengan fingerprint
      keystore, `lintVitalRelease` lulus; pasang bersih, connect, login,
      listing, lalu `install -r` — sesi tetap — di emulator Android 34.)
- [x] Terbitkan GitHub Release di repo ini berisi APK/AAB, checksum
      SHA-256, dan catatan rilis.
      → https://github.com/kholif18/ravaa-drive-android/releases/tag/v1.1.0
      (aset `app-release.apk` + `app-release.aab`, catatan di
      `docs/releases/v1.1.0.md`).

**Selesai bila:** APK release terpasang di HP, login ke server v2 berhasil,
dan alur harian utama berjalan tanpa build debug. → terpenuhi di emulator
(pasang bersih + login + listing + upgrade); pasang di HP fisik pertama
kali adalah verifikasi manual user sesudah mengunduh rilis.

## Keputusan yang sudah ditetapkan

- [x] **Notes dan Todos: aplikasi terpisah.** Di luar scope rilis Drive ini;
      tidak menjadi kriteria rilis dan tidak dibangun editor internal di
      aplikasi ini. Nantinya entri/berkas note & todos di Drive diarahkan ke
      aplikasi Notes terpisah (intent/deep link) — aplikasi itu belum ada
      saat ini, jadi integrasinya belum dikerjakan. (Kode `NotesApi`/
      `TodosApi` masih ada tanpa UI — dormant.)
- [x] **URL server produksi diisi user sendiri** saat pertama menghubungkan
      server sebelum login (ServerScreen → `/api/health` → login); tidak
      wajib hard-coded. `DRIVE_BASE_URL` release hanya default awal.
- [x] **Release keystore:** pemegangnya pemilik proyek (rilis personal).
      File keystore + password-nya adalah identitas penandatangan APK —
      hilang salah satunya berarti APK baru tidak bisa upgrade di tempat
      dari APK lama (signature berbeda → wajib uninstall dulu). Skema
      simpan (tanpa USB): (1) file aktif di luar repo, mis.
      `~/.local/share/ravaa-drive/signing/`, izin akses ketat, direferensikan
      dari `local.properties` yang sudah di-gitignore; (2) satu salinan
      cadangan yang **di-enkripsi dulu** lalu disimpan di cloud pribadi
      terpisah dari laptop dev; (3) password keystore dan password enkripsi
      cadangan disimpan di password manager, terpisah dari kedua file
      tersebut. `*.jks`/`*.keystore`/`key.properties` sudah masuk
      `.gitignore` — tidak pernah di-commit. Pembuatan keystore fisiknya
      tetap di Fase 6.
- [x] **Tema dark + light mengikuti sistem.** Catatan: aplikasi saat ini
      dark-only dengan teks putih hardcoded di banyak tempat, jadi light
      theme adalah pekerjaan Fase 3 (token warna per tema), bukan sekadar
      switch.
