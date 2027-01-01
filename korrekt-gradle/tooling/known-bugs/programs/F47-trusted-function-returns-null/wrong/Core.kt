package kb.f47
import korrekt.*

sealed interface Shape
data class Circle(val r: Int) : Shape
data class Square(val s: Int) : Shape
enum class Kind { Small, Large }

// A function of Java can return null where the type of Kotlin says that there is a value: the result of a function value is an
// Object that is cast, and a cast lets null through. Every claim here is FALSE on the JVM for the caller app/Main.java, which
// hands over the function `x -> null`.

// app.Main.kind() is 3.
fun kind(@Trusted f: (Int) -> Shape): Int {
    ensures { r: Int -> r == 1 || r == 2 }
    val x = f(0)
    return if (x is Circle) 1 else if (x is Square) 2 else 3
}

// app.Main.pick() throws NullPointerException, in code that is proved to return.
fun pick(@Trusted f: (Int) -> Circle): Int {
    ensures { r: Int -> r == f(1).r }
    val n = f(1)
    return n.r
}

// app.Main.data(), choice(), text() and function() are 2.
fun data(@Trusted f: (Int) -> Circle): Int { ensures { r: Int -> r == 1 }; val y: Circle? = f(0); return if (y == null) 2 else 1 }
fun choice(@Trusted f: (Int) -> Kind): Int { ensures { r: Int -> r == 1 }; val y: Kind? = f(0); return if (y == null) 2 else 1 }
fun text(@Trusted f: (Int) -> String): Int { ensures { r: Int -> r == 1 }; val y: String? = f(0); return if (y == null) 2 else 1 }
fun function(@Trusted f: (Int) -> ((Int) -> Int)): Int { ensures { r: Int -> r == 1 }; val y: ((Int) -> Int)? = f(0); return if (y == null) 2 else 1 }
