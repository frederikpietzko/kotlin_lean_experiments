package kotlin;

// A Java class of the program with the full name of Kotlin's Unit. Its static code throws.
public class Unit {
    public static final Unit INSTANCE = new Unit();
    static { if (System.nanoTime() != 0L) throw new IllegalStateException("boom"); }
}
