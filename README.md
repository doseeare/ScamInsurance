# Scam Insurance

A dark comedy about a first shift at a call centre selling impossible promises.
Meet three people, choose your words, and see each conversation from the other side.

The game is a **Compose Multiplatform** application for **Android, iOS and Web (JavaScript + WebAssembly)**.
Its UI, navigation, ViewModels, prompts, game rules and save format are shared Kotlin code.
The project was migrated in place using the sibling `ScamInsurance 2` template; the original repository
and Android application ID (`kg.doseeare.si`) are preserved.

## Project layout

```text
shared/src/
  commonMain/kotlin/kg/doseeare/si/
    App.kt                 # shared themed entry point
    game/                  # scenarios, immutable state, transitions, journal, AI interfaces
    presentation/          # GameViewModel and OfflineDiagnosticsViewModel, StateFlow
    ui/                    # all game screens, Voyager navigation and tabs
    di/                    # common Koin definitions
    data/                  # portable journal/reply persistence
    ai/                    # callback adapter for official Firebase Swift/JS SDKs
  androidMain/             # Firebase AI Logic + Nano, SharedPreferences, Android bindings
  iosMain/                 # ComposeUIViewController, NSUserDefaults, Swift bridge boundary
  webMain/                 # browser bindings shared by JS and Wasm
  jsMain/, wasmJsMain/     # small JavaScript interop implementations
  commonTest/              # game, prompts, ViewModels, save compatibility and bridge tests
androidApp/                # Android Application, Activity, App Check, manifest and resources
webApp/                    # ComposeViewport entry point, HTML, Firebase JS bridge
  src/webMain/resources/firebase-bridge.js
  src/webMain/resources/firebase-config.example.js
iosApp/                    # Xcode host, Firebase Swift bridge and SPM dependencies
```

Write screens, gameplay and presentation logic in `shared/src/commonMain`.
Platform SDK calls belong in platform adapters. There is no second implementation of the game UI.
`shared` is a library; `androidApp`, `webApp` and the Xcode app host the same `App()`.

## Architecture

Koin starts once at the platform entry point. Common definitions create AndroidX multiplatform ViewModels;
platform modules supply `GameSessionStore`, `NpcDialogueProvider` and `OfflineModelDiagnostics`.
The game and diagnostics share one Firebase provider per platform.

Voyager's root `Navigator` owns the desk and Offline routes. The desk's `TabNavigator` renders Line,
Dossier and Report. A `ViewModelStore` registered with Voyager's `ScreenLifecycleStore` scopes each
ViewModel to its screen on all targets. Covering a screen retains its state; popping it clears its
ViewModels and cancels their `viewModelScope`. Android hardware Back and shared in-app Back are supported.

ViewModels expose immutable `StateFlow`, observed with `collectAsStateWithLifecycle`.
The engine decides all outcomes and scores. AI only generates bounded NPC dialogue from shared prompts.
Accepted replies and the SDK-reported inference source are persisted. A failed request or a 150-second
overall timeout uses an explicitly labelled authored story fallback. Restart cancels old generation and
prevents a late response from entering the new shift.

`PersistentGameSessionStore` keeps the original `journal_v1` and `lines_v1` keys and formats.
Android still uses the `first_shift` preferences file, so an APK update retains existing progress.
iOS uses NSUserDefaults, Web uses localStorage (memory fallback if storage is unavailable).
Saves are local to each device; cross-device synchronization is not implemented.

## Run and verify

Requirements: JDK 17+ supported by the Android Gradle plugin, Android SDK 37, and network access for
initial dependency downloads. Gradle manages the Web toolchain. iOS requires full Xcode with the iOS 26 SDK.

### Android

Put the existing Firebase Android configuration in `androidApp/google-services.json` (ignored by Git).
From `androidApp`, use Android CLI:

```sh
android build -- :androidApp:assembleDebug :shared:testAndroidHostTest :androidApp:lintDebug
android run /absolute/path/to/ScamInsurance/androidApp/build/outputs/apk/debug/androidApp-debug.apk
```

If needed, invoke Android CLI by `$HOME/Library/Android/sdk/cmdline-tools/latest/bin/android`.
UI tests remain in `androidApp/src/androidTest`:

```sh
android build -- :androidApp:connectedDebugAndroidTest
```

The tests use isolated Koin dependencies and in-memory saves. The test runner may reinstall the app;
back up existing device data before connected tests. Release: `android build -- :androidApp:assembleRelease`.

### Web

From the repository root:

```sh
./gradlew :webApp:wasmJsBrowserDevelopmentRun
# JavaScript alternative:
./gradlew :webApp:jsBrowserDevelopmentRun
# Static production distributions:
./gradlew :webApp:wasmJsBrowserDistribution :webApp:jsBrowserDistribution
# Shared tests on JavaScript/Node:
./gradlew :shared:jsNodeTest
```

Open the localhost URL printed by Gradle. Production files are under
`webApp/build/dist/wasmJs/productionExecutable` or `webApp/build/dist/js/productionExecutable`.
Use compatible Chrome Desktop to test local Nano inference. Other browsers can play through the cloud
when Firebase is configured, or use explicitly labelled authored replies when AI is unavailable.

### iOS

Open `iosApp/iosApp.xcodeproj` in Xcode. SPM resolves FirebaseAILogic, FirebaseCore and FirebaseAppCheck.
For a physical iPhone, create the ignored `iosApp/Configuration/Local.xcconfig` containing `TEAM_ID=YOUR_APPLE_TEAM_ID`.
Select an iPhone or Apple Silicon simulator,
and run the `iosApp` scheme. Xcode builds and embeds the `Shared` Kotlin framework automatically.

Register the iOS app with bundle ID `kg.doseeare.si` in Firebase project `scam-insurance-game`.
Place its `GoogleService-Info.plist` in `iosApp/iosApp/` (ignored by Git; Xcode's synchronized group includes it).
Without the file, the game opens with authored fallback dialogue. Local Apple Foundation Models require
iOS 26+ and enabled Apple Intelligence on compatible hardware. Older iOS uses cloud AI when configured.

## Firebase AI Logic and App Check

All three platforms use the **official Firebase AI Logic SDK**. The Swift SDK is integrated through SPM,
not CocoaPods; the JS SDK is loaded lazily from the official Firebase CDN. Kotlin builds prompts and
consumes a small JSON callback bridge, with cancellation and stale-response protection.

- **Android:** `PREFER_ON_DEVICE`, cloud model `gemini-3.5-flash-lite`. Checks STABLE, PREVIEW and
  PREVIEW_FAST independently; prefers ready PREVIEW_FAST, PREVIEW, then STABLE. The same provider
  serializes generation, model downloads and strict local tests. The earlier OnePlus test reported
  STABLE / AVAILABLE / `nano-v4-fast`; availability is device-specific.
- **Web:** `PREFER_ON_DEVICE` via Firebase AI Logic and Chrome's local model, with the same cloud model.
  Local model preparation is initiated from a player action. Diagnostics inspect browser availability;
  actual generation and local tests always call Firebase. JS and Wasm use the same bridge.
- **iOS:** Firebase hybrid sessions prefer `FirebaseAI.SystemLanguageModel.default` and fall back to a
  Gemini cloud model. Each game prompt uses a fresh session. The SDK's model version determines the
  displayed inference source; local tests reject cloud responses.

### Android configuration

1. Enable AI Logic in `scam-insurance-game`, with the Gemini Developer API provider.
2. Keep App Check enforcement enabled.
3. Run a debug build, find its App Check debug token in Logcat, and register it in Firebase Console.
4. Release builds use Play Integrity; register the production app attestation before distribution.

### Web configuration

1. Register a **Web app** in the same Firebase project; Android's app ID is not a Web app ID.
2. Copy `firebase-config.example.js` to `firebase-config.js` beside it and fill the Web app configuration.
3. Set `SCAM_APPCHECK_SITE_KEY` to your reCAPTCHA Enterprise key for hosted builds.
4. On localhost the bridge enables App Check debug tokens; register the token printed by Firebase.
   Never publish a debug token. Add the hosted origin to the relevant Firebase/App Check configuration.

### iOS configuration

Add the iOS plist above. The shared `iosApp` scheme launches Debug builds with the App Check debug
provider. After the first AI request, copy the **iOS installation's** `App Check debug token` from the
Xcode console into Firebase Console → App Check → the **Apple app** → Manage debug tokens. The Web
app's registered token does not register an iOS installation.

Release builds use App Attest with the required `production` environment entitlement. Register the
Apple app with the App Attest provider in Firebase App Check before distributing a Release build;
the Apple Developer app identifier and provisioning profile must support the App Attest capability.
Debug builds do not require that entitlement. Apple Intelligence downloads and availability are managed
by iOS, not by the app.

With full Xcode 26+ installed, an unsigned Apple Silicon simulator build can be verified with:

```bash
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build
```

The opening lines and educational reports are authored. Later NPC replies attempt AI generation.
SDK integration and successful builds do not prove that project-side API setup, App Check or local model
availability is configured. Web/iOS each need their own Firebase app registration and attestation.

## Offline diagnostics

Open OFFLINE to check the current platform's device model. Android shows all three AICore variants;
Web/iOS show their system model. A local test uses local-only Firebase execution, checks the actual source,
and shows the response and elapsed time. Cloud and authored replies cannot pass a local test.
On Android, downloads report progress. On iOS, enable Apple Intelligence in system Settings to prepare the model.

## References

- [Firebase Android hybrid inference](https://firebase.google.com/docs/ai-logic/hybrid/android/get-started)
- [Firebase Web hybrid inference](https://firebase.google.com/docs/ai-logic/hybrid/web/get-started)
- [Firebase Apple hybrid inference](https://firebase.google.com/docs/ai-logic/hybrid/ios/get-started)
- [Compose Multiplatform ViewModels](https://kotlinlang.org/docs/multiplatform/compose-viewmodel.html)
