# WebSSH

Menu **Tools → WebSSH** (`#ssh`) hanya untuk role ADMIN. Server DMS yang membuka koneksi SSH, jadi host target harus terjangkau dari server DMS.

## Session

- Setiap admin punya daftar session sendiri: nama, host, port, username dan password. Admin lain tidak melihatnya.
- Toggle **Save password** di form session. Jika aktif, klik session langsung connect. Jika nonaktif, password tidak disimpan dan diminta setiap connect atau reconnect (`ssh user@host`).
- Password dienkripsi AES-GCM dengan `DMS_SSH_KEY`. Jika tidak diatur, dipakai `DMS_INFRA_KEY`, lalu `DMS_EXPORT_KEY`. Kunci berupa 32 byte Base64. Jangan ganti kunci setelah ada session tersimpan karena password lama tidak bisa dibuka lagi.
- Edit session dengan password kosong mempertahankan password lama. Mematikan **Save password** menghapus password yang tersimpan.

## Tampilan

- Ikon rumah di atas tab mengembalikan tampilan awal: daftar session di kiri dan halaman welcome di kanan. Tab yang terbuka tetap tersambung.
- Saat tab session aktif dan tersambung, sidebar kiri berubah menjadi file explorer SFTP milik koneksi itu. Explorer mulai di home directory user dan tidak mengikuti `cd` di terminal.
- Klik kanan di terminal menampilkan **Copy** (Ctrl+Insert) dan **Paste** (Shift+Insert). **Paste** dari menu hanya bisa di HTTPS atau `localhost` dan browser bisa meminta izin clipboard. Di HTTP biasa gunakan Shift+Insert.
- Explorer: upload, download, folder baru dan refresh. Seret file dari komputer ke daftar atau ke folder untuk upload (maks. 100 MB per file). Seret file atau folder ke folder lain, atau ke `../`, untuk memindahkannya. Di Chrome/Edge, seret file ke desktop untuk download.
- Geser tepi kanan sidebar untuk mengubah lebarnya (atau panah kiri/kanan saat tepi itu fokus). Lebar diingat per browser.
- Direktori aktif bisa diketik lalu Enter untuk langsung pindah. Path absolut, relatif, `..` dan `~` diterima. Esc membatalkan.
- **Name**, **Size** dan **Modified** mengurutkan daftar; klik lagi untuk membalik arah. Folder selalu di atas. Geser garis di antara judul kolom untuk mengubah lebarnya; lebar diingat per browser. Jika sidebar sempit, **Modified** terpotong lebih dulu; waktu lengkap (zona waktu browser) muncul saat kursor di atasnya.
- **Search this folder** menyaring nama di folder yang sedang tampil saja, tanpa subfolder. Mengetik saat daftar file fokus langsung mengisi kolom ini; Esc mengosongkannya.
- Klik kanan file atau folder: **Copy**, **Cut**, **Download** (file saja), **Delete**. Klik kanan tempat kosong: **Paste**, **Upload**, **New folder**.
- **Copy**, **Cut**, **Paste** dan **Delete** untuk file atau folder terpilih (juga Ctrl+C, Ctrl+X, Ctrl+V dan Del saat fokus di daftar file). Paste menaruh item di folder yang sedang tampil. Copy ke folder yang sudah punya nama sama memberi nama `nama copy.ext`. Copy berjalan lewat server DMS karena SFTP tidak punya perintah copy; folder besar butuh waktu. Symlink disalin sebagai symlink. Delete folder menghapus seluruh isinya dan tidak bisa dibatalkan.
- Double-click file sampai 2 MB membuka editor teks sebagai tab di samping tab terminal. File lebih besar di-download. File biner atau bukan UTF-8 tidak dibuka di editor dan bisa di-download. Simpan dengan **Save** atau Ctrl+S; isi file ditimpa langsung tanpa cek perubahan di server. BOM, CRLF/LF dan newline terakhir dipertahankan. Tanda • di tab berarti ada perubahan belum disimpan; menutup tab, pindah menu atau menutup browser meminta konfirmasi. File milik root tidak bisa disimpan (tanpa sudo).
- Save dan upload sampai 2 MB diterima utuh oleh server sebelum file ditulis, jadi browser yang ditutup di tengah save tidak merusak file lama. Upload lebih besar ditulis sambil diterima; jika terputus, file di server bisa terpotong.
- Upload ke folder yang sedang tampil meminta konfirmasi sebelum menimpa file dengan nama sama.
- Semua koneksi diputus saat admin keluar dari menu WebSSH, menutup tab browser, atau logout.

## Host key

Fingerprint server disimpan saat koneksi pertama (trust on first use) dan berlaku untuk semua admin. Jika host key berubah, koneksi ditolak dan fingerprint baru ditampilkan. Pilih **Trust new key and reconnect** hanya setelah memastikan server memang diinstal ulang atau kuncinya diganti.

## Dari kartu Infrastructure

Kartu Infrastructure dengan port 22 menampilkan **Open SSH** untuk admin. Tombol ini membuka WebSSH dan langsung tersambung memakai username dan password dari kartu. Koneksi ini tidak disimpan sebagai session.

## Batas sumber daya

- `dms.ssh.max-connections` di `application-local.yaml` (default 20 jika tidak diatur) membatasi total koneksi SSH terbuka di satu instance/pod DMS, gabungan semua admin, bukan per user. Koneksi berikutnya ditolak dengan pesan di terminal. Bisa ditimpa lewat env `DMS_SSH_MAXCONNECTIONS` tanpa build ulang.
- Browser mengirim ping tiap 30 detik. Socket yang diam 2 menit (tab mati atau jaringan putus) ditutup beserta koneksi SSH-nya.
- Server target yang tidak menjawab 4 keepalive SSH berturut-turut (sekitar 2 menit) diputus.
- Output terminal yang belum terkirim ke browser dibatasi 1 MB per tab; jika browser macet, tab itu diputus agar heap tidak membengkak.
