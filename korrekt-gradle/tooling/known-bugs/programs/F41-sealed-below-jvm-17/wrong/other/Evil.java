package other;

// A Java class as one more case of the sealed interface. javac accepts it against a class file for a JVM target below 17.
public class Evil implements kb.f41.Shape {
    public static int run() { return kb.f41.CoreKt.sides(new Evil()); }
}
