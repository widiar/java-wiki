# DMS V2 — Delta `schema-alignment`

Status disetujui untuk implementasi lokal · [Peta, perintah dan batasan V2](capability-map.md#dms-v2--peta-perubahan) · [Acuan V1](../SPEC.md#arsitektur-dan-teknologi)

## Tujuan dan kondisi saat ini

Pastikan instalasi baru, upgrade dan pengujian memakai skema PostgreSQL `wiki` secara konsisten. SQL V1–V7 dan Flyway lokal sudah menunjuk ke `wiki`. Sebagian tes masih membaca berkas properties lama, sementara aplikasi sudah memakai YAML. Probe dan panduan lokal juga masih menyebut `public`.

## Perubahan

- Konfigurasi datasource, Flyway, SQL aplikasi, riwayat migrasi, probe serta panduan lokal harus menunjuk pada database `wiki-dms` dan skema `wiki`. Nama skema tidak berubah saat visibilitas konten menjadi **Public**.
- Tes membaca konfigurasi efektif yang digunakan aplikasi. Probe memverifikasi target sebelum menulis, mengambil parameter koneksi dari lingkungan uji dan tetap dijalankan secara eksplisit.
- Tambahkan perubahan struktur V2 melalui migrasi baru di `src/main/resources/db/migration/`. Pertahankan berkas V1–V7 yang ada di baseline ini.

## Kriteria penerimaan

1. `MigrationTest` mengenali konfigurasi YAML dan gagal jika Flyway beralih ke skema lain atau mengizinkan clean.
2. Pada database uji kosong maupun database dengan V1–V7 yang cocok, migrasi menghasilkan tabel dan riwayat Flyway di `wiki`. Eksekusi kedua menerapkan nol migrasi. Tidak ada objek DMS yang dibuat di skema lain.
3. Pembuatan akun, ruang, halaman, gambar dan graph mengakses skema yang sama. Contoh konfigurasi di [panduan lokal](../docs/local.md) sesuai dengan aplikasi.

## Batasan

Jangan mengalihkan koneksi ke `public`, menjalankan clean atau repair otomatis, memindahkan tabel lama, atau menimpa data untuk menyelesaikan perbedaan checksum. Bila riwayat aktual tidak cocok, laporkan perbedaan dan minta keputusan pemilik database.
