package kb.f02j

// Not a program for korrekt: only for tools/jvm.py, to see in which order the JVM evaluates the parts of a range test.
// Each function returns the result of the test and the value of x afterwards.
fun a(): String { var x = 5; val r = x-- in 0..x; return "$r x=$x" }
fun b(): String { var x = 5; val r = x in 9..(x++); return "$r x=$x" }
fun c(): String { var x = 5; val r = x in 0..(x++); return "$r x=$x" }
fun d(): String { var x = 5; val r = x in (x++)..9; return "$r x=$x" }
fun e(): String { var x = 5; val r = (x++) in x..9; return "$r x=$x" }
fun f(): String { var x = 5; val r = x in (x++) until (x++); return "$r x=$x" }
fun g(): String { var x = 5; val r = x in (x--)..(x--); return "$r x=$x" }
