# DMS V1 — Peta kapabilitas

Kolom dependensi menunjuk ke penyedia kontrak. Wiki mengelola isi terkini dan tempat sampah.

| ID | Tanggung jawab | Bergantung pada |
|---|---|---|
| [identity](SPEC-identity.md) | Login lokal, sesi, keluar | — |
| [platform](SPEC-platform.md) | Navigasi, tata letak, tema | identity |
| [storage](SPEC-storage.md) | Gambar di PVC | identity |
| [wiki](SPEC-wiki.md) | Ruang kerja, pohon halaman, penyimpanan dan tempat sampah | platform |
| [editor](SPEC-editor.md) | Tiptap, blok, simpan manual | wiki, storage |
| [teams-link](SPEC-teams-link.md) | Blok tautan file Teams | editor |
| [diagram](SPEC-diagram.md) | Editor draw.io lokal | editor |

Urutan pembangunan mengikuti identity → platform dan storage → wiki → editor → teams-link dan diagram. Editor menyediakan mekanisme pendaftaran blok. Aplikasi merangkai penyedia blok saat startup.

[Kembali ke spesifikasi utama](../SPEC.md)

## DMS V2 — Peta perubahan

Pembagian modul dan urutan disetujui. Tujuh delta berikut disetujui untuk implementasi lokal. Setiap delta hanya mengubah ketentuan V1 yang disebutkan. [Spesifikasi V1](../SPEC.md) dan kontrak modul V1 tetap menjadi acuan untuk perilaku lainnya.

| ID delta | Perubahan | Bergantung pada delta |
|---|---|---|
| [schema-alignment](SPEC-schema-alignment.md) | Selaraskan konfigurasi, SQL, pengujian dan panduan dengan skema `wiki` | — |
| [ui-foundation](SPEC-ui-foundation.md) | Antarmuka Inggris, modal, notifikasi dan tema bersama | — |
| [database-images](SPEC-database-images.md) | Gambar dan pratinjau PNG di PostgreSQL BYTEA | schema-alignment |
| [guest-access](SPEC-guest-access.md) | Visibilitas per halaman, navigasi guest dan izin baca aset | schema-alignment, database-images, ui-foundation |
| [editor-toolbar](SPEC-editor-toolbar.md) | Toolbar ikon Tiptap dan kontrol format | ui-foundation |
| [cinematic-flow](SPEC-cinematic-flow.md) | Editor graph native, penyimpanan, animasi dan blok referensi | guest-access, editor-toolbar |
| [drawio-converter](SPEC-drawio-converter.md) | Konversi file dan blok draw.io ke draf graph | cinematic-flow |

Urutan yang disepakati

1. `schema-alignment` dan `ui-foundation`
2. `database-images` dan `editor-toolbar`
3. `guest-access`
4. `cinematic-flow`
5. `drawio-converter`

### Ketentuan bersama V2

- Java 25, Spring Boot, Maven, Vue 3, TypeScript dan Tiptap tetap dalam satu aplikasi dan satu JAR. Aset editor tersedia lokal tanpa CDN atau layanan konversi eksternal. Semua objek DMS berada di skema `wiki` pada database `wiki-dms`.
- Gunakan struktur paket per fitur dan [gaya kode V1](../SPEC.md#gaya-kode). Kode dan teks UI memakai bahasa Inggris. Dokumen pengguna tetap dalam bahasa aslinya.
- Pertahankan penyimpanan manual, pemeriksaan konflik, satu isi terkini tanpa riwayat, dan aturan Trash V1 kecuali dinyatakan berbeda. Guest hanya mendapat akses baca yang dirinci pada `guest-access`.
- Selalu uji jalur berhasil, ditolak dan dibatalkan. Minta persetujuan untuk operasi destruktif, perluasan akses di luar kontrak dan perubahan deployment. Jangan menulis rahasia dalam repo atau menggunakan data produksi untuk tes.

### Perintah verifikasi setelah implementasi

Jalankan dari root proyek. Modul Java menggunakan JUnit di `src/test/java/local/dms/`. Modul Vue menggunakan Vitest di `frontend/tests/unit/` dan Playwright di `frontend/tests/e2e/`.

| Lingkup | Perintah |
|---|---|
| Unit Java | `mvn test` |
| Lint dan tipe UI | `npm --prefix frontend run lint && npm --prefix frontend run typecheck` |
| Unit UI | `npm --prefix frontend run test:unit -- --run` |
| Paket JAR | `mvn -B clean package` |
| Migrasi lokal oleh pemilik lingkungan | `mvn -Dtest=MigrationProbe test` |
| Aplikasi lokal oleh pemilik lingkungan | `mvn spring-boot:run -Dspring-boot.run.profiles=local` |
| Integrasi lokal oleh pemilik lingkungan | `mvn -B clean verify` |
| Alur browser oleh pemilik lingkungan dengan aplikasi uji aktif | `npm --prefix frontend run test:e2e` |

Spesifikasi ini tidak mengizinkan agen menjalankan aplikasi, mengakses database, menjalankan integrasi lokal, atau memeriksa OpenShift. Ketentuan ini menggantikan pemeriksaan OCP pada tahap pengembangan lokal di V1.
