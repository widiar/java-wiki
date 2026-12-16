# DMS V2 — Delta `editor-toolbar`

Status disetujui untuk implementasi lokal · [Peta, perintah dan batasan V2](capability-map.md#dms-v2--peta-perubahan) · [Editor V1](SPEC-editor.md)

## Tujuan dan kondisi saat ini

Pengguna dapat menemukan perintah WYSIWYG melalui toolbar ikon bergaya Wiki.js. Toolbar V1 memakai campuran singkatan dan tombol teks. Sebagian blok hanya tersedia melalui menu sisipkan.

## Perubahan

Gunakan ikon Lucide Vue lokal, tooltip dan nama aksesibel berbahasa Inggris. Pertahankan Tiptap dan menu garis miring. Kelompokkan perintah di `frontend/src/modules/editor/` sesuai fungsi.

| Kelompok | Perintah |
|---|---|
| Riwayat draf | Undo, Redo |
| Gaya teks | Paragraph, Heading 1–6, Bold, Italic, Underline, Strikethrough, Text color, Highlight |
| Perataan | Align left, Center, Align right, Justify |
| Daftar | Bulleted list, Numbered list, Checklist |
| Blok | Blockquote, Code block, Horizontal rule, Callout |
| Sisipkan | Link, Image, Table, Teams link, Draw.io, Cinematic Flow |
| Konteks tabel | Add row, Add column, Delete table |

- Tampilkan status aktif sesuai seleksi, nonaktifkan perintah yang tidak berlaku, dan sediakan menu tambahan bila ruang sempit. Jaga fokus dan seleksi editor saat membuka kontrol.
- Gunakan [modal bersama](SPEC-ui-foundation.md) untuk membuat, mengubah atau melepas tautan. Tampilkan perintah graph hanya saat [modul graph](SPEC-cinematic-flow.md) mendaftarkan bloknya melalui mekanisme ekstensi editor.
- Selaraskan atribut yang disimpan Tiptap dengan validator dokumen Java. Pertahankan dokumen V1 dan blok lama saat menyimpan ulang.

## Kriteria penerimaan

1. Seluruh perintah dapat diakses lewat keyboard dan ikon dapat dikenali lewat tooltip serta nama aksesibel pada kedua tema. Toolbar tidak memotong perintah saat layar sempit.
2. Terapkan dan batalkan format pada rentang teks, ubah perataan paragraf, buat daftar dan edit tabel. Setelah **Save** dan muat ulang, hasilnya sama dalam tampilan baca. Uji dokumen campuran dengan gambar, Teams dan diagram lama.
3. Membatalkan modal tidak mengubah isi. **Undo** dan **Redo** bekerja pada draf sebelum simpan. Dokumen berisi blok yang tidak dikenali tidak boleh disimpan dengan kehilangan data.
4. Dalam mode baca, termasuk guest, kontrol edit tidak tersedia. Menu sisipkan, paste dan drag-and-drop di mode edit tetap berfungsi.

## Batasan

Pertahankan **Save** manual tanpa riwayat versi di server. Jangan menampilkan tombol kosong, merender HTML mentah, atau mengambil ikon dari CDN.
