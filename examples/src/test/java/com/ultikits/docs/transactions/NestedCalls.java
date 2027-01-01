package com.ultikits.docs.transactions;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.Transactional;

import java.util.UUID;

/** Calls that the guide describes in words. */
public class NestedCalls {
    @Autowired
    private UltiToolsPlugin plugin;
    @Autowired
    private AuditService audit;
    @Autowired
    private NestedCalls.Inner inner;

    @Transactional
    public void catchesTheFailureOfAJoinedCall(UUID one, UUID two) {
        insert(one, two);
        try {
            inner.fail();
        } catch (IllegalStateException expected) {
            // The transaction stays marked as rollback-only.
        }
    }

    @Transactional
    public void failsAfterAnAuditEntry() {
        audit.record("import", "started");
        throw new IllegalStateException("stop");
    }

    @Transactional
    public void auditsAfterAWrite(UUID one, UUID two) {
        insert(one, two);
        audit.record("befriend", "done");
    }

    @Transactional(readOnly = true)
    public void writesWhileReadOnly(UUID one, UUID two) {
        insert(one, two);
    }

    private void insert(UUID one, UUID two) {
        plugin.getDataOperator(Friend.class).insert(new Friend(one, two));
    }

    public static class Inner {
        @Transactional
        public void fail() {
            throw new IllegalStateException("inner");
        }
    }
}
