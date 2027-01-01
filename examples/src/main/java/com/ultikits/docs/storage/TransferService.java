package com.ultikits.docs.storage;

import com.ultikits.ultitools.interfaces.DataOperator;

import java.util.UUID;

public class TransferService {
    public enum Result { DONE, NOT_ENOUGH_MONEY, NO_ACCOUNT, BUSY }

    private final DataOperator<Account> accounts;

    public TransferService(DataOperator<Account> accounts) {
        this.accounts = accounts;
    }

    // #region transfer
    public Result transfer(UUID from, UUID to, long cents) {
        if (cents <= 0 || from.equals(to)) {
            throw new IllegalArgumentException("Bad amount or the same player");
        }
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                // #region homepage
                accounts.writeTransaction(() -> {
                    change(from, -cents);
                    change(to, cents);
                });
                // #endregion homepage
                return Result.DONE;
            } catch (Stopped stopped) { // Rolled back: neither account changed.
                if (stopped.result != Result.BUSY) {
                    return stopped.result;
                }
            }
        }
        return Result.BUSY;
    }

    private void change(UUID playerId, long cents) {
        switch (accounts.modify(playerId.toString(), account -> {
            long balance = Math.addExact(account.getBalanceCents(), cents);
            account.setBalanceCents(balance);
            return balance >= 0;
        })) {
            case WRITTEN -> { }
            case UNCHANGED -> throw new Stopped(Result.NOT_ENOUGH_MONEY);
            case MISSING -> throw new Stopped(Result.NO_ACCOUNT);
            case CONTENDED -> throw new Stopped(Result.BUSY);
        }
    }

    /** Leaves the transaction, so that everything it wrote is rolled back. */
    private static class Stopped extends RuntimeException {
        private final Result result;

        Stopped(Result result) {
            this.result = result;
        }
    }
    // #endregion transfer
}
