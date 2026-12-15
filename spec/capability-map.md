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
