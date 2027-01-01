package com.ultikits.docs.town;

import com.ultikits.ultitools.annotations.Service;

@Service
public class ReportService {
    /** Stands for a database query or a web request. */
    public String build(int level) {
        return "Report for level " + level;
    }
}
