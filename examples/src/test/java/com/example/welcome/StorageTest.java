package com.example.welcome;

import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.data.StorageFaults;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@UltiToolsTest(WelcomeModule.class)
class StorageTest {
    // #region data
    @Autowired
    private WelcomeModule module;
    @Autowired
    private Visits visits;

    @Test
    void storesAVisit() {
        assertTrue(visits.record("v1", "Alex"));
        assertEquals("Alex", module.getDataOperator(Visit.class).getById("v1").getPlayerName());
    }
    // #endregion data

    // #region fault
    @Test
    void reportsAVisitThatWasNotStored(StorageFaults faults) {
        faults.on(Visit.class).insert().failWith(StorageFaults.connectionLost());
        assertFalse(visits.record("v2", "Robin"));
        assertNull(module.getDataOperator(Visit.class).getById("v2"));
    }
    // #endregion fault
}
