import XCTest

final class FilesTest: XCTestCase {
  private let app = XCUIApplication()
  private var step = 0

  override func setUp() { continueAfterFailure = false }

  func testShareSaveAndImport() {
    app.launch()
    tap("Try the demo budget", timeout: 90)

    openExport()
    tap("Share")
    let sheet = app.otherElements["ActivityListView"].firstMatch
    let shown = sheet.waitForExistence(timeout: 30)
    snap("share-sheet")
    if !shown { fail("No share sheet") }
    closeShareSheet(sheet)

    openExport()
    tap("Save to file")
    let save = app.buttons["Save"].firstMatch
    let canSave = save.waitForExistence(timeout: 40)
    snap("save-picker")
    if !canSave { fail("No save picker") }
    save.tap()
    XCTAssertTrue(save.waitForNonExistence(timeout: 20))
    snap("saved")

    openDrawer("Exit demo")
    tap("Exit demo")
    tap("Confirm", timeout: 40)
    tap("Sign in", timeout: 40, button: true)
    tap("Import a file", timeout: 60)
    tap("Select file")
    let file = app.cells.matching(NSPredicate(format: "label CONTAINS[c] 'demo'")).firstMatch
    let listed = file.waitForExistence(timeout: 40)
    snap("open-picker")
    if !listed { fail("Exported file isn't listed") }
    file.tap()
    sleep(2)
    let open = app.buttons["Open"].firstMatch
    if open.exists && open.isHittable { open.tap() }

    // The imported budget opens straight away
    openDrawer("Sign out", timeout: 60)
    snap("imported")
  }

  private func openExport() {
    openDrawer("More options")
    tap("More options")
    tap("Export budget")
  }

  private func openDrawer(_ item: String, timeout: TimeInterval = 40) {
    let end = Date().addingTimeInterval(timeout)
    while Date() < end {
      if hittable(item) != nil { return }
      if let menu = hittable("Menu") { menu.tap() }
      sleep(2)
    }
    fail("Never found \(item) in the drawer")
  }

  private func closeShareSheet(_ sheet: XCUIElement) {
    for label in ["Close", "header.closeButton", "PopoverDismissRegion"] where sheet.exists {
      if let close = hittable(label) { close.tap(); sleep(2) }
    }
    if sheet.exists {
      app.coordinate(withNormalizedOffset: CGVector(dx: 0.05, dy: 0.08)).tap()
    }
    if !sheet.waitForNonExistence(timeout: 10) { fail("Share sheet didn't close") }
  }

  private func hittable(_ label: String, button: Bool = false) -> XCUIElement? {
    let type: XCUIElement.ElementType = button ? .button : .any
    let query = app.descendants(matching: type)
      .matching(NSPredicate(format: "label == %@ OR identifier == %@", label, label))
    return query.allElementsBoundByIndex.last { $0.exists && $0.isHittable }
  }

  private func tap(_ label: String, timeout: TimeInterval = 20, button: Bool = false) {
    let end = Date().addingTimeInterval(timeout)
    while Date() < end {
      if let element = hittable(label, button: button) {
        element.tap()
        sleep(1)
        snap("tapped-\(label)")
        return
      }
      usleep(500_000)
    }
    fail("Couldn't tap \(label)")
  }

  private func fail(_ message: String) {
    snap("failed")
    write("hierarchy.txt", Data(app.debugDescription.utf8))
    XCTFail(message)
  }

  private func snap(_ name: String) {
    step += 1
    let file = String(format: "%02d-%@.png", step, name.replacingOccurrences(of: " ", with: "-"))
    write(file, XCUIScreen.main.screenshot().pngRepresentation)
  }

  private func write(_ name: String, _ data: Data) {
    let dir = ProcessInfo.processInfo.environment["SHOTS"] ?? NSTemporaryDirectory()
    try? data.write(to: URL(fileURLWithPath: dir).appendingPathComponent(name))
  }
}
