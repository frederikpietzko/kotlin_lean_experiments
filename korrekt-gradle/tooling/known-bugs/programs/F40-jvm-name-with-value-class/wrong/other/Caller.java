package other;

// Java calls the three functions by their JVM names, with -5 where Kotlin wants a Meters. depth() is -5, below() is true, inner() is -5.
public class Caller {
    public static int depth() { return kb.f40.CoreKt.depth(-5); }
    public static boolean below() { return kb.f40.CoreKt.ofMeters(-5); }
    public static int inner() { return kb.f40.CoreKt.inner(-5); }
}
