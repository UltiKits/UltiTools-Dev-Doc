package com.ultikits.docs.expedition;

import com.ultikits.ultitools.ui.UiPage;
import org.bukkit.Material;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/** One immutable snapshot per viewer. Nothing is stored between commands. */
record Trip(Screen screen, Camp camp, Map<Supply, Integer> supplies) {
    static final int CAPACITY_KG = 20;

    enum Screen { MAP, GEAR, ARRIVAL }
    sealed interface Action permits Camp, Navigation, Change {}
    enum Navigation implements Action { PREPARE, MAP, SET_OUT, DONE }
    record Change(Supply supply, int delta) implements Action {
        Change {
            if (delta != 1 && delta != -1) throw new IllegalArgumentException("One item per click");
        }
    }

    enum Supply {
        BREAD("bread", Material.BREAD, 500),
        LANTERN("lantern", Material.LANTERN, 3000),
        HONEY("honey", Material.HONEY_BOTTLE, 1000);

        final String key;
        final Material item;
        final int grams;

        Supply(String key, Material item, int grams) {
            this.key = key;
            this.item = item;
            this.grams = grams;
        }
    }

    Trip {
        supplies = Map.copyOf(supplies);
    }

    static Trip start() {
        return new Trip(Screen.MAP, Camp.PEAK,
                Map.of(Supply.BREAD, 6, Supply.LANTERN, 2, Supply.HONEY, 3));
    }

    int count(Supply item) {
        return supplies.get(item);
    }

    private int grams() {
        return supplies.entrySet().stream().mapToInt(e -> e.getKey().grams * e.getValue()).sum();
    }

    double kg() {
        return grams() / 1000.0;
    }

    boolean allows(Change change) {
        return count(change.supply) + change.delta >= 0
                && grams() + change.delta * change.supply.grams <= CAPACITY_KG * 1000;
    }

    Optional<Trip> next(Action action) {
        return action == Navigation.DONE ? UiPage.end() : UiPage.next(apply(action));
    }

    Trip apply(Action action) {
        return switch (action) {
            case Camp destination -> new Trip(Screen.MAP, destination, supplies);
            case Navigation.PREPARE -> new Trip(Screen.GEAR, camp, supplies);
            case Navigation.MAP -> new Trip(Screen.MAP, camp, supplies);
            // This demo skips travel time. Arrival only previews the rewards.
            case Navigation.SET_OUT -> new Trip(Screen.ARRIVAL, camp, supplies);
            case Navigation.DONE -> throw new IllegalStateException("Done closes the page");
            case Change change -> {
                if (!allows(change)) yield this;
                var updated = new EnumMap<>(supplies);
                updated.merge(change.supply, change.delta, Integer::sum);
                yield new Trip(screen, camp, updated);
            }
        };
    }
}
