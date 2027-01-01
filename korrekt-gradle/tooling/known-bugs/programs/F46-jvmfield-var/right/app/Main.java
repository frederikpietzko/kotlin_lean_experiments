package app;

import kb.f46.*;

public class Main {
    public static int dist() {
        Pos p = new Pos(5, 0);
        return CoreKt.dist(p) + p.n - 5;
    }
    public static int read() {
        Box b = new Box(new Name(1), 0);
        return CoreKt.read(b) + b.name.getS() - 1;
    }
}
