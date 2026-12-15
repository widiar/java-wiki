Source spec: SPEC.md

# DMS V1 — Rencana implementasi lokal

**Status** Spesifikasi disetujui dalam percakapan. Rencana disetujui untuk pengembangan lokal. Acuan [spesifikasi](../SPEC.md), [peta modul](../spec/capability-map.md) dan arahan terbaru pengguna tentang lingkungan lokal.

## Lingkup dan penanggung jawab

Host ini hanya untuk development lokal. Pengguna menjalankan aplikasi, database, proses pendukung dan uji yang memerlukan aplikasi aktif. Agen menyiapkan perubahan, instruksi dan pemeriksaan yang tidak memulai layanan. Perintah di dokumen adalah target untuk tahap implementasi. Catat hasil aktual dari pengguna sebelum menandai uji runtime lulus. Tidak ada pengecekan CLI atau cluster OpenShift, deployment, pembuatan image maupun akses produksi dalam rencana ini. Verifikasi deployment pada spesifikasi tetap di luar tahap lokal.

Saat inspeksi hanya ada spesifikasi. Java 25 Azul Zulu, Maven 3.10.3, Node 26.14.0 dan npm 11.21.3 tersedia. Belum ada build, lockfile, skema atau pengujian aplikasi. Pilih dan kunci patch dependensi setelah uji kompatibilitas pada T01–T03 dan T17. Jangan menganggap versi kandidat sudah lolos.

## Arsitektur dan aliran data

- Satu proyek Maven berdasarkan fitur. Saat development, Vue 3 + TypeScript dilayani Vite dengan proksi API lokal. Saat dikemas, Spring Boot 4 menyajikan aset Vue dan draw.io dari JAR yang sama. Nama artefak usulan `target/dms.jar`.
- Spring Security menyediakan sesi dan identitas penulis. Akun dibuat internal. Flyway menambah skema per fitur pada PostgreSQL uji terisolasi. Konfigurasi database dan direktori gambar lokal disediakan dari luar repo. Jangan gunakan data produksi.
- Satu baris halaman dengan ID stabil, induk, ruang, judul, JSONB Tiptap, penulis, waktu ubah dan penanda penghapusan. Simpan mengganti isi dan referensi aset dalam transaksi tunggal. Usulan pemeriksaan waktu ubah atomik mencegah draf lama menimpa perubahan lain tanpa riwayat. Hapus dan Pulihkan hanya mengubah status dan posisi sesuai keputusan pengguna.
- Tulis gambar ke direktori lokal uji sebelum menghubungkan ID ke halaman. Kegagalan transaksi mempertahankan isi tersimpan. Lindungi gambar yang dipakai bersama dan di tempat sampah. Jangan menghapus file yatim otomatis tanpa kebijakan.
- Blok Teams menyimpan URL dan label. Diagram memakai XML serta ID pratinjau PNG lokal. Dialog hanya mengubah draf. Simpan halaman menjadi satu-satunya aksi persisten untuk isi.

## Dependensi

Panah berarti prasyarat → konsumen. Detail dependensi langsung ada di setiap tugas.

- JAR → Vue → uji kelayakan draw.io. Ini eksperimen terisolasi. Integrasi editor menunggu T26.
- PostgreSQL → akun → sesi → kerangka Vue → ruang → halaman → pohon → tempat sampah.
- Sesi → penyimpanan gambar. Halaman dan penyimpanan → editor → blok. Blok membuka jalur tabel, Teams, gambar dan diagram.
- Semua jalur bertemu pada uji dokumen lengkap → JAR lokal → serah terima.
- Penyimpanan dan tema bisa dikerjakan terpisah setelah sesi tersedia. Urutkan migrasi Flyway dan perubahan bersama pada registrasi blok agar tidak bertabrakan.

## Daftar tugas

[Rincian 30 tugas dan 10 titik review](todo.md). Urutan berikut adalah urutan pengerjaan yang diusulkan.


### 1. JAR dan kelayakan draw.io

- [T01](todo.md#t01) Jalankan Spring Boot dari JAR
- [T02](todo.md#t02) Tampilkan Vue dari JAR
- [T03](todo.md#t03) Uji kelayakan draw.io lokal

### 2. Akun lokal

- [T04](todo.md#t04) Uji migrasi PostgreSQL terisolasi
- [T05](todo.md#t05) Buat akun internal
- [T06](todo.md#t06) Masuk lewat formulir

### 3. Sesi dan antarmuka

- [T07](todo.md#t07) Keluar dan akhiri sesi
- [T08](todo.md#t08) Jalankan pengujian UI dari login
- [T09](todo.md#t09) Pilih tema dan navigasi

### 4. Gambar dan halaman pertama

- [T10](todo.md#t10) Unggah dan baca gambar melalui sesi
- [T11](todo.md#t11) Buat ruang kerja
- [T12](todo.md#t12) Buat dan buka halaman

### 5. Pohon dan tempat sampah

- [T13](todo.md#t13) Buat halaman anak
- [T14](todo.md#t14) Pindahkan halaman
- [T15](todo.md#t15) Hapus ke tempat sampah

### 6. Pemulihan dan Simpan

- [T16](todo.md#t16) Pulihkan halaman
- [T17](todo.md#t17) Simpan teks Tiptap
- [T18](todo.md#t18) Pertahankan draf belum tersimpan

### 7. Konflik dan blok Tiptap

- [T19](todo.md#t19) Cegah penimpaan dari tab lama
- [T20](todo.md#t20) Format teks dari toolbar
- [T21](todo.md#t21) Sisipkan blok lewat perintah garis miring

### 8. Konten kaya dan gambar

- [T22](todo.md#t22) Tambahkan tabel dan kode
- [T23](todo.md#t23) Tempel gambar ke halaman
- [T24](todo.md#t24) Tangani NAS penuh

### 9. Teams dan diagram

- [T25](todo.md#t25) Sisipkan tautan Teams
- [T26](todo.md#t26) Buka draw.io dari halaman
- [T27](todo.md#t27) Simpan dan edit diagram

### 10. Verifikasi dan serah terima lokal

- [T28](todo.md#t28) Uji dokumen lengkap dengan dua akun
- [T29](todo.md#t29) Verifikasi paket lokal dari build bersih
- [T30](todo.md#t30) Serahkan panduan menjalankan DMS

## Verifikasi

Pada setiap review, periksa perubahan dan jalur gagal, perbarui panduan terkait, lalu rekam hasil pengujian. Perintah build dan uji berikut adalah panduan bagi pengguna bila melibatkan proses lokal. Sampai skrip tersedia, tandai pemeriksaan terkait belum tersedia.

1. Build bersih dan uji Java dengan `mvn -B clean verify` menggunakan konfigurasi uji terisolasi. Uji terfokus tercantum per tugas.
2. Setelah T08, jalankan `npm --prefix frontend ci`, `npm --prefix frontend run lint` dan `npm --prefix frontend run typecheck`. Setelah T09, tambah `npm --prefix frontend run test:unit -- --run`.
3. Pengguna menjalankan `mvn spring-boot:run -Dspring-boot.run.profiles=local` dan `npm --prefix frontend run dev` pada dua terminal, atau `java -jar target/dms.jar --spring.profiles.active=local` untuk paket tunggal. Jalankan hanya satu mode pada satu waktu. Untuk uji browser gunakan `npm --prefix frontend run test:e2e` dengan URL lokal uji yang sesuai.
4. Bukti akhir harus mencakup login dua akun, konflik tanpa riwayat, unggah dan kegagalan tulis, Teams, draw.io tanpa koneksi keluar, pemulihan isi terakhir dan restart lokal. Jangan tandai lulus berdasarkan build saja.

## Risiko dan keputusan terbuka

| Sebelum | Risiko atau keputusan | Tindakan |
|---|---|---|
| T03 dan T26 | Distribusi lokal draw.io belum terbukti | Ikuti [syarat A2](../spec/SPEC-diagram.md). Jika gagal, dokumentasikan dan minta keputusan. Jangan beralih otomatis ke layanan luar. Jalur wiki tetap dapat direncanakan secara terpisah. |
| T04 | Database dan skema uji belum ditentukan | Konfirmasi versi PostgreSQL dan skema terisolasi. Pengguna mengatur koneksi lokal di luar repo. |
| T10 | Direktori gambar lokal dan definisi ukuran maksimum | Konfirmasi direktori uji dan nilai byte untuk 5 MB agar uji batas konsisten. |
| T11 | Siapa yang boleh membuat ruang kerja? | Minta keputusan sebelum menerapkan hak buat ruang. Hak halaman sudah disepakati. |
| T15–T16 | Induk yang masih memiliki anak atau tujuan pulih yang sudah hilang | Sepakati aturan dengan pengguna, termasuk apakah tempat sampah dapat dikosongkan. Hindari penghapusan permanen tanpa persetujuan. |
| T24 | Unggahan batal atau tidak dirujuk | Catat dampak ruang disk dan minta kebijakan sebelum menerapkan pembersihan. |

Persetujuan rencana berlaku untuk urutan kerja lokal. Keputusan terbuka tidak dianggap terjawab oleh persetujuan tersebut.
