package kb.c27
import korrekt.*

// A case with a property whose type is an object that stands alone.
data object Config
sealed interface Tree
data object Stump : Tree
data class Leaf(val c: Config) : Tree

// TRUE on the JVM: a Leaf is never the Stump. leafStump(Leaf(Config)) is false.
fun leafStump(t: Tree): Boolean { requires { t is Leaf }; ensures { r: Boolean -> !r }; return t == Stump }
// FALSE on the JVM: leafStumpWrong(Leaf(Config)) is false. This claim has to stay unproved.
fun leafStumpWrong(t: Tree): Boolean { ensures { r: Boolean -> r }; return t == Stump }
