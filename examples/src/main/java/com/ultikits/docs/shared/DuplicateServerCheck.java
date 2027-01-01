package com.ultikits.docs.shared;

import com.ultikits.ultitools.interfaces.DataOperator;

import java.util.UUID;

public class DuplicateServerCheck {
    private final DataOperator<ServerMark> marks;
    private final String serverId;
    private final String boot = UUID.randomUUID().toString();

    public DuplicateServerCheck(DataOperator<ServerMark> marks,
                                String serverId) {
        this.marks = marks;
        this.serverId = serverId;
    }

    /** Call once at startup. */
    public void start() {
        ServerMark mark = new ServerMark();
        mark.setId(serverId);
        mark.setBoot(boot);
        if (marks.updateCounted(mark) == 0) {
            marks.insert(mark);
        }
    }

    /** Call every few minutes. True: a server with the same ID started later. */
    public boolean replaced() {
        ServerMark mark = marks.getById(serverId);
        return mark != null && !boot.equals(mark.getBoot());
    }
}
