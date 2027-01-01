package app;

import kb.f45.Acc;
import kb.f45.CoreKt;
import kb.f45.Pos;
import kb.f45.Two;

// Java code of another module, or of the same one. It names nothing that is not public in the class files.
public class Main {
    public static int dist() {
        Pos p = new Pos(5);
        p.setN(-1);
        return CoreKt.dist(p);
    }
    public static int zero() {
        Acc x = new Acc(5);
        return CoreKt.zero(new Two(x, x));
    }
}
