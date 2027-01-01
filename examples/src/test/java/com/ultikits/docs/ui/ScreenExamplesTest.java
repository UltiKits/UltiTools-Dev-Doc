package com.ultikits.docs.ui;

import com.ultikits.docs.storage.NotesPlugin;
import com.ultikits.ultitools.api.UltiToolsAPI;
import com.ultikits.ultitools.scheduling.Scheduler;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.time.TestTime;
import com.ultikits.ultitools.testkit.ui.TestDialogs;
import com.ultikits.ultitools.ui.GridSession;
import com.ultikits.ultitools.ui.PagedGrid;
import com.ultikits.ultitools.ui.UiService;
import org.bukkit.Material;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Drives the dialog, page and chest examples of the guide through the framework's own UI service. */
@UltiToolsTest(externalPlugins = NotesPlugin.class)
class ScreenExamplesTest {
    private UiService ui;
    private Scheduler scheduler;
    private TestTime time;
    private TestDialogs dialogs;
    private PlayerMock player;

    @BeforeEach
    void connect(ServerMock server, TestDialogs dialogs) {
        var beans = UltiToolsAPI.getBeanRegistry(
                (NotesPlugin) server.getPluginManager().getPlugin("NotesPlugin"));
        ui = beans.getBean(UiService.class);
        scheduler = beans.getBean(Scheduler.class);
        time = new TestTime(server);
        this.dialogs = dialogs;
        player = server.addPlayer();
    }

    private String title() {
        return dialogs.current(player).orElseThrow().title();
    }

    private void click(int slot) {
        new InventoryClickEvent(player.getOpenInventory(), InventoryType.SlotType.CONTAINER,
                slot, ClickType.LEFT, InventoryAction.PICKUP_ALL).callEvent();
        time.advanceTicks(4);
    }

    @Test
    void onlyAYesDeletesTheHome() {
        List<String> deleted = new ArrayList<>();
        var homes = new HomeDialogs(ui, scheduler, (who, home) -> deleted.add(home));

        homes.pickHome(player, List.of("base", "farm"));
        time.advanceTicks(4);
        dialogs.click(player, "farm");
        time.advanceTicks(4);
        assertEquals("Delete this home?", title());
        dialogs.close(player);
        time.advanceTicks(4);
        assertEquals(List.of(), deleted);

        homes.askDelete(player, "farm");
        time.advanceTicks(4);
        dialogs.click(player, true);
        time.advanceTicks(4);
        assertEquals(List.of("farm"), deleted);

        homes.pickHome(player, List.of());
        time.advanceTicks(4);
        assertTrue(dialogs.current(player).orElseThrow().body().contains("You have no homes yet."));
        homes.showRules(player);
        time.advanceTicks(4);
        assertEquals("Rules", title());
    }

    @Test
    void theFormKeepsAskingUntilTheNameIsValid() {
        List<String> created = new ArrayList<>();
        new HomeForm(ui, scheduler, (who, name, shared, radius) ->
                created.add(name + " " + shared + " " + radius)).open(player);
        time.advanceTicks(4);
        dialogs.submit(player, Map.of("name", "my base", "shared", true, "radius", 3.0));
        time.advanceTicks(4);
        assertEquals("No spaces in the name", dialogs.current(player).orElseThrow().body().getFirst());
        time.advance(Duration.ofSeconds(1));
        dialogs.submit(player, Map.of("name", "base", "shared", true, "radius", 3.0));
        time.advanceTicks(4);
        assertEquals(List.of("base true 3.0"), created);
    }

    @Test
    void pagesMoveForwardBackAndEnd() {
        var session = new OrderPages(ui, (name, count) -> null).tour(player);
        time.advanceTicks(4);
        for (int answer : new int[] {2, 1, 2, 0}) {
            dialogs.click(player, answer);
            time.advance(Duration.ofSeconds(1));
        }
        assertFalse(session.isOpen());
    }

    @Test
    void aFailedSaveShowsTheFormAgainWithTheInput() {
        List<String> saved = new ArrayList<>();
        var session = new OrderPages(ui, (name, count) -> {
            saved.add(name);
            return CompletableFuture.completedFuture(saved.size() > 1);
        }).order(player);
        time.advanceTicks(4);
        dialogs.submit(player, Map.of("name", "cake", "count", 2.0));
        time.advance(Duration.ofSeconds(1));
        var again = dialogs.current(player).orElseThrow();
        assertEquals("Not saved. Try again.", again.body().getFirst());
        assertEquals("cake", again.values().get("name"));
        dialogs.submit(player, Map.of("name", "cake", "count", 2.0));
        time.advance(Duration.ofSeconds(1));
        assertEquals(List.of("cake", "cake"), saved);
        assertFalse(session.isOpen());
    }

    @Test
    void theMenuComesBackAfterTheQuestion() {
        List<String> buyers = new ArrayList<>();
        GridSession menu = new KitMenu(ui, who -> buyers.add(who.getName())).open(player);
        time.advanceTicks(4);
        click(4);
        assertEquals("Buy the warrior kit?", title());
        assertTrue(menu.isOpen());
        dialogs.click(player, true);
        time.advanceTicks(4);
        assertEquals(List.of(player.getName()), buyers);
        assertTrue(ui.owns(player.getOpenInventory().getTopInventory()));
    }

    @Test
    void aRefreshStaysOnThePage() {
        List<String> visited = new ArrayList<>();
        var list = new WarpList(ui, scheduler, (who, warp) -> visited.add(warp));
        List<String> warps = IntStream.rangeClosed(1, 30).mapToObj(n -> "warp" + n).toList();
        GridSession session = list.open(player, warps);
        time.advanceTicks(4);
        click(53);
        assertEquals(2, PagedGrid.pageOf(session.current()));
        list.refresh(player, session, warps.subList(0, 29));
        time.advanceTicks(4);
        assertEquals(2, PagedGrid.pageOf(session.current()));
        click(10);
        assertEquals(List.of("warp29"), visited);
        assertEquals(Material.ENDER_PEARL,
                player.getOpenInventory().getTopInventory().getItem(10).getType());
    }
}
