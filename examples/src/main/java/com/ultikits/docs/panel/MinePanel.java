package com.ultikits.docs.panel;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.ultikits.ultitools.UltiTools;
import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.PostConstruct;
import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.scheduling.Scheduler;
import org.bukkit.Bukkit;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

// #region register
@Service
public class MinePanel {
    private final UltiToolsPlugin module;
    private final Scheduler scheduler;
    private final CoinStore coins;

    public MinePanel(UltiToolsPlugin module, Scheduler scheduler,
                     CoinStore coins) {
        this.module = module;
        this.scheduler = scheduler;
        this.coins = coins;
    }

    @PostConstruct
    public void register() {
        var panel = UltiTools.getInstance().getPanelResponderRegistry();
        String name = module.getPluginName();
        panel.registerResponder(
                "mymine.online", this::online, name, module);
        panel.registerResponder(
                "mymine.coins", this::coins, name, module);
    }
    // #endregion register

    // #region online
    private CompletableFuture<JsonElement> online(JsonObject data) {
        return scheduler.global().supply(
                () -> new JsonPrimitive(Bukkit.getOnlinePlayers().size()));
    }
    // #endregion online

    // #region coins
    private CompletableFuture<JsonElement> coins(JsonObject data) {
        try {
            var player = UUID.fromString(data.get("player").getAsString());
            var answer = new JsonPrimitive(coins.read(player));
            return CompletableFuture.completedFuture(answer);
        } catch (RuntimeException failure) {
            module.getLogger().warn(failure, "Could not read the coins");
            // Shown in the panel. Do not pass the original exception on.
            return CompletableFuture.failedFuture(new IllegalStateException(
                    "The coins could not be read. See the server log."));
        }
    }
    // #endregion coins
}
