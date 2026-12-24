package bank.core

// Classes that the core cannot have.

class NoStart(var n: Int) { var m: Int; init { m = 1 } } // ! an init block of a core class may only contain require(...)
enum class Color(val code: Int) { RED(1), BLUE(2) } // ! enum Color may only have plain entries
enum class Kind { ONE { override fun f() = 1 }; abstract fun f(): Int } // ! Kind.f can be overridden
sealed interface Shape { fun area(): Int = 1 } // ! Shape.area can be overridden
data class Square(val a: Int) : Shape
abstract class Abstract(var n: Int) { abstract fun g(): Int } // ! Abstract.g can be overridden
