package store;

// A Java class of the program, outside of the core. Its text names `app.AppKt` and nothing of the core or of korrekt.
public final class Quiet {
    public static int race() throws InterruptedException {
        final var c = app.AppKt.make().change(x -> x);
        final java.util.concurrent.CountDownLatch gate = new java.util.concurrent.CountDownLatch(1);
        Runnable r = () -> { try { gate.await(); } catch (InterruptedException e) { } for (int i = 0; i < 1000000; i++) c.inc(); };
        Thread a = new Thread(r); Thread b = new Thread(r);
        a.start(); b.start(); gate.countDown(); a.join(); b.join();
        return c.getCount();
    }
}
