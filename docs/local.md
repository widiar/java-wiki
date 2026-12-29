# Menjalankan DMS di host development

Jalankan perintah dari root proyek di Bash. JAR hasil build tersedia di `target/dms.jar`. Pemilik host menjalankan migrasi, membuat akun uji dan menyalakan aplikasi. Tidak ada akun bawaan.

## Build dan jalankan dengan satu perintah

Dengan PostgreSQL aktif, jalankan `./run-local.sh` dari root proyek. Script memuat Java 25 dan Maven dari HDD jika tersedia, lalu menjalankan `mvn clean package` termasuk build Vue. Hentikan Vite dulu karena Maven memasang ulang dependensi frontend.

Script memakai variabel `DATASOURCE_URL`, `DATASOURCE_USERNAME` dan `DATASOURCE_PASSWORD` bila sudah diatur. Default koneksi ke `wiki-dms` di `127.0.0.1:5433` dengan skema `wiki`. Setelah build sukses, terminal menanyakan kredensial PostgreSQL yang belum diatur. Kata sandi tidak ditampilkan.

Flyway menjalankan migrasi yang tertunda saat startup. Script mengikuti alamat pada profil `local`. Dengan `server.address: 0.0.0.0`, aplikasi mendengarkan di semua antarmuka IPv4. Setelah Spring Boot siap, buka [DMS lokal](http://127.0.0.1:8080/) atau `http://<IP-LAN-host>:8080/` dari perangkat lain di jaringan yang sama. Gunakan jaringan tepercaya karena koneksi ini memakai HTTP. Tekan Ctrl+C untuk berhenti. Untuk hanya membuat JAR tanpa menyalakan aplikasi atau menjalankan migrasi, gunakan `./run-local.sh --build-only`.

## Kalender WFH

Lihat [pengaturan Calendar](calendar.md) untuk rotasi empat grup, libur dan jadwal freeze.

## Navigasi sidebar

Tekan **Ctrl+K** atau **Cmd+K** untuk mencari judul halaman atau nama ruang. Gunakan panah dan Enter untuk membuka hasil. Guest hanya melihat halaman publik. Klik nama ruang atau panah di samping halaman untuk membuka dan menutup cabang. Saat membuka tautan, sidebar menampilkan jalur ke halaman aktif. Browser menyimpan cabang yang terbuka secara terpisah untuk tiap akun dan guest.

Admin dapat menyeret ruang atau halaman ke garis di atas atau di bawah baris lain untuk mengatur urutan. Alternatifnya, gunakan **⋯ → Move up** atau **Move down**. Urutan berlaku untuk semua pembaca sesuai hak aksesnya.

Seret halaman ke tengah baris halaman lain untuk menjadikannya anak, atau ke nama ruang untuk menaruhnya di tingkat teratas. Menu **⋯ → Move** juga menyediakan pilihan ruang dan induk. Seluruh cabang ikut berpindah dengan status akses semula. URL lama dialihkan selama ruang asal masih ada.

Admin dapat mengklik ikon di samping nama ruang atau halaman untuk memilih emoji. **Use default icon** mengembalikan ikon bawaan. Semua pembaca melihat ikon yang sama di sidebar.

Arahkan kursor ke ruang lalu klik **+** untuk membuat halaman. Menu **⋯** pada halaman menyediakan **New child page**, **Move**, dan **Delete**. Di desktop, seret pembatas sidebar untuk menyesuaikan lebarnya atau fokuskan pembatas dan tekan panah kiri atau kanan.

## Mengubah Home

Flyway V14 membuat halaman **Home** di luar daftar ruang. Admin dapat membuka **Home → Edit**, mengubah judul dan isi dengan editor yang sama seperti halaman lain, lalu menekan **Save**. Home selalu **Public**. Guest melihat hasilnya saat membuka atau memuat ulang Home. Home tidak dapat dipindahkan atau dihapus.

## 1. Siapkan terminal

Database kosong `wiki-dms` sudah dibuat di container `postgres-stagging-db`, PostgreSQL 19.0, port 5433. Skema yang digunakan adalah `wiki`. Gunakan akun PostgreSQL yang punya izin membuat tabel, indeks, fungsi dan trigger di database ini. Kredensial PostgreSQL berbeda dari akun yang digunakan untuk masuk ke halaman DMS.

```bash
cd /mnt/data/ai/projects/dms-app
source /mnt/data/ai/tools/java-env.sh
export DATASOURCE_URL="jdbc:postgresql://127.0.0.1:5433/wiki-dms?currentSchema=wiki"
read -rp 'Pengguna PostgreSQL: ' DATASOURCE_USERNAME
read -rsp 'Kata sandi PostgreSQL: ' DATASOURCE_PASSWORD
echo
export DATASOURCE_USERNAME DATASOURCE_PASSWORD
```

Biarkan terminal ini terbuka. Nilai di atas berlaku untuk sesi terminal ini. Jangan masukkan kata sandi dalam argumen perintah, source code, chat atau log.

## 2. Inisialisasi sekali

Periksa URL uji sebelum menjalankan perintah. MigrationProbe menerapkan migrasi dari proyek ke skema `wiki` dalam database `wiki-dms`, kemudian menguji bahwa eksekusi kedua tidak mengulang migrasi. Tunggu sampai sukses sebelum lanjut. Aplikasi juga menjalankan Flyway saat startup. Bila checksum berbeda, hentikan dan tinjau riwayat tanpa clean atau repair otomatis.

```bash
mvn -Dtest=MigrationProbe test
```

Buat Admin pertama lewat prompt terminal. Tambahkan akun berikutnya melalui **Users → New user**. Untuk pengujian dua sesi siapkan dua akun uji berbeda. Lihat [panduan akun](accounts.md).

```bash
java -jar target/dms.jar --spring.profiles.active=local --provision
```

## 3. Pilih satu mode

### Satu JAR (khusus localhost)

```bash
java -jar target/dms.jar --spring.profiles.active=local --server.address=127.0.0.1
```

Buka [DMS](http://127.0.0.1:8080/) dan masuk dengan akun DMS. Vue dan draw.io dilayani dari JAR yang sama. Dari terminal kedua, `curl -i http://127.0.0.1:8080/api/health` seharusnya mengembalikan HTTP 200 dan `{"status":"UP"}`. Endpoint ini hanya menguji respons aplikasi.

### Development dengan Vite

Hentikan JAR terlebih dahulu. Di terminal yang memuat variabel database, jalankan backend.

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local -Dspring-boot.run.arguments=--server.address=127.0.0.1
```

Setelah backend siap, buka terminal kedua di root proyek. Jalankan Vite untuk pembaruan langsung saat mengubah Vue.

```bash
npm --prefix frontend run dev
```

Buka URL lokal yang dicetak Vite, biasanya [localhost:5173](http://localhost:5173/). Vite meneruskan /api, /drawio dan /assets/excalidraw (font) ke backend pada port 8080. Hindari menjalankan build Maven bersamaan dengan Vite karena Maven memasang ulang node_modules.

### Berhenti dan mulai lagi

Tekan Ctrl+C di setiap terminal yang menjalankan layanan. Untuk restart, jalankan ulang mode pilihan. Jika menggunakan terminal baru, ulangi langkah 1. Akun, ruang, halaman, gambar dan preview berada di PostgreSQL pada skema `wiki`. Tidak perlu path gambar atau NAS. Jika migrasi V8 mendeteksi gambar lama yang masih memerlukan file, migrasi berhenti tanpa menghapus data. Setelah sesi berakhir, hapus variabel rahasia dengan `unset DATASOURCE_USERNAME DATASOURCE_PASSWORD`.

## 4. Alur penggunaan

Antarmuka berbahasa Inggris, dengan tema terang atau gelap dari tombol tema.

1. Buat ruang dengan **New space**, lalu **New page**. Pilih induk bila perlu. Halaman baru dan halaman lama berstatus **Private**. URL halaman berbentuk `#/<slug-ruang>/<slug-judul>`; judul kembar dalam satu ruang mendapat akhiran `-2`, `-3`. Mengganti judul mengubah URL, dan URL lama serta `#page-<id>` dialihkan otomatis.
   - Klik **⋯** di samping nama ruang lalu pilih **Rename space**. URL mengikuti nama baru. Tautan lama tetap mengarah ke halaman yang sama selama pembaca memiliki akses.
   - Pilih **Delete space** dan konfirmasi. Ruang kosong langsung dihapus permanen dari database. Jika masih ada halaman, termasuk yang sudah di Trash, ruang beserta isinya masuk ke Trash. Di **Trash**, klik **Restore space** untuk memulihkan struktur halaman beserta status **Public** atau **Private** masing-masing. Halaman yang sebelumnya **Public** langsung bisa diakses kembali oleh pengunjung. Halaman yang sudah masuk Trash sebelum ruang dihapus tetap di Trash dan dapat dipulihkan terpisah. Nama ruang tetap dicadangkan selama berada di Trash.
   - Untuk menghapus ruang secara permanen dari **Trash**, klik ikon tempat sampah di baris ruang, ketik nama ruang persis, lalu klik **Delete forever**. Semua halaman di dalamnya, termasuk yang sudah dihapus terpisah, serta riwayat URL ikut terhapus. Tindakan ini tidak bisa dibatalkan.
2. Pilih **Edit**. Gunakan toolbar untuk format teks, daftar, tabel, gambar dan **Teams link** (tautan HTTPS dengan nama tampilan). Tempel atau seret gambar. Gambar PNG, JPEG dan WebP maksimal 5 MiB per gambar dan 40 juta piksel.
3. Tombol **Publish to public** / **Make private** di atas halaman mengubah visibilitas setelah konfirmasi (di mode edit ikut tersimpan saat **Save**). **Public**: guest tanpa login bisa membaca. **Private**: hanya Admin. **Edit**, **Move** dan **Delete** ada di tombol mengambang kanan bawah. Ketik `/` di editor untuk daftar perintah sisip. Guest hanya melihat pohon halaman dan gambar dari halaman Public.
4. Untuk diagram, pilih **Draw.io**, buat bentuk lalu **Apply**. Klik gambar diagram saat menyunting untuk membuka kembali XML. Perubahan masih berupa draf sampai menekan **Save**. **Save** mengganti isi sebelumnya tanpa riwayat. Jika ada konflik, salin draf sebelum memuat ulang.
   - Untuk sketsa, pilih **Excalidraw**. Alurnya sama: gambar, **Apply**, lalu **Save**. Klik sketsa saat menyunting untuk membukanya kembali. Gambar tidak bisa ditempel, dan satu sketsa maksimal 2 MiB. Tautan pada elemen tersimpan di sketsa tetapi tidak aktif di pratinjau. Huruf Mandarin memakai font sistem karena fontnya (13 MB) tidak dibundel.
5. Cinematic Flow: **Tools → Cinematic Flow** untuk membuat, mengedit, memutar dan menyisipkan graph. Arahkan kursor ke node lalu seret titik biru ke node lain untuk membuat koneksi. Satu graph bisa dipakai banyak halaman. Guest bisa memutar graph selama ada halaman Public aktif yang memakainya, dan menyimpan graph publik meminta konfirmasi. **Import draw.io** mengonversi file `.drawio` atau `.xml` (maks 5 MiB, 20 MiB setelah dekompresi) menjadi graph baru. **Convert to Cinematic Flow** pada halaman mengonversi diagram yang ada. Diagram asli tetap ada setelah **Insert graph**.
6. **Delete** memindahkan halaman ke Trash. Pindahkan atau hapus anak aktif terlebih dahulu. **Restore** untuk satu halaman mengembalikannya sebagai **Private**, ke akar ruang bila induknya sudah dihapus. Hapus permanen meminta judul halaman dan tidak bisa dibatalkan.
7. Gambar disimpan di PostgreSQL (`BYTEA`, skema `wiki`). Database menghapus gambar saat referensi terakhir dari halaman aktif maupun Trash hilang. Tidak ada direktori gambar atau NAS. Dokumen di Teams tetap di Microsoft 365.

### Impor Excel

Saat mengedit, buka **Excel**, pilih file `.xlsx` hingga 5 MiB, pilih worksheet, lalu tekan **Insert table** dan **Save**. Batas 10.000 sel mencakup seluruh area gabungan. Impor mempertahankan nilai, sel gabungan horizontal dan vertikal, warna latar solid, serta warna teks sel. Warna dari aturan bersyarat dan format lain seperti border tidak ikut diimpor. File Excel asli tidak disimpan. Ekspor hanya menyertakan nilai.

### Warna sel

Dalam mode edit, pilih satu atau beberapa sel. Klik kanan di dalam pilihan lalu pilih **Cell colors**, atau gunakan tombol yang sama di toolbar. Hanya sel yang dipilih yang berubah. Pilih **Background** dan **Text** secara terpisah. **Mixed** berarti warna sel bervariasi dan akan dipertahankan jika tidak diubah. **Reset** menghapus warna khusus. Tekan **Apply** dan simpan halaman. Sel gabungan selalu diwarnai secara utuh.

### Filter dan urutan tabel

Saat mengedit, klik sel dan buka **Table settings** di toolbar. **Header row** menjadikan baris pertama sebagai judul kolom. **Header column** menandai kolom pertama sebagai judul baris. Aktifkan **Sticky header** agar judul tetap terlihat saat menggulir tabel, dan **Enable filter and sort** untuk mengaktifkan kontrol pembaca. Tekan **Apply**, lalu **Save**. Pengaturan ini berlaku per tabel.

Di halaman baca, gunakan **Search table** untuk mencari di semua kolom atau klik panah di judul kolom untuk mengurutkan dan memilih nilai. **Select all** berlaku pada nilai yang cocok dengan pencarian di menu. Tekan **Apply** untuk menerapkan pilihan. Filter dari beberapa kolom berlaku bersamaan. **Clear filter** membersihkan satu kolom, sedangkan **Reset** mengembalikan tampilan awal.

Nilai sel gabungan berlaku untuk semua baris dan kolom yang dicakupnya. Baris yang terhubung oleh sel gabungan tetap satu kelompok dan diurutkan menurut baris pertama yang terlihat dalam kelompok itu. Gunakan **Flat view** untuk mengulang nilai sel gabungan dan mengurutkan setiap baris sendiri. Tanggal seperti `03/04/2026` dibaca sebagai 3 April 2026. Pencarian dan pengurutan bersifat lokal. Memuat ulang halaman menghapus pilihan pembaca. Ekspor Excel tetap mengikuti tabel asli.

## 5. Build dan verifikasi

Untuk membangun ulang, gunakan JDK 25, Maven, Node dan npm. Build pertama membutuhkan akses ke Maven Central, npm dan rilis draw.io atau cache yang sesuai. [Catatan draw.io](drawio.md) menjelaskan paket lokal dan batas distribusi.

```bash
mvn -B clean verify
npm --prefix frontend run lint
npm --prefix frontend run typecheck
npm --prefix frontend run test:unit -- --run
```

Untuk uji browser dengan JAR aktif di 127.0.0.1:8080, jalankan dari root di terminal terpisah. Kedua akun harus sudah dibuat. Chromium headless tersedia di cache HDD host ini. Jika belum tersedia di lingkungan lain, jalankan `npx playwright install chromium --only-shell` dari frontend setelah menentukan lokasi cache.

```bash
export PLAYWRIGHT_BROWSERS_PATH=/mnt/data/ai/video-tools/cache/chromium
read -rp 'Nama akun DMS pertama: ' DMS_TEST_USER
read -rsp 'Kata sandi pertama: ' DMS_TEST_PASSWORD
echo
read -rp 'Nama akun DMS kedua: ' DMS_SECOND_USER
read -rsp 'Kata sandi kedua: ' DMS_SECOND_PASSWORD
echo
export DMS_TEST_USER DMS_TEST_PASSWORD DMS_SECOND_USER DMS_SECOND_PASSWORD
npm --prefix frontend run test:e2e
unset DMS_TEST_USER DMS_TEST_PASSWORD DMS_SECOND_USER DMS_SECOND_PASSWORD
```

Skenario browser membuat data uji di wiki. Lihat [daftar pemeriksaan](acceptance.md) untuk hasil yang diharapkan dan pengujian ulang setelah restart.

Saat mengedit halaman, pilih **Cinematic Flow** di toolbar atau menu slash. Pilih graph tersimpan, **New graph**, **Import draw.io**, atau diagram draw.io yang sudah ada di halaman. **Save graph** menyimpan graph secara terpisah. Tekan **Save** halaman untuk menyimpan blok baru. Untuk mengubah graph lama, pilih **Edit graph** di blok tersebut. Perubahan yang disimpan berlaku di semua halaman yang menampilkan graph itu, meskipun draf halaman dibatalkan.

- Gunakan **Ctrl/Cmd + klik** untuk menambah atau melepas node dari seleksi. Tahan **Shift** dan seret dari area kosong untuk memilih semua node yang bersentuhan dengan kotak seleksi. Seret salah satu node terpilih untuk menggeser semuanya. **Delete** menghapus seluruh seleksi. **Undo** membatalkan satu tindakan sekaligus.
- Gunakan **Copy** dan **Paste** atau **Ctrl/Cmd + C** dan **Ctrl/Cmd + V** untuk menyalin node beserta koneksi antar-node terpilih. Hasil tempel langsung terpilih dan bisa digeser. Salinan tersedia selama editor graph tersebut terbuka.
- Pilih node dan seret kotak di sisi untuk mengubah lebar atau tinggi. Seret kotak sudut untuk mengubah keduanya. Titik bulat tetap digunakan untuk koneksi. Ukuran minimum mengikuti kebutuhan teks.
- Klik dua kali node, garis koneksi atau label koneksi untuk mengubah **Label** dan **Sublabel**. Tekan **Apply** untuk memperbarui draf, lalu **Save graph** untuk menyimpan. **Cancel** membatalkan perubahan teks. Label node wajib diisi, sedangkan sublabel opsional.
- Klik **Properties** untuk menutup atau membuka panel. Klik garis koneksi lalu seret kotak biru di salah satu ujungnya ke port lain. Lepaskan di area kosong untuk membatalkan. Pilih node atau garis dan tekan **Delete** untuk menghapusnya. **Undo** membatalkan perubahan terakhir sebelum disimpan.
- Klik kanan node **Conditional** atau gunakan **Properties → Condition**. Nilai **True** memilih cabang **Success**, **False** memilih **Failure**, dan **Use preview path** mengikuti pilihan pemutar. Atur **Branch** pada masing-masing koneksi keluar. Koneksi lama yang memakai nilai bawaan pada node Conditional mengikuti **Auto**. Label seperti `(y)`, `Yes`, `True` atau `(n)`, `No`, `False` menentukan jalur terlebih dahulu. Tanpa label yang dikenali, port kanan berarti True dan port bawah berarti False. Pilih **Always** untuk mengirim pada kedua nilai. Konversi ulang XML jika hasil impor sebelumnya kehilangan label atau salah menempatkan port.
- Klik node di editor atau halaman baca untuk mengirim packet satu langkah melalui koneksi keluar yang sesuai. **Play** menjalankan alur lengkap dari awal setelah **Reset**.

Aset Cinematic Flow dibundel dalam JAR. Setelah login, pilih **Tools → Cinematic Flow → New graph**. Uji tanpa koneksi keluar melalui `npm --prefix frontend run test:e2e -- graph-offline.spec.ts` saat JAR lokal aktif.

## Database Exporter

Lihat [pengaturan koneksi PostgreSQL, kunci server, dan akses KLA](exporter.md).

## Infrastructure Card

Di mode **Edit**, pilih **Infrastructure card** atau ketik `/infra`. Pilih ikon **Server**, **Database**, atau **Messaging** untuk seluruh blok. Tambahkan server, lalu buka **Credentials** untuk menetapkan akun ke satu atau beberapa server. Pilih **Share username** dan **Share password** secara terpisah. Akun yang membagikan kedua nilai ke beberapa server tampil sekali di atas. Akun lainnya tampil di bagian **Credentials** tiap server. **DNS** bisa disalin dan **Notes** tampil di atas **Credentials**. Sakelar **Show Copy SSH** berlaku untuk semua akun di blok tersebut, termasuk akun bersama. Tombol salin SSH tersedia untuk admin pada port 22. Atur status tiap server di modal. Status awal **Passive**. Saat **Active**, bagian bawah kartu berwarna hijau. Klik **Insert** atau **Apply**, lalu **Save** halaman.

Judul, label akun, detail server dan catatan mengikuti visibilitas halaman. Masukkan rahasia hanya di kolom username dan password. API pembaca publik dan KLA menghilangkan kedua nilai tersebut. Admin bisa menyalinnya tanpa membuka teks. Nilai yang ditampilkan disamarkan lagi setelah 15 detik.

Kredensial kartu dienkripsi dengan AES-256-GCM di dokumen halaman. Tetapkan `DMS_INFRA_KEY` berupa 32 byte acak dalam Base64, atau gunakan konfigurasi `DMS_EXPORT_KEY` yang sudah tersedia sebagai cadangan. Pastikan kunci efektif sama di seluruh instance dan simpan cadangannya dengan aman. Penggantian kunci tanpa enkripsi ulang membuat halaman berisi kredensial lama tidak dapat dibuka admin. Gunakan HTTPS untuk akses jaringan.
