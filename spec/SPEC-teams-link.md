# DMS V1 — teams-link

Draf untuk ditinjau. Mengikuti [spesifikasi umum](../SPEC.md) dan [peta dependensi](capability-map.md).

## Tujuan

Menyisipkan tautan file Microsoft Teams atau SharePoint ke halaman tanpa menyalin file.

## Kontrak dan perilaku

Melalui /teams atau menu Sisipkan, minta URL HTTPS dan nama tampilan. Simpan keduanya dalam blok Tiptap. Pertahankan parameter tautan asli. Usulan validasi host teams.microsoft.com, teams.cloud.microsoft dan subdomain sharepoint.com dengan pemeriksaan batas domain. Tampilkan kartu dengan label yang bisa diedit dan buka di tab baru. Izin tetap diperiksa Microsoft 365.

## Pengujian dan kriteria penerimaan

1. Sisipkan, edit, simpan lalu buka ulang tautan dengan parameter. URL tetap utuh.
2. Tolak skema selain HTTPS dan host tiruan. Label ditampilkan sebagai teks.
3. Membatalkan dialog tidak mengubah konten. Menghapus kartu tidak menghapus file asli.
4. Saat menyisipkan tautan tidak ada unggahan, pengambilan metadata, atau panggilan Microsoft Graph.

## Batasan

Jangan memperluas hak akses dokumen atau memasukkan URL lengkap ke log. Semua pembaca halaman dapat melihat tautan. Gunakan tautan yang sesuai kebijakan berbagi internal.

## Struktur, gaya dan perintah target

Lokasi usulan `src/main/java/<paket-dasar>/teamslink/`, `frontend/src/modules/teams-link/`. Ikuti [gaya kode](../SPEC.md#gaya-kode), [strategi uji](../SPEC.md#strategi-pengujian-dan-syarat-penerimaan) dan batasan umum. Jalankan setelah prasyarat di spesifikasi utama terpenuhi.

- `mvn test`
- `npm --prefix frontend run test:unit -- --run`
- `npm --prefix frontend run test:e2e`
