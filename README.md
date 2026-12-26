# D-Render (Dreender)

**AI-powered 3D game builder for Android** by **LyzG** (`com.lyz.drender`).

Buat game 3D bergaya **PS1 Photo-Bashed** khas lokal maupun **Semi-Realistis PS3** langsung dari HP Android — lengkap dengan generator naskah game, upload foto wajah/tekstur NPC, dan proses render di latar belakang.

## Fitur Utama
- **Mode Visual**:
  - **PS1 Photo-Bashed Lokal (System Render)** — `0 Koin`
  - **Semi-Realistis Era PS3** — `150 Koin`
  - **AI Audit & Fix Bug** — `2.000 Koin`
- **Sistem Koin Mingguan**: `10.000 Koin / minggu` (reset tiap 7 hari).
- **Upload Foto Wajah / Tekstur NPC**: tempel foto langsung ke karakter low-poly.
- **Naskah Game (`naskah.txt`)**: tulis manual atau bantu susun pakai AI.
- **Background Render**: berjalan lewat Android `ForegroundService` lengkap dengan notifikasi progres dan opsi bypass optimasi baterai.
- **BYOK (Bring Your Own Key)**: dukungan fleksibel untuk OpenAI, Gemini, Groq, atau Ollama lokal.

## Struktur Project
- `app/src/main/java/com/lyz/drender/backend/` — inti sistem APK (`AiClient.kt`, `CoinManager.kt`, `ProjectStore.kt`, `RenderService.kt`, `BatteryHelper.kt`)
- `app/src/main/assets/www/index.html` — antarmuka utama WebView
- `backend/server.py` — companion proxy Python stdlib
- `assets/d_render_icon_512.png` — ikon resolusi tinggi (512×512) untuk rilisan

## Build APK Otomatis (GitHub Actions)
Push kode ke branch utama repo ini, lalu buka tab **Actions** → workflow **Build APK** → unduh hasil APK dari bagian *Artifacts*.

## Developer
**LyzG** · Package: `com.lyz.drender`
