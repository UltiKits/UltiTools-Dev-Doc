package com.ultikits.docs.modules;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.PluginDependency;
import com.ultikits.ultitools.annotations.UltiToolsModule;

@UltiToolsModule(scanBasePackages = "com.example.shop")
@PluginDependency(depends = "ArenaModule", softDepends = "NotesModule")
public class ShopModule extends UltiToolsPlugin {
}
