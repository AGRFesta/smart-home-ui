This is a Kotlin Multiplatform project targeting Android. A JVM target exists only to run the tests of the shared code.

* [/shared](./shared/src) holds all the logic and the UI.
  It contains several subfolders:
  - [commonMain](./shared/src/commonMain/kotlin) is for the production code.
  - [androidMain](./shared/src/androidMain/kotlin) is for the Android-specific code.
  - [jvmMain](./shared/src/jvmMain/kotlin) holds only what the JVM target needs to compile and run the tests.
* [/androidApp](./androidApp/src) is the entry point of the Android application.

### Developer setup

Before running the app, create a `local.properties` file in the project root (already git-ignored) and add:

```
smart_home.base_url=https://<your-server>
```

This value is injected at build time into `BuildConfig.BASE_URL`.

### Environment variables (CI/CD)

In CI environments where `local.properties` is not available, the following environment variables can be used instead:

| Variable | Description |
|---|---|
| `SMART_HOME_BASE_URL` | Base URL of the Smart Home backend (fallback for `smart_home.base_url`) |
| `KEYSTORE_PATH` | Absolute path to the release `.jks` keystore file |
| `STORE_PASSWORD` | Password for the keystore store |
| `KEY_ALIAS` | Alias of the signing key inside the keystore |
| `KEY_PASSWORD` | Password for the signing key |

`KEYSTORE_PATH` is optional for local/debug builds. If set, all four signing variables must be provided or the build will fail explicitly.

### Running the app

Use the run configurations provided by the run widget in your IDE's toolbar. You can also use these commands and options:

- Android app: `./gradlew :androidApp:assembleDebug`

### Running tests

Use the run button in your IDE's editor gutter, or run tests using Gradle tasks:

- Android tests: `./gradlew :shared:testAndroidHostTest`
- Shared tests on the JVM: `./gradlew :shared:jvmTest`

---

Learn more about [Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html)…