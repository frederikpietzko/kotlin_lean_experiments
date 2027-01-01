package bank.core
import korrekt.*

fun nn(): Boolean { ensures { r: Boolean -> r }; return null == null }
fun nn2(): Boolean { ensures { r: Boolean -> !r }; return null != null }
