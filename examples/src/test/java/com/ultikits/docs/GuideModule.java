package com.ultikits.docs;

import com.ultikits.docs.data.AuditEntry;
import com.ultikits.docs.transactions.AuditService;
import com.ultikits.docs.transactions.Friend;
import com.ultikits.docs.transactions.FriendService;
import com.ultikits.docs.transactions.NestedCalls;
import com.ultikits.ultitools.abstracts.UltiToolsPlugin;
import com.ultikits.ultitools.annotations.UltiToolsModule;

/**
 * Loads the annotated services of the guide into the real framework. The scan covers only the
 * directory of this class, so the services of the other directory are registered by hand.
 */
@UltiToolsModule(additionalEntities = {AuditEntry.class, Friend.class})
public class GuideModule extends UltiToolsPlugin {
    @Override
    public boolean registerSelf() {
        var beans = getBeanRegistry();
        beans.registerBean(FriendService.class);
        beans.registerBean(AuditService.class);
        beans.registerBean(NestedCalls.Inner.class);
        beans.registerBean(NestedCalls.class);
        return true;
    }
}
