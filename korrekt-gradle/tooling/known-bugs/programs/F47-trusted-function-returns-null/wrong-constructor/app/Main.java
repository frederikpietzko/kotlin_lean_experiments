package app;

import kb.f47.CoreKt;
import kb.f47.Maker;

public class Main {
    public static int use() { return CoreKt.use(new Maker(x -> null, 0)); }
}
