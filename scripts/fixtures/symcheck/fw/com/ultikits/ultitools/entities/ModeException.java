package com.ultikits.ultitools.entities;

// Framework exception: getMessage() is declared two JDK classes further up,
// on java.lang.Throwable. The constructor marked at the end of its line is
// stripped for the "trimmed" JAR. IllegalStateException has one with the same
// descriptor, but constructors are not inherited, so it has to be reported.
public class ModeException extends IllegalStateException {
    public ModeException() { }

    public ModeException(String message) { super(message); } // REMOVABLE
}
