# iOS judge distribution

The app uses bundle ID `kg.doseeare.si`, the shared Compose UI, and Firebase AI Logic. Release builds retain the production App Attest entitlement. Debug App Check tokens are not a production distribution method.

## Prepared on this Mac

Run commands from the repository root:

```sh
bash iosApp/scripts/prepare-distribution.sh archive-unsigned
```

This verifies an arm64 Release device build and produces an unsigned `.xcarchive` under `artifacts/ios-distribution/`. An unsigned archive cannot be installed on an iPhone or submitted to TestFlight. A simulator `.app` also runs only in a compatible iOS simulator.

If Gradle reports a refused connection to an old local proxy, prefix the command with `SCAM_IOS_DIRECT_NETWORK=1`. This bypasses the proxy for this build without editing global settings.

## Required before TestFlight

1. Enroll in the paid Apple Developer Program and create the matching app record in App Store Connect. The account owner must complete any agreements.
2. Add the account in Xcode Settings → Accounts. Configure the team, an Apple Distribution certificate with its private key, and an App Store distribution provisioning profile for `kg.doseeare.si`. Enable App Attest for the App ID.
3. Copy `iosApp/Configuration/Local.xcconfig.example` to `Local.xcconfig` and replace the placeholder with the ten-character Team ID. This local file is ignored by Git. Alternatively pass `SCAM_IOS_TEAM_ID` to the script.
4. Ensure `iosApp/iosApp/GoogleService-Info.plist` is present for this bundle ID and Firebase project. Register the iOS app with the production App Attest provider in Firebase App Check. Verify AI Logic on a signed physical-device build.

## Signed archive and local IPA export

Use a new build number for every App Store Connect upload:

```sh
SCAM_IOS_BUILD_NUMBER=2 bash iosApp/scripts/prepare-distribution.sh archive-signed
SCAM_IOS_BUILD_NUMBER=2 bash iosApp/scripts/prepare-distribution.sh export
```

The script checks the team and signing identity before building, and requires an Apple Distribution identity for IPA export. Automatic archive signing may use Apple Development; export re-signs the app for App Store Connect. Provisioning must already be configured. If the account owner wants Xcode to create or update provisioning resources, explicitly add `SCAM_IOS_ALLOW_PROVISIONING=1`; this option can change Developer account resources.

The export uses `app-store-connect` and writes the IPA locally; it does not upload anything. The example export configuration is at `iosApp/Configuration/ExportOptions.example.plist`. The concrete Team ID is written only into the ignored artifacts directory.

Open the signed archive in Xcode Organizer, validate, and distribute to App Store Connect, or upload the exported IPA through Transporter. The account owner must answer export-compliance questions based on the final app. After processing, add judges through TestFlight. External testers require a public link or invitation and Apple's beta app review; provide review notes explaining the insurance-selling game, AI fallback, and the App Check configuration. A reviewer should never need a developer debug token.

Do not distribute Firebase App Check debug tokens, signing private keys, or account credentials with the artifacts.
