package com.ultikits.docs.widgets;

import com.ultikits.docs.storage.NotesPlugin;
import com.ultikits.ultitools.api.UltiToolsAPI;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.time.TestTime;
import com.ultikits.ultitools.testkit.ui.TestDialogs;
import com.ultikits.ultitools.testkit.ui.TestLayout;
import com.ultikits.ultitools.text.Messages;
import com.ultikits.ultitools.ui.Choice;
import com.ultikits.ultitools.ui.Layout;
import com.ultikits.ultitools.ui.UiResult;
import com.ultikits.ultitools.ui.UiService;
import com.ultikits.ultitools.ui.layout.BuildScope;
import com.ultikits.ultitools.ui.layout.Card;
import com.ultikits.ultitools.ui.layout.DrawCommand;
import com.ultikits.ultitools.ui.layout.Drawing;
import com.ultikits.ultitools.ui.layout.Node;
import com.ultikits.ultitools.ui.layout.Theme;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static com.ultikits.ultitools.text.Text.plain;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The example library, used the way somebody else uses it. */
@UltiToolsTest(externalPlugins = NotesPlugin.class)
class PriceTagTest {
    private UiService ui;
    private Messages messages;
    private TestDialogs dialogs;
    private TestTime time;
    private PlayerMock player;

    @BeforeEach
    void connect(ServerMock server, TestDialogs dialogs) {
        var beans = UltiToolsAPI.getBeanRegistry(
                (NotesPlugin) server.getPluginManager().getPlugin("NotesPlugin"));
        ui = beans.getBean(UiService.class);
        messages = beans.getBean(Messages.class);
        this.dialogs = dialogs;
        time = new TestTime(server);
        player = server.addPlayer();
    }

    private BuildScope scope(Layout<?> page) {
        return TestLayout.scope(page, Locale.ENGLISH, text -> messages.render(text, player));
    }

    private static Layout<String> page(Node<String> root, Theme theme) {
        return Layout.<String>builder(plain("Shop")).theme(theme).root(root).build();
    }

    @Test
    void playersWithThePanelClickTheTag() {
        var bought = new ArrayList<String>();
        dialogs.panelPack(true);
        show(bought);
        dialogs.clickName(player, "Sword");
        time.advance(Duration.ofSeconds(1));
        assertEquals(List.of("buy-sword"), bought);
    }

    @Test
    void playersWithoutThePanelClickTheButton() {
        var bought = new ArrayList<String>();
        dialogs.panelPack(false);
        show(bought);
        assertTrue(dialogs.current(player).orElseThrow().buttons().contains("Sword: 100"));
        dialogs.clickName(player, "Sword: 100");
        time.advance(Duration.ofSeconds(1));
        assertEquals(List.of("buy-sword"), bought);
    }

    @Test
    void tooFewCoinsLeaveNothingToClickInEitherForm() {
        var page = SwordShop.page(99);
        assertTrue(TestLayout.record(page, scope(page)).targets().stream().noneMatch(TestLayout.Target::clickable));
        var plain = (Choice<?>) TestLayout.plainPages(page, scope(page)).getFirst();
        assertTrue(plain.body().stream().anyMatch(line -> scope(page).plain(line).equals("Sword: 100")));
        assertTrue(plain.options().stream().noneMatch(option -> scope(page).plain(option.label()).contains("Sword")));
    }

    @Test
    void usersChangePartsOfTheTag() {
        var page = SwordShop.page(100);
        assertTrue(String.join(" ", TestLayout.record(page, scope(page)).lines()).contains("(new)"));
        assertTrue(bold(page, "100"));
        assertFalse(bold(page(PriceTag.of(plain("Sword"), 100, true, "buy"), Theme.DARK), "100"));
    }

    @Test
    void usersArrangeTheTagAndNameItsTarget() {
        Node<String> tag = PriceTag.of(plain("Sword"), 100, true, "buy")
                .layout(parts -> Node.column(2, parts.get(PriceTagPart.PRICE), parts.get(PriceTagPart.NAME)))
                .key("sword")
                .hint(plain("One per player"));
        var page = page(tag, Theme.DARK);
        var drawn = TestLayout.record(page, scope(page));
        assertEquals(List.of("Shop", "100", "Sword"), drawn.lines());
        assertEquals("buy", drawn.clickKey("sword"));
        assertEquals("One per player", drawn.targets().getFirst().hint());
    }

    @Test
    void oneThemeChangesFrameworkCardsAndTags() {
        Node<String> both = Node.column(4,
                Card.<String>builder().title(plain("Card")).build(),
                PriceTag.of(plain("Sword"), 100, true, "buy"));
        assertTrue(boxes(page(both, Theme.DARK)).stream().anyMatch(box -> box.topLeftRadius() > 0));
        assertTrue(boxes(page(both, WidgetThemes.SQUARE)).stream().allMatch(box -> box.topLeftRadius() == 0));
    }

    private void show(List<String> bought) {
        ui.show(player, SwordShop.page(100)).result().thenAccept(result ->
                bought.add(((UiResult.Completed<String>) result).value()));
        time.advance(Duration.ofSeconds(1));
    }

    private List<DrawCommand> draw(Layout<String> page) {
        return Drawing.record(page.root(), scope(page), 400).commands();
    }

    private List<DrawCommand.Box> boxes(Layout<String> page) {
        return draw(page).stream().filter(DrawCommand.Box.class::isInstance).map(DrawCommand.Box.class::cast).toList();
    }

    private boolean bold(Layout<String> page, String text) {
        return draw(page).stream().filter(DrawCommand.Line.class::isInstance).map(DrawCommand.Line.class::cast)
                .flatMap(line -> line.runs().stream())
                .anyMatch(run -> run.text().equals(text) && run.bold());
    }
}
