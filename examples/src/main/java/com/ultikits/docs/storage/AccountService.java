package com.ultikits.docs.storage;

import com.ultikits.ultitools.entities.ModifyResult;
import com.ultikits.ultitools.interfaces.DataOperator;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class AccountService {
    private final DataOperator<Account> accounts;

    public AccountService(DataOperator<Account> accounts) {
        this.accounts = accounts;
    }

    // #region open
    /** Returns the player's account. Creates it first if there is none. */
    public Account open(UUID playerId, String playerName) {
        Account account = new Account();
        account.setId(playerId.toString());
        account.setPlayerName(playerName);
        // row() throws if the connection broke before the database answered.
        return accounts.insertIfAbsent(account).row();
    }
    // #endregion open

    // #region find
    public Optional<Account> find(UUID playerId) {
        String id = playerId.toString();
        if (accounts.unreadableIds().contains(id)) {
            throw new IllegalStateException("The account of " + id + " exists but could not be read");
        }
        return accounts.findById(id);
    }
    // #endregion find

    // #region rename
    public void rename(UUID playerId, String playerName) {
        accounts.update("player_name", playerName, playerId.toString());
    }
    // #endregion rename

    // #region pay
    /** Takes the price if the player has enough. Hand out the item only after WRITTEN. */
    public ModifyResult pay(UUID playerId, long priceCents) {
        if (priceCents <= 0) {
            throw new IllegalArgumentException("The price must be positive: " + priceCents);
        }
        return accounts.modify(playerId.toString(), account -> {
            if (account.getBalanceCents() < priceCents) {
                return false; // Write nothing.
            }
            account.setBalanceCents(account.getBalanceCents() - priceCents);
            return true;
        });
    }
    // #endregion pay

    // #region interest
    /** Adds interest to every account and returns the IDs that were too busy to change. */
    public List<String> addInterest(int percent) {
        List<String> skipped = new ArrayList<>();
        accounts.forEachBatch(100, batch -> {
            for (Account read : batch) {
                // The batch may be out of date, so calculate with the row that is stored now.
                ModifyResult result = accounts.modify(read.getId(), account -> {
                    long interest = account.getBalanceCents() * percent / 100;
                    account.setBalanceCents(account.getBalanceCents() + interest);
                    return interest != 0;
                });
                if (result == ModifyResult.CONTENDED) {
                    skipped.add(read.getId());
                }
            }
            return true; // false stops early.
        });
        return skipped;
    }
    // #endregion interest
}
