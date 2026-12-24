package bank.core

class Argument(n: Int) { var m: Int = n
    init { require(n >= 0) } } // ! n is only an argument of the constructor
