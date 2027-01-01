package store;

import kb.d02.Counter;

// A Java class of the program, outside of the core, that keeps an object of the core.
public final class Holder {
    public final Counter c;
    public Holder(Counter c) { this.c = c; }
}
