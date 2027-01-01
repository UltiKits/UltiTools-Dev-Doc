package com.ultikits.docs.expedition;

import java.util.List;

/** Camps in walking order. The marker is measured in pixels on night_trail. */
enum Camp implements Trip.Action {
    LAKE("lake", 54, 102, 59, 2, 2, 4, 0),
    PASS("pass", 65, 67, 53, 7, 4, 8, 1),
    PEAK("peak", 121, 39, 63, 10, 6, 12, 2);

    private static final List<Integer> HEIGHTS = List.of(
            1740, 1860, 2280, 2100, 2400, 2700, 2700, 3000, 2760, 3060, 3420);

    final String key;
    final int x, y, width;
    final int waypoint, hours, emeralds, diamonds;

    Camp(String key, int x, int y, int width, int waypoint, int hours, int emeralds, int diamonds) {
        this.key = key;
        this.x = x;
        this.y = y;
        this.width = width;
        this.waypoint = waypoint;
        this.hours = hours;
        this.emeralds = emeralds;
        this.diamonds = diamonds;
    }

    int height() {
        return HEIGHTS.get(waypoint);
    }

    List<Integer> profile() {
        return HEIGHTS.subList(0, waypoint + 1);
    }

    List<Camp> route() {
        return List.of(values()).subList(0, ordinal() + 1);
    }
}
