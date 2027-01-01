package app;

import kb.f46.*;

public class Main {
    public static int dist() {
        Pos p = new Pos(5);
        p.n = -1;
        return CoreKt.dist(p);
    }
    public static int read() {
        Box b = new Box(new Name(1), 0);
        b.name = null;
        return CoreKt.read(b);
    }
}
