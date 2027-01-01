package com.ultikits.docs.transactions;

import com.ultikits.docs.GuideModule;
import com.ultikits.docs.data.AuditEntry;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.exceptions.DataAccessException;
import com.ultikits.ultitools.exceptions.UnexpectedRollbackException;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Runs the annotated services of the guide in the real framework on SQLite. */
@UltiToolsTest(GuideModule.class)
class DeclarativeTransactionsTest {
    private final UUID alex = UUID.randomUUID();
    private final UUID robin = UUID.randomUUID();

    @Autowired
    private GuideModule module;
    @Autowired
    private FriendService service;
    @Autowired
    private NestedCalls nested;

    private int friendsOf(UUID player) {
        return new FriendList(module.getDataOperator(Friend.class)).of(player).size();
    }

    private int auditEntries() {
        return module.getDataOperator(AuditEntry.class).getAll().size();
    }

    @Test
    void befriendStoresBothRows() {
        service.befriend(alex, robin);
        assertEquals(1, friendsOf(alex));
        assertEquals(1, friendsOf(robin));
    }

    @Test
    void aBrokenImportStoresNothing() {
        var lines = new StringReader(robin + "\n");
        var broken = new BufferedReader(new Reader() {
            @Override
            public int read(char[] buffer, int offset, int length) throws IOException {
                int read = lines.read(buffer, offset, length);
                if (read < 0) {
                    throw new IOException("lost");
                }
                return read;
            }

            @Override
            public void close() {
            }
        });
        assertThrows(IOException.class, () -> service.importFriends(alex, broken));
        assertEquals(0, friendsOf(alex));
    }

    @Test
    void catchingTheFailureOfAJoinedCallDoesNotSaveTheTransaction() {
        assertThrows(UnexpectedRollbackException.class,
                () -> nested.catchesTheFailureOfAJoinedCall(alex, robin));
        assertEquals(0, friendsOf(alex));
    }

    @Test
    void anAuditEntryOutlivesTheRollbackOfItsCaller() {
        int before = auditEntries();
        assertThrows(IllegalStateException.class, nested::failsAfterAnAuditEntry);
        assertEquals(before + 1, auditEntries());
    }

    @Test
    void onSqliteANewTransactionCannotWriteAfterTheCallerHasWritten() {
        assertThrows(DataAccessException.class, () -> nested.auditsAfterAWrite(alex, robin));
        assertEquals(0, friendsOf(alex));
    }

    @Test
    void sqliteIgnoresReadOnly() {
        nested.writesWhileReadOnly(alex, robin);
        assertEquals(1, friendsOf(alex));
    }
}
