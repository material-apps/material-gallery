# Material Gallery — Behavior Specification

This document is the source of truth for the data, permission, storage, and UI behavior of Material Gallery, derived from the implemented code. 1.0.0 passed CI (tests, lint, release build; run `52879372377`); the 1.0.1 source changes have not been built in CI yet, and runtime/device behavior is not yet verified (CI-only build policy; no local Gradle wrapper).

## 1. Scope

- Offline, read-only, local photo browser. No network, no analytics, no background services.
- Version `1.0.1` / `versionCode 10001` (`appVersionName` / `appVersionCode` in `app/build.gradle.kts`).
- Declares only three photo-read permissions (never `INTERNET`, never write/delete storage).
- Screens: **Photos**, **Albums**, **Favorites**, **Settings** (top-level destinations) and **Viewer**, **Album detail**, **About**, **Licenses** (detail routes pushed above the shell).
- Pure Kotlin core (Android-free where noted): `data/Photo`, `data/Timeline`, `data/Albums`, `data/FavoritesCodec`, `data/MediaAccess`, `data/GallerySettings`, `data/ImageSizing`, `ui/nav/NavState`, `ui/nav/ViewerSelection`, `ui/viewer/ZoomMath`, `ui/WindowSize`, `ThemePresets`, `AppLocale`, covered by 152 `@Test` methods across 14 pure JVM JUnit files (CI-only; not run locally). Android glue: `GalleryRepository`, `ImageLoader`, `GalleryViewModel`, `PermissionSupport`, `SharedPrefsStore`, Compose UI.
- Persistence is `SharedPreferences` file `material_gallery_prefs`. No database, no file export/import, no disk cache.

## 2. Permissions & Media Access

Manifest declarations (`AndroidManifest.xml`):

| Permission | Notes |
|---|---|
| `android.permission.READ_MEDIA_IMAGES` | No maxSdkVersion. |
| `android.permission.READ_MEDIA_VISUAL_USER_SELECTED` | Android 14+ partial photo access. |
| `android.permission.READ_EXTERNAL_STORAGE` | `android:maxSdkVersion="32"`. |

No other permission is declared (no `INTERNET`, no write/delete, no camera, contacts, location, notifications).

Request list (`MediaPermissions.required(sdkInt)`):

| SDK | Permissions requested |
|---|---|
| `>= 34` | `READ_MEDIA_IMAGES`, `READ_MEDIA_VISUAL_USER_SELECTED` |
| `== 33` | `READ_MEDIA_IMAGES` |
| `<= 32` | `READ_EXTERNAL_STORAGE` |

Access resolution (`MediaPermissions.resolve(sdkInt, hasReadImages, hasVisualSelected, hasLegacyRead)`):

| SDK | Condition | State |
|---|---|---|
| `>= 34` | `READ_MEDIA_IMAGES` granted | `FULL` |
| `>= 34` | else `READ_MEDIA_VISUAL_USER_SELECTED` granted | `PARTIAL` |
| `>= 34` | neither | `DENIED` |
| `== 33` | `READ_MEDIA_IMAGES` granted | `FULL` |
| `== 33` | else | `DENIED` |
| `<= 32` | `READ_EXTERNAL_STORAGE` granted | `FULL` |
| `<= 32` | else | `DENIED` |

Runtime flow:

- `currentMediaAccess(context)` checks all three runtime permissions and passes the results to `resolve` with `Build.VERSION.SDK_INT`.
- `rememberMediaAccessHandle()` remembers the state and recomputes it on every `Lifecycle.Event.ON_RESUME` (returns from the permission dialog or system settings); it also exposes `refresh`.
- `GalleryRoot` launches `ActivityResultContracts.RequestMultiplePermissions()` with `required(Build.VERSION.SDK_INT)`; its result callback refreshes the access handle and always calls `viewModel.onAccessChanged(currentMediaAccess(context), forceReload = true)`, so a dialog result force-reloads (including a `PARTIAL` → `PARTIAL` reselection).
- `LaunchedEffect(access)` calls `viewModel.onAccessChanged(access)`: on `DENIED` any active load is cancelled and `PhotosState` becomes `Idle`; when access is non-denied, an access-level change cancels an in-flight load and reloads with `force = true, clearExisting = true`, so the previous access level's list is dropped and `Loading` is shown. A same-access forced reload (e.g. `forceReload = true` from the permission dialog result) keeps a `Ready` list visible. If access changed, or photos are `Idle`/`Error`, photos are refreshed with `force = true`.
- `ON_RESUME` also calls `viewModel.onResume()` → `refresh(force = false)`: with access non-denied it loads when photos are `Idle`/`Error` or when the 30s freshness window (`RefreshWindowMillis = 30_000`) has elapsed since the last successful load; a `Ready` list stays visible while refreshing; an unforced call while a load job is active returns without restarting; a forced call cancels and restarts the active job (never dropped); `retry()` forces a reload.
- Refresh states (`refresh(force, clearExisting = false)`): by default a previous `Ready` list stays visible while refreshing, and `clearExisting = true` (access-level change) drops it so `Loading` is shown; `Loading` is shown only when there is no data; a failed load keeps the previous list if data existed, otherwise sets `Error`. Cancelled loads (access revoked or restarted forced load) rethrow `CancellationException` so they cannot overwrite `Idle` with `Error`.
- `DENIED` surfaces: Photos, Albums, Favorites, and Album detail render `PermissionRequired` full screen: icon, title, explanation, **Allow access** button (fires the permission request above), **Open settings** text button (opens `Settings.ACTION_APPLICATION_DETAILS_SETTINGS` for the package, failures ignored), and a privacy note. Each screen calls `PermissionRequired` directly with its own `modifier` (no extra wrapper `Box`; `PermissionRequired` applies `fillMaxSize` itself). There is no `shouldShowRequestPermissionRationale` tracking; both actions are always offered.
- `PARTIAL`: the Photos timeline shows a full-width banner above the grid ("Showing only the photos you selected.") with a **Manage selection** action that re-invokes the same permission request (`required(sdkInt)`; for API 34+ this includes `READ_MEDIA_VISUAL_USER_SELECTED` so the system can offer selected/all photos). With an empty `Ready` list under `PARTIAL`, the Photos screen still shows the banner + **Manage selection** above the empty state (`photos_empty_title`/`photos_empty_body`); under `FULL` the empty state fills the screen alone. Albums, Favorites, and Album detail do not show the partial banner; they show whatever photos are readable. At large font scale (`fontScale >= 1.5`) the banner stacks its 3-line text above a right-aligned **Manage selection** button (`Box` with `Alignment.CenterEnd`); below that threshold the text and button share a single row.
- The Viewer route has no permission UI of its own; if its resolved list is empty it shows a state based on `PhotosState` (see §9 Viewer).
- Media access is read-only: the app only calls `ContentResolver.query`, `ContentResolver.loadThumbnail`, and `ContentResolver.openInputStream`. It never calls insert/update/delete, never opens output streams, and never writes to media storage. Sharing uses the read-only `MediaStore` content URI (see §9).

## 3. Photo Model & MediaStore Query

`Photo` (`data/Photo.kt`):

| Field | Type | Meaning |
|---|---|---|
| `id` | `Long` | MediaStore `_id`; also favorite identity. Non-positive ids are dropped. |
| `uri` | `String` | `content://media/external/images/media/<id>` (`photoContentUri(id)`). |
| `displayName` | `String` | `_display_name`, empty when null. |
| `dateMillis` | `Long` | `DATE_TAKEN` ms if positive, else `DATE_ADDED` s × 1000 if positive and no overflow, else `0` (undated). |
| `widthPx`, `heightPx` | `Int` | Clamped to `>= 0` (null → 0). |
| `sizeBytes` | `Long` | Clamped to `>= 0` (null → 0). |
| `bucketId`, `bucketName` | `String` | Bucket columns, empty when null. |
| `mimeType` | `String` | MIME column, empty when null. |

`photoFromColumns(...)` returns null when `id == null || id <= 0`; missing string columns become `""`; missing/negative numeric dimensions/size become 0; date fallback as above, with the `date_added` multiplication guarded by `dateAddedSeconds <= Long.MAX_VALUE / 1000`.

`GalleryRepository.loadPhotos()`:

- Runs on `Dispatchers.IO`.
- Collection: API 29+ `MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)`; API 26–28 `MediaStore.Images.Media.EXTERNAL_CONTENT_URI`. Because the `Images.Media` collection is used, only images are returned (no video/audio).
- Projection (exact order): `_id`, `_display_name`, `datetaken`, `date_added`, `width`, `height`, `_size`, `bucket_id`, `bucket_display_name`, `mime_type`.
- Selection, selection args, and sort order are all `null`; filtering (id validity) and sorting happen in memory.
- Cursor columns are read null-safely by column index (`getColumnIndex` may be `< 0` → null); each row maps through `photoFromColumns` and invalid rows are skipped.
- Results are ordered by `sortPhotosNewestFirst`: `dateMillis` descending, tie-break `id` descending.
- A `SecurityException` from the query propagates unchanged. The ViewModel catches non-cancellation failures and sets `PhotosState.Error` (cancellation is rethrown so a revoked-access cancel cannot flip `Idle` to `Error`).

Photos states (`PhotosState`): `Idle`, `Loading`, `Ready(photos)`, `Error`.

## 4. Timeline

Pure `buildTimeline(photos, zone)` (`data/Timeline.kt`):

- Empty input → empty list.
- Photos with `dateMillis <= 0` are collected separately as undated.
- Dated photos are grouped by `(year, monthValue)` of `Instant.ofEpochMilli(dateMillis).atZone(zone)`, using a `LinkedHashMap`, so sections appear in first-appearance order and each section preserves input order.
- A single undated section with `year = 0, month = 0` is appended last when non-empty.
- Callers pass the repository's newest-first list, so sections normally come out newest-first. The Photos screen computes `val zone = ZoneId.systemDefault()` and calls `remember(photos, zone) { buildTimeline(photos, zone) }`, so a timezone change rebuilds timeline sections on the next composition.

Rendering (`PhotosScreen.TimelineGrid`):

- One `LazyVerticalGrid` with `GridCells.Adaptive(minSize = gridMinCellFor(gridSize))` and 2dp horizontal/vertical spacing. `GridSize` sets the minimum tile width: `SMALL` 80dp, `MEDIUM` 108dp (default), `LARGE` 140dp.
- Grid pinch (`Modifier.gridPinchToResize`, shared with Favorites and Album detail): two-finger pinch out (spread, accumulated zoom ≥ 1.25) steps to `gridSize.larger()`, pinch in (accumulated zoom ≤ 0.8) steps to `gridSize.smaller()`; the accumulator resets after each step and unchanged end steps are no-ops. Single-finger scrolling is unaffected (the detector only acts with two or more pressed pointers); pointer events are read in the `PointerEventPass.Initial` pass inside an `awaitEachGesture` loop so the grid scrollable cannot steal a pinch, and changes are consumed only while 2+ pointers are down and a zoom/pan change occurred (after a 1.25 / 0.8 accumulated-zoom step threshold, resetting accumulation), so single-finger scrolls/taps remain unconsumed (no `isConsumed` check). A change calls the shell-provided `onGridSizeChange` which persists `gridSize` via `GalleryViewModel.updateSettings`.
- If access is `PARTIAL`, a full-span banner item is first.
- Each section is a full-span item (key `month-<year>-<month>`) followed by its photos as items keyed by `photo.id`.
- Month header: undated `(0,0)` (or any section with `year == 0 || month == 0`) shows `month_unknown` ("Unknown date"). Otherwise the label is `SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "yMMMM"), locale)` on `Calendar.clear(); set(year, month - 1, 1)` in `ZoneId.systemDefault()` (`Calendar.getInstance(TimeZone.getTimeZone(zone))`). The label `remember` is keyed on `(year, month, locale, zone)`, so a timezone change rebuilds month headers. Style `titleMedium`; padding start/end 16dp, top 16dp, bottom 8dp.
- Tile click maps the photo id to its index in the full sorted photo list and opens `Viewer(PHOTOS, index)`.

## 5. Albums

Pure logic (`data/Albums.kt`):

- `buildAlbums(photos, fallbackName)`: empty → empty. Groups by `bucketId` in a `LinkedHashMap` (first-seen bucket order). Cover = first photo of the bucket in input order. Name = cover `bucketName` if non-blank, otherwise `fallbackName`. Count = bucket size. Sort: count descending, then name ascending with `String.CASE_INSENSITIVE_ORDER`, then `bucketId` ascending.
- `photosInAlbum(photos, bucketId)`: filters photos of that bucket preserving input order (newest-first when fed the sorted list).
- Fallback name is the localized `album_unknown_name` ("Unknown album").

Albums screen:

- Same permission/loading/error dispatch as Photos (`PermissionRequired`, `LoadingState`, `ErrorState` with retry).
- Ready with no albums → `EmptyState` (icon `ic_photo_album`, `albums_empty_title`/`albums_empty_body`).
- Otherwise a centered `LazyColumn` filling the width and capped at `ExpandedContentMaxWidth = 840dp`; each album is a stock `ListItem` keyed by `bucketId`: 56dp cover box clipped to `shapes.small` (8dp) with `surfaceContainerHighest` background and a decorative `AsyncThumbnail` (`contentDescription = null`); headline album name (2 lines, ellipsis); supporting localized plural `album_photo_count` ("%1$d photo(s)"); row clickable with `Role.Button` and a stock ripple. In single-pane mode (compact/medium) the click opens `DetailRoute.Album(bucketId)`; in two-pane mode it calls the shell-owned `onSelectAlbum(album.bucketId)`.
- Row colors: unselected rows use stock `ListItemDefaults.colors()`; the selected row (two-pane, `album.bucketId == selectedAlbumId`) uses `ListItemDefaults.colors(containerColor = secondaryContainer, headlineColor = onSecondaryContainer, supportingColor = onSecondaryContainer)`. Every row (`AlbumRow(isSelected)`) also sets the `selected` semantics property (`Modifier.semantics { selected = isSelected }`) alongside the clickable `Role.Button`, so selection is not color-only and is exposed to accessibility services.

Two-pane Albums (expanded and wider):

- `isAlbumsTwoPane(size) = size.isExpanded`, so expanded (840–1199dp), large (1200–1599dp), and extra-large (≥ 1600dp) windows use `AlbumsTwoPane`; compact and medium keep the single-pane `AlbumsScreen` list with the pushed `DetailRoute.Album(bucketId)` detail route.
- Single-pane fallback: the two-pane split renders only when access is not `DENIED` and photos are `Ready` with a non-empty list. `DENIED`, `Idle`/`Loading`, `Error`, or an empty `Ready` list render the full-width single-pane `AlbumsListContent` instead (the permission prompt, loading, error, or empty state once — no `albums_select_hint` and no duplicate permission UI).
- Layout: a `Row` with a fixed 360dp (`AlbumsListPaneWidth`) start-side list pane containing `AlbumsListContent` (same permission/state dispatch and list as the single-pane screen), a stock `VerticalDivider`, and a weighted end-side detail pane.
- Selection state is held by the app shell (`GalleryApp`: `var selectedAlbumId by rememberSaveable { mutableStateOf<String?>(null) }`, `null` initially) and threaded through `TopLevelShell` → `TopLevelContent` to `AlbumsTwoPane` (`selectedAlbumId`, `onSelectAlbum`) in both `BAR` and `RAIL` branches; `AlbumsTwoPane` itself holds no selection state, so the selection survives opening the Viewer and activity recreation. Tapping an album row selects it in the left pane without pushing a route.
- Auto-clear: `AlbumsTwoPane` reads `readyPhotos = (photosState as? PhotosState.Ready)?.photos` and, when non-null, runs `LaunchedEffect(readyPhotos, selectedAlbumId)` calling `onSelectAlbum(null)` when `selectedAlbumId != null` and no `readyPhotos` entry has `bucketId == selectedAlbumId`; keying on the `Ready` list means an empty `Ready` list still clears a stale selection, and a selected album that disappears from the loaded photos returns to the hint instead of showing `album_not_found`.
- Right pane with no selection: centered `albums_select_hint` ("Select an album to view its photos.") in `bodyLarge`, `onSurfaceVariant`, `TextAlign.Center`, with 24dp padding.
- Right pane with a selection: `AlbumDetailContent(albumId, ..., gridSize, onGridSizeChange, showTitle = true)`. While the album exists (`Ready` and `photosInAlbum` non-empty) a `titleLarge` single-line ellipsized album name header (start/end 16dp, top 16dp, bottom 8dp padding; `semantics { heading() }`) sits above the state/grid body, which fills the remaining height; otherwise the shared body dispatch renders directly (the auto-clear above normally returns a vanished selected album to the hint before `album_not_found` is shown).
- A photo tile tap in the right pane pushes `Viewer(ALBUM, index, albumId)` with the selected album id.

Album detail:

- `AlbumDetailScreen` is the detail route with its own `TopAppBar`: back arrow content description `nav_back`, title = album name, 1 line ellipsis. Its body is the shared `AlbumDetailContent` (`showTitle = false`) in a `Box` padded by the Scaffold inner padding and filling the size.
- Title resolution (top bar and two-pane header): the first album photo's `bucketName` (blank → `album_unknown_name`); when there are no album photos the title is `album_unknown_name`. The title is recomputed from current `Ready` photos on each composition.
- Body dispatch (`AlbumDetailContent`): access `DENIED` → `PermissionRequired`; `Idle`/`Loading` → `LoadingState`; `Error` → `ErrorState`; `Ready` with no photos for the album → centered `album_not_found` ("This album is no longer available."); otherwise the same adaptive grid (current `gridSize` minimum: 80/108/140dp, 2dp gaps, pinch-to-resize) of `photosInAlbum(readyPhotos, bucketId)` in input order (newest-first), no month headers.
- Tile click passes the photo's index within the album list and opens `Viewer(ALBUM, index, bucketId)`.
- Album detail requires photos to be `Ready`; if the album disappears the title falls back to the unknown name (the two-pane header is hidden, and in the two-pane layout the shell selection auto-clears back to the `albums_select_hint`).

## 6. Favorites

Pure `FavoritesCodec`:

- `encode(ids)`: keep ids `> 0`, sorted ascending, joined by `,`.
- `decode(raw)`: null/blank → empty set; split on `,`, trim each, `toLongOrNull`, keep `> 0`, return as `Set<Long>`. Malformed entries are ignored.

Storage and state:

- Persisted in `SharedPreferences` key `favorites` of `material_gallery_prefs` as the encoded CSV string.
- `GalleryViewModel` loads the set once at construction into `favoriteIds: StateFlow<Set<Long>>`.
- `toggleFavorite(id)`: removes `id` if present, otherwise adds it; writes the encoded set immediately and updates the flow.

UI:

- Favorites screen has the same permission/loading/error dispatch. In `Ready`, photos are filtered by `it.id in favoriteIds` preserving the loaded (newest-first) order; no timeline headers. Favorite IDs with no currently readable photo are omitted. Empty result → `EmptyState` (icon `ic_favorite`, `favorites_empty_title`/`favorites_empty_body`). Otherwise an adaptive grid using the current `gridSize` minimum cell width with pinch-to-resize (same thresholds as Photos), keyed by photo id; tile index is the index in the filtered list and opens `Viewer(FAVORITES, index)`.
- Viewer: the top-bar favorite action shows `ic_favorite_filled` when the current photo's id is in `favoriteIds` (content description `viewer_action_unfavorite` "Remove from favorites") or `ic_favorite` otherwise (`viewer_action_favorite` "Add to favorites"); clicking calls `toggleFavorite(currentPhoto.id)`. When the Favorites viewer's resolved list becomes empty while `PhotosState` is `Ready` (the last favorite was removed), the Viewer auto-returns to the Favorites screen instead of showing "unavailable".

## 7. Image Loading

No third-party image library. `ImageLoader(ContentResolver)` (`data/ImageLoader.kt`) owns one in-memory `LruCache<String, Bitmap>`.

Cache:

- Key: `"$uri@$targetPx"` (URI string + `@` + requested pixel size).
- `sizeOf`: `bitmap.allocationByteCount / 1024`, minimum 1 (KB units).
- Maximum size in KB: `(Runtime.maxMemory / 1024 / 8)` clamped to `4 * 1024 .. 48 * 1024` (4–48 MB).

Thumbnails (`ThumbnailPx = 320`):

- `loadThumbnail(uri, targetPx = 320)`: returns a cache hit immediately; otherwise on `Dispatchers.IO` re-checks the cache, then:
  - API 29+: `contentResolver.loadThumbnail(uri, Size(targetPx, targetPx), null)` inside `runCatching`; if it throws or returns null, falls back to `decodeSampledBitmap(uri, targetPx)`.
  - API 26–28: always `decodeSampledBitmap(uri, targetPx)`.
- Non-null bitmaps are inserted into the cache; null results are returned as null.
- `cachedThumbnail(uri, targetPx = 320)` exposes a synchronous cache check for initial composition state.

Full images (`FullImageMaxPx = 1920`):

- `loadFullImage(uri, maxPx = 1920)` runs `decodeSampledBitmap(uri, maxPx)` on `Dispatchers.IO`. Full images are NOT placed in the `LruCache`; each `ZoomablePhoto` holds its bitmap only while composed (pager `beyondViewportPageCount = 1`).

`decodeSampledBitmap(uri, maxPx)` (all errors → null, never throws):

1. Bounds decode: `inJustDecodeBounds = true` from `openInputStream`; invalid bounds (`width <= 0 || height <= 0`) → null.
2. Real decode: `inSampleSize = sampleSizeFor(width, height, maxPx)`, `inPreferredConfig = ARGB_8888`.
3. EXIF orientation: reads `ExifInterface.TAG_ORIENTATION` from a fresh input stream (defaults to `ORIENTATION_NORMAL` on error) and applies the matching `Matrix` before returning: flip horizontal, rotate 180, flip vertical, transpose (rotate 90 + flip X), rotate 90, transverse (rotate -90 + flip X), rotate 270. Identity returns the bitmap unchanged; a new bitmap is created with `filter = true` and the original is recycled when different.

`sampleSizeFor(width, height, maxPx)` (`data/ImageSizing.kt`):

- Non-positive width, height, or `maxPx` → 1.
- Otherwise doubles a power of two from 1 while `sample <= (1 shl 29)` and `width / sample > maxPx || height / sample > maxPx`; returns the resulting power of two (upper bound `1 shl 30`).

Composable behavior:

- `AsyncThumbnail` (used by grid tiles and album covers): initial state `Loaded(cachedThumbnail)` if cached, else `Loading`; `produceState` keyed on `photo.id` first re-checks `cachedThumbnail` for the current URI (cache hit → `Loaded` and early return, otherwise `Loading` → `loadThumbnail` → `Loaded`/`Failed`), so a reused composition never shows the previous photo's thumbnail; `Loaded` caches the `Bitmap.asImageBitmap()` wrapper with `remember(current.bitmap)` and draws it with `ContentScale.Crop` and the optional `contentDescription` parameter (default `null`); `Failed` shows `ic_broken_image` (32dp, `onSurfaceVariant`); `Loading` leaves the tile/cover placeholder visible. `PhotoTile` passes `contentDescription = null` to the thumbnail and puts `photo_content_description` ("Photo, %1$s" with `displayName`) on the clickable tile node; album cover thumbnails are decorative (`contentDescription = null`).
- `ZoomablePhoto`: initial `Loading`, loads via `loadFullImage` keyed on `photo.id`; loading shows a `CircularProgressIndicator` with content description `viewer_loading`; failure shows `ic_broken_image` (48dp), `viewer_load_error` ("Couldn't open this photo"), and a retry `TextButton` (`action_retry`) that re-attempts the decode; loaded shows the bitmap `ContentScale.Fit` with the photo content description and zoom/pan transforms.
- All failures degrade to null/placeholder; no crash on unreadable or missing media.

## 8. Navigation & Routes

Pure `NavState` (`ui/nav/NavState.kt`):

- `TopLevel` keys: `photos`, `albums`, `favorites`, `settings` (default `PHOTOS`).
- `ViewerSource`: `PHOTOS`, `FAVORITES`, `ALBUM`.
- `DetailRoute` keys:

| Route | Key format | Parse rules |
|---|---|---|
| `About` | `about` | exact match |
| `Licenses` | `licenses` | exact match |
| `Album(bucketId)` | `album:<bucketId>` | `startsWith("album:")`, remainder used verbatim (may be empty) |
| `Viewer(source, startIndex, albumId?)` | `viewer:<SOURCE>:<startIndex>:<albumId or empty>` | `startsWith("viewer:")`, `split(":", limit = 4)` must yield 4 parts, source must be a `ViewerSource` name, `startIndex` must parse as `Int >= 0`, empty albumId → `null` |

- `DetailRoute.fromKey`: returns null for unknown/malformed keys.
- `NavState(top, details)`:
  - `currentDetail` = last detail or null; `canGoBack` = details non-empty.
  - `selectTop(level)` = `NavState(top = level)` (always clears the detail stack).
  - `push(route)` appends; `back()` pops the last detail or returns null at root.
  - `toKeys()` = `[top.key] + details.map { it.key }`; `fromKeys(keys)` returns null when null/empty, the first key is not a valid `TopLevel`, or any detail key is invalid; otherwise the restored state.
- Save/restore: `rememberSaveable(stateSaver = listSaver)` with `toKeys`/`fromKeys`, falling back to `NavState()` on restore failure.
- System back: `BackHandler(enabled = nav.canGoBack)` pops one route. Detail back callbacks use `backFrom(detail)`, which only pops when `nav.currentDetail == detail` so a double tap during the exit transition cannot pop two levels. `LicensesScreen` installs its own inner `BackHandler`: back clears the selected license document if one is open, otherwise pops the route.

Push points:

- Photos tile → `Viewer(PHOTOS, index)`; Albums row → `Album(bucketId)`; Album detail tile → `Viewer(ALBUM, index, bucketId)`; Favorites tile → `Viewer(FAVORITES, index)`; Settings About row → `About`; About Licenses row → `Licenses`.
- `viewerPhotos(source, photos, favoriteIds, albumId)` resolves the pager list preserving input order: `PHOTOS` = all photos; `FAVORITES` = photos whose id is in `favoriteIds`; `ALBUM` = `photosInAlbum(photos, albumId)` (empty when `albumId == null`). The list is recomputed from current `Ready` photos each composition; `startIndex` is coerced into `0..lastIndex` when creating the pager.

Window-size navigation mode:

- `WindowSize.fromWidthDp`: Compact `< 600dp`, Medium `600–839dp`, Expanded `840–1199dp`, Large `1200–1599dp`, Extra-large `>= 1600dp`; `isExpanded` is true from Expanded up. `rememberWindowSize()` reads `LocalConfiguration.screenWidthDp`.
- `navModeFor`: Compact → `BAR`; Medium and wider → `RAIL`.
- `TopLevelShell` (`BAR`): `Scaffold` with the standard small `TopAppBar` (title from `tab_*`, single-line ellipsized, `heading()` semantics) and `NavigationBar` with a `NavigationBarItem` per `TopLevel` (icon + label, selected state).
- `TopLevelShell` (`RAIL`): `Row` with `NavigationRail` (safe-drawing start/vertical insets) containing `NavigationRailItem`s, plus a column with the small `TopAppBar` (same title) and content padded for end/bottom safe-drawing insets.
- Detail routes render their own full-screen `Scaffold` with a top app bar (back arrow + title) and no bar/rail.
- Route transitions (`AnimatedContent` over `NavState`): detail count increase → forward fade+scale 420ms (`FastOutSlowInEasing`, incoming scale 0.94→1, outgoing 1→0.98); detail count decrease → back 360ms (incoming 0.98→1, outgoing 1→0.94); same detail count with changed top tab → fade 180ms; otherwise forward. A root `Surface` painted `colorScheme.surface` sits behind transitions.

## 9. Screens

### Photos

Covered in §4. Top-level states: access `DENIED` → `PermissionRequired`; `Idle`/`Loading` → `LoadingState`; `Error` → `ErrorState` (retry); `Ready` empty → `EmptyState` (icon `ic_photo_library`, `photos_empty_title`/`photos_empty_body`), with the partial-access banner + **Manage selection** above it when access is `PARTIAL`; `Ready` non-empty → `TimelineGrid` (with partial-access banner when `PARTIAL`). Top bar title `tab_photos` from the shell.

### Viewer

- Empty resolved list: `Scaffold` with back button and a state based on `PhotosState`: `Idle`/`Loading` → `LoadingState`; `Error` → `ErrorState` (retry); `Ready` → centered `viewer_unavailable` text. Exception: the Favorites viewer (`ViewerSource.FAVORITES`) auto-returns to Favorites via `backFrom(detail)` when its resolved list is empty and `PhotosState` is `Ready` (e.g. after unfavoriting the last favorite), so `viewer_unavailable` is never left on screen for Favorites; `PHOTOS` and `ALBUM` viewers do not auto-pop.
- Otherwise `rememberPagerState(initialPage = startIndex.coerceIn(0, lastIndex), pageCount = photos.size)` and `HorizontalPager` with `userScrollEnabled = !zoomed`, `beyondViewportPageCount = 1`, `key = photo.id`, each page a `ZoomablePhoto`.
- Top app bar: back button (`ic_arrow_back`, `nav_back`); title = date of the current photo in `DateFormat.getDateInstance(MEDIUM, locale)`, or `viewer_date_unknown` ("Unknown date") when undated or no current photo; actions (only when a current photo exists): favorite toggle, info (`ic_info`, `viewer_action_info`), share (`ic_share`, `viewer_action_share`). The bar is conditionally composed from `chromeVisible` (a `rememberSaveable` boolean, default `true`): a single tap on the photo toggles it (`ZoomablePhoto(onSingleTap = ...)` hides the controls; another tap shows them again), and the photo-change effect resets it to `true` (`LaunchedEffect(currentPhoto?.id) { zoomed = false; chromeVisible = true }`). Double-tap zoom still works (`detectTapGestures` invokes `onTap` only for single taps after the double-tap timeout); system Back still pops the viewer. The empty-list viewer keeps its own back-only top bar.
- Zoom math constants: `MinZoom = 1f`, `MaxZoom = 5f`, `DoubleTapZoom = 2.5f`, `ZoomEpsilon = 0.001f`; `isZoomed = scale > 1f + ZoomEpsilon`.
  - `clampScale`: NaN → 1, otherwise clamp to 1..5.
  - Max offset per axis uses the fitted (`ContentScale.Fit`) content rectangle centered in the view: `maxOffsetX = max(0, clampScale(scale) * max(0, contentWidth) - max(0, viewWidth)) / 2` (and analogously for Y with `contentHeight`/`viewHeight`); `contentWidth`/`contentHeight` default to the view dimensions. `clampOffsets` clamps x/y to `±maxOffset`, turns NaN offsets into 0, and returns zero offsets when either view dimension is not positive.
  - `fittedContentWidth`/`fittedContentHeight(imageWidth, imageHeight, viewWidth, viewHeight)`: `fit = min(viewWidth / imageWidth, viewHeight / imageHeight)`, content size `imageWidth * fit` / `imageHeight * fit`; returns `max(0, viewWidth)` / `max(0, viewHeight)` when any input is non-positive.
  - `applyTransform(state, zoomChange, panX, panY, centroidX, centroidY, viewW, viewH, contentW, contentH)`: non-finite or `<= 0` zoomChange → 1; non-finite centroid → view center; `newScale = clamp(oldScale * zoomChange)`, `ratio = newScale / oldScale`, `raw = oldOffset * ratio + (centroid - center) * (1 - ratio) + pan`, then `clampOffsets` against the content bounds. The point under the centroid stays fixed on screen.
  - `applyDoubleTap`: if already zoomed (after clamping) → identity `ZoomState()`; otherwise scale `2.5f` with offsets `(tap - center) * (1 - 2.5f)` clamped to the content bounds (non-finite tap → center).
  - `settle`: scale clamped; `scale <= 1 + 0.001` → identity; else clamped scale with NaN offsets → 0.
- Gesture handling (`ZoomablePhoto`): only events with two or more pressed pointers or while zoomed are transformed; already-consumed events skipped; requires a valid centroid and positive view size; a gesture starts consuming only after accumulated pan exceeds `touchSlop` or accumulated zoom differs from 1 by more than `ZoomGestureSlop = 0.02f`; transformed events are consumed (so the pager does not steal pans), while unzoomed single-finger drags remain unconsumed for paging. Double tap uses `detectTapGestures`. Pan and double-tap clamps use the fitted content size of the loaded bitmap (`fittedContentSize` falls back to view size when no bitmap is loaded).
- Zoom is re-clamped on size change: `onSizeChanged` saves the view size and, when a bitmap is loaded and both dimensions are positive, re-runs `clampOffsets` using the fitted content size.
- Zoom resets when the page changes: `ZoomablePhoto` keys zoom state on `photo.id` and `ViewerScreen` clears its local `zoomed` flag whenever `currentPhoto?.id` changes.
- Share: `ACTION_SEND` intent with `type = photo.mimeType` (or `"image/*"` when blank), `EXTRA_STREAM = Uri.parse(photo.uri)` (read-only MediaStore URI), `FLAG_GRANT_READ_URI_PERMISSION` on the send intent and the chooser (`Intent.createChooser` with title `viewer_share_chooser`); launch failures ignored.
- Open with: `openWith(context, photo)` builds `Intent(Intent.ACTION_VIEW)` with `setDataAndType(Uri.parse(photo.uri), photo.mimeType.ifBlank { "image/*" })` and `FLAG_GRANT_READ_URI_PERMISSION`, wraps it in `Intent.createChooser(view, viewer_open_with)` with the same read-grant flag, and starts it inside `runCatching` (launch failures ignored). The details sheet's full-width `OutlinedButton` (`viewer_open_with`) launches it and dismisses the sheet.
- Details sheet (`PhotoInfoSheet`): stock `ModalBottomSheet` (default drag handle) when shown; content is a scrollable `Column` (`verticalScroll(rememberScrollState())`, start/end/bottom 24dp padding) so it stays usable at large font scales; title = `displayName` if non-blank else `viewer_info_title` ("Details"), 2-line ellipsis; rows (`InfoRow`) at `LocalDensity.current.fontScale >= 1.5` stack as a full-width `Column` (vertical 8dp padding): label `bodyMedium` `onSurfaceVariant` 2-line ellipsis above value `bodyMedium` `onSurface` 3-line ellipsis (text semantics read label then value); below that threshold they are a two-column `Row`: label `bodyMedium` `onSurfaceVariant` 2-line ellipsis (`weight(1f)`), 16dp spacer, value `bodyMedium` `onSurface` `TextAlign.End` 2-line ellipsis (`weight(1.4f)`):
  - Album: `bucketName` if non-blank else `album_unknown_name`.
  - Date taken: `DateFormat.getDateTimeInstance(MEDIUM, SHORT, locale)` if `dateMillis > 0`, else `viewer_date_unknown`.
  - Dimensions: `viewer_dimensions_value` `"%1$d × %2$d"` with `widthPx`, `heightPx` (non-translatable).
  - Size: `Formatter.formatShortFileSize(context, sizeBytes)`.
  - Type: `mimeType` if non-blank else `"-"`.
  - The name is the sheet title (no separate name row).
  - Below the rows: a 16dp `Spacer` and a full-width `OutlinedButton` labelled `viewer_open_with` ("Open with") that calls `openWith(context, photo)` and then `onDismiss()`.
  - Sheet visibility is `rememberSaveable` and shown only when a current photo exists.

### Albums

Covered in §5. Top bar title `tab_albums` from the shell. Compact and medium windows show the single-pane `AlbumsScreen` list and push `DetailRoute.Album(bucketId)` on row tap. Expanded and wider windows (≥ 840dp) show `AlbumsTwoPane`: left 360dp album list with the selected row in `secondaryContainer`/`onSecondaryContainer`, a stock `VerticalDivider`, and a right detail pane showing a `titleLarge` album header + grid or the centered `albums_select_hint` when nothing is selected. The split renders only when access is granted and photos are `Ready` and non-empty; otherwise the full-width single-pane `AlbumsListContent` shows the permission/loading/error/empty state once (no hint, no duplicate permission UI). Selection is held by the app shell (`rememberSaveable`), survives opening the Viewer and activity recreation, and auto-clears to the hint when the selected album is no longer present (keyed on the `Ready` photo list, including an empty list; the selected row exposes the `selected` semantics property, not color-only); the two-pane album header is a heading; a photo tap pushes `Viewer(ALBUM, index, albumId)`.

### Favorites

Covered in §6. Top bar title `tab_favorites` from the shell.

### Settings

Centered scrollable column capped at 840dp, 16dp horizontal and vertical padding, 24dp between sections. Three sections:

1. **Appearance**
   - **Dark theme** row: value = current mode label (`dark_system`/`dark_light`/`dark_dark`); opens a `ChoiceSheet` with System default, Light, Dark; selecting persists and closes.
   - **Dynamic color** switch: `Dynamic color` with supporting line `setting_dynamic_color_desc` when `Build.VERSION.SDK_INT >= 31`, otherwise `setting_dynamic_color_unavailable` ("Requires Android 12 or newer"); `checked = dynamicActive` (`dynamicColor && API >= 31`) and enabled only on API 31+, so on API < 31 the switch is unchecked and disabled with the unavailable supporting text; toggling updates `dynamicColor`.
   - **Theme color** row: trailing 24dp `SeedSwatch`; value = localized preset name or `theme_custom` ("Custom") when the seed is not a preset; supporting line = `setting_theme_color_desc` when enabled or `setting_theme_color_disabled` ("Turn off dynamic color to choose a color."); enabled only when not (`dynamicColor && API >= 31`) — enabled on API < 31; opens `ThemePresetSheet` (title, subtitle, horizontally scrolling 22-preset `LazyRow`, selected ring + `selectableGroup`, radio role). Selecting a preset sets `themeSeedArgb = seed` and `dynamicColor = false`, then closes.
   - **Grid size** row (Appearance card bottom, after Theme color): title `setting_grid_size` ("Grid size"), supporting `setting_grid_size_desc` ("Size of photo tiles in grids."), value = label for `settings.gridSize` (`grid_size_small`/`grid_size_medium`/`grid_size_large`); opens a `ChoiceSheet` listing `GridSize.entries` Small/Medium/Large; selecting persists `settings.copy(gridSize = it)` and closes. The setting applies to the Photos, Favorites, and Album detail grids and is persisted under `grid_size`.
2. **Language**
   - **Language** row: value = localized language name (`language_system` for system, else the option's own-language `language_option_*`; fallback English). Opens a `ChoiceSheet` with options in this exact order: System default, English, العربية, বাংলা, 简体中文, 繁體中文, Nederlands, Français, Deutsch, हिन्दी, Indonesia, Italiano, 日本語, 한국어, Polski, Português, Русский, Español, Türkçe, اردو, Tiếng Việt (System, `en`, `ar`, `bn`, `zh-CN`, `zh-TW`, `nl`, `fr`, `de`, `hi`, `id`, `it`, `ja`, `ko`, `pl`, `pt`, `ru`, `es`, `tr`, `ur`, `vi`). Selecting closes the sheet, calls `AppLocale.select(context, tag)` (persists and applies), updates settings `appLocale`, and calls `activity.recreate()` on API < 33 (on Android 13+ the platform `LocaleManager` recreates the activity itself).
3. **About**
   - **About Material Gallery** row pushes `DetailRoute.About`.

### About

- Top app bar: title `screen_about` (heading semantics), back arrow.
- Header: 72dp `ic_material_apps` bitmap clipped to `shapes.large`; app name `headlineMediumEmphasized`; tagline `about_tagline`; "Version %1$s" from `PackageManager.versionName` (hidden if null/blank).
- Sections and rows (using the segmented settings cards):
  - Privacy: **Privacy policy** row opens a stock `AlertDialog` with title `privacy_title` and scrollable `privacy_body` (`bodyMedium`, `onSurfaceVariant`) plus a **Close** button. **Source code** row opens the GitHub URL in the platform browser. **Licenses** row pushes `DetailRoute.Licenses`.
  - Support: **Report an issue** row opens the GitHub issues URL.
  - **More Material Apps** card: 28dp `extraLarge` `surfaceContainerLow` clickable card with 48dp mark, title/description, `ic_open_in_new`; opens the organization URL.
  - Contact: **GitHub** row (source URL) and **Email** row (`mailto:` URL).
  - **App license** card: title + `license_gpl` supporting text (non-clickable).
  - Centered `about_copyright` footer in `labelMedium`, `onSurfaceVariant`.
- Links go through `LocalUriHandler.openUri` wrapped in `runCatching` (failures ignored). Privacy dialog visibility is `rememberSaveable`.

### Licenses

- Lists every `.txt` asset in `assets/licenses/`, sorted by file name. The listing is read off the main thread via `produceState<List<String>?>(initialValue = null, key1 = Unit)` → `withContext(Dispatchers.IO)` calling `context.assets.list(LicensesAssetDir)` and filtering `.txt`; the call is wrapped in `runCatching { ... }.getOrElse { error -> if (error is CancellationException) throw error; emptyList() }` so an asset-listing failure shows the empty state instead of an endless spinner while coroutine cancellation is rethrown. While the value is `null` the list area shows a centered `CircularProgressIndicator` (top app bar and back remain); no asset IO runs in composition.
- Localized titles via `licenseTitleKey`: `Apache-2.0.txt` → Apache 2.0, `CC-BY-4.0.txt` → CC BY 4.0, `GPL-3.0.txt` → GPL 3.0, `MIT.txt` → MIT, `OFL-1.1.txt` → OFL 1.1, `THIRD-PARTY-NOTICES.txt` → Third-party notices; unknown files get a fallback title (file name without extension, `-`/`_` → spaces). Rows use supporting text `license_view`, trailing `ic_chevron_right`, and open the detail view.
- License detail reads `assets/licenses/<name>` on `Dispatchers.IO` via `produceState`; while loading it shows nothing, on read failure `license_unavailable`, on success the text in a scrollable `SelectionContainer` with `bodySmall`.
- Back arrow and system back return to the list from a detail; back on the list pops the route. Empty directory shows `licenses_empty`.
- List and detail content columns are capped at 840dp and centered. Bundled assets: `Apache-2.0.txt`, `CC-BY-4.0.txt`, `GPL-3.0.txt`, `MIT.txt`, `OFL-1.1.txt`, `THIRD-PARTY-NOTICES.txt`.

## 10. Theme & Appearance

- Seeds (`ThemePresets.kt`): `DEFAULT_SEED_ARGB = 0xFFFFC107` (yellow), `MONOCHROME_SEED_ARGB = 0xFF6F6B72`. `PRESETS_ARGB` has 22 presets in spectrum order: lime, yellow (default), amber, orange, cyan, green, blue, teal, red, pink, purple, sepia, olive, ocean, rose, lavender, paper, moss, slate, wisteria, sand, monochrome (last). `presetIndexOf(seed)` returns the index or `-1`. Stored seeds are normalized opaque on read (`SettingsMapper.read` uses `seedSource or 0xFF000000`). Read fallback for `theme_preset`: when the stored `theme_seed` equals the default/absent (`DEFAULT_SEED_ARGB`), read `theme_preset` (default `-1`) and use `PRESETS_ARGB[index]` if the index is valid (`0..21`), otherwise keep the default seed; an explicit non-default `theme_seed` always wins over `theme_preset`. Writes are unchanged (`theme_seed` plus mirrored `theme_preset`).
- `MaterialGalleryTheme(themeSeedArgb, dynamicColor, darkMode)`:
  - Dark resolution: `SYSTEM` → `isSystemInDarkTheme()`, `LIGHT` → false, `DARK` → true.
  - Scheme (remembered on seed/dynamic/dark): if `dynamicColor && Build.VERSION.SDK_INT >= 31`, uses `dynamicDarkColorScheme(context)` / `dynamicLightColorScheme(context)`; otherwise `schemeFromSeed(Color(seed), dark, ContrastLevel = 0.0)`.
  - `schemeFromSeed`: `SchemeMonochrome` when the seed equals `MONOCHROME_SEED_ARGB`, otherwise `SchemeTonalSpot`, built from `Hct.fromInt(seed)` with the dark flag and contrast 0.0. Roles are read from `MaterialDynamicColors` and copied onto the stock `lightColorScheme()`/`darkColorScheme()` base (primary/secondary/tertiary + containers + inversePrimary, error roles, background, surface + onSurface, surfaceVariant, surfaceDim/Bright, surfaceContainer/Low/Lowest/High/Highest, outline/outlineVariant, inverseSurface/inverseOnSurface, scrim, surfaceTint, and the fixed roles).
  - Wraps content in `MaterialExpressiveTheme(colorScheme, motionScheme = MotionScheme.expressive(), shapes = GalleryShapes, typography = GalleryTypography)`.
  - Edge-to-edge: every recomposition side effect calls `enableEdgeToEdge` with transparent status/navigation bars and `SystemBarStyle.auto` dark/light icon detection from the resolved dark state; `MainActivity.onCreate` also calls `enableEdgeToEdge()`.
- Settings theme behavior:
  - Dynamic color default is `true` (`AppSettings`). On API < 31 the theme ignores it and uses the seed scheme; the switch is displayed unchecked and disabled with the "Requires Android 12 or newer" supporting line (`checked = dynamicColor && API >= 31`), and the Theme color row stays enabled because dynamic color is inactive.
  - Selecting any preset in the theme picker forces `dynamicColor = false`.
  - While dynamic color is on and available (API 31+), the Theme color row is disabled with `setting_theme_color_disabled`.
  - Dark mode default `SYSTEM`; only System/Light/Dark, no black mode.
- Shape scale (`GalleryShapes`): `extraSmall` 4dp, `small` 8dp, `medium` 12dp, `large` 16dp, `largeIncreased` 20dp, `extraLarge` 28dp, `extraLargeIncreased` 32dp, `extraExtraLarge` 48dp, plus extensions `Shapes.full` (`CircleShape`) and `Shapes.none` (0dp rounded).
- Typography (`GalleryTypography`): 15 baseline and 15 emphasized styles. Unbounded variable maps display*, headline*, `titleLarge`, and their `*Emphasized`; Inter variable maps `titleMedium`, `titleSmall`, body*, label*, and their `*Emphasized`. Real `FontVariation` weights 400/500/600/700; static Inter Bold (`res/font/inter_bold.ttf`) is bundled per the collection `DESIGN.md` font policy and declared as `GalleryBoldFontFamily` in `Theme.kt`, reserved for bold spans (marked `@Suppress("unused")` while no UI call site uses it). Missing scripts fall back to system Noto sans. `PreloadGalleryFont()` measures "Aa" in every weight of both variable families after the first frame.
- Platform window placeholder: `themes.xml` sets `android:windowBackground = @color/bg` (`#FEFBFF` light, `#0F0D13` dark) until Compose paints the scheme.

## 11. Localization

- 20 locales: `en` source plus 19 translations: `ar`, `bn`, `de`, `es`, `fr`, `hi`, `id`, `it`, `ja`, `ko`, `nl`, `pl`, `pt`, `ru`, `tr`, `ur`, `vi`, `zh-CN` (`values-zh-rCN`), `zh-TW` (`values-zh-rTW`). `res/xml/locales_config.xml` lists all 20 tags.
- English `values/strings.xml` has 149 `<string>` entries (114 translatable + 35 marked `translatable="false"`: URLs, email, copyright, GPL notice, language names, `viewer_dimensions_value`, license titles) and 1 plural (`album_photo_count`). Each of the 19 locale files carries the 114 translatable strings plus the plural, with CLDR quantity categories: Arabic `zero/one/two/few/many/other`; Polish and Russian `one/few/many/other`; Bengali, German, Spanish, French, Hindi, Italian, Dutch, Portuguese, Turkish, Urdu `one/other`; Indonesian, Japanese, Korean, Vietnamese, Simplified and Traditional Chinese `other`.
- Picker order (`LanguageOptions` / `AppLocale.SUPPORTED_TAGS`): System default, then English, then alphabetically by English name: Arabic, Bengali, Chinese (Simplified), Chinese (Traditional), Dutch, French, German, Hindi, Indonesian, Italian, Japanese, Korean, Polish, Portuguese, Russian, Spanish, Turkish, Urdu, Vietnamese (tags `en`, `ar`, `bn`, `zh-CN`, `zh-TW`, `nl`, `fr`, `de`, `hi`, `id`, `it`, `ja`, `ko`, `pl`, `pt`, `ru`, `es`, `tr`, `ur`, `vi`). Language names stay in their own language and are non-translatable; an unknown tag falls back to English.
- Stored locale (`app_locale`): `""` is system; legacy stored `"system"` is normalized to `""`. `AppLocale.normalize`: takes the language subtag lowercased, aliases `in` → `id`; for `zh`, tags containing `hant`, `-tw`, `-hk`, or `-mo` map to `zh-TW`, otherwise `zh-CN`; unsupported languages fall back to `en`.
- Applying a locale: `AppLocale.select` persists the normalized tag and calls `applyLocale`, which sets `Locale.setDefault` to the effective locale (system first language when system) and, on API 33+, sets `LocaleManager.applicationLocales` (empty list for system). On API < 33 `MainActivity.attachBaseContext` calls `AppLocale.wrap`, which sets `Locale.setDefault` and wraps the base context with the locale and layout direction; Settings calls `recreate()` after selection. `wrap` also aligns the default locale for system mode and returns the context unchanged on API 33+.
- `albums_select_hint` (two-pane Albums empty detail pane) is a plain translated string with no format placeholders in every locale. The grid-size strings (`setting_grid_size`, `setting_grid_size_desc`, `grid_size_small`, `grid_size_medium`, `grid_size_large`) and `viewer_open_with` ("Open with" / used as the chooser title and the details-sheet button) are translated in every locale and need no format placeholders.
- Locale-aware formatting: timeline month header uses the CLDR `yMMMM` best pattern; viewer title date uses `MEDIUM` date; details sheet uses `MEDIUM` date + `SHORT` time; file size uses `Formatter.formatShortFileSize`; photo count uses plurals. Dates/numbers follow `Locale.getDefault()` (aligned by AppLocale).
- RTL: `android:supportsRtl="true"`; Arabic and Urdu mirror through start/end padding and alignment, `TextAlign.End` value column, and the four `autoMirrored` icons (`ic_arrow_back`, `ic_chevron_right`, `ic_open_in_new`, `ic_share`). License bodies and legal lines remain English.

## 12. Persistence

`SharedPreferences` file `material_gallery_prefs` (`SharedPrefsStore`, private mode, `applicationContext`). Reads catch `ClassCastException` and return null/default; writes use `.apply()`. Android backup is disabled in the manifest (`android:allowBackup="false"`).

| Key | Type | Default | Written by | Read by |
|---|---|---|---|---|
| `theme_seed` | Int ARGB | `0xFFFFC107` | `SettingsMapper.write` | `SettingsMapper.read` |
| `dynamic_color` | Boolean | `true` | `SettingsMapper.write` | `SettingsMapper.read` |
| `dark_mode` | String `system` \| `light` \| `dark` | `system` (missing/invalid → `SYSTEM`) | `SettingsMapper.write` | `SettingsMapper.read` |
| `theme_preset` | Int (preset index, `-1` = custom) | `-1` when absent; written on every settings write | `SettingsMapper.write` | `SettingsMapper.read` fallback only when `theme_seed` is default/absent and the index is in `PRESETS_ARGB.indices` (explicit non-default `theme_seed` wins; out-of-range index → default seed) |
| `app_locale` | String BCP-47 tag; `""` = system; normalized on read | `""` | `SettingsMapper.write` and `AppLocale.select` | `SettingsMapper.read`, `AppLocale.selectedTag`, `AppLocale.wrap` |
| `grid_size` | String `small` \| `medium` \| `large` | `medium` (missing/invalid → `MEDIUM`) | `SettingsMapper.write` | `SettingsMapper.read` via `GridSize.fromKey` |
| `favorites` | String sorted CSV of positive ids | empty / missing | `GalleryViewModel.toggleFavorite` | `GalleryViewModel` init via `FavoritesCodec.decode` |

`AppSettings(themeSeedArgb, dynamicColor = true, darkMode = SYSTEM, appLocale = "", gridSize = MEDIUM)` is read once when `GalleryViewModel` is created; `updateSettings` applies a transform, writes all settings keys, and updates the `settings` StateFlow. No other data is stored; there is no history, no cache file, and no export/import.

## 13. Accessibility

- Icon-only controls carry localized content descriptions: back (`nav_back`), favorite/unfavorite, photo details, share photo; loading indicators expose `photos_loading` and `viewer_loading` via semantics `contentDescription`.
- Images and tiles: photo grid tiles put `photo_content_description` ("Photo, %1$s" from the display name) on the clickable tile node and render the thumbnail decoratively (`contentDescription = null`); album cover thumbnails are decorative (`contentDescription = null`); the viewer's loaded photo image carries `photo_content_description`; decorative icons use `contentDescription = null`.
- Roles and semantics: photo tiles, album rows, settings rows, and the More Material Apps card use `Role.Button`; the dynamic color row uses `toggleable(role = Role.Switch)`; choice-sheet rows use `Role.RadioButton` inside `selectableGroup()`, theme preset options use `Role.RadioButton` inside `selectableGroup()`; disabled `SettingsRow`/`SettingsSwitchRow` rows apply `semantics(mergeDescendants = true) { disabled() }` (set when `!enabled`) so TalkBack announces the merged row as disabled, and use `onSurfaceVariant` text.
- Heading semantics on settings section titles, About and Licenses top bar titles, the shell top app bar destination titles (both BAR and RAIL), the two-pane Albums detail header, sheet titles (`ChoiceSheet`, `ThemePresetSheet`), and the privacy dialog title.
- License text is selectable (`SelectionContainer`).
- Touch targets: 48dp-minimum icon buttons from Material3; settings rows and switch rows `heightIn(min = 56.dp)`; choice rows minimum 56dp; preset options 64dp wide and 48dp minimum height; album covers 56dp; grid tiles use adaptive columns with the grid-size minimum width (80/108/140dp) and square aspect ratio; standard Material buttons/indicators.
- Large font scale: at `fontScale >= 1.5` the settings value column stacks beneath the title instead of sitting to its right, the details-sheet `InfoRow`s stack label (2-line ellipsis) above value (3-line ellipsis) in a full-width column instead of two columns, and the partial-access banner stacks its 3-line text above a right-aligned **Manage selection** button; text allows 2 lines (titles, album names, supporting text, choice labels, details-sheet labels, settings section titles) or 3 lines (About tagline, partial-access banner, stacked details-sheet values) with ellipsis; top bar titles are single-line ellipsized; the licenses/language lists, settings, details sheet, and empty/error/permission state views scroll (`EmptyState`/`ErrorState` and `PermissionRequired` use a scrollable centered column). `PermissionRequired` is invoked directly with the screen `modifier` on `DENIED` in Photos, Albums, Favorites, and Album detail (no redundant wrapper `Box`). No separate 200% runtime test has been run.
- State is not color-only: selection uses radio semantics plus check icon (choices) or a 2dp ring (theme presets); the two-pane Albums selected row uses the `secondaryContainer` container and `onSecondaryContainer` text roles plus the `selected` semantics property (`Modifier.semantics { selected = isSelected }`, row role stays `Role.Button`); favorite uses filled vs outline icon and a changing content description; disabled state has semantics; loading uses progress indicators; errors are text.
- Two-pane Albums: the list pane is a fixed 360dp `Box` (M3 list-detail width metric) and the detail pane is weighted; the detail `titleLarge` header is single-line ellipsized and marked as a heading; the empty-detail `albums_select_hint` text is centered with 24dp padding. When access is denied or photos are not `Ready`/non-empty, `AlbumsTwoPane` renders the full-width `AlbumsListContent` single pane for that state instead of the split.
- RTL support via start/end layout and the four auto-mirrored icons (see §11).

## 14. Non-Goals & Known Limitations

Non-goals for v1:

- No video browsing or playback (only the `Images.Media` collection is queried).
- No editing, deleting, renaming, moving, copying, or writing photos or media.
- No search, no multi-select, no batch actions, no sharing multiple photos.
- No creating, renaming, or managing albums; albums mirror `MediaStore` buckets.
- No accounts, cloud sync, backup/restore, export/import, analytics, trackers, ads, or background services; no `INTERNET` permission.

Known limitations and implementation notes:

- Behavior in this document is derived from source; 1.0.0 passed CI (tests, lint, release build) but 1.0.1 has not been built in CI yet, and runtime/device behavior is not yet verified.
- Favorites persist only local MediaStore IDs: IDs without a currently readable photo are omitted; uninstalling or disabling backup loses the list (backup is disabled).
- Undated photos (`DATE_TAKEN <= 0` and `DATE_ADDED <= 0`, or overflowed `DATE_ADDED`) are grouped in the final "Unknown date" section regardless of file modification time.
- On API 26–28 thumbnails always use the sampled `BitmapFactory` decode (no platform `loadThumbnail`); on API 29+ the platform thumbnail call may fail or return null and fall back to the sampled decode. Failures show the broken-image placeholder; full-image failures show the "Couldn't open this photo" state.
- Full images are sampled to at most 1920px on the longer side and are not cached in the `LruCache`; zooming magnifies the downsampled bitmap. Only the pager's adjacent page (`beyondViewportPageCount = 1`) is kept loaded.
- In the Viewer opened from Favorites, unfavoriting the current photo removes it from the resolved list; the pager list shrinks and the current page can shift to another photo (the remaining favorites stay in timeline order). When the last favorite is unfavorited (resolved list empty while `PhotosState` is `Ready`), the Viewer auto-returns to the Favorites screen instead of showing "unavailable"; `PHOTOS` and `ALBUM` viewers never auto-pop on an empty list.
- Partial-access handling: the banner and **Manage selection** action exist only on the Photos screen; Albums, Favorites, and Album detail silently show the readable subset. Permission flow has no `shouldShowRequestPermissionRationale`/permanent-denial detection; **Open settings** is always offered on the denied screen.
- Viewer `zoom` and pager position are not saved across process death; navigation state and the hidden-controls flag (`chromeVisible`) use `rememberSaveable`; `zoom`/`zoomed` reset on page change and the controls reset to visible on photo change.
- Two-pane Albums (expanded+ windows) holds the selected album in `GalleryApp` shell `rememberSaveable` state (separate from `NavState`), so it survives opening the Viewer and activity recreation; when the selected album is no longer present in the loaded `Ready` photos, the selection auto-clears and the right pane shows the `albums_select_hint` again.
- `theme_preset` is written on every settings write as a compatibility mirror; on read it is consulted only when `theme_seed` is absent/default (valid preset indices only; explicit non-default `theme_seed` wins). The static `GalleryBoldFontFamily` in `Theme.kt` (`res/font/inter_bold.ttf`) is bundled per the collection `DESIGN.md` font policy and reserved for bold spans; no current UI call site references it.
- The `viewer` route recomputes its photo list from loaded photos; if access is revoked while the viewer is open, `onAccessChanged(DENIED)` sets `PhotosState.Idle`, so with the viewer's empty-list dispatch (see §9: `Idle`/`Loading` → loading, `Error` → error+retry, `Ready`-empty → `viewer_unavailable`, except Favorites which auto-returns) the viewer shows its loading state until access returns or the user navigates back.
- Store graphics exist (`fastlane/metadata/android/en-US/images/icon.png` 512x512 and `featureGraphic.png` 1024x500, generated locally with Pillow); no device screenshots (`phoneScreenshots/` pending real device capture). 1.0.0 CI produced a signed release artifact that was downloaded; 1.0.1 release artifacts and a public GitHub Release/tag do not exist yet.
