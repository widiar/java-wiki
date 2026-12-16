# Menjalankan DMS di host development

Jalankan perintah dari root proyek di Bash. JAR hasil build tersedia di `target/dms.jar`. Pemilik host menjalankan migrasi, membuat akun uji dan menyalakan aplikasi. Tidak ada akun bawaan.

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

Buat akun DMS lewat prompt terminal. Jalankan perintah ini sekali per akun baru. Untuk pengujian dua sesi siapkan dua akun uji berbeda. Lihat [panduan akun](accounts.md).

```bash
java -jar target/dms.jar --spring.profiles.active=local --provision
```

## 3. Pilih satu mode

### Satu JAR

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

Buka URL lokal yang dicetak Vite, biasanya [localhost:5173](http://localhost:5173/). Vite meneruskan /api dan /drawio ke backend pada port 8080. Hindari menjalankan build Maven bersamaan dengan Vite karena Maven memasang ulang node_modules.

### Berhenti dan mulai lagi

Tekan Ctrl+C di setiap terminal yang menjalankan layanan. Untuk restart, jalankan ulang mode pilihan. Jika menggunakan terminal baru, ulangi langkah 1. Akun, ruang, halaman, gambar dan preview berada di PostgreSQL pada skema `wiki`. Tidak perlu path gambar atau NAS. Jika migrasi V8 mendeteksi gambar lama yang masih memerlukan file, migrasi berhenti tanpa menghapus data. Setelah sesi berakhir, hapus variabel rahasia dengan `unset DATASOURCE_USERNAME DATASOURCE_PASSWORD`.

## 4. Alur penggunaan

Antarmuka berbahasa Inggris, dengan tema terang atau gelap dari tombol tema.

1. Buat ruang dengan **New space**, lalu **New page**. Pilih induk bila perlu. Halaman baru dan halaman lama berstatus **Private**. URL halaman berbentuk `#/<slug-ruang>/<slug-judul>`; judul kembar dalam satu ruang mendapat akhiran `-2`, `-3`. Mengganti judul mengubah URL, dan URL lama serta `#page-<id>` dialihkan otomatis.
2. Pilih **Edit**. Gunakan toolbar untuk format teks, daftar, tabel, gambar dan **Teams link** (tautan HTTPS dengan nama tampilan). Tempel atau seret gambar. Gambar PNG, JPEG dan WebP maksimal 5 MiB per gambar dan 40 juta piksel.
3. Tombol **Publish to public** / **Make private** di atas halaman mengubah visibilitas setelah konfirmasi (di mode edit ikut tersimpan saat **Save**). **Public**: guest tanpa login bisa membaca. **Private**: hanya anggota yang masuk. **Edit**, **Move** dan **Delete** ada di tombol mengambang kanan bawah. Ketik `/` di editor untuk daftar perintah sisip. Guest hanya melihat pohon halaman dan gambar dari halaman Public.
4. Untuk diagram, pilih **Draw.io**, buat bentuk lalu **Apply**. Klik gambar diagram saat menyunting untuk membuka kembali XML. Perubahan masih berupa draf sampai menekan **Save**. **Save** mengganti isi sebelumnya tanpa riwayat. Jika ada konflik, salin draf sebelum memuat ulang.
5. Cinematic Flow: **Tools → Cinematic Flow** untuk membuat, mengedit, memutar dan menyisipkan graph. Arahkan kursor ke node lalu seret titik biru ke node lain untuk membuat koneksi. Satu graph bisa dipakai banyak halaman. Guest bisa memutar graph selama ada halaman Public aktif yang memakainya, dan menyimpan graph publik meminta konfirmasi. **Import draw.io** mengonversi file `.drawio` atau `.xml` (maks 5 MiB, 20 MiB setelah dekompresi) menjadi graph baru. **Convert to Cinematic Flow** pada halaman mengonversi diagram yang ada. Diagram asli tetap dipertahankan sampai hasil konversi diterima lewat **Insert graph**.
6. **Delete** memindahkan halaman ke Trash. Pindahkan atau hapus anak aktif terlebih dahulu. **Restore** selalu mengembalikan halaman sebagai **Private**, ke akar ruang bila induknya sudah dihapus. Hapus permanen meminta judul halaman dan tidak bisa dibatalkan.
7. Gambar disimpan di PostgreSQL (`BYTEA`, skema `wiki`). Database menghapus gambar saat referensi terakhir dari halaman aktif maupun Trash hilang. Tidak ada direktori gambar atau NAS. Dokumen di Teams tetap di Microsoft 365.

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

Aset Cinematic Flow dibundel dalam JAR. Setelah login, pilih **Tools → Cinematic Flow → New graph**. Uji tanpa koneksi keluar melalui `npm --prefix frontend run test:e2e -- graph-offline.spec.ts` saat JAR lokal aktif.
