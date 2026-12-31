# QA checklist — Material Gallery

**Status: static review only so far.** Nothing in this checklist has been executed: no build,
test, lint, or CI run has been done, and no check below has been verified on a device. Run
this list after the first CI build (`ci.yml` via `workflow_dispatch`) or on a device build.

## Build & CI
- [ ] CI run passes: `testDebugUnitTest` (149 tests / 14 files), `lintRelease`, `assembleRelease`
- [ ] Release workflow dry-run with `-PallowUnsignedRelease=true` succeeds; signed build fails cleanly without secrets
- [ ] Tagged release (`v1.0.0`) validates `appVersionName`/`appVersionCode` (1.0.0 / 10000)
- [ ] APK under 10 MB; size reported by the release workflow

## Permissions
- [ ] First launch: rationale explains access; **Allow access** grants and loads photos
- [ ] Deny: **Allow access** re-requests and **Open settings** opens app settings; return from settings refreshes
- [ ] Android 14+: **Select photos** partial grant shows the Photos banner; **Manage selection** re-requests; PARTIAL↔FULL refresh works
- [ ] Revoke access in settings while running → gate/refresh on resume
- [ ] API 26–32: legacy `READ_EXTERNAL_STORAGE` path; API 33: `READ_MEDIA_IMAGES` path

## Photos
- [ ] Month-year headers localized; undated photos in the final "Unknown date" section
- [ ] Partial-access banner; partial grant with no photos shows banner + empty state
- [ ] Loading indicator, error state with working **Retry**, empty state
- [ ] Tile: TalkBack reads "Photo, name"; single tap opens the viewer

## Viewer
- [ ] Swipe pager at 1×; pinch/pan disables paging; swipe resumes after zoom reset
- [ ] Pinch 1–5×; pan stays inside the fitted image; rotation re-clamps pan
- [ ] Double-tap zooms 2.5× around the tap; double-tap again resets
- [ ] Favorite toggle updates Favorites and persists across restart
- [ ] Share opens the system chooser with the image URI
- [ ] Details sheet shows name, album, date, dimensions, size, type; scrolls at 200% font
- [ ] Failed image decode shows retry and recovers
- [ ] Back returns to the originating tab (Photos/Album/Favorites)

## Albums
- [ ] List shows cover, name, plural photo count
- [ ] Compact/medium: album detail pushes with title and photo index grid
- [ ] Expanded ≥840dp: two-pane (select row, hint, header, grid); selection persists after opening/closing viewer
- [ ] Two-pane: selection clears when the selected album disappears; rotation compact↔expanded keeps selection
- [ ] Denied/loading/error/empty states show a single full-width pane (no hint, no duplicate permission UI)

## Favorites
- [ ] Unfavoriting the last favorite in the Favorites viewer returns to Favorites
- [ ] Empty state shown when there are no favorites

## Settings
- [ ] Dark mode 3-way (System / Light / Dark) applies immediately and persists
- [ ] Dynamic color disabled below API 31; on API 31+ default on; selecting a seed preset forces it off
- [ ] Theme picker shows 22 seed presets with monochrome last
- [ ] Language switch recreates on API <33 and applies without recreate on API 33+
- [ ] Licenses list loads asynchronously and opens license text
- [ ] About shows version/links; license bodies stay readable

## Accessibility
- [ ] TalkBack order and labels on all screens; heading semantics (including two-pane album header)
- [ ] Selected semantics on album rows; disabled settings rows announce disabled; 48dp targets
- [ ] 200% font on permission/empty/error/banner/InfoRow/settings/nav labels
- [ ] RTL (ar/ur) mirrors layout including arrow/chevron/open_in_new/share icons

## Performance
- [ ] Cold start; timeline/album grid scroll frame rate; memory during viewer swipes
- [ ] Thumbnail cache reuse; 30s resume refresh keeps content visible

## Process death / rotation
- [ ] Rotation restores nav stack (viewer start index clamped, album route, settings)
- [ ] Rotation restores two-pane selection
- [ ] Process death restores tab, detail routes, and two-pane selection
