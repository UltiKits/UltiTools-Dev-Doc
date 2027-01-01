package com.ultikits.docs.mine;

import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Without PlaceholderAPI, the module still loads and texts stay as they are. */
@UltiToolsTest(MyMine.class)
class MyMineTest {
    @Autowired
    private RankLine ranks;
    @Autowired
    private CoinPlaceholders placeholders;
    @Autowired
    private CoinBoard board;

    @Test
    void keepsTheTextWithoutPlaceholderApi(ServerMock server) {
        PlayerMock player = server.addPlayer();
        assertEquals("%vault_rank%", ranks.rank(player));
        assertEquals("Rank: %vault_rank%", PlainTextComponentSerializer.plainText()
                .serialize(ranks.render(player, "Rank: <papi:vault_rank>")));
    }

    @Test
    void answersFromMemory(ServerMock server) {
        PlayerMock player = server.addPlayer();
        board.update(player.getUniqueId(), 1200, List.of("Alex"));
        assertEquals(1200, placeholders.coins(player));
        assertEquals("Alex", placeholders.top(1));
        assertEquals("", placeholders.top(2));
        assertEquals("Rich", placeholders.title(player));
    }
}
