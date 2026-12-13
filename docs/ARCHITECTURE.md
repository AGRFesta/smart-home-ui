# Architecture

## Principles

1. **Shared-first:** all logic and UI lives in `shared/commonMain`. Code moves to a platform-specific source set only when it must (e.g., Android permissions, desktop file dialogs).
2. **Stateless composables:** Composables receive state and emit events — they contain no business logic and no direct API calls.
3. **ViewModel owns state:** each screen has exactly one ViewModel that holds a `StateFlow<UiState>` and is the single source of truth for that screen.
4. **Depend on interfaces at boundaries:** ViewModels depend on interfaces (`ApiClient`, `Repository`), never on concrete HTTP or storage implementations.

---

## Module Dependencies

```
androidApp  ──┐
              ├──▶  shared  ──▶  (external libs only)
desktopApp  ──┘
```

- `androidApp` and `desktopApp` depend on `shared`. They are thin shells: entry point + dependency wiring only.
- `shared` has no knowledge of `androidApp` or `desktopApp`.
- No circular dependencies between modules.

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

Platform-specific implementations (e.g., `api/KtorDeviceApiClient.kt`) live in `androidMain` / `jvmMain` and are injected at the entry point.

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
Android: MainActivity
  ├── creates: AppDependencies (TokenRepository, API clients)
  └── retains: RetainedViewModels (AndroidX ViewModel, survives the activity recreation)
                 ├── creates: StartupViewModel, AuthViewModel, HomeViewModel
                 └── calls:   startupViewModel.checkToken()

Desktop: main.kt
  ├── creates: TokenRepository, API clients
  ├── creates: StartupViewModel, AuthViewModel, HomeViewModel
  └── calls:   startupViewModel.checkToken()

Both, with manual wiring and no DI framework, then observe:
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
        ├── jvmMain:     TextField + Button  (user pastes token)
        └── androidMain: QR scanner via CameraX + ML Kit

User submits token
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
User taps an area card in HomeContent
  │
  ▼
AppNavGraph navigates to Routes.AREA_DETAIL ("areas/{areaId}")
  └── AreaDetailViewModelFactory creates one AreaDetailViewModel per opening
        ├── values of the area  → taken from HomeViewModel.uiState: no second stream
        └── AreaApiClient.fetchHeatingSchedule(token, areaId), once per opening
              ├── Success       → the spans of each day; the one in progress follows WeekClock
              ├── Unauthorized  → HomeViewModel.rejectToken(), then the Unauthorized Redirect Flow
              ├── AreaNotFound  → closeEvent: back to Routes.HOME
              └── error         → ScheduleUiState.Unavailable, with a retry
```

The ViewModel is held by the back stack entry: it survives the recreation of the activity and ends when the
user goes back. A stream event without the area emits `closeEvent` too.

The detail also calls `HomeViewModel.connectStream()`: Android can close the app in the background and reopen
it on the detail, without passing from the dashboard.

`DaySchedule.kt` turns the weekly schedule into the spans of a day, with no Compose or platform dependency.
Days and times use `Weekday` and `TimeOfDay`, because `java.time` is not available on the minimum Android version.

---

### Dependency Wiring (entry points)

Both entry points follow the same pattern — they are the only place where concrete implementations are instantiated:

| Artifact | Android | Desktop |
|---|---|---|
| `TokenRepository` | `AndroidTokenRepository` (EncryptedSharedPreferences) | `DesktopTokenRepository` (`~/.pikesta/token`) |
| `HomeApiClient` | `KtorHomeApiClient(BuildConfig.BASE_URL)` | `KtorHomeApiClient(BuildConfig.BASE_URL)` |
| `HeatingApiClient` | `KtorHeatingApiClient(BuildConfig.BASE_URL)` | `KtorHeatingApiClient(BuildConfig.BASE_URL)` |
| `AreaApiClient` | `KtorAreaApiClient(BuildConfig.BASE_URL)` | `KtorAreaApiClient(BuildConfig.BASE_URL)` |
| `WeekClock` | `AndroidWeekClock` | `DesktopWeekClock` |
| `CoroutineScope` | `viewModelScope` of `RetainedViewModels` | `MainScope()` (via `remember`) |
| `CoroutineScope` of the area detail | `viewModelScope` of its back stack entry | `viewModelScope` of its back stack entry |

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
