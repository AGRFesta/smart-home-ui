# Screenshot Testing

This project uses [Roborazzi](https://github.com/takahirom/roborazzi) for Android screenshot
testing. Tests run on the JVM via Robolectric — no emulator or device required.

> **Note:** Screenshot verification is a local-only workflow. Baseline images are recorded and
> verified on the developer's machine. Cross-platform rendering differences (e.g. Windows vs Linux)
> make pixel-perfect CI comparison impractical for this project.

## How It Works

1. **Record** — run the record task to generate reference PNG screenshots and commit them.
2. **Verify** — run the verify task to compare the current render against the committed baseline;
   the task fails if pixels differ.
3. **Update intentionally** — when a UI change is deliberate, re-record, review the diff, and
   commit the updated baselines together with the code change.

## Running Locally

```bash
# Verify current screenshots match committed baselines
./gradlew :androidApp:verifyRoborazziDebug

# Record new baselines after intentional UI changes
./gradlew :androidApp:recordRoborazziDebug
```

On Windows use `gradlew.bat` instead of `./gradlew`.

## Baseline Images

Baseline PNG files live under:

```
androidApp/src/test/snapshots/
```

Always commit baseline images together with the code change they correspond to.

## Test Structure

Screenshot tests are exempt from the `// Given / // When / // Then` structure mandated by
`docs/TDD.md`: they consist of state setup plus a single `captureRoboImage()` call, and the
assertion lives in the baseline comparison rather than in the test body.

Each screen is wrapped in `PikestaTheme`, as in the app. A `night` qualifier (`port-night-xxhdpi`) captures it
in dark mode.

## Covered Screens

| Test class | Tests |
|---|---|
| `HomeContentScreenshotTest` | `homeContent_loading`, `homeContent_error`, `homeContent_reconnecting`, `homeContent_success`, `homeContent_success_withActiveAlerts`, `homeContent_targetTemperature`, `homeContent_narrowScreen_largeFont`, `homeContent_heaterOn`, `homeContent_heaterOn_dark`, `homeContent_heaterOn_largeFont`, `homeContent_wideScreen`, `homeContent_heatingOff`, `homeContent_switchingOff`, `homeContent_switchOffIncomplete`, `homeContent_switchOnFailed`, `homeContent_noStrategy`, `homeContent_changingStrategy`, `homeContent_strategyChangeFailed`, `homeContent_unreadableValues`, `homeContent_dark`, `homeContent_heatingConfirmation`, `homeContent_heatingConfirmation_dark` |
| `AreaDetailContentScreenshotTest` | `areaDetailContent_schedule`, `areaDetailContent_schedule_largeFont`, `areaDetailContent_schedule_dark`, `areaDetailContent_heatingOff`, `areaDetailContent_noSchedule`, `areaDetailContent_scheduleLoading`, `areaDetailContent_scheduleUnavailable`, `areaDetailContent_reconnecting`, `areaDetailContent_alerts`, `areaDetailContent_otherDayOpen`, `areaDetailContent_heaterOn`, `areaDetailContent_heaterOn_dark`, `areaDetailContent_heaterUnknown`, `areaDetailContent_noHeater`, `areaDetailContent_profileLoading`, `areaDetailContent_profileUnavailable`, `areaDetailContent_profileChanging`, `areaDetailContent_profileChangeFailed`, `areaDetailContent_profileLongName_largeFont`, `areaDetailContent_profileChoice`, `areaDetailContent_profileChoice_dark`, `areaDetailContent_noProfileConfirmation` |
| `AuthContentScreenshotTest` | `authContent_default`, `authContent_tokenInvalid`, `authContent_tokenInvalid_dark`, `qrAuthContent`, `qrAuthContent_dark` |

The `HomeContent` tests verify in particular that the version footer remains visible above the
Android system navigation bar (`navigationBarsPadding()` is applied in `HomeContent`).

## Updating Baselines for Intentional UI Changes

1. Make the UI change in code.
2. Run `./gradlew :androidApp:recordRoborazziDebug` to regenerate the PNGs.
3. Review the diffs with `git diff --stat` or an image diff tool.
4. Commit the updated baseline images together with the code change.
