# DMS V2 — Delta `cinematic-flow`

Status disetujui untuk implementasi lokal · [Peta, perintah dan batasan V2](capability-map.md#dms-v2--peta-perubahan) · [Editor V1](SPEC-editor.md) · [Akses guest](SPEC-guest-access.md)

## Tujuan dan kondisi saat ini

V1 hanya mengelola diagram draw.io di dalam halaman. Pengguna yang masuk dapat membuat graph animasi di **Tools → Cinematic Flow**, menyimpannya terpisah dan memakai graph yang sama di beberapa halaman. Pemilik [Cinematic Flow](https://github.com/widiar/cinematic-flow) telah mengizinkan modifikasi dan penyertaan library miliknya dalam DMS.

## Editor dan pemutaran

- Sediakan daftar graph tersimpan, **New graph** dan **Edit**. Buka editor layar penuh dengan palet komponen di kiri, canvas di tengah dan panel properti di kanan. Gunakan komponen Vue native yang membungkus library Canvas lokal. Catat revisi sumber dan perubahan lokal untuk build yang dapat diulang.
- Dukung penambahan, pemindahan, pengubahan dan penghapusan node, koneksi dan grup. Sediakan process, conditional, input, output, database dan thread. Pengguna dapat mengubah label, posisi dan warna, menghubungkan node, serta memakai Undo, Redo, pan, zoom dan Fit to screen.
- Pengguna dapat menentukan urutan aliran, warna, delay dan percabangan seperti success atau failure. **Play**, **Pause** dan **Reset** bekerja di editor serta tampilan baca. Reset mengembalikan simulasi ke awal tanpa mengubah struktur. Pilihan cabang dan urutan harus dapat dipratinjau sebelum menyimpan.
- Tema canvas mengikuti **Light** atau **Dark** DMS secara langsung. Pertahankan warna yang ditentukan pengguna dan keterbacaan label, koneksi, seleksi dan kontrol pada kedua tema. Lepaskan animasi, listener dan timer saat tampilan ditutup. Beberapa graph dalam satu halaman memiliki kontrol terpisah.

## Penyimpanan dan penggunaan ulang

- Simpan ID stabil, nama, penulis perubahan, waktu perubahan dan definisi graph JSONB dalam skema `wiki`. Simpan node, posisi, ukuran, label, port, koneksi, grup serta seluruh pengaturan animasi. Lengkapi hasil `exportJSON()` dan `loadJSON()` dengan pengaturan DMS yang diperlukan. Posisi partikel sesaat dan tema pengguna tidak menjadi bagian definisi graph.
- **Save graph** menyimpan graph secara mandiri dengan pemeriksaan konflik. **Insert graph** memilih graph tersimpan dan memasukkan referensi ID ke draf Tiptap. Hanya **Save** halaman yang membuat atau menghapus relasi halaman dengan graph. Membatalkan draf halaman tidak membatalkan penyimpanan graph yang sudah dikonfirmasi.
- Saat membuka kembali halaman, setiap blok memuat definisi terbaru dari ID yang sama. Melepas blok atau menghapus permanen satu halaman tidak menghapus graph dari daftar tool. Graph tanpa referensi publik tetap tersedia bagi anggota.
- Guest boleh memutar graph ketika sedikitnya satu halaman Public aktif merujuknya. Selama graph dipakai publik, **Save graph** harus meminta konfirmasi lewat modal yang menjelaskan bahwa perubahan juga terlihat oleh guest. Pembatalan mempertahankan draf. Periksa ulang status publik saat menyimpan agar publikasi bersamaan dari sesi lain tidak melewati peringatan.
- Validasi di server meliputi format data, ID unik, titik ujung koneksi, anggota grup, nilai posisi yang valid serta aturan animasi. Kondisi cabang berupa data terstruktur. Jangan menerima skrip atau callback pengguna. Tolak referensi ke graph yang tidak ada tanpa mengubah halaman tersimpan.

## Kriteria penerimaan

1. Buat graph dengan grup, keputusan dua cabang, warna dan delay berbeda. Simpan, tutup dan buka lagi tanpa akses internet. Struktur, posisi, label, urutan, waktu dan hasil pemutaran sesuai draf yang disimpan.
2. Sisipkan graph yang sama pada halaman Private dan Public. Batalkan peringatan saat mengedit graph, lalu verifikasi kedua halaman masih menampilkan data lama. Konfirmasikan penyimpanan dan buka ulang kedua halaman. Keduanya memuat perubahan tanpa menyimpan ulang halaman.
3. Buka editor ketika graph hanya dipakai secara privat. Dari sesi lain publikasikan halaman yang merujuknya. Penyimpanan berikutnya tetap meminta konfirmasi. Bila isi graph sudah diubah sesi lain, tolak penimpaan dan pertahankan draf.
4. Uji pencabutan akses guest sesuai kontrak akses. Guest dapat memainkan, menjeda dan mengulang graph publik tanpa mengubah definisi atau melihat halaman lain yang memakainya.
5. Muat dua graph, ganti tema saat animasi berjalan, lalu pindah halaman dan buka lagi. Kontrol tidak saling memengaruhi, tidak ada animasi ganda, dan perubahan tema tidak menandai draf sebagai berubah.

## Batasan

Gunakan `frontend/src/modules/cinematic-flow/` dan paket fitur Java di `src/main/java/local/dms/`. Pertahankan satu JAR tanpa iframe untuk Cinematic Flow. Jangan mengubah repo sumber di luar DMS. Simulasi hanya berjalan lokal. Beberapa skenario bernama, riwayat versi dan sinkronisasi real-time berada di luar delta ini.
