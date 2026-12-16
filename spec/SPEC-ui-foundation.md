# DMS V2 — Delta `ui-foundation`

Status disetujui untuk implementasi lokal · [Peta, perintah dan batasan V2](capability-map.md#dms-v2--peta-perubahan) · [Platform V1](SPEC-platform.md)

## Tujuan dan kondisi saat ini

Pengguna mendapat UI berbahasa Inggris yang konsisten dalam tema terang dan gelap. V1 memakai bahasa Indonesia, mengatur draw.io ke `lang=id`, dan masih memakai dialog browser untuk tautan, penghapusan dan navigasi.

## Perubahan

- Gunakan bahasa Inggris pada navigasi, login, editor, Trash, formulir, validasi, status, pesan kesalahan, tooltip, label aksesibilitas dan pesan untuk guest. Atur bahasa dokumen serta editor draw.io lokal ke Inggris. Pertahankan judul, isi, label diagram dan nama ruang buatan pengguna.
- Sediakan modal konfirmasi, input, pemberitahuan dan perubahan belum tersimpan, serta toast untuk hasil tindakan yang tidak memerlukan keputusan. Komponen bersama berada di `frontend/src/shared/` dan memakai tema dari `frontend/src/modules/platform/`.
- Ganti pemanggilan `window.alert`, `window.prompt` dan `window.confirm` di UI DMS. Tampilkan validasi dekat input. Modal menyimpan fokus di dalamnya, memiliki judul yang dapat dibaca teknologi bantu, dan mengembalikan fokus ke pemicu saat ditutup jika masih tersedia.
- Gunakan **Light** dan **Dark** dengan aksen biru pastel, preferensi per browser dan indikator fokus yang terlihat. Bagikan tema aktif ke toolbar, modal dan canvas graph tanpa mengubah dokumen tersimpan.

## Kriteria penerimaan

1. Uji sebagai guest dan pengguna yang masuk. Ganti tema, muat ulang, lalu buka halaman, editor dan dialog. UI tetap terbaca dalam bahasa Inggris dan konten asli tidak berubah.
2. Buka dialog tautan lewat keyboard. Input invalid menampilkan pesan Inggris dan mempertahankan input. **Cancel** atau Escape membatalkan tanpa mengubah seleksi atau isi. Konfirmasi hanya menjalankan tindakan sekali.
3. Navigasi internal, tombol kembali dan keluar akun saat ada draf menawarkan **Stay** atau **Discard changes**. Membatalkan mempertahankan URL, draf dan sesi. Penutupan tab atau reload tetap boleh memakai peringatan bawaan browser melalui `beforeunload`.
4. **Move to Trash** meminta konfirmasi. **Delete permanently** tetap mewajibkan judul persis. Toast sukses hanya muncul sesudah operasi berhasil. Uji dengan keyboard di kedua tema.

## Batasan

Jangan menerjemahkan data pengguna, memasukkan pesan mentah database ke UI, atau menghapus perlindungan perubahan belum tersimpan. Dialog yang dikendalikan browser atau sistem operasi berada di luar UI DMS.
