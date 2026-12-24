import XCTest

final class AppLockTest: XCTestCase {
  private let app = XCUIApplication()
  private var step = 0
  private var prefix = ""

  override func setUp() {
    continueAfterFailure = false
    XCUIDevice.shared.orientation = .portrait
  }

  func test1EnableAndLock() {
    start("lock")
    openDrawer("Settings")
    tap("Settings")
    tap("Privacy and security")
    snap("settings")
    // Face ID gives up after about 5 seconds, so don't dawdle
    for _ in 0..<4 where hittable("1 minute") == nil || !isEnabled("1 minute") {
      tap("App lock")
      sleep(1)
      snap("enable-prompt")
      biometrics(match: true)
    }
    snap("enabled")
    XCTAssertTrue(isEnabled("1 minute"), "Lock never turned on")
    tap("1 minute")
    snap("timeouts")
    tap("Immediately")
    snap("immediately")
    openAppSwitcher()
    snap("app-switcher")
    XCUIDevice.shared.press(.home)
    sleep(2)
    app.activate()
    XCTAssertNotNil(wait("Aktual is locked"), "Not locked")
    snap("locked-prompt")
    biometrics(match: false)
    snap("wrong-face")
    dismissPrompt()
    XCTAssertNotNil(wait("Aktual is locked"), "Unlocked by the wrong face")
    snap("still-locked")
    unlock()
    XCTAssertNotNil(wait("Lock after"), "Didn't go back to the same screen")
    snap("unlocked")
  }

  func test2LockedAtLaunch() {
    prefix = "launch"
    app.launch()
    XCTAssertNotNil(wait("Aktual is locked", timeout: 60), "Not locked")
    snap("locked")
    unlock()
    XCTAssertNil(wait("Aktual is locked", timeout: 3), "Never unlocked")
    snap("unlocked")
  }

  func test3LockUnderFilePicker() {
    start("picker")
    tap("More options")
    tap("Export budget")
    tap("Save to file")
    sleep(5)
    snap("picker")
    XCUIDevice.shared.press(.home)
    sleep(2)
    app.activate()
    XCTAssertNotNil(wait("Aktual is locked"), "Not locked")
    snap("locked")
    unlock()
    snap("unlocked")
    XCTAssertNil(hittable("Aktual is locked"), "Never unlocked")
  }

  private func unlock() {
    for attempt in 0..<4 {
      if hittable("Aktual is locked") == nil { return }
      if attempt > 0, let button = hittable("Unlock") { button.tap() }
      sleep(1)
      biometrics(match: true)
    }
  }

  private func isEnabled(_ label: String) -> Bool { hittable(label)?.isEnabled ?? false }

  // Simulators listen for these, one for Face ID and one for Touch ID
  private func biometrics(match: Bool) {
    for sensor in ["pearl", "fingerTouch"] {
      let name = "com.apple.BiometricKit_Sim.\(sensor).\(match ? "match" : "nomatch")"
      CFNotificationCenterPostNotification(
        CFNotificationCenterGetDarwinNotifyCenter(),
        CFNotificationName(name as CFString), nil, nil, true)
    }
    sleep(4)
  }

  private var springboard: XCUIApplication {
    XCUIApplication(bundleIdentifier: "com.apple.springboard")
  }

  private func dismissPrompt() {
    let end = Date().addingTimeInterval(15)
    while Date() < end {
      for host in [springboard, app] {
        let cancel = host.buttons["Cancel"]
        if cancel.exists && cancel.isHittable {
          cancel.tap()
          sleep(2)
          return
        }
      }
      sleep(1)
    }
  }

  private func openAppSwitcher() {
    let from = springboard.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.999))
    let to = springboard.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.6))
    from.press(forDuration: 0.05, thenDragTo: to, withVelocity: .slow, thenHoldForDuration: 1.5)
    sleep(2)
  }

  // Compose fields show up as text views
  private func textField(_ index: Int) -> XCUIElement {
    app.descendants(matching: .any)
      .matching(
        NSPredicate(
          format: "elementType == %lu OR elementType == %lu",
          XCUIElement.ElementType.textField.rawValue, XCUIElement.ElementType.textView.rawValue))
      .element(boundBy: index)
  }

  private func focus(_ field: XCUIElement) {
    if !field.waitForExistence(timeout: 20) { fail("No text field") }
    field.tap()
    if !app.keyboards.firstMatch.waitForExistence(timeout: 10) { snap("no-keyboard") }
    sleep(2)
  }

  private func start(_ name: String) {
    prefix = name
    step = 0
    app.launch()
    let end = Date().addingTimeInterval(90)
    while Date() < end {
      if hittable("Menu") != nil || hittable("More options") != nil { return }
      if hittable("Aktual is locked") != nil { unlock() }
      if let demo = hittable("Try the demo budget") { demo.tap() }
      sleep(2)
    }
    fail("Never opened the demo")
  }

  private func edgeSwipe() {
    let from = app.coordinate(withNormalizedOffset: CGVector(dx: 0.0, dy: 0.5))
    let to = app.coordinate(withNormalizedOffset: CGVector(dx: 0.85, dy: 0.5))
    from.press(forDuration: 0.05, thenDragTo: to)
    sleep(2)
  }

  private func openDrawer(_ item: String, timeout: TimeInterval = 40) {
    let end = Date().addingTimeInterval(timeout)
    while Date() < end {
      if hittable("Exit demo") != nil && hittable(item) != nil { return }
      // Overflow buttons are called Menu too, but come after the one for the drawer
      if let menu = app.buttons.matching(NSPredicate(format: "label == 'Menu'"))
        .allElementsBoundByIndex.min(by: { $0.frame.minX < $1.frame.minX }) { menu.tap() }
      sleep(2)
    }
    fail("Never found \(item) in the drawer")
  }

  private func hittable(_ label: String) -> XCUIElement? {
    // Rows can merge their title with the text below it
    for format in ["label == %@ OR value == %@", "label BEGINSWITH %@ OR value == %@"] {
      let found = app.descendants(matching: .any)
        .matching(NSPredicate(format: format, label, label))
        .allElementsBoundByIndex.last { $0.exists && $0.isHittable }
      if let found { return found }
    }
    return nil
  }

  private func wait(_ label: String, timeout: TimeInterval = 20) -> XCUIElement? {
    let end = Date().addingTimeInterval(timeout)
    while Date() < end {
      if let element = hittable(label) { return element }
      usleep(500_000)
    }
    return nil
  }

  private func tap(_ label: String) { tapFirst([label]) }

  private func tapFirst(_ labels: [String]) {
    let end = Date().addingTimeInterval(30)
    while Date() < end {
      for label in labels {
        if let element = hittable(label) {
          element.tap()
          sleep(1)
          return
        }
      }
      usleep(500_000)
    }
    fail("Couldn't tap \(labels)")
  }

  private func fail(_ message: String) {
    snap("failed")
    write("\(prefix)-hierarchy.txt", Data(app.debugDescription.utf8))
    XCTFail(message)
  }

  private func snap(_ name: String) {
    step += 1
    write(
      String(format: "%@-%02d-%@.png", prefix, step, name),
      XCUIScreen.main.screenshot().pngRepresentation)
  }

  private func write(_ name: String, _ data: Data) {
    let dir = ProcessInfo.processInfo.environment["SHOTS"] ?? NSTemporaryDirectory()
    try? data.write(to: URL(fileURLWithPath: dir).appendingPathComponent(name))
  }
}
