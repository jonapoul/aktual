#!/usr/bin/env bash
#
# Builds an unsigned release .ipa, which has to be signed before it can be installed. Needs macOS,
# Xcode and XcodeGen (brew install xcodegen).
#
# Usage:
#   ./scripts/build-ipa.sh <output.ipa>
#

set -euo pipefail

if [[ $# -ne 1 ]]; then
  echo "Usage: $0 <output.ipa>" >&2
  exit 1
fi

mkdir -p "$(dirname "$1")"
OUTPUT="$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"
ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
PROJECT_DIR="$ROOT_DIR/aktual-app/ios/iosApp"
DERIVED_DATA="$ROOT_DIR/aktual-app/ios/build/xcode"

# Same version as the other apps
SECONDS_SINCE_EPOCH=$(git -C "$ROOT_DIR" show -s --format=%ct)
VERSION=$(date -u -r "$SECONDS_SINCE_EPOCH" +%Y.%-m.%-d)

xcodegen generate --spec "$PROJECT_DIR/project.yml"
xcodebuild build \
  -project "$PROJECT_DIR/Aktual.xcodeproj" \
  -scheme Aktual \
  -configuration Release \
  -destination "generic/platform=iOS" \
  -derivedDataPath "$DERIVED_DATA" \
  CODE_SIGNING_ALLOWED=NO \
  MARKETING_VERSION="$VERSION" \
  CURRENT_PROJECT_VERSION="$SECONDS_SINCE_EPOCH"

# An ipa is a zip with the app in a Payload folder
STAGING=$(mktemp -d)
trap 'rm -rf "$STAGING"' EXIT
mkdir "$STAGING/Payload"
cp -R "$DERIVED_DATA/Build/Products/Release-iphoneos/Aktual.app" "$STAGING/Payload/"
rm -f "$OUTPUT"
(cd "$STAGING" && zip -qry "$OUTPUT" Payload)
echo "Built $OUTPUT"
