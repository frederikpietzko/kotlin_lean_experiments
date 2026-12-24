package bill.app

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState

fun main() = application {
    Window(::exitApplication, rememberWindowState(size = DpSize(400.dp, 780.dp)), title = "Split the bill") { App() }
}
