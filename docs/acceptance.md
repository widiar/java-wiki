# Verifikasi DMS lokal

**Status** Uji otomatis tanpa server dan uji draw.io terisolasi tersedia. Pengujian dengan PostgreSQL, JAR aktif, dan dua akun belum dijalankan. Hasil di bawah diisi pemilik lingkungan.

1. Ikuti [panduan lokal](local.md). Buat dua akun sintetis berbeda. Gunakan variabel akun pertama sesuai panduan dan masukkan akun kedua dengan prompt di terminal frontend.
   ```bash
   read -rp 'Nama akun kedua: ' DMS_SECOND_USER
   read -rsp 'Kata sandi kedua: ' DMS_SECOND_PASSWORD
   echo
   export DMS_SECOND_USER DMS_SECOND_PASSWORD
   npm run test:e2e -- document.spec.ts
   unset DMS_SECOND_USER DMS_SECOND_PASSWORD
   ```
2. Skenario membuat ruang dan halaman uji unik lalu menguji dua sesi, edit diagram, konflik, pindah, hapus, pulihkan, muat ulang dan akses setelah keluar. Data sintetis tetap ada untuk pemeriksaan. Ulangi manual dalam tema lain dan gunakan Tab serta Enter.
3. Pada halaman uji terpisah periksa bahwa pemilihan gambar lalu batal tidak menulis NAS. Simpan gambar, catat ID, lepas gambar dan simpan. Setelah antrean diproses, ID yang tidak lagi dirujuk harus hilang. Gambar di tempat sampah tetap tersedia. Uji hapus permanen hanya dengan konten uji khusus setelah konfirmasi judul, tanpa menghapus file Microsoft 365.
4. Hentikan dan mulai lagi JAR lokal. Periksa isi terakhir dan gambar dari halaman aktif maupun terhapus. Periksa bahwa editor tidak menawarkan pemulihan riwayat edit.

| Lingkup | Status |
|---|---|
| Migrasi dua kali, login dan CSRF di server | Menunggu |
| Kedua tema, keyboard, konflik dan pemulihan | Menunggu |
| Referensi bersama, antrean NAS, restart | Menunggu |
