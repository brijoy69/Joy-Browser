JOY BROWSER

Application Design Document (ADD)

Version: 1.0 — Final Concept
Product: Brijoy Software
Platform: Android
Package ID: "com.brijoy.browser"
Primary Language: Rust
UI Framework: Dioxus
Browser Engine: Android System WebView
Search Engine: Google Search
Design System: Minimal Android Flat Design · Pastel Bento Grid · Golden Ratio

---

1. PRODUCT OVERVIEW

1.1 Product Vision

Joy Browser adalah aplikasi browser Android yang dirancang untuk memberikan pengalaman browsing internet yang sederhana, cepat, ringan, intuitif, dan mudah dipersonalisasi.

Seluruh fungsi utama harus dapat diakses melalui interaksi sederhana:

- Tap untuk membuka website.
- Tap untuk berpindah tab.
- Tap untuk mengaktifkan Private Tab.
- Tap untuk mengganti DNS.
- Tap untuk mengganti tema.
- Tap untuk membuka layanan Google.
- Tap untuk mengelola bookmark dan download.

Tidak mengharuskan pengguna memahami konfigurasi jaringan, pengaturan teknis, atau parameter browser yang kompleks.

Core Philosophy:

"Everything you need. Just a tap away."

1.2 Target Pengguna

- Pengguna Android sehari-hari.
- Pengguna yang menginginkan browser minimalis.
- Pengguna yang membutuhkan Private Browsing.
- Pengguna yang sering menggunakan layanan Google.
- Pengguna yang menginginkan pilihan DNS populer.
- Pengguna yang menyukai personalisasi tampilan.

1.3 Product Principles

1. Simplicity first.
2. Privacy by design.
3. Lightweight performance.
4. Minimal interactions.
5. Consistent visual language.
6. No unnecessary features.
7. Clear feedback for every action.

---

2. PLATFORM & TECHNOLOGY

2.1 Core Technology

Component| Technology
Main language| Rust
UI Framework| Dioxus
Browser Engine| Android System WebView
Native Integration| Kotlin / Android API
DNS Resolver| Hickory DNS
DNS Encryption| DNS-over-HTTPS
Local Database| SQLite
Settings Storage| Android DataStore
Build System| Gradle + Cargo
Package Format| APK / AAB

2.2 Architecture

Rust menjadi pusat business logic aplikasi.

Dioxus menangani seluruh tampilan dan interaksi UI.

Android Native Layer menangani:

- WebView lifecycle.
- WebView profile management.
- Native networking integration.
- File downloads.
- Runtime permissions.
- Android system integration.
- VPN integration jika dikembangkan.

WebView bertugas merender halaman internet.

Catatan arsitektur:
Private Browsing memerlukan pemisahan data WebView yang benar-benar ephemeral. Jangan hanya mengubah warna tab atau menyembunyikan history. Gunakan profile/data directory terpisah dan mekanisme pembersihan data yang terverifikasi.

---

3. DESIGN SYSTEM

3.1 Visual Identity

Joy Browser menggunakan desain:

- Android Flat Design.
- Minimalist UI.
- Bento Grid Layout.
- Golden Ratio-inspired proportions.
- Pastel color palette.
- Rounded cards.
- Soft shadows.
- Subtle animations.
- AMOLED dark mode.

Tidak menggunakan desain yang terlalu ramai, neon berlebihan, atau efek animasi berat.

3.2 Layout System

Gunakan prinsip Golden Ratio dengan rasio referensi 1 : 1.618 untuk komposisi elemen.

Bento Grid menggunakan:

- Large feature cards.
- Small shortcut cards.
- Asymmetric layout.
- Balanced whitespace.
- Consistent spacing.
- Responsive dimensions.

Layout harus beradaptasi dengan ukuran layar Android.

3.3 Color Themes

Sediakan sembilan tema bawaan:

Theme| Primary Background| Accent
Lavender| Soft Lavender| Purple
Mint| Soft Mint| Green
Peach| Soft Peach| Orange
Sky Blue| Soft Blue| Blue
Rose| Soft Pink| Rose
Lemon| Soft Yellow| Amber
Aqua| Soft Cyan| Teal
Cloud| Soft Gray| Slate
AMOLED| Pure Black| Adaptive

Ketentuan:

- Pengguna dapat mengganti tema kapan saja.
- Perubahan tema langsung diterapkan.
- Warna teks harus menyesuaikan kontras background.
- Status bar dan navigation bar mengikuti tema.
- Theme preference disimpan secara lokal.
- Mendukung system light/dark preference.

3.4 Typography

Gunakan:

- Android system font / Roboto.
- Hierarki teks sederhana.
- Ukuran font yang nyaman dibaca.
- Konsistensi ukuran heading, subtitle, dan body.
- Tidak menggunakan terlalu banyak variasi font.

3.5 Components

Komponen UI utama:

- Search Bar.
- Bento Card.
- Shortcut Tile.
- Navigation Bar.
- Tab Card.
- Floating Action Button.
- Settings Row.
- Theme Selector.
- DNS Provider Selector.
- Toggle Switch.
- Bottom Sheet.
- Dialog.
- Toast Notification.

---

4. APPLICATION NAVIGATION

Bottom navigation terdiri dari empat menu utama:

1. Home
2. Tabs
3. Bookmarks
4. Settings

History, Downloads, Privacy, dan DNS Protection dapat diakses dari homepage atau Settings.

Private Tab memiliki akses khusus dari tab manager.

Navigasi harus konsisten dan tidak membingungkan.

---

5. HOME PAGE

5.1 Main Layout

Homepage merupakan pusat aktivitas Joy Browser.

Elemen:

1. Joy Browser Logo.
2. Greeting / Date (opsional).
3. Google Search Bar.
4. Quick Actions.
5. Google Services.
6. Privacy & DNS Status.
7. Recent Bookmarks.
8. Recently Visited (opsional).
9. Bottom Navigation.

5.2 Google Search

Search engine utama wajib menggunakan:

https://www.google.com

Ketentuan:

- Semua pencarian teks diarahkan ke Google.
- URL langsung tetap dapat dibuka.
- Address bar mendukung pencarian dan URL.
- Otomatis mendeteksi input berupa URL atau kata pencarian.
- Mendukung HTTPS.
- Menyediakan suggestion secara opsional.
- Tombol clear input.
- Tombol voice search jika tersedia.

Jangan mengarahkan pencarian default ke search engine lain.

5.3 Google Services Shortcuts

Shortcut bawaan:

Service| URL
Google Search| google.com
Gmail| mail.google.com
YouTube| youtube.com
Google Maps| maps.google.com
Google Drive| drive.google.com
Google Photos| photos.google.com
Google Translate| translate.google.com
Google Calendar| calendar.google.com
Google Meet| meet.google.com
Google Gemini| gemini.google.com
Google News| news.google.com
Google Play| play.google.com

Fitur shortcut:

- Tap untuk membuka.
- Long press untuk mengatur posisi.
- Add shortcut.
- Remove shortcut.
- Reorder shortcut.
- Custom website shortcut.
- Restore default shortcuts.

Shortcut membuka layanan web resminya.

5.4 Quick Actions

Homepage menyediakan:

- New Tab.
- Private Tab.
- Bookmarks.
- History.
- Downloads.
- DNS Protection.
- Theme Selection.

Semua dapat diakses maksimal dua interaksi dari homepage.

---

6. STANDARD BROWSER

6.1 Browser Interface

Ketika pengguna membuka website, tampilkan:

- Address Bar.
- Back.
- Forward.
- Reload.
- Home.
- Tab Counter.
- Menu.

Address bar:

- Menampilkan domain.
- Menampilkan indikator HTTPS/security.
- Mendukung copy URL.
- Mendukung paste URL.
- Mendukung share URL.
- Mendukung pencarian Google.

6.2 Navigation

Fitur:

- Back navigation.
- Forward navigation.
- Reload.
- Stop loading.
- Home.
- Open link in new tab.
- Open link in background tab.
- External link handling.
- Page loading indicator.
- Error page handling.

6.3 Tab Management

Fitur:

- Unlimited logical tabs, dibatasi oleh kemampuan perangkat.
- New tab.
- Close tab.
- Switch tab.
- Close other tabs.
- Close all tabs.
- Reopen recently closed tab (standard tabs only).
- Tab overview.
- Tab counter.
- Tab preview.
- Private tab separation.

Jangan memaksakan semua WebView tetap hidup jika menyebabkan penggunaan RAM berlebihan. Tab yang tidak aktif dapat disimpan sebagai session dan dipulihkan ketika dipilih.

---

7. PRIVATE BROWSING — FULL FUNCTION

Private Browsing merupakan fitur utama Joy Browser.

Private Tab harus benar-benar memiliki isolasi data browsing dari Standard Tab.

7.1 Private Mode Identity

Nama fitur: Private Tab

Desain:

- Dark interface.
- Dark AMOLED background.
- Private icon.
- Purple / muted violet accent.
- Distinct private tab indicator.

Private Mode harus mudah dikenali pengguna.

7.2 Private Homepage

Elemen:

- Private Search Bar.
- Private Mode Indicator.
- New Private Tab.
- Private Google Search.
- Close Private Session.
- Private Browsing Information.

Default search engine tetap Google.

Private Tab menggunakan halaman Google tanpa menyimpan riwayat browsing ke history lokal aplikasi.

7.3 Private Data Isolation

Data private wajib dipisahkan dari Standard Browsing.

Komponen yang harus diisolasi:

1. Cookies.
2. Session Cookies.
3. Local Storage.
4. Session Storage.
5. IndexedDB.
6. WebSQL jika masih tersedia.
7. Cache.
8. Service Workers.
9. Website permissions.
10. Browsing history.
11. Form data.
12. Website login sessions.

Implementasi harus menggunakan WebView profile terpisah atau WebView data directory terpisah yang diverifikasi.

Jika platform WebView tidak mendukung isolasi yang aman pada konfigurasi yang dipilih, jangan mengklaim Private Mode sepenuhnya terisolasi. Gunakan mekanisme native yang benar atau nyatakan keterbatasannya.

7.4 Private Session Management

Private Tab mendukung:

- Multiple private tabs.
- New private tab.
- Switch private tabs.
- Close individual private tab.
- Close all private tabs.
- Close private session.
- Independent private navigation.
- Private tab counter.

Standard Tab dan Private Tab tidak boleh saling membagikan cookies atau sesi login.

7.5 Private Browsing Rules

Ketika Private Mode aktif:

- Jangan simpan browsing history.
- Jangan simpan search history.
- Jangan simpan cookies setelah sesi berakhir.
- Jangan simpan website login session setelah sesi berakhir.
- Jangan menyimpan form autofill.
- Jangan mengirim URL private ke recent websites.
- Jangan menampilkan private website dalam standard browsing history.
- Jangan mencampurkan bookmark private dengan history.
- Jangan menyimpan thumbnail halaman private ke cache persisten.
- Jangan menyimpan private tab session untuk dipulihkan setelah aplikasi ditutup.

7.6 Private Download

Private download tetap dapat digunakan dengan aturan khusus.

Ketentuan:

- Pengguna dapat mengunduh file.
- File tersimpan ke lokasi yang dipilih pengguna.
- File download tidak otomatis dihapus jika private session ditutup.
- Tampilkan peringatan bahwa file yang diunduh tetap ada di perangkat.
- Jangan mencatat URL private download ke history.
- Bersihkan metadata sesi download dari penyimpanan aplikasi setelah selesai.

Private mode tidak dapat menghapus salinan file yang sudah disimpan pengguna di luar browser.

7.7 Private Permission

Website permission pada Private Mode harus bersifat sementara.

Contoh:

- Camera.
- Microphone.
- Location.
- Notifications.
- Clipboard.

Permission harus mengikuti aturan Android dan WebView.

Jangan otomatis memberikan izin sensitif.

Izin sementara harus dicabut atau tidak dipertahankan ketika sesi private berakhir, sejauh didukung platform.

7.8 Private Session Cleanup

Ketika pengguna memilih:

Close Private Session

Aplikasi harus:

1. Menghentikan seluruh private WebView.
2. Menghentikan proses loading.
3. Menutup seluruh private tabs.
4. Menghapus cookies private.
5. Menghapus cache private.
6. Menghapus local storage private.
7. Menghapus IndexedDB private.
8. Menghapus service worker private.
9. Menghapus session data.
10. Menghapus private thumbnails.
11. Menghapus data sementara lain.
12. Menghentikan proses yang masih berjalan jika memungkinkan.

Cleanup harus menunggu proses penghapusan selesai sebelum menyatakan sesi berhasil ditutup.

Jangan menyimpan backup atau session restore private.

7.9 Private Exit Confirmation

Saat pengguna menutup semua Private Tabs, tampilkan dialog:

"Close all private tabs?"

Pilihan:

- Cancel.
- Close All.

Tambahkan opsi pengaturan:

- Automatically close private tabs when leaving the app.
- Automatically close private session after inactivity.
- Close private tabs when browser exits.

Default: aktifkan pembersihan ketika aplikasi ditutup atau sesi private berakhir.

7.10 Private Mode Limitations

Private Browsing bukan VPN.

Private Mode tidak otomatis:

- Menyembunyikan IP publik.
- Mengenkripsi seluruh trafik internet.
- Mencegah pelacakan melalui IP.
- Menghilangkan fingerprinting browser.
- Menghapus riwayat yang disimpan ISP.
- Menghapus riwayat pada router.
- Mencegah monitoring dari website atau jaringan perusahaan.

Tampilkan penjelasan singkat agar pengguna memahami tingkat perlindungannya.

---

8. DNS PROTECTION

8.1 DNS Provider

Sediakan preset:

Provider| Primary DNS| Secondary DNS
Cloudflare| 1.1.1.1| 1.0.0.1
Google| 8.8.8.8| 8.8.4.4
Quad9| 9.9.9.9| 149.112.112.112
AdGuard| 94.140.14.14| 94.140.15.15
OpenDNS| 208.67.222.222| 208.67.220.220
Automatic| System DNS| System DNS

Preset harus menyediakan endpoint DoH yang benar untuk masing-masing provider.

Jangan mengirim permintaan DNS-over-HTTPS ke endpoint yang tidak sesuai dengan provider yang dipilih.

8.2 DNS Interface

DNS Protection menyediakan:

- Enable / Disable.
- Select Provider.
- Automatic DNS.
- Connection Status.
- DNS Test.
- Reset to Default.
- Custom DoH Endpoint (advanced).

Mode penggunaan dibuat sederhana.

Pengguna cukup memilih provider dan menekan Apply.

8.3 DNS Implementation

DNS protection harus benar-benar digunakan oleh koneksi browser.

Implementasi yang disarankan:

- Rust-based DNS resolver.
- DoH transport.
- Browser networking integration.
- DNS cache.
- Fallback mechanism.
- Connection status validation.

Penting: Mengganti resolver Rust saja tidak otomatis mengganti DNS milik Android WebView. Implementasi harus mengintegrasikan DNS dengan seluruh jalur networking browser atau menggunakan solusi native yang sesuai.

Jangan mengklaim DNS protection aktif sebelum koneksi benar-benar melewati resolver yang dipilih.

8.4 DNS Ad Blocking

Opsional:

- Block advertisement domains.
- Block tracker domains.
- Block malware domains.
- Custom blocklist.
- Allowlist website.

Sediakan tombol:

- Enable Ad Blocking.
- Disable Ad Blocking.
- Manage Exceptions.

Jangan memblokir domain secara agresif hingga website penting tidak berfungsi.

---

9. VPN-READY ARCHITECTURE

VPN bukan fitur bawaan yang boleh disamakan dengan DNS.

Rancang arsitektur agar dapat dikembangkan menjadi:

- WireGuard integration.
- Android VPNService.
- Full device tunnel.
- Per-app routing.
- VPN connection indicator.

Untuk versi pertama, fokus pada DNS-over-HTTPS.

VPN tunnel menjadi pengembangan opsional berikutnya.

---

10. BOOKMARKS

Fitur:

- Add bookmark.
- Remove bookmark.
- Edit bookmark.
- Rename bookmark.
- Custom folder.
- Search bookmark.
- Reorder bookmark.
- Homepage bookmark shortcuts.
- Export / Import bookmarks.

Bookmarks disimpan secara lokal.

Private Tab tidak boleh otomatis menambahkan halaman ke bookmark.

Jika pengguna secara eksplisit menambahkan bookmark dari Private Tab, tampilkan konfirmasi bahwa bookmark akan menjadi data permanen.

---

11. HISTORY

Standard Browsing History:

- Record visited websites.
- Search history.
- Search by title.
- Search by domain.
- Delete individual entry.
- Delete selected entries.
- Clear all history.
- Clear history by time range.

Pilihan pembersihan:

- Last hour.
- Today.
- Last 7 days.
- Last 30 days.
- All time.

Private Browsing tidak boleh masuk ke sistem history ini.

---

12. DOWNLOAD MANAGER

Fitur:

- Download files.
- Pause / Resume jika didukung.
- Cancel download.
- Retry failed download.
- Open downloaded file.
- Share downloaded file.
- Delete downloaded file.
- View download progress.
- File type detection.
- Storage permission handling.

Download manager harus menggunakan Android DownloadManager atau implementasi native yang aman dan sesuai.

Tampilkan ukuran file dan progres jika tersedia.

---

13. SETTINGS

Settings harus dibuat sesederhana mungkin.

13.1 Appearance

- Theme Selection.
- Light Mode.
- Dark Mode.
- System Default.
- Font Size.
- Homepage Layout.
- Shortcut Management.

13.2 Search

- Default Search Engine.
- Google Search Suggestions.
- Voice Search.
- Search Behavior.

Google menjadi default dan tidak diganti tanpa tindakan pengguna.

13.3 Privacy

- Private Browsing.
- Clear Browsing Data.
- Do Not Track preference.
- Cookie Settings.
- Website Permissions.
- Ad Blocking.

13.4 DNS

- DNS Provider.
- Enable DoH.
- DNS Test.
- Custom Endpoint.
- DNS Status.

13.5 Browser

- Default Homepage.
- Default Tab Behavior.
- External Link Handling.
- Download Location.
- Tab Management.
- Restore Defaults.

13.6 About

- Application Name.
- Version.
- Build Number.
- Developer: Brijoy.
- Open Source Licenses.
- Privacy Policy.
- Terms of Use.

---

14. SECURITY & PRIVACY

Keamanan merupakan prioritas utama.

Wajib:

- HTTPS support.
- Certificate validation.
- Safe browsing navigation.
- Secure local storage.
- No hardcoded secrets.
- No unnecessary permissions.
- Secure WebView configuration.
- JavaScript bridge restricted to trusted internal functionality.
- External intent validation.
- File access restrictions.
- Download validation.
- Safe handling of website permissions.

Jangan menonaktifkan SSL certificate validation untuk mengatasi website yang error.

Jangan mengizinkan akses file lokal secara bebas dari website.

Jangan mengekspos native JavaScript bridge ke semua website tanpa pembatasan.

Private browsing harus diuji terhadap persistence data setelah sesi ditutup.

---

15. PERFORMANCE OPTIMIZATION

Target pengembangan:

- Fast startup.
- Smooth scrolling.
- Responsive navigation.
- Low idle memory.
- Minimal background services.
- Lazy loading components.
- Efficient tab lifecycle.
- Cache management.
- Adaptive UI.
- No unnecessary animations.

Optimasi khusus perangkat dengan RAM terbatas.

Jangan mempertahankan seluruh WebView dalam kondisi aktif ketika tidak diperlukan.

Gunakan animasi ringan dan hormati Android reduced-motion preferences jika tersedia.

---

16. ACCESSIBILITY

Wajib:

- Readable font size.
- Touch target yang nyaman.
- High contrast.
- Accessible labels.
- Screen reader support.
- Keyboard navigation jika perangkat mendukung.
- Clear loading states.
- Clear error messages.

Tampilan tetap konsisten pada berbagai resolusi Android.

---

17. PROJECT STRUCTURE

Struktur proyek yang direkomendasikan:

joy-browser/

Cargo.toml
Dioxus.toml
README.md
LICENSE

assets/

- icons/
- fonts/
- images/
- themes/
  - lavender.css
  - mint.css
  - peach.css
  - sky.css
  - rose.css
  - lemon.css
  - aqua.css
  - cloud.css
  - amoled.css

src/

- main.rs
- app.rs
- components/
  - search_bar.rs
  - bento_grid.rs
  - shortcut_tile.rs
  - bottom_nav.rs
  - tab_card.rs
  - dialog.rs
  - theme_selector.rs
- pages/
  - home.rs
  - browser.rs
  - bookmarks.rs
  - history.rs
  - downloads.rs
  - privacy.rs
  - settings.rs
- browser/
  - webview.rs
  - navigation.rs
  - tabs.rs
  - session.rs
  - private_session.rs
- dns/
  - providers.rs
  - resolver.rs
  - doh.rs
  - adblock.rs
- storage/
  - database.rs
  - settings.rs
  - bookmarks.rs
  - history.rs
- security/
  - permissions.rs
  - certificates.rs
  - url_validation.rs
  - private_cleanup.rs
- utils/
  - constants.rs
  - helpers.rs

android/

- app/
  - build.gradle
  - src/main/
    - AndroidManifest.xml
    - java/
    - res/

Catatan: Struktur ini merupakan pemisahan tanggung jawab logis. Implementasi Android WebView, Dioxus, dan Rust FFI harus mengikuti mekanisme integrasi yang benar-benar didukung oleh versi framework yang dipilih.

---

18. DEVELOPMENT ROADMAP

Phase 1 — Foundation

- Initialize Rust project.
- Configure Dioxus.
- Configure Android build.
- Setup native Android integration.
- Generate first APK.
- Verify installation.

Phase 2 — Main UI

- Homepage.
- Bento Grid.
- Google Search.
- Google Shortcuts.
- Bottom Navigation.
- Nine Themes.
- Settings UI.

Phase 3 — Browser Engine

- WebView.
- URL Navigation.
- Back / Forward.
- Reload.
- Tab Management.
- Session Management.

Phase 4 — Private Browsing

- Isolated WebView profile.
- Private tab manager.
- Ephemeral cookies.
- Ephemeral cache.
- Private storage isolation.
- Private download behavior.
- Automatic cleanup.
- Private session testing.

Phase 5 — User Features

- Bookmark.
- History.
- Download Manager.
- Custom Shortcuts.
- Search Suggestions.

Phase 6 — DNS Protection

- DNS Provider Presets.
- DNS-over-HTTPS.
- Resolver integration.
- DNS testing.
- Ad Blocking.
- Allowlist.

Phase 7 — Optimization

- Performance testing.
- Memory profiling.
- Security audit.
- UI testing.
- Android compatibility testing.
- Release build.

---

19. TESTING CHECKLIST

Browser

- [ ] Google Search works.
- [ ] URL navigation works.
- [ ] HTTPS works.
- [ ] Back and Forward work.
- [ ] Reload works.
- [ ] Multiple tabs work.
- [ ] Tab switching works.

Private Browsing

- [ ] Private tabs are separated.
- [ ] Private cookies do not leak into standard tabs.
- [ ] Standard cookies do not leak into private tabs.
- [ ] Private history is not persisted.
- [ ] Private cache is cleared.
- [ ] Private storage is cleared.
- [ ] Private downloads behave correctly.
- [ ] Closing the session clears its data.
- [ ] Relaunching the application does not restore private sessions.

DNS

- [ ] Provider selection works.
- [ ] DoH connection works.
- [ ] DNS test works.
- [ ] Selected resolver is actually used.
- [ ] Fallback behavior works.
- [ ] Ad blocking works.
- [ ] Allowlist works.

UI

- [ ] Nine themes work.
- [ ] Homepage adapts to screen size.
- [ ] Bento Grid is responsive.
- [ ] Buttons have clear feedback.
- [ ] Navigation works.
- [ ] No overlapping components.

Performance

- [ ] Application starts correctly.
- [ ] No major UI lag.
- [ ] Memory usage is monitored.
- [ ] Background processes are controlled.
- [ ] No unexpected crashes.

---

20. RELEASE SPECIFICATION

Application:

- Name: Joy Browser
- Developer: Brijoy
- Application ID: com.brijoy.browser
- Platform: Android
- Primary Architecture: ARM64
- Package: APK
- Distribution: Direct APK / Google Play (optional)

Release variants:

- Debug APK.
- Release APK.
- Android App Bundle (AAB).

Release requirements:

- Signed release build.
- Correct application metadata.
- App icon.
- Version management.
- Privacy policy.
- Permissions review.
- Final testing.

---

21. FINAL PRODUCT DEFINITION

Joy Browser adalah browser Android berbasis Rust yang mengutamakan kemudahan, minimalisme, dan privasi.

Produk final wajib memiliki:

1. Minimalist Android UI.
2. Bento Grid Golden Ratio-inspired homepage.
3. Nine pastel themes plus AMOLED.
4. Google Search sebagai search engine utama.
5. Google Services shortcuts.
6. Functional WebView browser.
7. Multiple standard tabs.
8. Fully isolated Private Browsing sessions.
9. Private download management.
10. Automatic private data cleanup.
11. DNS Provider Selection.
12. DNS-over-HTTPS.
13. Optional ad and tracker blocking.
14. Bookmark management.
15. Browsing history.
16. Download manager.
17. Custom website shortcuts.
18. Local settings persistence.
19. Lightweight performance.
20. APK-ready Android architecture.

Product Motto:

"Joy Browser — Browse Freely. Stay Simple."

Developer: Brijoy Software
Project Status: Final Concept / Ready for Technical Implementation