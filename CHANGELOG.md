# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [1.5.0] - 2027-01-01

### Added

- The dashboard and the detail of an area show a flame where the heating is on right now, whatever the target and even
  with heating off. A flame with an error mark takes its place when the state of the heater is not available, and a
  screen reader names both (`Riscaldamento acceso`, `Stato del termostato non disponibile`). In the
  detail a text next to the icon says the same to everyone. It needs the backend v1.6: with an older one the flame
  never appears (#60).
- The detail of an area shows the heating profile that the area follows, and lets the user choose another one from a
  list: the schedule below changes with it. `Nessun profilo`, which stops heating the area, asks for a confirmation.
  A choice that the backend does not confirm leaves the previous profile, with a message, and that profile can be
  chosen again to be sure that the area follows it. It needs the backend v1.6 (#58).

### Changed

- The detail of an area without a heater shows no schedule, even when the area has one, because it would have no effect.
  With a backend older than v1.6 no area shows its schedule (#58).
- On the dashboard, the alert icon of an area goes below the name when the two do not fit on one line, in place of
  narrowing the name (#60).

### Removed

- The choice between `Risparmio` and `Comfort` on the dashboard. To save energy, give the less important areas a
  heating profile with lower temperatures. The app no longer needs the strategy from the backend, so it works with both
  v1.6 and v1.7: install this version on every device before the backend v1.7, which earlier versions cannot read.
  Choose `Comfort` before updating, because with a backend older than v1.7 the strategy in place stays active and the
  app can no longer change it (#59).

## [1.4.0] - 2026-12-15

### Added

- Dark mode: the app is light or dark like the phone, from the first instant of the start (#49).

### Changed

- The app has its own look, black and white with the Outfit font, in place of the default Material one.
  Orange is reserved for heating and red for problems, and the logo has no white box around it (#49).
- Drawn icons in place of the emoji: they look the same on every phone, take the colours of the theme and grow with
  the system font. An alert and a value not available have two different icons. The icons next to `Riscaldamento`,
  to the strategy and to the temperature are gone (#50).
- A screen reader names what the icons show: the number of alerts of an area (`2 allerte`), the value that is not
  available (`Umidità non disponibile`), and each measurement with its name (`Temperatura 19.5°`, `Umidità assente`).
  The arrow before the target temperature is no longer read (#50).
- The dashboard shows the areas as a list in place of cards: the temperature is the largest text, and the target
  stands in its own column, in orange only while the area is below it. A large system font or a long name no
  longer cuts a value. On a wide screen the list stays one column, at most 600 dp wide. The strategies are two
  texts, the chosen one underlined, that a screen reader reads as a choice of one, and with a large system font
  both shrink by the same amount. A screen reader reads each area as a button. The `Riscaldamento` title is
  larger, and the logo and the version at the bottom are aligned to the left (#51).
- The area detail shows the heating schedule as a timeline: a bar for today, from 00:00 to 24:00, with a marker at
  the current time and the spans listed below it, and one row for each other day, with a smaller bar, that opens its
  spans with a tap, one day at a time; an open day stays open when the phone is rotated. Each span is a grey that is
  darker (lighter in dark mode) the warmer the span, and the span in progress says `in corso` in place of `▶`. The
  measured temperature is the largest text, and next to the target the detail tells until when it lasts
  (`fino alle 11:00`, `fino a domani alle 08:30`, `fino a venerdì alle 23:00`) while heating is active and the target
  is the one of the schedule. The arrow before the target is gone. A screen reader reads each day with its state and
  its action ("Domenica, chiuso, tocca due volte per aprire"), and nothing of the bars (#52).

### Fixed

- The access screen starts below the status bar: the invalid token message no longer ends up behind the
  clock (#49).

### Removed

- The desktop app: Android is now the only one. An installed desktop app receives no more updates, and
  its saved token stays in `~/.pikesta` until it is deleted by hand (#48).

## [1.3.1] - 2026-12-14

### Fixed

- The home dashboard no longer fails to load when the backend has no value for a target temperature,
  a measured temperature, a humidity or the heating strategy. With v1.3.0 one area without a heater
  was enough to block the app with an `Unexpected JSON token` error.

## [1.3.0] - 2026-12-14

### Added

- Area detail: tapping an area card opens its values, the type of each alert, and its weekly heating
  schedule, with the span in progress highlighted while heating is active. When the schedule cannot be
  read, the rest of the detail stays visible and the reading can be retried (#42).
- Heating strategy choice on the home dashboard: while heating is active, the strategy can be
  switched between `Risparmio` and `Comfort`, with a short explanation of the selected one. The
  choice is blocked while the change is in progress, and a message tells when it failed (#39).
- Heating switch on the home dashboard: heating can be switched on and off after a
  confirmation. The switch is blocked while the command is in progress, and a message
  tells when switching on failed or when some heaters may still be on after switching
  off, with a retry (#38).
- Target temperature on the home dashboard: while heating is active, each heated area
  card shows the scheduled temperature next to the measured one (`19.5° → 21.0°`), and
  a warning glyph when the target cannot be retrieved (#40).

### Changed

- The heating state on the home dashboard is shown by the switch instead of the
  `ATTIVO` / `INATTIVO` label, and the strategy moved to its own line (#38).
- The strategy on the home dashboard is shown by an Italian name instead of `COMFORT` / `ECONOMY`,
  and the dashboard tells when no strategy is set (#39).
- Temperatures on the area cards are shown with `°` instead of `°C` (#40).

### Fixed

- On Android the app keeps what it shows when the phone is rotated, or when the theme, the font size
  or the window size changes: the last data, the connection state, the heating commands in progress,
  the open confirmation, the warnings and the invalid token message. Before, it started again from the
  loading indicator (#41).

## [1.2.0] - 2026-07-13

### Added

- App header with the application name logo shown on authenticated views, starting
  with the home dashboard (#35).
- Area alert indicator on the home dashboard: each area card shows a red alert icon
  when at least one alert is active (with count when more than one), and a warning
  glyph when the alert state cannot be retrieved (#30).

### Changed

- Removed the hardcoded API version from the home screen footer; only the app version
  is shown.

### Fixed

- Themed (monochrome) launcher icon on Android 13+: the adaptive icon `<monochrome>`
  layer now references a dedicated vector drawable of the mascot silhouette instead of
  a WebP bitmap, which the system silently ignored (#31).

## [1.1.2] - 2026-06-02

### Fixed

- Dashboard crash when the home stream contains an area without sensors: omitted
  `heating`/`humidity` measurement keys no longer fail deserialization, leaving the
  screen stuck in Error or in an endless Reconnecting loop.
- SSE stream request now sends the `Accept: text/event-stream` header.

## [1.1.1] - 2026-06-02

### Fixed

- Recover from EncryptedSharedPreferences keyset corruption on startup (#28).

### Changed

- MainActivity dependencies built via a dedicated factory, covered by startup
  integration tests (#25).

## [1.1.0] - 2026-06-01

### Added

- Home screen data streamed via Server-Sent Events with automatic reconnection (#17).
- Custom app icons for Android and Desktop (#167).
- Roborazzi screenshot testing for Android UI (#168).

### Fixed

- QR scanner: centered square viewfinder with dark overlay (#22), instruction label
  overlaid on a scrim band for legibility (#23), permission UI centered vertically (#21).
- System bar insets handled at HomeContent column level (#18).

## [1.0.2] - 2026-05-23

### Fixed

- GitHub token permission in the release pipeline.

## [1.0.1] - 2026-05-23

### Fixed

- Release GitHub Action.

## [1.0.0] - 2026-05-23

### Added

- Home dashboard displaying global heating state and per-area measurements (#6).
- Authentication flow: QR scan on mobile, token paste form on desktop.
- App version and API version shown in the home screen footer (#8).
- Android release pipeline via GitHub Actions (#10).

[unreleased]: https://github.com/AGRFesta/smart-home-ui/compare/v1.5.0...HEAD
[1.5.0]: https://github.com/AGRFesta/smart-home-ui/compare/v1.4.0...v1.5.0
[1.4.0]: https://github.com/AGRFesta/smart-home-ui/compare/v1.3.1...v1.4.0
[1.3.1]: https://github.com/AGRFesta/smart-home-ui/compare/v1.3.0...v1.3.1
[1.3.0]: https://github.com/AGRFesta/smart-home-ui/compare/v1.2.0...v1.3.0
[1.2.0]: https://github.com/AGRFesta/smart-home-ui/compare/v1.1.2...v1.2.0
[1.1.2]: https://github.com/AGRFesta/smart-home-ui/compare/v1.1.1...v1.1.2
[1.1.1]: https://github.com/AGRFesta/smart-home-ui/compare/v1.1.0...v1.1.1
[1.1.0]: https://github.com/AGRFesta/smart-home-ui/compare/v1.0.2...v1.1.0
[1.0.2]: https://github.com/AGRFesta/smart-home-ui/compare/v1.0.1...v1.0.2
[1.0.1]: https://github.com/AGRFesta/smart-home-ui/compare/v1.0.0...v1.0.1
[1.0.0]: https://github.com/AGRFesta/smart-home-ui/releases/tag/v1.0.0
