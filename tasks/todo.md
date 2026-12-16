# DMS V2 — Checklist implementasi lokal

[Rencana dan dependensi](plan.md) · [Peta V2](../spec/capability-map.md#dms-v2--peta-perubahan) · [Arsip checklist V1](v1/todo.md)

T31–T81 adalah urutan kerja V2. Centang implementasi setelah perubahan dan pemeriksaan tanpa layanan berhasil. Catat hasil uji terfokus dan regresi secara terpisah dari bukti runtime. Di setiap checkpoint, ikuti [perintah verifikasi](plan.md#verifikasi). Pemilik menjalankan aplikasi, probe PostgreSQL, uji integrasi, restart dan Playwright. Gunakan data sintetis. Jangan menandai pengujian yang belum dijalankan sebagai lulus.

Nama berkas baru adalah usulan lokasi. Ukuran M berarti 3–5 berkas utama per tugas. Pecah tugas jika cakupan bertambah. Jalankan perintah dari root. Perubahan nama dalam UI mencakup penyesuaian locator pengujian terkait.

| Singkatan | Direktori |
|---|---|
| J | `src/main/java/local/dms/` |
| T | `src/test/java/local/dms/` |
| R | `src/main/resources/` |
| M | `src/main/resources/db/migration/` |
| F | `frontend/` |
| U | `frontend/src/modules/` |
| S | `frontend/src/shared/` |
| G | `frontend/src/modules/cinematic-flow/` |
| C | `frontend/src/modules/cinematic-flow/converter/` |
| V | `frontend/tests/unit/` |
| E | `frontend/tests/e2e/` |

## Tahap 1 — Konfigurasi dan akses awal

Lingkup schema-alignment, ui-foundation.

### T31

- [x] **Selaraskan bootstrap lokal dengan wiki**

Prasyarat tidak ada. Ukuran M. Berkas `R/application-local.yaml`, `T/MigrationTest.java`, `T/MigrationProbe.java`, `T/LocalPackageIT.java`, `docs/local.md`.

- [ ] **Kriteria penerimaan** — Konfigurasi YAML efektif, JDBC, riwayat dan Flyway memakai database `wiki-dms` dengan skema `wiki`. Probe menolak target lain sebelum menulis. Paket diuji terhadap daftar migrasi sumber, tanpa jumlah tetap atau nilai rahasia.
- [x] **Verifikasi terfokus** — `mvn -B -Dtest=MigrationTest test`
- [ ] **Skenario** — Uji konfigurasi benar, skema keliru dan clean aktif. Pada JAR, pemilik memastikan tidak ada objek DMS di skema lain dan migrasi ulang menerapkan nol perubahan.

### T32

- [x] **Masuk dengan antarmuka Inggris**

Prasyarat tidak ada. Ukuran M. Berkas `F/index.html`, `F/src/App.vue`, `U/identity/Login.vue`, `V/login.test.ts`, `T/FrontendJarIT.java`.

- [x] **Kriteria penerimaan** — Bahasa dokumen, pemuatan, kegagalan sesi, formulir dan validasi login memakai Inggris. Login gagal mengosongkan kata sandi dan tetap menolak sesi. Tes JAR memeriksa lang=en.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run login.test.ts`
- [ ] **Skenario** — Simulasikan login ditolak, jaringan putus dan percobaan ulang yang berhasil. Periksa label dan pesan tanpa menampilkan respons mentah.

### T33

- [x] **Pertahankan tema dan navigasi Inggris**

Prasyarat [T32](#t32). Ukuran M. Berkas `U/platform/Shell.vue`, `U/platform/theme.css`, `V/theme.test.ts`, `E/theme.spec.ts`, `E/login.spec.ts`.

- [x] **Kriteria penerimaan** — Sidebar, breadcrumb, aksi akun dan toggle tema memakai label Inggris. Preferensi Light atau Dark bertahan setelah muat ulang, dengan fokus keyboard yang terlihat.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run theme.test.ts`
- [ ] **Skenario** — Ganti tema dua arah, buka ulang Shell dan uji tombol sidebar serta label pembaca layar.

### C1

Tinjauan setelah T31–T33.

- [x] Unit Java dan Vue, lint, pemeriksaan tipe dan build JAR lulus. Catat hasil aktual sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Periksa hasil pengujian YAML dan login. Pemilik menguji migrasi dua kali pada database uji kosong dan baseline V1–V7 yang sesuai, lalu memeriksa tema setelah reload.
- [ ] Catat hasil tinjauan, kegagalan dan bukti yang masih menunggu pemilik lingkungan.

## Tahap 2 — Dialog dan navigasi draf

Lingkup ui-foundation.

### T34

- [x] **Edit tautan lewat modal bersama**

Prasyarat [T33](#t33). Ukuran M. Berkas `S/Modal.vue`, `U/editor/Toolbar.vue`, `U/platform/theme.css`, `V/linkDialog.test.ts`.

- [x] **Kriteria penerimaan** — Modal memiliki judul, fokus terkunci, Escape, pengembalian fokus dan validasi dekat input. Buat, ubah dan hapus tautan HTTP(S) pada seleksi tanpa prompt atau alert.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run linkDialog.test.ts`
- [ ] **Skenario** — Uji URL invalid, input kosong, Tab, Escape dan klik ganda. Pembatalan mempertahankan isi dan seleksi.

### T35

- [x] **Lindungi draf saat navigasi**

Prasyarat [T34](#t34). Ukuran M. Berkas `F/src/App.vue`, `U/wiki/Wiki.vue`, `U/wiki/Page.vue`, `S/UnsavedChangesModal.vue`, `V/navigation.test.ts`.

- [x] **Kriteria penerimaan** — Stay mempertahankan URL, sesi dan draf. Discard changes meneruskan navigasi atau logout satu kali. Reload dan tutup tab tetap memakai beforeunload.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run navigation.test.ts`
- [ ] **Skenario** — Simulasikan hashchange, Back, tautan Home, logout, batal, dan logout gagal. Draf yang gagal disimpan tetap dapat disalin.

### T36

- [x] **Konfirmasi tindakan Trash dalam aplikasi**

Prasyarat [T35](#t35). Ukuran M. Berkas `U/wiki/Wiki.vue`, `U/wiki/Trash.vue`, `S/Toast.vue`, `V/trash.test.ts`, `E/document.spec.ts`.

- [x] **Kriteria penerimaan** — Move to Trash dan Delete permanently memakai modal dengan label Inggris. Penghapusan permanen memerlukan judul tepat. Restore dan toast sukses mengikuti hasil server. Terjemahkan aksi dan dialog wiki, termasuk pindah halaman.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run trash.test.ts`
- [ ] **Skenario** — Uji judul salah, anak aktif, batal, kegagalan server, konfirmasi berulang dan pulihkan. Ganti penanganan dialog browser di Playwright.

### C2

Tinjauan setelah T34–T36.

- [x] Unit Java dan Vue, lint, pemeriksaan tipe dan build JAR lulus. Catat hasil aktual sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Tinjau alur keyboard pada kedua tema. Batalkan tautan, pindah halaman dan penghapusan. Pastikan tidak ada permintaan mutasi saat batal.
- [ ] Catat hasil tinjauan, kegagalan dan bukti yang masih menunggu pemilik lingkungan.

## Tahap 3 — Konten berbahasa Inggris

Lingkup ui-foundation.

### T37

- [x] **Tampilkan ruang dan pohon dalam bahasa Inggris**

Prasyarat [T36](#t36). Ukuran M. Berkas `U/wiki/Spaces.vue`, `U/wiki/Tree.vue`, `U/wiki/api.ts`, `E/space.spec.ts`, `E/page.spec.ts`.

- [ ] **Kriteria penerimaan** — Kontrol ruang, pohon, pemindahan dan pesan API konsisten dalam bahasa Inggris. Nama ruang serta judul buatan pengguna tidak berubah. Gunakan locator Inggris untuk alur ruang dan halaman.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run typecheck && mvn -B package`
- [ ] **Skenario** — Periksa build dan locator pembuatan ruang serta halaman. Pemilik menguji judul kosong, halaman hilang dan perpindahan gagal.

### T38

- [x] **Terjemahkan pengalaman menulis**

Prasyarat [T37](#t37). Ukuran M. Berkas `U/wiki/Page.vue`, `U/editor/blocks.ts`, `U/editor/images.ts`, `V/save.test.ts`, `V/images.test.ts`.

- [x] **Kriteria penerimaan** — Status simpan, menu sisipkan, nama blok, alt gambar serta pesan validasi dan konflik memakai Inggris. Isi, label gambar pengguna dan draf yang gagal disimpan tetap utuh. Label format yang tersisa diganti bersama toolbar T43.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run save.test.ts images.test.ts`
- [ ] **Skenario** — Uji Save berhasil, konflik dan gambar invalid. Buka dokumen lama dan bandingkan data sebelum serta sesudah.

### T39

- [x] **Gunakan bahasa Inggris untuk Teams dan draw.io**

Prasyarat [T38](#t38). Ukuran M. Berkas `U/teams-link/TeamsDialog.vue`, `U/teams-link/teams.ts`, `U/diagram/DiagramDialog.vue`, `V/teams.test.ts`, `V/diagram.test.ts`.

- [x] **Kriteria penerimaan** — Dialog, fallback kartu, validasi dan pesan gagal berbahasa Inggris. Editor lokal meminta lang=en. Pembatalan dan pemeriksaan pesan dari iframe tetap berlaku.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run teams.test.ts diagram.test.ts`
- [ ] **Skenario** — Uji pesan salah origin, ekspor gagal dan URL Teams invalid. Periksa parameter bahasa dan label kartu tanpa mengubah URL.

### C3

Tinjauan setelah T37–T39.

- [x] Unit Java dan Vue, lint, pemeriksaan tipe dan build JAR lulus. Catat hasil aktual sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Periksa UI DMS untuk teks Indonesia yang tersisa, termasuk pesan gagal, judul modal dan label aksesibilitas. Label format di toolbar diperiksa pada C5. Pemilik menguji dua akun dan draw.io lokal dalam bahasa Inggris.
- [ ] Catat hasil tinjauan, kegagalan dan bukti yang masih menunggu pemilik lingkungan.

## Tahap 4 — Penyimpanan gambar tanpa NAS

Lingkup database-images.

### T40

- [x] **Simpan dan baca biner gambar melalui PostgreSQL**

Prasyarat [T31](#t31). Ukuran M. Berkas `M/V8__image_bytes.sql`, `J/storage/ImageStore.java`, `T/storage/ImageTest.java`, `T/storage/StorageFailureTest.java`, `T/MigrationTest.java`.

- [ ] **Kriteria penerimaan** — Migrasi baru membatalkan perubahan bila ada metadata atau referensi lama yang memerlukan file. Pada baseline kosong, simpan data BYTEA dan size_bytes yang cocok. GET per UUID mengembalikan byte dan MIME asli tanpa I/O gambar ke disk. Pertahankan kompatibilitas pemanggil sampai worker dilepas pada T41.
- [x] **Verifikasi terfokus** — `mvn -B -Dtest=MigrationTest,ImageTest,StorageFailureTest test`
- [ ] **Skenario** — Uji PNG, JPEG dan WebP tepat 5.242.880 byte, satu byte di atas, file palsu, ID hilang serta kegagalan SQL. Pastikan tes lama tidak lagi bergantung pada file.

### T41

- [x] **Lepas referensi terakhir tanpa penghapusan file**

Prasyarat [T40](#t40). Ukuran M. Berkas `M/V9__release_image.sql`, `J/storage/ImageCleanup.java`, `R/application-local.yaml`, `T/storage/StorageFailureTest.java`, `T/LocalPackageIT.java`.

- [ ] **Kriteria penerimaan** — Ganti fungsi pelepasan lewat migrasi baru agar mengecek referensi akhir, termasuk Trash, tanpa memasukkan antrean. Hentikan worker dan persyaratan path gambar. Biarkan file serta antrean historis tak tersentuh. Verifikasi JAR tidak lagi meminta DMS_IMAGE_DIR maupun DMS_IMAGES_PATH.
- [x] **Verifikasi terfokus** — `mvn -B -Dtest=StorageFailureTest,ImageTest test`
- [ ] **Skenario** — Uji kontrak tanpa worker atau path gambar. Pemilik memeriksa pelepasan dan pemasangan ulang dalam transaksi sama, dua referensi bersamaan, serta hapus permanen terakhir.

### T42

- [x] **Buktikan transaksi gambar dan preview**

Prasyarat [T41](#t41), [T39](#t39). Ukuran M. Berkas `T/storage/ImageTransactionProbe.java`, `V/images.test.ts`, `V/save.test.ts`, `docs/local.md`, `docs/acceptance.md`.

- [ ] **Kriteria penerimaan** — Draf hanya mengirim gambar yang masih dipakai. Probe eksplisit menguji rollback konflik, penggantian preview dan pelepasan bersamaan pada data uji. Panduan startup serta restart tidak mensyaratkan NAS.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run images.test.ts save.test.ts`
- [ ] **Skenario** — Batalkan paste, drop dan preview pengganti. Pemilik menjalankan mvn -Dtest=ImageTransactionProbe test lalu memeriksa byte, jumlah referensi dan rollback dengan dua sesi.

### C4

Tinjauan setelah T40–T42.

- [x] Unit Java dan Vue, lint, pemeriksaan tipe dan build JAR lulus. Catat hasil aktual sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Tinjau migrasi tambahan sebelum dipakai. Pemilik menguji database tanpa gambar dan fixture terpisah dengan metadata lama. Verifikasi rollback, referensi bersama dan restart tanpa direktori gambar.
- [ ] Catat hasil tinjauan, kegagalan dan bukti yang masih menunggu pemilik lingkungan.

## Tahap 5 — Toolbar format

Lingkup editor-toolbar.

### T43

- [x] **Gunakan ikon pada kontrol format teks**

Prasyarat [T34](#t34), [T38](#t38). Ukuran M. Berkas `F/package.json`, `F/package-lock.json`, `U/editor/Toolbar.vue`, `U/editor/ToolbarButton.vue`, `V/toolbar.test.ts`.

- [x] **Kriteria penerimaan** — Pasang Lucide Vue lokal dengan lockfile. Tampilkan Paragraph, H1–H6, bold, italic, underline, strike, highlight, warna dan link dengan tooltip Inggris, status aktif dan nama aksesibel.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run toolbar.test.ts`
- [ ] **Skenario** — Pilih rentang, gunakan keyboard dan ganti heading. Bandingkan seleksi, aria-pressed dan hasil format pada kedua tema.

### T44

- [x] **Batalkan dan ulangi perubahan draf**

Prasyarat [T43](#t43). Ukuran M. Berkas `U/editor/Toolbar.vue`, `U/editor/ToolbarButton.vue`, `U/platform/theme.css`, `V/toolbar.test.ts`.

- [x] **Kriteria penerimaan** — Undo dan Redo hanya memengaruhi draf. Tombol yang tidak berlaku nonaktif. Menu tambahan menjaga semua kontrol dapat dijangkau di layar sempit.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run toolbar.test.ts`
- [ ] **Skenario** — Uji urutan ketik, format, Undo, Redo dan pembukaan menu tambahan lewat keyboard tanpa menyimpan data.

### T45

- [x] **Simpan perataan paragraf dan judul**

Prasyarat [T43](#t43). Ukuran M. Berkas `U/editor/blocks.ts`, `U/editor/Toolbar.vue`, `J/wiki/DocumentValidator.java`, `T/wiki/DocumentTest.java`, `V/blocks.test.ts`.

- [x] **Kriteria penerimaan** — Left, Center, Right dan Justify bertahan dalam JSON dan tampilan baca. Server memeriksa nilai perataan. Dokumen V1 tanpa atribut tetap valid. Gunakan atribut ekstensi Tiptap yang kompatibel dengan lockfile.
- [x] **Verifikasi terfokus** — `mvn -B -Dtest=DocumentTest test` dan `npm --prefix frontend run test:unit -- --run blocks.test.ts`
- [ ] **Skenario** — Uji keempat nilai pada paragraf dan heading, nilai asing serta dokumen tanpa atribut. Pastikan Save dan buka ulang mempertahankan susunan.

### C5

Tinjauan setelah T43–T45.

- [x] Unit Java dan Vue, lint, pemeriksaan tipe dan build JAR lulus. Catat hasil aktual sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Pastikan toolbar hanya tampil di mode edit. Periksa hasil setelah Save dan perilaku menu saat layar sempit. Pastikan build dapat mengambil dependensi melalui registry yang diizinkan.
- [ ] Catat hasil tinjauan, kegagalan dan bukti yang masih menunggu pemilik lingkungan.

## Tahap 6 — Penyisipan konten kaya

Lingkup editor-toolbar.

### T46

- [x] **Akses daftar dan blok dari toolbar**

Prasyarat [T44](#t44), [T45](#t45). Ukuran M. Berkas `U/editor/Toolbar.vue`, `U/editor/blocks.ts`, `U/wiki/Page.vue`, `V/blocks.test.ts`.

- [x] **Kriteria penerimaan** — Toolbar dan menu garis miring memakai perintah yang sama untuk daftar biasa, nomor, checklist, kutipan, kode, garis pemisah dan callout.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run blocks.test.ts`
- [ ] **Skenario** — Bandingkan JSON hasil dua jalur. Uji urutan blok, status aktif, Undo dan pembatalan menu.

### T47

- [x] **Sisipkan gambar dan edit tabel dari toolbar**

Prasyarat [T46](#t46), [T42](#t42). Ukuran M. Berkas `U/editor/Toolbar.vue`, `U/wiki/Page.vue`, `V/toolbar.test.ts`, `V/images.test.ts`.

- [x] **Kriteria penerimaan** — Picker, paste dan drop memakai jalur draf yang sama. Tabel menyediakan tambah baris, tambah kolom dan hapus hanya pada konteks yang tepat.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run toolbar.test.ts images.test.ts`
- [ ] **Skenario** — Uji picker dibatalkan, gambar invalid, perpindahan fokus sel, perubahan ukuran tabel dan pelepasan sebelum Save.

### T48

- [x] **Daftarkan aksi sisipkan dari modul editor**

Prasyarat [T47](#t47), [T39](#t39). Ukuran M. Berkas `U/editor/Toolbar.vue`, `U/editor/document.ts`, `U/wiki/Page.vue`, `V/document.test.ts`, `E/document.spec.ts`.

- [x] **Kriteria penerimaan** — Toolbar membuka dialog Teams dan draw.io yang sama dengan menu sisipkan. Aksi tambahan hanya tampil ketika penyedia terdaftar. Konten tak dikenal memblokir penyimpanan yang menghilangkan data.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run document.test.ts`
- [ ] **Skenario** — Uji tanpa penyedia graph dan dengan penyedia uji. Perbarui locator Inggris, pastikan pembatalan dan pembukaan ulang menjaga blok lama.

### C6

Tinjauan setelah T46–T48.

- [x] Unit Java dan Vue, lint, pemeriksaan tipe dan build JAR lulus. Catat hasil aktual sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Verifikasi dokumen campuran V1 di kedua tema. Pemilik membuka ulang hasil Save dan memastikan tidak ada blok hilang maupun tombol kosong.
- [ ] Catat hasil tinjauan, kegagalan dan bukti yang masih menunggu pemilik lingkungan.

## Tahap 7 — Visibilitas dan tautan publik

Lingkup guest-access.

### T49

- [x] **Simpan visibilitas secara atomik**

Prasyarat [T42](#t42), [T39](#t39). Ukuran M. Berkas `M/V10__page_visibility.sql`, `J/wiki/PageApi.java`, `T/wiki/ConflictTest.java`, `U/wiki/Page.vue`, `V/save.test.ts`.

- [ ] **Kriteria penerimaan** — Semua halaman lama dan baru Private. Anggota memilih Public atau Private dan mengirim nilai bersama konten, referensi serta modified. Perpindahan tidak mengubah pilihan.
- [x] **Verifikasi terfokus** — `mvn -B -Dtest=ConflictTest test` dan `npm --prefix frontend run test:unit -- --run save.test.ts`
- [ ] **Skenario** — Pastikan pembatalan, kegagalan dan konflik tidak mengubah visibilitas tersimpan. Uji nilai tak dikenal dan dua sesi.

### T50

- [x] **Pulihkan semua halaman sebagai Private**

Prasyarat [T49](#t49). Ukuran M. Berkas `J/wiki/TrashApi.java`, `T/wiki/TrashTest.java`, `U/wiki/Trash.vue`, `V/trash.test.ts`.

- [x] **Kriteria penerimaan** — Restore mengaktifkan ulang dalam status Private pada transaksi yang sama. ID, konten, aturan induk dan referensi tetap utuh. UI memberi tahu pengguna bahwa publikasi ulang diperlukan.
- [x] **Verifikasi terfokus** — `mvn -B -Dtest=TrashTest test` dan `npm --prefix frontend run test:unit -- --run trash.test.ts`
- [ ] **Skenario** — Pulihkan halaman yang sebelumnya Public, ulangi Restore dan verifikasi perilaku ketika induk terhapus.

### T51

- [x] **Izinkan GET publik dengan tampilan baca terbatas**

Prasyarat [T50](#t50). Ukuran M. Berkas `J/identity/SecurityConfig.java`, `J/wiki/PublicPageApi.java`, `J/wiki/ReaderDocument.java`, `T/wiki/PublicPageTest.java`, `T/identity/GuestAccessTest.java`.

- [x] **Kriteria penerimaan** — GET publik hanya menyajikan halaman aktif Public. Susun respons dari atribut yang diizinkan, tanpa akun, XML sumber, metadata privat atau referensi induk tersembunyi. Halaman Private, dalam Trash dan hilang mengembalikan 404 seragam.
- [x] **Verifikasi terfokus** — `mvn -B -Dtest=PublicPageTest,GuestAccessTest test`
- [ ] **Skenario** — Uji akses langsung, sesi habis, konten bersarang dan metode tulis. Verifikasi API anggota serta editor draw.io tetap terlindungi.

### C7

Tinjauan setelah T49–T51.

- [x] Unit Java dan Vue, lint, pemeriksaan tipe dan build JAR lulus. Catat hasil aktual sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Sebelum membuka pembacaan anonim, tinjau payload yang boleh keluar, status 404, default Private dan Restore. Periksa bahwa jalur tulis tetap memerlukan sesi serta CSRF.
- [ ] Catat hasil tinjauan, kegagalan dan bukti yang masih menunggu pemilik lingkungan.

## Tahap 8 — Navigasi dan aset guest

Lingkup guest-access.

### T52

- [x] **Buka tautan halaman tanpa login**

Prasyarat [T51](#t51), [T48](#t48). Ukuran M. Berkas `F/src/App.vue`, `U/wiki/GuestReader.vue`, `U/platform/Shell.vue`, `U/wiki/Page.vue`, `V/guestReader.test.ts`.

- [x] **Kriteria penerimaan** — URL halaman publik bisa di-refresh tanpa login. Guest melihat isi, Sign in dan tema, tanpa mode edit, Trash, area akun atau konversi. Saat halaman tidak tersedia, kosongkan tampilan lama.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run guestReader.test.ts`
- [ ] **Skenario** — Simulasikan tautan valid, 404 dan masuk dari URL yang sama. Periksa tampilan baca tidak mengaktifkan toolbar atau mengubah checklist.

### T53

- [x] **Telusuri pohon publik tanpa mengekspos induk privat**

Prasyarat [T52](#t52). Ukuran M. Berkas `J/wiki/PublicPageApi.java`, `J/wiki/PublicTree.java`, `T/wiki/PublicTreeTest.java`, `U/wiki/GuestReader.vue`, `V/guestReader.test.ts`.

- [x] **Kriteria penerimaan** — Server memproyeksikan ruang, pohon dan breadcrumb dari halaman Public aktif. Anak tampil di leluhur publik terdekat atau akar. Ruang kosong dan ID tersembunyi tidak ikut respons.
- [x] **Verifikasi terfokus** — `mvn -B -Dtest=PublicTreeTest test` dan `npm --prefix frontend run test:unit -- --run guestReader.test.ts`
- [ ] **Skenario** — Uji rantai campuran empat tingkat, induk privat di akar, ruang kosong dan keadaan tanpa konten. Bandingkan pohon anggota yang tetap lengkap.

### T54

- [x] **Batasi gambar dan preview berdasarkan referensi aktif**

Prasyarat [T51](#t51), [T41](#t41). Ukuran M. Berkas `J/identity/SecurityConfig.java`, `J/storage/ImageApi.java`, `J/storage/ImageStore.java`, `T/storage/ImageAccessTest.java`, `T/identity/GuestAccessTest.java`.

- [x] **Kriteria penerimaan** — GET gambar bagi guest menguji keberadaan referensi Public aktif saat membaca byte. URL privat dan hilang tidak dapat dibedakan. Anggota tetap dapat membaca gambar yang dipertahankan di Trash. Respons tidak dipakai ulang melewati cek akses.
- [x] **Verifikasi terfokus** — `mvn -B -Dtest=ImageAccessTest,GuestAccessTest test`
- [ ] **Skenario** — Uji gambar dan preview yang dipakai dua Public serta satu Private. Cabut satu lalu keduanya, ulangi setelah logout dan cek header cache.

### C8

Tinjauan setelah T52–T54.

- [x] Unit Java dan Vue, lint, pemeriksaan tipe dan build JAR lulus. Catat hasil aktual sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Periksa payload aktual dari data sintetis dengan induk privat dan dua halaman publik yang memakai gambar sama. Pastikan perubahan visibilitas terakhir mencabut akses berikutnya.
- [ ] Catat hasil tinjauan, kegagalan dan bukti yang masih menunggu pemilik lingkungan.

## Tahap 9 — Peralihan sesi dan pencabutan akses

Lingkup guest-access.

### T55

- [x] **Tutup tampilan privat saat sesi berakhir**

Prasyarat [T53](#t53), [T54](#t54). Ukuran M. Berkas `F/src/App.vue`, `U/identity/session.ts`, `U/wiki/api.ts`, `U/wiki/Wiki.vue`, `V/sessionChange.test.ts`.

- [x] **Kriteria penerimaan** — Logout dan sesi kedaluwarsa menutup data anggota serta mengabaikan respons lama. Draf privat yang belum tersimpan tidak ditampilkan pada mode guest. Gangguan jaringan dibedakan dari sesi berakhir.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run sessionChange.test.ts`
- [ ] **Skenario** — Simulasikan pergantian tab, respons terlambat, 401, sesi berbeda dan koneksi putus. Pastikan draf tidak terkirim atau terlihat oleh guest.

### T56

- [x] **Pertahankan aturan tulis untuk semua akun**

Prasyarat [T55](#t55). Ukuran M. Berkas `T/identity/LoginTest.java`, `T/identity/LogoutTest.java`, `T/identity/GuestAccessTest.java`, `E/login.ts`, `E/login.spec.ts`.

- [x] **Kriteria penerimaan** — Dua anggota masih dapat masuk dari halaman guest. Mutasi tanpa sesi atau CSRF, akses Trash dan daftar internal ditolak. Login gagal tetap generik.
- [x] **Verifikasi terfokus** — `mvn -B -Dtest=LoginTest,LogoutTest,GuestAccessTest test`
- [ ] **Skenario** — Uji matriks metode baca dan tulis, CSRF hilang serta logout. Pemilik mengulang login valid dan invalid lewat Sign in.

### T57

- [x] **Uji publikasi sampai pencabutan terakhir**

Prasyarat [T56](#t56). Ukuran M. Berkas `E/guest.spec.ts`, `E/document.spec.ts`, `docs/acceptance.md`.

- [ ] **Kriteria penerimaan** — Skenario browser memeriksa Public, Private, Trash, Restore Private dan publikasi ulang. Akses preview dan gambar teruji melalui URL langsung serta sidebar tanpa XML. Tautan Teams tetap tunduk pada izin eksternal.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run typecheck && mvn -B package`
- [ ] **Skenario** — Periksa tipe skrip dan fixture tanpa data riil. Pemilik menjalankan guest.spec.ts dan document.spec.ts dalam konteks terpisah, termasuk navigasi mundur.

### C9

Tinjauan setelah T55–T57.

- [x] Unit Java dan Vue, lint, pemeriksaan tipe dan build JAR lulus. Catat hasil aktual sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Pemilik menjalankan alur guest, dua akun dan pengaktifan ulang dari Trash. Catat bukti respons halaman dan aset pada setiap perubahan hak baca termasuk setelah logout.
- [ ] Catat hasil tinjauan, kegagalan dan bukti yang masih menunggu pemilik lingkungan.

## Tahap 10 — Graph native pertama

Lingkup cinematic-flow.

### T58

- [x] **Render graph contoh dari library lokal**

Prasyarat [T57](#t57), [T48](#t48). Ukuran M. Berkas `G/vendor/cinematic-flow.js`, `G/vendor/source.md`, `G/engine.ts`, `G/GraphCanvas.vue`, `V/graphCanvas.test.ts`.

- [x] **Kriteria penerimaan** — Catat revisi, checksum dan penyesuaian sumber berizin. Adapter Vue memuat graph contoh pada canvas lokal, mengubah tema saat aktif dan melepas listener, timer serta animasi saat ditutup.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run graphCanvas.test.ts`
- [ ] **Skenario** — Mount dua instance, ganti tema, unmount dan buka kembali. Verifikasi sumber tidak diambil saat runtime dan event hanya ditangani satu kali.

### T59

- [x] **Buat dan simpan graph pertama**

Prasyarat [T58](#t58). Ukuran M. Berkas `M/V11__graphs.sql`, `J/graph/GraphApi.java`, `T/graph/GraphTest.java`, `G/GraphEditor.vue`, `U/platform/Shell.vue`.

- [ ] **Kriteria penerimaan** — Anggota membuka Tools → Cinematic Flow dan menyimpan graph bernama dengan satu process. Server menyimpan ID, JSONB terstruktur, penulis sesi dan modified. Nama kosong dan perubahan guest ditolak. Validasi bentuk dasar JSON dan tolak atribut yang belum didukung.
- [x] **Verifikasi terfokus** — `mvn -B -Dtest=GraphTest test`
- [ ] **Skenario** — Uji payload sederhana dan invalid, identitas server serta akses tanpa sesi. Pemilik mencoba New graph, mengubah label dan Save graph.

### T60

- [x] **Buka dan perbarui graph tersimpan**

Prasyarat [T59](#t59). Ukuran M. Berkas `J/graph/GraphApi.java`, `T/graph/GraphTest.java`, `G/GraphLibrary.vue`, `G/GraphEditor.vue`, `V/graphLibrary.test.ts`.

- [x] **Kriteria penerimaan** — Daftar anggota membuka graph terbaru untuk edit. Save graph memeriksa modified, konflik mempertahankan draf dan pembatalan tidak mengubah data server. Menutup editor kotor memakai modal bersama.
- [x] **Verifikasi terfokus** — `mvn -B -Dtest=GraphTest test` dan `npm --prefix frontend run test:unit -- --run graphLibrary.test.ts`
- [ ] **Skenario** — Uji daftar kosong, buka ID, ubah nama, klik ganda, kegagalan dan dua penyimpanan dengan token yang sama.

### C10

Tinjauan setelah T58–T60.

- [x] Unit Java dan Vue, lint, pemeriksaan tipe dan build JAR lulus. Catat hasil aktual sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Periksa asal revisi library dan paket yang dihasilkan. Pemilik membuat graph pertama dari menu Tools, membuka ulang tanpa internet dan mengganti tema tanpa mengotori draf.
- [ ] Catat hasil tinjauan, kegagalan dan bukti yang masih menunggu pemilik lingkungan.

## Tahap 11 — Penyuntingan struktur graph

Lingkup cinematic-flow.

### T61

- [x] **Susun node lewat palet dan panel properti**

Prasyarat [T60](#t60). Ukuran M. Berkas `G/GraphEditor.vue`, `J/graph/GraphApi.java`, `G/Properties.vue`, `G/graphModel.ts`, `V/graphModel.test.ts`.

- [x] **Kriteria penerimaan** — Editor layar penuh memiliki palet kiri, canvas tengah dan properti kanan. Tambah, geser, ubah atau hapus process, conditional, input, output, database dan thread. Label, posisi, ukuran dan warna tersimpan. Perluas skema server untuk properti node.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run graphModel.test.ts`
- [ ] **Skenario** — Uji keenam tipe, koordinat setelah zoom, warna khusus, penghapusan dan muat ulang model dari data tersimpan.

### T62

- [x] **Hubungkan node melalui port**

Prasyarat [T61](#t61). Ukuran M. Berkas `G/engine.ts`, `G/graphModel.ts`, `J/graph/GraphValidator.java`, `J/graph/GraphApi.java`, `T/graph/GraphValidatorTest.java`.

- [x] **Kriteria penerimaan** — Buat, labeli, ubah dan hapus koneksi berarah. Model dan server menolak ID duplikat, nilai posisi tak valid, port atau ujung hilang. Menghapus node tidak meninggalkan koneksi rusak.
- [x] **Verifikasi terfokus** — `mvn -B -Dtest=GraphValidatorTest test`
- [ ] **Skenario** — Uji port masuk dan keluar, arah, dua label cabang, putus koneksi dan payload invalid. Pastikan koneksi utuh setelah export dan load.

### T63

- [x] **Kelola grup serta riwayat draf graph**

Prasyarat [T62](#t62). Ukuran M. Berkas `G/GraphEditor.vue`, `G/graphModel.ts`, `G/engine.ts`, `J/graph/GraphValidator.java`, `V/graphHistory.test.ts`.

- [x] **Kriteria penerimaan** — Buat, pindah, ubah dan lepaskan grup dengan anggota valid. Undo dan Redo memulihkan struktur termasuk koneksi. Pan, zoom dan Fit to screen hanya mengubah viewport.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run graphHistory.test.ts`
- [ ] **Skenario** — Uji anggota ganda atau hilang, Undo setelah hapus node dalam grup, Redo dan Fit setelah resize. Periksa data ekspor tanpa posisi viewport.

### C11

Tinjauan setelah T61–T63.

- [x] Unit Java dan Vue, lint, pemeriksaan tipe dan build JAR lulus. Catat hasil aktual sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Bandingkan JSON sebelum dan sesudah Save graph, termasuk grup, posisi, ukuran, warna, ID dan port. Tinjau pembatalan serta pembukaan ulang dengan tema berbeda.
- [ ] Catat hasil tinjauan, kegagalan dan bukti yang masih menunggu pemilik lingkungan.

## Tahap 12 — Simulasi aliran

Lingkup cinematic-flow.

### T64

- [x] **Atur urutan, warna dan jeda aliran**

Prasyarat [T63](#t63). Ukuran M. Berkas `G/Properties.vue`, `G/graphModel.ts`, `J/graph/GraphValidator.java`, `T/graph/GraphValidatorTest.java`, `V/graphModel.test.ts`.

- [x] **Kriteria penerimaan** — Atur urutan langkah, warna dan delay. JSONB mempertahankan pengaturan di luar ekspor bawaan. Tolak nilai negatif, referensi langkah hilang dan atribut instruksi tak dikenal.
- [x] **Verifikasi terfokus** — `mvn -B -Dtest=GraphValidatorTest test` dan `npm --prefix frontend run test:unit -- --run graphModel.test.ts`
- [ ] **Skenario** — Uji validasi anggota grup, delay nol, langkah berurutan, warna khusus serta simpan dan muat ulang. Pastikan kegagalan validasi menjaga data lama.

### T65

- [x] **Pratinjau cabang sukses dan gagal**

Prasyarat [T64](#t64). Ukuran M. Berkas `G/Properties.vue`, `G/simulation.ts`, `G/GraphEditor.vue`, `J/graph/GraphValidator.java`, `V/simulation.test.ts`.

- [x] **Kriteria penerimaan** — Aturan cabang terstruktur mengarahkan aliran ke jalur terpilih. Pengguna dapat meninjau masing-masing hasil sebelum menyimpan tanpa kode pengguna atau permintaan eksternal. Server menolak aturan cabang di luar format yang disepakati.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run simulation.test.ts`
- [ ] **Skenario** — Gunakan jam uji untuk dua jalur dan jeda berbeda. Uji cabang tidak lengkap, data tak dikenal dan penanganan siklus tanpa eksekusi tanpa batas.

### T66

- [x] **Putar graph dengan kontrol terisolasi**

Prasyarat [T65](#t65). Ukuran M. Berkas `G/GraphPlayer.vue`, `G/GraphCanvas.vue`, `G/GraphEditor.vue`, `G/engine.ts`, `V/graphPlayer.test.ts`.

- [x] **Kriteria penerimaan** — Play, Pause dan Reset bekerja saat edit dan baca. Dua instance independen, tema langsung mengikuti DMS. Reset tidak mengubah definisi dan posisi partikel tidak tersimpan.
- [x] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run graphPlayer.test.ts`
- [ ] **Skenario** — Jalankan dua pemutar, jeda satu, ganti tema dan reset yang lain. Pastikan tidak ada timer ganda, indikator perubahan palsu atau perubahan warna pengguna.

### C12

Tinjauan setelah T64–T66.

- [x] Unit Java dan Vue, lint, pemeriksaan tipe dan build JAR lulus. Catat hasil aktual sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Gunakan jam simulasi terkontrol untuk membandingkan urutan dan cabang sebelum dan sesudah simpan. Periksa tidak ada callback dari input pengguna dan tidak ada animasi tersisa setelah keluar.
- [ ] Catat hasil tinjauan, kegagalan dan bukti yang masih menunggu pemilik lingkungan.

## Tahap 13 — Graph bersama dalam wiki

Lingkup cinematic-flow.

### T67

- [x] **Simpan referensi graph pada halaman secara atomik**

Prasyarat [T66](#t66), [T49](#t49). Ukuran M. Berkas `M/V12__page_graph.sql`, `J/wiki/PageApi.java`, `J/wiki/DocumentValidator.java`, `J/graph/GraphReferences.java`, `T/wiki/PageGraphTest.java`.

- [x] **Kriteria penerimaan** — Blok Tiptap menyimpan ID stabil. Save halaman memeriksa graph dan menyelaraskan relasi unik pada transaksi yang sama. Referensi invalid atau konflik membatalkan seluruh Save. Menghapus halaman tidak menghapus graph.
- [x] **Verifikasi terfokus** — `mvn -B -Dtest=PageGraphTest test`
- [ ] **Skenario** — Uji blok duplikat, ID tidak ada, penggantian dan rollback. Terapkan penguncian graph berurutan untuk referensi lama dan baru saat publikasi.

### T68

- [x] **Konfirmasi perubahan graph yang tampil publik**

Prasyarat [T67](#t67). Ukuran M. Berkas `J/graph/GraphApi.java`, `J/graph/GraphReferences.java`, `T/graph/PublicGraphTest.java`, `G/GraphEditor.vue`, `V/publicGraph.test.ts`.

- [x] **Kriteria penerimaan** — Server memeriksa ulang pemakaian publik saat menyimpan di bawah penguncian yang sama dengan publikasi halaman. Tanpa konfirmasi, tolak perubahan graph publik dan tampilkan modal. Konfirmasi tidak boleh melewati konflik modified.
- [x] **Verifikasi terfokus** — `mvn -B -Dtest=PublicGraphTest test` dan `npm --prefix frontend run test:unit -- --run publicGraph.test.ts`
- [ ] **Skenario** — Uji batal, setuju, konflik setelah setuju dan halaman dipublikasikan sesudah editor terbuka. Batal menjaga draf serta seluruh pembaca tetap melihat data lama.

### T69

- [ ] **Sisipkan graph tersimpan melalui Tiptap**

Prasyarat [T68](#t68), [T48](#t48). Ukuran M. Berkas `G/GraphBlock.ts`, `G/GraphPicker.vue`, `U/editor/document.ts`, `U/wiki/Page.vue`, `V/graphBlock.test.ts`.

- [ ] **Kriteria penerimaan** — Insert graph memilih graph tersimpan dari toolbar dan merender GraphPlayer. Save halaman membuat referensi. Batal tidak menghapus graph mandiri. Dua halaman yang dibuka ulang memakai graph terkini.
- [ ] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run graphBlock.test.ts`
- [ ] **Skenario** — Uji batal pilih, batal halaman, dua blok berbeda, penggantian dan buka ulang setelah perubahan graph. Pastikan halaman tidak perlu disimpan ulang.

### C13

Tinjauan setelah T67–T69.

- [ ] Unit Java dan Vue, lint, pemeriksaan tipe dan build JAR lulus. Catat hasil aktual sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Uji penyimpanan terpisah untuk graph dan halaman. Verifikasi penyimpanan graph publik selalu meminta konfirmasi sebelum akses guest ke graph diaktifkan.
- [ ] Catat hasil tinjauan, kegagalan dan bukti yang masih menunggu pemilik lingkungan.

## Tahap 14 — Graph untuk pembaca publik

Lingkup cinematic-flow.

### T70

- [ ] **Putar graph pada halaman Public**

Prasyarat [T69](#t69), [T54](#t54). Ukuran M. Berkas `J/identity/SecurityConfig.java`, `J/graph/PublicGraphApi.java`, `J/wiki/ReaderDocument.java`, `G/GraphBlock.ts`, `T/graph/GuestGraphTest.java`.

- [ ] **Kriteria penerimaan** — Jalur GET publik mengembalikan hanya definisi pemutaran ketika ada referensi Public aktif. Daftar anggota, penulis dan pemakai lain tetap privat. Akses langsung diperiksa ulang tanpa menggunakan cache lama.
- [ ] **Verifikasi terfokus** — `mvn -B -Dtest=GuestGraphTest test`
- [ ] **Skenario** — Uji dua halaman publik dan satu privat. Hapus referensi satu per satu, ubah ke Private, pindahkan ke Trash dan periksa 404. Guest tidak dapat menulis.

### T71

- [ ] **Buktikan perubahan lintas sesi pada graph bersama**

Prasyarat [T70](#t70). Ukuran M. Berkas `T/graph/GraphSharingProbe.java`, `E/graph.spec.ts`, `docs/acceptance.md`.

- [ ] **Kriteria penerimaan** — Probe eksplisit memeriksa urutan transaksi publikasi dan edit graph. Skenario browser mencakup konfirmasi, konflik, dua halaman, dua pemutar dan pencabutan akses. Graph mandiri tetap ada setelah blok atau halaman terakhir dihapus.
- [ ] **Verifikasi terfokus** — `npm --prefix frontend run typecheck && mvn -B package`
- [ ] **Skenario** — Pemilik menjalankan mvn -Dtest=GraphSharingProbe test dan graph.spec.ts dengan data sintetis. Periksa dua urutan commit dan hasil baca sesudahnya.

### T72

- [ ] **Verifikasi editor graph dalam JAR lokal**

Prasyarat [T71](#t71). Ukuran M. Berkas `T/FrontendJarIT.java`, `E/graph-offline.spec.ts`, `docs/local.md`.

- [ ] **Kriteria penerimaan** — Paket membawa aset library yang digunakan Vue. Uji browser memblokir origin eksternal saat membuat, membuka, memutar dan mengganti tema. Tidak ada CDN, iframe graph atau proses Node saat runtime.
- [ ] **Verifikasi terfokus** — `npm --prefix frontend run typecheck && mvn -B package`
- [ ] **Skenario** — Periksa hasil build dan inventaris aset. Pemilik menjalankan clean verify dan graph-offline.spec.ts dari profil browser bersih menggunakan JAR lokal.

### C14

Tinjauan setelah T70–T72.

- [ ] Unit Java dan Vue, lint, pemeriksaan tipe dan build JAR lulus. Catat hasil aktual sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Pemilik memeriksa dua sesi editor bersamaan dan satu sesi guest. Pastikan pembaruan graph terlihat setelah reload dan akses ditolak setelah referensi publik terakhir hilang.
- [ ] Catat hasil tinjauan, kegagalan dan bukti yang masih menunggu pemilik lingkungan.

## Tahap 15 — Konversi file draw.io

Lingkup drawio-converter.

### T73

- [ ] **Impor file XML sederhana ke draf graph**

Prasyarat [T72](#t72). Ukuran M. Berkas `C/ImportDialog.vue`, `C/readDiagram.ts`, `C/mapCells.ts`, `G/GraphEditor.vue`, `V/importDiagram.test.ts`.

- [ ] **Kriteria penerimaan** — File .drawio atau .xml berisi mxGraphModel atau mxfile biasa menghasilkan preview process dan koneksi. Batasi ukuran, kedalaman dan jumlah elemen sebelum memproses data besar. Tolak XML rusak, kosong, DTD dan entitas eksternal.
- [ ] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run importDiagram.test.ts`
- [ ] **Skenario** — Uji satu diagram valid, satu file rusak, batas tepat dan satu di atas, URL resource serta pembatalan. Pastikan tidak ada request keluar atau Save graph.

### T74

- [ ] **Pilih halaman dari diagram terkompresi**

Prasyarat [T73](#t73). Ukuran M. Berkas `C/readDiagram.ts`, `C/decodePage.ts`, `C/ImportDialog.vue`, `V/importDiagram.test.ts`, `V/fixtures/drawio.ts`.

- [ ] **Kriteria penerimaan** — Pemilih halaman muncul sebelum konversi multi-halaman. Decode hanya halaman pilihan dengan batas ukuran hasil dekompresi. Format biasa dan terkompresi yang setara menghasilkan model yang sama. Gunakan decoder lokal dengan batas keluaran selama dekompresi.
- [ ] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run importDiagram.test.ts`
- [ ] **Skenario** — Uji halaman kedua, input terpotong, Base64 invalid, pembatalan dan keluaran yang melebihi batas. Pastikan hasil parsial dibuang saat gagal.

### T75

- [ ] **Konversi bentuk, grup dan koneksi**

Prasyarat [T74](#t74). Ukuran M. Berkas `C/mapCells.ts`, `C/geometry.ts`, `C/ImportDialog.vue`, `V/mapCells.test.ts`, `V/fixtures/drawio.ts`.

- [ ] **Kriteria penerimaan** — Petakan rectangle, diamond, cylinder dan ellipse sesuai arah. Pertahankan label teks, posisi absolut dari grup, ukuran, keanggotaan, port dan arah. Preview menampilkan jumlah node dan koneksi.
- [ ] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run mapCells.test.ts`
- [ ] **Skenario** — Bandingkan ID unik, posisi grup bertingkat, ujung terhubung, label cabang dan jumlah elemen pada fixture biasa serta terkompresi.

### C15

Tinjauan setelah T73–T75.

- [ ] Unit Java dan Vue, lint, pemeriksaan tipe dan build JAR lulus. Catat hasil aktual sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Bandingkan fixture XML mentah dan terkompresi, termasuk multi-halaman. Tinjau bentuk ambigu dan penolakan input di luar batas tanpa menimpa graph tersimpan.
- [ ] Catat hasil tinjauan, kegagalan dan bukti yang masih menunggu pemilik lingkungan.

## Tahap 16 — Konversi dari halaman wiki

Lingkup drawio-converter.

### T76

- [ ] **Tinjau elemen yang tidak bisa dikonversi persis**

Prasyarat [T75](#t75). Ukuran M. Berkas `C/mapCells.ts`, `C/ImportDialog.vue`, `C/ImportReport.vue`, `V/mapCells.test.ts`.

- [ ] **Kriteria penerimaan** — Tampilkan peringatan per elemen untuk ikon khusus, gambar, ellipse atau cabang ambigu dan koneksi terputus. Bentuk asing menjadi process berlabel. Jangan membuat ujung atau aturan animasi rekaan.
- [ ] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run mapCells.test.ts`
- [ ] **Skenario** — Uji HTML sebagai teks biasa, SVG khusus, gambar tertanam, ellipse ambigu, sisi tanpa target dan label duplikat. Hasil yang valid tetap dapat diedit.

### T77

- [ ] **Buka konversi dari blok draw.io**

Prasyarat [T76](#t76), [T69](#t69). Ukuran M. Berkas `U/wiki/Page.vue`, `U/diagram/DiagramDialog.vue`, `C/ImportDialog.vue`, `G/GraphEditor.vue`, `V/convertBlock.test.ts`.

- [ ] **Kriteria penerimaan** — Convert to Cinematic Flow memakai XML sumber dari blok milik anggota. Pertahankan draf halaman termasuk perubahan lokal, posisi blok, file preview dan XML asli saat beralih editor.
- [ ] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run convertBlock.test.ts`
- [ ] **Skenario** — Uji konversi berhasil, XML rusak, batal pada tiap layar dan guest. Periksa tidak ada graph tersimpan sebelum Save graph.

### T78

- [ ] **Simpan hasil baru dan tawarkan penyisipan**

Prasyarat [T77](#t77). Ukuran M. Berkas `G/GraphEditor.vue`, `U/wiki/Page.vue`, `G/GraphBlock.ts`, `V/convertBlock.test.ts`, `E/converter.spec.ts`.

- [ ] **Kriteria penerimaan** — Save graph membuat graph mandiri baru lewat kedua jalur. Dari wiki, pengguna boleh menambah referensi di samping sumber. Membatalkan penyisipan mempertahankan graph. Save halaman saja yang memublikasikan referensi.
- [ ] **Verifikasi terfokus** — `npm --prefix frontend run test:unit -- --run convertBlock.test.ts graphBlock.test.ts`
- [ ] **Skenario** — Uji konflik Save halaman, batal sesudah Save graph dan pemuatan ulang. Pemilik membuka lagi XML asli dan mengedit graph hasil secara independen.

### C16

Tinjauan setelah T76–T78.

- [ ] Unit Java dan Vue, lint, pemeriksaan tipe dan build JAR lulus. Catat hasil aktual sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Pemilik menjalankan konversi dari file dan blok pada kedua tema. Verifikasi semua pembatalan, peringatan, pemutaran dan edit ulang sumber asli saat internet diblokir.
- [ ] Catat hasil tinjauan, kegagalan dan bukti yang masih menunggu pemilik lingkungan.

## Tahap 17 — Verifikasi dan serah terima lokal

Lingkup semua delta.

### T79

- [ ] **Periksa regresi editor lokal dalam bahasa Inggris**

Prasyarat [T78](#t78). Ukuran M. Berkas `T/DiagramBundleTest.java`, `src/test/resources/diagram.html`, `F/tests/offline/dialog.ts`, `F/tests/offline/diagram.mjs`, `docs/drawio.md`.

- [ ] **Kriteria penerimaan** — Fixture dan pemeriksaan bundle menguji bahasa Inggris serta aset yang benar-benar digunakan. Pertahankan pemeriksaan origin, pesan, ekspor PNG dan edit XML tanpa internet.
- [ ] **Verifikasi terfokus** — `mvn -B -Dtest=DiagramBundleTest test`
- [ ] **Skenario** — Periksa fixture dan inventaris aset. Pemilik menjalankan alur draw.io dengan jaringan eksternal diblokir dan membuka XML sebelum serta sesudah konversi.

### T80

- [ ] **Ulangi alur dokumen setelah upgrade dan restart**

Prasyarat [T79](#t79). Ukuran M. Berkas `E/document.spec.ts`, `E/guest.spec.ts`, `E/converter.spec.ts`, `docs/acceptance.md`.

- [ ] **Kriteria penerimaan** — Matriks mencakup database baru dan upgrade V1–V7 tanpa file gambar lama, halaman lama Private, dua akun, graph bersama, Teams, gambar dan guest. Periksa kedua tema, keyboard, konflik, Trash dan restart tanpa NAS.
- [ ] **Verifikasi terfokus** — `npm --prefix frontend run typecheck && mvn -B package`
- [ ] **Skenario** — Pemilik menjalankan seluruh Playwright lalu memeriksa kembali ID, isi, gambar, preview, pemutaran serta visibilitas sesudah restart. Pisahkan hasil per lingkungan.

### T81

- [ ] **Serahkan langkah verifikasi satu JAR**

Prasyarat [T80](#t80). Ukuran M. Berkas `docs/local.md`, `docs/acceptance.md`, `docs/accounts.md`.

- [ ] **Kriteria penerimaan** — Panduan berisi perintah aktual, konfigurasi eksternal, prasyarat registry, skema wiki dan satu JAR. Tidak ada langkah NAS atau OpenShift. Catat bukti yang tersedia dan tandai sisa uji lokal secara eksplisit.
- [ ] **Verifikasi terfokus** — `npm --prefix frontend run typecheck && mvn -B package`
- [ ] **Skenario** — Cocokkan panduan dengan build, konfigurasi dan nama artefak. Pemilik memverifikasi langkah dari terminal baru. Catat hasil tanpa rahasia atau klaim uji yang belum dijalankan.

### C17

Tinjauan setelah T79–T81.

- [ ] Unit Java dan Vue, lint, pemeriksaan tipe dan build JAR lulus. Catat hasil aktual sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Tinjau hasil JUnit, Vitest, build, migrasi, dua akun, guest dan restart. Catat terpisah hasil lulus, gagal dan yang belum dijalankan oleh pemilik. Jangan menyatakan siap bila masih ada bukti wajib yang belum diperoleh.
- [ ] Catat hasil tinjauan, kegagalan dan bukti yang masih menunggu pemilik lingkungan.
