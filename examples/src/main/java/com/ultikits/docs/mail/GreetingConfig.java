package com.ultikits.docs.mail;

import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntry;
import com.ultikits.ultitools.text.ConfigText;
import lombok.Getter;

@Getter
@ConfigEntity("config/greeting.yml")
public class GreetingConfig extends AbstractConfigEntity {
    // #region setting
    @ConfigEntry(path = "join-message",
            comment = "You can use {player} and {days}. '' uses the default text")
    private ConfigText joinMessage = ConfigText.of("");
    // #endregion setting

    public GreetingConfig(String configFilePath) {
        super(configFilePath);
    }
}
