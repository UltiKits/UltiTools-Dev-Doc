package com.ultikits.docs.layout;

import com.ultikits.docs.storage.NotesPlugin;
import com.ultikits.ultitools.api.UltiToolsAPI;
import com.ultikits.ultitools.text.Messages;
import com.ultikits.ultitools.text.Text;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.time.TestTime;
import com.ultikits.ultitools.testkit.ui.TestDialogs;
import com.ultikits.ultitools.testkit.ui.TestLayout;
import com.ultikits.ultitools.ui.Layout;
import com.ultikits.ultitools.ui.UiService;
import com.ultikits.ultitools.ui.layout.Node;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.awt.image.BufferedImage;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Draws every component page example, and clicks through the ones with state. */
@UltiToolsTest(externalPlugins = NotesPlugin.class)
class LayoutExamplesTest {
    private UiService ui;
    private Messages messages;
    private TestTime time;
    private TestDialogs dialogs;
    private PlayerMock player;

    @BeforeEach
    void connect(ServerMock server, TestDialogs dialogs) {
        var beans = UltiToolsAPI.getBeanRegistry(
                (NotesPlugin) server.getPluginManager().getPlugin("NotesPlugin"));
        ui = beans.getBean(UiService.class);
        messages = beans.getBean(Messages.class);
        time = new TestTime(server);
        this.dialogs = dialogs;
        player = server.addPlayer();
    }

    private void draw(Layout<?> page) {
        var scope = TestLayout.scope(page, Locale.ENGLISH, text -> messages.render(text, player));
        assertFalse(TestLayout.record(page, scope).lines().isEmpty());
    }

    @TestFactory
    Stream<DynamicTest> everyExampleCanBeDrawn() {
        Map<String, Node<?>> nodes = new LinkedHashMap<>();
        nodes.put("row", Arrange.card("A"));
        nodes.put("grid", Arrange.gridOfCards());
        nodes.put("fill", Arrange.fill());
        nodes.put("flexible", Arrange.flexible());
        nodes.put("stretch", Arrange.stretch());
        nodes.put("center", Arrange.center());
        nodes.put("canvas", Arrange.canvas());
        nodes.put("target", Arrange.target());
        nodes.put("overlay", Arrange.overlay());
        nodes.put("content", Components.content());
        nodes.put("messages", Components.messages());
        nodes.put("buttons", Components.buttons());
        nodes.put("select", Components.selectCards());
        nodes.put("menu", Components.menu(true));
        nodes.put("tooltip", Components.tooltip());
        nodes.put("labels", Components.labels());
        nodes.put("pixels", Components.pixels());
        nodes.put("tree", Components.tree());
        nodes.put("date", Components.date());
        nodes.put("table", Components.table());
        nodes.put("progress", Components.progress());
        nodes.put("charts", Node.column(2, List.of(Components.charts().get(0))));
        nodes.put("pie", Node.column(2, List.of(Components.charts().get(1))));
        nodes.put("ring", Node.column(2, List.of(Components.charts().get(2))));
        nodes.put("replaced", Custom.replaced());
        nodes.put("plain", Custom.plainVersion());
        nodes.put("arranged", Custom.arranged());
        nodes.put("marks", Custom.marks());
        nodes.put("shapes", Custom.shapes());
        Map<String, Layout<?>> pages = new LinkedHashMap<>();
        nodes.forEach((name, node) -> pages.put(name, page(node)));
        pages.put("controls", Layout.<String>builder(Text.plain("Controls"))
                .appearance(Layout.Appearance.FULL).noTitle().root(Components.controls()).build());
        pages.put("styled", Custom.styled());
        pages.put("rendered", Custom.rendered());
        pages.put("form", OrderForm.styled());
        pages.put("loading", Pictures.loading());
        return pages.entrySet().stream()
                .map(entry -> DynamicTest.dynamicTest(entry.getKey(), () -> draw(entry.getValue())));
    }

    @SuppressWarnings("unchecked")
    private static Layout<Object> page(Node<?> node) {
        return Layout.builder(Text.plain("Example")).root((Node<Object>) node).build();
    }

    private String title() {
        return dialogs.current(player).orElseThrow().title();
    }

    private void clickKey(String key) {
        dialogs.clickKey(player, key);
        time.advance(Duration.ofSeconds(1));
    }

    @Test
    void theCounterCounts() {
        Counter.open(ui, player);
        time.advance(Duration.ofSeconds(1));
        assertEquals("Count 0", title());
        clickKey("add");
        clickKey("add");
        assertEquals("Count 2", title());
    }

    @Test
    void theStarsAndTheGroupsFollowTheClick() {
        Stars.open(ui, player);
        time.advance(Duration.ofSeconds(1));
        clickKey("star5");
        assertEquals(true, dialogs.layout(player).orElseThrow().lines().contains("5 / 5"));
        Components.questions(ui, player);
        time.advance(Duration.ofSeconds(1));
        clickKey("pier");
        assertEquals(true, dialogs.layout(player).orElseThrow().lines().contains("Gate 2"));
        Components.views(ui, player);
        time.advance(Duration.ofSeconds(1));
        clickKey("grid");
        assertEquals("View", title());
    }

    @Test
    void theFormKeepsTheNoteWhenABoxIsAdded() {
        List<String> saved = new ArrayList<>();
        var session = OrderForm.open(ui, player, saved::add);
        time.advance(Duration.ofSeconds(1));
        dialogs.clickKey(player, "add", Map.of("note", "Oak"));
        time.advance(Duration.ofSeconds(1));
        assertEquals("Oak", dialogs.current(player).orElseThrow().values().get("note"));
        dialogs.submit(player, Map.of("note", "Oak"));
        time.advance(Duration.ofSeconds(1));
        assertEquals(List.of("2 x Oak"), saved);
        assertFalse(session.isOpen());
    }

    @Test
    void theReaderEndsOnTheLastPage() {
        Reader.open(ui, player, Text.plain("A long line of text for the reader. ".repeat(40)));
        time.advance(Duration.ofSeconds(1));
        dialogs.clickName(player, "Next");
        time.advance(Duration.ofSeconds(1));
        assertEquals("Letter", title());
    }

    @Test
    void transparentPixelsStayTransparent() {
        var image = new BufferedImage(2, 1, BufferedImage.TYPE_INT_ARGB);
        image.setRGB(1, 0, 0xffffffff);
        assertArrayEquals(new int[][] {{com.ultikits.ultitools.ui.layout.PixelArt.TRANSPARENT, 0xffffff}},
                Components.pixels(image));
    }
}
