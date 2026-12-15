# DMS V1 — wiki

Draf untuk ditinjau. Mengikuti [spesifikasi umum](../SPEC.md) dan [peta dependensi](capability-map.md).

## Tujuan

Mengelola halaman dalam pohon ruang kerja dan memulihkan halaman yang dihapus.

## Kontrak dan perilaku

Semua pengguna yang masuk dapat membuat, membaca, mengedit, memindahkan dan menghapus halaman. Gunakan ID stabil, ruang kerja dan induk opsional. Validasi induk satu ruang dan cegah siklus.

**Simpan** mengganti judul, JSON Tiptap, referensi aset, penulis terakhir dan waktu simpan dalam satu transaksi PostgreSQL. Simpan satu isi per halaman tanpa riwayat edit. Usulan deteksi konflik memakai waktu perubahan terakhir yang diperiksa secara atomik saat menulis.

**Hapus** memindahkan halaman dari pohon aktif ke **Tempat Sampah** tanpa menyalin isi. **Pulihkan** mengaktifkan kembali halaman yang sama beserta isi terakhir dan referensi asetnya.

## Pengujian dan kriteria penerimaan

1. Buat halaman induk dan anak. Muat ulang dan periksa hierarki serta judul.
2. Setelah beberapa penyimpanan hanya ada satu isi halaman di aplikasi dan database. Jika transaksi gagal, isi terakhir yang berhasil disimpan tetap utuh.
3. Uji usulan konflik dengan dua sesi. Tolak penyimpanan dari editor yang belum memuat perubahan terbaru atau yang halamannya sudah dihapus.
4. Pindahkan halaman anak ke induk lain dan periksa breadcrumb. Tolak pemindahan yang membentuk siklus.
5. Simpan isi A lalu B, hapus halaman dan pulihkan. ID tetap sama dan hanya isi B tersedia.

## Batasan

Jangan menyimpan perubahan dari pengetikan. Tempat sampah hanya untuk halaman terhapus. Semua pengguna yang masuk boleh membuat ruang. Tolak penghapusan induk yang punya anak aktif. Pulihkan ke akar jika induk sudah dihapus. Semua pengguna yang masuk boleh menghapus permanen dari Tempat Sampah setelah mengetik judul tepat. Ikuti aturan aset pada modul storage.

## Struktur, gaya dan perintah target

Lokasi usulan `src/main/java/<paket-dasar>/wiki/`, `frontend/src/modules/wiki/`. Ikuti [gaya kode](../SPEC.md#gaya-kode), [strategi uji](../SPEC.md#strategi-pengujian-dan-syarat-penerimaan) dan batasan umum. Jalankan setelah prasyarat di spesifikasi utama terpenuhi.

- `mvn test`
- `npm --prefix frontend run test:unit -- --run`
- `npm --prefix frontend run test:e2e`
