package bill.app

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.*
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test

/** Clicks through the real UI: are the right events sent, and are the results shown? */
@OptIn(ExperimentalTestApi::class)
class AppTest {
    @Test fun splitsABill() = runDesktopComposeUiTest(width = 400, height = 780) {
        setContent { App() }
        for (digit in "10000") onNodeWithText("$digit").performClick()
        onNodeWithContentDescription("Backspace").performClick()
        onNodeWithContentDescription("More: People").performClick()
        onNodeWithTag("total").assertTextEquals("10.00 €")
        onNodeWithTag("share").assertTextEquals("3.66 €")
        onNodeWithTag("details").assertTextEquals("2 people pay a cent more: 11.00 € including 1.00 € tip")
        val file = File("build/screenshots/desktop.png").apply { parentFile.mkdirs() }
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", file)
        repeat(2) { onNodeWithContentDescription("Less: Tip").performClick() }
        onNodeWithTag("Tip").assertTextEquals("0 %")
        onNodeWithContentDescription("Less: Tip").assertIsNotEnabled()
    }
}
