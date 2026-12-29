# Excalidraw lokal

Blok `excalidraw` mendampingi Draw.io. Paket `@excalidraw/excalidraw` (MIT) berjalan sebagai komponen React di dalam dialog Vue dan baru diunduh saat editor dibuka.

- **Penyimpanan** — Atribut `scene` berisi JSON Excalidraw dan `id` menunjuk pratinjau SVG. Guest hanya menerima `id`.
- **Batas** — `DocumentValidator` menolak scene di atas 2 MiB, elemen `image` dan isi `files`.
- **Offline** — `vite.config.ts` menyalin font ke `/assets/excalidraw/fonts` tanpa Xiaolai dan mengganti fallback `esm.sh` dengan alamat aplikasi sendiri. `FrontendJarIT` memeriksa keduanya.
- **Dialog** — Bukan `<dialog>` modal, karena Excalidraw merender dialognya sendiri di `body` dan akan tertutup.
- **Dependensi** — `overrides` di `package.json` menambal `nanoid`, `lodash-es` dan `katex`. Tinjau ulang saat menaikkan versi Excalidraw.

Uji tanpa server dan internet, dengan Chromium Playwright yang sudah terpasang:

```bash
node frontend/tests/offline/excalidraw.mjs
```
