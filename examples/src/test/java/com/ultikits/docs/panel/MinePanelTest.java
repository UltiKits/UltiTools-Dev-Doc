package com.ultikits.docs.panel;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.ultikits.ultitools.UltiTools;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Sends requests to the responders of the page on panel requests. */
@UltiToolsTest(MineModule.class)
class MinePanelTest {
    @Autowired
    private CoinStore coins;

    @Test
    void countsPlayersOnTheServerThread(ServerMock server) throws Exception {
        server.addPlayer();
        var answer = ask("mymine.online", new JsonObject());
        for (int i = 0; i < 100 && !answer.isDone(); i++) {
            Thread.sleep(10);
            server.getScheduler().performOneTick();
        }
        assertEquals(1, answer.get(1, TimeUnit.SECONDS).getAsInt());
    }

    @Test
    void answersWithoutTheInternalError() throws Exception {
        UUID player = UUID.randomUUID();
        JsonObject request = new JsonObject();
        request.addProperty("player", player.toString());
        var failed = assertThrows(ExecutionException.class,
                () -> ask("mymine.coins", request).get(2, TimeUnit.SECONDS));
        assertEquals("The coins could not be read. See the server log.", failed.getCause().getMessage());
        assertNull(failed.getCause().getCause());

        coins.set(player, 12);
        assertEquals(12, ask("mymine.coins", request).get(2, TimeUnit.SECONDS).getAsInt());
    }

    private static CompletableFuture<JsonElement> ask(String type, JsonObject data) {
        return UltiTools.getInstance().getPanelResponderRegistry().dispatch(type, data, "test");
    }
}
