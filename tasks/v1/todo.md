# DMS V1 — Daftar tugas lokal

[Rencana dan pembagian tanggung jawab](plan.md). Tugas mencakup pengujian positif dan gagal. Ukuran S berarti 1–2 berkas, M berarti 3–5 berkas utama. Pecah lagi jika cakupan membesar.

**Lokasi usulan** J = src/main/java/&lt;paket-dasar&gt;, T = src/test/java/&lt;paket-dasar&gt;, R = src/main/resources, M = R/db/migration, F = frontend, U = F/src/modules, E = F/tests/e2e.

**Verifikasi** Semua perintah dijalankan dari root. Pengguna menjalankan proses lokal termasuk pengujian yang memulai aplikasi atau memerlukan layanan aktif. Jangan menjalankan server otomatis dari skrip pengujian. Untuk Playwright arahkan base URL ke aplikasi lokal yang sudah dijalankan pengguna. Gunakan data uji sintetis. Catat bukti atau status belum diuji.

**Status implementasi** T01–T30 telah diimplementasikan. Kotak utama menunjukkan pekerjaan kode atau dokumentasi. Pemeriksaan yang memerlukan server, database aktif atau tinjauan pengguna tetap terbuka. Lihat [hasil uji](../docs/acceptance.md) dan [petunjuk menjalankan](../docs/local.md). Pengujian beberapa fitur digabung dalam document.spec.ts.

## Tahap 1 — JAR dan kelayakan draw.io

### T01

- [x] **Implementasi JAR Spring Boot** — Java 25 dan endpoint pemeriksaan lokal siap. Verifikasi runtime oleh pengguna masih terbuka.

Prasyarat tidak ada. Ukuran M. Berkas utama `pom.xml`, `J/DmsApplication.java`, `T/BootTest.java`.

**Kriteria penerimaan**

- [ ] JAR berjalan dan merespons tanpa konfigurasi produksi.

**Verifikasi**

- [x] `mvn -Dtest=BootTest test` dan `mvn -B clean verify` lulus. Dua tes MockMvc memeriksa GET (200) dan POST (405) tanpa membuka port.
- [ ] Pengguna menjalankan `java -jar target/dms.jar --spring.profiles.active=local` lalu `curl -i http://localhost:8080/api/health`. Harapkan HTTP 200 dan `{"status":"UP"}`.

### T02

- [x] **Tampilkan Vue dari JAR** — Bangun halaman awal Indonesia dari Vue 3, TypeScript dan Vite melalui Maven.

Prasyarat T01. Ukuran M. Berkas utama `pom.xml`, `F/package.json`, `F/package-lock.json`, `F/index.html`, `F/src/main.ts`.

**Kriteria penerimaan**

- [x] Build bersih memasang dependensi dari lockfile dan mengemas HTML, JS dan CSS dalam JAR.
- [ ] Pengguna memverifikasi UI dan API dari origin yang sama di browser.

**Verifikasi**

- [x] `mvn -B clean verify` lulus, termasuk dua tes MockMvc dan FrontendJarIT.
- [ ] Buka JAR tanpa proses Node, muat ulang halaman dan periksa aset.

### T03

- [x] **Siapkan uji kelayakan draw.io lokal** — Uji kandidat distribusi pada halaman khusus pengujian di JAR tanpa menyertakannya dalam rilis.

Prasyarat T02. Ukuran M. Berkas utama `pom.xml`, `src/test/resources/diagram.html`, `docs/drawio.md`, `T/DiagramBundleTest.java`.

**Kriteria penerimaan**

- [x] Catat tag, checksum, lisensi, aset dan batas distribusi dalam [catatan evaluasi](../docs/drawio.md).
- [x] Uji browser headless draw.io terisolasi sesuai izin pengguna. Dua bentuk bertahan setelah ekspor dan buka ulang XML.

**Verifikasi**

- [x] `mvn -B clean verify` dan build evaluasi dengan `-Ddrawio.war` lulus, termasuk DiagramBundleTest dan FrontendJarIT.
- [ ] Gunakan profil browser bersih, blokir semua origin lain, periksa font, bahasa dan permintaan jaringan.

### Review 1 setelah T01–T03

- [x] Build bersih dan tes tanpa layanan lulus pada verifikasi akhir.
- [ ] Lengkapi uji runtime sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] JAR menyajikan Vue. Catat hasil uji A2 dan kendala sebelum integrasi diagram.
- [ ] Catat hasil, keterbatasan dan tinjauan pengguna sebelum tahap berikutnya.

## Tahap 2 — Akun lokal

### T04

- [x] **Siapkan uji migrasi PostgreSQL terisolasi** — Jalankan Flyway pada database uji kosong dan tabel akun lokal.

Prasyarat T01. Ukuran M. Berkas utama `pom.xml`, `R/application-test.yml`, `M/V1__accounts.sql`, `T/MigrationTest.java`.

**Kriteria penerimaan**

- [ ] Startup kedua tidak mengulang migrasi. Konfigurasi hanya menunjuk skema uji.

**Verifikasi**

- [x] `mvn -Dtest=MigrationTest test`
- [ ] Mulai dua kali dan periksa tabel riwayat migrasi serta skema tujuan.

Database wiki-dms dibuat kosong pada postgres-stagging-db, public. Build dan uji konfigurasi lulus. [MigrationProbe](../docs/local.md) menunggu pengguna.

### T05

- [x] **Buat akun internal** — Sediakan perintah internal satu kali untuk membuat akun tanpa endpoint registrasi.

Prasyarat T04. Ukuran M. Berkas utama `pom.xml`, `J/identity/ProvisionAccount.java`, `T/ProvisionTest.java`, `docs/accounts.md`.

**Kriteria penerimaan**

- [ ] Dua akun bisa dibuat, hash tersimpan, duplikat ditolak dan rahasia tidak muncul pada log.

**Verifikasi**

- [x] `mvn -Dtest=ProvisionTest test`
- [ ] Coba akun duplikat dan pastikan akun asli tetap bisa diverifikasi.

ProvisionTest lulus dengan JDBC tiruan dan hash berbeda. Uji terminal dan database menunggu pengguna. Lihat [panduan akun](../docs/accounts.md).

### T06

- [x] **Masuk lewat formulir** — Hubungkan formulir Indonesia ke sesi cookie Spring Security dan identitas pengguna.

Prasyarat T02, T05. Ukuran M. Berkas utama `J/identity/SecurityConfig.java`, `J/identity/SessionApi.java`, `F/src/main.ts`, `U/identity/Login.vue`, `T/LoginTest.java`.

**Kriteria penerimaan**

- [ ] Login valid membuka halaman awal. Kredensial salah memberi pesan umum dan tidak memberi akses.

**Verifikasi**

- [x] `mvn -Dtest=LoginTest test`
- [ ] Coba dua akun, login gagal dan akses API anonim.

LoginTest lulus dengan sesi MockMvc dan akun sintetis. Login lewat browser belum dijalankan.

### Review 2 setelah T04–T06

- [x] Build bersih dan tes tanpa layanan lulus pada verifikasi akhir.
- [ ] Lengkapi uji runtime sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Dua akun internal dapat masuk ke database uji yang sama.
- [ ] Catat hasil, keterbatasan dan tinjauan pengguna sebelum tahap berikutnya.

## Tahap 3 — Sesi dan antarmuka

### T07

- [x] **Keluar dan akhiri sesi** — Tambahkan Keluar, respons sesi habis dan pemeriksaan CSRF pada perubahan.

Prasyarat T06. Ukuran M. Berkas utama `J/identity/SecurityConfig.java`, `U/identity/session.ts`, `F/src/main.ts`, `T/LogoutTest.java`.

**Kriteria penerimaan**

- [ ] Akses setelah keluar ditolak dan tindakan tanpa token valid gagal.

**Verifikasi**

- [x] `mvn -Dtest=LogoutTest test`
- [ ] Keluar dari satu tab lalu buka API dari tab kedua.

MockMvc membuktikan logout membatalkan sesi dan CSRF wajib. Pemeriksaan dua tab menunggu pengguna.

### T08

- [x] **Siapkan pengujian UI dari login** — Pasang lint, pemeriksaan tipe, Vitest dan Playwright untuk alur masuk dan keluar.

Prasyarat T07. Ukuran M. Berkas utama `F/package.json`, `F/package-lock.json`, `F/tsconfig.json`, `F/eslint.config.js`, `E/login.spec.ts`.

**Kriteria penerimaan**

- [ ] Skrip UI dapat diulang dengan data uji dan gagal jika login rusak.

**Verifikasi**

- [ ] `npm --prefix frontend run test:e2e -- login.spec.ts`
- [ ] Jalankan lint, typecheck dan uji login dari instalasi bersih.

Lint, typecheck dan Vitest lulus sesudah npm ci. Playwright mendeteksi login.spec.ts dengan --list. Eksekusi browser menunggu pengguna.

### T09

- [x] **Pilih tema dan navigasi** — Buat kerangka Vue dengan sidebar, breadcrumb, kontrol tema dan slot isi.

Prasyarat T08. Ukuran M. Berkas utama `F/src/main.ts`, `U/platform/Shell.vue`, `U/platform/theme.css`, `F/tests/unit/theme.test.ts`, `E/theme.spec.ts`.

**Kriteria penerimaan**

- [ ] Tema biru pastel bertahan setelah refresh. Kontrol dapat dijangkau keyboard dan fokus terlihat.

**Verifikasi**

- [ ] `npm --prefix frontend run test:e2e -- theme.spec.ts`
- [ ] Uji kedua tema, kontras, tab dan muat ulang.

Vitest menguji tema, penyimpanan preferensi dan panel. Build, lint dan typecheck lulus. Verifikasi keyboard di browser menunggu pengguna.

### Review 3 setelah T07–T09

- [x] Build bersih dan tes tanpa layanan lulus pada verifikasi akhir.
- [ ] Lengkapi uji runtime sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Keluar membatalkan sesi dan tema bertahan.
- [ ] Catat hasil, keterbatasan dan tinjauan pengguna sebelum tahap berikutnya.

## Tahap 4 — Gambar dan halaman pertama

### T10

- [x] **Unggah dan baca gambar melalui sesi** — Simpan gambar valid ke direktori uji dan baca kembali berdasarkan ID stabil.

Prasyarat T07. Ukuran M. Berkas utama `M/V2__images.sql`, `J/storage/ImageApi.java`, `J/storage/ImageStore.java`, `T/ImageTest.java`.

**Kriteria penerimaan**

- [ ] PNG, JPEG, WebP sampai 5 MiB (5.242.880 byte) diterima. Pengguna anonim, isi palsu, dokumen dan ukuran berlebih ditolak.

**Verifikasi**

- [x] `mvn -Dtest=ImageTest test`
- [ ] Uji tiap format tepat di batas dan satu byte di atasnya. Baca kembali setelah restart.

Uji penyimpanan langsung di direktori sementara lulus untuk ketiga format. Tidak ada endpoint unggah terpisah. Simpan halaman menghubungkan file pada T23.

### T11

- [x] **Buat ruang kerja** — Setelah hak pembuatan disepakati, tampilkan ruang yang dibuat dari sidebar.

Prasyarat T09. Ukuran M. Berkas utama `M/V3__spaces.sql`, `J/wiki/SpaceApi.java`, `U/wiki/Spaces.vue`, `U/platform/Shell.vue`, `E/space.spec.ts`.

**Kriteria penerimaan**

- [ ] Ruang tersimpan di PostgreSQL, muncul setelah refresh dan mengikuti kebijakan akses.

**Verifikasi**

- [ ] `npm --prefix frontend run test:e2e -- space.spec.ts`
- [ ] Buka dari dua sesi dan uji nama kosong serta aturan hak buat.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### T12

- [x] **Buat dan buka halaman** — Tambahkan halaman berjudul dengan dokumen kosong, ID stabil dan URL langsung.

Prasyarat T11. Ukuran M. Berkas utama `M/V4__pages.sql`, `J/wiki/PageApi.java`, `U/wiki/Page.vue`, `U/wiki/Spaces.vue`, `E/page.spec.ts`.

**Kriteria penerimaan**

- [ ] Halaman muncul di ruangnya dan dapat dibuka ulang dari URL oleh akun kedua.

**Verifikasi**

- [ ] `npm --prefix frontend run test:e2e -- page.spec.ts`
- [ ] Uji judul kosong, URL setelah refresh dan akses tanpa sesi.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### Review 4 setelah T10–T12

- [x] Build bersih dan tes tanpa layanan lulus pada verifikasi akhir.
- [ ] Lengkapi uji runtime sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Gambar dibaca ulang dan halaman dibuka dari URL langsung.
- [ ] Catat hasil, keterbatasan dan tinjauan pengguna sebelum tahap berikutnya.

## Tahap 5 — Pohon dan tempat sampah

### T13

- [x] **Buat halaman anak** — Pilih induk dalam ruang yang sama dan tampilkan jalur halaman.

Prasyarat T12. Ukuran M. Berkas utama `J/wiki/PageApi.java`, `J/wiki/PageTree.java`, `U/wiki/Tree.vue`, `U/wiki/Page.vue`, `E/tree.spec.ts`.

**Kriteria penerimaan**

- [ ] Pohon dan breadcrumb konsisten setelah refresh. Induk lintas ruang ditolak.

**Verifikasi**

- [ ] `npm --prefix frontend run test:e2e -- document.spec.ts`
- [ ] Buat tiga tingkat dan coba induk yang tidak valid.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### T14

- [x] **Pindahkan halaman** — Ubah induk melalui pemilih tujuan yang memvalidasi hierarki di server.

Prasyarat T13. Ukuran M. Berkas utama `J/wiki/PageTree.java`, `J/wiki/PageApi.java`, `U/wiki/Tree.vue`, `E/move.spec.ts`.

**Kriteria penerimaan**

- [ ] ID dan anak tetap sama, breadcrumb berubah dan siklus ditolak.

**Verifikasi**

- [ ] `npm --prefix frontend run test:e2e -- document.spec.ts`
- [ ] Pindahkan cabang, lalu coba jadikan turunannya sebagai induk.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### T15

- [x] **Hapus ke tempat sampah** — Blokir penghapusan induk dengan anak aktif. Tampilkan tempat sampah dan izinkan semua pengguna masuk menghapus permanen setelah mengetik judul.

Prasyarat T14. Ukuran M. Berkas utama `M/V5__trash.sql`, `J/wiki/TrashApi.java`, `U/platform/Shell.vue`, `U/wiki/Trash.vue`, `E/trash.spec.ts`.

**Kriteria penerimaan**

- [ ] Halaman hilang dari pohon aktif dan tampil di Tempat Sampah. Akses anonim ditolak.

**Verifikasi**

- [ ] `npm --prefix frontend run test:e2e -- document.spec.ts`
- [ ] Hapus daun dan uji kasus induk sesuai keputusan sebelum tugas ini.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### Review 5 setelah T13–T15

- [x] Build bersih dan tes tanpa layanan lulus pada verifikasi akhir.
- [ ] Lengkapi uji runtime sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Pohon konsisten setelah pindah dan hapus.
- [ ] Catat hasil, keterbatasan dan tinjauan pengguna sebelum tahap berikutnya.

## Tahap 6 — Pemulihan dan Simpan

### T16

- [x] **Pulihkan halaman** — Aktifkan kembali halaman yang sama sesuai aturan tujuan pemulihan.

Prasyarat T15. Ukuran M. Berkas utama `J/wiki/TrashApi.java`, `U/wiki/Trash.vue`, `E/restore.spec.ts`.

**Kriteria penerimaan**

- [ ] ID tidak berubah, tidak ada duplikasi, dan induk yang hilang ditangani sesuai keputusan.

**Verifikasi**

- [ ] `npm --prefix frontend run test:e2e -- document.spec.ts`
- [ ] Pulihkan sekali lalu ulangi permintaan. Periksa pohon dan tempat sampah.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### T17

- [x] **Simpan teks Tiptap** — Pasang Tiptap Vue dan hubungkan paragraf ke aksi Simpan di halaman.

Prasyarat T10, T12. Ukuran M. Berkas utama `F/package.json`, `F/package-lock.json`, `U/wiki/Page.vue`, `J/wiki/PageApi.java`, `T/SaveTest.java`.

**Kriteria penerimaan**

- [ ] Judul, JSONB, penulis dari sesi dan waktu server disimpan bersama. Simpan A lalu B hanya menyisakan B.

**Verifikasi**

- [x] Vitest menjalankan `frontend/tests/unit/save.test.ts`.
- [ ] Muat ulang dari akun kedua dan periksa satu isi halaman di database uji.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### T18

- [x] **Pertahankan draf belum tersimpan** — Tambahkan indikator perubahan, peringatan navigasi dan penanganan gagal simpan.

Prasyarat T17. Ukuran M. Berkas utama `U/wiki/Page.vue`, `U/editor/SaveBar.vue`, `E/draft.spec.ts`.

**Kriteria penerimaan**

- [ ] Tidak ada autosave. Klik ganda mengirim satu permintaan. Kegagalan mempertahankan teks lokal.

**Verifikasi**

- [ ] `npm --prefix frontend run test:e2e -- document.spec.ts`
- [ ] Batalkan navigasi, putuskan respons uji lalu coba lagi.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### Review 6 setelah T16–T18

- [x] Build bersih dan tes tanpa layanan lulus pada verifikasi akhir.
- [ ] Lengkapi uji runtime sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Pemulihan dan Simpan manual bekerja tanpa autosave.
- [ ] Catat hasil, keterbatasan dan tinjauan pengguna sebelum tahap berikutnya.

## Tahap 7 — Konflik dan blok Tiptap

### T19

- [x] **Cegah penimpaan dari tab lama** — Periksa waktu perubahan secara atomik saat menyimpan halaman aktif.

Prasyarat T15, T18. Ukuran M. Berkas utama `J/wiki/PageApi.java`, `T/ConflictTest.java`, `U/editor/SaveBar.vue`, `E/conflict.spec.ts`.

**Kriteria penerimaan**

- [ ] Konflik atau halaman terhapus menolak simpan dan draf tetap bisa disalin. Transaksi gagal menjaga data tersimpan.

**Verifikasi**

- [x] ConflictTest lulus saat build Maven.
- [ ] Gunakan dua sesi dan simulasi kegagalan transaksi PostgreSQL.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### T20

- [x] **Format teks dari toolbar** — Daftarkan H1–H6, tebal, miring, garis bawah, coret, warna, sorotan dan tautan.

Prasyarat T18. Ukuran M. Berkas utama `U/editor/Toolbar.vue`, `U/wiki/Page.vue`, `J/wiki/DocumentValidator.java`, `J/wiki/PageApi.java`, `E/format.spec.ts`.

**Kriteria penerimaan**

- [ ] Format tampil kembali setelah simpan. Validasi server menolak dokumen tak dikenal dan clipboard tidak menjalankan HTML mentah.

**Verifikasi**

- [x] DocumentTest lulus saat build Maven.
- [ ] Periksa toolbar dan tampilan format di browser.
- [ ] Tempel teks berformat dan uji blok tak dikenal tanpa kehilangan isi terakhir.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### T21

- [x] **Sisipkan blok lewat perintah garis miring** — Buat registrasi blok untuk mode baca dan edit serta menu Sisipkan dengan pintasan garis miring.

Prasyarat T20. Ukuran M. Berkas utama `U/editor/blocks.ts`, `U/editor/Insert.vue`, `U/wiki/Page.vue`, `J/wiki/DocumentValidator.java`, `E/blocks.spec.ts`.

**Kriteria penerimaan**

- [ ] Daftar, checklist, kutipan, pemisah dan kotak informasi tetap berurutan. Batal tidak mengubah isi.

**Verifikasi**

- [x] Vitest menjalankan `frontend/tests/unit/blocks.test.ts`.
- [ ] Gunakan keyboard untuk menyisipkan tiap blok dan buka ulang.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### Review 7 setelah T19–T21

- [x] Build bersih dan tes tanpa layanan lulus pada verifikasi akhir.
- [ ] Lengkapi uji runtime sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Konflik tidak menghapus draf. Format dan blok bertahan.
- [ ] Catat hasil, keterbatasan dan tinjauan pengguna sebelum tahap berikutnya.

## Tahap 8 — Konten kaya dan gambar

### T22

- [x] **Tambahkan tabel dan kode** — Sediakan tabel dan blok kode dengan penyorotan sintaks melalui registrasi blok.

Prasyarat T21. Ukuran M. Berkas utama `F/package.json`, `F/package-lock.json`, `U/editor/blocks.ts`, `J/wiki/DocumentValidator.java`, `E/code-table.spec.ts`.

**Kriteria penerimaan**

- [ ] Sel dan kode bertahan setelah refresh. Kode tampil sebagai teks.

**Verifikasi**

- [x] Vitest menjalankan `frontend/tests/unit/blocks.test.ts`.
- [ ] Uji tabel beberapa baris serta kode dengan karakter HTML.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### T23

- [x] **Tempel gambar ke halaman** — Pratinjau clipboard dan drag-and-drop tetap di browser. Tulis ke penyimpanan hanya saat Simpan bersama konten.

Prasyarat T10, T21. Ukuran M. Berkas utama `U/editor/ImageBlock.vue`, `U/editor/blocks.ts`, `J/wiki/DocumentValidator.java`, `J/wiki/PageApi.java`, `E/image.spec.ts`.

**Kriteria penerimaan**

- [ ] Gambar muncul setelah restart. Halaman lain tetap bisa menggunakan ID yang sama.

**Verifikasi**

- [ ] `npm --prefix frontend run test:e2e -- document.spec.ts`
- [ ] Uji kedua cara input dan tolak referensi gambar yang tidak ada.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### T24

- [x] **Tangani NAS penuh** — Lindungi transaksi gagal. Hapus gambar yang dilepas saat Simpan atau hapus permanen setelah referensi terakhir hilang. Catat untuk dicoba ulang jika NAS gagal.

Prasyarat T23. Ukuran M. Berkas utama `J/storage/ImageStore.java`, `U/editor/ImageBlock.vue`, `T/StorageFailureTest.java`, `E/image-error.spec.ts`.

**Kriteria penerimaan**

- [ ] Tidak muncul sukses palsu, referensi rusak atau kehilangan draf. Aset aktif dan terhapus tetap aman.

**Verifikasi**

- [x] StorageFailureTest lulus saat build Maven.
- [ ] Gunakan simulasi gagal tulis pada penyimpanan uji dan batalkan unggahan. Jangan memenuhi NAS asli.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### Review 8 setelah T22–T24

- [x] Build bersih dan tes tanpa layanan lulus pada verifikasi akhir.
- [ ] Lengkapi uji runtime sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Gambar, tabel dan kode bertahan. Kegagalan tulis terlihat.
- [ ] Catat hasil, keterbatasan dan tinjauan pengguna sebelum tahap berikutnya.

## Tahap 9 — Teams dan diagram

### T25

- [x] **Sisipkan tautan Teams** — Hubungkan /teams dan Sisipkan ke dialog URL HTTPS dan label serta kartu yang bisa diedit.

Prasyarat T21. Ukuran M. Berkas utama `U/teams-link/TeamsLink.vue`, `U/editor/blocks.ts`, `J/wiki/DocumentValidator.java`, `E/teams.spec.ts`.

**Kriteria penerimaan**

- [ ] Parameter URL utuh, label berupa teks dan kartu membuka tab baru. Batal dan hapus tidak mengubah file eksternal.

**Verifikasi**

- [ ] `npm --prefix frontend run test:e2e -- document.spec.ts`
- [ ] Coba host tiruan, skema salah dan tautan valid. Periksa tidak ada pengambilan metadata, upload, URL lengkap di log atau Graph API.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### T26

- [x] **Buka draw.io dari halaman** — Setelah bukti A2 lolos, paketkan aset terkunci dan buka dialog lokal dari menu.

Prasyarat T03, T21. Ukuran M. Berkas utama `pom.xml`, `U/diagram/DiagramDialog.vue`, `U/editor/blocks.ts`, `E/diagram-open.spec.ts`, `docs/drawio.md`.

**Kriteria penerimaan**

- [ ] Editor memuat aset lokal dalam bahasa Indonesia. Pesan hanya diterima dari origin, jendela dan tipe yang sesuai.

**Verifikasi**

- [ ] `npm --prefix frontend run test:e2e -- document.spec.ts`
- [ ] Buka dari JAR tanpa internet dan batalkan. Uji pesan dari jendela lain.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### T27

- [x] **Simpan dan edit diagram** — Terima XML dan pratinjau PNG lokal sebagai satu blok. Simpan keduanya bersama isi halaman.

Prasyarat T23, T26. Ukuran M. Berkas utama `U/diagram/DiagramDialog.vue`, `U/diagram/DiagramBlock.vue`, `J/wiki/DocumentValidator.java`, `J/wiki/PageApi.java`, `E/diagram.spec.ts`.

**Kriteria penerimaan**

- [ ] Konfirmasi dialog hanya mengubah draf. Setelah Simpan, XML dan PNG cocok. Batal atau gagal ekspor menjaga diagram tersimpan.

**Verifikasi**

- [ ] `npm --prefix frontend run test:e2e -- document.spec.ts`
- [ ] Gambar, simpan, buka ulang, edit, batalkan lalu uji kegagalan ekspor.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### Review 9 setelah T25–T27

- [x] Build bersih dan tes tanpa layanan lulus pada verifikasi akhir.
- [ ] Lengkapi uji runtime sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Kartu Teams serta edit diagram lokal bertahan saat halaman dibuka ulang.
- [ ] Catat hasil, keterbatasan dan tinjauan pengguna sebelum tahap berikutnya.

## Tahap 10 — Verifikasi dan serah terima lokal

### T28

- [x] **Siapkan uji dokumen lengkap dengan dua akun** — Jalankan alur terpadu dengan data uji dan tinjau seluruh syarat V1.

Prasyarat T16, T19, T22, T24, T25, T27. Ukuran S. Berkas utama `E/document.spec.ts`, `docs/acceptance.md`.

**Kriteria penerimaan**

- [ ] Setelah simpan A lalu B, pindah, hapus dan pulihkan, hanya B tersedia beserta gambar, diagram dan tautan. Tanpa sesi semua konten ditolak.

**Verifikasi**

- [ ] `npm --prefix frontend run test:e2e -- document.spec.ts`
- [ ] Ulangi pada kedua tema dengan keyboard dan muat ulang dari JAR.

Implementasi dan uji otomatis tanpa layanan lulus. Verifikasi runtime oleh pengguna tetap terbuka.

### T29

- [x] **Verifikasi paket lokal dari build bersih** — Siapkan satu JAR berisi UI, API dan editor diagram menggunakan profil lokal.

Prasyarat T28. Ukuran S. Berkas utama `pom.xml`, `docs/local.md`.

**Kriteria penerimaan**

- [x] Konfigurasi JAR mengambil direktori gambar dari lingkungan. Aset statis disertakan tanpa node_modules.

**Verifikasi**

- [x] `mvn -B clean verify`
- [x] Periksa daftar aset JAR dan jalur konfigurasi lokal tanpa memulai aplikasi.

Build bersih, 21 tes Java termasuk pemeriksaan isi JAR dan header iframe, 13 tes Vue, lint, pemeriksaan tipe, serta tiga uji ulang draw.io dari disk lulus. JAR lokal menunggu dijalankan pengguna.

### T30

- [x] **Serahkan panduan menjalankan DMS** — Dokumentasikan prasyarat, perintah lokal, penghentian dan pemeriksaan hasil oleh pemilik host.

Prasyarat T29. Ukuran S. Berkas utama `docs/local.md`, `docs/acceptance.md`.

**Kriteria penerimaan**

- [x] Panduan membedakan mode pengembangan dan JAR. Sintaks perintah dan tautan lokal sudah diperiksa.
- [ ] Setelah pengguna menjalankan ulang aplikasi dan masuk, data uji serta gambar tetap ada.

**Verifikasi**

- [ ] `npm --prefix frontend run test:e2e -- document.spec.ts`
- [ ] Pemilik host mengulangi alur dokumen lokal dan mencatat hasil. Tandai belum diuji sampai ada hasil.

### Review 10 setelah T28–T30

- [x] Build bersih dan tes tanpa layanan lulus pada verifikasi akhir.
- [ ] Lengkapi uji runtime sesuai [aturan verifikasi](plan.md#verifikasi).
- [ ] Pemilik host mengonfirmasi alur dua akun dan restart lokal.
- [ ] Catat hasil, keterbatasan dan tinjauan pengguna sebelum tahap berikutnya.
