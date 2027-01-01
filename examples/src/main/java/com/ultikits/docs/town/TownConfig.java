package com.ultikits.docs.town;

import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntry;

import java.time.Duration;
import java.util.List;

@ConfigEntity("config/town.yml")
public class TownConfig extends AbstractConfigEntity {
    // #region cooldown
    @ConfigEntry(path = "call-staff.cooldown",
            comment = "Wait between two messages to the staff")
    private Duration callStaffCooldown = Duration.ofSeconds(30);
    // #endregion cooldown

    @ConfigEntry(path = "vote.commands", comment = "Run by the console after a vote")
    private List<String> voteCommands = List.of("give {player} diamond 3");

    public TownConfig(String configFilePath) {
        super(configFilePath);
    }

    public Duration getCallStaffCooldown() {
        return callStaffCooldown;
    }

    public List<String> getVoteCommands() {
        return voteCommands;
    }
}
