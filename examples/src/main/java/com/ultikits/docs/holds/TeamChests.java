package com.ultikits.docs.holds;

import com.ultikits.ultitools.annotations.Service;
import com.ultikits.ultitools.services.OwedItems;
import com.ultikits.ultitools.ui.ContainerSpec;
import com.ultikits.ultitools.ui.Disposition;
import com.ultikits.ultitools.ui.UndeliveredHandler;

import java.util.UUID;

@Service
public class TeamChests {
    private static final UUID NOBODY = new UUID(0, 0);

    private final OwedItems owed;

    public TeamChests(OwedItems owed) {
        this.owed = owed;
    }

    // #region chest
    public ContainerSpec teamChest() {
        UndeliveredHandler keep = owed.handler("team chest");
        return ContainerSpec.storage(27)
                .disposition(Disposition.RETURN_TO_CONTRIBUTORS)
                .endWhenUnviewed(false)
                .undelivered((player, items) -> {
                    if (!player.equals(NOBODY)) { // new UUID(0, 0)
                        keep.undelivered(player, items);
                    }
                })
                .build();
    }
    // #endregion chest
}
