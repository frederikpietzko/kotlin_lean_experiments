package bank.core

import korrekt.*

data class Tree(val v: Int, val next: Tree?, val f: (Int) -> Int) // ! a class that contains itself cannot also contain functions
