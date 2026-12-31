# 0.5.10

The build a stranger can install and use, and the last one on the list.

## What changed

- **Screenshots in the README.** Four, drawn from the app's own screens at 1080 × 2340: the reading
  screen, the adhkar, the prayer times and the settings, each with a line saying what it is.
- **`docs/INSTALL.md`.** Installing the APK by hand, in Arabic: the download, the "unknown source"
  permission, what Play Protect says and which button to press, first-run location, how updates work
  and what to do if one fails.
- **A settings screen that no longer lies about where you are.** Opening the settings highlighted
  المناسبات in the tab bar, so the bar claimed a screen that was not open. It now highlights المصحف,
  which is where the settings are opened from.

## The size is deliberate

The APK is about 85 MB. 68 MB of that is the 604 pages of the Madinah mushaf, and they stay at
1080 px because that is what keeps the Arabic sharp on the screen people read it on. A smaller
download was measured and rejected: see `docs/PLATE-SIZE.md`.

## The update notice

Verified against the live release feed, which answers `v0.5.10` now that this release exists:

- a phone on 0.5.10 is offered nothing (`newerTag("v0.5.10", "0.5.10")` is null),
- a phone on 0.5.9 is offered `v0.5.10`, and so is one on 0.5.8,
- a build ahead of the feed is left alone.

Both are in `UpdateCheckTest`, and the arithmetic behind them is pinned there too.
