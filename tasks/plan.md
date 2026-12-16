Source spec: spec/capability-map.md

# DMS V2 — Rencana implementasi lokal

**Status** Disetujui untuk implementasi lokal. Acuan utama adalah [peta V2](../spec/capability-map.md#dms-v2--peta-perubahan) dan tujuh delta yang ditautkan di tabel. [V1](../SPEC.md) tetap berlaku di luar perubahan itu. Pekerjaan dimulai di T31 agar nomor V1 tetap unik. [Checklist V2](todo.md) menjadi sumber status tunggal.

Tujuan V2 adalah membuka halaman yang dipilih tim kepada pembaca tanpa login, menyimpan aset dalam PostgreSQL, memperbarui editor Inggris dan menyediakan graph interaktif yang dapat digunakan ulang atau dikonversi dari draw.io. Hasil akhirnya tetap satu aplikasi Java 25, Spring Boot, Vue dan Tiptap dalam `target/dms.jar`.

## Dasar perencanaan

- [Rencana V1](v1/plan.md) dan [checklist V1](v1/todo.md) diarsipkan tanpa perubahan. Semua 103 butir terbuka tetap terbuka. Tautan relatif lama ke luar arsip masih mengacu pada lokasi semula. Gunakan [panduan lokal](../docs/local.md) dan [catatan penerimaan](../docs/acceptance.md) dari root proyek.
- Flyway dan SQL V1–V7 sudah memakai `wiki`. Tes migrasi, probe, tes kemasan serta panduan masih memiliki rujukan konfigurasi yang lama. T31 menyelaraskan pembacaan YAML dan tujuan uji tanpa mengedit migrasi terpasang. T32 menyelaraskan bahasa halaman di tes JAR.
- V1 menggunakan `ImageStore` berbasis file, trigger tertunda, dan `ImageCleanup`. Pemilik menyatakan tidak ada gambar lama untuk dipindahkan. Pengujian upgrade tetap mencakup penghentian aman bila kondisi aktual berbeda.
- V1 menampilkan login wajib lewat `App.vue`. API anggota mengirim dokumen termasuk XML, sehingga guest memerlukan proyeksi baca tersendiri. Tiptap memakai `documentExtensions`, `draftFiles` dan `DocumentValidator`. Ketiganya harus tetap sepakat tentang isi yang dapat dibuka dan disimpan.

## Dependensi dan urutan

```text
schema-alignment ──→ database-images ──┐
schema-alignment ──────────────────────┼─→ guest-access ────┐
ui-foundation ─────────────────────────┘                    ├─→ cinematic-flow ─→ drawio-converter
ui-foundation ───────────────────────────→ editor-toolbar ──┘
```

Pekerjaan skema dan UI bisa dimulai terpisah. Peralihan gambar dan toolbar dapat berjalan terpisah setelah dasar masing-masing siap. Integrasi yang memakai berkas yang sama seperti `Page.vue`, validator dan konfigurasi sesi mengikuti prasyarat per tugas. Urutkan semua migrasi dan integrasi lintas modul. Angka migrasi di bawah adalah usulan berdasarkan V7 sebagai versi terakhir di repo. Periksa ulang sebelum membuat berkas baru.

## Keputusan teknis yang diusulkan

1. **Gambar.** V8 menyimpan byte dan ukuran di `wiki.dms_image`. V9 menyelaraskan trigger dengan pemeriksaan referensi akhir dalam transaksi dan menghentikan penggunaan antrean file. Pertahankan UUID, batas 5 MiB, validasi format, penyimpanan draf di browser dan `GET /api/images/{id}`. Jangan menghapus file lama atau mengosongkan tabel antrean.
2. **UI.** Satu modal bersama menangani input dan konfirmasi. Pakai toast untuk pemberitahuan tanpa pilihan. Fokus, navigasi, tema dan draf tetap terjaga di kedua tema. Gunakan Lucide Vue lokal dan kontrol Tiptap yang dapat didaftarkan per modul. Pertahankan peringatan bawaan khusus penutupan tab atau reload.
3. **Visibilitas.** V10 memberi halaman lama dan baru nilai awal Private. Gunakan GET terbatas di `/api/public` untuk navigasi dan detail guest. Server menyaring dokumen, hierarki dan metadata. Gambar dan graph diperiksa terhadap relasi halaman Public aktif pada setiap pembacaan. Batasi penyimpanan respons oleh cache. Perubahan hak baca efektif pada permintaan berikutnya. Restore selalu Private.
4. **Graph.** V11 menyimpan definisi graph JSONB dan metadata di `wiki`. V12 menghubungkan ID graph ke halaman. Save graph dan Save halaman memiliki transaksi dan pemeriksaan konflik terpisah. Editor hanya menyimpan data model dan aturan animasi terstruktur. Satu adapter membungkus revisi library yang dicatat dan dibundel lokal dengan izin pemilik.
5. **Publikasi bersamaan.** Saat mengganti isi atau visibilitas halaman, kunci graph lama dan baru dalam urutan ID konsisten. Saat menyimpan graph, kunci graph dan baca ulang pemakaian publik setelah memperoleh kunci. Tanpa persetujuan perubahan publik, minta konfirmasi dan jangan menulis. Pada percobaan berikutnya periksa ulang `modified`. T71 menguji urutan commit kedua arah.
6. **Konversi.** Satu jalur lokal menangani file dan XML dari blok. Validasi batas sebelum parsing dan selama dekompresi. Bentuk yang tidak dapat dipetakan persis menghasilkan peringatan. Draf baru dapat diperbaiki sebelum Save graph. Penyisipan ke halaman tetap opsional dan mempertahankan sumber.

## Daftar tugas

| Tahap | Hasil | Delta | Urutan | Tinjauan |
|---|---|---|---|---|
| 1 | [Konfigurasi dan akses awal](todo.md#t31) | [schema-alignment](../spec/SPEC-schema-alignment.md), [ui-foundation](../spec/SPEC-ui-foundation.md) | [T31](todo.md#t31) · [T32](todo.md#t32) · [T33](todo.md#t33) | [C1](todo.md#c1) |
| 2 | [Dialog dan navigasi draf](todo.md#t34) | [ui-foundation](../spec/SPEC-ui-foundation.md) | [T34](todo.md#t34) · [T35](todo.md#t35) · [T36](todo.md#t36) | [C2](todo.md#c2) |
| 3 | [Konten berbahasa Inggris](todo.md#t37) | [ui-foundation](../spec/SPEC-ui-foundation.md) | [T37](todo.md#t37) · [T38](todo.md#t38) · [T39](todo.md#t39) | [C3](todo.md#c3) |
| 4 | [Penyimpanan gambar tanpa NAS](todo.md#t40) | [database-images](../spec/SPEC-database-images.md) | [T40](todo.md#t40) · [T41](todo.md#t41) · [T42](todo.md#t42) | [C4](todo.md#c4) |
| 5 | [Toolbar format](todo.md#t43) | [editor-toolbar](../spec/SPEC-editor-toolbar.md) | [T43](todo.md#t43) · [T44](todo.md#t44) · [T45](todo.md#t45) | [C5](todo.md#c5) |
| 6 | [Penyisipan konten kaya](todo.md#t46) | [editor-toolbar](../spec/SPEC-editor-toolbar.md) | [T46](todo.md#t46) · [T47](todo.md#t47) · [T48](todo.md#t48) | [C6](todo.md#c6) |
| 7 | [Visibilitas dan tautan publik](todo.md#t49) | [guest-access](../spec/SPEC-guest-access.md) | [T49](todo.md#t49) · [T50](todo.md#t50) · [T51](todo.md#t51) | [C7](todo.md#c7) |
| 8 | [Navigasi dan aset guest](todo.md#t52) | [guest-access](../spec/SPEC-guest-access.md) | [T52](todo.md#t52) · [T53](todo.md#t53) · [T54](todo.md#t54) | [C8](todo.md#c8) |
| 9 | [Peralihan sesi dan pencabutan akses](todo.md#t55) | [guest-access](../spec/SPEC-guest-access.md) | [T55](todo.md#t55) · [T56](todo.md#t56) · [T57](todo.md#t57) | [C9](todo.md#c9) |
| 10 | [Graph native pertama](todo.md#t58) | [cinematic-flow](../spec/SPEC-cinematic-flow.md) | [T58](todo.md#t58) · [T59](todo.md#t59) · [T60](todo.md#t60) | [C10](todo.md#c10) |
| 11 | [Penyuntingan struktur graph](todo.md#t61) | [cinematic-flow](../spec/SPEC-cinematic-flow.md) | [T61](todo.md#t61) · [T62](todo.md#t62) · [T63](todo.md#t63) | [C11](todo.md#c11) |
| 12 | [Simulasi aliran](todo.md#t64) | [cinematic-flow](../spec/SPEC-cinematic-flow.md) | [T64](todo.md#t64) · [T65](todo.md#t65) · [T66](todo.md#t66) | [C12](todo.md#c12) |
| 13 | [Graph bersama dalam wiki](todo.md#t67) | [cinematic-flow](../spec/SPEC-cinematic-flow.md) | [T67](todo.md#t67) · [T68](todo.md#t68) · [T69](todo.md#t69) | [C13](todo.md#c13) |
| 14 | [Graph untuk pembaca publik](todo.md#t70) | [cinematic-flow](../spec/SPEC-cinematic-flow.md) | [T70](todo.md#t70) · [T71](todo.md#t71) · [T72](todo.md#t72) | [C14](todo.md#c14) |
| 15 | [Konversi file draw.io](todo.md#t73) | [drawio-converter](../spec/SPEC-drawio-converter.md) | [T73](todo.md#t73) · [T74](todo.md#t74) · [T75](todo.md#t75) | [C15](todo.md#c15) |
| 16 | [Konversi dari halaman wiki](todo.md#t76) | [drawio-converter](../spec/SPEC-drawio-converter.md) | [T76](todo.md#t76) · [T77](todo.md#t77) · [T78](todo.md#t78) | [C16](todo.md#c16) |
| 17 | [Verifikasi dan serah terima lokal](todo.md#t79) | semua delta | [T79](todo.md#t79) · [T80](todo.md#t80) · [T81](todo.md#t81) | [C17](todo.md#c17) |

## Verifikasi

Perintah dari root. Tes baru yang dinamai di checklist dibuat bersama perilakunya. Setiap tugas memiliki uji terfokus, kriteria penerimaan dan berkas sasaran. Di setiap checkpoint, catat bukti per jenis pemeriksaan. Biarkan bukti yang belum diterima tetap terbuka. Setiap perubahan kontrak UI harus sekaligus menjaga tes terkait, termasuk locator Inggris.

| Pelaksana saat implementasi | Pemeriksaan | Perintah |
|---|---|---|
| Agen, tanpa layanan | Unit Java | `mvn -B test` |
| Agen, tanpa layanan | Lint dan tipe | `npm --prefix frontend run lint && npm --prefix frontend run typecheck` |
| Agen, tanpa layanan | Unit Vue | `npm --prefix frontend run test:unit -- --run` |
| Agen, tanpa layanan | Build JAR | `mvn -B clean package` |
| Pemilik lingkungan | Migrasi sintetis pada target uji yang sudah diperiksa | `mvn -Dtest=MigrationProbe test` |
| Pemilik lingkungan | Verifikasi integrasi dan isi JAR | `mvn -B clean verify` |
| Pemilik lingkungan | Menjalankan aplikasi lokal | `java -jar target/dms.jar --spring.profiles.active=local --server.address=127.0.0.1` |
| Pemilik lingkungan | Browser dari terminal lain, JAR sudah aktif | `npm --prefix frontend run test:e2e` |

Pemilik menjalankan probe tambahan yang disebut di T42 dan T71 hanya pada data uji. Untuk satu skenario gunakan `npm --prefix frontend run test:e2e -- guest.spec.ts` dengan nama berkas terkait. Gunakan akun sintetis terpisah dan sesi guest bersih. Catat hasil pada [catatan penerimaan](../docs/acceptance.md) saat implementasi. Tidak ada pemeriksaan OpenShift, deployment, akses produksi atau eksekusi aplikasi dan database oleh agen.

## Risiko dan mitigasi

| Risiko | Dampak | Pemeriksaan |
|---|---|---|
| Konfigurasi atau checksum lama berbeda | Migrasi salah sasaran atau gagal | T31 menolak target salah. Hentikan bila riwayat berbeda, tanpa clean atau repair otomatis. |
| Akses registry npm dari jaringan kantor pernah menerima 403 | Maven memanggil npm saat generate-resources, termasuk untuk tes Java | Verifikasi sumber paket yang diizinkan dan lockfile sebelum T43. Catat kendala pengambilan paket terpisah dari kegagalan tes. Jangan mengubah registry global. |
| Referensi lama atau rollback transaksi | Gambar hilang atau tertinggal | T40–T42 memeriksa prasyarat, transaksi, referensi bersama, Trash dan restart. |
| Data privat terkirim ke guest | Pembaca melihat isi, XML atau nama induk privat | T49–T57 menguji server, tautan langsung, cache, sesi usang dan pemulihan. T70 mengulang aturan untuk graph. |
| Konfirmasi graph terlewati | Perubahan muncul pada pembaca publik tanpa peringatan | T67–T71 mencoba dua sesi yang saling mendahului dan penolakan draf kedaluwarsa. |
| Library kehilangan atribut atau animasi terus hidup | Graph berubah setelah dibuka ulang atau navigasi melambat | T58–T66 membandingkan model, jam simulasi dan pelepasan resource. |
| XML sangat besar atau konversi tidak lengkap | Browser macet atau data sumber hilang | T73–T78 menguji batas, sumber tak berubah, peringatan, pembatalan dan pemutaran ulang. |

## Hal yang perlu ditinjau

Keputusan produk mengikuti tujuh delta. Penomoran migrasi, pemisahan GET publik dan strategi penguncian di atas adalah usulan implementasi. Batas yang disetujui adalah 5 MiB per file, 20 MiB setelah dekompresi, 20.000 elemen XML dan kedalaman 64. Jangan menganggap data lama, akses registry kantor atau hasil uji runtime sudah diverifikasi melalui rencana ini.
