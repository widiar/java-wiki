# Verifikasi DMS lokal

**Status** Uji otomatis tanpa server dan uji draw.io terisolasi tersedia. Pengujian dengan PostgreSQL, JAR aktif, dan dua akun belum dijalankan. Hasil di bawah diisi pemilik lingkungan.

1. Ikuti [panduan lokal](local.md) sampai langkah pengujian browser. Untuk menjalankan hanya alur dua pengguna, gunakan `npm --prefix frontend run test:e2e -- document.spec.ts` sebelum menghapus variabel akun uji. Skenario ini memerlukan JAR aktif di 127.0.0.1:8080.
2. Skenario membuat ruang dan halaman uji unik lalu menguji dua sesi, edit diagram, konflik, pindah, hapus, pulihkan, muat ulang dan akses setelah keluar. Data sintetis tetap ada untuk pemeriksaan. Ulangi manual dalam tema lain dan gunakan Tab serta Enter.
3. Pada halaman uji terpisah periksa bahwa pemilihan gambar lalu batal tidak membuat baris gambar. Simpan gambar, catat ID, lepas gambar dan simpan. Setelah transaksi selesai, ID yang tidak lagi dirujuk harus hilang. Gambar di tempat sampah tetap tersedia. Uji hapus permanen hanya dengan konten uji khusus setelah konfirmasi judul, tanpa menghapus file Microsoft 365.
4. Hentikan dan mulai lagi JAR lokal. Periksa isi terakhir dan gambar dari halaman aktif maupun terhapus. Periksa bahwa editor tidak menawarkan pemulihan riwayat edit.

| Lingkup | Status |
|---|---|
| Build bersih, uji Java dan inspeksi JAR | T79: `mvn package` lulus, 37 uji Java tanpa layanan |
| Uji unit Vue, lint dan pengecekan tipe | T79: 52 uji Vue, lint dan typecheck lulus |
| Dialog draw.io terisolasi | Tiga pengulangan sukses dari aset JAR tanpa server |
| Skenario Playwright V2 (dokumen, guest, graph, converter, tema) | Terdaftar, belum dijalankan |
| Migrasi dua kali, login dan CSRF di server | Menunggu |
| Kedua tema, keyboard, konflik dan pemulihan | Menunggu |
| Referensi bersama, transaksi BYTEA, restart | Menunggu |

Untuk database uji terisolasi yang sudah dimigrasi, pemilik dapat menjalankan `mvn -Dtest=ImageTransactionProbe test`. Probe memakai baris sintetis unik untuk rollback dan pelepasan serentak lalu membersihkan baris miliknya. Jangan gunakan database produksi.

Pemilik menjalankan `npm --prefix frontend run test:e2e -- guest.spec.ts document.spec.ts` untuk memeriksa izin guest, gambar, pemulihan dan publikasi ulang.

Pemilik dapat menjalankan `mvn -Dtest=GraphSharingProbe test` pada database uji terisolasi setelah migrasi. Dua transaksi menguji publikasi dan perubahan graph dengan urutan terbalik. Jalankan `npm --prefix frontend run test:e2e -- graph.spec.ts` untuk memeriksa peringatan, pembatalan, publikasi dan pencabutan akses.

## V2: upgrade, restart dan serah terima (T80)

Semua langkah dijalankan pemilik dengan data sintetis di database uji terisolasi. Belum ada hasil yang tercatat. Jangan menandai baris sebagai lulus sebelum dijalankan.

1. **Database baru.** Kosongkan schema `wiki` uji, jalankan `mvn -Dtest=MigrationProbe test` dua kali. Hasil kedua harus nol migrasi baru.
2. **Upgrade V1–V7.** Pada database yang sudah di V7 dan berisi halaman lama, jalankan probe yang sama. Periksa V8–V12 terpasang, semua halaman lama `PRIVATE`, dan tidak ada langkah yang menyentuh file gambar atau NAS.
3. **Alur dokumen.** Dengan JAR aktif dan dua akun uji (`DMS_TEST_USER`, `DMS_SECOND_USER`), jalankan `npm --prefix frontend run test:e2e`. Ulangi dengan `DMS_THEME=dark` untuk tema gelap. Spesifikasi: `document.spec.ts` (dua akun, Teams, gambar, diagram, konflik, Trash), `guest.spec.ts` (guest, visibility, Restore Private), `graph.spec.ts` dan `converter.spec.ts` (graph bersama, impor draw.io).
4. **Keyboard.** Ulangi satu alur manual hanya dengan Tab, Enter, Space dan Escape pada kedua tema.
5. **Restart.** Catat ID halaman, ID graph, ID gambar dan visibilitas dari antarmuka. Hentikan JAR, mulai lagi tanpa direktori gambar. Periksa isi, gambar, pratinjau draw.io, pemutaran graph, dan akses guest sama seperti sebelumnya.

| Lingkungan | Migrasi | Playwright terang | Playwright gelap | Keyboard | Restart |
|---|---|---|---|---|---|
| Database baru | Menunggu | Menunggu | Menunggu | Menunggu | Menunggu |
| Upgrade V1–V7 | Menunggu | Menunggu | Menunggu | Menunggu | Menunggu |

## Bukti yang tersedia (T81)

- Tersedia (tanpa layanan): `mvn -B package` dan `npm --prefix frontend run lint|typecheck|test:unit -- --run` lulus pada T79. Hasil T80 dan T81 hanya mengubah dokumen dan helper login.
- Belum dijalankan pemilik: migrasi di PostgreSQL, `ImageTransactionProbe`, `GraphSharingProbe`, seluruh Playwright, uji draw.io offline V2, keyboard dan restart.
- Ruang lingkup: satu JAR `target/dms.jar`, skema `wiki`. Tidak ada langkah NAS atau OpenShift.
