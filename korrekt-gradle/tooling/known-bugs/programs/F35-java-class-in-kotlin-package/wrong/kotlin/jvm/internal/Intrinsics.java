package kotlin.jvm.internal;

// A Java class of the program at the place of a class of Kotlin's library that no source names: the code that the Kotlin
// compiler writes for `==`, for `!!` and for parameters that must not be null calls it.
public class Intrinsics {
    public static boolean areEqual(Object a, Object b) { return false; }
    public static void checkNotNullParameter(Object value, String name) {}
    public static void checkNotNullExpressionValue(Object value, String name) {}
    public static void checkNotNull(Object value) {}
}
