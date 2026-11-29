# Scam Insurance

A satirical video-call game about impossible insurance. Meet an AI customer, choose what to say,
and watch an illustrated character react. All customer speech and player choices are generated live.
Offers are fictional: no real payments or personal information are involved.

The conversation is a chat with a complete local message history. Suggested replies sit above a pinned
message composer. Send a suggestion with its hidden generated score, or type your own pitch (up to
500 characters). Custom messages are assessed by a separate **Gemini 3.5 Flash-Lite** cloud judge through
Firebase AI Logic; the NPC continues using Nano / Foundation Models with its usual cloud fallback.
The judge returns a score from −5 to +5 and a short explanation displayed below your sent message.
Custom-message judging requires internet access. Supported model names are listed in the
[Firebase documentation](https://firebase.google.com/docs/ai-logic/models).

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

The call uses explicit opening, choosing, evaluating, responding and finished phases. A recoverable error is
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

Custom messages add a saved evaluation phase before the normal NPC generation phase. The judge uses
its own model instance, JSON schema, prompt and context. Player text is passed as untrusted dialogue data, not
judge instructions. Invalid scores, missing feedback and unconfirmed cloud provenance are rejected;
one bounded repair is allowed. A pending evaluation retains the original choices and applies no points.
Only an accepted, persisted judgement creates an answered turn and pending NPC request. Retry after
an NPC failure never re-runs the judge or reapplies points. Cancellation, replacement calls and stale
judgements use the same operation and request identity guards as NPC replies.

The common contract accepts only an object with `npcText` and `choices`; each choice contains `id`,
`text` and an integer `score`. It validates lengths, unique identifiers/text, score distribution and
terminal replies. Invalid responses never become game state. The contract also rejects payment-card
and credential requests rather than trusting prompt instructions alone. There are **no scripted dialogue,
fixed player-choice or story fallback providers in runtime**.

The player is always the insurance salesperson; the NPC is the prospective buyer. Prompts label each
history message with its speaker and anchor every turn to the salesperson's latest line. Role checks reject
recognisable seller pitches in NPC speech and buyer requests/refusals in player choices, triggering the
same repair/cloud policy. These checks target clear role reversals, not general semantic classification.
On resume, an unanswered saved packet with a detected role reversal is regenerated without changing
the caller, avatar, accepted answers or points; detected role mistakes are omitted from model context.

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
Phones have a scrollable chat; wide windows keep the caller fixed in the left column while only the
chat history scrolls on the right. Suggested replies and message input remain pinned below. The procedural Compose Canvas portrait
sits inside an illustrated open laptop with a blinking red webcam light. It includes a face, ears,
neck, clothing, hair, eyes, brows and mouth. On narrow screens it docks as a portrait-only floating
window when scrolled away; scrolling back or tapping the window restores the full laptop view.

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

- Android: put `google-services.json` in `androidApp/`. Debug uses the App Check debug provider.
  Release uses reCAPTCHA Enterprise when `ANDROID_APP_CHECK_RECAPTCHA_SITE_KEY` or the ignored
  `local.properties` value `firebase.appCheck.recaptchaSiteKey` is set; otherwise it uses Play Integrity.
  Register the selected production provider for this Android app in Firebase App Check. The reCAPTCHA
  key must be Android-type and restricted to `kg.doseeare.si`; a Web key cannot be reused here.
- iOS: put the matching `GoogleService-Info.plist` in `iosApp/iosApp/`, bundle ID `kg.doseeare.si`.
  Debug uses the App Check debug provider. Register the **iOS installation's** console token on the Apple
  app in Firebase App Check. Release uses App Attest with the production entitlement and requires a
  matching Apple Developer capability/provisioning profile.
- Web: copy `webApp/src/webMain/resources/firebase-config.example.js` to `firebase-config.js` and fill
  the Web app configuration. Localhost uses a registered browser debug token. Public hosting requires
  `SCAM_APPCHECK_SITE_KEY` and the appropriate reCAPTCHA Enterprise domain configuration.

App Check debug tokens are specific development credentials, not end-user authentication.

## Judge distribution

Play the Web build at [scam-insurance-game.web.app](https://scam-insurance-game.web.app/).
No sign-in or developer debug token is required. Start a call, choose a reply, then send your own
message to try the independent AI judge. The player is the salesperson; the illustrated caller is
the customer. Compatible local models are preferred; cloud AI requires a network connection.

Web is the primary route for judges without platform developer accounts. Configure the production
Web reCAPTCHA Enterprise key for `scam-insurance-game.web.app` and
`scam-insurance-game.firebaseapp.com`, register it in App Check, and populate the ignored
`firebase-config.js`. Keep App Check enforcement enabled. Build and publish from the repository root:

```sh
./gradlew :webApp:wasmJsBrowserDistribution
firebase login
firebase deploy --only hosting --project scam-insurance-game
```

`firebase.json` serves the production Wasm bundle, sets its MIME type and revalidates assets on every
visit. Verify a fresh browser can start a call and receive AI output without a development debug token.
Public Web access is ready only after deployment and this live check succeed.
The Compose viewport is mounted inside `#composeApp`, leaving Firebase App Check's reCAPTCHA
elements outside Compose's DOM cleanup.

For Android, create private release-signing properties using
`androidApp/release-signing.properties.example`. Keep the keystore and passwords outside the checkout.
Then run `android build -- :androidApp:assembleRelease :androidApp:bundleRelease :androidApp:lintRelease`.
The APK is for direct installation; the AAB is for store upload. A signed APK still needs a working
production App Check provider for cloud AI. Do not distribute debug tokens. An installed debug build
has a different certificate: installing the release over it will fail; use a separate test device to
avoid deleting local game data.
Firebase Hosting on the Spark plan blocks APK distribution; distribute the signed APK separately.
The Hosting configuration excludes APK/AAB files so adding one to a build directory cannot block
publishing the Web app. An AAB cannot be installed directly on a judge's phone.

For iOS, see [the distribution guide](iosApp/DISTRIBUTION.md) and
`iosApp/scripts/prepare-distribution.sh`. An unsigned arm64 archive verifies compilation but cannot be
installed on an iPhone. TestFlight requires paid Apple Developer membership, signing/provisioning,
App Store Connect setup and review for external testers. A simulator build is simulator-only.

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

## License

Copyright 2026 Dastan Beksultanov.

Licensed under the [Apache License, Version 2.0](LICENSE). Third-party libraries and SDKs retain
their respective licenses and terms.
