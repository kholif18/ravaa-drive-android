# Audit Kompatibilitas — Android vs Server Rust v2

Dibekukan: 1 Januari 2027 (penutup Fase 0 roadmap).
Sumber Android: `data/api/{DriveApi,AuthApi,ApiModels}.kt`, `data/datastore/`,
`presentation/{upload,viewer,server}`.
Sumber Rust: repo `ravaa-drive-rs`, `crates/ravaa-server/src/lib.rs` (route
table) dan `files/routes/*` + `files/serialize.rs`.
status: **cocok** = jalan apa adanya · **beda** = backlog Fase 2 · **dormant** =
didefinisikan tapi tidak dipakai UI saat ini.

## Cocok (tidak perlu diubah)

| Area | Bukti |
|---|---|
| Envelope `{success, data, error}` | Semua handler Rust; `ApiResponse<T>` Android |
| `POST /api/auth/mobile-login` | Body `{email,password,deviceName}` → data `{token,user{id,email,fullName,role},scopes,prefix,message}` persis `MobileLoginData` |
| `GET /api/health` | data `{status,time,app,version}` — dipakai ServerScreen |
| `GET /api/files?folderId&limit&cursor` | data `{files,folders,nextCursor}`; field ekstra server (`filePath`, `isTrashed`, dll) diabaikan Gson |
| `recent`, `starred`, `photos` | data `{files}` — muat ke `DriveData` (`folders=null`) |
| `GET /api/search?q` | data `{files,folders}` (+ enrichment path diabaikan) |
| `GET /api/files/trash` | data `{files,folders}` (+ `_count` folder, lihat B7) |
| `GET /api/files/storage-stats` | **numerik** (bukan string): `used/limit/count/percent/total*`, `categories{key,label,color,size,count,percent}`; `largest` ekstra diabaikan |
| `GET /api/files/{id}` | data `{file, canEdit}` — `FileDetail` subset, cocok |
| `download` / `raw` / `thumb` | Route ada (guard sesi-atau-token); Android authed interceptor + `rawUrl` viewer cocok |
| `PATCH /api/files/{id}` | Server terima `{name,isStarred,isTrashed,folderId}` — rename/star/trash/restore Android cocok |
| `POST /api/files/bulk-move`, `/copy` | Copy body `{ids:[{id,type}]}` cocok dengan `CopyBody` Rust |
| `POST/PATCH/DELETE /api/folders` | Ada, body `{name,parentId}` cocok |
| `POST /api/share` | Server pakai `fileId/folderId/email/groupId/permission` (`view|comment|edit`); body Android subset yang cocok |
| `GET /api/files/{id}/versions` | data `{current,versions,canDeleteVersions}` — `VersionList` subset, cocok |
| Chunk upload | GET status `{offset}` numerik; POST multipart `chunk+fileId+chunkIndex+totalChunks+fileName+folderId?` cocok dengan `UploadViewModel`. Sifat server (tanpa mode/409/quota) disengaja, lihat B4 |

## Beda → backlog Fase 2

- **B1 — `fileSize` string.** `serialize.rs` (`file_json`, `version_json`) dan
  `photos.rs` mengirim `fileSize` sebagai string desimal (mirror BigInt
  Prisma). Android memodelkannya `Long` (`DriveFile`, `FileVersion`). Gson
  bawaan tidak dijamin tahan string→number. Perlu deserializer lenient
  (angka **atau** string) untuk field numerik + unit test bentuk respons nyata.
- **B2 — Metadata "Shared with me" terbuang.** `GET /api/files/shared`
  menyisipkan `share{id,permission,createdAt,sharedBy{id,fullName,email},sharedWithGroupId}`
  ke tiap file/folder dan `_count{files,children}` ke folder. Model Android
  tidak punya field itu → UI tidak bisa menampilkan pemilik/izin/jumlah isi.
- **B3 — Tanda share di listing terbuang.** Listing/search ditempeli
  `shared:true` + `shareTypes[]` oleh `attach_share_marks` (Rust). Android
  mengabaikannya → tidak ada badge "shared" di daftar. (UI Fase 3.)
- **B4 — Upload nama duplikat (409).** Upload single di Rust menerima field
  `mode` (`overwrite`, `keep-both`, …); nama sama tanpa mode → **HTTP 409**
  `{conflict:{name}}`. Android tidak mengirim `mode` dan tidak menangani 409,
  `UploadViewModel` hanya menampilkan pesan generik. Perlu dialog
  overwrite/keep-both/rename + kirim ulang dengan `mode`. Catatan: jalur
  chunk memang tanpa mode/409 di server — dialog hanya untuk single upload.
- **B5 — Restore versi.** Android memanggil `POST .../versions/{versionId}`;
  Rust mendukung **dua** path itu **dan** `.../versions/{versionId}/restore`
  (deviasi sadar di server), jadi hari ini berfungsi. Tetap diseragamkan ke
  path kanonik `/restore` sesuai roadmap; respons restore Rust berupa
  `data{file}`, samakan modelnya.
- **B6 — `GET /api/auth/me` bentuknya beda (dormant).** Rust: `data{user{...,
  storageLimit,storageUsed (string)}}`. Android: `ApiResponse<ApiUser>`
  (mengharap `data` = user langsung). `me()` belum dipakai di mana pun —
  perbaiki modelnya sebelum dipakai pertama kali, sekalian dengan B1.
- **B7 — `_count` folder di listing.** Folder di list/trash/shared membawa
  `_count` (di list: seluruh relasi termasuk trashed). Android `DriveFolder`
  tidak memodelkannya. Opsional — hanya bila UI mau menampilkan hitungan.
- **B8 — Token plaintext.** `TokenDataStore` menyimpan `ravaa_...` di
  DataStore preferences biasa. Migrasi ke Android Keystore + migrasi token
  lama (sudah ada sebagai item Fase 2).
- **B9 — Pesan error mentah.** Server mengembalikan error Bahasa Indonesia di
  jalur auth dan — untuk chunk — pesan 500 berisi `e.message` mentah. Android
  di beberapa tempat menampilkan `e.message`/error server apa adanya
  (mis. `UploadViewModel`). Fase 2: petakan ke pesan Inggris singkat + Retry,
  jangan tampilkan stacktrace/leak ke pengguna.

## Dormant (tidak dikerjakan di rilis ini)

- `AuthApi.validateToken` — bentuk cocok dengan Rust (`{user,scopes,prefix}`),
  tapi belum dipakai; tidak perlu diubah.
- Notes/Todos (`NotesApi`, `TodosApi` + route Rust) — keputusan: aplikasi
  terpisah, entri di Drive nantinya diredirect ke aplikasi Notes (belum ada).

## Belum terverifikasi (uji di Fase 5, bukan audit statis)

- Bentuk respons nyata dari server lokal (perlu MockWebServer + uji manual).
- Perilaku Gson terhadap B1 pada versi yang dipakai — dibuktikan unit test.

## Verifikasi runtime (1 Januari 2027, server Rust lokal port 2714, DB sandbox)

Binary debug `ravaa-drive` dijalankan melawan **salinan** `data/ravaa.db`
di `/tmp/opencode/rs-smoke` (DB asli tidak tersentuh), user uji dibuat via
subcommand `create-user`, lalu alur diuji pakai curl:

- `GET /api/health` → 200 `{status:"ok",version:"1.1.0"}`.
- `POST /api/auth/mobile-login` → token `ravaa_...` sesuai model Android.
- Baca: `files`, `recent`, `starred`, `shared`, `trash`, `storage-stats`,
  `search?q=` → 200 envelope sesuai tabel di atas. `photos` → 200 dengan
  `success:false` `"Plugin photos not enabled for this user"` (gate plugin
  per-user di server — perilaku server, bukan bug klien).
- Tulis: upload `smoke.txt` → 200 `data{file}` (model `UploadResult`
  diperbaiki mengikuti ini); upload ulang nama sama → **409**
  `{success:false,error:"File already exists",conflict:{name}}` persis B4;
  ulangi dengan `mode=overwrite` → 200 dan versi lama tercatat.
- `GET /api/files/{id}` → `{file,canEdit:true}`; `GET .../raw` → isi file.
- `GET .../versions` → 1 versi, `fileSize` string;  
  `POST .../versions/{id}/restore` → 200, raw kembali ke isi v1 (B5 jalan
  di path kanonik).
- `PATCH {isTrashed:true/false}` → 200 (trash/untrash).
- Share ke user kedua (`POST /api/share {fileId,email,permission:"edit"}`) →
  user kedua `GET /api/files/shared` menerima `fileSize:"8"` (string, B1)
  dan `share{id,permission:"edit",sharedBy{fullName,email}}` persis B2;
  listing pemilik membawa key `shared` + `shareTypes` (B3).
- `GET /api/auth/me` → `data{user{...storageLimit:"5368709120"}}` (B6).

Semua sandbox dihapus setelah selesai. Uji di perangkat/emulator fisik
tetap milik Fase 5.
