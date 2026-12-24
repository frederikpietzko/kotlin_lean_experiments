package bill.app

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

/** Called from `iosApp/iosApp/BillApp.swift`. */
fun mainViewController(): UIViewController = ComposeUIViewController { App() }
