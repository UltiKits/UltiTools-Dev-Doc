package com.example.greet;

import com.ultikits.ultitools.api.UltiToolsAPI;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.UltiToolsTestAssertions;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;

@UltiToolsTest(externalPlugins = MyExternalPlugin.class)
class GreetingServiceTest {
    @Test
    void usesAServiceOfThePlugin(ServerMock server) {
        // #region bean
        var plugin = (JavaPlugin) server.getPluginManager().getPlugin("MyExternalPlugin");
        UltiToolsTestAssertions.assertExternalPluginConnected(plugin);
        var greetings = UltiToolsAPI.getBeanRegistry(plugin).getBean(GreetingService.class);
        // #endregion bean
        var player = server.addPlayer();
        greetings.greet(player);
        assertEquals("Welcome! MyExternalPlugin is running.", player.nextMessage());
    }
}
