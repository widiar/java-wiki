# DMS V1 — identity

Draf untuk ditinjau. Mengikuti [spesifikasi umum](../SPEC.md) dan [peta dependensi](capability-map.md).

## Tujuan

Anggota tim masuk dengan akun lokal dan keluar dari DMS.

## Kontrak dan perilaku

Sediakan identitas pengguna aktif bagi seluruh modul melalui sesi server. Simpan hash kata sandi menggunakan encoder adaptif Spring Security. Lindungi operasi perubahan dari CSRF. Sesi berakhir saat keluar. UI meminta login saat sesi tidak berlaku.

## Pengujian dan kriteria penerimaan

1. Login valid membuka aplikasi. Login gagal menampilkan pesan umum tanpa membuat sesi.
2. Setelah keluar, permintaan langsung ke halaman, gambar dan tempat sampah ditolak.
3. Dua akun berbeda memiliki hak baca, buat, edit, pindah dan hapus halaman yang sama. Identitas penulis berasal dari sesi.

## Batasan

Akun pertama dan akun tim dibuat melalui proses internal. Tidak ada registrasi publik atau role bertingkat.

## Struktur, gaya dan perintah target

Lokasi usulan `src/main/java/<paket-dasar>/identity/`, `frontend/src/modules/identity/`. Ikuti [gaya kode](../SPEC.md#gaya-kode), [strategi uji](../SPEC.md#strategi-pengujian-dan-syarat-penerimaan) dan batasan umum. Jalankan setelah prasyarat di spesifikasi utama terpenuhi.

- `mvn test`
- `npm --prefix frontend run test:unit -- --run`
- `npm --prefix frontend run test:e2e`
