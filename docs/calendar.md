# Calendar WFH

Calendar ada tepat di atas Tools dan menggunakan sesi serta tema DMS. Guest bisa membaca semua jadwal termasuk judul dan waktu event. Semua anggota login bisa membuat, mengubah, dan menghapus event serta mengatur jadwal. Pengaturan hanya dapat dibaca anggota. Flyway V15 membuat tabel `wiki.dms_calendar_config` dan `wiki.dms_calendar_event`. Tidak perlu menjalankan service Go. Data lama dari service Go tidak disalin.

## Mulai

1. Siapkan `GOOGLE_API_KEY` di environment Spring Boot sebelum menjalankan aplikasi. Login dan buka **Calendar → Calendar settings**. Tentukan tanggal awal dan akhir periode, inklusif, serta tanggal WFH pertama untuk setiap grup 1–4. Gunakan hari kerja di dalam periode. Tidak ada jadwal contoh.
2. Pilih **Save settings**. Setelah tanggal awal setiap grup, WFH berulang setiap empat hari kerja. Sabtu dan Minggu dilewati. Saat **Count weekday holidays toward the rotation** aktif, hari libur pada hari kerja tetap dihitung tetapi WFH yang jatuh pada hari libur tidak ditampilkan. Saat nonaktif, hari libur menggeser giliran berikutnya.
3. Libur Indonesia diambil otomatis dari Google Calendar. Isi pengecualian di pengaturan, satu tanggal YYYY-MM-DD atau nama persis per baris. Pengecualian mengabaikan libur dalam rotasi. Event manual tetap tercatat.
4. Klik tanggal untuk melihat semua jadwal, membuat event, atau mengubah dan menghapus event manual. Event **Implementation** memerlukan jam mulai. Tanggal akhir event termasuk dalam rentang. Jadwal otomatis hanya bisa diubah melalui pengaturan.

Freeze tanggal kembar berlangsung pada 2 Februari dan pada tanggal n−1 sampai n untuk bulan Maret hingga Desember. Freeze akhir bulan berlangsung mulai tanggal 24 atau 19 Desember sampai tanggal 2 bulan berikutnya.

## Libur Indonesia dari Google

Aktifkan Google Calendar API untuk key server dan pastikan server dapat mengakses `https://www.googleapis.com`. Jangan taruh key di Vue atau Git. Setelah periode disimpan, saat kalender dibaca, server meminta libur untuk rentang itu tanpa mengirim event internal atau tanggal awal grup.

Hasil disimpan di memori selama satu jam. Perubahan periode memicu pengambilan baru. Jika Google gagal, aplikasi mencoba lagi saat kalender dibuka setelah satu menit. Bila ada hasil sebelumnya untuk periode yang sama, kalender tetap menampilkan jadwal dengan peringatan. Tanpa data libur yang cocok, WFH dan libur disembunyikan. Event manual dan freeze tetap tersedia. Cache direset saat aplikasi dimulai ulang.

## Asal implementasi

Tampilan mengadaptasi [calendar](https://github.com/widiar/calendar/tree/b3a5983674845254405436fb634f34d9e1177aa5) dengan komponen Vue DMS. Aturan kalender diport dari [calendar-be](https://github.com/widiar/calendar-be/tree/8fcff7ddf5f258df490c8480731dd05526a062c0). API internal DMS menggunakan JSON langsung, konfigurasi empat grup dalam satu operasi, serta tanggal akhir inklusif. Integrasi ini tidak menggantikan kontrak HTTP untuk klien Go lama.
