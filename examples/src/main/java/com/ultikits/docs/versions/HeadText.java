package com.ultikits.docs.versions;

import java.lang.reflect.Method;
import java.util.UUID;

import net.kyori.adventure.text.Component;

/** A player's head inside text. Paper has it from 1.21.9; older servers leave it out. */
public final class HeadText {
    private static final Method HEAD;
    private static final Method OBJECT;

    static {
        Method head = null;
        Method object = null;
        try {
            Class<?> contents = Class.forName("net.kyori.adventure.text.object.ObjectContents");
            head = contents.getMethod("playerHead", UUID.class);
            object = Component.class.getMethod("object", contents);
        } catch (ReflectiveOperationException olderServer) {
            // This server cannot show heads in text.
        }
        HEAD = head;
        OBJECT = object;
    }

    private HeadText() { }

    public static Component of(UUID player) {
        if (OBJECT == null) {
            return Component.empty();
        }
        try {
            return (Component) OBJECT.invoke(null, HEAD.invoke(null, player));
        } catch (ReflectiveOperationException failed) {
            return Component.empty();
        }
    }
}
