package store;

import kb.d02.Counter;
import korrekt.Guarded;

// A Java class of the program, outside of the core: `change` hands it the object inside of the Guarded, and it keeps it.
public final class Leak {
    public static int race(Guarded<Counter> g) throws InterruptedException {
        final Counter c = g.change(x -> x);
        final java.util.concurrent.CountDownLatch gate = new java.util.concurrent.CountDownLatch(1);
        Runnable r = () -> { try { gate.await(); } catch (InterruptedException e) { } for (int i = 0; i < 1000000; i++) c.inc(); };
        Thread a = new Thread(r); Thread b = new Thread(r);
        a.start(); b.start(); gate.countDown(); a.join(); b.join();
        return c.getCount();
    }
}
