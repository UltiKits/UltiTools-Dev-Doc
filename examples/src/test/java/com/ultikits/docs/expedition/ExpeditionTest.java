package com.ultikits.docs.expedition;

import com.ultikits.docs.storage.NotesModule;
import com.ultikits.ultitools.testkit.doubles.TestMessages;
import com.ultikits.ultitools.testkit.ui.TestLayout;
import com.ultikits.ultitools.text.Messages;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.Choice;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.ultikits.docs.expedition.Trip.*;
import static com.ultikits.docs.expedition.Trip.Navigation.*;
import static org.junit.jupiter.api.Assertions.*;

class ExpeditionTest {
    @Test
    void returningToMapKeepsGearButOpeningAgainStartsFresh() {
        var trip = start().apply(Camp.LAKE).apply(PREPARE)
                .apply(new Change(Supply.BREAD, 1)).apply(MAP);
        assertEquals(Camp.LAKE, trip.camp());
        assertEquals(7, trip.count(Supply.BREAD));
        assertEquals(Screen.MAP, trip.screen());
        assertEquals(Camp.PEAK, start().camp());
        assertEquals(6, start().count(Supply.BREAD));
        assertEquals(Screen.ARRIVAL, trip.apply(PREPARE).apply(SET_OUT).screen());
        assertTrue(trip.apply(PREPARE).apply(SET_OUT).next(DONE).isEmpty());
    }

    @Test
    void loadUsesEachItemAndRejectsOvershootingOrGoingBelowZero() {
        var trip = start().apply(PREPARE);
        assertEquals(12, trip.kg());
        var bread = new Change(Supply.BREAD, 1);
        var lantern = new Change(Supply.LANTERN, 1);
        var honey = new Change(Supply.HONEY, 1);
        assertEquals(12.5, trip.apply(bread).kg());
        assertEquals(15, trip.apply(lantern).kg());
        assertEquals(13, trip.apply(honey).kg());
        var almost = trip.apply(lantern).apply(lantern).apply(honey).apply(bread);
        assertEquals(19.5, almost.kg());
        assertEquals(almost, almost.apply(honey));
        var full = almost.apply(bread);
        assertEquals(20, full.kg());
        assertEquals(full, full.apply(bread));
        for (var supply : Supply.values()) {
            var remove = new Change(supply, -1);
            for (int n = trip.count(supply); n > 0; n--) trip = trip.apply(remove);
            assertEquals(0, trip.count(supply));
            assertEquals(trip, trip.apply(remove));
        }
        assertEquals(0, trip.kg());
    }

    @Test
    void profileAndItineraryStopAtTheSelectedCamp() {
        assertEquals(List.of(2280, 3000, 3420),
                List.of(Camp.LAKE.height(), Camp.PASS.height(), Camp.PEAK.height()));
        assertEquals(List.of(1740, 1860, 2280), Camp.LAKE.profile());
        assertEquals(8, Camp.PASS.profile().size());
        assertEquals(11, Camp.PEAK.profile().size());
        assertEquals(List.of(Camp.LAKE, Camp.PASS), Camp.PASS.route());
    }

    @Test
    void vanillaShowsTheActualRouteAndActionsInBothLanguages() {
        // The shared examples project declares NotesModule in plugin.yml.
        MockBukkit.mock();
        try (var bundle = TestMessages.of(NotesModule.class)) {
            var messages = bundle.messages();
            var pages = new ExpeditionPages(messages);
            for (var locale : List.of(Locale.ENGLISH, Locale.CHINESE)) {
                for (var camp : Camp.values()) {
                    var selected = start().apply(camp);
                    var gear = selected.apply(PREPARE).apply(new Change(Supply.HONEY, 1));
                    for (var trip : List.of(selected, gear, gear.apply(SET_OUT))) {
                        checkPage(trip, pages, locale);
                    }
                }
            }
        } finally {
            MockBukkit.unmock();
        }
    }

    private void checkPage(Trip trip, ExpeditionPages pages, Locale locale) {
        var layout = pages.view(trip);
        Messages messages = pages.messages();
        var scope = TestLayout.scope(layout, locale, text -> messages.render(text, locale));
        var panel = TestLayout.record(layout, scope);
        var vanilla = (Choice<?>) layout.fallback();
        var words = Stream.concat(Stream.of(vanilla.title()), vanilla.body().stream())
                .map(t -> PlainTextComponentSerializer.plainText().serialize(messages.render(t, locale)))
                .collect(Collectors.joining(" "));
        boolean en = locale.equals(Locale.ENGLISH);
        assertFalse(words.contains("expedition."), words);
        assertTrue(words.contains(switch (trip.camp()) {
            case LAKE -> en ? "Pine Lake" : "松湖";
            case PASS -> en ? "Ice Pass" : "冰隘";
            case PEAK -> en ? "North Peak" : "北峰";
        }), words);
        if (trip.camp() != Camp.PEAK) assertFalse(words.contains(en ? "North Peak" : "北峰"), words);
        assertTrue(words.contains(List.of("2,280", "3,000", "3,420").get(trip.camp().ordinal())), words);

        var targets = panel.targets().stream().map(t -> panel.clickName(t.name())).toList();
        assertEquals(vanilla.options().stream().map(o -> o.value()).toList(), targets);
        switch (trip.screen()) {
            case MAP -> assertEquals(List.of(Camp.LAKE, Camp.PASS, Camp.PEAK, PREPARE), targets);
            case GEAR -> {
                assertTrue(words.contains("13 / 20 kg"), words);
                assertEquals(8, targets.size());
                assertEquals(new Change(Supply.HONEY, 1), panel.clickKey("more-honey"));
            }
            case ARRIVAL -> {
                assertTrue(words.contains(en ? "Emerald" : "绿宝石"), words);
                assertEquals(trip.camp() != Camp.LAKE, words.contains(en ? "Diamond" : "钻石"), words);
                assertEquals(List.of(DONE), targets);
            }
        }
    }

    @Test
    void fullPackHasNoAddTargetsAndLongNamesStayInTheirColumn() {
        MockBukkit.mock();
        try (var bundle = TestMessages.of(NotesModule.class)) {
            var trip = start().apply(PREPARE);
            for (int i = 0; i < 8; i++) trip = trip.apply(new Change(Supply.HONEY, 1));
            var layout = new ExpeditionPages(bundle.messages()).view(trip);
            var scope = TestLayout.scope(layout, Locale.ENGLISH, text -> text.equals(Text.plain("Alex"))
                    ? Component.text("AlexMountaineer1") : bundle.messages().render(text, Locale.ENGLISH));
            var panel = TestLayout.record(layout, scope);
            assertEquals(5, panel.clickableActionIds().size());
            assertEquals(5, ((Choice<?>) layout.fallback()).options().size());
            assertThrows(IllegalArgumentException.class, () -> panel.clickKey("more-honey"));
            assertEquals(new Change(Supply.HONEY, -1), panel.clickKey("less-honey"));
            assertTrue(panel.lines().stream().anyMatch(line -> line.startsWith("Ale") && line.endsWith("…")),
                    panel.lines().toString());
            assertTrue(panel.lines().contains("Steve"));
        } finally {
            MockBukkit.unmock();
        }
    }
}
