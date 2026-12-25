package com.ultikits.docs.text;

import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntry;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@ConfigEntity("config/welcome.yml")
public class WelcomeConfig extends AbstractConfigEntity {

    // Shipped as "&aWelcome, {PLAYER}!" before the text moved to messages/<locale>.yml.
    @ConfigEntry(path = "join-message", comment = "Own text for all languages; '' uses join.welcome from the message files")
    private String joinMessage = "";

    public WelcomeConfig(String configFilePath) {
        super(configFilePath);
    }
}
