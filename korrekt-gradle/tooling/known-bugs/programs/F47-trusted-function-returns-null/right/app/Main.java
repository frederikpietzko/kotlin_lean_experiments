package app;

import kb.f47.CoreKt;

public class Main {
    public static int boxed() { return CoreKt.boxed(x -> null); }
    public static int wide() { return CoreKt.wide(x -> null); }
    public static int flag() { return CoreKt.flag(x -> null); }
    public static int deep() { return CoreKt.deep(x -> null); }
    public static int unit() { return CoreKt.unit(x -> null); }
    public static int maybe() { return CoreKt.maybe(x -> null); }
}
