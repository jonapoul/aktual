import AktualKit
import UIKit

@main
final class AppDelegate: UIResponder, UIApplicationDelegate {
  // Lazy because the graph uses UIApplication.shared, which doesn't exist until launch
  private(set) lazy var app = IosApp()

  func application(
    _ application: UIApplication,
    didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
  ) -> Bool {
    _ = app
    return true
  }

  func application(
    _ application: UIApplication,
    configurationForConnecting session: UISceneSession,
    options: UIScene.ConnectionOptions
  ) -> UISceneConfiguration {
    let configuration = UISceneConfiguration(name: nil, sessionRole: session.role)
    configuration.delegateClass = SceneDelegate.self
    return configuration
  }
}

// Not SwiftUI, which doesn't ask the views inside it for a status bar style
final class SceneDelegate: UIResponder, UIWindowSceneDelegate {
  var window: UIWindow?

  private var app: IosApp? { (UIApplication.shared.delegate as? AppDelegate)?.app }

  func scene(
    _ scene: UIScene,
    willConnectTo session: UISceneSession,
    options: UIScene.ConnectionOptions
  ) {
    guard let windowScene = scene as? UIWindowScene, let app = app else { return }
    let window = UIWindow(windowScene: windowScene)
    window.rootViewController = app.viewController()
    window.makeKeyAndVisible()
    self.window = window
    open(options.urlContexts)
  }

  func scene(_ scene: UIScene, openURLContexts contexts: Set<UIOpenURLContext>) {
    open(contexts)
  }

  private func open(_ contexts: Set<UIOpenURLContext>) {
    contexts.forEach { context in _ = app?.onOpenUrl(url: context.url.absoluteString) }
  }
}
