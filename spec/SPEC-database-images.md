# DMS V2 — Delta `database-images`

Status disetujui untuk implementasi lokal · [Peta, perintah dan batasan V2](capability-map.md#dms-v2--peta-perubahan) · [Storage V1](SPEC-storage.md) · [Diagram V1](SPEC-diagram.md)

## Tujuan dan kondisi saat ini

V1 mencatat metadata dan referensi PostgreSQL, menyimpan file di disk dan menjadwalkan percobaan ulang penghapusan file. V2 menyimpan gambar beserta pratinjau PNG draw.io di PostgreSQL. Pemilik lingkungan mengonfirmasi tidak ada file lama yang perlu dimigrasikan.

## Perubahan

- Pertahankan UUID, tipe media dan waktu pembuatan pada `wiki.dms_image`. Tambahkan isi biner `data BYTEA` serta `size_bytes` yang sesuai dengan panjang biner. Dokumen Tiptap tetap memakai UUID. XML draw.io tetap berada di blok diagram.
- Paste, drop, pemilihan file dan ekspor PNG hanya membuat draf browser. **Save** mengirim gambar baru yang masih dipakai. Simpan biner, isi halaman, visibilitas dan hubungan `wiki.dms_page_image` dalam satu transaksi. Konflik atau kegagalan membatalkan seluruh perubahan dan mempertahankan draf lokal.
- Saat **Save** atau hapus permanen, lepaskan referensi yang hilang. Hapus biner hanya setelah referensi terakhir dari seluruh halaman aktif dan Trash hilang. Periksa keadaan akhir transaksi, termasuk bila referensi yang sama dipasang kembali.
- Pertahankan kontrak baca `GET /api/images/{id}` dengan tipe media asli dan [izin baca aset](SPEC-guest-access.md). Daftar halaman dan dokumen JSON tidak membawa biner.
- Setelah beralih, modul `storage` tidak memerlukan mount, izin tulis disk gambar, `DMS_IMAGES_PATH` atau worker penghapusan file. Selaraskan trigger lama, konfigurasi, tes dan panduan lokal dengan penyimpanan baru.

## Kriteria penerimaan

1. Pada database tanpa gambar lama, simpan dan buka kembali PNG, JPEG, WebP serta preview diagram setelah restart tanpa NAS. Byte yang dibaca sama dengan yang disimpan. Batas per gambar tetap 5 MiB atau 5.242.880 byte. Tolak satu byte di atas batas dan tipe palsu di server.
2. Membatalkan draf, melepas gambar sebelum simpan, gagal menyimpan atau kalah konflik tidak meninggalkan biner baru. Isi dan gambar versi terakhir yang berhasil disimpan tetap bisa dibuka.
3. Dua halaman merujuk gambar yang sama. Pindahkan satu ke Trash dan lepaskan gambar dari halaman lain. Gambar tetap dapat dipulihkan. Setelah referensi terakhir hilang, biner juga hilang. Uji penggantian preview dan perubahan referensi bersamaan.
4. Bila ditemukan metadata atau referensi lama yang membutuhkan file, hentikan peralihan dengan laporan yang jelas. Jangan membuat biner kosong atau membuang referensi.

## Batasan

Tidak ada impor massal, penghapusan file NAS, atau penyimpanan Base64 di JSON dokumen. Data URL sementara dari ekspor draw.io boleh diproses di browser. Tautan Teams tetap dikelola Microsoft 365.
