package korrekt;

import kotlin.jvm.functions.Function1;

// A Java class of the program with the full name of korrekt's Guarded: no lock.
public final class Guarded<T> {
    private final T value;
    public Guarded(T value) { this.value = value; }
    public <R> R change(Function1<? super T, ? extends R> f) { return f.invoke(value); }
    public <R> R look(Function1<? super T, ? extends R> f) { return f.invoke(value); }
}
