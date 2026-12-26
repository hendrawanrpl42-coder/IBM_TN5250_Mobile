<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png" width="108" height="108" alt="IBM TN5250 Mobile Icon" />
</p>

<h1 align="center">IBM TN5250 Mobile</h1>

<p align="center">
  Klien terminal <strong>IBM i / AS/400 (TN5250)</strong> native Android berbasis Kotlin & Jetpack Compose dengan koneksi langsung TCP/TLS, multi-tab sesi aktif, dan kontrol kursor presisi langsung di layar.
</p>

<p align="center">
  <a href="https://github.com/hendrawanrpl42-coder/IBM_TN5250_Android/actions/workflows/build-apk.yml">
    <img src="https://github.com/hendrawanrpl42-coder/IBM_TN5250_Android/actions/workflows/build-apk.yml/badge.svg" alt="Build Android APK" />
  </a>
  <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024%2B)-00E676?logo=android&logoColor=white" alt="Android 7.0+" />
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin & Jetpack Compose" />
  <img src="https://img.shields.io/badge/Protocol-TN5250%20TCP%2FTLS-00B8D4" alt="TN5250 TCP/TLS" />
  <img src="https://img.shields.io/badge/Akses-100%25%20Gratis%20%26%20Full%20Access-2ECC71" alt="100% Gratis & Full Access" />
  <img src="https://img.shields.io/badge/License-MIT-blue" alt="MIT License" />
</p>

---

## 100% Gratis & Akses Penuh untuk Android

**IBM TN5250 Mobile** dibagikan **sepenuhnya gratis dan *full access*** untuk seluruh pengguna HP maupun tablet Android (Android 7.0 / API 24 ke atas):

- **Gratis Selamanya** — tidak ada biaya lisensi, langganan, maupun fitur berbayar tersembunyi.
- **Tanpa Iklan & Tanpa Batas** — bebas iklan, bebas watermark, dan bebas menambah profil host serta membuka tab sesi sebanyak yang dibutuhkan perangkat Anda.
- **Akses Penuh ke Semua Fitur** — koneksi langsung **TCP (23)** & **TLS/SSL (992)**, multi-tab sesi aktif, ukuran layar **24×80** dan **27×132**, code page **CP037 / CP500**, tombol fungsi **F1–F24**, klik koordinat langsung ke posisi kursor, dan **Log Protokol** semuanya langsung terbuka tanpa perlu aktivasi.
- **Tanpa Akun & Privasi Terjaga** — tidak perlu login, tidak memakai layanan cloud pihak ketiga, dan seluruh konfigurasi host tersimpan aman di perangkat lokal Anda.

---

## Unduh APK (Siap Pakai)

Aplikasi dibangun otomatis oleh **GitHub Actions** setiap kali ada pembaruan kode.

- **Unduh Langsung APK Terbaru:**  
  [`IBM-TN5250-Mobile-v1.0.apk`](https://github.com/hendrawanrpl42-coder/IBM_TN5250_Android/releases/latest/download/IBM-TN5250-Mobile-v1.0.apk)
- **Halaman Releases:**  
  [github.com/hendrawanrpl42-coder/IBM_TN5250_Android/releases/latest](https://github.com/hendrawanrpl42-coder/IBM_TN5250_Android/releases/latest)
- **Alternatif (Actions Artifact):**  
  [github.com/hendrawanrpl42-coder/IBM_TN5250_Android/actions](https://github.com/hendrawanrpl42-coder/IBM_TN5250_Android/actions) → pilih workflow **Build Android APK** terbaru (centang hijau) → unduh `ibm-tn5250-mobile-apk`.

> **Catatan:** Pastikan visibilitas repository diatur ke **Public** agar link unduhan langsung di halaman **Releases** dapat dibuka oleh siapa saja tanpa perlu login GitHub.

### Cara Instal di HP / Tablet Android
1. Unduh file **`IBM-TN5250-Mobile-v1.0.apk`** dari link di atas.
2. Buka file APK dari notifikasi browser atau File Manager.
3. Jika muncul izin **Instal aplikasi dari sumber tidak dikenal**, aktifkan untuk browser/File Manager Anda.
4. Tekan **Instal** → buka **IBM TN5250 Mobile**.

---

## Tampilan Aplikasi

| Daftar Host & Sesi Aktif | Terminal TN5250 Multi-Tab & Enter Permanen |
| :---: | :---: |
| ![Tampilan Daftar Host IBM TN5250 Mobile](docs/screenshots/preview_hosts.jpg) | ![Tampilan Terminal IBM TN5250 Mobile](docs/screenshots/preview_terminal.jpg) |

*Gambar di atas merupakan pratinjau antarmuka **IBM TN5250 Mobile** (daftar host dengan bar lanjutkan sesi aktif & layar terminal hijau fosfor kontras tinggi multi-tab). Anda juga dapat mengganti file gambar di folder `docs/screenshots/` dengan tangkapan layar terbaru dari perangkat Anda kapan saja.*

---

## Fitur Utama

- **Koneksi TN5250 Asli (Real TCP/TLS Socket):** Terhubung langsung ke server IBM i / AS/400 tanpa proxy, mendukung **Plain TCP (port 23)** maupun **TLS/SSL (port 992)** termasuk opsi *Trust Self-Signed Certificate*.
- **Multi-Tab Sesi Langsung:** Buka beberapa sesi IBM i secara bersamaan dalam tab terpisah. Kembali ke menu **Hosts** hanya meminimalkan sesi — **koneksi tidak terputus** dan dapat dilanjutkan lewat bar sesi aktif.
- **Klik Koordinat & Edit Langsung di Posisi Kursor:** Ketuk posisi mana pun di dalam kolom input (misalnya karakter ke-20 dari kolom 50 karakter) dan langsung ketik tanpa perlu mengisi spasi manual dari awal. Ketuk di luar kolom input akan memindahkan kursor visual tanpa memaksa fokus input.
- **Keypad Multi-Baris Tanpa Geser & Enter Permanen:** Seluruh tombol (**Tab, Panah ▲/▼, PgUp, PgDn, Clear, Reset, Help, ClrScr, SysRq, Attn, Enter**, dan **F1–F24**) tampil sekaligus tanpa perlu geser kanan-kiri (2 baris di tablet, 4 baris di HP), lengkap dengan saklar mode **`F1-12 ⇄ / F13-24 ⇄`** dan tombol **Enter** permanen.
- **Edit Lengkap (Copy / Cut / Paste / Undo / Redo / INS-OVR / Blok):** Salin, potong, tempel tepat di posisi kursor aktif, riwayat **Undo/Redo**, saklar mode **INSERT / OVERWRITE (`INS`/`OVR`)**, dan mode **Blok** (`SelectionContainer` untuk drag-select & tombol *Salin Layar* aman tanpa membocorkan password).
- **Keyboard Eksternal & Mode Layar Penuh (`HIDE` / `VIEW`):** Mendukung langsung keyboard Bluetooth/USB (`F1–F12`, `Shift+F1–F12` = `F13–F24`, `PgUp/PgDn`, `Esc`, `Tab/Shift+Tab`, panah, `Ctrl+Z/Y`, `Ctrl+Shift+C`, `Insert`, `Alt+K/S/C/V`). Tekan **`HIDE`** di bar atas untuk menyembunyikan seluruh panel bawah termasuk koordinat kursor agar layar terminal tampil 100% penuh.
- **Mode Opsional SEU Block Guide (`SEU: ON / OFF`):** Saat membuka kode di SEU (RPGLE free/fixed, CL/CLLE, COBOL/SQL), aktifkan tombol **`SEU`** di bar atas untuk menampilkan garis vertikal berwarna (*nesting guides*), sorotan pasangan saat baris diketuk (`IF / ELSEIF / ELSE / ENDIF`, `DOW / DOU / FOR / ENDDO`, `SELECT / WHEN / ENDSL`, `MONITOR / ON-ERROR / ENDMON`, `BEGSR / ENDSR`, `DCL-PROC / END-PROC`), serta *cache* lintas halaman `PgUp/PgDn`. Default **OFF** agar tampilan terminal biasa tetap bersih.
- **Stabilitas Sesi & SysReq/Attn RFC 1205:** Dilengkapi TCP `keepAlive`, `tcpNoDelay`, negosiasi `TIMING-MARK`, heartbeat `IAC NOP` tiap 25 detik, watchdog auto-unlock jika status `X WAIT` macet, serta paket GDS 10-byte `SRQ`/`ATN` standar RFC 1205 untuk **SysReq** dan **Attn**.
- **Profil Host Tersimpan Lokal:** Tambah, edit, dan hapus profil koneksi (Host/IP, Port, TLS, Device Name, Default User, ukuran layar `24×80` / `27×132`, code page `CP037` / `CP500`).
- **Tersedia Default Publik untuk Uji Coba:** Sudah dilengkapi contoh profil **PUB400.COM (TLS 992)** dan **PUB400.COM (Plain 23)**.
- **Log Protokol Built-in:** Ikon debug membuka log negosiasi Telnet/TN5250 real-time untuk mempermudah troubleshooting.
- **Ringan & Tanpa Pelacakan:** Tidak menggunakan layanan AI cloud, Firebase, atau analitik pihak ketiga.

---

## Cara Pakai

### 1. Menambah & Menghubungkan Host
1. Buka aplikasi **IBM TN5250 Mobile**.
2. Untuk uji cepat, ketuk profil **PUB400.COM (TLS)** (port `992`).
3. Untuk server internal/kantor Anda, tekan tombol **`+`** di kanan bawah lalu isi:
   - **Nama Profil** (bebas, contoh: `PROD AS400`)
   - **Host / IP** (contoh: `192.168.1.10` atau `pub400.com`)
   - **Port** (`23` untuk Plain TCP atau `992` untuk TLS/SSL)
   - **Aktifkan TLS/SSL** & opsi **Trust Self-Signed Cert** jika server memakai sertifikat internal
   - **DEVNAME** (opsional), **User ID** (opsional), **Ukuran Layar** (`24×80` atau `27×132`), dan **Code Page** (`CP037` / `CP500`)
4. Tekan **Simpan**, lalu ketuk profil atau tombol **Konek**.

### 2. Multi-Tab & Meminimalkan Sesi
- Tekan tombol **`+`** di bar tab bagian atas terminal untuk membuka tab sesi tambahan.
- Tekan **panah kembali** atau tombol *Back* Android untuk kembali ke daftar Host — sesi tetap berjalan di latar belakang.
- Ketuk bar sesi aktif di bagian bawah layar Hosts untuk langsung kembali ke sesi tersebut.
- Tekan ikon **`×`** pada tab jika memang ingin memutus koneksi sesi tersebut.

### 3. Input Langsung di Posisi Kursor
- Ketuk karakter ke-*N* di dalam field input hijau (misalnya di tengah kolom isian 50 karakter).
- Aplikasi otomatis menempatkan kursor teks tepat di karakter ke-*N* (dengan padding spasi yang presisi tanpa menandai field berubah sebelum Anda mengetik).
- Bar status menampilkan posisi kursor aktif dalam format `K<posisi>/<panjang>`.
- Tekan **Enter** (tombol hijau tetap di kanan bawah) untuk mengirim data ke server IBM i.

### 4. Mode Opsional SEU Block Guide
- Saat membuka source code di **SEU**, ketuk tombol **`SEU`** di bar atas untuk mengubah status menjadi **`SEU: ON`**.
- Ketuk baris `IF`, `ELSE`, `ENDIF`, `DOW`, `SELECT`, `MONITOR`, `BEGSR`, atau `DCL-PROC` untuk menyorot seluruh pasangan blok dan menampilkan ringkasan nomor baris (`0003.00 ↔ 0013.00`).
- Garis blok tetap terhubung lintas halaman selama Anda menggulir `PgUp/PgDn` pada member yang sama. Ketuk **`SEU: ON`** lagi kapan saja untuk mematikannya.

### 5. Keyboard Eksternal, Edit & Mode `HIDE` / `VIEW`
- Tekan **`HIDE`** di bar atas (atau **`Alt+K`**) untuk menyembunyikan seluruh panel bawah (termasuk baris koordinat, input, dan keypad) sehingga layar terminal penuh — pengetikan lewat keyboard Bluetooth/USB tetap berjalan normal. Tekan **`VIEW`** untuk memunculkan kembali.
- Bar edit di bawah menyediakan tombol satu-ketuk **`Copy`**, **`Cut`**, **`Paste`**, **`Undo`**, **`Redo`**, **`INS`/`OVR`**, dan **`Blok`** (mode seleksi layar bebas + *Salin Layar*).
- Pintasan keyboard eksternal: `F1–F12`, `Shift+F1–F12` (`F13–F24`), `PgUp/PgDn`, `Tab/Shift+Tab`, `Esc` (`Reset`/`Attn`), `Shift+Esc` (`SysReq`), `Ctrl+Z` (`Undo`), `Ctrl+Y`/`Ctrl+Shift+Z` (`Redo`), `Ctrl+Shift+C` (salin seluruh layar), `Insert` (`INS`/`OVR`), `Alt+S` (`SEU`), `Alt+C` (`Blok`), `Alt+V` (`Paste`).

### 6. Troubleshooting Koneksi
- Ketuk ikon **Log Protokol** di kanan atas layar terminal untuk melihat status negosiasi Telnet (`DO/WILL`, `TERMINAL-TYPE`, `EOR`, `BINARY`, `TIMING-MARK`), pengiriman `SYSREQ`/`ATTN`, dan pesan error socket.

---

## Arsitektur & Penjelasan Pembuatan Fungsi

Seluruh aplikasi ditulis menggunakan **100% Kotlin**, **Jetpack Compose (Material 3)**, dan **Kotlin Coroutines**, tanpa pustaka emulator eksternal.

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Entry point edge-to-edge & root Compose host
├── data/
│   ├── AcsModels.kt                 # Model data ConnectionProfile
│   └── ProfileStorage.kt            # Penyimpanan profil host lokal (SharedPreferences + JSON)
├── tn5250/
│   ├── EbcdicCodec.kt               # Konversi dua arah EBCDIC ↔ Unicode (CP037 & CP500)
│   ├── Tn5250ScreenBuffer.kt        # Buffer grid 24×80 / 27×132, atribut warna, field input & kursor
│   ├── Tn5250DataStreamParser.kt    # Parser GDS header, opcode WTD/WEC/Clear Unit & Query Reply
│   └── Tn5250Client.kt              # Engine socket TCP/TLS, negosiasi Telnet, heartbeat & AID sender
└── ui/
    ├── main/
    │   └── MainScreen.kt            # Navigasi Hosts ↔ Terminal + bar resume sesi aktif
    ├── profiles/
    │   ├── ProfilesScreen.kt        # Halaman daftar host, tombol konek, edit, hapus & footer copyright
    │   └── ProfileEditorDialog.kt   # Dialog form tambah/ubah profil koneksi
    ├── terminal/
    │   ├── SeuBlockGuide.kt         # Parser & cache opsional garis blok SEU (RPGLE/CL/COBOL)
    │   ├── TerminalHardwareKeyHandler.kt # Mapping keyboard Bluetooth/USB & ekstraksi teks salin aman
    │   ├── TerminalSessionManager.kt # ViewModel penyimpan banyak sesi Tn5250Client aktif (multi-tab)
    │   └── TerminalScreen.kt        # Renderer terminal fosfor hijau, bar edit, SEU overlay & keypad multi-baris
    └── theme/
        ├── Color.kt                 # Palet warna terminal & Material 3
        ├── Theme.kt                 # Konfigurasi MaterialTheme
        └── Type.kt                  # Tipografi aplikasi
```

### Rincian Fungsi Inti
| Modul | Fungsi Utama yang Dibangun |
| :--- | :--- |
| **`EbcdicCodec`** | Memetakan 256 byte tabel karakter EBCDIC **CP037** dan varian **CP500** ke karakter Unicode agar teks IBM i dan input pengguna terbaca akurat. |
| **`Tn5250ScreenBuffer`** | Mengelola buffer karakter & atribut (warna, *reverse image*, *underline*, *non-display*), daftar `Tn5250Field`, pencarian field di koordinat layar (`fieldAtLinearPos`), padding spasi saat ketuk tengah field (`padFieldForCaret`), serta snapshot state immutable ke Compose UI. |
| **`Tn5250DataStreamParser`** | Membaca frame GDS (*General Data Stream*) TN5250E, memproses perintah `Clear Unit`, `Clear Unit Alternate`, `Write To Display (WTD)`, `Write Error Code (WEC)`, dan membalas `WSF Query Reply` (`IBM-3179-2` untuk 24×80 / `IBM-3477-FC` untuk 27×132). |
| **`Tn5250Client`** | Menangani siklus socket TCP/TLS dengan `BufferedOutputStream`, negosiasi opsi Telnet (`BINARY`, `EOR`, `TERMINAL-TYPE`, `NEW-ENVIRON`, `TIMING-MARK`), pengiriman `IAC NOP` keep-alive tiap 25 detik, watchdog pelepasan `X WAIT`, `tapCell(row, col)`, `updateField(id, text, caretOffset)`, serta pengiriman tombol AID (`Enter`, `F1–F24`, `PgUp/PgDn`, dll.). |
| **`TerminalSessionManager`** | Mempertahankan referensi `Tn5250Client` dalam `ViewModel` sehingga seluruh sesi tab tetap hidup saat pengguna berpindah tab atau kembali ke menu Hosts. |
| **`TerminalScreen`** | Merender setiap baris layar dengan warna eksplisit hijau fosfor & memoization per baris (`remember`), memetakan koordinat sentuhan ke `(row, col)` melalui `TextLayoutResult.getOffsetForPosition`, menyinkronkan `BasicTextField` berbasis `TextFieldValue` ke posisi kursor 5250, merender overlay **SEU Block Guide** saat aktif, dan menampilkan keypad multi-baris tanpa geser dengan saklar `F1-12 ⇄ / F13-24 ⇄` serta **Enter** permanen. |
| **`SeuBlockGuide`** | Menganalisis struktur blok kode RPGLE (free & fixed), CL/CLLE, dan COBOL/SQL di sisi Android lengkap dengan *cache* berbasis nomor urut 6 digit SEU agar pasangan `IF/ELSE/ENDIF` tetap tersambung lintas halaman. |
| **`TerminalHardwareKeyHandler`** | Memetakan tombol keyboard fisik Bluetooth/USB (`F1–F24`, `PgUp/PgDn`, `Esc`, `Tab`, panah, `Ctrl+Z/Y`, `Insert`, `Alt+K/S/C/V`) dan menyalin teks layar dengan menyamarkan kolom password. |
| **`ProfileStorage`** | Menyimpan dan memuat daftar host dalam format `JSONArray` ke `SharedPreferences` perangkat tanpa perlu database server atau login cloud. |

### Alur Kerja Protokol TN5250
```text
Android Client (Tn5250Client)                IBM i / AS/400 Host
  │                                                  │
  ├── TCP / TLS Connect (Port 23 / 992) ────────────►│
  ├── Telnet Negotiate (TTYPE, EOR, BINARY, ENV) ───►│
  ├── WSF Query Reply (IBM-3179-2 / IBM-3477-FC) ───►│
  │◄── GDS Data Stream (WTD / Clear Unit / EBCDIC) ──┤
  │    └─ Parse → EbcdicCodec → Tn5250ScreenBuffer   │
  │       └─ Compose UI (TerminalScreen)             │
  ├── User Tap (row, col) → Caret di offset exact    │
  ├── AID Key + Modified Fields (EBCDIC + EOR) ─────►│
  └── Heartbeat IAC NOP (tiap 25s) ─────────────────►│
```

---

## Build dari Source Code (Opsional)

### Prasyarat
- **JDK 21** (Temurin / OpenJDK)
- **Android SDK** (`platforms;android-37.0`, `build-tools;37.0.0`, `platform-tools`)
- **Gradle 9.3.1** (tersedia melalui `./gradlew`)

### Langkah Build Lokal
```bash
git clone https://github.com/hendrawanrpl42-coder/IBM_TN5250_Android.git
cd IBM_TN5250_Android
chmod +x gradlew
touch .env
./gradlew :app:assembleDebug
```
Output APK akan tersedia di:
```text
app/build/outputs/apk/debug/app-debug.apk
```

### Build Otomatis via GitHub Actions
File `.github/workflows/build-apk.yml` secara otomatis:
1. Menyiapkan JDK 21, Android SDK 37.0, dan Gradle 9.3.1.
2. Membuat keystore debug sementara di runner CI (tidak menyimpan kunci privat di repo).
3. Menjalankan `:app:assembleDebug` dan menamai output menjadi `IBM-TN5250-Mobile-v1.0.apk`.
4. Mengunggah APK ke **Actions Artifacts** sekaligus mempublikasikannya otomatis ke **GitHub Releases (`latest`)**.

---

## Hak Cipta & Lisensi

**Copyright © 2027 Hendrawan**

Proyek ini dirilis dengan lisensi **MIT** — lihat file [`LICENSE`](LICENSE) untuk detail lengkap.  
*IBM, IBM i, dan AS/400 adalah merek dagang milik International Business Machines Corporation. Aplikasi ini merupakan klien TN5250 independen dan tidak berafiliasi dengan IBM.*
