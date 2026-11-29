# Scam Insurance

A satirical video-call game about impossible insurance. Meet an AI customer, choose what to say,
and watch an illustrated character react. All customer speech and player choices are generated live.
Offers are fictional: no real payments or personal information are involved.

## Gameplay

Each call starts at zero trust. AI returns a short customer reply and three player choices:
one has a score from +1 to +5, one from −5 to −1, and one is zero. Scores and categories are hidden
in the selection UI. The application validates and shuffles the choices once, then saves their order.

- Trust **≥ +15**: the fictional insurance is sold.
- Trust **≤ −15**: the customer recognises the deception; game over.
- **12 replies** without either threshold: the customer leaves without a purchase.
- The player can also end the call without a purchase.

The engine determines outcomes, including threshold overshoots. AI cannot award extra points, extend a
finished call or change the rules. The final screen shows the outcome, balance and number of replies.

## Shared architecture

This is a Compose Multiplatform application with a shared Material 3 UI, Koin dependency injection,
Voyager navigation, AndroidX ViewModels, coroutines, StateFlow and Kotlin serialization.

```text
shared/src/commonMain/kotlin/kg/doseeare/si/
  game/          typed call state, pure engine, character facts, AI contract and prompt
  presentation/  GameViewModel and OfflineDiagnosticsViewModel
  ai/            bounded validation/retry policy and Swift/JS callback bridge
  data/          versioned local persistence
  ui/            Material 3 call screen, vector Canvas portrait and diagnostics
  di/            shared Koin definitions
shared/src/androidMain/  Firebase Kotlin SDK, Android preferences and bindings
shared/src/iosMain/      ComposeUIViewController, NSUserDefaults and Swift bridge boundary
shared/src/webMain/      browser bindings shared by JS and Wasm
androidApp/             Android host and App Check providers
iosApp/                 SwiftUI host, official Firebase Swift SDK through SPM
webApp/                 ComposeViewport host and official Firebase JS SDK bridge
```

The call uses explicit opening, choosing, responding and finished phases. A recoverable error is
represented in presentation state, with the pending operation retained in the save. The UI preserves
the previous customer reply while waiting. Choices are disabled until a validated reply arrives.

Selecting a choice applies its score once and saves the pending next request **before** generation.
Call IDs, turn IDs, request IDs and a ViewModel operation revision reject duplicate clicks and stale
responses. Restart and cancellation cancel outstanding work; JS also discards late callbacks when an
SDK operation cannot be physically cancelled. ViewModels are owned by Voyager screen lifecycle stores.

## AI contract and hybrid execution

The first request generates an opening and three choices. Each following request generates a reaction
and the next choices together. After a terminal threshold or turn limit, only a closing customer reply
is requested, with an empty choices array. Character facts and accepted conversation form each prompt;
SDK chat history is not relied upon.

The common contract accepts only an object with `npcText` and `choices`; each choice contains `id`,
`text` and an integer `score`. It validates lengths, unique identifiers/text, score distribution and
terminal replies. Invalid responses never become game state. The contract also rejects payment-card
and credential requests rather than trusting prompt instructions alone. There are **no scripted dialogue,
fixed player-choice or story fallback providers in runtime**.

Each platform uses the official Firebase AI Logic SDK:

| Platform | Preferred execution | Cloud fallback |
| --- | --- | --- |
| Android | Gemini Nano via Firebase on-device extension / AICore | Gemini through Firebase AI Logic |
| iOS | Apple Foundation Models via Firebase model sessions | Gemini through Firebase AI Logic |
| Web | Compatible Chrome's device model via Firebase JS SDK | Gemini through Firebase AI Logic |

Generation prefers on-device execution. A malformed response gets one repair attempt, followed by an
explicit cloud request with a JSON response schema. A transport failure skips the format-repair step.
The overall operation is time bounded. The cloud model is `gemini-3.5-flash-lite`. Normal game generation
has a 768-token output budget; local-only diagnostic requests remain short.

The UI reports SDK-derived `ON_DEVICE` or `IN_CLOUD`, and never labels authored text as an AI result.
If both paths fail, the call remains saved with a Retry action. No dialogue is substituted and scores
are not reapplied. Offline diagnostics use strictly local execution and reject cloud responses.

## Portraits and design

The shared UI uses Material 3 surfaces, cards, typography and system-aware light/dark colour schemes.
Phones have a scrollable layout; wide windows use two columns. A square video-call card contains a
procedural Compose Canvas portrait: face, ears, neck, clothing, hair, eyes, brows and mouth.

`AvatarSpec` is created once from a saved random seed. Skin, clothing, hair, hairstyle and background
are independent of personality and scoring. Positive, neutral and negative expressions follow the last
selected score, with subtle blinking, breathing and expression transitions. No avatar image service or
bitmap portraits are used.

## Persistence

Version 2 stores the complete call in `ai_call_v2`: character, avatar, trust, accepted history, current
choice order and pending request. Android uses SharedPreferences (`first_shift`), iOS NSUserDefaults,
and Web localStorage with a memory fallback when persistent browser storage is unavailable.

Pending requests can be retried after restoring the app without awarding points again. Older version-1
saves and malformed/incompatible saves prompt the player to start a new call. They are never replayed
through removed story scripts. Saves are local; cross-device sync is not implemented.

## Firebase setup

Use Firebase project `scam-insurance-game`, enable AI Logic with the Gemini Developer API provider, and
keep App Check enforcement enabled. Configuration files and debug tokens must not be committed.

- Android: put `google-services.json` in `androidApp/`. Debug uses the App Check debug provider;
  Release uses Play Integrity. Register the relevant debug installation or production attestation.
- iOS: put the matching `GoogleService-Info.plist` in `iosApp/iosApp/`, bundle ID `kg.doseeare.si`.
  Debug uses the App Check debug provider. Register the **iOS installation's** console token on the Apple
  app in Firebase App Check. Release uses App Attest with the production entitlement and requires a
  matching Apple Developer capability/provisioning profile.
- Web: copy `webApp/src/webMain/resources/firebase-config.example.js` to `firebase-config.js` and fill
  the Web app configuration. Localhost uses a registered browser debug token. Public hosting requires
  `SCAM_APPCHECK_SITE_KEY` and the appropriate reCAPTCHA Enterprise domain configuration.

App Check debug tokens are specific development credentials, not end-user authentication.

## Build and run

Android SDK 37, a supported JDK and full Xcode 26.3+ are used by this workspace. Initial dependency
downloads require network access. Gradle manages the Node toolchain. Do not copy machine-specific proxy
settings into the project; configure the network for your own environment.

Android, from `androidApp/`:

```sh
android build -- :androidApp:assembleDebug :shared:testAndroidHostTest :androidApp:lintDebug
android run /absolute/path/to/ScamInsurance/androidApp/build/outputs/apk/debug/androidApp-debug.apk
android build -- :androidApp:assembleDebugAndroidTest
# Only with a connected test device:
android build -- :androidApp:connectedDebugAndroidTest
```

If needed, invoke Android CLI at `$HOME/Library/Android/sdk/cmdline-tools/latest/bin/android`.
UI tests use isolated Koin dependencies and test-only AI fixtures. They may reinstall the app.

The opt-in `LiveFirebaseAiTest` checks a real cloud-generated game packet (no fixtures). Register the
connected Android installation's App Check debug token first, then run:

```sh
android build -- :androidApp:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=kg.doseeare.si.LiveFirebaseAiTest \
  -Pandroid.testInstrumentationRunnerArguments.liveFirebase=true
```

Without `liveFirebase=true` this network-dependent test is skipped. Android maps the SDK's inference
source constants explicitly; its display strings (`On Device` and `In Cloud`) are not protocol values.

Web, from the repository root:

```sh
./gradlew :webApp:wasmJsBrowserDevelopmentRun
./gradlew :webApp:jsBrowserDistribution :webApp:wasmJsBrowserDistribution :shared:jsNodeTest
```

iOS: open `iosApp/iosApp.xcodeproj`, choose scheme `iosApp` and an Apple Silicon iPhone simulator,
then press Cmd+R. For a physical device, create the ignored `iosApp/Configuration/Local.xcconfig` with
`TEAM_ID=YOUR_APPLE_TEAM_ID`. Xcode builds `Shared.framework` automatically.

```sh
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build
```

Shared tests cover contract rejection, bounded fallback, score thresholds/overshoots, expiry, duplicate
actions, failed saves, pending-request restoration, stale responses and stable avatar/choice persistence.
All fixed AI replies are restricted to test sources.

Successful builds do not prove live AI or offline execution. Verify the actual source in a running app.
Apple local execution needs eligible hardware with Apple Intelligence enabled. Chrome local execution
needs a supported browser/device and model preparation initiated by the user. Android availability
depends on the device's AICore/model configuration.

## SDK documentation

- [Android hybrid inference](https://firebase.google.com/docs/ai-logic/hybrid/android/get-started)
- [Apple hybrid inference](https://firebase.google.com/docs/ai-logic/hybrid/ios/get-started)
- [Web hybrid inference](https://firebase.google.com/docs/ai-logic/hybrid/web/get-started)
- [Structured output](https://firebase.google.com/docs/ai-logic/generate-structured-output)
