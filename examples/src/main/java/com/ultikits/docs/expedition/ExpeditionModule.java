package com.ultikits.docs.expedition;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.UltiToolsModule;
import com.ultikits.ultitools.ui.layout.DialogImages;

@UltiToolsModule
public class ExpeditionModule extends UltiToolsPlugin {
    @Override
    public boolean registerSelf() {
        // Merge the generated assets into your pack, or host the ZIP on HTTPS
        // and replace generate() with offer(url, sha1) on subsequent starts.
        getBeanRegistry().getBean(DialogImages.class).generate();
        return true;
    }
}
