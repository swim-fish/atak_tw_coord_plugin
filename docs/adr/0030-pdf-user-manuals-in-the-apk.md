# ADR-0030: PDF User Manuals Built into the APK

**Status**: Accepted
**Date**: 2026-12-24
**Origin**: User request for v1.7.0: PDF manuals with screenshots, explanations and
numbered interface callouts, following the Casualty Kit plugin workflow

## Context

The Markdown guides need a browser and a network. Field users need a manual that
travels with the plugin. The TAK plugin template already contains
`gradle/typst.gradle`, which compiles a Typst manual when `ATAK_CI=1`, but this
project did not apply it, and the TPP source zip left out all of `docs/`.

## Decision

- `docs/user_manual/usermanual.typ` (English) and `usermanual-zh.typ` (Taiwan
  Traditional Chinese) are the sources. `formatting.typ` holds the shared layout.
- `app/build.gradle` applies `gradle/typst.gradle`. With `ATAK_CI=1`, as in TPP, the
  build compiles both files to `app/src/main/assets/usermanual*.pdf`. A local build
  skips this step, and the PDFs are not committed.
- The Typst archive is pinned to version 0.13.1 and checked against a SHA-256 value.
- `scripts/build-tpp-source-zip.py` keeps `docs/user_manual/` and still leaves out
  the rest of `docs/`.
- `scripts/stage-tpp-release.py` takes both PDFs out of the TPP-built APK and stages
  them as release assets. An APK without them is refused.
- `scripts/manual-figures.py` crops the screenshots and finds each callout by the
  text of its UI element. `scripts/subset-manual-font.py` makes the Noto Sans TC
  subsets, which are needed because the TPP machine has no Chinese font.

## Consequences

- The APK grows by about 4 MB.
- The TPP build downloads Typst from GitHub and the polylux package from Typst
  Universe. If either is unreachable, the build fails.
- A UI change that shows in a figure needs a new capture and a rerun of
  `manual-figures.py`. New Chinese text needs a rerun of `subset-manual-font.py`.
- ATAK has no menu item that opens a plugin manual, so users get the PDF from the
  release page.
