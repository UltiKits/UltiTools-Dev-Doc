package com.ultikits.docs.playerdata;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.entities.ModifyResult;
import com.ultikits.ultitools.playerdata.PlayerData;
import com.ultikits.ultitools.playerdata.PlayerDataService;
import com.ultikits.ultitools.playerdata.PlayerRow;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

// #region basic
@Service
public class TitleService {
    private final PlayerData<PlayerProfile> profiles;

    public TitleService(PlayerDataService players) {
        profiles = players.of(PlayerProfile.class);
    }

    public String titleOf(UUID player) {
        PlayerRow<PlayerProfile> known = profiles.get(player);
        if (!known.isLoaded()) {
            return "...";
        }
        return known.row().map(PlayerProfile::getTitle).orElse("Newcomer");
    }

    public CompletableFuture<ModifyResult> setTitle(
            UUID player, String title) {
        return profiles.change(player, row -> {
            row.setTitle(title);
            return true;
        });
    }
}
// #endregion basic
