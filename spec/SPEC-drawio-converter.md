# DMS V2 — Delta `drawio-converter`

Status disetujui untuk implementasi lokal · [Peta, perintah dan batasan V2](capability-map.md#dms-v2--peta-perubahan) · [Diagram V1](SPEC-diagram.md) · [Cinematic Flow](SPEC-cinematic-flow.md)

## Tujuan dan kondisi saat ini

V1 menyimpan XML dan preview PNG untuk membuka kembali diagram di draw.io. V2 memungkinkan pengguna yang masuk membuat graph Cinematic Flow yang dapat diedit dari file lokal atau diagram di halaman. Diagram sumber tetap tersedia dalam bentuk aslinya.

## Alur pengguna

1. Pilih **Import draw.io** dari Cinematic Flow untuk file `.drawio` atau `.xml`, atau **Convert to Cinematic Flow** pada blok diagram di editor wiki. Gunakan XML sumber, tanpa unggah ke layanan luar.
2. Baca `mxGraphModel` langsung dan `mxfile` dengan isi diagram XML biasa maupun terkompresi. Bila ada beberapa halaman diagram, tampilkan pilihan halaman sebelum mengonversi satu halaman. Jangan melewatkan halaman lain tanpa memberi tahu pengguna.
3. Buat draf di editor graph. Tampilkan preview, jumlah node dan koneksi serta daftar elemen yang berubah atau tidak dapat dipindahkan. Pengguna dapat memperbaiki hasil, mengatur animasi, membatalkan atau memilih **Save graph**.
4. Hasil disimpan sebagai graph baru melalui kontrak Cinematic Flow. Bila dimulai dari wiki, tawarkan penyisipan referensi sebagai blok baru di samping diagram asal. Perubahan halaman tetap memerlukan **Save** halaman. Draf wiki dan XML asli dipertahankan sepanjang alur.

## Pemetaan awal

| Sumber draw.io | Hasil yang diharapkan |
|---|---|
| Rectangle | Process |
| Diamond atau rhombus | Conditional dengan label cabang yang tersedia |
| Cylinder | Database |
| Ellipse | Input bila hanya memiliki koneksi keluar, Output bila hanya memiliki koneksi masuk. Minta peninjauan bila ambigu |
| Edge dengan kedua ujung terhubung | Koneksi sesuai arah sumber dan tujuan, termasuk label |
| Container atau group | Grup dengan referensi anggota dan posisi relatif yang diperhitungkan |
| Teks dan geometri | Label teks biasa, posisi dan ukuran sejauh didukung |
| Bentuk tidak dikenal, ikon khusus, gambar tertanam | Process generik dengan label yang tersedia dan peringatan |
| Koneksi tanpa ujung yang dapat dipetakan | Tampilkan peringatan spesifik tanpa membuat koneksi rekaan |

## Kriteria penerimaan

1. Konversi fixture XML biasa, terkompresi dan multi-halaman dari file dan blok wiki. Verifikasi jumlah, label, arah, posisi, grup dan hubungan node sesuai halaman yang dipilih. ID tetap unik dan semua koneksi hasil memiliki dua ujung valid.
2. Uji bentuk khusus, cabang ambigu dan koneksi terputus. Hasil yang bisa dikonversi tetap dapat diedit. Peringatan menunjukkan elemen yang harus ditinjau. Jangan mengarang aturan animasi dari label yang ambigu.
3. Simpan graph hasil, sisipkan, simpan halaman dan buka ulang. Graph dapat diedit, diputar serta dibagikan. Diagram draw.io lama masih bisa dibuka dengan XML dan preview semula. Mengubah graph tidak mengubah diagram asal.
4. Pembatalan sebelum **Save graph**, XML rusak, isi kosong atau kegagalan dekompresi tidak membuat graph atau mengubah draf wiki. Pembatalan penyisipan setelah **Save graph** mempertahankan graph mandiri.
5. Uji parser dan pemetaan di `frontend/tests/unit/` dengan fixture sintetis. Uji alur browser tanpa koneksi keluar, termasuk penolakan guest dan input yang melampaui batas ukuran, kedalaman atau jumlah elemen.

## Batasan

Proses di browser memakai aset lokal. Batas inklusif adalah 5 MiB per file, 20 MiB setelah dekompresi, 20.000 elemen XML dan kedalaman 64. Tolak DTD dan entitas eksternal, jangan mengambil resource tertaut atau menjalankan HTML dan skrip dari XML. Validasi graph kembali saat disimpan. Konversi bersifat satu arah. Kesamaan piksel, sinkronisasi dua arah dan ekspor balik ke draw.io berada di luar cakupan.
