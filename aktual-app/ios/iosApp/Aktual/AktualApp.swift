import AktualKit
import SwiftUI

@main
struct AktualApp: App {
  @UIApplicationDelegateAdaptor private var delegate: AppDelegate

  var body: some Scene {
    WindowGroup {
      ComposeView(app: delegate.app)
        // Compose handles the safe areas and keyboard itself
        .ignoresSafeArea()
        .onOpenURL { url in _ = delegate.app.onOpenUrl(url: url.absoluteString) }
    }
  }
}

final class AppDelegate: NSObject, UIApplicationDelegate {
  // Lazy because the graph uses UIApplication.shared, which doesn't exist until launch
  private(set) lazy var app = IosApp()

  func application(
    _ application: UIApplication,
    didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
  ) -> Bool {
    _ = app
    return true
  }
}

private struct ComposeView: UIViewControllerRepresentable {
  let app: IosApp

  func makeUIViewController(context: Context) -> UIViewController {
    app.viewController()
  }

  func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
