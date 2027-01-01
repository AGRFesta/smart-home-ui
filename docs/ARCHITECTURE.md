# Architecture

## Principles

1. **Shared-first:** all logic and UI lives in `shared/commonMain`. Code moves to `androidMain` only when it must (e.g., permissions, camera, secure storage).
2. **Stateless composables:** Composables receive state and emit events — they contain no business logic and no direct API calls.
3. **ViewModel owns state:** each screen has exactly one ViewModel that holds a `StateFlow<UiState>` and is the single source of truth for that screen.
4. **Depend on interfaces at boundaries:** ViewModels depend on interfaces (`ApiClient`, `Repository`), never on concrete HTTP or storage implementations.

---

## Module Dependencies

```
androidApp  ──▶  shared  ──▶  (external libs only)
```

- `androidApp` depends on `shared`. It is a thin shell: entry point + dependency wiring only.
- `shared` has no knowledge of `androidApp`.
- `shared` has two targets: Android, and a JVM target that **only runs the tests**. `jvmMain` holds just the
  `actual` declarations this target needs to compile, never production code.
- No circular dependencies between modules.

---

## Theme

`PikestaApp` applies `PikestaTheme` once, around every screen: light or dark like the phone. Screens read colours
and text styles only from `MaterialTheme`, and never declare their own. `colorScheme.heating` is reserved for
heating values, `colorScheme.error` for problems.

The one exception is the QR scanner overlay in `androidMain/.../auth/AuthContent.kt`: its frame and hint stay white
on a black scrim in both themes, because they are drawn over the camera image, not over the app background.

Android paints the window before the first frame, from `res/values/themes.xml` and `res/values-night/themes.xml`
of `androidApp`: their `window_background` repeats the background of `theme/Colors.kt`, and the two change together.

### Icons

Icons are Material Symbols, rounded outline, copied as vector files into `composeResources/drawable` (`ic_*.xml`,
license in `composeResources/files`). The screens draw them with `components/TextIcon`: as tall as a line of the
text next to them, so they grow with the system font, and in its colour: the caller passes that text's style. No
emoji or text character stands for an icon. One character stays text, because it is not an icon: `─` in place of an
absent measurement.

An icon says nothing to a screen reader by default. It gets a name only when no text next to it says the same: the
value missing behind `FieldWarning`, the number of alerts on an area row, the flame of an area where the heating is on, a button with only an icon. A measurement is read
with its name (`Umidità 45%`), and tests look for these names with `hasContentDescription`.

---

## Layer Structure (inside `shared/commonMain`)

```
org.agrfesta.sh.ui
├── <feature>/          one package per feature (e.g., devices, rooms)
│   ├── <Feature>Screen.kt       — Composable, stateless
│   ├── <Feature>ViewModel.kt    — state holder, event handler
│   └── <Feature>UiState.kt      — sealed class for this screen's state
├── api/                API client interfaces + request/response models
├── components/         reusable cross-feature composables (e.g., AppHeader)
├── navigation/         nav graph definition and route constants
└── theme/              MaterialTheme setup, colors, typography
```

Platform-specific implementations (e.g., `platform/AndroidTokenRepository.kt`) live in `androidMain` and are injected at the entry point.

---

## Screen Anatomy

Every screen follows this exact structure:

### UiState
```kotlin
sealed class DevicesUiState {
    data object Loading : DevicesUiState()
    data class Success(val devices: List<Device>) : DevicesUiState()
    data class Error(val message: String) : DevicesUiState()
}
```

### ViewModel
```kotlin
class DevicesViewModel(
    private val apiClient: DeviceApiClient,
    private val scope: CoroutineScope,
) {
    private val _uiState = MutableStateFlow<DevicesUiState>(DevicesUiState.Loading)
    val uiState: StateFlow<DevicesUiState> = _uiState.asStateFlow()

    fun loadDevices() {
        scope.launch { /* ... */ }
    }
}
```

- The `CoroutineScope` is **always injected** — never created inside the ViewModel — so tests can pass a `TestScope`.
- No `viewModelScope` from AndroidX: using an injected scope keeps the ViewModel testable in `commonTest`.

### Composable screen
```kotlin
@Composable
fun DevicesScreen(viewModel: DevicesViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    DevicesContent(uiState = uiState, onRetry = viewModel::loadDevices)
}

@Composable
private fun DevicesContent(uiState: DevicesUiState, onRetry: () -> Unit) {
    // pure rendering, no ViewModel reference
}
```

The `Content` composable is a private rendering function that takes only plain values and lambdas — this is what `@Preview` and Compose UI tests target.

---

## Naming Conventions

| Artifact | Convention | Example |
|---|---|---|
| Screen composable | `<Feature>Screen` | `DevicesScreen` |
| Rendering composable | `<Feature>Content` (private) | `DevicesContent` |
| ViewModel | `<Feature>ViewModel` | `DevicesViewModel` |
| UI state | `<Feature>UiState` | `DevicesUiState` |
| API client interface | `<Feature>ApiClient` | `DeviceApiClient` |
| API client implementation | `Ktor<Feature>ApiClient` | `KtorDeviceApiClient` |
| Test class | `<Subject><MethodOrBehavior>Test` | `DevicesViewModelLoadDevicesTest` |

---

## System Boundaries

The following are the **only** places where mocks are used in tests:

| Boundary | Interface location | What crosses it |
|---|---|---|
| Smart Home backend API | `api/` | HTTP calls (Ktor or similar) |
| Platform APIs | `platform/` | Camera, filesystem, OS permissions, clock |
| Navigation | `navigation/` | Screen transitions triggered by ViewModel events |

All other collaborators (domain logic, UiState transformations, ViewModel methods) are tested with real implementations.

---

## Application Flows

### Startup Flow

```
MainActivity
  ├── creates: AppDependencies (TokenRepository, API clients)
  └── retains: RetainedViewModels (AndroidX ViewModel, survives the activity recreation)
                 ├── creates: StartupViewModel, AuthViewModel, HomeViewModel
                 └── calls:   startupViewModel.checkToken()

With manual wiring and no DI framework, it then observes:
                        │
                        ▼
              StartupUiState (StateFlow)
              ├── Loading        → PikestaApp shows CircularProgressIndicator
              ├── TokenPresent   → AppNavGraph starts at Routes.HOME
              └── TokenAbsent    → AppNavGraph starts at Routes.AUTH
```

`collectAsState()` is called in the top-level entry-point Composable and the resolved `UiState` is passed down as a parameter, so child Composables receive plain state rather than collecting the `StateFlow` themselves.

---

### Auth Flow

```
AuthScreen
  └── AuthContent (expect/actual — platform-specific)
        ├── androidMain: QR scanner via CameraX + ML Kit
        └── jvmMain:     only the invalid token message, for the tests

User scans the QR code
  │
  ▼
AuthViewModel.saveToken(token)
  ├── TokenRepository.saveToken(token)   [IO dispatcher]
  └── emits navigationEvent (Channel: kept until AppNavGraph collects it)
        │
        ▼
AppNavGraph collects navigationEvent
  └── navigate to Routes.HOME, popUpTo(AUTH) inclusive
```

When auth is reached after an unauthorized error, `tokenInvalid = true` is passed to `AuthScreen`
so it can show a contextual message to the user.

---

### Unauthorized Redirect Flow

```
HomeViewModel.loadHome()
  └── HomeApiClient.fetchHome(token)
        └── HomeApiResult.Unauthorized
              │
              ▼
        HomeViewModel emits unauthorizedEvent (Channel: kept until AppNavGraph collects it)
              │
              ▼
        AppNavGraph collects unauthorizedEvent
          ├── tokenInvalid = true
          └── navigate to Routes.AUTH, popUpTo(HOME) inclusive, single top
```

---

### Heating Command Flow

```
User confirms in HomeContent
  │
  ▼
HomeViewModel.setHeatingEnabled(enabled)
  ├── HomeUiState.Success.pendingHeatingEnabled = enabled   (switch blocked)
  └── HeatingApiClient.setEnabled(token, enabled)           [gives up after 3 minutes]
        ├── Success       → heatingActive takes the confirmed value;
        │                   failedHeaters not empty → switchOffWarning
        ├── Unauthorized  → stream cancelled, then the Unauthorized Redirect Flow
        └── error/timeout → switchOnFailed, or switchOffWarning on a switch-off
```

The stream keeps updating the data while the command is in progress. A stream event replaces the data
and keeps the outcome of the command, unless the event makes it obsolete.

`HomeViewModel.setHeatingStrategy(strategy)` follows the same flow with its own state (`pendingStrategy`,
`failedStrategy`) and gives up after 15 seconds, because the backend answers without waiting for an
evaluation. The two commands can be in progress together; a `401` on one cancels the other.

`KtorHeatingApiClient` uses `defaultCommandHttpClient()`, which has no request timeout: a switch-off can
take minutes to answer, and the default timeouts of the engines (10–15 seconds) would cut it. The caller
owns the deadline.

---

### Area Detail Flow

```
User taps an area row in HomeContent
  │
  ▼
AppNavGraph navigates to Routes.AREA_DETAIL ("areas/{areaId}")
  └── AreaDetailViewModelFactory creates one AreaDetailViewModel per opening
        ├── values of the area  → taken from HomeViewModel.uiState: no second stream
        ├── AreaApiClient.fetchHeatingProfile + HeatingApiClient.fetchProfiles, once per opening
        │     ├── both answer   → ProfileUiState.Loaded
        │     ├── Unauthorized  → as below
        │     └── error         → ProfileUiState.Unavailable, with a retry
        └── AreaApiClient.fetchHeatingSchedule(token, areaId), once per opening and after each confirmed choice
              ├── Success       → the spans of each day; the one in progress follows WeekClock
              ├── Unauthorized  → HomeViewModel.rejectToken(), then the Unauthorized Redirect Flow
              ├── AreaNotFound  → closeEvent: back to Routes.HOME
              └── error         → ScheduleUiState.Unavailable, with a retry
```

The ViewModel is held by the back stack entry: it survives the recreation of the activity and ends when the
user goes back. A stream event without the area emits `closeEvent` too.

The detail also calls `HomeViewModel.connectStream()`: Android can close the app in the background and reopen
it on the detail, without passing from the dashboard.

`AreaDetailViewModel.chooseProfile(profileId)` sends a choice at once and gives up after 15 seconds. The profile in
view changes only when the backend confirms it, and then the schedule is read again. After a choice of no profile the
backend would answer with a default schedule that looks like a real one, so the schedule is read only when an event of
the stream brings a target. `HomeViewModel.homeUpdates` gives every event: `uiState`, a `StateFlow`, says nothing when
an event repeats the values of the previous one.

`KtorAreaApiClient` uses `defaultCommandHttpClient()` too, so the 15 seconds of the ViewModel are the deadline for an
answer. Only opening the connection keeps the default timeout of the engine.

An area with `heaterOn` `null` has no heater: its detail shows neither the profile nor the schedule.

`DaySchedule.kt` turns the weekly schedule into the spans of a day, with no Compose or platform dependency.
Days and times use `Weekday` and `TimeOfDay`, because `java.time` is not available on the minimum Android version.
`ScheduleChange.kt` finds the next moment the temperature changes, up to the same day of the next week, and
`WarmthScale.kt` places a temperature between the coldest and the warmest of the week, for the grey of its span.
The detail tells until when the target lasts only while heating is active and the target is the one of the span in
progress: a target set in another way has no end that the schedule knows.

The bars are drawn on a `Canvas`, which has no semantics: a screen reader reads the spans listed under them. The open
day is kept with `rememberSaveable`, so a rotation leaves it open.

---

### Dependency Wiring (entry point)

The entry point is the only place where concrete implementations are instantiated:

| Artifact | Implementation |
|---|---|
| `TokenRepository` | `AndroidTokenRepository` (EncryptedSharedPreferences) |
| `HomeApiClient` | `KtorHomeApiClient(BuildConfig.BASE_URL)` |
| `HeatingApiClient` | `KtorHeatingApiClient(BuildConfig.BASE_URL)` |
| `AreaApiClient` | `KtorAreaApiClient(BuildConfig.BASE_URL)` |
| `WeekClock` | `AndroidWeekClock` |
| `CoroutineScope` | `viewModelScope` of `RetainedViewModels` |
| `CoroutineScope` of the area detail | `viewModelScope` of its back stack entry |

Android recreates the activity on a rotation, and on a change of theme, font size or window size.
`RetainedViewModels`, an AndroidX `ViewModel`, holds the screen ViewModels so that their state, the stream
and the commands in progress survive. State that lives in a composable and must survive too uses
`rememberSaveable`. `HomeScreen` calls `connectStream()` each time it enters the composition: the call does
nothing while a stream is open.

---

## Open Decisions

The following are **not yet decided** and will be documented here once resolved:

- ~~Navigation library~~ → **`org.jetbrains.androidx.navigation:navigation-compose`** (multiplatform port of Compose Navigation)
- HTTP client library (Ktor assumed, not yet implemented)
- Dependency injection approach (manual wiring vs. a DI framework)
- Offline/caching strategy
