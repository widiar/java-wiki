# Calendar WFH

Calendar ada tepat di atas Tools dan menggunakan sesi serta tema DMS. Guest dan KLA bisa membaca semua jadwal termasuk judul dan waktu event. Admin bisa membuat, mengubah, dan menghapus event serta mengatur jadwal. Pengaturan hanya dapat dibaca Admin. Flyway V15 membuat tabel `wiki.dms_calendar_config` dan `wiki.dms_calendar_event`. Tidak perlu menjalankan service Go. Data lama dari service Go tidak disalin.

## Mulai

1. Login sebagai Admin dan buka **Calendar → Calendar settings**. Tentukan tanggal awal dan akhir periode, inklusif, serta tanggal WFH pertama untuk setiap grup 1–4. Gunakan hari kerja di dalam periode. Tidak ada jadwal contoh.
2. Pilih **Save settings**. Setelah tanggal awal setiap grup, WFH berulang setiap empat hari kerja. Sabtu dan Minggu dilewati. Saat **Count weekday holidays toward the rotation** aktif, hari libur pada hari kerja tetap dihitung tetapi WFH yang jatuh pada hari libur tidak ditampilkan. Saat nonaktif, hari libur menggeser giliran berikutnya.
3. Impor file JSON libur Indonesia untuk semua tahun dalam periode melalui Calendar settings. Isi pengecualian di pengaturan, satu tanggal YYYY-MM-DD atau nama persis per baris. Pengecualian mengabaikan libur dalam rotasi. Event manual tetap tercatat.
4. Klik tanggal untuk melihat jadwal, membuat event, atau mengubah dan menghapus event manual. Detail event tidak menampilkan WFH. Bila hanya ada WFH, klik kartu tidak membuka dialog. Gunakan **Add event** di atas kalender untuk tanggal tersebut. Klik **Add event** di detail tanggal lain untuk mengisi tanggal otomatis. Untuk rentang beberapa hari, seret dari tanggal pertama ke tanggal terakhir lalu lepaskan. Tahan kursor di tepi kanan atau kiri grid agar bulan berganti otomatis. Lepaskan pada tanggal tujuan dan periksa rentang sebelum menyimpan. Event **Implementation** dan **Support** memerlukan minimal satu detail pekerjaan. Admin bisa mengubah statusnya di detail tanggal menjadi **Done**, **Canceled**, atau **Resched**. Resched memindahkan event ke tanggal baru. Bila tanggalnya belum ada, pilih TBD dan event tetap di tanggal lama. Catatan status terlihat oleh semua pembaca Calendar. Flyway V17 menambahkan tipe ini tanpa mengubah event lama. Tanggal akhir event termasuk dalam rentang. Jadwal otomatis hanya bisa diubah melalui pengaturan.

Freeze tanggal kembar berlangsung pada 2 Februari dan pada tanggal n−1 sampai n untuk bulan Maret hingga Desember. Freeze akhir bulan berlangsung mulai tanggal 24 atau 19 Desember sampai tanggal 2 bulan berikutnya.

## Filter tampilan

Klik tombol mata pada jenis event untuk menyembunyikan atau menampilkannya di kalender dan detail tanggal. **Show all** menampilkan semua jenis kembali. Filter tersimpan di browser secara terpisah untuk guest dan setiap akun. Menyembunyikan hari libur tidak mengubah perhitungan WFH.

## Anggota WFH

Klik ikon **WFH groups** di sebelah **Add event**. Isi satu nama per baris untuk setiap grup A–D, lalu pilih **Save groups**. Nama ini terpisah dari akun DMS. Flyway V16 membuat tabel `wiki.dms_calendar_groups` untuk daftar tersebut.

Guest dan anggota login dapat mengeklik badge grup untuk melihat nama. Daftar terbaru berlaku juga pada tanggal lampau. Hanya Admin yang dapat mengubah daftar.

## Impor libur Indonesia untuk OCP tanpa internet

Dari root proyek di mesin dev dengan Node.js 22+ dan akses Google Calendar API, siapkan `GOOGLE_API_KEY` di environment proses ekspor. Untuk Bash, masukkan key tanpa menampilkannya di terminal.

```bash
read -rs -p 'Google API key ' GOOGLE_API_KEY
echo
GOOGLE_API_KEY="$GOOGLE_API_KEY" node scripts/holidays.mjs 2026 2027
unset GOOGLE_API_KEY
```

Tahun awal dan akhir inklusif, zona waktu Asia/Jakarta. Untuk satu tahun gunakan angka yang sama dua kali. Argumen ketiga opsional untuk lokasi output. Skrip menolak menimpa file dan menolak rentang dengan tahun kosong. File default contoh di atas adalah `holidays-2026-2027.json`. Hanya pindahkan JSON hasil ekspor ke lingkungan internal. Runtime tidak memerlukan key atau akses Google.

1. Tinjau nama dan tanggal. Kalender Google dapat memuat peringatan dan cuti bersama yang berbeda dari libur perusahaan. Hapus entri yang tidak berlaku dari file atau gunakan pengecualian di pengaturan.
2. Login sebagai Admin. Di **Calendar → Calendar settings → Import holidays**, pilih file. Periksa jumlah entri dan tahun yang akan diganti.
3. Klik **Confirm import**. Data langsung tersimpan dalam satu transaksi di `wiki.dms_calendar_holidays` (Flyway V21). Impor mengganti seluruh data libur untuk masing-masing tahun dalam file. Tahun lain, event manual, grup dan pengaturan jadwal tetap utuh. **Cancel** setelah konfirmasi tidak membatalkan impor. Gunakan **Save settings** secara terpisah untuk menyimpan perubahan periode atau pengecualian.
4. Jika ada tahun dalam periode yang belum tersedia, kalender tetap menampilkan event manual dan freeze. WFH dan libur hasil impor muncul setelah semua tahun terisi. Impor ulang bila ada revisi kalender.

Uji skrip tanpa key dengan `node --test scripts/holidays.test.mjs`.

## Asal implementasi

Tampilan mengadaptasi [calendar](https://github.com/widiar/calendar/tree/b3a5983674845254405436fb634f34d9e1177aa5) dengan komponen Vue DMS. Aturan kalender diport dari [calendar-be](https://github.com/widiar/calendar-be/tree/8fcff7ddf5f258df490c8480731dd05526a062c0). API internal DMS menggunakan JSON langsung, konfigurasi empat grup dalam satu operasi, serta tanggal akhir inklusif. Integrasi ini tidak menggantikan kontrak HTTP untuk klien Go lama.
