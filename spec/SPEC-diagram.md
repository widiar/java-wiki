# DMS V1 — diagram

Draf untuk ditinjau. Mengikuti [spesifikasi umum](../SPEC.md) dan [peta dependensi](capability-map.md).

## Tujuan

Membuat, melihat dan mengedit diagram draw.io dari halaman dengan aset editor lokal dalam JAR DMS.

## Kontrak dan perilaku

A2 mengizinkan iframe khusus editor draw.io yang disajikan dari aplikasi. Usulan integrasi memakai pesan antara jendela dengan pemeriksaan origin, sumber dan tipe pesan. Simpan XML dalam konten PostgreSQL dan referensi pratinjau PNG dari storage. Konfirmasi dialog memperbarui blok lokal. Tombol Simpan halaman mengganti XML dan referensi pratinjau secara bersamaan. Batal mempertahankan blok lama.

## Pengujian dan kriteria penerimaan

1. Dari browser tanpa cache dengan akses internet diblokir, buka editor lokal, buat diagram, simpan, tampilkan pratinjau, buka ulang, edit dan batalkan. Tidak ada permintaan ke layanan luar.
2. Uji JAR hasil build melalui satu Route OCP. Verifikasi aset pendukung, font, bahasa Indonesia dan ekspor pratinjau lokal.
3. Ubah diagram dan simpan halaman. Buka ulang dan pastikan XML cocok dengan pratinjau terbaru, termasuk setelah halaman dipulihkan dari tempat sampah.
4. Tolak pesan dari jendela lain. Kesalahan pemuatan atau ekspor tidak boleh menimpa diagram tersimpan.

## Batasan

**Syarat sebelum rilis** — [Dokumentasi embed](https://www.drawio.com/doc/faq/embed-mode) menyebut dukungan resmi hanya pada embed.diagrams.net. Jangan menganggap mode lokal sudah terjamin. [Repositori resmi](https://github.com/jgraph/drawio#license) mencantumkan Apache 2.0 untuk kode sumber, ketentuan aset terpisah dan [keterangan distribusi evaluasi](https://github.com/jgraph/drawio#running). Periksa rilis yang dipilih, izin distribusi, pemberitahuan lisensi, aset dan kebutuhan dukungan produksi. Catat hasil verifikasi. Jika belum lolos, minta keputusan sebelum beralih ke layanan online atau deployment lain.

## Struktur, gaya dan perintah target

Lokasi usulan `src/main/java/<paket-dasar>/diagram/`, `frontend/src/modules/diagram/`. Ikuti [gaya kode](../SPEC.md#gaya-kode), [strategi uji](../SPEC.md#strategi-pengujian-dan-syarat-penerimaan) dan batasan umum. Jalankan setelah prasyarat di spesifikasi utama terpenuhi.

- `mvn test`
- `npm --prefix frontend run test:unit -- --run`
- `npm --prefix frontend run test:e2e`
