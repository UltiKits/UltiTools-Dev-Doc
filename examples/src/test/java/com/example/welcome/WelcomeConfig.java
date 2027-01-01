package com.example.welcome;

import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntry;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@ConfigEntity("config/welcome.yml")
public class WelcomeConfig extends AbstractConfigEntity {
    @ConfigEntry(path = "reward-days", comment = "Days between two rewards")
    private int rewardDays = 7;
    @ConfigEntry(path = "title", comment = "Title of the welcome page")
    private String title = "Welcome";

    public WelcomeConfig(String path) {
        super(path);
    }
}
