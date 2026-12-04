# 🕋 MuslimMajistir — Development & AI Prompting Guidelines

Dokumen ini berisi dokumentasi status pengembangan, arsitektur project, serta aturan konversi/coding untuk seluruh anggota tim dan AI assistant (LLM).

---

## 📌 Project Overview & Current Progress

- **Nama Aplikasi**: Muslim Majistir
- **Platform**: Native Android (Kotlin & XML Layout)
- **Base Architecture**: Package-by-Feature (Clean MVVM approach)
- **Root Package**: `com.example.muslimmajistir`
- **Color Palette Theme**: Material 3 Emerald Green (`#0F6E43`), Dark Forest (`#08472B`), & Warm Gold (`#D4AF37`)

### Fitur yang Sudah Selesai (Completed):
1. **Navigasi Utama (`ui/main/`)**:
    - `MainActivity.kt` & `activity_main.xml` menggunakan `BottomNavigationView` + `FragmentContainerView` (4 tab menu).
    - Dynamic item color state (`bottom_nav_color.xml`).
2. **Jadwal Sholat (`ui/prayer/`)**:
    - `PrayerFragment.kt`, `fragment_prayer.xml`, `item_prayer_time.xml`.
    - `PrayerAdapter.kt` & `PrayerItem.kt`.
    - Live Countdown timer sholat berikutnya.
    - Material Alert Dialog 4 opsi notifikasi (*Alarm*, *Notifikasi*, *Tanpa Suara*, *Nonaktif*).
3. **Kalender Hijriah (`ui/calendar/`)**:
    - `CalendarFragment.kt`, `fragment_calendar.xml`, `item_calendar_day.xml`, `item_islamic_event.xml`.
    - `CalendarDayAdapter.kt`, `IslamicEventAdapter.kt`, & `HijriCalendarModel.kt`.
    - Grid 7-kolom kalender bulanan, penanda *Hari Ini*, penanda *Hari Besar Islam*, serta selector pergantian bulan.
4. **Kompas Kiblat (`ui/compass/`)**:
    - `CompassFragment.kt`, `fragment_compass.xml`.
    - `CompassSensorHelper.kt` (integrasi `Sensor.TYPE_ACCELEROMETER` + `Sensor.TYPE_MAGNETIC_FIELD`).
    - Perhitungan sudut azimut Kiblat Ka'bah (Lintang: 21.4225, Bujur: 39.8262).
    - Animasi rotasi dial & jarum emas Kiblat, status kalibrasi, serta tombol simulasi putaran.

---

## 📋 Fitur Selanjutnya yang Perlu Dikerjakan (Next Tasks)

Silakan ambil tugas berikut di *branch feature* masing-masing:
1. `feature/maps-background`:
    - Implementasi `MapBackgroundFragment.kt` & `fragment_map_background.xml` (WebView / Google Maps API berpola Gaussian Blur overlay).
2. `feature/api-integration`:
    - Konfigurasi `data/api/ApiService.kt` & `ApiConfig.kt` menggunakan Retrofit untuk mengambil data Jadwal Sholat & Kalender Hijriah riil.
3. `feature/location-gps`:
    - Implementasi `utils/LocationHelper.kt` menggunakan `FusedLocationProviderClient` untuk membaca GPS otomatis.
4. `feature/notification-service`:
    - Implementasi `utils/AdhanNotificationHelper.kt` & `receiver/AdhanBroadcastReceiver.kt` (WorkManager / AlarmManager) untuk membunyikan suara Adzan sesuai opsi dialog user.

---

## ⚠️ Aturan Coding & Konversi XML (Strict Rules for AI & Team)

Saat meminta AI/LLM mengkonversi layout (seperti HTML/Tailwind ke XML) atau membuat logika Kotlin baru, sertakan aturan wajib ini untuk mencegah error kompilasi Gradle:

### 1. Tag & Atribut Layout XML
- ❌ **JANGAN** gunakan `app:layout_bottomToBottomOf` (Typo).
  ✅ **GUNAKAN**: `app:layout_constraintBottom_toBottomOf="parent"`.
- ❌ **JANGAN** gunakan `android:gravity="baseline"` pada LinearLayout (Nilai ini tidak valid di LinearLayout gravity).
  ✅ **GUNAKAN**: `android:gravity="center_vertical"` atau `android:gravity="bottom"`.
- ❌ **JANGAN** menyisipkan spasi, enter, atau karakter sebelum `<?xml version="1.0" encoding="utf-8"?>` di baris 1 (Penyebab error `Content is not allowed in prolog`).

### 2. View Binding & Rebuild
- Selalu gunakan **View Binding** di Fragment/Adapter:
    - Layout `item_calendar_day.xml` ➔ `ItemCalendarDayBinding`
    - Layout `item_islamic_event.xml` ➔ `ItemIslamicEventBinding`
    - Layout `fragment_compass.xml` ➔ `FragmentCompassBinding`
- jika muncul error merah *Unresolved reference Binding* setelah membuat XML baru, jalankan **Build > Rebuild Project** di Android Studio untuk mengenerate class binding.

### 3. Resource Drawable System
- ❌ **JANGAN** memanggil `android.R.drawable.ic_menu_night` (Tidak terdaftar di Android SDK).
  ✅ **GUNAKAN**: Vector Asset custom di `res/drawable/` atau ikon bawaan yang valid seperti `android.R.drawable.ic_menu_agenda`, `ic_menu_today`, atau `ic_menu_recent_history`.

---

## 🎨 Color Palette Reference

Gunakan variabel warna berikut yang sudah terdaftar di `res/values/colors.xml`:

| Nama Color Resource | Hex Code | Penggunaan UI |
| :--- | :--- | :--- |
| `@color/primary_emerald` | `#0F6E43` | Warna brand utama, tombol utama, tab aktif |
| `@color/primary_forest_dark` | `#08472B` | Status bar, teks penekanan |
| `@color/primary_container_light` | `#D8F3E3` | Card aktif, sorotan "Hari Ini" |
| `@color/secondary_gold` | `#D4AF37` | Aksesori, jarum kompas, penanda hari besar |
| `@color/secondary_container_light` | `#FDF3D0` | Badge status kiblat, card info sekunder |
| `@color/bg_light` | `#F4F9F5` | Background layar utama |
| `@color/surface_light` | `#FFFFFF` | Card background, bottom navigation bar |
| `@color/text_primary_light` | `#10241A` | Teks judul utama |
| `@color/text_secondary_light` | `#526B5E` | Teks subtitle & deskripsi |

---

## 💡 Petunjuk Penggunaan untuk AI / LLM Prompting

Jika ingin meminta bantuan AI untuk mengerjakan fitur baru, gunakan template prompt berikut:

> *"Saya sedang mengerjakan project Android Kotlin 'Muslim Majistir' dengan arsitektur package `com.example.muslimmajistir`. Tolong buatkan [nama fitur] dengan membaca pedoman di `DEVELOPMENT.md`. Gunakan ViewBinding, patuhi aturan `app:layout_constraintBottom_toBottomOf`, `android:gravity`, serta gunakan palette warna yang sudah terdaftar di `colors.xml`."*