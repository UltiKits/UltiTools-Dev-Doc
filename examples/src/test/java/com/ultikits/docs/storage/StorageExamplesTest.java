package com.ultikits.docs.storage;

import com.ultikits.docs.data.AuditEntry;
import com.ultikits.docs.shared.DuplicateServerCheck;
import com.ultikits.docs.shared.PendingReward;
import com.ultikits.docs.shared.RewardClaims;
import com.ultikits.docs.shared.ServerMark;
import com.ultikits.ultitools.entities.ModifyResult;
import com.ultikits.ultitools.interfaces.DataOperator;
import com.ultikits.ultitools.testkit.doubles.TestDatabase;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs the storage examples of the guide on a real SQLite database. JSON and MySQL are not covered. */
class StorageExamplesTest {
    private final UUID alex = UUID.randomUUID();
    private final UUID robin = UUID.randomUUID();
    private final TestDatabase database = new TestDatabase();

    @AfterEach
    void close() {
        database.close();
    }

    private AccountService accounts(long alexCents, long robinCents) throws Exception {
        var operator = database.operator(Account.class);
        var service = new AccountService(operator);
        service.open(alex, "Alex");
        service.open(robin, "Robin");
        operator.update("balance_cents", alexCents, alex.toString());
        operator.update("balance_cents", robinCents, robin.toString());
        return service;
    }

    private long balance(UUID player) {
        return database.operator(Account.class).getById(player.toString()).getBalanceCents();
    }

    /** Runs the action on several threads at once and returns the results. */
    private static <R> List<R> together(int threads, Callable<R> action) throws Exception {
        try (var pool = Executors.newFixedThreadPool(threads)) {
            List<R> results = new ArrayList<>();
            for (Future<R> future : pool.invokeAll(java.util.Collections.nCopies(threads, action))) {
                results.add(future.get());
            }
            return results;
        }
    }

    @Test
    void notesAreStoredFoundEditedAndRemoved() {
        var notes = new PlayerNoteStore(database.operator(PlayerNote.class));
        String id = notes.add(alex, "buy bread");
        notes.add(robin, "other");

        notes.edit(id, "buy two loaves");
        assertEquals(List.of("buy two loaves"), notes.notesOf(alex).stream().map(PlayerNote::getText).toList());

        notes.remove(id);
        assertTrue(notes.notesOf(alex).isEmpty());
        assertEquals(1, notes.notesOf(robin).size());
    }

    @Test
    void openingAnAccountTwiceKeepsTheFirstRow() throws Exception {
        var service = accounts(500, 0);
        assertEquals(500, service.open(alex, "Someone").getBalanceCents());
        assertEquals("Alex", service.find(alex).orElseThrow().getPlayerName());
        assertTrue(service.find(UUID.randomUUID()).isEmpty());

        service.rename(alex, "Alexis");
        assertEquals("Alexis", service.find(alex).orElseThrow().getPlayerName());
        assertEquals(500, balance(alex));
    }

    @Test
    void payingNeverOverdrawsTheAccount() throws Exception {
        var service = accounts(1000, 0);
        assertEquals(ModifyResult.WRITTEN, service.pay(alex, 700));
        assertEquals(ModifyResult.UNCHANGED, service.pay(alex, 700));
        assertEquals(300, balance(alex));
        assertEquals(ModifyResult.MISSING, service.pay(UUID.randomUUID(), 1));
        assertThrows(IllegalArgumentException.class, () -> service.pay(alex, -700));
    }

    @Test
    void simultaneousPaymentsAreAllCounted() throws Exception {
        var service = accounts(1000, 0);
        long written = together(6, () -> service.pay(alex, 300)).stream().filter(ModifyResult.WRITTEN::equals).count();
        assertTrue(written <= 3, "paid " + written + " times");
        assertEquals(1000 - 300 * written, balance(alex));
    }

    @Test
    void aTransferMovesTheMoneyOrChangesNothing() throws Exception {
        accounts(1000, 50);
        var transfers = new TransferService(database.operator(Account.class));

        assertEquals(TransferService.Result.DONE, transfers.transfer(alex, robin, 600));
        assertEquals(List.of(400L, 650L), List.of(balance(alex), balance(robin)));

        assertEquals(TransferService.Result.NOT_ENOUGH_MONEY, transfers.transfer(alex, robin, 401));
        // The receiver is missing, so the payment that was already written is rolled back.
        assertEquals(TransferService.Result.NO_ACCOUNT, transfers.transfer(alex, UUID.randomUUID(), 100));
        assertEquals(List.of(400L, 650L), List.of(balance(alex), balance(robin)));

        assertThrows(IllegalArgumentException.class, () -> transfers.transfer(alex, robin, -5));
        assertThrows(IllegalArgumentException.class, () -> transfers.transfer(alex, alex, 5));
    }

    @Test
    void failureAfterBothWritesRollsBackBothBalances() throws Exception {
        accounts(1000, 50);
        var operator = database.operator(Account.class);
        var failure = new IllegalStateException("Failure after credit");
        // Forward every call to SQLite, then interrupt the transfer before it can commit.
        @SuppressWarnings("unchecked")
        var interrupted = (DataOperator<Account>) Proxy.newProxyInstance(
                DataOperator.class.getClassLoader(), new Class<?>[]{DataOperator.class},
                (proxy, method, args) -> {
                    Object result;
                    try {
                        result = method.invoke(operator, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                    if (result == ModifyResult.WRITTEN && robin.toString().equals(args[0])) {
                        assertEquals(List.of(400L, 650L), List.of(balance(alex), balance(robin)));
                        throw failure;
                    }
                    return result;
                });

        var transfers = new TransferService(interrupted);
        assertEquals(failure, assertThrows(IllegalStateException.class, () -> transfers.transfer(alex, robin, 600)));
        assertEquals(List.of(1000L, 50L), List.of(balance(alex), balance(robin)));
    }

    @Test
    void simultaneousTransfersKeepTheTotal() throws Exception {
        accounts(1000, 0);
        var transfers = new TransferService(database.operator(Account.class));
        long done = together(6, () -> transfers.transfer(alex, robin, 300)).stream()
                .filter(TransferService.Result.DONE::equals).count();
        assertEquals(3, done);
        assertEquals(List.of(100L, 900L), List.of(balance(alex), balance(robin)));
    }

    @Test
    void interestIsAddedToEveryAccount() throws Exception {
        var service = accounts(1000, 19);
        assertEquals(List.of(), service.addInterest(5));
        assertEquals(List.of(1050L, 19L), List.of(balance(alex), balance(robin)));
    }

    @Test
    void oneOfManyPlayersClaimsTheCode() throws Exception {
        var operator = database.operator(GiftCode.class);
        GiftCode code = new GiftCode();
        code.setId("new-year");
        operator.insert(code);
        var codes = new GiftCodes(operator);

        long claimed = together(6, () -> codes.claim("new-year", UUID.randomUUID())).stream().filter(won -> won).count();
        assertEquals(1, claimed);
        assertNotNull(operator.getById("new-year").getClaimedBy());
        assertFalse(codes.claim("unknown", alex));
    }

    private PlayerHome home(UUID player, String name, String world, int level) {
        PlayerHome home = new PlayerHome();
        home.setPlayerId(player.toString());
        home.setName(name);
        home.setWorld(world);
        home.setLevel(level);
        return home;
    }

    @Test
    void homesAreUniqueSearchedPagedAndDeleted() throws Exception {
        var homes = new PlayerHomes(database.operator(PlayerHome.class));
        assertTrue(homes.add(home(alex, "base", "world", 1)));
        assertFalse(homes.add(home(alex, "base", "nether", 9)));
        assertTrue(homes.add(home(robin, "base", "nether", 2)));
        assertTrue(homes.add(home(alex, "sand_base", "world", 3)));
        assertTrue(homes.add(home(alex, "sandXbase", "world", 2)));

        assertEquals("world", homes.find(alex, "base").getWorld());
        assertNull(homes.find(alex, "none"));
        assertEquals(List.of("sand_base", "sandXbase"),
                homes.page(alex, 1, 2).stream().map(PlayerHome::getName).toList());
        assertEquals(List.of("base"), homes.page(alex, 2, 2).stream().map(PlayerHome::getName).toList());
        assertEquals(3, homes.count(alex));
        // The underscore is an ordinary character here.
        assertEquals(List.of("sand_base"), homes.search("world", "d_b").stream().map(PlayerHome::getName).toList());

        assertEquals(3, homes.deleteWorld("world"));
        assertEquals(0, homes.count(alex));
        assertEquals(1, homes.count(robin));
    }

    @Test
    void theAuditLogRecordsWhoDidIt() {
        var operator = database.operator(AuditEntry.class);
        new AuditLog(operator).record(alex, "ban", "spam");
        AuditEntry later = AuditEntry.builder().action("restart").build();
        operator.insert(later);

        AuditEntry ban = operator.query().where("action").eq("ban").first();
        assertEquals(alex, ban.getCreatedBy());
        assertNotNull(ban.getCreatedAt());
        assertNull(operator.getById(later.getId()).getCreatedBy());
    }

    @Test
    void renamedFieldsAndConstantsStillReadOldRows() throws Exception {
        var old = database.operator(OldShop.class);
        OldShop stored = new OldShop();
        stored.setId("corner");
        stored.setState(OldShop.State.SHUT);
        stored.setTrades(7);
        old.insert(stored);

        var shops = database.operator(Shop.class);
        Shop shop = shops.getById("corner");
        assertEquals(Shop.State.CLOSED, shop.getState());
        assertEquals(7, shop.getTradeCount());
    }

    @Test
    void oneServerDeliversAReward() throws Exception {
        var operator = database.operator(PendingReward.class);
        PendingReward reward = new PendingReward();
        reward.setId("r1");
        operator.insert(reward);
        var first = new RewardClaims(operator, "server-a");
        var second = new RewardClaims(operator, "server-b");
        var delivered = new AtomicInteger();

        assertTrue(first.deliver("r1", delivered::incrementAndGet));
        assertFalse(second.deliver("r1", delivered::incrementAndGet));
        assertEquals(1, delivered.get());

        PendingReward broken = new PendingReward();
        broken.setId("r2");
        operator.insert(broken);
        assertThrows(IllegalStateException.class, () -> first.deliver("r2", () -> {
            throw new IllegalStateException("crash");
        }));
        assertEquals(List.of("r2"), first.unfinished().stream().map(PendingReward::getId).toList());
    }

    @Test
    void theServerThatStartedFirstNoticesACopy() {
        var marks = database.operator(ServerMark.class);
        var original = new DuplicateServerCheck(marks, "same-id");
        original.start();
        assertFalse(original.replaced());
        var copy = new DuplicateServerCheck(marks, "same-id");
        copy.start();
        assertTrue(original.replaced());
        assertFalse(copy.replaced());
    }
}
