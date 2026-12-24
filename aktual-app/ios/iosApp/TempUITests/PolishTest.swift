import XCTest

final class PolishTest: XCTestCase {
  private let app = XCUIApplication()
  private var step = 0
  private var prefix = ""

  override func setUp() {
    continueAfterFailure = false
    XCUIDevice.shared.orientation = .portrait
  }

  // Runs first, since the later tests keep its dark theme. The simulator itself is in light mode
  func test1StatusBarAndScreenSwipe() {
    start("status")
    openDrawer("Settings")
    tap("Settings")
    tapFirst(["Theme", "Appearance"])
    snap("theme-light")
    tapFirst(["Match system"])
    tapFirst(["Midnight"])
    snap("theme-midnight")
    edgeSwipe()
    snap("back-once")
    XCTAssertNil(hittable("Match system"), "Still on the theme screen")
    edgeSwipe()
    snap("back-twice")
    XCTAssertTrue(app.descendants(matching: .any)["Menu"].waitForExistence(timeout: 10))
  }

  func test2DiscardPromptAndDrawer() {
    start("discard")
    openDrawer("Tags")
    snap("drawer")
    edgeSwipe()
    sleep(1)
    snap("drawer-after-swipe")
    XCTAssertNil(hittable("Exit demo"), "Drawer is still open")
    openDrawer("Tags")
    tap("Tags")
    tap("Create")
    let field = textField(0)
    XCTAssertTrue(field.waitForExistence(timeout: 20))
    field.tap()
    field.typeText("swipe")
    snap("typed")
    edgeSwipe()
    snap("prompt")
    XCTAssertNotNil(wait("Discard changes?"), "No discard prompt")
    tap("Discard")
    XCTAssertNil(hittable("Discard changes?"))
    snap("discarded")
    // Back from the root of a tab goes to the home tab
    edgeSwipe()
    snap("home-tab")
  }

  func test3Landscape() {
    start("landscape")
    XCUIDevice.shared.orientation = .landscapeLeft
    sleep(3)
    snap("left-home")
    openDrawer("Tags")
    snap("left-drawer")
    tap("Tags")
    snap("left-tags")
    XCUIDevice.shared.orientation = .landscapeRight
    sleep(3)
    snap("right-tags")
    openDrawer("Settings")
    snap("right-drawer")
    tap("Settings")
    snap("right-settings")
    XCUIDevice.shared.orientation = .portrait
  }

  func test4Keyboard() {
    start("keyboard")
    openDrawer("More options")
    tap("More options")
    tap("Rename budget")
    focus(textField(0))
    snap("rename-dialog")
    app.terminate()
    start("keyboard2")
    openDrawer("Tags")
    tap("Tags")
    tap("Create")
    focus(textField(1))
    snap("last-field")
    app.terminate()
    start("keyboard3")
    openDrawer("Exit demo")
    tap("Exit demo")
    focus(textField(0))
    snap("server-url")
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
    for format in ["label == %@ OR identifier == %@", "label BEGINSWITH %@ OR identifier == %@"] {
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
