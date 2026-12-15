# Akun lokal

Ikuti [konfigurasi database](local.md) dan bangun JAR. Dari terminal interaktif pemilik lingkungan, jalankan sekali per pengguna uji.

```bash
java -jar target/dms.jar --spring.profiles.active=local --provision
```

Masukkan nama pengguna dan kata sandi lewat prompt terminal. Proses ini tidak membuka port. Nama pengguna peka huruf besar dan kecil. Nama yang sudah ada ditolak tanpa mengganti hash. Gunakan dua akun sintetis berbeda untuk uji lokal. Jangan memasukkan kata sandi di argumen perintah atau mengirimnya ke chat.
