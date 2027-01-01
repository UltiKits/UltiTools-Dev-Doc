package com.ultikits.docs.mail;

import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.UltiToolsModule;

@UltiToolsModule
public class MailModule extends UltiToolsPlugin {
    @Override
    public boolean registerSelf() {
        return true;
    }
}
