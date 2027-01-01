package com.example.welcome;

import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.testkit.UltiToolsTest;
import com.ultikits.ultitools.testkit.config.ConfigOverride;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

// #region override
@UltiToolsTest(value = WelcomeModule.class, config = {
        @ConfigOverride(module = WelcomeModule.class, file = "config/welcome.yml",
                key = "reward-days", value = "3"),
        @ConfigOverride(module = WelcomeModule.class, entity = WelcomeConfig.class,
                key = "title", value = "'Hello, friend'")
})
class SettingsTest {
    @Autowired
    private WelcomeConfig config;

    @Test
    void usesTheTestSettings() {
        assertEquals(3, config.getRewardDays());
        assertEquals("Hello, friend", config.getTitle());
    }
}
// #endregion override
