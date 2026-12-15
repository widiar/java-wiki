# Evaluasi draw.io lokal untuk DMS

**Hasil T03** Pengemasan terpisah dan verifikasi integritas lulus. Kelayakan editor offline masih terbuka sampai uji browser oleh pengguna selesai. Jangan distribusikan JAR evaluasi.

## Kandidat dan batas distribusi

- [Rilis v32.8.8](https://github.com/jgraph/drawio/releases/tag/v32.8.8), berkas `draw.war` berukuran 54.793.900 byte. SHA-256 lokal sama dengan digest rilis GitHub, `cc6328e611ed6c5ccb9d8573ddbe07c5c3f0b4f6a37dde02eb01ff81e121ef98`.
- [Lisensi sumber](https://github.com/jgraph/drawio/blob/v32.8.8/LICENSE) Apache 2.0. [README rilis](https://github.com/jgraph/drawio/blob/v32.8.8/README.md) menjelaskan distribusi evaluasi dan pembatasan aset untuk ekosistem Atlassian. Dalam WAR, periksa pula `img/LICENSE`, `stencils/LICENSE`, `shapes/LICENSE` dan `templates/LICENSE` (CC BY 4.0). Sebelum T26 tinjau hak penggunaan dan distribusi, atribusi, pemberitahuan, font dan dependensi. Uji ini tidak menyimpulkan izin produksi.
- [Dokumentasi embed](https://www.drawio.com/doc/faq/embed-mode) menyatakan dukungan resmi hanya pada embed.diagrams.net. Jika mode lokal gagal, catat titik kegagalan dan minta keputusan sebelum mengubah A2.

## Membangun paket uji

Dari root, gunakan WAR yang sudah ada di cache HDD. Jika belum ada, unduh dari [aset rilis](https://github.com/jgraph/drawio/releases/download/v32.8.8/draw.war) ke direktori lokal di luar repo. Ganti nilai variabel sesuai lokasi. Maven memeriksa checksum sebelum mengekstrak aset statis, tanpa WEB-INF atau META-INF.

```bash
war=/mnt/data/ai/cache/downloads/draw-32.8.8.war
mvn -B clean verify
mvn -B -Ddrawio.war="$war" clean verify
```

Build pertama menghasilkan `target/dms.jar` tanpa halaman uji dan editor. Build kedua menghasilkan `target/diagram-evaluation/dms.jar`. Jalankan dalam urutan ini karena clean biasa membersihkan seluruh target. Build biasa tidak memerlukan WAR. Jangan gunakan profil evaluasi untuk rilis.

## Pemeriksaan oleh pengguna

Jalankan hanya JAR evaluasi dengan data sintetis. Gunakan browser profil baru, nonaktifkan cache, putuskan akses internet sambil mempertahankan loopback dan rekam permintaan di Network. Jangan pilih mode offline browser yang juga memblokir localhost.

```bash
java -jar target/diagram-evaluation/dms.jar --spring.profiles.active=local --server.address=127.0.0.1
```

1. Buka [halaman uji](http://127.0.0.1:8080/diagram.html). Pastikan editor dimuat, bahasa Indonesia dan font tampil. Catat permintaan gagal atau ke origin lain, termasuk yang diblokir.
2. Tambah dua bentuk berlabel dan hubungkan. Pilih Simpan. Pastikan pratinjau menampilkan bentuk, garis, dan teks yang sama. Unduh XML dan PNG sebagai bukti lokal.
3. Pilih **Buka ulang XML**. Pastikan bentuk dan garis bisa diedit. Ubah satu label lalu simpan lagi. Periksa PNG terbaru. Data uji hanya ada di memori tab.
4. Catat versi browser, status tiap langkah serta URL aset bermasalah tanpa data sensitif. Kelulusan mensyaratkan tidak ada permintaan ke luar origin aplikasi. Hentikan JAR dengan Ctrl+C.

## Bukti verifikasi

| Pemeriksaan | Hasil |
|---|---|
| Build biasa dan evaluasi | Masing-masing 4 tes lulus, termasuk pemeriksaan isi JAR |
| Input dengan checksum salah | Ditolak sebelum ekstraksi |
| Aset | Bootstrap, JS, CSS, bahasa id, font Architects Daughter dan berkas lisensi ditemukan |
| Simulasi pesan tanpa server | Pesan origin dan jendela berbeda diabaikan. Alur init, save, export dan kirim ulang XML lulus dengan data tiruan |
| Buat diagram, ekspor PNG asli dan buka ulang XML tanpa internet | Belum dijalankan pengguna |
| Bahasa, font dan permintaan jaringan saat runtime | Belum dijalankan pengguna |
