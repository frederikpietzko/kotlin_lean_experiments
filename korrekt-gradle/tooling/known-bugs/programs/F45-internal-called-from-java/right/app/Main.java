package app;

import kb.f45.CoreKt;
import kb.f45.Pos;

public class Main {
    public static int dist() {
        Pos p = new Pos(5);
        return CoreKt.dist(p);
    }
    public static int quarter() {
        return CoreKt.quarter(9);
    }
}
