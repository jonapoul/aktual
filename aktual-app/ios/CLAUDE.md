# aktual-app:ios

The iOS app, in progress under issue 167. Nobody has run it on a real device yet, only in simulators.

- `src/iosMain` - `IosAppGraph` and `IosApp`, the class Swift creates at launch and keeps
- `iosApp/Aktual` - the Swift app: `AktualApp.swift`, `Info.plist` and the icons
- `iosApp/project.yml` - XcodeGen makes the Xcode project from this, so change it rather than the project, which isn't checked in

Platform bindings live in `aktual-core:ios`, not here.

## Running it

`./scripts/run-ios.sh` and `./scripts/build-ipa.sh` both need macOS, Xcode and XcodeGen. On Linux, `./gradlew :aktual-app:ios:compileIos` checks the Kotlin side, including the Metro graph, but nothing checks the Swift code until CI builds it.

- PR CI (`assemble-ios` in `pr.yml`) launches the app in a simulator and uploads screenshots, only when a PR changes iOS files
- `ios-tests.yml` runs the iOS tests daily on `main`, since they take over an hour, and launches the app like `assemble-ios` does
- `nightly-ios.yml` builds the unsigned `.ipa` linked from the README. It's separate from `nightly.yml` so a missing runner can't hold back the Android and desktop builds

All three run on GitHub's `xcode-27` runners. When none are free the job is cancelled after 15 minutes with "The job was not acquired by Runner", which isn't a problem with the code, so re-run it later.

## Gotchas

- Both simulator builds in CI set `aktual.fixedBuildInfo`, so the About screen shows a dummy version and git hash there. Real values would stop the framework link from being cached.
- The Swift app uses a UIKit window rather than SwiftUI, and `RootViewController` must stay its root view controller. iOS only asks that one for the status bar style, which screens set through `LocalStatusBar`.
- Compose's own keyboard handling is off (`onFocusBehavior = DoNothing`), because the screens already pad for the keyboard.
- `IosAppLock` follows the app in and out of the foreground. It locks it, blanks it out for the app switcher (`PrivacyCover`), and updates `ForegroundStateHolder`.
