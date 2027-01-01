package bank.core
import korrekt.*

data class In(val a: Int, val b: Int?)
data class Mid(val i: In, val j: In?)
data class Out(val m: Mid, val k: Mid?)
fun deep(o: Out): Int { ensures { r: Int -> r == o.m.i.a }; return o.m.i.a }
fun deepNull(o: Out): Int { ensures { r: Int -> r >= 0 }; val k = o.k; if (k == null) return 0; val j = k.j; if (j == null) return 1; val b = j.b; return if (b == null || b < 0) 2 else b }
fun deepPath(o: Out): Int { ensures { r: Int -> o.k == null || o.k.j == null || r == o.k.j.a }; if (o.k == null) return 0; if (o.k.j == null) return 1; return o.k.j.a }
fun deepPathBad(o: Out): Int { ensures { r: Int -> r == 0 }; if (o.k == null) return 0; if (o.k.j == null) return 0; return o.k.j.a }
fun build(a: Int): Out { ensures { r: Out -> r.m.i.a == a && r.k == null }; return Out(Mid(In(a, null), null), null) }
fun buildBad(a: Int): Out { ensures { r: Out -> r.m.j != null }; return Out(Mid(In(a, null), null), null) }
fun copyDeep(o: Out, a: Int): Out { ensures { r: Out -> r.m.i.a == a && r.m.i.b == o.m.i.b && r.k == o.k }; return o.copy(m = o.m.copy(i = o.m.i.copy(a = a))) }
fun copyDeepBad(o: Out, a: Int): Out { ensures { r: Out -> r == o }; return o.copy(m = o.m.copy(i = o.m.i.copy(a = a))) }
