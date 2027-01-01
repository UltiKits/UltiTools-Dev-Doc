package com.ultikits.docs.transactions;

import com.ultikits.docs.storage.Account;
import com.ultikits.docs.storage.AccountService;
import com.ultikits.ultitools.entities.ModifyResult;
import com.ultikits.ultitools.testkit.doubles.TestDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Runs the transaction examples of the guide on SQLite. JSON and MySQL are not covered. */
class TransactionsTest {
    private final UUID alex = UUID.randomUUID();
    private final UUID robin = UUID.randomUUID();
    private final TestDatabase database = new TestDatabase();

    @AfterEach
    void close() {
        database.close();
    }

    private void openAccount(long cents) throws Exception {
        new AccountService(database.operator(Account.class)).open(alex, "Alex");
        database.operator(Account.class).update("balance_cents", cents, alex.toString());
    }

    private long balance() {
        return database.operator(Account.class).getById(alex.toString()).getBalanceCents();
    }

    @Test
    void friendshipsAreStoredInBothDirectionsOnce() {
        var list = new FriendList(database.operator(Friend.class));
        list.befriend(alex, robin);
        list.befriend(alex, robin);
        assertEquals(1, list.of(alex).size());
        assertEquals(1, list.of(robin).size());
    }

    @Test
    void anImportWithADuplicateStoresNothing() {
        var list = new FriendList(database.operator(Friend.class));
        UUID third = UUID.randomUUID();
        list.importAll(alex, List.of(robin));
        assertThrows(RuntimeException.class, () -> list.importAll(alex, List.of(third, robin)));
        assertEquals(1, list.of(alex).size());
    }

    @Test
    void simultaneousPurchasesNeverSpendMoreThanThereIs() throws Exception {
        openAccount(100);
        var purchases = database.operator(Purchase.class);
        var service = new PurchaseService(database.operator(Account.class), purchases);
        try (var pool = Executors.newFixedThreadPool(8)) {
            for (var result : pool.invokeAll(Collections.nCopies(8, () -> service.buy(alex, "bread", 30)))) {
                result.get();
            }
        }
        assertEquals(10, balance());
        assertEquals(3, purchases.getAll().size());
        assertEquals(ModifyResult.UNCHANGED, service.buy(alex, "bread", 30));
        assertEquals(ModifyResult.MISSING, service.buy(robin, "bread", 30));
    }

    @Test
    void repeatingADepositAddsTheMoneyOnce() throws Exception {
        openAccount(0);
        var deposits = database.operator(Deposit.class);
        var service = new DepositService(database.operator(Account.class), deposits);
        service.deposit("vote-1", alex, 50);
        service.deposit("vote-1", alex, 50);
        assertEquals(50, balance());

        assertThrows(IllegalStateException.class, () -> service.deposit("vote-2", robin, 50));
        assertEquals(1, deposits.getAll().size());
    }
}
