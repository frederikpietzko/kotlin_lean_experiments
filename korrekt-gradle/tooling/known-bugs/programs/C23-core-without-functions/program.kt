package kb.c23

// A core that consists of types only: there is nothing to prove.
sealed class Shape
data class Circle(val r: Int) : Shape()
data class Square(val a: Int) : Shape()
