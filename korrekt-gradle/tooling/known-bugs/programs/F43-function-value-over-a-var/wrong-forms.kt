package kb.f43
import korrekt.*

class Box(val v: Int, var w: Int)
class Outer(val a: Box, var n: Int)
class Two(var a: Box, var b: Box)
class Button(var on: (Int) -> Int, var n: Int)

fun call(g: (Int) -> Int, x: Int): Int = g(x)
inline fun store(@Exclusive b: Button, crossinline f: (Int) -> Int) { b.on = { x: Int -> f(x) } }

// Every claim here is FALSE on the JVM; the comment in front of each function has the value.

// 3: the name gets another object in a loop.
fun inLoopWrong(): Int {
    ensures { r: Int -> r == 0 }
    var c = Box(0, 0)
    val g = { y: Int -> c.v }
    var i = 0
    while (i < 3) { invariant { i in 0..3 }; decreases { 3 - i }; c = Box(i + 1, 0); i++ }
    return call(g, 0)
}

// 7: a path of two `val`s.
fun deepWrong(): Int {
    ensures { r: Int -> r == 1 }
    var o = Outer(Box(1, 0), 0)
    val g = { y: Int -> o.a.v }
    o = Outer(Box(7, 0), 0)
    return call(g, 0)
}

// 7: the lambda is written first, then the second argument gives `c` another object, then the function runs the lambda.
fun argumentWrong(): Int {
    ensures { r: Int -> r == 1 }
    var c = Box(1, 0)
    return call({ y: Int -> c.v }, run { c = Box(7, 0); 0 })
}

// 2: a borrowed name that is a `var` goes on to another object.
fun borrowedWrong(): Int {
    ensures { r: Int -> r == 1 }
    val t = Two(Box(1, 0), Box(2, 0))
    @Borrow var cur = t.a
    val g = { y: Int -> cur.v }
    cur = t.b
    return call(g, 0)
}

// 7: inside of a lambda that runs in place.
fun inRunWrong(): Int {
    ensures { r: Int -> r == 1 }
    return run { var c = Box(1, 0); val g = { y: Int -> c.v }; c = Box(7, 0); call(g, 0) }
}

// 7: the function value is kept in an object, and reads the name in a block that runs in place.
fun keptWrong(): Int {
    ensures { r: Int -> r == 1 }
    var c = Box(1, 0)
    val b = Button({ x: Int -> run { c.v } }, 0)
    c = Box(7, 0)
    return b.on(0)
}

// 7: in one branch of an `if`.
fun branchWrong(): Int {
    ensures { r: Int -> r == 1 }
    var c = Box(1, 0)
    val b = Button({ x: Int -> if (x > 0) 0 else c.v }, 0)
    c = Box(7, 0)
    return b.on(0)
}

// 7: in a lambda with a name, inside of the function value.
fun namedWrong(): Int {
    ensures { r: Int -> r == 1 }
    var c = Box(1, 0)
    val b = Button({ x: Int -> run { val h = { y: Int -> c.v }; h(x) } }, 0)
    c = Box(7, 0)
    return b.on(0)
}

// 7: through a `crossinline` parameter of an inline function that makes the function value.
fun crossinlineWrong(): Int {
    ensures { r: Int -> r == 1 }
    var c = Box(1, 0)
    val b = Button({ x: Int -> 0 }, 0)
    store(@Exclusive b) { x: Int -> c.v }
    c = Box(7, 0)
    return b.on(0)
}
