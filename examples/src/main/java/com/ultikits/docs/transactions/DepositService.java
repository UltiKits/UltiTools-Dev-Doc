package com.ultikits.docs.transactions;

import com.ultikits.docs.storage.Account;
import com.ultikits.ultitools.entities.ModifyResult;
import com.ultikits.ultitools.exceptions.CommitOutcomeUnknownException;
import com.ultikits.ultitools.interfaces.DataOperator;

import java.util.UUID;

public class DepositService {
    private final DataOperator<Account> accounts;
    private final DataOperator<Deposit> deposits;

    public DepositService(DataOperator<Account> accounts, DataOperator<Deposit> deposits) {
        this.accounts = accounts;
        this.deposits = deposits;
    }

    // #region deposit
    /** Use the same depositId for every attempt at the same deposit. */
    public void deposit(String depositId, UUID playerId, long cents) {
        try {
            depositOnce(depositId, playerId, cents);
        } catch (CommitOutcomeUnknownException e) {
            // Does nothing if the first attempt was stored.
            depositOnce(depositId, playerId, cents);
        }
    }

    private void depositOnce(String depositId, UUID playerId, long cents) {
        deposits.writeTransaction(() -> {
            Deposit deposit = new Deposit(depositId, cents);
            if (!deposits.insertIfAbsent(deposit).created()) {
                return; // Already deposited.
            }
            ModifyResult result = accounts.modify(playerId.toString(), account -> {
                account.setBalanceCents(account.getBalanceCents() + cents);
                return true;
            });
            if (result != ModifyResult.WRITTEN) {
                // Rolls back the deposit row too.
                throw new IllegalStateException("Not deposited: " + result);
            }
        });
    }
    // #endregion deposit
}
