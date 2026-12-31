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
- [ ] Bekukan daftar selisih v1→v2 sebagai backlog Fase 2 (restore versi,
      `fileSize` string, metadata shared, upload `mode`/409, token).

**Selesai bila:** daftar endpoint, model data, auth, upload/download, dan
sync yang sudah cocok maupun belum cocok terdokumentasi.

## Fase 1 — Lingkungan build

- [ ] Gunakan JDK 17 (AGP 8.5.2 + Kotlin 1.9.22).
- [ ] Pasang Android SDK Platform 34 dan build-tools yang cocok.
- [ ] Tambahkan atau generate Gradle Wrapper (saat ini belum ada di repo).
- [ ] Jalankan `assembleDebug` hijau sebelum perubahan perilaku.
- [ ] Simpan release keystore di luar repo; keystore dan kata sandinya
      tidak pernah di-commit.

**Selesai bila:** APK debug berhasil dibangun tanpa perubahan kode aplikasi.

## Fase 2 — Migrasi lapisan data ke API v2

- [ ] Perbaiki endpoint restore versi menjadi
      `POST /api/files/{id}/versions/{versionId}/restore`.
- [ ] Tambahkan deserializer angka yang lenient untuk `fileSize` dan
      field numerik lain (server v2 mengirim angka besar sebagai string).
- [ ] Lengkapi model Shared with me dengan `share`, `permission`,
      `sharedBy`, dan `_count` folder.
- [ ] Samakan upload dengan kontrak v2: kirim field `mode` dan tangani
      HTTP 409 untuk nama duplikat (dialog overwrite/rename).
- [ ] Verifikasi download memakai `/raw`, detail file
      (`GET /api/files/{id}`), search, photos, recent, starred, trash,
      dan storage-stats terhadap route Rust.
- [ ] Pindahkan token dari DataStore biasa ke penyimpanan terenkripsi
      berbasis Android Keystore, termasuk migrasi token lama.
- [ ] Pastikan error tampil sebagai pesan Inggris singkat dengan aksi
      Retry bila relevan; tidak ada stacktrace mentah ke pengguna.

**Selesai bila:** login, listing folder, search, download, upload,
rename, trash, restore versi, shared, dan storage stats berjalan
terhadap server v2 lokal.

## Fase 3 — UI/UX ala Google Drive Android

Mengikuti skill `google-drive-android-ui` secara penuh:

- [ ] App shell: drawer + top app bar + navigation bar konsisten;
      breadcrumb folder bisa di-scroll dan tidak hilang saat scroll.
- [ ] Daftar berkas datar model baris sentuh besar (bukan kartu per item),
      folder didahulukan; grid memakai kartu thumbnail.
- [ ] FAB `+` membuka bottom sheet (Upload file/folder, New folder).
- [ ] Detail, Share, dan Versions memakai bottom sheet; Move memakai
      dialog daftar folder; Trash memakai snackbar + Undo.
- [ ] Selection mode lewat long-press (top bar aksi massal).
- [ ] Keadaan loading (skeleton), kosong, offline (chip outbox), dan
      error (snackbar + Retry) tersedia di setiap layar daftar.
- [ ] Viewer pager geser antarberkas; Search memakai baris berkas yang sama.
- [ ] Settings dan Server ringkas: URL server, Test connection, akun
      aktif + Sign out, storage usage — tanpa paragraf petunjuk panjang
      dan tanpa alamat absolut personal.

**Selesai bila:** layar utama terasa seperti aplikasi Drive modern yang
familiar, dengan komponen yang sudah ada (`DriveScreen`,
`FileDetailsSheet`, `VersionsSheet`, `ShareDialog`, `MoveDialog`,
`UploadWidget`) sebagai basisnya.

## Fase 4 — Offline dan sync

- [ ] Uji Room cache untuk listing, metadata, dan berkas yang pernah dibuka.
- [ ] Uji outbox offline: rename, star, trash, dan upload antre FIFO lalu
      terkirim saat online.
- [ ] Uji WorkManager periodic sync dengan constraint jaringan dan retry.
- [ ] Pastikan pull saat sync tidak menghilangkan operasi lokal yang
      belum terkirim (server menang untuk cache, outbox tetap jalan).
- [ ] Uji upload chunk 2 MB: pause/resume, putus di tengah, kegagalan server.
- [ ] Evaluasi tahap lanjutan sinkron dua arah ke folder SAF hanya setelah
      MVP Android stabil (SAF membatasi rename/hapus — desain tersendiri).

**Selesai bila:** perangkat offline tetap bisa membuka cache, perubahan
tertulis masuk outbox, lalu ter-flush otomatis setelah online.

## Fase 5 — Pengujian

- [ ] Unit test model, deserializer, mapper, repository, dan outbox.
- [ ] MockWebServer test untuk endpoint v2 utama dan bentuk respons nyata.
- [ ] Uji manual ke server lokal (adb reverse port 2713 atau URL LAN):
      login, listing, upload kecil/besar, download, viewer, versions,
      shared, trash + Undo, offline → online, upgrade instalasi.
- [ ] Uji nama file Unicode/spasi/karakter khusus, file besar, dan folder
      kosong; uji di perangkat/emulator Android nyata.

**Selesai bila:** tidak ada crash pada alur inti dan data tidak hilang
saat koneksi putus di tengah operasi.

## Fase 6 — Rilis APK personal

- [ ] Buat release keystore di luar repo dan amankan cadangannya
      (kehilangan keystore berarti tidak bisa upgrade dengan signature
      yang sama).
- [ ] Naikkan `versionCode` dan `versionName` secara konsisten.
- [ ] Tetapkan base URL produksi untuk build release.
- [ ] Build APK release, verifikasi signature, dan uji install bersih
      plus upgrade dari versi sebelumnya.
- [ ] Terbitkan GitHub Release di repo ini berisi APK/AAB, checksum
      SHA-256, dan catatan rilis.

**Selesai bila:** APK release terpasang di HP, login ke server v2 berhasil,
dan alur harian utama berjalan tanpa build debug.

## Keputusan yang perlu ditetapkan

- [ ] Notes dan Todos tetap fitur rilis pertama, atau fokus Drive dahulu?
- [ ] Production base URL tetap `https://drive.ravaa.my.id/`?
- [ ] Siapa pemegang release keystore dan di mana cadangan amannya?
- [ ] Light theme masuk rilis pertama, atau cukup dark theme seperti sekarang?
