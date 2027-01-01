package com.example.welcome;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.exceptions.DataAccessException;
import com.ultikits.ultitools.interfaces.DataOperator;
import com.ultikits.ultitools.scheduling.Scheduler;

import java.util.concurrent.CompletionStage;

@Service
public class Visits {
    private final DataOperator<Visit> visits;
    private final Scheduler scheduler;

    public Visits(UltiToolsPlugin module, Scheduler scheduler) {
        visits = module.getDataOperator(Visit.class);
        this.scheduler = scheduler;
    }

    /** Returns false if the visit was not stored. */
    public boolean record(String id, String name) {
        try {
            visits.insert(new Visit(id, name));
            return true;
        } catch (DataAccessException notStored) {
            return false;
        }
    }

    /** Counts on a background thread. */
    public CompletionStage<Integer> count() {
        return scheduler.async().supply(() -> visits.getAll().size());
    }
}
