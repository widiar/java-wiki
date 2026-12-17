# Database Exporter

Admin dan KLA dapat membuka **Tools → Database Exporter** untuk preview dan download. Guest tidak memiliki akses ke exporter. Hanya Admin yang dapat membuka **Connections**, menambahkan beberapa koneksi PostgreSQL, mengeditnya atau menghapusnya. **Save and publish** langsung memberi KLA akses baca dan unduh untuk semua kolom dan baris dalam daftar tabel atau view tersebut. Menghapus koneksi hanya menghapus konfigurasi di DMS.

## Pengaturan server

Flyway V18 menambahkan `wiki.dms_export_connection` pada database DMS. Gunakan `DMS_EXPORT_KEY` berisi 32 byte acak dalam format Base64. Pada host pengembangan ini, `run-local.sh` membaca file privat `/mnt/data/ai/dms-data/exporter/key` bila environment belum diisi. Untuk IntelliJ atau deployment lain, berikan kunci yang sama melalui environment bila memakai database DMS yang sama. Untuk instalasi baru buat kunci sekali, misalnya dengan `openssl rand -base64 32`, dan simpan di secret manager. Jangan masukkan kunci ke Git. Semua instance harus memakai kunci yang sama. Jika kunci hilang, masukkan ulang password untuk setiap koneksi.

Server mengenkripsi password dengan AES-256-GCM dan tidak mengirimkannya kembali ke UI. Nama koneksi terlihat oleh KLA. Hanya Admin yang dapat membaca pengaturan selain password. Saat mengedit, password harus dimasukkan lagi. Gunakan HTTPS untuk akses DMS lewat jaringan karena browser mengirim password saat menyimpan. Hindari memasukkan kredensial asli lewat HTTP.

## Koneksi

1. Siapkan akun PostgreSQL khusus baca dengan hak SELECT hanya pada tabel atau view yang boleh diunduh KLA. Untuk membatasi kolom atau baris, izinkan hanya view yang sudah difilter. Batasi koneksi keluar server DMS ke tujuan database yang disetujui.
2. Isi nama publik, host DNS atau IPv4, port, database, schema, username dan password. TLS aktif secara default dengan verifikasi nama host dan sertifikat oleh driver PostgreSQL. Jika dinonaktifkan, koneksi ke PostgreSQL tidak terenkripsi.
3. Masukkan nama tabel atau view persis sesuai kapitalisasi, satu per baris tanpa schema atau tanda kutip. Simpan lalu kembali dengan **Back to export**. Penyimpanan tidak menguji koneksi. Gunakan **Check table** untuk memeriksa akses.

## Ekspor

Pilih koneksi, ketik nama tabel, klik **Check table** dan pilih kolom. Filter dapat menggunakan kolom yang tidak ikut diekspor. Klik **Add filter** untuk kondisi pertama. **AND filter** dan **OR filter** menambahkan kondisi berikutnya. Penghubung bisa diubah di setiap baris. PostgreSQL memproses AND sebelum OR, sehingga A OR B AND C berarti A OR (B AND C). Perbandingan memakai tipe PostgreSQL. Like mencari teks literal dengan memperhatikan kapitalisasi, termasuk karakter % dan _. Preview menampilkan maksimal 100 baris. Setelah mengubah pilihan, jalankan preview lagi.

CSV dan Excel menjalankan ulang query tanpa LIMIT. Hasil dapat berubah sejak preview. Server membaca hasil per bagian dan browser menampung file unduhan di memori. Maksimal empat permintaan ekspor per instance secara bersamaan, dengan timeout perintah query 120 detik. Gunakan filter untuk data besar. Excel menulis nilai sebagai teks untuk menjaga angka nol di awal dan membagi hasil menjadi beberapa sheet jika diperlukan. CSV menggunakan UTF-8 dengan BOM, tanda kutip ganda dan prefiks apostrof untuk teks berpotensi formula. NULL ditampilkan sebagai sel kosong di file.
