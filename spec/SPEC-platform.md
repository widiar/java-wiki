# DMS V1 — platform

Draf untuk ditinjau. Mengikuti [spesifikasi umum](../SPEC.md) dan [peta dependensi](capability-map.md).

## Tujuan

Pengguna menavigasi wiki melalui sidebar hierarkis dan breadcrumb dalam antarmuka Indonesia.

## Kontrak dan perilaku

Sediakan kerangka halaman, slot pohon navigasi dan aksi halaman untuk wiki. Sediakan tema terang dan gelap dengan aksen biru pastel. Usulan penyimpanan preferensi tema per browser. Fokus utama tetap pada isi dokumen.

## Pengujian dan kriteria penerimaan

1. Ganti tema dan muat ulang. Pilihan bertahan dan teks terbaca pada kedua tema.
2. Kontrol sidebar dan tema dapat diakses dengan keyboard. Fokus terlihat.
3. Judul halaman aktif dan breadcrumb sesuai dengan halaman yang dibuka.
4. Tempat Sampah dapat dibuka dari navigasi. Halaman terhapus tidak muncul dalam pohon aktif sampai dipulihkan.

## Batasan

Tidak menampilkan menu kosong atau tool contoh. UI milik DMS menggunakan bahasa Indonesia. Periksa cakupan terjemahan editor pihak ketiga.

## Struktur, gaya dan perintah target

Lokasi usulan `frontend/src/modules/platform/`. Ikuti [gaya kode](../SPEC.md#gaya-kode), [strategi uji](../SPEC.md#strategi-pengujian-dan-syarat-penerimaan) dan batasan umum. Jalankan setelah prasyarat di spesifikasi utama terpenuhi.

- `npm --prefix frontend run test:unit -- --run`
- `npm --prefix frontend run test:e2e`
