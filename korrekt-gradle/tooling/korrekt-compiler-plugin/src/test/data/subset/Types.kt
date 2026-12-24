@file:Suppress("ALL", "UNUSED", "KORREKT")
package bank.core
import korrekt.*

data class Mutable(var n: Int)
class Plain(val n: Int)
data class Named(val name: String)
data class Money(val v: Double)
open class Base
