package com.ultikits.ultitools.interfaces;

import java.util.Comparator;

// Comparator has a static method with the same name and descriptor. Static
// methods of an interface are not inherited, so the "trimmed" JAR, which lacks
// the method marked at the end of its line, has to be reported.
public interface Order extends Comparator<String> {
    static Comparator<String> naturalOrder() { return null; } // REMOVABLE
}
