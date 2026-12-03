# LibreRead — 100% Offline, Privacy-First Android E-Book & PDF Reader

LibreRead is an open-source, zero-ad, completely offline e-book and PDF reader for Android built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, Android **PdfRenderer**, and **Android Text-to-Speech (TTS)** with unlocked background playback.

## Build Your APK on GitHub (No PC Required)

1. Create a new repository on [GitHub](https://github.com/new) (for example, `libreread-android`).
2. Extract `LibreRead-Android-GitHub.zip` and upload/push all files to your repository (`main` branch).
   ```bash
   git init
   git add .
   git commit -m "Initial commit: LibreRead Android offline reader"
   git branch -M main
   git remote add origin https://github.com/<your-username>/libreread-android.git
   git push -u origin main
   ```
3. Open the **Actions** tab in your GitHub repository.
4. Click the latest **Build Android APK** workflow run (or click **Run workflow**).
5. Once finished, scroll to **Artifacts** and download **LibreRead-Debug-APK** (`app-debug.apk`), then install it on your Android device.

## Implemented Features

### Privacy & Offline Access
- **Zero ads, zero trackers, zero sign-up**: `INTERNET` permission is intentionally omitted from `AndroidManifest.xml`.
- **In-place reading**: Reads books directly from device storage / SD cards via Storage Access Framework (SAF) and `MediaStore` without duplicating files.
- **Persistent progress across moves/renames**: Uses a fast SHA-256 content fingerprint (`FileFingerprint.kt`) so your last read page, bookmarks, highlights, quotes, and notes are automatically restored even if you move, rename, or delete and re-download a file.

### Supported Formats
- **Built-in pure-Kotlin/Android engines**: `PDF`, `EPUB`, `FB2`, `DOCX`, `ODT`, `RTF`, `TXT`, `Markdown (.md)`, `CBZ`, and direct reading inside `ZIP` archives without unpacking.
- **Extensible native hooks (`NativeFormatBridge.kt`)**: Pre-wired format registry and adapter interface for `MOBI`, `AZW3`, `DJVU`, `DOC`, `CHM`, `CBR`, and `RAR` (add MuPDF Android SDK / Junrar in `app/build.gradle.kts` to enable native decoding).

### PDF & Fixed-Layout Tools
- **Auto Margin Cropping**: Detects whitespace bounding boxes on rendered PDF pages and trims borders automatically.
- **Single-Column Spread Mode**: Splits wide double-page scanned spreads into Left and Right single-column virtual pages.
- **Smooth Pinch-to-Zoom, Pan, Custom Margins & Visual Page Thumbnails**.

### Reading Customization & Display
- **5 Color Themes**: Day, Night, Sepia, Twilight, and Console.
- **Typography Controls**: Font family (including full system script support for Hindi/Devanagari, Urdu/Arabic, and Chinese + custom `.ttf`/`.otf` font import), font size, boldness, line spacing, text alignment, paragraph indentation, and hyphenation.
- **Left-Edge Brightness Gesture**: Slide up/down on the left edge to adjust brightness, including a sub-minimum dark screen dimmer overlay.
- **Navigation**: Horizontal page flip or vertical scroll, orientation lock, chapter-by-chapter progress bar, and bottom-of-page footnotes display.

### Study, Dictionary, Search & Free Background TTS
- **Highlights, Quotes, Notes & Reviews**: Multi-color highlights and notes gathered into the **Unified Quotes & Dictionary Hub**.
- **Offline Dictionary & Translator**: Tapping any word/selection invokes installed offline dictionary and translation apps (`ACTION_PROCESS_TEXT`, `ACTION_SEND`, ColorDict/GoldenDict/Google Translate) and logs lookups.
- **In-Book Search**: Fast keyword search with highlighted matches and Next/Previous match navigation.
- **Text-to-Speech (TTS) with Free Background Playback**: Uses Android's built-in offline TTS engine with sentence highlighting, auto page-turn, speed/voice selector, simultaneous tap-to-highlight/dictionary, and a foreground media service (`TtsPlaybackService.kt`) that keeps reading with the screen locked or while using other apps.

### Library Management & Multi-Tasking
- **Auto-Detection & Duplicate Finder**: Scans storage/SD cards and sorts by Title, Author, Series, Format, Size, or Last Read.
- **Bookshelves & Multi-Tag Collections**: Built-in Reading Now, Favorites, To Read, Have Read lists plus custom thematic Collections.
- **Grid/Cover & List Views** plus **Multi-Document Split-Screen Mode** (read two books side-by-side or stacked, e.g., an EPUB next to a PDF).

## Optional Extensions
- **Google Drive Sync**: Kept out of the core offline build to preserve zero-network privacy. To add optional Drive sync, add the Google Drive REST API client in a separate `sync` Gradle flavor with opt-in OAuth.
