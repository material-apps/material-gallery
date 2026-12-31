# Changelog

All notable changes to Material Gallery are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.1] - Unreleased

Polish release: header spacing fix, grid size control, viewer chrome toggle,
and "Open with".

### Added

- Settings: **Grid size** (Small / Medium / Large) picks the minimum photo
  tile width; grids also respond to pinch-to-resize.
- Viewer: tap a photo to hide or show the top bar controls; changing photos
  resets the bar to visible.
- Photo details sheet: **Open with** launches the system chooser with
  `ACTION_VIEW` and a read-only grant.

### Fixed

- Removed the blank band above the top app bar by using the standard small
  `TopAppBar` on all top-level tabs.
- Large-font layouts stack the photo details rows and the partial-access
  banner at 1.5× font scale.
- The Favorites viewer returns to Favorites after the last favorite is
  unfavorited instead of showing an unavailable message.
- Licenses lists bundled license files off the main thread.

## [1.0.0] - Unreleased

First release of Material Gallery, version 1.0.0 (version code 10000): a
private, offline, read-only photo browser for Android built with Material 3
Expressive. Built and verified in CI (run `52879372377`); not yet tagged
or published as a GitHub Release.

### Added

- Timeline grid of local photos, newest first, grouped into sections with
  localized month-year headers (`yMMMM`); photos without a usable date are
  collected into a final "Unknown date" section.
- Adaptive square photo grid (108dp minimum tile width, 2dp gaps) with a
  cached thumbnail loader (320px, `LruCache` sized from heap memory),
  loading placeholders, and a broken-image fallback.
- Viewer: `HorizontalPager` over the current ordered list (timeline, album,
  or favorites), pinch-to-zoom and double-tap-to-zoom between 1× and 5×
  (double-tap toggles 2.5× around the tap point), clamped panning, swipe
  paging disabled while zoomed, back navigation, favorite toggle, a
  details bottom sheet (name, album, date, dimensions, size, type), and
  single-photo share through the system share sheet using a read-only
  `MediaStore` URI.
- Albums derived from `MediaStore` buckets (cover, name, photo count), sorted
  by count descending then name; album detail grid with a back-navigable
  app bar and an unavailable message for missing albums.
- Expanded-width (tablet/foldable, ≥840dp) two-pane Albums layout: a 360dp
  album list with selection highlighting and `selected` semantics beside the
  selected album's grid, a select hint when nothing is selected, and selection
  kept in the app shell (`rememberSaveable`) so it survives opening a photo;
  compact/medium windows keep the single-pane list and pushed album detail.
- Favorites: locally persisted positive photo IDs encoded as a sorted CSV in
  `material_gallery_prefs`, shown in timeline order; toggled from the viewer.
- Photo access flow with exactly three permissions: `READ_MEDIA_IMAGES`,
  `READ_MEDIA_VISUAL_USER_SELECTED` (Android 14+ partial access), and
  `READ_EXTERNAL_STORAGE` capped at API 32. Access is requested in context
  with an explanation and an Open settings fallback, re-checked on resume,
  and partial access shows a banner with a Manage selection action on the
  Photos screen.
- Settings: Dark theme (System / Light / Dark), Dynamic Color on Android 12+
  (default on, disabled with an explanation on older releases), 22 theme
  color presets in spectrum order with monochrome last and seed yellow
  `#FFC107` as default, and an app language picker (System, English, plus
  19 languages).
- Material 3 Expressive theme (`MaterialExpressiveTheme`,
  `MotionScheme.expressive()`), MaterialKolor HCT schemes with standard
  contrast 0.0, Unbounded and Inter typography, M3 shape tokens, and
  seed-derived light/dark schemes.
- Responsive shell: bottom `NavigationBar` on compact windows (< 600dp),
  `NavigationRail` on medium and wider windows, detail routes pushed above
  the shell without the bar, centered 840dp content cap on list/detail
  screens, and route transitions with the collection fade-and-scale motion.
- About and Licenses screens: privacy policy dialog, source and issue links,
  More Material Apps card, contact rows, GPL notice, and bundled license
  texts read from `assets/licenses/`.
- 20 locales (English, العربية, বাংলা, Deutsch, Español, Français, हिन्दी,
  Indonesia, Italiano, 日本語, 한국어, Nederlands, Polski, Português, Русский,
  Türkçe, اردو, Tiếng Việt, 简体中文, 繁體中文), with right-to-left support
  for Arabic and Urdu and locale-aware date, size, and plural formatting.
- Adaptive launcher icon derived from the Material Symbols Rounded
  `photo_library` glyph on the seed-yellow `#FFC107` plate, including a
  monochrome themed layer; fastlane store metadata texts.
- Accessibility: localized content descriptions on icon-only actions,
  heading and radio/switch/button semantics, 48dp minimum touch targets,
  non-color-only selection and favorite states, and large-font layouts that
  stack the details-sheet rows and partial-access banner at 1.5× font scale.
- Privacy and safety by design: read-only `MediaStore` access, no
  `INTERNET` permission, no accounts, ads, analytics, tracking, cloud sync,
  or background services. Favorites and settings stay in local app-private
  storage; Android cloud backup is disabled.

[Unreleased]: https://github.com/material-apps/material-gallery/compare/v1.0.1...HEAD
[1.0.1]: https://github.com/material-apps/material-gallery/compare/v1.0.0...v1.0.1
[1.0.0]: https://github.com/material-apps/material-gallery/releases/tag/v1.0.0
