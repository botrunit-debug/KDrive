# KDrive — Telegram MTProto Cloud Storage

KDrive (`com.khcloudfile.kdrive`) is a modern Android cloud file manager built with Kotlin, Jetpack Compose, Material Design 3, Room, WorkManager, Media3, and Telegram's native MTProto client (TDLib).

## Features
- **Login with optional guest mode**: Phone number + country code, OTP verification, and 2FA cloud password. Tap **Skip** on the login screen to browse the **Watch** tab without an account; Telegram-backed screens stay locked until you log in from **Settings**.
- **Watch tab with real CloudStream 3 extensions**: Load genuine `.cs3` plugins (DEX) from repositories or files, then browse home rows, search, open details, and play streams. No Telegram login is required for Watch.
- **Encrypted Session & App Lock**: Keystore-backed `EncryptedSharedPreferences` protects the TDLib database encryption key, session preferences, and optional 4-digit PIN + Biometric lock.
- **Telegram Cloud Backend**: Store files in **Saved Messages** or a dedicated **KDrive Cloud Forum** private supergroup (with Telegram Forum Topics mapped to folders).
- **Large File Support**: Files up to 2 GB upload directly via TDLib; files larger than 2 GB automatically split into 1.9 GB resumable parts.
- **File Manager**: List/Grid toggle, search by name/type/date, sort by date/name/size/type, multi-select batch download/delete/move/share, rename, copy, star, and pin.
- **Background Transfers**: WorkManager `CoroutineWorker` with foreground notifications, live progress bars, pause/resume, and MediaStore `Downloads/KDrive` export.
- **In-App Previewers**: Media3 ExoPlayer video player, persistent audio mini-player, native `PdfRenderer` PDF viewer, zoomable image pager, monospace text/code viewer, and system "Open with" fallback.

## Telegram API Credentials Setup
1. Obtain your `api_id` and `api_hash` from [https://my.telegram.org](https://my.telegram.org).
2. In AI Studio, open the **Secrets** panel and configure:
   - `TELEGRAM_API_ID`
   - `TELEGRAM_API_HASH`
   *(For local Android Studio builds, create `.env` in the project root matching `.env.example`.)*

## Build & Test
```bash
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
```
