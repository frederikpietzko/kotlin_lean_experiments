// A class in the root package whose name is the name of Kotlin's package. Its static methods have the full names `kotlin.repeat`,
// `kotlin.ranges.until` and `kotlin.Int.rangeUntil`, and no object in front of their arguments.
public class kotlin {
    /** Runs nothing. */
    public static <T> void repeat(int times, T action) {}

    public static class ranges {
        /** a, a + 1, ..., b: one more than Kotlin's until. */
        public static java.util.List<Integer> until(int a, int b) {
            java.util.ArrayList<Integer> l = new java.util.ArrayList<>();
            for (int i = a; i <= b; i++) l.add(i);
            return l;
        }
    }

    public static class Int {
        public static java.util.List<Integer> rangeUntil(int a, int b) { return ranges.until(a, b); }
    }
}
