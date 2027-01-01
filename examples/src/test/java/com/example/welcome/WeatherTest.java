package com.example.welcome;

import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.beans.BeanOverrides;
import com.ultikits.ultitools.testkit.beans.ConfigureTestBeans;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.ServerMock;

import static org.junit.jupiter.api.Assertions.assertEquals;

// #region replace
@UltiToolsTest(WelcomeModule.class)
class WeatherTest {
    @ConfigureTestBeans
    static void withoutTheWebService(BeanOverrides beans) {
        beans.replace(WelcomeModule.class, Weather.class, () -> "sunny");
    }

    @Test
    void reportsTheWeather(ServerMock server) {
        var player = server.addPlayer();
        player.performCommand("welcome weather");
        assertEquals("§bToday: sunny", player.nextMessage());
    }
}
// #endregion replace
