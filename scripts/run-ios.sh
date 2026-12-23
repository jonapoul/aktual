#!/usr/bin/env bash
#
# Builds the debug app, installs it on a simulator and launches it. Needs macOS, Xcode and XcodeGen
# (brew install xcodegen).
#
# Usage:
#   ./scripts/run-ios.sh
#   ./scripts/run-ios.sh --device "iPhone Air"
#   ./scripts/run-ios.sh --screenshots <dir>    # Also save screenshots and logs, and fail if the
#                                               # app has crashed by then. Used by CI
#

set -euo pipefail

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
PROJECT_DIR="$ROOT_DIR/aktual-app/ios/iosApp"
DERIVED_DATA="$ROOT_DIR/aktual-app/ios/build/xcode"
BUNDLE_ID="dev.jonpoulton.aktual.app"
DEVICE="iPhone 17"
SCREENSHOTS=""

while [[ $# -gt 0 ]]; do
  case "$1" in
    --device) DEVICE="$2"; shift 2 ;;
    --screenshots) SCREENSHOTS="$2"; shift 2 ;;
    *) echo "Unknown argument: $1" >&2; exit 1 ;;
  esac
done

UDID=$(xcrun simctl list devices available -j |
  jq -r --arg name "$DEVICE" '[.devices[][] | select(.name == $name)] | last | .udid // empty')
if [[ -z "$UDID" ]]; then
  echo "No simulator called '$DEVICE'. See: xcrun simctl list devices available" >&2
  exit 1
fi

xcodegen generate --spec "$PROJECT_DIR/project.yml"
xcodebuild build \
  -project "$PROJECT_DIR/Aktual.xcodeproj" \
  -scheme Aktual \
  -configuration Debug \
  -destination "id=$UDID" \
  -derivedDataPath "$DERIVED_DATA"

xcrun simctl bootstatus "$UDID" -b
xcrun simctl install "$UDID" "$DERIVED_DATA/Build/Products/Debug-iphonesimulator/Aktual.app"
xcrun simctl launch --terminate-running-process "$UDID" "$BUNDLE_ID"

if [[ -z "$SCREENSHOTS" ]]; then
  open -a Simulator
  exit 0
fi

mkdir -p "$SCREENSHOTS"
for appearance in light dark; do
  xcrun simctl ui "$UDID" appearance "$appearance"
  # Nothing reports when the UI has settled
  sleep 30
  xcrun simctl io "$UDID" screenshot "$SCREENSHOTS/$appearance.png"
done
xcrun simctl spawn "$UDID" log show --last 5m --style compact \
  --predicate 'process == "Aktual"' > "$SCREENSHOTS/app.log"

RUNNING=$(xcrun simctl spawn "$UDID" launchctl list)
if [[ "$RUNNING" != *"$BUNDLE_ID"* ]]; then
  echo "The app isn't running any more. The end of its log:" >&2
  tail -50 "$SCREENSHOTS/app.log" >&2
  cp ~/Library/Logs/DiagnosticReports/Aktual* "$SCREENSHOTS/" 2>/dev/null || true
  exit 1
fi
