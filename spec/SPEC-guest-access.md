# DMS V2 — Delta `guest-access`

Status disetujui untuk implementasi lokal · [Peta, perintah dan batasan V2](capability-map.md#dms-v2--peta-perubahan) · [Identity V1](SPEC-identity.md) · [Wiki V1](SPEC-wiki.md)

## Tujuan dan kondisi saat ini

V1 mengharuskan pengguna masuk untuk membaca halaman dan gambar. V2 mengizinkan orang yang dapat menjangkau aplikasi membaca halaman **Public** tanpa login. Semua akun internal tetap setara. Visibilitas berlaku per halaman dan tidak diwariskan dari ruang atau induk.

## Kontrak baca dan tulis

| Objek atau tindakan | Guest | Akun yang masuk |
|---|---|---|
| Sidebar, halaman dan tautan langsung | Hanya halaman Public aktif | Semua halaman aktif |
| Gambar dan preview draw.io | Ada referensi dari halaman Public aktif | Sesuai akses V1, termasuk pemulihan |
| Pemutaran graph | Ada referensi dari halaman Public aktif | Semua graph tersimpan |
| Daftar graph lengkap, editor, konversi dan Trash | Tidak tersedia | Tersedia |
| Buat, simpan, ubah visibilitas, pindah, hapus dan pulihkan | Ditolak | Sesuai aturan wiki dan graph |

- Pengunjung tanpa sesi melihat wiki dalam mode baca dan opsi **Sign in**. Jika belum ada halaman publik, tampilkan keadaan kosong tanpa daftar ruang privat. URL halaman publik tetap dapat dibuka setelah reload.
- Halaman lama maupun baru dimulai sebagai **Private**. Semua akun dapat memilih **Public** atau **Private**. **Save** mengubah visibilitas bersama konten dan referensi dalam satu transaksi dengan pemeriksaan konflik. Memindahkan halaman tidak mengubah visibilitas.
- Sidebar guest hanya memuat ruang yang memiliki halaman publik aktif. Bila induk privat, tampilkan anak publik di bawah leluhur publik terdekat atau di akar ruang. Saring breadcrumb, ID induk, daftar dan metadata di server agar halaman privat tidak terungkap. Struktur asli tetap utuh untuk anggota.
- Guest menerima tampilan baca yang diperlukan saja. Untuk draw.io kirim pratinjau tanpa XML sumber. Tautan Teams yang ditulis dalam konten publik tetap tunduk pada izin Microsoft 365. Hak guest tidak mencakup data akun, daftar pemakai graph, atau metadata halaman privat.
- Server memeriksa setiap pembacaan halaman dan aset termasuk URL langsung. Aset bersama dapat dibaca guest selama sedikitnya satu halaman Public aktif merujuknya. Perubahan terakhir ke Private, pelepasan referensi atau pemindahan ke Trash mencabut akses pada permintaan berikutnya. Hindari penggunaan ulang respons cache yang melewati pemeriksaan ini.
- **Restore** selalu mengembalikan halaman sebagai **Private**, termasuk bila sebelumnya Public. Pengguna harus memilih Public dan menyimpan lagi untuk membuka akses guest.

## Kriteria penerimaan

1. Uji tanpa sesi, dengan dua akun dan sesudah logout. Guest dapat membuka tautan langsung dan menelusuri halaman publik tanpa melihat induk privat atau ruang kosong. Halaman privat, terhapus dan ID yang tidak ada memberi hasil yang sama bagi guest (404).
2. Guest tidak dapat mengubah data lewat UI maupun API, membuka Trash atau mengambil sumber draw.io. Login tetap tersedia. Sesi kedaluwarsa tidak meninggalkan data privat di layar guest. Seluruh operasi tulis anggota tetap memeriksa sesi dan CSRF.
3. Bagikan satu aset ke dua halaman Public dan satu Private. Tutup akses ke satu halaman Public, lalu ke halaman Public terakhir. Verifikasi perubahan akses lewat URL aset, termasuk setelah logout. Ulangi untuk gambar, preview dan graph setelah modulnya terpasang.
4. Uji **Public → Trash → Restore → Private → Public**. Periksa isi dan referensi tetap utuh. Batalkan perubahan atau simulasikan konflik simpan dan pastikan visibilitas tersimpan tidak berubah.

## Batasan

Ketentuan ini menggantikan larangan akses anonim V1 hanya untuk pembacaan publik yang disebutkan. Jangan membuka semua API, merender dahulu lalu menyembunyikan data privat di UI, menambah registrasi publik atau mengubah jangkauan jaringan aplikasi.
