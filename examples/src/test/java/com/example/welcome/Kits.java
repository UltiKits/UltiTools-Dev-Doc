package com.example.welcome;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.text.Arg;
import com.ultikits.ultitools.text.Messages;

@Service
public class Kits {
    private final UltiToolsPlugin module;
    private final Messages messages;

    public Kits(UltiToolsPlugin module, Messages messages) {
        this.module = module;
        this.messages = messages;
    }

    public void give(String kit) {
        module.getLogger().warn(messages.plain(messages.text("kit.unknown", Arg.string("kit", kit))));
    }
}
