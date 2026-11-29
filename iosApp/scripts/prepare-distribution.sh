#!/usr/bin/env bash
# macOS ships Bash 3.2, where nounset rejects an empty optional argument array.
set -eo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
export DEVELOPER_DIR="${DEVELOPER_DIR:-/Applications/Xcode.app/Contents/Developer}"
export JAVA_HOME="${JAVA_HOME:-/Applications/Android Studio.app/Contents/jbr/Contents/Home}"
if [[ "${SCAM_IOS_DIRECT_NETWORK:-0}" == "1" ]]; then
  export GRADLE_OPTS="${GRADLE_OPTS:-} -Dhttp.nonProxyHosts=* -Dhttp.proxyHost= -Dhttps.proxyHost="
fi

MODE="${1:-help}"
VERSION="${SCAM_IOS_VERSION:-1.0}"
BUILD="${SCAM_IOS_BUILD_NUMBER:-1}"
OUTPUT="${SCAM_IOS_OUTPUT_DIR:-$ROOT/artifacts/ios-distribution}"
TEAM="${SCAM_IOS_TEAM_ID:-}"
if [[ -z "$TEAM" && -f "$ROOT/iosApp/Configuration/Local.xcconfig" ]]; then
  TEAM="$(sed -nE 's/^[[:space:]]*TEAM_ID[[:space:]]*=[[:space:]]*([A-Z0-9]{10})[[:space:]]*$/\1/p' "$ROOT/iosApp/Configuration/Local.xcconfig" | head -n 1)"
fi

case "$MODE" in
  archive-unsigned|archive-signed|export) ;;
  *)
    echo "Usage: $0 {archive-unsigned|archive-signed|export}"
    echo "Optional: SCAM_IOS_TEAM_ID, SCAM_IOS_VERSION, SCAM_IOS_BUILD_NUMBER, SCAM_IOS_OUTPUT_DIR"
    echo "Use SCAM_IOS_DIRECT_NETWORK=1 to bypass a stale local Gradle proxy for this build."
    echo "Account provisioning is disabled unless SCAM_IOS_ALLOW_PROVISIONING=1 is explicitly set."
    exit 0
    ;;
esac
[[ "$VERSION" =~ ^[0-9]+\.[0-9]+(\.[0-9]+)?$ ]] || { echo "Invalid version: $VERSION" >&2; exit 2; }
[[ "$BUILD" =~ ^[0-9]+(\.[0-9]+){0,2}$ ]] || { echo "Invalid build number: $BUILD" >&2; exit 2; }
mkdir -p "$OUTPUT"
SIGNED_ARCHIVE="$OUTPUT/ScamInsurance-$VERSION-$BUILD.xcarchive"
UNSIGNED_ARCHIVE="$OUTPUT/ScamInsurance-$VERSION-$BUILD-unsigned.xcarchive"
PROVISIONING=()
if [[ "${SCAM_IOS_ALLOW_PROVISIONING:-0}" == "1" ]]; then
  PROVISIONING=(-allowProvisioningUpdates)
fi

if [[ "$MODE" != "archive-unsigned" ]]; then
  [[ "$TEAM" =~ ^[A-Z0-9]{10}$ ]] || { echo "Set SCAM_IOS_TEAM_ID or TEAM_ID in iosApp/Configuration/Local.xcconfig." >&2; exit 2; }
  if ! security find-identity -v -p codesigning | grep -Eq 'Apple (Development|Distribution):'; then
    echo "No valid Apple signing identity. Configure your paid Apple Developer team and certificate in Xcode first." >&2
    exit 2
  fi
  if [[ "$MODE" == "export" ]] && ! security find-identity -v -p codesigning | grep -q 'Apple Distribution:'; then
    echo "An Apple Distribution identity is required to export the App Store Connect IPA." >&2
    exit 2
  fi
fi

if [[ "$MODE" == "export" ]]; then
  [[ -d "$SIGNED_ARCHIVE" ]] || { echo "Signed archive missing: $SIGNED_ARCHIVE" >&2; exit 2; }
  OPTIONS="$OUTPUT/ExportOptions.plist"
  cp "$ROOT/iosApp/Configuration/ExportOptions.example.plist" "$OPTIONS"
  /usr/libexec/PlistBuddy -c "Set :teamID $TEAM" "$OPTIONS"
  xcodebuild -exportArchive -archivePath "$SIGNED_ARCHIVE" \
    -exportOptionsPlist "$OPTIONS" -exportPath "$OUTPUT/export-$VERSION-$BUILD" \
    "${PROVISIONING[@]}" 2>&1 | tee "$OUTPUT/export-$VERSION-$BUILD.log"
  exit 0
fi

ARCHIVE="$SIGNED_ARCHIVE"
# Automatic archive signing may use Apple Development. Export re-signs for App Store Connect.
SIGNING=("TEAM_ID=$TEAM")
if [[ "$MODE" == "archive-unsigned" ]]; then
  ARCHIVE="$UNSIGNED_ARCHIVE"
  SIGNING=(CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO)
fi
PACKAGES=()
if [[ -d "$ROOT/artifacts/ios-derived-data/SourcePackages" ]]; then
  PACKAGES=(-clonedSourcePackagesDirPath "$ROOT/artifacts/ios-derived-data/SourcePackages")
fi
cd "$ROOT"
xcodebuild -project "$ROOT/iosApp/iosApp.xcodeproj" -scheme iosApp \
  -configuration Release -sdk iphoneos -destination 'generic/platform=iOS' \
  -archivePath "$ARCHIVE" -derivedDataPath "$OUTPUT/derived-data" \
  "${PACKAGES[@]}" "${PROVISIONING[@]}" "${SIGNING[@]}" \
  "CURRENT_PROJECT_VERSION=$BUILD" "MARKETING_VERSION=$VERSION" archive \
  2>&1 | tee "$OUTPUT/$MODE-$VERSION-$BUILD.log"

if [[ "$MODE" == "archive-unsigned" ]]; then
  echo "Unsigned device archive: $ARCHIVE"
  echo "This archive cannot be installed or uploaded to TestFlight. Configure signing, then run archive-signed and export."
fi
