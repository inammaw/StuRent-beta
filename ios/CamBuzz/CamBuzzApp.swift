import SwiftUI

@main
struct CamBuzzApp: App {
    @StateObject private var vm = AppModel()
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(vm)
                .preferredColorScheme(vm.colorScheme)
                .onChange(of: scenePhase) { phase in
                    if phase == .active { vm.onForeground() }
                }
                .task { await vm.start() }
        }
    }
}

struct RootView: View {
    @EnvironmentObject var vm: AppModel

    var body: some View {
        Group {
            switch vm.phase {
            case "loading":
                LoadingView()
            case "welcome":
                WelcomeView()
            case "registration":
                AdmissionView()
            default:
                ShellView()
            }
        }
        .background(CB.bg.ignoresSafeArea())
    }
}
