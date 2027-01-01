package com.ultikits.docs.transactions;

import com.ultikits.docs.data.AuditEntry;
import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.Propagation;
import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.annotations.Transactional;

@Service
public class AuditService {
    @Autowired
    private UltiToolsPlugin plugin;

    // #region requires-new
    /** Stays stored even if the transaction of the caller is rolled back. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String action, String details) {
        plugin.getDataOperator(AuditEntry.class).insert(
                AuditEntry.builder().action(action).details(details).build());
    }
    // #endregion requires-new
}
