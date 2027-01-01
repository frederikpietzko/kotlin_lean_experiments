package other;

// Java hands over null where the Kotlin type has none. With -Xno-param-assertions isNull() is true; without it, it throws NullPointerException.
public class Caller {
    public static boolean isNull() { return kb.f42.CoreKt.isNull(null); }
}
