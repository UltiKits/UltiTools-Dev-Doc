package com.ultikits.docs.storage;

import com.ultikits.docs.data.AuditEntry;
import com.ultikits.ultitools.abstracts.data.AuditableDataEntity;
import com.ultikits.ultitools.interfaces.DataOperator;

import java.util.UUID;

public class AuditLog {
    private final DataOperator<AuditEntry> entries;

    public AuditLog(DataOperator<AuditEntry> entries) {
        this.entries = entries;
    }

    // #region record
    public void record(UUID actor, String action, String details) {
        AuditEntry entry = AuditEntry.builder()
                .action(action)
                .details(details)
                .build();
        AuditableDataEntity.setCurrentUser(actor);
        try {
            entries.insert(entry); // Also fills in the four audit columns.
        } finally {
            AuditableDataEntity.clearCurrentUser();
        }
    }
    // #endregion record
}
