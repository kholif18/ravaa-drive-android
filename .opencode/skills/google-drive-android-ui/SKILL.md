---
name: google-drive-android-ui
description: Standar UI/UX Android Ravaa Drive meniru pola Google Drive Android dengan Material 3 Compose — app shell drawer + top bar + navigation bar, daftar berkas datar model baris sentuh besar, FAB dan bottom sheet, details/share/versions sheet, selection mode, viewer pager, keadaan kosong/offline/error, upload progress, token tema Ravaa. Use saat menambah/mengubah layar Android apa pun. Triggers pada "google drive", "android ui", "ux android", "layout android", "tampilan android", "mirip drive".
---

# Google Drive Android — Standar UI/UX (Ravaa Drive Android)

Target rasanya: familiar seperti Google Drive di Android, dibangun dengan
pola Material 3 kita sendiri — jangan menyalin aset, logo, atau nama dagang
Google. Komponen yang sudah ada adalah acuannya; standar ini mengikat
layar baru dan perubahan layar lama, supaya tidak ada layar yang gayanya
sendirian.

## Prinsip

1. **Konten dulu.** Chrome (bar, tombol) tipis dan tenang; berkas adalah
   bintangnya. Satu aksi primer per layar, terjangkau jempol.
2. **Pola yang dikenal.** Pengguna yang pernah membuka Google Drive harus
   langsung tahu cara pakai tanpa belajar ulang: drawer dibaca dari
   hamburger, `+` adalah membuat/mengunggah, titik tiga adalah aksi lain
   pada item.
3. **Sentuh besar.** Semua target sentuh ≥ 48dp. Tidak ada tombol teks
   kecil per baris ala aplikasi desktop.
4. **Teks UI Inggris**, mengikuti istilah Drive/web (My Drive, Shared with
   me, Recent, Starred, Trash, Storage). Jangan campur label Indonesia.

## App shell

- `MainScaffold` yang sudah ada: `ModalNavigationDrawer` (hamburger) untuk
  seksi sekunder + akun/storage, `Scaffold` dengan top bar, dan
  `NavigationBar` bawah untuk destinasi utama yang sudah terdaftar di
  NavGraph. Destinasi baru tidak menambah item bar tanpa alasan kuat.
- **Top bar satu baris**: leading hamburger di root / tombol back di
  subfolder, judul konteks (folder saat ini atau nama layar), aksi kanan
  seperlunya (search, toggle list/grid, overflow). Avatar/akun tinggal di
  drawer, bukan menumpuk di bar.
- Breadcrumb folder berupa chip horizontal yang bisa di-scroll tepat di
  bawah top bar; chip terakhir ditegaskan. Scroll daftar tidak boleh
  membawa top bar dan breadcrumb ikut hilang.

## Daftar berkas (pola Drive)

- **List adalah mode utama: baris datar, bukan kartu per item.** Tinggi
  baris ≥ 56dp, ripple Material 3 di seluruh baris. Folder dulu, lalu
  berkas (urut terbaru), tanpa kartu pembatas antar item.
- Leading: tile ikon/thumbnail 40dp bersudut membulat dengan warna per
  tipe (folder, gambar, PDF, video, audio, arsip, dokumen, generic),
  glyph putih; `contentDescription` diambil dari nama berkas.
- Teks: judul maksimal 2 baris lalu ellipsis; subtitle satu baris
  `labelSmall`: metadata yang relevan dengan konteks layarnya (pemilik
  dan tanggal untuk shared, ukuran dan tanggal untuk My Drive, tanggal
  sampah untuk Trash).
- Trailing: overflow ⋮ dengan area sentuh 48dp; klik baris membuka
  folder/viewer; **long-press masuk selection mode**. Tidak ada deret
  tombol teks (Download/Rename/…) di dalam baris.
- Grid mode: `LazyVerticalGrid` adaptif (minimum ±140dp), thumbnail
  rasio tetap, nama maksimal 2 baris di bawahnya, overflow di pojok kartu.
  Kartu hanya untuk grid — bukan untuk list dan bukan untuk desktop.

## Aksi, sheet, dan dialog

- Satu **FAB `+`** di kanan bawah (di atas navigation bar) membuka
  `ModalBottomSheet`: Upload file, Upload folder (bila lewat SAF), New
  folder — masing-masing icon + label, ripple penuh.
- **Detail berkas = bottom sheet** (`FileDetailsSheet`): header preview,
  baris metadata (tipe, ukuran, waktu, pemilik, lokasi), lalu grid aksi
  berikon+label (Share, Download, Rename, Versions, Move, Star, Trash).
  Jangan memakai dialog penuh untuk detail.
- **Share** memakai dialog/sheet: field tambah orang (email), chip izin
  (Viewer/Editor), dan salin link publik bila relevan.
- **Versions = sheet**: satu baris per versi (waktu, ukuran, tipe)
  dengan aksi Restore/Download di trailing-nya.
- **Move = dialog daftar folder** dengan tombol pindah yang jelas;
  **Rename = dialog field teks**. Trash memakai snackbar dengan aksi
  **Undo** — bukan dialog konfirmasi. Dialog destruktif hanya untuk
  hapus permanen dari Trash.
- **Selection mode**: long-press mengganti top bar menjadi tombol tutup,
  hitungan terpilih, dan aksi ikon (Download, Share, Move, Star,
  Trash); item terpilih memakai leading checkbox dan latar
  `primaryContainer` transparan. Back keluar dari selection dulu.

## Keadaan layar

- **Loading pertama**: skeleton baris, bukan spinner tengah layar.
  Refresh/sync berjalan terlihat sebagai progress linear tipis di bawah
  top bar.
- **Kosong**: ikon besar redup + satu kalimat singkat + satu aksi primer.
  Tanpa paragraf petunjuk bertele-tele (pelajaran yang sama dengan
  Settings desktop).
- **Offline**: chip/banner tipis di bawah top bar —
  `Offline · {n} changes waiting` dari jumlah outbox — dan berkas hasil
  cache tetap bisa dibuka. Tulis saat offline masuk outbox (pola
  `DriveRepository` yang sudah ada), bukan error.
- **Error**: snackbar berisi pesan Inggris singkat + Retry bila relevan.
  Bukan dialog generik bermuatan stacktrace/teknis.

## Viewer, Search, Upload

- **Viewer** full-screen dengan pager geser antar-berkas sefolder; tap
  menyembunyikan/menampilkan chrome (nama berkas + overflow di atas);
  zoom gambar adalah perilaku standar komponen, bukan tombol custom.
- **Search** adalah layar khusus: field query autofocus, hasil memakai
  baris berkas yang sama persis dengan daftar utama.
- **Upload**: progres di widget/sheet bawah (nama, persen/bar,
  pause/resume/cancel berikon 48dp) dan notifikasi sistem untuk transfer
  besar. Chunking paralel yang sudah ada dipertahankan.

## Visual dan tema

- Pakai token `RavaaTheme`/Material 3 (`primary #3B82F6`, background
  `#0A0A0A`, surface `#141414` saat ini), bukan hex lepas per layar.
  Bila light theme ditambahkan, turunkan dari token yang sama — jangan
  hardcode gelap per komponen.
- Tipografi M3: `titleLarge` untuk top bar, `titleMedium` untuk judul
  folder, `bodyMedium` nama berkas, `labelSmall` metadata abu. Spacing
  kelipatan 4dp, padding layar 16dp, radius kartu/sheet mengikuti M3,
  chip full-round.
- Semua icon button wajib punya `contentDescription`. Uji dengan font
  scale besar: judul tetap ellipsis rapi, target sentuh tidak menyusut.

## Settings dan Server (teks minimal)

Meniru pelajaran desktop: baris-baris pengaturan (leading icon, judul,
nilai di subtitle) tanpa paragraf penjelasan panjang. URL server dan
**Test connection ada di Settings**, bukan di layar Drive. Contoh
placeholder bersifat universal (`https://drive.example.com`, atau alamat
LAN hanya sebagai komentar dev) — tidak pernah alamat absolut personal.

## Komponen yang dipakai ulang

Jangan membuat komponen paralel: `MainScaffold`/NavGraph (drawer + bar),
`DriveScreen` + `DriveListContent` (list/grid, breadcrumb, FAB sheet),
`FileDetailsSheet`, `ShareDialog`, `VersionsSheet`, `MoveDialog`,
`DriveDrawer`, `ViewerScreen`, `UploadWidget`, serta layar Search/
Starred/Shared/Recent/Trash yang memakai baris berkas yang sama.
Komponen benar-benar baru hanya bila polanya belum ada, dan ditaruh di
`presentation/components`.

## Checklist perubahan layar

- [ ] Aksi primer terjangkau jempol; semua target sentuh ≥ 48dp.
- [ ] Long-press selection, back behavior, pull-to-refresh, dan keadaan
      loading/kosong/offline/error sudah dipikirkan.
- [ ] Tidak ada tombol teks per baris, tidak ada kartu per item di list
      mode, tidak ada dialog penuh untuk detail.
- [ ] Semua ikon ber-`contentDescription`; label UI Inggris.
- [ ] Build hijau: `./gradlew :app:assembleDebug` (setelah wrapper dan
      SDK tersedia di mesin build).
