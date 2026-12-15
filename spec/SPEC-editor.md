# DMS V1 — editor

Draf untuk ditinjau. Mengikuti [spesifikasi umum](../SPEC.md) dan [peta dependensi](capability-map.md).

## Tujuan

Menulis dokumen WYSIWYG dengan Tiptap Vue dan menyimpan seluruh blok lewat tombol Simpan.

## Kontrak dan perilaku

Usulan blok awal meliputi paragraf, judul H1–H6, tebal, miring, garis bawah, coret, warna dan sorotan, daftar, checklist, tabel, kode dengan penyorotan sintaks, kutipan, kotak informasi, pemisah, tautan dan gambar. Sediakan toolbar seleksi, perintah garis miring dan mekanisme registrasi blok dengan skema JSON, tampilan baca serta aksi edit. Gunakan ID gambar dari storage. Validasi dokumen di server sebelum simpan.

## Pengujian dan kriteria penerimaan

1. Format, urutan blok dan gambar bertahan setelah Simpan dan muat ulang.
2. Mengetik atau membuka dialog tidak mengubah isi tersimpan. Peringatkan sebelum meninggalkan perubahan lokal.
3. Cegah klik ganda selama permintaan berjalan. Saat terjadi konflik atau gagal simpan, draf tetap terlihat dan status belum tersimpan.
4. Setelah Simpan berhasil, buka ulang halaman dan periksa isi terbaru. Tidak ada menu riwayat edit atau pemulihan isi sebelumnya.

## Batasan

Jangan menjalankan HTML mentah dari clipboard. Jangan membuang blok tak dikenal saat memuat atau menyimpan. Tolak penyimpanan yang berisiko menghilangkan data.

## Struktur, gaya dan perintah target

Lokasi usulan `src/main/java/<paket-dasar>/editor/`, `frontend/src/modules/editor/`. Ikuti [gaya kode](../SPEC.md#gaya-kode), [strategi uji](../SPEC.md#strategi-pengujian-dan-syarat-penerimaan) dan batasan umum. Jalankan setelah prasyarat di spesifikasi utama terpenuhi.

- `mvn test`
- `npm --prefix frontend run test:unit -- --run`
- `npm --prefix frontend run test:e2e`
