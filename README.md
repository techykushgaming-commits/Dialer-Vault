# Dialer

A discreet Android phone dialer app with a private, AES-256-GCM encrypted on-device vault for photos, videos, and notes.

## Features

- **Disguised Dialer**: `Favorites`, `Recents`, `Contacts`, and `Keypad` tabs.
  - Real saved device contacts via `READ_CONTACTS` runtime permission (with live search, multi-number picker, and starred favorites).
  - Entering a regular number opens the system phone app (`ACTION_DIAL`).
- **Private Vault**:
  - First launch sets a 4–8 digit secret PIN (enter + tap Call twice).
  - Dial your PIN and tap Call to unlock; dial `*#0000#` to recover via your security question.
  - Hardware-backed `AndroidKeyStore` AES-256-GCM encryption for imported photos and videos via the zero-permission Android Photo Picker.
  - Albums, photo viewer with pinch-to-zoom, encrypted in-app video playback, pinned notes, trash bin, decoy vault PIN, `FLAG_SECURE` screenshot blocking, and auto-lock on background.

## GitHub Actions CI/CD

This repository includes `.github/workflows/android-ci.yml`:

- Runs automatically on pushes and pull requests to `main` / `master`, version tags (`v*`), and manual runs (**Actions → Android CI → Run workflow**).
- Runs unit tests (`:app:testDebugUnitTest`), builds the debug APK (`:app:assembleDebug`), and uploads both the APK and test report as downloadable workflow artifacts.
- Automatically prepares `debug.keystore` from `debug.keystore.base64` (or generates a fallback debug keystore).

### Optional Signed Release Builds

To produce signed release APKs and Play Store AAB bundles on `v*` tags or manual runs, add these repository secrets under **Settings → Secrets and variables → Actions**:

| Secret | Description |
| --- | --- |
| `KEYSTORE_BASE64` | Base64-encoded upload keystore (`.jks`) containing key alias `upload` |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password |

Encode a keystore on macOS/Linux:

```bash
base64 -w 0 my-upload-key.jks
```

## Local Build

```bash
chmod +x ./gradlew
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```
