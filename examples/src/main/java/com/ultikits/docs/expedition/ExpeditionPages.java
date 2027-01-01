package com.ultikits.docs.expedition;

import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.ui.Choice;
import com.ultikits.ultitools.ui.Layout;
import com.ultikits.ultitools.ui.UiIcon;
import com.ultikits.ultitools.ui.layout.Canvas;
import com.ultikits.ultitools.ui.layout.FontSize;
import com.ultikits.ultitools.ui.layout.Node;
import com.ultikits.ultitools.ui.layout.Shape;
import com.ultikits.ultitools.ui.layout.UiComponent;
import org.bukkit.Material;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import static com.ultikits.docs.expedition.ExpeditionTheme.*;
import static com.ultikits.docs.expedition.Trip.*;
import static com.ultikits.docs.expedition.Trip.Navigation.*;
import static com.ultikits.ultitools.text.Arg.number;
import static com.ultikits.ultitools.text.Text.plain;
import static com.ultikits.ultitools.ui.layout.Node.*;
import static com.ultikits.ultitools.ui.layout.Node.Alignment.*;

record ExpeditionPages(Messages messages) {
    private static final int WIDTH = 288, HEIGHT = 162;
    private static final int TRAIL_WIDTH = 188, DETAILS_X = 199, DETAILS_WIDTH = 79;
    private static final int GEAR_X = 126, GEAR_WIDTH = 154, BUTTON_Y = 129;
    private static final int ITEM_Y = 60, CHANGE_Y = 80, STEP_WIDTH = 20;
    private static final int PLOT_X = 5, PLOT_Y = 121, METRES_PER_PIXEL = 60;
    private static final int LEFT = 9, SUMMARY_WIDTH = 270, REWARDS_Y = 137;
    private static final List<String> TEAM = List.of("Alex", "Steve", "Kai");

    private Text msg(String path, Arg... args) {
        return messages.text("expedition." + path, args);
    }

    private Text name(Camp camp) {
        return msg(camp.key + ".name");
    }

    private Text height(int metres) {
        return msg("elevation", number("metres", metres));
    }

    private Text duration(Camp camp) {
        return msg("duration", number("hours", camp.hours));
    }

    private Text link(Text from, Text to) {
        return msg("link", Arg.text("from", from), Arg.text("to", to));
    }

    private Text route(Camp camp) {
        return camp.route().stream().map(this::name).reduce(this::link).orElseThrow();
    }

    Layout<Action> view(Trip trip) {
        Text title = switch (trip.screen()) {
            case MAP -> msg("title");
            case GEAR -> msg("gear");
            case ARRIVAL -> msg("arrived", Arg.text("camp", name(trip.camp())));
        };
        var page = Canvas.<Action>builder(WIDTH, HEIGHT);
        var vanilla = Choice.<Action>builder(title).cancel(msg("leave"));
        switch (trip.screen()) {
            case MAP -> map(page, vanilla, trip.camp());
            case GEAR -> gear(page, vanilla, trip);
            case ARRIVAL -> arrival(page, vanilla, trip.camp(), title);
        }
        return Layout.<Action>builder(title).noTitle().theme(NIGHT)
                .appearance(Layout.Appearance.PANEL).contentFill(true).fadeIn(Duration.ZERO)
                .root(page.build()).fallback(vanilla.build()).build();
    }

    // #region camps
    private void trail(Canvas.Builder<Action> page, Camp selected) {
        page.at(0, 0, Node.image("night_trail", TRAIL_WIDTH, HEIGHT,
                msg("trail")));
        for (Camp camp : Camp.values()) {
            Text label = name(camp);
            var badge = marker(label, camp.width, camp == selected);
            page.at(camp.x - 1, camp.y - 1, block(camp.width + 2, 18, INK));
            page.at(camp.x, camp.y, Node.target(label, camp, badge));
        }
    }
    // #endregion camps

    private void map(Canvas.Builder<Action> page, Choice.Builder<Action> vanilla, Camp camp) {
        trail(page, camp);
        Text sky = msg(camp.key + ".sky"), level = msg(camp.key + ".level");
        UiComponent<Action> banner = scope -> block(29 + scope.width(msg("title"), FontSize.TITLE, false), 18, INK);
        page.at(5, 5, banner)
                .at(10, 10, image("crest", 12, 8, msg("title")))
                .at(27, 9, Node.<Action>text(msg("title")).size(FontSize.TITLE))
                .at(0, 144, block(TRAIL_WIDTH, 18, INK))
                .at(7, 149, label(msg("hint"), MUTED, 172, START))
                .at(DETAILS_X, 10, Node.<Action>text(msg("destination")).color(MINT))
                .at(DETAILS_X, 26, Node.<Action>text(msg(camp.key + ".title")).size(FontSize.TITLE))
                .at(DETAILS_X, 40, Node.<Action>text(height(camp.height())).color(MUTED))
                .at(DETAILS_X, 56, block(DETAILS_WIDTH, 1, BLUE));
        detail(page, 66, "sky", image("sun", 9, 9, sky), sky, WHITE);
        detail(page, 85, "level", image("level", 9, 8, level), level, GOLD);
        detail(page, 104, "time", image("time", 8, 8, duration(camp)), duration(camp), WHITE);
        page.at(DETAILS_X, BUTTON_Y, button(msg("prepare"), PREPARE, DETAILS_WIDTH));

        vanilla.addBody(msg("route", Arg.text("route", route(camp))))
                .addBody(msg("details", Arg.text("camp", name(camp)), Arg.text("height", height(camp.height()))))
                .addBody(msg("conditions", Arg.text("sky", sky), Arg.text("level", level),
                        Arg.text("time", duration(camp))))
                .addBody(msg("hint"));
        for (var stop : Camp.values()) {
            vanilla.option(stop, stop == camp ? msg("selected", Arg.text("camp", name(stop))) : name(stop));
        }
        vanilla.option(PREPARE, msg("prepare"));
    }

    private void detail(Canvas.Builder<Action> page, int y, String key, Node<Action> icon, Text value, int color) {
        page.at(DETAILS_X, y, icon)
                .at(212, y, label(msg(key), MUTED, 23, START))
                .at(236, y, label(value, color, 42, END));
    }

    private void gear(Canvas.Builder<Action> page, Choice.Builder<Action> vanilla, Trip trip) {
        var camp = trip.camp();
        var load = msg("weight", number("kg", trip.kg()), number("limit", CAPACITY_KG));
        page.at(0, 0, image("base_camp", 113, 106, msg("fire")))
                .at(4, 107, label(msg("altitude"), MUTED, 44, START))
                .at(50, 107, label(height(camp.height()), MINT, 58, END))
                .at(115, 5, block(1, 152, BLUE))
                .at(GEAR_X, 7, image("crest", 12, 8, msg("gear")))
                .at(143, 6, Node.<Action>text(msg("gear")).size(FontSize.TITLE))
                .at(220, 8, label(name(camp), MINT, 60, END))
                .at(GEAR_X, 20, block(GEAR_WIDTH, 1, BLUE))
                .at(GEAR_X, 26, label(msg("team"), MUTED, 31, START))
                .at(GEAR_X, 41, label(msg("departure"), MUTED, 44, START))
                .at(170, 41, label(msg("date"), WHITE, 110, END))
                .at(GEAR_X, 54, block(GEAR_WIDTH, 1, BLUE));
        for (int i = 0; i < TEAM.size(); i++) {
            String member = TEAM.get(i);
            UUID id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + member).getBytes(StandardCharsets.UTF_8));
            int x = 160 + i * 42;
            page.at(x, 26, icon8(UiIcon.head(id))).at(x + 11, 26, label(plain(member), WHITE, 27, START));
        }
        plot(page, camp);
        var heights = camp.route().stream().map(c -> height(c.height()))
                .reduce(height(camp.profile().getFirst()), this::link);
        vanilla.columns(2).addBody(msg("plan", Arg.text("camp", name(camp)), Arg.text("date", msg("date"))))
                .addBody(msg("members", Arg.string("names", String.join(", ", TEAM))))
                .addBody(msg("supplies", number("bread", trip.count(Supply.BREAD)),
                        number("lantern", trip.count(Supply.LANTERN)), number("honey", trip.count(Supply.HONEY))))
                .addBody(msg("packed", Arg.text("weight", load)))
                .addBody(msg("profile", Arg.text("heights", heights)));
        for (Supply supply : Supply.values()) {
            int x = GEAR_X + 2 + supply.ordinal() * 53;
            page.at(x + 2, ITEM_Y, icon16(UiIcon.item(supply.item)))
                    .at(x + 21, ITEM_Y + 4, text(plain("× " + trip.count(supply))));
            adjust(page, vanilla, trip, x, new Change(supply, -1));
            adjust(page, vanilla, trip, x + 24, new Change(supply, 1));
        }
        page.at(GEAR_X, 103, label(msg("load"), MUTED, 42, START))
                .at(181, 103, label(load, WHITE, 99, END))
                .at(GEAR_X, 116, bar(GEAR_WIDTH, 5, trip.kg() / CAPACITY_KG))
                .at(GEAR_X, BUTTON_Y, button(msg("map"), MAP, 62))
                .at(195, BUTTON_Y, button(msg("start"), SET_OUT, 85));
        vanilla.option(MAP, msg("map")).option(SET_OUT, msg("start"));
    }

    private void adjust(Canvas.Builder<Action> page, Choice.Builder<Action> vanilla, Trip trip, int x, Change change) {
        boolean enabled = trip.allows(change), plus = change.delta() > 0;
        var face = Canvas.<Action>builder(STEP_WIDTH, 16)
                .at(0, 0, block(STEP_WIDTH, 16, enabled ? BLUE : 0x152942))
                .at(6, 7, block(8, 2, enabled ? MINT : 0x58718B));
        if (plus) face.at(9, 4, block(2, 8, enabled ? MINT : 0x58718B));
        if (!enabled) {
            page.at(x, CHANGE_Y, face.build());
            return;
        }
        String key = plus ? "more" : "less";
        Text label = msg(key, Arg.text("item", msg(change.supply().key)));
        page.at(x, CHANGE_Y, Node.<Action>target(label, change, face.build()).key(key + "-" + change.supply().key));
        vanilla.option(change, label);
    }

    private void plot(Canvas.Builder<Action> page, Camp camp) {
        for (int y : List.of(124, 137, 150)) page.at(PLOT_X, y, block(102, 1, BLUE));
        var line = Shape.polyline().width(103).height(31).lineWidth(1).color(MINT);
        var points = camp.profile();
        for (int i = 0; i < points.size(); i++) {
            line.point(1 + i * 10, 29 - (points.get(i) - points.getFirst()) / METRES_PER_PIXEL);
        }
        page.at(PLOT_X, PLOT_Y, line.build());
        page.at(PLOT_X, PLOT_Y + 28, block(3, 3, GOLD));
        for (Camp stop : camp.route()) {
            int rise = (stop.height() - points.getFirst()) / METRES_PER_PIXEL;
            page.at(PLOT_X + stop.waypoint * 10, PLOT_Y + 28 - rise, block(3, 3, GOLD));
        }
    }

    private void arrival(Canvas.Builder<Action> page, Choice.Builder<Action> vanilla, Camp camp, Text title) {
        int stops = camp.route().size();
        var count = number("count", stops);
        page.at(0, 0, image("summit", WIDTH, 84, msg("sunrise")))
                .at(LEFT, 13, Node.<Action>text(title).size(FontSize.TITLE))
                .at(LEFT, 30, Node.<Action>text(height(camp.height())).color(GOLD))
                .at(LEFT, 46, Node.<Action>text(msg("elapsed", Arg.text("time", duration(camp)))).color(MUTED))
                .at(LEFT, 62, Node.<Action>text(msg("finish")).color(MINT))
                .at(LEFT, 91, label(msg("progress"), MUTED, 65, START))
                .at(196, 91, label(msg("reached", count), WHITE, 82, END))
                .at(LEFT, 105, bar(SUMMARY_WIDTH, 3, 1));
        for (var stop : camp.route()) {
            int x = 10 + stop.ordinal() * 208 / Math.max(1, stops - 1);
            page.at(x, 114, block(10, 10, MINT))
                    .at(x + 1, 115, image("check", 8, 8, name(stop)))
                    .at(x + 14, 115, label(name(stop), WHITE, 50, START));
        }
        page.at(LEFT, 131, block(SUMMARY_WIDTH, 1, BLUE))
                .at(LEFT, 141, label(msg("rewards"), MUTED, 44, START))
                .at(58, REWARDS_Y, icon16(UiIcon.item(Material.EMERALD)))
                .at(78, 141, text(plain("× " + camp.emeralds)));
        var gems = number("gems", camp.emeralds);
        Text reward = msg("prize", gems);
        if (camp.diamonds > 0) {
            page.at(112, REWARDS_Y, icon16(UiIcon.item(Material.DIAMOND)))
                    .at(132, 141, text(plain("× " + camp.diamonds)));
            reward = msg("bonus", gems, number("diamonds", camp.diamonds));
        }
        page.at(195, 136, button(msg("done"), DONE, 84));
        vanilla.addBody(msg("summary", Arg.text("height", height(camp.height())), Arg.text("time", duration(camp))))
                .addBody(msg("itinerary", count)).addBody(route(camp)).addBody(reward).option(DONE, msg("done"));
    }
}
