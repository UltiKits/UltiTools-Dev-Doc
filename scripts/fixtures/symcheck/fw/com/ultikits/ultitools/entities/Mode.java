package com.ultikits.ultitools.entities;

// Framework enum: name(), ordinal() and compareTo() are declared on
// java.lang.Enum, which neither JAR contains. The line comment marks the member that
// test-symcheck.sh strips for the "trimmed" framework JAR.
public enum Mode {
    ON, OFF;

    public void label() { } // REMOVABLE
}
