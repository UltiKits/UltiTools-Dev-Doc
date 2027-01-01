package com.ultikits.docs;

import com.ultikits.docs.cache.HomeService;
import com.ultikits.docs.cache.PlaySessionEntity;
import com.ultikits.docs.cache.PlaySessionService;
import com.ultikits.docs.cache.RoundKills;
import com.ultikits.docs.cooldown.MentionLimiter;
import com.ultikits.docs.data.AuditEntry;
import com.ultikits.docs.holds.ArenaCommand;
import com.ultikits.docs.playerdata.JoinTitle;
import com.ultikits.docs.playerdata.PlayerProfile;
import com.ultikits.docs.playerdata.PointShop;
import com.ultikits.docs.playerdata.TitleService;
import com.ultikits.docs.requests.TeleportRequests;
import com.ultikits.docs.storage.PlayerHome;
import com.ultikits.docs.toggles.BoardToggle;
import com.ultikits.docs.toggles.MineConfig;
import com.ultikits.docs.toggles.MineToggles;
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
@UltiToolsModule(additionalEntities = {AuditEntry.class, Friend.class, PlayerProfile.class,
        PlayerHome.class, PlaySessionEntity.class})
public class GuideModule extends UltiToolsPlugin {
    @Override
    public boolean registerSelf() {
        var beans = getBeanRegistry();
        beans.registerBean(FriendService.class);
        beans.registerBean(AuditService.class);
        beans.registerBean(NestedCalls.Inner.class);
        beans.registerBean(NestedCalls.class);
        beans.registerBean(TitleService.class);
        beans.registerBean(JoinTitle.class);
        beans.registerBean(PointShop.class);
        beans.registerBean(MentionLimiter.class);
        beans.registerBean(RoundKills.class);
        beans.registerBean(HomeService.class);
        beans.registerBean(PlaySessionService.class);
        beans.registerBean(TeleportRequests.class);
        beans.registerSingleton("mineConfig", new MineConfig("mine.yml"));
        beans.registerBean(ArenaCommand.class);
        beans.registerBean(BoardToggle.class);
        beans.registerBean(MineToggles.class);
        // The framework looks for @PlayerCache in the beans that exist once this method has ended.
        beans.getBean(RoundKills.class);
        beans.getBean(HomeService.class);
        beans.getBean(PlaySessionService.class);
        return true;
    }
}
