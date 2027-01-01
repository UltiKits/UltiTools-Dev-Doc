package com.ultikits.docs.transactions;

import com.ultikits.docs.storage.Account;
import com.ultikits.ultitools.entities.ModifyResult;
import com.ultikits.ultitools.interfaces.DataOperator;

import java.util.UUID;

public class PurchaseService {
    private final DataOperator<Account> accounts;
    private final DataOperator<Purchase> purchases;

    public PurchaseService(DataOperator<Account> accounts, DataOperator<Purchase> purchases) {
        this.accounts = accounts;
        this.purchases = purchases;
    }

    // #region buy
    /** Takes the money and stores what was bought, or does neither. */
    public ModifyResult buy(UUID playerId, String item, long priceCents)
            throws Exception {
        if (priceCents <= 0) {
            throw new IllegalArgumentException("Not a price: " + priceCents);
        }
        return accounts.writeTransaction(() -> {
            String id = playerId.toString();
            ModifyResult paid = accounts.modify(id, account -> {
                if (account.getBalanceCents() < priceCents) {
                    return false;
                }
                account.setBalanceCents(account.getBalanceCents() - priceCents);
                return true;
            });
            if (paid == ModifyResult.WRITTEN) {
                purchases.insert(new Purchase(playerId, item, priceCents));
            }
            return paid;
        });
    }
    // #endregion buy
}
