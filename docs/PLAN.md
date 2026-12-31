# Material Gallery — Plan

## Overview

Material Gallery is a read-only, offline, local photo browser for Android in the Material Apps collection. It follows the collection contract (`../DESIGN.md`, `../STYLE.md`, `../AGENTS.md`):

- App: **Material Gallery** (`material-gallery`), package/namespace `com.materialapps.gallery`.
- Version `1.0.1` / `versionCode 10001`; GPL-3.0-or-later.
- Material 3 Expressive (`MaterialExpressiveTheme`, stock Compose Material3 defaults, `STYLE.md` tokens only), default seed `#FFC107`.
- Kotlin + Jetpack Compose; minSdk 26, target/compile SDK 37 (minor API level 1); AGP 9.4.1, Gradle 9.6.1, Compose BOM 2026.11.01, Material3 1.5.0, Java 17.
- No third-party runtime dependencies beyond the collection-approved Compose, AndroidX, and MaterialKolor set used by material-calc; JUnit 4.13.2 is test-only.
- Zero network access, no analytics, no background services, no cloud sync. All data stays on the device.

## Goals

- Browse on-device photos quickly and privately: a timeline grid grouped under localized month-year headers, bucket albums, a full-screen viewer, and local favorites.
- Stay strictly read-only: the app never edits, moves, renames, or deletes photos.
- Ask only for the photo-read permissions it needs, in context, with rationale — and handle partial photo access gracefully on Android 14+.
- Follow Material 3 Expressive and the collection visual contract; ship in all 20 collection locales with RTL support.
- Stay small and fast: under 10 MB APK, cold start under 500 ms, 60 Hz minimum, no main-thread I/O.
- Keep logic pure and testable: grouping, access mapping, favorites codec, preferences, navigation, window sizing, and zoom math are pure Kotlin with JUnit tests.

## Non-goals (v1)

- No editing, deleting, or renaming photos; no writing to media storage.
- No video browsing or playback.
- No search.
- No creating, renaming, or managing albums.
- No multi-select.
- No sharing multiple photos at once (single-photo share only).
- No cloud, sync, analytics, tracking, advertising, or background services.
- No internet permission.

## Permissions and privacy rationale

Material Gallery is a local photo browser, so it declares exactly three photo-read permissions and nothing else:

| Permission | Why |
|---|---|
| `android.permission.READ_MEDIA_IMAGES` | Read image metadata and thumbnails from MediaStore on Android 13+ (API 33+), and request full access on Android 14+. |
| `android.permission.READ_MEDIA_VISUAL_USER_SELECTED` | Support Android 14+ (API 34+) partial photo access: the user can grant access to only selected photos. |
| `android.permission.READ_EXTERNAL_STORAGE` (`maxSdkVersion="32"`) | Read images from MediaStore on Android 8–12L (API 26–32). |
| `INTERNET` | **Not declared.** The app has no network feature. |
| Write/delete storage permissions | **Not declared.** The app is strictly read-only. |

Rationale:

- Permissions are requested in context on any photos surface when access is missing (Photos, Albums, Favorites, Album detail) via the shared `PermissionRequired` screen, with a clear explanation before the system dialog, and the state is re-evaluated whenever the app resumes; the partial-access banner with **Manage selection** appears on the Photos timeline.
- There are no write, delete, camera, contacts, location, notification, or background permissions.
- No analytics, crash reporting, accounts, ads, or cloud services are bundled.
- Favorites and settings are stored locally in SharedPreferences (`material_gallery_prefs`).
- All media reading happens through the Android `MediaStore`/`ContentResolver` APIs on background dispatchers.

## UX specification

### Photos (home tab)

- Timeline grid of local images, newest first, grouped into sections with **localized month-year headers** (locale-aware date formatting).
- Square adaptive grid tiles with no corner rounding (the stock bounded ripple is clipped to the cell); each tile shows a cached thumbnail with a loading placeholder and an error fallback.
- Sections and tiles are lazy-rendered; scrolling stays smooth and never blocks the main thread.
- If access is `DENIED`: an empty state explains that Material Gallery needs photo access to show photos, with an **Allow access** action (requests the permissions in context, rationale first) and an always-available **Open settings** fallback (there is no permanent-denial tracking).
- If access is `PARTIAL` (Android 14+ selected photos only): a visible banner explains that only selected photos are shown, with an action to allow access to more photos; the grid shows whatever is readable.
- If there are no photos with full access: a simple empty state.
- Tapping a tile opens the Viewer at that photo's position.

### Viewer

- Full-screen photo viewer backed by a `HorizontalPager` over the current ordered list (timeline, album, or favorites context).
- Pinch-to-zoom and double-tap-to-zoom powered by pure `ZoomMath` (clamped scale, focal-point aware, double-tap toggles between fit and zoomed); pan while zoomed; reset when the page changes.
- Top app bar actions (icon buttons, no overflow menu): back navigation, favorite toggle (filled/outline heart with state), details (info icon opening the details sheet), and share (single photo via the system share sheet using a read-only content URI).
- **Details** opens a stock `ModalBottomSheet` showing file metadata: display name, date taken, dimensions, file size, album/bucket, MIME type.
- Swiping pages through the current list; missing/unreadable media shows a graceful error state instead of crashing.
- Never writes to or modifies the media item; favorite state is stored locally by media ID.

### Albums

- List of device albums (MediaStore buckets): representative cover thumbnail, album name, and photo count.
- Strictly read-only: albums are derived from MediaStore buckets; the app cannot create or rename them.
- Empty state when no albums/photos are available, with the same access handling as Photos.
- Tapping an album pushes **Album detail**: back navigation plus a grid of that album's photos (newest first), reusing shared grid components.

### Favorites

- Locally persisted set of favorite media IDs, stored in `material_gallery_prefs` and encoded by pure `FavoritesCodec` as a sorted CSV of positive IDs.
- Grid/list of currently readable favorited photos, shown in timeline order (newest first); favorite toggle available from the Viewer (and removing from favorites updates the state flow).
- IDs that are no longer readable are omitted from the display rather than crashing; the list is resolved against loaded photos.
- Empty state explains how to favorite a photo from the Viewer.

### Settings

- **Appearance**: dark mode selector (System / Light / Dark); dynamic color switch (Android 12+, default on); theme color row with the 22 seed presets copied from material-calc (monochrome last) as a horizontally scrolling row of swatches + localized names. Selecting a seed preset forces `dynamicColor=false`; the theme color row is disabled while Material You/dynamic color is on.
- **Language**: language picker (single shared choice sheet) with order: System, English, then the remaining languages alphabetically by English name.
- **About**: navigation row to the About screen.
- Settings are persisted in `material_gallery_prefs` and reflected immediately.

### About and Licenses

- About page follows the collection About pattern: logo/name/version header, description card, Privacy (policy/source), Support, More Material Apps, Contact row, copyright footer; version from the build (`1.0.1`).
- Licenses sub-screen lists and displays the bundled license texts from `assets/licenses/` (Apache-2.0, CC-BY-4.0, GPL-3.0, MIT, OFL-1.1, THIRD-PARTY-NOTICES), mirroring material-calc's license viewer.

## Navigation and window sizes

Tabs: **Photos**, **Albums**, **Favorites**, **Settings**.

- Compact (`< 600dp`): bottom `NavigationBar`.
- Medium (`>= 600dp`): `NavigationRail` (per app decision; collection STYLE allows rail on medium and expanded rail on larger).
- Detail routes — Viewer, Album detail, About, Licenses — push above the shell **without** the navigation bar/rail, with the standard back affordance.
- Navigation state is represented by pure `NavState` (selected tab + optional detail stack/arguments), with transitions using the collection's approved route transitions.
- `WindowSize` (pure Kotlin) classifies Compact/Medium/Expanded/Large/Extra-large using the 600/840/1200/1600dp boundaries and is unit tested; `navModeFor` picks bar for Compact and rail for Medium+; `isAlbumsTwoPane` is true from Expanded up.
- Expanded and wider windows (≥ 840dp) show Albums as a two-pane list-detail layout (`AlbumsTwoPane`: 360dp list pane, stock `VerticalDivider`, detail pane with `titleLarge` album header or centered `albums_select_hint`; selection hoisted to the `GalleryApp` shell (`rememberSaveable`), auto-cleared when the selected album leaves the Ready photos); compact/medium keep the single-pane list and pushed Album detail route. When access is denied or photos are not Ready and non-empty, the full-width single-pane list (permission/loading/error/empty state) renders instead.
- Edge-to-edge system bars, 48dp minimum touch targets, start/end padding, RTL-correct mirrored icons, and 2-line text allowance.

## Architecture and file map

Layout (all files implemented through S1–S13 plus deep-audit fixes A1/B1/C1/D1; includes `AlbumsTwoPane.kt` and `docs/QA.md`):

```
material-gallery/
├── settings.gradle.kts              # rootProject.name = "MaterialGallery"
├── build.gradle.kts                 # AGP 9.4.1, Compose plugin 2.2.10
├── gradle.properties
├── LICENSE                          # GPL-3.0
├── .gitignore
├── README.md
├── CHANGELOG.md
├── THIRD-PARTY-NOTICES.md           # mirrored to app/src/main/assets/licenses/THIRD-PARTY-NOTICES.txt
├── AGENTS.md                        # local-only memory (never committed)
├── docs/
│   ├── PLAN.md                      # this document
│   ├── spec.md                      # app feature spec (S12)
│   ├── style-notes.md               # app style supplement (S12)
│   ├── icon.md                      # launcher icon notes (S8)
│   └── QA.md                        # manual/device QA checklist (D1; not yet executed)
├── fastlane/metadata/android/en-US/ # store text + changelogs + icon.png/featureGraphic.png (phone screenshots pending)
├── .github/workflows/
│   ├── ci.yml                       # testDebugUnitTest + lintRelease + assembleRelease
│   └── release.yml                  # signed APK/AAB, checksums, manual publish
├── app/
│   ├── build.gradle.kts             # namespace/applicationId com.materialapps.gallery
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── assets/licenses/     # 6 license/notice texts
│       │   ├── res/
│       │   │   ├── font/            # inter_variable.ttf, unbounded_variable.ttf, inter_bold.ttf
│       │   │   ├── values/          # strings.xml (149 default strings + 1 plural), colors.xml, themes.xml
│       │   │   ├── values-night/    # colors.xml, themes.xml
│       │   │   ├── values-<locale>/ # 19 translated locale string files (S9–S11)
│       │   │   ├── xml/locales_config.xml
│       │   │   └── drawable/, mipmap-anydpi-v26/, drawable-nodpi/ic_material_apps.png
│       │   └── java/com/materialapps/gallery/
│       │       ├── MainActivity.kt                 # done (S3)
│       │       ├── AppLocale.kt                    # done
│       │       ├── Theme.kt                        # done (S3)
│       │       ├── ThemePresets.kt                 # done
│       │       ├── data/
│       │       │   ├── Photo.kt                    # done: Photo, photoFromColumns, sortPhotosNewestFirst
│       │       │   ├── Timeline.kt                 # done: MonthSection, buildTimeline
│       │       │   ├── Albums.kt                   # done: Album, buildAlbums, photosInAlbum
│       │       │   ├── FavoritesCodec.kt           # done: CSV encode/decode
│       │       │   ├── MediaAccess.kt              # done: MediaAccess, MediaPermissions
│       │       │   ├── GallerySettings.kt          # done: SettingsKeys, AppSettings, PrefsStore, SettingsMapper
│       │       │   ├── PrefsStoreAndroid.kt        # done: SharedPrefsStore (Android SharedPreferences)
│       │       │   ├── GalleryRepository.kt        # done (S3): MediaStore query on Dispatchers.IO
│       │       │   ├── ImageLoader.kt              # done (S3): LruCache thumbnails + sampled full images
│       │       │   └── ImageSizing.kt              # done: sampleSizeFor
│       │       └── ui/
│       │           ├── GalleryRoot.kt              # done (S3): root shell + permission request/access handle
│       │           ├── GalleryApp.kt               # done (S3): shell nav, routes, transitions
│       │           ├── GalleryViewModel.kt         # done (S3): settings/photos/favorites StateFlows
│       │           ├── PermissionSupport.kt        # done (S3): media access + permission helpers
│       │           ├── WindowSize.kt               # done: WindowSize, rememberWindowSize, NavMode
│       │           ├── components/                 # done (S4–S5)
│       │           │   ├── ChoiceSheet.kt
│       │           │   ├── PermissionRequired.kt
│       │           │   ├── PhotoTile.kt
│       │           │   ├── SettingsComponents.kt
│       │           │   ├── StateViews.kt
│       │           │   ├── ThemePicker.kt
│       │           │   └── ZoomablePhoto.kt
│       │           ├── nav/
│       │           │   ├── NavState.kt             # done: TopLevel, ViewerSource, DetailRoute, NavState
│       │           │   └── ViewerSelection.kt      # done: viewerPhotos
│       │           ├── screens/                    # done (S4–S7)
│       │           │   ├── PhotosScreen.kt
│       │           │   ├── ViewerScreen.kt
│       │           │   ├── AlbumsScreen.kt          # Album list (shared AlbumsListContent)
│       │           │   ├── AlbumsTwoPane.kt         # expanded+ two-pane list-detail
│       │           │   ├── AlbumDetailScreen.kt     # shared AlbumDetailContent
│       │           │   ├── FavoritesScreen.kt
│       │           │   ├── SettingsScreen.kt
│       │           │   ├── AboutScreen.kt
│       │           │   └── LicensesScreen.kt
│       │           └── viewer/
│       │               └── ZoomMath.kt             # done: ZoomState, ZoomMath
│       └── test/java/com/materialapps/gallery/
│           ├── AppLocaleTest.kt
│           ├── ThemePresetsTest.kt
│           ├── data/                               # PhotoMappingTest, TimelineTest, AlbumsTest, FavoritesCodecTest,
│           │                                       # MediaAccessTest, GallerySettingsTest, ImageSizingTest
│           └── ui/                                 # WindowSizeTest, nav/NavStateTest, nav/ViewerSelectionTest,
│                                                   # screens/LicenseTitleTest, viewer/ZoomMathTest
```

Notes:

- `GalleryViewModel(AndroidViewModel)` owns `StateFlow`s for settings, photos (ordered list + access state + loading/error), and favorites; UI observes state and dispatches intents.
- `GalleryRepository` performs the `MediaStore` query on `Dispatchers.IO` and maps rows to `Photo` models via `photoFromColumns`.
- Pure logic (`Photo`, `Timeline`, `Albums`, `FavoritesCodec`, `MediaAccess`, `GallerySettings`, `NavState`, `ViewerSelection`, `ZoomMath`, `WindowSize.fromWidthDp`/`navModeFor`) has no Android dependencies so it runs as fast JVM JUnit tests; `WindowSize.rememberWindowSize` (Compose `LocalConfiguration`) and `SharedPrefsStore` (`android.content.Context`) are thin glue.

## Data model and states

### Photo model

`Photo` (derived from MediaStore images by `photoFromColumns`):

- `id: Long` — MediaStore `_ID` (also the favorite identity); rows with no positive id are dropped.
- `uri: String` — read-only `content://media/external/images/media/<id>` URI (`photoContentUri(id)`).
- `displayName: String`.
- `dateMillis: Long` — `DATE_TAKEN` milliseconds when positive, otherwise `DATE_ADDED` seconds converted to milliseconds, otherwise `0` (undated).
- `bucketId: String` and `bucketName: String` — album grouping.
- `sizeBytes: Long`, `mimeType: String`, `widthPx: Int`, `heightPx: Int`.

### Settings and preferences

- Preferences file: `material_gallery_prefs` (SharedPreferences).
- Stored values map through pure `SettingsMapper` (keys in `SettingsKeys`) to/from `AppSettings`: dark mode (`SYSTEM` / `LIGHT` / `DARK`), dynamic color enabled (default on Android 12+), theme seed (`theme_seed`) plus preset index (`theme_preset`), language tag (system default or one of the 20 locales). Favorites are stored separately under the `favorites` key via `FavoritesCodec`.
- Defaults follow the collection contract: seed `#FFC107`, 22 presets (monochrome last, `SchemeMonochrome` for monochrome, `SchemeTonalSpot` otherwise), dynamic color default on for Android 12+, dark mode System.

### Media access states

Pure `MediaAccess` maps `(SDK int, granted permissions)` to one of:

- **`FULL`** — all photos readable: `READ_MEDIA_IMAGES` granted on API 33+, or `READ_EXTERNAL_STORAGE` granted on API <= 32.
- **`PARTIAL`** — API 34+ only: `READ_MEDIA_IMAGES` is not granted but `READ_MEDIA_VISUAL_USER_SELECTED` is granted (user picked specific photos).
- **`DENIED`** — neither of the applicable read permissions is granted.

Access request flow:

1. On launch / Photos entry, the app computes the current `MediaAccess` state and re-checks it on every resume.
2. On `DENIED`, an in-context rationale is shown with an explicit action; the action requests the appropriate permissions:
   - API 34+: `READ_MEDIA_IMAGES` and `READ_MEDIA_VISUAL_USER_SELECTED` (so the system offers "Select photos" or "Allow all").
   - API 33: `READ_MEDIA_IMAGES`.
   - API <= 32: `READ_EXTERNAL_STORAGE` (manifest caps it at `maxSdkVersion="32"`).
3. The `DENIED` screen always shows both **Allow access** (fires the permission request for `MediaPermissions.required(Build.VERSION.SDK_INT)`) and **Open settings** (opens the app's details settings); there is no permanent-denial tracking and no `shouldShowRequestPermissionRationale` logic.
4. On `PARTIAL`, a banner is shown at the top of the Photos timeline only, explaining limited access, with a **Manage selection** action that re-requests permissions (so the system can offer selected/all photos). Albums, Album detail, and Favorites show the accessible subset without a banner.
5. On `FULL`, no permission UI is shown.

The access state is part of gallery state; the UI renders `DENIED` empty states, the `PARTIAL` banner, or the full grids accordingly.

## Timeline, album, and favorites logic

- **Timeline** (pure `Timeline` + `Photo`): `sortPhotosNewestFirst` orders photos by `dateMillis` descending with tie-break `id` descending; `buildTimeline(photos, zone)` then groups photos by calendar month/year in the given `ZoneId`. Sections come out in first-appearance order (so input newest-first yields newest-first sections), input order is preserved within each section, and undated photos (`dateMillis <= 0`) are collected into a single final section with `(year = 0, month = 0)`. The UI formats each section's localized month-year header.
- **Albums** (pure `Albums`): `buildAlbums(photos, fallbackName)` groups photos by `bucketId`; each album's name is the cover's `bucketName` or `fallbackName` when blank, its cover is the first photo of the bucket in input order, and its count is the bucket size. Albums sort by count descending, then name ascending ignoring case, then `bucketId` ascending. `photosInAlbum(photos, bucketId)` filters photos of one bucket preserving input order; album detail reuses the timeline ordering filtered to that bucket.
- **Favorites** (pure `FavoritesCodec`): favorites are a set of positive `Long` media IDs persisted in `material_gallery_prefs` as a sorted comma-separated list (CSV) via `FavoritesCodec.encode` / `FavoritesCodec.decode` (pure Kotlin, no Android/org.json dependency). Decoding trims entries, ignores non-numeric or non-positive values, and falls back to an empty set for missing/corrupt data. Favorites are viewed in timeline order: the UI resolves IDs against currently loaded photos in their existing order; unreadable IDs are omitted from display.
- **Navigation** (pure `NavState` + `ViewerSelection`): `NavState` holds the selected `TopLevel` tab (Photos, Albums, Favorites, Settings) and a stack of `DetailRoute`s (`About`, `Licenses`, `Album(bucketId)`, `Viewer(source, startIndex, albumId)` with `ViewerSource` PHOTOS/FAVORITES/ALBUM). `selectTop` switches tab and clears details; `push`/`back` manage the stack (back returns null at the root); `toKeys`/`fromKeys` serialize the state for `rememberSaveable` and return null on malformed keys. `viewerPhotos` resolves the ordered viewer list for a source (PHOTOS as-is, FAVORITES filtered by favorite IDs, ALBUM filtered by bucket ID), preserving input order.
- **Window size** (pure `WindowSize`): width classes from `STYLE.md` §7 — Compact `< 600dp`, Medium `600–839dp`, Expanded `840–1199dp`, Large `1200–1599dp`, Extra-large `>= 1600dp` — with `isExpanded` from Expanded up and `isAlbumsTwoPane` true from Expanded up. `navModeFor` maps Compact to `NavigationBar` (`BAR`) and Medium+ to `NavigationRail` (`RAIL`); `rememberWindowSize` reads `LocalConfiguration.screenWidthDp`, and `ExpandedContentMaxWidth` (840dp) caps single-column content (the expanded+ Albums layout uses a 360dp list pane plus weighted detail pane).
- **Zoom** (pure `ZoomMath`): scale clamped to `MinZoom = 1f`..`MaxZoom = 5f` (NaN → 1), pan offsets bounded per axis by `max(0, (scale * contentDimension − viewDimension) / 2)`, where `contentDimension` is the `ContentScale.Fit` drawn content size at scale 1 (defaults to the view size for square content); `clampOffsets` collapses offsets to 0 for NaN/non-positive view dimensions, and the viewer re-clamps offsets when the view size changes; `applyTransform` applies pinch zoom + pan around the gesture centroid keeping the point under the centroid fixed, `applyDoubleTap` resets to identity when already zoomed or zooms to `DoubleTapZoom = 2.5f` around the tap point, and `settle` snaps scales at or below `1 + ZoomEpsilon` back to identity. Tested independently of Compose.

## Image loading strategy

- No third-party image library (dependency list is frozen to material-calc's exact list).
- `ImageLoader` uses an in-memory `LruCache` keyed by URI + requested target pixel size, sized to a safe fraction of available memory.
- Thumbnails are loaded off the main thread on `Dispatchers.IO`:
  - API 29+: `ContentResolver.loadThumbnail(uri, Size, CancellationSignal)`.
  - API 26–28: `BitmapFactory` decode with `inSampleSize` downsampling from the content URI.
- Requests are cancellable when tiles leave composition; loading and error placeholder states are rendered by the shared grid tile; no crash on unreadable media.
- The Viewer loads a larger downsampled bitmap sized for the display (plus headroom for zoom) on `Dispatchers.IO` through the same loader/cache strategy; adjacent pages may be prefetched while still respecting memory bounds.
- No disk cache, no writes to media storage, no network.

## Testing plan

Pure JVM JUnit tests (`junit:junit:4.13.2`, test-only), run in CI via `gradle testDebugUnitTest`. No Robolectric or instrumented tests (no new dependencies).

Implemented test coverage (14 test files, 152 `@Test` methods):

- `ThemePresetsTest` — 22 presets in Style order (monochrome last), distinct opaque seeds, default seed `#FFC107` at its index, `presetIndexOf` lookup/rejection.
- `AppLocaleTest` — 20 supported locales in picker order, normalization of platform/stored tags (including `system` and `zh` variants).
- `PhotoMappingTest` — `photoFromColumns` mapping and content URI, invalid ids, date fallback precedence/overflow, null/negative coercion, newest-first ordering with id tie-break.
- `TimelineTest` — month-year grouping across year boundaries and time zones, first-appearance order, undated `(0,0)` final section, empty/single input.
- `AlbumsTest` — grouping by bucket, first-photo cover, blank-name fallback, count/name/bucket-id sorting, `photosInAlbum` order.
- `FavoritesCodecTest` — encode/decode round-trip, sorting, trimming, invalid/zero/negative/duplicate handling, large ids.
- `MediaAccessTest` — permission constants, SDK request lists (<=32, 33, 34+), and access resolution matrix → `FULL` / `PARTIAL` / `DENIED`.
- `GallerySettingsTest` — defaults (seed `#FFC107`, dynamic on, dark System, system locale, grid size MEDIUM), key names and typed storage, round-trip, preset index write behavior, corrupt/wrong-type fallback, locale normalization, grid size `fromKey`/invalid fallback/`smaller`/`larger` clamp, favorites untouched by settings writes.
- `ImageSizingTest` — `sampleSizeFor` non-positive/boundary cases, power-of-two doubling, small `maxPx`, and 1-shl30 cap.
- `NavStateTest` — tab selection, push/pop detail stack, back at root, key save/restore, malformed-key rejection.
- `ViewerSelectionTest` — `viewerPhotos` resolution for PHOTOS, FAVORITES (membership/order), and ALBUM (bucket/order), empty cases.
- `WindowSizeTest` — style breakpoints (600/840/1200/1600dp), `isExpanded`, bar vs rail nav mode, `isAlbumsTwoPane` across all five classes.
- `ZoomMathTest` — fit sizing, pinch clamping, double-tap toggle scale, focal-point/pan bounds clamping, settle, NaN/non-positive handling, randomized invariants.
- `LicenseTitleTest` — bundled license asset title mapping, unknown-file behavior, fallback title formatting.

Additional tests are added alongside each slice for new pure logic; regressions are fixed with tests.

## Localization plan

- 20 locales: `en` (source/default), `id`, `de`, `es`, `it`, `pt`, `fr`, `ja`, `zh-CN`, `hi`, `ar` (RTL), `tr`, `nl`, `zh-TW`, `ko`, `ru`, `vi`, `bn`, `ur` (RTL), `pl`.
- `res/values/strings.xml` holds the complete English source of truth (S1b); all 20 locales are listed in `res/xml/locales_config.xml`.
- Every locale ships `res/values-<qual>/strings.xml` (Android qualifiers: `values-zh-rCN`, `values-zh-rTW`; etc.). 19 translated locales are delivered in batches S9–S11 after the UI strings are complete.
- No hardcoded UI text anywhere; format placeholders (`%1$s`) and plurals (Arabic 6 forms; Russian and Polish one/few/many/other; Bengali and Urdu one/other; Vietnamese other) are used consistently; dates and numbers use locale-aware formatters (including the timeline month-year headers).
- Language picker order: **System, English, then the remaining languages alphabetically by English name** — Arabic, Bengali, Chinese (Simplified), Chinese (Traditional), Dutch, French, German, Hindi, Indonesian, Italian, Japanese, Korean, Polish, Portuguese, Russian, Spanish, Turkish, Urdu, Vietnamese.
- Per-app locale helper (`AppLocale`): `LocaleManager` on API 33+, otherwise `createConfigurationContext` + `setLayoutDirection`, followed by `recreate()`.
- RTL (`ar`, `ur`): start/end alignment/padding, `autoMirrored` icons, correct layout direction.
- Layout rules: wrap-content sizing, 48dp touch targets, allow 2 lines where English uses 1, no text in icons, pseudolocale check before release.

## Docs and release plan

- S8 adds the adaptive launcher icon (foreground/background/monochrome vector layers, seed-yellow `#FFC107` background) and fastlane metadata (title, short/full descriptions, changelog, icon and feature graphic where feasible).
- S12 writes public docs: `README.md`, `CHANGELOG.md` (1.0.0 section), `docs/spec.md`, `docs/style-notes.md`, synced `THIRD-PARTY-NOTICES.md` / bundled notices, and fastlane text; `THIRD-PARTY-NOTICES` is updated for the gallery's icons/artwork.
- Release flow (mirrors material-calc, no local builds):
  - CI (`ci.yml`, manual `workflow_dispatch` only): JDK 21, Gradle 9.6.1, decode signing keystore from secrets, `gradle testDebugUnitTest lintRelease assembleRelease`; sign via `ANDROID_KEYSTORE_*` CI secrets; never commit `../keys/` or `AGENTS.md`.
  - Release (`release.yml`): push tag `vX.Y.Z` (or dispatch with matching version) validates `appVersionName`/`appVersionCode` against the tag, builds signed `assembleRelease bundleRelease` with R8 full mode + resource shrinking, verifies APK/AAB signatures, generates `SHA256SUMS`, uploads workflow artifact `material-gallery-release` (APK, AAB, `SHA256SUMS`, R8 `mapping.txt`); a public GitHub Release titled `Material Gallery <version>` is created only by manual dispatch from the tagged commit with `publish=true` and attaches APK + `SHA256SUMS` with notes from `CHANGELOG.md` (R8 mapping stays in the artifact).
  - `-PallowUnsignedRelease=true` escape hatch retained for unsigned dry-runs; normal release builds fail if signing env vars are missing.
  - APK size target `< 10 MB`; release workflow reports size and warns above 10 MB.
  - Version lines `val appVersionName = "1.0.1"` and `val appVersionCode = 10001` in `app/build.gradle.kts` are grepped by the release workflow and must stay in that exact form.
- S13 audits and fixes are complete: STYLE/DESIGN conformance, accessibility, RTL/locale QA, permissions/privacy audit (only the three read permissions, no INTERNET, no writes), performance/size, and audit fixes (S13b).

## Final status

Implementation slices, the S13 audit + fixes (S13b), deep-audit R1 + fix rounds F1/F2, test expansion (144 `@Test` across 14 files), locale QA round 2, fastlane store graphics (`icon.png` + `featureGraphic.png`), deep-audit R2a + fix round F3 (delta pass clean), deep-audit R2b (docs/assets/language/contract) verdict Pass, B1 (two-pane Albums on expanded+ windows, `isAlbumsTwoPane` helper, `albums_select_hint` in 20 locales, Licenses listing `runCatching`; 149 `@Test` across 14 files), A1 (Favorites auto-return, stacked large-font layouts, direct `PermissionRequired`, cached `ImageBitmap`, async Licenses listing, `theme_preset` fallback), C1 (two-pane selection hoisted to the shell, `selected` semantics on album rows, Licenses cancellation rethrow), D1 (deep-audit R3: two-pane split only when access is granted and photos are Ready non-empty, two-pane album header heading semantics, doc blockers; `docs/QA.md` manual QA checklist added), and P1a (small `TopAppBar` shell header fix, `GridSize` setting persisted as `grid_size`, Settings grid-size row + `ChoiceSheet`, pinch-to-resize on Photos/Favorites/album grids; 152 `@Test` across 14 files; 148 default strings = 113 translatable + 35 non-translatable + 1 plural; 19 locales at 113 + plural) and P1b (viewer tap-to-hide controls, **Open with** in photo details, version `1.0.1` / `10001`, `viewer_open_with` in 20 locales; 149 default strings = 114 translatable + 35 non-translatable + 1 plural; 19 locales at 114 + plural; 152 `@Test` across 14 files) are complete. 1.0.0 passed CI (149 tests, lint, release build; run `52879372377`) and its signed artifact was downloaded; the 1.0.1 changes are not yet built; next: CI build + release APK/AAB for 1.0.1 pending (user-triggered).

- [x] S1a Scaffold/config; S1b English strings.
- [x] S2a Pure data core + tests; S2b Nav/window/zoom + tests.
- [x] S3 Android data layer + Theme + MainActivity shell (S3a + S3b).
- [x] S4 Photos screen + shared components.
- [x] S5 Viewer screen.
- [x] S6 Albums + Album detail + Favorites screens.
- [x] S7 Settings, About, Licenses screens.
- [x] S8 Drawables/icon + fastlane text (store icons generated: `icon.png` + `featureGraphic.png`; `phoneScreenshots/` pending real device capture).
- [x] S9–S11 Locale batches (S9: 8 locales; S10: 5 locales; S11: 6 locales — all 19 translated locales complete, 20 locales total).
- [x] S12 Docs: README, CHANGELOG, docs/spec.md, docs/style-notes.md, THIRD-PARTY-NOTICES.md synced with `app/src/main/assets/licenses/THIRD-PARTY-NOTICES.txt`, fastlane text, `docs/PLAN.md`.
- [x] S13 Audits + fixes (complete; final verification covered by the deep-audit R1/R2 passes).
- [x] Deep-audit R1 + fix rounds F1/F2; test expansion (144 `@Test` across 14 files); locale QA round 2 (clean); fastlane store graphics (`icon.png` + `featureGraphic.png`).
- [x] Deep-audit R2a + fix round F3 (delta pass clean); deep-audit R2b (docs/assets/language/contract) verdict Pass.
- [x] B1 two-pane Albums (expanded+ windows; 149 `@Test` across 14 files; 143 default strings = 108 translatable + 35 non-translatable + 1 plural; 19 locales at 108 + plural).
- [x] A1 deferred-item fixes (Favorites viewer auto-return, large-font stacked layouts, direct `PermissionRequired` on `DENIED`, cached `ImageBitmap`, async license listing, `theme_preset` fallback; 144→148 `@Test`).
- [x] C1 hoisted two-pane selection in the `GalleryApp` shell with auto-clear, `selected` semantics on every album row, Licenses `CancellationException` rethrow.
- [x] P1a polish: shell top bar switched from `MediumTopAppBar` to the standard small `TopAppBar` in both BAR and RAIL branches (no blank expanded space); grid size setting (`SMALL` 80dp / `MEDIUM` 108dp / `LARGE` 140dp), persisted `grid_size`, Settings Appearance row + `ChoiceSheet`, pinch-to-resize thresholds 1.25 / 0.8 on Photos, Favorites, and Album detail grids (single-finger scroll unaffected); 5 new translated strings in all 20 locales; 149→152 `@Test`; docs synced (152 `@Test` across 14 files; 148 default strings = 113 translatable + 35 non-translatable + 1 plural; 19 locales at 113 + plural).
- [x] P1b polish: viewer tap-to-hide controls (`ZoomablePhoto(onSingleTap)` + `chromeVisible` `rememberSaveable` conditional `TopAppBar`, reset on photo change); **Open with** in the photo details sheet (`ACTION_VIEW` chooser with read grant, `viewer_open_with` in 20 locales); version `1.0.1` / `10001` with CHANGELOG `[1.0.1]` and `changelogs/10001.txt`; docs synced (149 default strings = 114 translatable + 35 non-translatable + 1 plural; 19 locales at 114 + plural; 152 `@Test`).
- [x] D1 deep-audit R3 fixes: `AlbumsTwoPane` splits only when access is granted and photos are `Ready` non-empty (otherwise full-width `AlbumsListContent` in every state), auto-clear keyed on the `Ready` photo list (empty included), two-pane album header `heading()` semantics, `AlbumRow` KDoc wording, PLAN/style-notes doc blockers, docs synced, and `docs/QA.md` manual QA checklist (linked from README/AGENTS).

`docs/spec.md` is the authoritative behavior specification derived from the implemented code (permissions/media access, photo model and MediaStore query, timeline, albums, favorites, image loading, navigation/routes, screens, theme, localization, persistence, accessibility, non-goals/known limitations). This plan keeps the original design intent and file map; where implementation details differ slightly, `docs/spec.md` and `docs/style-notes.md` describe the actual code. 1.0.0 passed CI (149 tests, lint, release build; run `52879372377`) and its signed artifact was downloaded; the 1.0.1 changes are not yet built; the repository is initialized and pushed; the local keystore exists (`keys/material-gallery/`); runtime/device QA and real device `phoneScreenshots/` are pending, and the fastlane store icon/feature graphic are generated.
