package bank.core

// Classes whose objects could have a second reference that the checker does not see.

class Acc(var n: Int)
val shared = Acc(1) // ! top-level property shared
object Holder { val acc = Acc(1) } // ! core class Holder may only have
interface HasN { var n: Int } // ! core class HasN may only have
class Impl(override var n: Int) : HasN // ! Impl extends a non-core type
open class Base(var n: Int) // ! 'var n' is only possible in final classes
sealed interface Shape
data class Circle(var r: Int) : Shape // ! 'var r' is only possible in final classes that are not part of a sealed hierarchy
data class Labelled(val acc: Acc) : Shape // ! sealed hierarchy
class Setter(var n: Int) { var m: Int = 0
    set(v) { field = v; n = v } } // ! cannot have a custom getter or setter
class Second(var n: Int) { constructor(a: Acc) : this(a.n) } // ! core class Second may only have
class Gen<T>(var t: T) // ! generic class Gen is not supported yet
class Late(var n: Int) { lateinit var a: Acc } // ! lateinit properties are not supported
@JvmInline value class Wrapped(val acc: Acc) // ! a value class can only contain immutable data
