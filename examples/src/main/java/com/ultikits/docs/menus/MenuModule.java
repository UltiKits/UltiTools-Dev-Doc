package com.ultikits.docs.menus;

import com.ultikits.ultitools.abstracts.ReloadReport;
import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.UltiToolsModule;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@UltiToolsModule
public class MenuModule extends UltiToolsPlugin {
    private final Set<String> labels = new HashSet<>();

    @Override
    public boolean registerSelf() {
        addLabels(); // The framework registers these beans right after this method.
        return true;
    }

    @Override
    protected void onReload(ReloadReport report) {
        List<String> added = addLabels();
        getCommandManager().registerAll(this);
        if (!added.isEmpty()) {
            report.partial("new commands " + added
                    + " (run /minecraft:reload or restart the server)");
        }
    }

    private List<String> addLabels() {
        MenuService menus = getBeanRegistry().getBean(MenuService.class);
        List<String> added = new ArrayList<>();
        for (String label : menus.names()) {
            if (label.equalsIgnoreCase("menu")) {
                continue; // Taken by MenuCommand. Players still use /menu open menu.
            }
            if (labels.add(label)) {
                getBeanRegistry().registerSingleton(
                        "menu-label-" + label, new MenuLabel(label, menus));
                added.add(label);
            }
        }
        return added;
    }
}
