package kb.c11
import korrekt.*

// TRUE on the JVM: same() is true, differ() is false.
fun same(): Boolean { ensures { r: Boolean -> r }; return null == null }
fun differ(): Boolean { ensures { r: Boolean -> !r }; return null != null }
