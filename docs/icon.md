# App icon

Material Gallery app icon: adaptive launcher icon derived from the Material Symbols
Rounded `photo_library` glyph and the collection seed yellow.

## Concept

The gallery mark is the Material Symbols Rounded `photo_library` glyph — a leading
picture frame with a mountain cutout plus stacked library frames behind it. The
filled silhouette stays legible at launcher sizes and tints cleanly for themed
icons. The mark is derived from Material Gallery's own photo-library function, not
from the Material Apps organization mark.

## Geometry

- Canvas: 108 x 108 dp adaptive-icon viewport, centered at (54, 54).
- Masked viewport: 72 dp; safe-zone circle: 66 dp diameter (radius 33 dp).
- Foreground layer: the `photo_library` path (960-unit Material Symbols coordinate
  space) is centered at (54, 54) with an outer group `translate 30,30` and
  `scale 0.05` (the inner group shifts the path by `translateY 960`), so the mark
  spans roughly x/y 34..74 — inside the 66 dp safe-zone circle and the 72 dp
  masked viewport.

## Colors

- Background plate: `@color/ic_launcher_background` = `#FFC107` (seed yellow),
  identical in light and dark (`values/` and `values-night/`).
- Foreground mark: `#1B1B1F` (on-yellow dark ink), single-color fill.
- Monochrome layer: `#000000`, same path and fill left for the launcher to tint.

## Files

- `app/src/main/res/drawable/ic_launcher_foreground.xml` — adaptive foreground
  vector (single tintable path, `#1B1B1F`).
- `app/src/main/res/drawable/ic_launcher_monochrome.xml` — themed icon layer with
  the same path and geometry, fill `#000000`.
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` and
  `ic_launcher_round.xml` — `<adaptive-icon>` layers referencing
  `@color/ic_launcher_background`, `@drawable/ic_launcher_foreground`, and
  `@drawable/ic_launcher_monochrome`.
- `app/src/main/res/values/colors.xml` and `values-night/colors.xml` — plate color
  resource in both themes.
- `app/src/main/res/drawable-nodpi/ic_material_apps.png` — the only bitmap in the
  app, used for the Material Apps row on the About screen. It is not the app icon.

## Store assets

Generated with local Python/Pillow (13.0.0), drawn at 4x resolution and
downsampled with LANCZOS for anti-aliasing:

- `fastlane/metadata/android/en-US/images/icon.png` — 512 x 512 RGB PNG (9.4 KB).
  Full-bleed `#FFC107` plate with the centered gallery mark within the central
  ~60% of the canvas: a back rounded frame in darker amber `#B78A00` behind a
  front rounded frame in `#1B1B1F`, cut with a `#FFC107` mountain and sun.
- `fastlane/metadata/android/en-US/images/featureGraphic.png` — 1024 x 500 RGB
  PNG (78.7 KB). `#FFC107` background; left-aligned `#1B1B1F` Inter text —
  title "Material Gallery" (Inter Bold 70px), tagline "Private, offline gallery
  for your photos" (Inter Bold 28px), and "No internet permission · Read-only ·
  20 languages" (Inter 19px) — with a 3 x 3 grid of rounded, muted gradient
  mock photo tiles on the right. Text stays inside the 48px margins and clears
  the grid.
- `fastlane/metadata/android/en-US/images/phoneScreenshots/` — still pending real
  device capture; no mock screenshots are shipped.
