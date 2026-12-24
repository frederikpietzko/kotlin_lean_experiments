package bill.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bill.core.*

/** The whole logic of the app is `reduce` and `split`, and both are proved. The UI only sends events and shows results. */
@Composable
fun App() {
    var bill by remember { mutableStateOf(Bill()) }
    val dark = isSystemInDarkTheme()
    MaterialTheme(if (dark) darkColorScheme(primary = Color(0xFF7FD6B5), onPrimary = Color(0xFF06372A), primaryContainer = Color(0xFF17483A), onPrimaryContainer = Color(0xFFD0F5E6))
        else lightColorScheme(primary = Color(0xFF12664F), primaryContainer = Color(0xFFD3EFE4), onPrimaryContainer = Color(0xFF07382B), surface = Color(0xFFFAFAF7), surfaceVariant = Color(0xFFECEDE7))) {
        Surface(Modifier.fillMaxSize()) { BillScreen(bill, Modifier.safeDrawingPadding()) { bill = reduce(bill, it) } }
    }
}

@Composable
fun BillScreen(bill: Bill, modifier: Modifier = Modifier, send: (Event) -> Unit) {
    val result = split(bill)
    Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column {
            Text("Bill", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(euros(bill.total), Modifier.testTag("total"), fontSize = 48.sp, fontWeight = FontWeight.SemiBold)
        }
        Stepper("Tip", "${bill.tipPercent} %", { send(LessTip) }, { send(MoreTip) }, bill.tipPercent > 0, bill.tipPercent < MAX_TIP)
        Stepper("People", "${bill.people}", { send(FewerPeople) }, { send(MorePeople) }, bill.people > 1, bill.people < MAX_PEOPLE)
        Result(bill, result)
        Keypad(Modifier.weight(1f), send)
    }
}

@Composable
private fun Stepper(label: String, value: String, less: () -> Unit, more: () -> Unit, canLess: Boolean, canMore: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        FilledTonalIconButton(less, Modifier.semantics { contentDescription = "Less: $label" }, enabled = canLess) { Text("−", fontSize = 22.sp) }
        Text(value, Modifier.width(72.dp).testTag(label), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.titleMedium)
        FilledTonalIconButton(more, Modifier.semantics { contentDescription = "More: $label" }, enabled = canMore) { Text("+", fontSize = 22.sp) }
    }
}

@Composable
private fun Result(bill: Bill, split: Split) {
    Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Each pays", style = MaterialTheme.typography.labelLarge)
            Text(euros(split.share), Modifier.testTag("share"), fontSize = 34.sp, fontWeight = FontWeight.SemiBold)
            Text(
                when (split.oneCentMore) {
                    0 -> "${euros(bill.total + split.tip)} including ${euros(split.tip)} tip"
                    1 -> "One person pays a cent more: ${euros(bill.total + split.tip)} including ${euros(split.tip)} tip"
                    else -> "${split.oneCentMore} people pay a cent more: ${euros(bill.total + split.tip)} including ${euros(split.tip)} tip"
                },
                Modifier.testTag("details"), style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun Keypad(modifier: Modifier, send: (Event) -> Unit) {
    val keys: List<List<Pair<String, Event>>> = listOf(1..3, 4..6, 7..9).map { row -> row.map { "$it" to Digit(it) } } + listOf(listOf("C" to Clear, "0" to Digit(0), "⌫" to Backspace))
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in keys) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((label, event) in row) TextButton(
                onClick = { send(event) },
                modifier = Modifier.weight(1f).fillMaxHeight().semantics { if (event == Backspace) contentDescription = "Backspace" },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.textButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface),
            ) { Text(label, fontSize = 22.sp) }
        }
    }
}

/** Display only, and therefore not in the core: strings are outside the verified subset. */
fun euros(cents: Long): String = "${cents / 100}.${(cents % 100).toString().padStart(2, '0')} €"
