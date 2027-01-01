package com.ultikits.docs.spawn;

import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.config.BareNumber;
import com.ultikits.ultitools.annotations.ConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntry;
import com.ultikits.ultitools.text.ConfigText;
import org.bukkit.Material;
import org.bukkit.Sound;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/** One setting for each type the guide explains. */
@ConfigEntity("config/types.yml")
public class TypesConfig extends AbstractConfigEntity {
    // #region duration
    @ConfigEntry(path = "warmup", comment = "Such as 5s or 1m30s")
    private Duration warmup = Duration.ofSeconds(5);
    // #endregion duration

    // #region bare-number
    @ConfigEntry(path = "cooldown", bareNumber = BareNumber.SECONDS)
    private Duration cooldown = Duration.ofSeconds(30);
    // #endregion bare-number

    // #region text
    @ConfigEntry(path = "join-message", comment = "You can use {player}")
    private ConfigText joinMessage = ConfigText.of("&aWelcome {player}!");

    @ConfigEntry(path = "rules", comment = "One line of chat for each item")
    private List<ConfigText> rules = List.of(
            ConfigText.of("&7Be kind"), ConfigText.of("<gold>No griefing"));
    // #endregion text

    // #region registry
    @ConfigEntry(path = "open-sound")
    private Sound openSound = Sound.BLOCK_CHEST_OPEN;

    @ConfigEntry(path = "prices")
    private Map<Material, Double> prices = Map.of(Material.DIAMOND, 100.0);
    // #endregion registry

    // #region converter
    @ConfigEntry(path = "portal", comment = "x,y,z")
    private BlockPoint portal = new BlockPoint(10, 64, -20);
    // #endregion converter

    public TypesConfig(String configFilePath) {
        super(configFilePath);
    }

    public Duration getWarmup() {
        return warmup;
    }

    public Duration getCooldown() {
        return cooldown;
    }

    public ConfigText getJoinMessage() {
        return joinMessage;
    }

    public List<ConfigText> getRules() {
        return rules;
    }

    public Sound getOpenSound() {
        return openSound;
    }

    public Map<Material, Double> getPrices() {
        return prices;
    }

    public BlockPoint getPortal() {
        return portal;
    }
}
