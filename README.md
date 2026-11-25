# Scam Insurance

A dark comedy about a first shift at a call centre selling impossible promises.
Meet three people, choose your words, and see each conversation from the other side.

## Playable slice

- Three callers, three exchanges each, early hang-up and two shift endings.
- Line, dossier, transcript and post-call reflection screens.
- A one-answer knowledge check per call; scores cannot be repeatedly awarded.
- Automatic local save after every action, restored from a validated event journal.
- Firebase AI Logic generates short NPC replies with a bounded, single-turn context.
- Accepted AI replies and their actual inference source are saved, so restored transcripts keep the original wording.
- A 150-second overall timeout or failed request uses an explicitly labelled authored fallback.
- The Offline dialog checks STABLE, PREVIEW and PREVIEW_FAST independently, shows model identifiers, offers downloads and runs a strict local-only test.
- English interface, Jetpack Compose, Android API 26+.

## Firebase setup

Project: `scam-insurance-game`. Android application ID: `kg.doseeare.si`.

The supplied `app/google-services.json` has been validated against both IDs and is excluded from version control.
For another checkout, download this Android app's config from Firebase Project settings and put it in `app/`.

1. Enable Firebase AI Logic in the Firebase console and select the Gemini Developer API provider.
2. Keep App Check enforcement enabled for Firebase AI Logic.
3. Run a debug build. Find the App Check debug token in Logcat (search `DebugAppCheckProvider`).
4. Register that installation's token in Firebase Console → App Check → Apps → Manage debug tokens.
5. Choose a reply in the game to send a real request. The footer distinguishes `ON DEVICE`, `IN CLOUD` and `STORY FALLBACK`.

Debug uses the App Check debug provider. Release uses Play Integrity, and excludes the debug provider dependency.
Configure production App Check/Play Integrity before distributing a release. Do not publish debug tokens or debug builds.

The configured cloud model is `gemini-3.5-flash-lite`, with `PREFER_ON_DEVICE`. Among ready local variants the game prefers PREVIEW_FAST, then PREVIEW, then STABLE. It warms the selected local model before its first game response.
Preview variants require the applicable AICore developer-preview enrollment. A stable model can also be Gemini Nano 4: the connected OnePlus 13s reports STABLE / AVAILABLE / `nano-v4-fast`. Check the actual model name rather than assuming that STABLE is an older generation. Reference:
https://firebase.google.com/docs/ai-logic/hybrid/android/configuration-options

The opening lines and educational reports are authored. Subsequent NPC replies attempt AI generation.
Gameplay outcomes and quiz scoring always belong to the game engine.
**Client integration and compilation do not prove that project-side API setup or App Check attestation is working.**

## Build and verify

Use Android CLI from the `app` module directory:

```sh
cd app
android build -- :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest :app:assembleRelease
android run
```

If `android` is not on PATH, use `$HOME/Library/Android/sdk/cmdline-tools/latest/bin/android`.
The debug APK is `app/build/outputs/apk/debug/app-debug.apk` relative to the repository root.
With an online device, run the UI test using `android build -- :app:connectedDebugAndroidTest`.

Render a preview through the open Android Studio project, from the repository root:

```sh
android studio render-compose-preview --project=ScamInsurance --output-image-file=artifacts/previews/first-call.png app/src/main/java/kg/doseeare/si/ui/GameComponents.kt FirstCallPreview
```

## Offline diagnostics

Open OFFLINE and inspect each variant's actual SDK status. UNAVAILABLE applies to that variant only;
SDK_UNAVAILABLE means the Firebase on-device extension is absent, and ERROR preserves a sanitized diagnostic.
Downloads show progress and may be cancelled. Diagnostics do not enable preview settings or accept AICore terms.

For an AVAILABLE variant, Test locally uses a separate Firebase model configured as ONLY_ON_DEVICE,
warms it up, and runs a short English prompt with a 120-second initialization/generation timeout.
A pass requires a nonempty response with `inferenceSource == ON_DEVICE`. The dialog shows the model identifier,
reply and elapsed time. Cloud and authored fallbacks cannot pass this test. Local operations are serialized.
Model inspection and test results are logged under the `ScamOfflineAI` tag without game prompts or credentials.

## Application architecture

Koin starts once from `ScamInsuranceApplication`. `MainActivity` only installs the theme and root composable.
The module binds a single `FirebaseNpcDialogueProvider` to both `NpcDialogueProvider` and `OfflineModelDiagnostics`;
this preserves its shared mutex and warmed-model cache. `GameSessionStore` abstracts the existing preferences store.
The `journal_v1` and `lines_v1` formats remain compatible with earlier builds.

Voyager owns navigation: `Navigator(DeskScreen)` hosts the game and Offline route; the desk uses a `TabNavigator`
with Line, Dossier and Report tabs rendered through `CurrentTab`. Tabs share the desk's AndroidX `GameViewModel`.
The Offline route has its own `OfflineDiagnosticsViewModel`. Both are created with Koin `viewModel` definitions
and `koinViewModel()` using Voyager's screen ViewModelStoreOwner; ViewModels are not singleton bindings.

ViewModels expose immutable `StateFlow` UI states, observed with `collectAsStateWithLifecycle`.
Generation and diagnostic operations live in `viewModelScope`, survive configuration changes, and are cancelled
when their screen owner is disposed. Restart cancels the previous generation and prevents stale replies from
being saved into the new shift. Compose owns rendering, scroll state and Voyager navigation effects only.

The device UI tests use an isolated Koin container and an in-memory session store. The Gradle test runner may
reinstall the app, so back up device saves before running connected tests against an existing installation.
Unit tests cover duplicate actions, restoring accepted replies, cancellation, reset during generation and diagnostic results.

## Structure

- `game/GameEngine.kt`: immutable state, guarded transitions, event-journal replay, dialogue-provider boundary.
- `game/FirstShift.kt`: caller profiles, authored narrative directions and reflection questions.
- `game/DialoguePrompt.kt`: bounded context built from canonical facts and accepted speech.
- `ai/FirebaseNpcDialogueProvider.kt`: Firebase hybrid generation, actual inference source, offline preparation.
- `src/debug/.../AppCheckSetup.kt` and `src/release/.../AppCheckSetup.kt`: variant-specific attestation providers.
- `data/GameSaveStore.kt`: event journal and accepted-dialogue cache in private preferences.
- `ui/ScamInsuranceApp.kt`: Voyager root Navigator, Desk screen, TabNavigator and the Offline route.
- `ui/GameComponents.kt`: stateless game UI and previews.
- `ui/OfflineDiagnosticsScreen.kt`: stateless offline diagnostics UI.
- `presentation/GameViewModel.kt`: game StateFlow, journal commands, saved replies and generation in viewModelScope.
- `presentation/OfflineDiagnosticsViewModel.kt`: status checks, downloads, local tests and cancellation.
- `di/AppModule.kt`: Koin definitions for stores, providers and AndroidX ViewModels.

The hackathon eligibility of the game's thematic framing should be confirmed with the organisers before submission.
