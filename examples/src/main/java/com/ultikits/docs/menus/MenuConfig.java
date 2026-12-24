package com.ultikits.docs.menus;

import com.ultikits.ultitools.abstracts.AbstractConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntity;
import com.ultikits.ultitools.annotations.ConfigEntry;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@ConfigEntity("config/menus.yml")
public class MenuConfig extends AbstractConfigEntity {

    @ConfigEntry(path = "menus", comment = "Names of the menus players can open")
    private List<String> menus = List.of("shop");

    public MenuConfig(String configFilePath) {
        super(configFilePath);
    }
}
