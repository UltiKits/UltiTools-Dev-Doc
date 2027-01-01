package com.ultikits.docs.storage;

import com.ultikits.ultitools.entities.WhereCondition;
import com.ultikits.ultitools.exceptions.UniqueConstraintException;
import com.ultikits.ultitools.interfaces.DataOperator;

import java.util.List;
import java.util.UUID;

public class PlayerHomes {
    private final DataOperator<PlayerHome> homes;

    public PlayerHomes(DataOperator<PlayerHome> homes) {
        this.homes = homes;
    }

    // #region add
    /** Returns false if the player already has a home with this name. */
    public boolean add(PlayerHome home) {
        try {
            homes.insert(home);
            return true;
        } catch (UniqueConstraintException taken) {
            return false;
        }
    }
    // #endregion add

    // #region find
    public PlayerHome find(UUID playerId, String name) {
        return homes.query()
                .where("player_id").eq(playerId.toString())
                .and("name").eq(name)
                .first(); // null if there is none
    }
    // #endregion find

    // #region page
    /** One page of the player's homes, highest level first. Pages start at 1. */
    public List<PlayerHome> page(UUID playerId, int page, int size) {
        return homes.query()
                .where("player_id").eq(playerId.toString())
                .and("level").gte(1)
                .orderByDesc("level")
                .offset((page - 1) * size)
                .limit(size)
                .list();
    }
    // #endregion page

    // #region count
    public long count(UUID playerId) {
        return homes.query().where("player_id").eq(playerId.toString()).count();
    }
    // #endregion count

    // #region search
    /** Homes in one world whose name contains the text. The database does the comparing. */
    public List<PlayerHome> search(String world, String text) {
        return homes.getAll(
                WhereCondition.eq("world", world),
                WhereCondition.contains("name", text));
    }
    // #endregion search

    // #region delete
    /** Deletes every home in a world, or none of them if something fails. */
    public int deleteWorld(String world) throws Exception {
        return homes.transaction(() -> homes.query().where("world").eq(world).delete());
    }
    // #endregion delete
}
