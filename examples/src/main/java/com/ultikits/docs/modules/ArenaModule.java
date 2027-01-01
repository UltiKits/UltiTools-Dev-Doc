package com.ultikits.docs.modules;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.Autowired;
import com.ultikits.ultitools.annotations.UltiToolsModule;

import java.io.IOException;

@UltiToolsModule(scanBasePackages = "com.ultikits.docs.modules")
public class ArenaModule extends UltiToolsPlugin {
    @Autowired
    private ArenaMaps maps;

    @Override
    public boolean registerSelf() throws IOException {
        maps.load();
        return true;
    }

    @Override
    protected void onReload() {
        maps.clearCache();
    }

    @Override
    protected void onUnregister() {
        maps.close();
    }
}
