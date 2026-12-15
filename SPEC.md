# DMS — Spesifikasi V1

**Status** Spesifikasi V1 disetujui untuk pengembangan lokal.

## Tujuan dan pengguna

Sepuluh anggota tim internal dapat menulis, membaca, dan memulihkan dokumentasi bersama. Satu aplikasi menggabungkan pohon halaman ala Wiki.js dengan editor blok ala Notion. Contoh alur utama adalah membuat halaman arsitektur, menempel screenshot, menggambar diagram, menyisipkan tautan dokumen Teams, menekan **Simpan**, lalu membuka kembali hasilnya.

## Keputusan produk

- A2 — Distribusikan editor draw.io bersama aplikasi dalam satu image dan satu Deployment OCP. Kelayakan teknis dan distribusi masih perlu diuji. Lihat [diagram](spec/SPEC-diagram.md).
- B1 — Akun lokal dibuat secara internal tanpa registrasi publik. Semua pengguna yang masuk dapat membaca, membuat, mengedit, memindahkan dan menghapus halaman. Izin dokumen eksternal tetap dikelola Microsoft 365.
- **Simpan** mengganti isi halaman saat ini tanpa menyimpan riwayat edit. **Hapus** memindahkan halaman ke **Tempat Sampah**. **Pulihkan** mengembalikan halaman dengan isi terakhir yang disimpan sebelum dihapus.
- UI DMS berbahasa Indonesia. Tema terang dan gelap memakai aksen biru pastel. Gunakan kontras yang cukup untuk teks, fokus, dan tombol.
- Tombol **Simpan** manual. Tanpa penyimpanan otomatis atau tahap publikasi. Tampilkan perubahan yang belum disimpan dan peringatan sebelum meninggalkan editor.
- Screenshot dan gambar disimpan di PVC NAS 10 GB. Terima PNG, JPEG dan WebP maksimal 5 MiB (5.242.880 byte) per gambar. Dokumen Teams disisipkan sebagai tautan. Tidak ada unggah dokumen ke NAS atau Microsoft 365.
- [Peta kapabilitas](spec/capability-map.md) mengindeks kontrak dan kriteria uji tiap modul. Ketentuan umum di sini berlaku untuk semua modul.

## Arsitektur dan teknologi

Satu proyek Maven, satu aplikasi Spring Boot, paket berdasarkan fitur. Vue dibangun menjadi aset statis dalam JAR. Satu image OCP melayani UI dan API dari origin yang sama. Gunakan PostgreSQL yang tersedia dan mount PVC yang tersedia. Tidak diperlukan deployment frontend, database, atau draw.io baru. Tool native mendatang dapat ditambahkan lewat rebuild dan redeploy.

Baseline host terverifikasi untuk akun wi adalah Azul Zulu JDK 25.0.5.1 dan Maven 3.10.3. Binary berada di /mnt/data/ai/tools, cache Maven dan Java di /mnt/data/ai/cache. Lokasi host ini tidak boleh di-hardcode ke image OCP.

Usulan teknis untuk direview bersama spesifikasi ini mencakup Spring Boot 4.x, Spring Security dengan sesi cookie, Flyway, Vue 3, TypeScript, Vite, Tiptap Vue 3 dan JSONB PostgreSQL untuk dokumen. Versi patch dependensi, tag draw.io, dan checksum dikunci saat perencanaan setelah kompatibilitas teruji. [Persyaratan Spring Boot](https://docs.spring.io/spring-boot/system-requirements.html).

## Perintah target

Kontrak perintah dari root setelah implementasi. Saat ini belum ada aplikasi atau skrip build. Maven harus memasang dependensi frontend dari lockfile dan menyertakan hasil build saat package. Konfigurasi lokal memakai database uji dan direktori gambar uji terpisah dari produksi.

| Tujuan | Perintah |
|---|---|
| Cek toolchain | `java -version && mvn -version && node --version && npm --version` |
| Pasang dependensi UI | `npm --prefix frontend ci` |
| Jalankan API lokal | `mvn spring-boot:run -Dspring-boot.run.profiles=local` |
| Jalankan UI lokal di terminal kedua | `npm --prefix frontend run dev` |
| Uji unit backend | `mvn test` |
| Lint dan tipe UI | `npm --prefix frontend run lint && npm --prefix frontend run typecheck` |
| Uji unit UI | `npm --prefix frontend run test:unit -- --run` |
| Uji alur browser dengan aplikasi uji aktif | `npm --prefix frontend run test:e2e` |
| Build JAR dan verifikasi integrasi | `mvn -B clean verify` |

## Struktur proyek yang diusulkan

- `pom.xml`, `Dockerfile` — build tunggal dan image OCP.
- `src/main/java/<paket-dasar>/<modul>/` — API, layanan, dan persistensi per fitur. Gunakan nama paket Java tanpa tanda hubung.
- `src/main/resources/db/migration/` — migrasi PostgreSQL. Aset hasil build masuk ke target Maven.
- `frontend/src/modules/<id>/` — fitur Vue. Komponen bersama di `frontend/src/shared/`.
- `src/test/java/`, `frontend/tests/unit/`, `frontend/tests/e2e/` — pengujian.
- `spec/` — peta dan spesifikasi per modul. Nama modul adalah identitas fitur, bukan artefak deploy.

## Gaya kode

Gunakan 4 spasi untuk Java, 2 untuk Vue dan TypeScript. Kelas, tipe, dan komponen memakai PascalCase. Fungsi dan properti memakai camelCase. Nama kode berbahasa Inggris, teks antarmuka berbahasa Indonesia. Gunakan Vue Composition API dengan TypeScript. Tampilkan label sebagai teks biasa.

```ts
type TeamsLink = Readonly<{ url: string; label: string }>

function displayLabel(link: TeamsLink): string {
  return link.label.trim() || 'Buka dokumen Teams'
}
```

## Strategi pengujian dan syarat penerimaan

Gunakan JUnit dan Spring Boot Test dengan PostgreSQL uji untuk transaksi dan otorisasi. Gunakan Vitest dan Vue Test Utils untuk editor, Playwright untuk alur lintas modul. Setiap kriteria modul harus memiliki pengujian positif dan jalur gagal yang relevan. Tidak ada target persentase cakupan yang disepakati.

1. Pengunjung tanpa sesi tidak bisa membaca halaman, tempat sampah atau gambar lewat URL langsung. Dua akun lokal dapat mengedit halaman yang sama.
2. Akun pertama membuat halaman anak, menambahkan format teks, screenshot, diagram dan tautan, lalu menyimpan halaman. Setelah muat ulang semua blok tetap tampil dan diagram bisa diedit.
3. Akun kedua membuka halaman, mengubah teks serta diagram, lalu menyimpan. Setelah muat ulang hanya isi terbaru tersedia. Pindahkan, hapus dan pulihkan halaman. Isi terakhir, gambar, diagram dan tautan tetap utuh.
4. Usulan perlindungan konflik — jika dua editor membuka halaman yang sama sebelum salah satunya menyimpan, penyimpanan kedua yang sudah kedaluwarsa ditolak dengan pesan Indonesia dan isi lokal tetap tersedia untuk disalin.
5. Uji kedua tema, navigasi keyboard, kegagalan NAS dan kegagalan database. Jangan menampilkan sukses jika operasi gagal.
6. Uji satu image dengan UID non-root OCP, PostgreSQL dan PVC uji. Setelah pod diganti, halaman, tempat sampah, gambar, dan diagram tetap tersedia. Blokir internet saat menguji editor diagram lokal. Membuka tautan Teams sendiri memerlukan akses pengguna ke Microsoft 365.

## Batasan

- **Selalu** validasi di server, periksa sesi, jaga aset halaman aktif dan halaman di tempat sampah, jalankan pengujian yang relevan, dan laporkan hasil aktual.
- **Tanya dahulu** jika persyaratan belum jelas, perlu perubahan cakupan, akses produksi, migrasi destruktif, penggunaan layanan eksternal tambahan atau perubahan model deployment.
- **Jangan** menyimpan rahasia di repo, menimpa data produksi untuk pengujian, mengirim diagram ke layanan eksternal secara otomatis, atau menambah akses anonim ke konten.

## Di luar V1

Pencarian global, favorit, peran bertingkat, SSO, kolaborasi real-time, tool native pertama, audit terpisah, sinkronisasi Wiki.js, Graph API dan Power Automate ditunda agar alur dokumentasi inti dapat diuji lebih dulu. Menu untuk fitur yang belum tersedia tidak ditampilkan.

## Keputusan tambahan dan verifikasi lingkungan

- Semua akun boleh membuat ruang. Blokir penghapusan induk dengan anak aktif. Pulihkan ke akar bila induk dihapus. Hapus permanen hanya dari tempat sampah dengan mengetik judul, tersedia untuk semua pengguna yang masuk.
- Gambar baru tetap di browser sampai Simpan. Saat menyimpan atau menghapus permanen, hapus file yang dilepas jika tidak dirujuk halaman aktif maupun terhapus lain. Catat kegagalan untuk dicoba ulang. Dokumen Teams tidak terpengaruh.
- Konfirmasi versi PostgreSQL, skema khusus DMS, mount PVC, dan lingkungan uji sebelum integrasi. Jangan sertakan kredensial dalam dokumen.
- Validasi distribusi draw.io lokal sesuai [kriteria A2](spec/SPEC-diagram.md) sebelum menyatakan siap produksi.
