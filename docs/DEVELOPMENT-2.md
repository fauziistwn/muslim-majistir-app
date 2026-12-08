# Dokumentasi & Status Progress Project "Muslim Majistir"

**Aplikasi Android Utility Keagamaan Berbasis Kotlin & MVVM**  
**Tech Stack:** Native Android (Kotlin), MVVM Architecture, Retrofit2, Gson, Material 3, FusedLocationProvider (GPS), AlarmManager, Leaflet JS / OsmDroid.

---

## 1. Summary Progress Pengerjaan

### A. Arsitektur & Struktur Package
* **Pola Arsitektur:** Clean MVVM (*Model-View-ViewModel*) dengan pendekatan *package-by-feature*.
* **Pembersihan Package Model:** Seluruh data model API disepakati berada di bawah package `com.example.muslimmajistir.data.model` untuk mencegah error *unresolved reference* dan bentrok antar sub-folder.

### B. Fitur 1: Jadwal Sholat & Notifikasi Adzan (`ui/prayer`)
* **API Integration:** Aladhan API (`api.aladhan.com/v1/`) menggunakan **`method = 20`** (Metode Resmi Kementerian Agama RI / Kemenag).
* **Detail Waktu:** Menampilkan 7 waktu lengkap sesuai standar UI Indonesia: **Imsak, Subuh, Terbit, Dzuhur, Ashar, Maghrib, dan Isya**.
* **Dinamis Lokasi & Zona Waktu:**
    * Koordinat diambil langsung via GPS pengguna (fallback: Bandung, Jawa Barat).
    * Deteksi zona waktu sistem HP secara dinamis (**WIB**, **WITA**, atau **WIT**) pada *Hero Card* dan *Countdown Timer*.
* **Background Alarm Service:**
    * Pengaturan notifikasi per waktu sholat (Sound/Alarm, Notification Only, Silent, Off) tersimpan secara permanen menggunakan `PreferenceManager`.
    * Penjadwalan *Exact Alarm* menggunakan `AlarmManager` + `AdhanBroadcastReceiver` dan `BootReceiver` (tetap aktif meski HP di-*restart*).

### C. Fitur 2: Kalender Hijriah & Event (`ui/calendar`)
* Fitur kalender 1 bulan berbasis Aladhan API lengkap dengan daftarnya hari libur/event keagamaan.
* Dilengkapi *memory caching* dan *cancellation token* pada pembatalan *request* jaringan saat Fragment di-*destroy* untuk mencegah *memory leak* dan UI lag.

### D. Fitur 3: Kompas Kiblat (`ui/compass`)
* Menggunakan sensor `Rotation Vector` dan kalkulasi deviasi magnetik bumi (*geomagnetic declination*).
* **Custom Vector Dial:** Jarum penunjuk kiblat kustom (`ic_qibla_pointer.xml`) yang dilengkapi ikon Ka'bah presisi dan efek *gold glow aura*.
* **2 Live Info Cards:**
    1. *Jarak Ka'bah:* Menhitung jarak lurus posisi GPS pengguna ke Ka mekkah (km) secara presisi menggunakan formula posisi geografis bumi.
    2. *Sholat Berikutnya:* Menampilkan jadwal sholat terdekat beserta zona waktu aktif setempat (**WIB/WITA/WIT**).

### E. Fitur 4: Peta Background / Lokasi (`ui/map`)
* Menampilkan peta interaktif titik lokasi pengguna menggunakan Leaflet JS di WebView / OsmDroid dengan fitur *toggle blur overlay*.

---

## 2. Prompt Lanjutan Project (Untuk Anggota Kelompok / AI Agent)

> **Petunjuk:** Salin teks di dalam *block* berikut saat memberikan tugas ke anggota kelompok atau ke AI Assistant untuk melanjutkan pengerjaan project.

```text
Halo! Kamu sedang melanjutkan pengkodean project aplikasi Android "Muslim Majistir" (Kotlin, MVVM, Material 3).

Status Project Saat Ini:
1. Jadwal sholat sudah menggunakan metode Kemenag RI (method=20), mendukung GPS real-time, 7 waktu sholat (Imsak s/d Isya), dan zona waktu dinamis (WIB/WITA/WIT).
2. Sistem Alarm & BroadcastReceiver waktu sholat sudah dikonfigurasi di AndroidManifest dan AdhanNotificationHelper.
3. Kompas Kiblat sudah memiliki 2 Card utama (Jarak ke Ka'bah dalam KM & Jadwal Sholat Berikutnya dengan zona waktu dinamis).
4. Semua data model terpusat di package `com.example.muslimmajistir.data.model`.

Tugas Selanjutnya yang Perlu Dikerjakan:
1. Pastikan pengujian integrasi alarm adzan di latar belakang (Background Process) berjalan lancar di berbagai versi Android (Android 12+ butuh izin SCHEDULE_EXACT_ALARM).
2. [Tuliskan tugas spesifik anggota di sini, misal: Menambahkan fitur Doa Harian / Refactoring ViewModel / Menambahkan fitur pencarian Masjid terdekat di Peta].

Mohon ikuti aturan pengerjaan dan arsitektur yang sudah ditetapkan di docs.md.