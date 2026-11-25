import SwiftUI
import Shared
import FirebaseCore
import FirebaseAppCheck

private class ReleaseAppCheckFactory: NSObject, AppCheckProviderFactory {
    func createProvider(with app: FirebaseApp) -> AppCheckProvider? {
        if #available(iOS 14.0, *) { return AppAttestProvider(app: app) }
        return DeviceCheckProvider(app: app)
    }
}

@main
struct iOSApp: App {
    init() {
        #if DEBUG
        AppCheck.setAppCheckProviderFactory(AppCheckDebugProviderFactory())
        #else
        AppCheck.setAppCheckProviderFactory(ReleaseAppCheckFactory())
        #endif
        // The shared game remains playable with authored replies before Firebase registration.
        if Bundle.main.url(forResource: "GoogleService-Info", withExtension: "plist") != nil {
            FirebaseApp.configure()
        }
        IosPlatformKt.doInitIosApp(bridge: FirebaseAiBridge())
    }
    var body: some Scene { WindowGroup { ContentView() } }
}
