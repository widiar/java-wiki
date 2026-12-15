# DMS V1 — storage

Draf untuk ditinjau. Mengikuti [spesifikasi umum](../SPEC.md) dan [peta dependensi](capability-map.md).

## Tujuan

Menyimpan gambar dari clipboard dan drag-and-drop di PVC NAS 10 GB.

## Kontrak dan perilaku

Terima gambar terautentikasi, validasi isi, ukuran dan format di server, lalu kembalikan ID stabil. Nama asli tidak menjadi path penyimpanan. Layani pembacaan berdasarkan ID dan sesi. Dokumen menyimpan ID, tanpa path NAS. Terima hanya PNG, JPEG dan WebP hingga 5 MiB (5.242.880 byte) per gambar. Perlakukan gambar sebagai objek yang tidak ditimpa.

## Pengujian dan kriteria penerimaan

1. Tempel screenshot dan jatuhkan gambar lalu buka ulang halaman setelah restart. Gambar tetap sama.
2. Tolak file palsu dan dokumen biasa. Kegagalan tulis atau PVC penuh menghasilkan pesan tanpa referensi gambar rusak.
3. Uji setiap format yang diizinkan tepat pada batas 5 MiB (5.242.880 byte) dan satu byte di atas batas. Tolak ukuran berlebih dan format lain.
4. Gambar tetap tersedia setelah halaman dipulihkan dari tempat sampah atau jika halaman lain masih merujuk gambar yang sama.

## Batasan

Jangan menyimpan biner dokumen Teams. Jangan menghapus gambar yang masih dirujuk oleh halaman aktif atau halaman di tempat sampah. Sebelum Simpan, gambar hanya ada dalam draf browser. Setelah Simpan berhasil atau hapus permanen, hapus file yang dilepas hanya jika tak ada lagi referensi. Catat kegagalan NAS untuk dicoba ulang.

## Struktur, gaya dan perintah target

Lokasi usulan `src/main/java/<paket-dasar>/storage/`, `frontend/src/modules/storage/`. Ikuti [gaya kode](../SPEC.md#gaya-kode), [strategi uji](../SPEC.md#strategi-pengujian-dan-syarat-penerimaan) dan batasan umum. Jalankan setelah prasyarat di spesifikasi utama terpenuhi.

- `mvn test`
- `npm --prefix frontend run test:unit -- --run`
- `npm --prefix frontend run test:e2e`
