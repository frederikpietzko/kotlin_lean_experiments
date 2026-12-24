import BillApp
import SwiftUI

@main
struct SplitTheBill: App {
    var body: some Scene {
        WindowGroup { SharedScreen().ignoresSafeArea() }
    }
}

/// The Compose screen shared with the desktop app.
struct SharedScreen: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController { MainViewControllerKt.mainViewController() }
    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
