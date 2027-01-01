package com.ultikits.docs.transactions;

import com.ultikits.ultitools.entities.WhereCondition;
import com.ultikits.ultitools.interfaces.DataOperator;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class FriendList {
    private final DataOperator<Friend> friends;

    public FriendList(DataOperator<Friend> friends) {
        this.friends = friends;
    }

    // #region befriend
    public void befriend(UUID one, UUID two) {
        friends.transaction(() -> {
            friends.insertIfAbsent(new Friend(one, two));
            friends.insertIfAbsent(new Friend(two, one));
        });
    }
    // #endregion befriend

    // #region import
    public void importAll(UUID player, List<UUID> others) {
        List<Friend> rows = new ArrayList<>();
        for (UUID other : others) {
            rows.add(new Friend(player, other));
            rows.add(new Friend(other, player));
        }
        friends.insertAll(rows);
    }
    // #endregion import

    public List<Friend> of(UUID player) {
        return friends.getAll(WhereCondition.eq("player_id", player.toString()));
    }
}
