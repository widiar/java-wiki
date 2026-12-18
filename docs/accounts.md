# Akun lokal

Ikuti [konfigurasi database](local.md) dan bangun JAR. Dari terminal interaktif pemilik lingkungan, jalankan untuk membuat Admin.

```bash
java -jar target/dms.jar --spring.profiles.active=local --provision
```

Masukkan nama pengguna dan kata sandi lewat prompt terminal. Proses ini tidak membuka port. Nama pengguna peka huruf besar dan kecil. Nama yang sudah ada ditolak tanpa mengganti hash. Gunakan dua akun sintetis berbeda untuk uji lokal. Jangan memasukkan kata sandi di argumen perintah atau mengirimnya ke chat.

## Hak akses

| Fitur | Admin | KLA | Guest |
| --- | --- | --- | --- |
| Baca halaman publik dan Calendar, termasuk daftar WFH | Ya | Ya | Ya |
| Database Exporter, termasuk preview dan download | Ya | Ya | Tidak |
| Halaman privat, edit wiki, Trash dan editor Cinematic Flow | Ya | Tidak | Tidak |
| Kelola Calendar, koneksi exporter dan akun | Ya | Tidak | Tidak |

Guest adalah pengunjung tanpa login. Hanya Admin dan KLA yang memiliki akun. Gambar dan graph yang tampil di halaman publik mengikuti izin halaman tersebut.

Flyway V19 menetapkan semua akun lama sebagai Admin dengan nama awal sama dengan username dan mempertahankan hash password. Periksa daftar pengguna setelah migrasi. Perintah provision selalu membuat Admin dengan password pilihan operator.

Flyway V20 menghapus role Guest dari pilihan akun dan mewajibkan role eksplisit saat membuat akun. Jika ada akun GUEST, termasuk akun nonaktif, migrasi berhenti tanpa mengubah akun tersebut.

## Kelola akun

1. Masuk sebagai Admin dan buka **Users → New user**. Isi nama, username, role dan status aktif. Role awal di form adalah KLA.
2. Untuk akun baru dari UI, password awal sama dengan username. Pengguna harus mengganti password di login pertama lalu masuk kembali. Siapa pun yang mengetahui username berpotensi mengambil alih akun sebelum pemiliknya masuk. Aktifkan akun saat pemilik siap mengganti password, terutama untuk Admin.
3. **Edit** mengubah profil dan role. Perubahan username juga memperbarui nama penulis halaman dan graph. Untuk akun yang masih menunggu penggantian password, password awal ikut berubah sesuai username baru.
4. **Reset password to username** mengembalikan password ke username dan mewajibkan penggantian lagi. DMS menyimpan hash dan tidak menampilkan password lama. Matikan toggle **Active account** untuk menonaktifkan akun tanpa menghapusnya.

Setelah akun diedit atau password diganti, sesi lama ditolak pada permintaan berikutnya. Admin aktif terakhir tidak dapat dinonaktifkan, diubah ke role lain, atau direset sebelum ada Admin aktif lain yang sudah menyelesaikan penggantian password.

## Mengganti password sendiri

Admin dan KLA yang sudah login dapat memilih **Change password** di sidebar. Simpan dulu draf wiki yang masih terbuka. Masukkan password saat ini, lalu isi dan konfirmasi password baru yang berbeda dari username dan password lama. Klik **Save password** dan masuk kembali dengan password baru. Perangkat lain juga perlu login ulang. Akun yang diwajibkan mengganti password saat login pertama tetap memakai formulir awal.
