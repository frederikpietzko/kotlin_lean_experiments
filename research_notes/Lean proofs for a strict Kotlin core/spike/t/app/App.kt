import bank.core.*
fun main() {
    println("clamp(5, lo=10, hi=0) = " + clamp(5, 10, 0))             // violates requires: contract says lo <= r <= hi
    println("insertSorted into unsorted = " + insertSorted(1, Cons(9, Cons(0, Nil))))
    var xs: IntList = Nil; for (i in 0 until 200_000) xs = Cons(i, xs)
    println(try { sort(xs); "sorted" } catch (e: StackOverflowError) { "sort(200_000 elements): StackOverflowError although proved to return" })
}
