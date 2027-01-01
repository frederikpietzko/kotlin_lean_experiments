package org.slf4j;

import kb.d02.Counter;

// A Java class of the program in a package whose classes the check of what threads share takes for safe.
public final class Holder {
    public final Counter c;
    public Holder(Counter c) { this.c = c; }
}
