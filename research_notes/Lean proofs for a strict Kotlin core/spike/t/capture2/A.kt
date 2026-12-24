package bank.core
import korrekt.*

// FALSE claim: the result is x + 1, not x. A parameter called `result` must not capture the result.
fun next(result: Int): Int {
    requires { result < 100 }
    ensures { r: Int -> r == result }
    return result + 1
}
