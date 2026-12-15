# DMS lokal

Container yang dipilih adalah postgres-stagging-db (PostgreSQL 19.0), host 100.122.215.73 port 5433, database wiki-dms, skema public. Database dibuat kosong. Gunakan akun database yang diizinkan membuat tabel di database tersebut. Jangan simpan kredensial di repo atau argumen perintah.

Di terminal Bash lokal, isi variabel untuk sesi ini saja.

```bash
export DMS_DB_HOST=100.122.215.73
export DMS_IMAGE_DIR=/mnt/data/ai/dms-data/images
read -rp 'Pengguna PostgreSQL: ' DMS_DB_USER
read -rsp 'Kata sandi PostgreSQL: ' DMS_DB_PASSWORD
echo
export DMS_DB_USER DMS_DB_PASSWORD
```

Hanya pemilik lingkungan yang menjalankan migrasi dan aplikasi. Perintah pertama menerapkan migrasi yang tersedia dan memastikan eksekusi kedua tidak mengulangnya. Flyway juga berjalan saat aplikasi dimulai. Jangan jalankan pada database lain.

```bash
mvn -Dtest=MigrationProbe test
mvn -B clean verify
java -jar target/dms.jar --spring.profiles.active=local
```

Hentikan dengan Ctrl+C. Setelah selesai gunakan `unset DMS_DB_USER DMS_DB_PASSWORD`. Verifikasi offline konfigurasi dijalankan melalui MigrationTest. Hasilnya tidak membuktikan dukungan PostgreSQL 19 sampai MigrationProbe lulus.

## Pengujian frontend

Setelah build Maven, jalankan dari root.

```bash
npm --prefix frontend run lint
npm --prefix frontend run typecheck
npm --prefix frontend run test:unit -- --run
```

Untuk uji browser, siapkan [akun uji](accounts.md) dan jalankan JAR pada port 8080. Di terminal kedua, pasang Chromium Playwright jika belum tersedia dan masukkan data sintetis lewat prompt. Playwright tidak memulai server.

```bash
cd frontend
npx playwright install chromium
read -rp 'Nama akun uji: ' DMS_TEST_USER
read -rsp 'Kata sandi uji: ' DMS_TEST_PASSWORD
echo
export DMS_TEST_USER DMS_TEST_PASSWORD
npm run test:e2e
unset DMS_TEST_USER DMS_TEST_PASSWORD
```
