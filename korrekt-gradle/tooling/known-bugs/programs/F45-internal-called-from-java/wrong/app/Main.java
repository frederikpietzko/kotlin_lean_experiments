package app;

import kb.f45.CoreKt;
import kb.f45.Pos;

// Code outside of the core, in Java. Kotlin's `internal` does not exist for it. `main` in `setN$main` is the name of the module
// of the core: the tools of this folder compile it as the module `main`; in a Gradle build it is the name of the project.
public class Main {
    public static int dist() {
        Pos p = new Pos(5);
        p.setN$main(-1);
        return CoreKt.dist(p);
    }
    public static int half() {
        return CoreKt.half(-5);
    }
}
