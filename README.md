<h1 align="center">Material Gallery</h1>

<p align="center"><em>A private, offline gallery for Android, built with Material 3 Expressive.</em></p>

<p align="center">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0--or--later-blue.svg" alt="License: GPL-3.0-or-later"></a>
  <a href="https://developer.android.com"><img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&amp;logoColor=white" alt="Android 8.0+"></a>
  <img src="https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&amp;logoColor=white" alt="Kotlin 2.2.10">
  <img src="https://img.shields.io/badge/Compose%20Material%203-Expressive-6750A4" alt="Jetpack Compose Material 3 Expressive">
</p>

<p align="center"><strong>Status:</strong> v1.0.0 built and verified in CI; v1.0.1 source is ready and its CI build is pending. No public release has been published yet.</p>

## Preview

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/featureGraphic.png" alt="Material Gallery feature graphic: the title on an amber background beside a 3×3 mock photo grid" width="800">
</p>

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.png" alt="Material Gallery app icon: stacked photo frames on amber" width="96">
</p>

The store icon and feature graphic are generated (`fastlane/metadata/android/en-US/images/`). Real in-app screenshots have not been captured yet — none are mocked — and `phoneScreenshots/` will be added once they can be captured from a device build.

## Download

<p align="center">
  <a href="https://github.com/material-apps/material-gallery/releases">
    <img src="https://img.shields.io/badge/GitHub-Releases-2EA44F?style=for-the-badge&amp;logo=github&amp;logoColor=white" alt="GitHub Releases">
  </a>
</p>

<p align="center">Android 8.0+ · signed release APK · SHA-256 checksums in release assets</p>

<p align="center">No public GitHub Release has been published yet (no release tag exists). The GitHub Actions Release workflow builds the signed release APK (and AAB) with SHA-256 checksums; current builds are CI workflow artifacts, and a GitHub Release is published manually from a tag. Builds run in CI only; this repository has no Gradle wrapper, so use Gradle 9.6.1 through GitHub Actions or an installed Gradle. There is no F-Droid listing yet.</p>

## Privacy

- **Offline: no `INTERNET` permission.** The app makes no network requests.
- **No accounts, ads, analytics, tracking, cloud sync, or background services.**
- **Read-only:** Material Gallery never edits, moves, renames, or deletes your photos. It only reads images through Android's `MediaStore`.
- Favorites, settings, and language choice stay on this device in app-private storage (`material_gallery_prefs`). Android cloud backup is disabled (`allowBackup="false"`).
- Photos are shared only when you choose Share in the viewer, through the app you pick from the system share sheet.
- Photo access is requested in context, only when the Photos, Albums, or Favorites screens need it. On Android 14+ you can grant access to selected photos only, and the Photos screen explains when only selected photos are shown.

The same policy is shown in the app under Settings → About → Privacy policy.

## Permissions

Material Gallery declares exactly three photo-read permissions and nothing else:

| Permission | Why |
|---|---|
| `android.permission.READ_MEDIA_IMAGES` | Read image metadata and thumbnails from `MediaStore` on Android 13+ (API 33+) and request full photo access on Android 14+. |
| `android.permission.READ_MEDIA_VISUAL_USER_SELECTED` | Android 14+ partial photo access: the user can allow access to selected photos only. |
| `android.permission.READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`) | Read images from `MediaStore` on Android 8–12L (API 26–32). |

- Permissions are requested in context from the photo-browsing screens with an explanation, an **Allow access** action, and an **Open settings** fallback to the app's system settings page. Access is re-checked whenever the app resumes.
- With partial access on Android 14+, the Photos screen shows a banner with a **Manage selection** action that re-opens the photo-access prompt.
- There are no write, delete, camera, contacts, location, notification, or background permissions. There is no `INTERNET` permission.

## Features

- Timeline grid of local photos, newest first, grouped under localized month-year headers; photos without a usable date appear in an "Unknown date" section
- Adaptive square grid with Small (80dp) / Medium (108dp) / Large (140dp) tile size, persisted in Settings as **Grid size**; grids also respond to pinch-to-resize. 2dp gaps, cached thumbnails, loading placeholders, and an error fallback
- Viewer: swipe between photos, pinch-to-zoom and double-tap-to-zoom (1×–5×, double-tap toggles 2.5×), pan while zoomed, back, tap the photo to hide or show the top bar controls, favorite toggle, single-photo share, and a details sheet with name, album, date, dimensions, size, type, and **Open with** (system chooser with a read-only grant)
- Albums derived from `MediaStore` buckets (cover, name, photo count) with an album detail grid; read-only, no creating or renaming albums
- On expanded windows (tablets and foldables, 840dp and wider) Albums opens as a two-pane list-detail layout: the album list stays on the left with the selected row highlighted, and the selected album's grid appears on the right (selection survives opening a photo)
- Favorites: locally persisted photo IDs, shown in timeline order with the favorite toggle in the viewer
- Settings: Dark theme (System / Light / Dark), Dynamic Color on Android 12+, 22 theme color presets, Grid size (Small / Medium / Large), app language (20 languages), and About
- About and Licenses screens with the privacy policy, source link, issue tracker, and bundled open-source license texts
- Responsive navigation: bottom navigation bar on compact windows (< 600dp), navigation rail on medium and wider windows, and detail routes pushed above the shell
- 20 languages, including right-to-left Arabic and Urdu, with the system language as the default; Unbounded and Inter typography
- Accessibility: content descriptions on icon-only controls, heading semantics, radio/switch/button roles, 48dp minimum touch targets, no color-only state signals, and layouts that allow text to wrap or ellipsize
- Adaptive launcher icon with a themed monochrome layer, derived from the Material Symbols Rounded `photo_library` glyph on the seed-yellow plate

## Support

<p align="center">
  <a href="https://github.com/material-apps/material-gallery/issues">
    <img src="https://img.shields.io/badge/Report%20an%20issue-GitHub%20Issues-2EA44F?style=for-the-badge&amp;logo=github&amp;logoColor=white" alt="Report an issue">
  </a>
</p>

Report bugs and request features on the [GitHub issue tracker](https://github.com/material-apps/material-gallery/issues). For security issues, please email [potata@tuta.io](mailto:potata@tuta.io) privately instead of opening a public issue.

## Translations

**Languages:** English · العربية · বাংলা · Deutsch · Español · Français · हिन्दी · Indonesia · Italiano · 日本語 · 한국어 · Nederlands · Polski · Português · Русский · Türkçe · اردو · Tiếng Việt · 简体中文 · 繁體中文

Most non-English translations are machine-generated, so some wording may be imperfect. Corrections are welcome. License bodies and legal copyright lines remain in English.

## Contributing

Any contribution is welcome: report a bug, suggest a feature, fix a translation, improve the docs, send a PR, or just star the repo. There is no formal process and no CLA.

Keep the privacy rules intact: no analytics, no internet permission, no photo writes, only the three read permissions listed above, and no unnecessary dependencies. For code changes, use JDK 21 (CI and release workflows use Temurin 21; the bytecode target remains Java 17), Android SDK 37, and Gradle 9.6.1. This repository has no Gradle wrapper, so use an installed Gradle:

```bash
gradle testDebugUnitTest assembleDebug
```

The CI workflow runs `gradle testDebugUnitTest lintRelease assembleRelease` with the signing secrets. Release builds run in GitHub Actions. Manual/device QA steps live in [docs/QA.md](docs/QA.md). For security issues, please email [potata@tuta.io](mailto:potata@tuta.io) privately instead of opening a public issue.

## License

GPL-3.0-or-later. See [LICENSE](LICENSE). Copyright (C) 2026 Material Apps contributors.

Third-party components, bundled fonts (Unbounded and Inter under SIL OFL 1.1), Material Symbols Rounded glyphs, and license texts are listed in [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md). Full license texts are bundled in the app under Settings → About → Licenses.
