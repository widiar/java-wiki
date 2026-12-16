# Verifikasi DMS lokal

**Status** Uji otomatis tanpa server dan uji draw.io terisolasi tersedia. Pengujian dengan PostgreSQL, JAR aktif, dan dua akun belum dijalankan. Hasil di bawah diisi pemilik lingkungan.

1. Ikuti [panduan lokal](local.md) sampai langkah pengujian browser. Untuk menjalankan hanya alur dua pengguna, gunakan `npm --prefix frontend run test:e2e -- document.spec.ts` sebelum menghapus variabel akun uji. Skenario ini memerlukan JAR aktif di 127.0.0.1:8080.
2. Skenario membuat ruang dan halaman uji unik lalu menguji dua sesi, edit diagram, konflik, pindah, hapus, pulihkan, muat ulang dan akses setelah keluar. Data sintetis tetap ada untuk pemeriksaan. Ulangi manual dalam tema lain dan gunakan Tab serta Enter.
3. Pada halaman uji terpisah periksa bahwa pemilihan gambar lalu batal tidak membuat baris gambar. Simpan gambar, catat ID, lepas gambar dan simpan. Setelah transaksi selesai, ID yang tidak lagi dirujuk harus hilang. Gambar di tempat sampah tetap tersedia. Uji hapus permanen hanya dengan konten uji khusus setelah konfirmasi judul, tanpa menghapus file Microsoft 365.
4. Hentikan dan mulai lagi JAR lokal. Periksa isi terakhir dan gambar dari halaman aktif maupun terhapus. Periksa bahwa editor tidak menawarkan pemulihan riwayat edit.

| Lingkup | Status |
|---|---|
| Build bersih, uji Java dan inspeksi JAR | Bukti V1 saja |
| Uji unit Vue, lint dan pengecekan tipe | Bukti V1 saja |
| Dialog draw.io terisolasi | Tiga pengulangan sukses dari aset JAR tanpa server |
| Lima skenario Playwright untuk DMS | Terdaftar, belum dijalankan |
| Migrasi dua kali, login dan CSRF di server | Menunggu |
| Kedua tema, keyboard, konflik dan pemulihan | Menunggu |
| Referensi bersama, transaksi BYTEA, restart | Menunggu |

Untuk database uji terisolasi yang sudah dimigrasi, pemilik dapat menjalankan `mvn -Dtest=ImageTransactionProbe test`. Probe memakai baris sintetis unik untuk rollback dan pelepasan serentak lalu membersihkan baris miliknya. Jangan gunakan database produksi.

Pemilik menjalankan `npm --prefix frontend run test:e2e -- guest.spec.ts document.spec.ts` untuk memeriksa izin guest, gambar, pemulihan dan publikasi ulang.

Pemilik dapat menjalankan `mvn -Dtest=GraphSharingProbe test` pada database uji terisolasi setelah migrasi. Dua transaksi menguji publikasi dan perubahan graph dengan urutan terbalik. Jalankan `npm --prefix frontend run test:e2e -- graph.spec.ts` untuk memeriksa peringatan, pembatalan, publikasi dan pencabutan akses.
