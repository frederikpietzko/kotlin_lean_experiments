package store;

import kb.d02.Counter;

// A Java class of the program, outside of the core: it creates an object of the core and lets two threads change it.
public final class Racy {
    public static int run() throws InterruptedException {
        final Counter c = new Counter(0);
        final java.util.concurrent.CountDownLatch gate = new java.util.concurrent.CountDownLatch(1);
        Runnable r = () -> { try { gate.await(); } catch (InterruptedException e) { } for (int i = 0; i < 1000000; i++) c.inc(); };
        Thread a = new Thread(r); Thread b = new Thread(r);
        a.start(); b.start(); gate.countDown(); a.join(); b.join();
        return c.getCount();
    }
}
