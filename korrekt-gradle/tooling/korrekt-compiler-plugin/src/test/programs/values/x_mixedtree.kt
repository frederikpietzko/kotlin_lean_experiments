package bank.core

import korrekt.*

// A hierarchy whose cases have properties of types with one value (a_mixed.kt has a class of such properties alone). The Lean backend ends with
// an internal error for a case that has a property of the type of an object that stands alone (`Leaf.c`): its own theorem about
// the case is left with an unsolved goal. `...Fails` must be rejected.
data object Config
sealed interface Tree
data object Stump : Tree
data class Leaf(val u: Unit, val c: Config) : Tree
data class Node(val left: Tree, val right: Tree?, val mark: Unit) : Tree

// Leaf(val u: Unit, val c: Config) has no part of its own; Node is made of left and right.
fun leaf(t: Tree, s: Tree): Boolean { requires { t is Leaf && s is Leaf }; ensures { r: Boolean -> r }; return t == s }
fun leafStump(t: Tree): Boolean { requires { t is Leaf }; ensures { r: Boolean -> !r }; return t == Stump }
fun leafStumpFails(t: Tree): Boolean { requires { t !is Node }; ensures { r: Boolean -> r }; return t == Stump }
fun node(t: Tree, s: Tree): Boolean { requires { t is Node && s is Node }; ensures { r: Boolean -> r == (t is Node && s is Node && t.left == s.left && t.right == s.right) }; return t == s }
fun nodeDifferFails(t: Tree, s: Tree): Boolean { requires { t is Node && s is Node }; ensures { r: Boolean -> r }; return t == s }
fun nodeLeftFails(t: Tree, s: Tree): Boolean { requires { t is Node && s is Node && t.left == s.left }; ensures { r: Boolean -> r }; return t == s }
