# Unit tests

A unit test does not start UltiTools. You create the object under test yourself, which makes it the fastest kind. The test kit has stand-ins for the database, the economy plugin, the language files and the scheduler. Modules and external plugins use them in the same way, from 7.10 on. See [Testing](./testing#dependencies) for the dependencies.

A service that receives what it needs in its constructor can be tested like this:

<<< @/../examples/src/test/java/com/example/units/NoteStoreTest.java#database{java}

| Stand-in <Badge type="info" text="7.10+" /> | What it is | What it cannot show |
|---|---|---|
| `TestDatabase` | The framework's own SQLite storage in a temporary file, deleted by `close()` | How JSON and MySQL behave |
| `TestEconomy` | A Vault economy with balances in memory | How a particular economy plugin rounds |
| `TestMessages` | The real language files of your project | Text the server owner changed, and UltiTools' own messages |
| `TestScheduler` | The framework's own scheduler; the test moves its time | Problems when several asynchronous tasks run at once |

Injection, `@Transactional`, `@Scheduled`, commands and events need a running UltiTools. Use [in-process tests](./testing-in-process) for them.

## Payments {#payments}

If your code receives Vault's `Economy`, pass a `TestEconomy`. If it uses `EconomyUtils`, install the stand-in on a simulated server first:

```java
@Test
void buysAHome() {
    var server = MockBukkit.mock();
    try (var database = new TestDatabase(); var texts = TestMessages.of(MyModule.class)) {
        var economy = new TestEconomy().install(server);
        var player = server.addPlayer();
        economy.setBalance(player, 100);
        var homes = new HomeService(database.operator(Home.class), texts.messages());

        assertTrue(homes.buy(player, "base"));

        assertEquals(75, economy.balanceOf(player));
        assertEquals(1, database.operator(Home.class).getAll().size());
    } finally {
        MockBukkit.unmock();
    }
}
```

`TestEconomy` needs the Vault API, which the test kit does not bring. Add the repository `https://jitpack.io` and the dependency `com.github.MilkBowl:VaultAPI:1.7.1` with scope `provided` or `test`.

`rule` refuses some of the payments. Here the seller cannot receive money, so you can check that the buyer gets a refund:

```java
economy.rule((operation, player, amount) ->
        operation == Operation.DEPOSIT && player.equals(seller.getUniqueId()) ? "Account frozen" : null);
```

Some economy plugins return `null` when they format an amount. Use `economy.format(amount -> null)` to act like them.

## Scheduled tasks {#scheduled-tasks}

In `start()`, `Reminder` uses an injected `Scheduler` to run a reminder after five minutes:

<<< @/../examples/src/test/java/com/example/units/ReminderTest.java#reminder{java}

- Nothing runs until the time moves, not even an asynchronous task. `advanceTicks(0)` runs asynchronous tasks without a delay.
- `removeEntity(player)` ends the tasks of this player, as when they quit. `unload()` ends all tasks, as when the module unloads.
- An asynchronous task must not wait for a task that runs later, as `global().supply(…).join()` does. It fails after ten seconds.
- An asynchronous task that keeps submitting itself needs a delay. Without one, `advance` never returns.

## Language files {#message-files}

This test checks that your language files match. It needs no server:

<<< @/../examples/src/test/java/com/example/units/LanguageFilesTest.java#catalogue{java}

For an external plugin, pass its `JavaPlugin` main class.

| Check | Fails when |
|---|---|
| `requireLocales` | A language file you named is missing. Always call it: with a single file, the next two checks always pass |
| `sameKeysInEveryLocale` | A language lacks a key. `zh_TW` may leave out keys that `zh` has |
| `sameArgumentsInEveryLocale` | The arguments of the same message have different names |
| `everyValueParses` | There is an old color code such as `§a`, a tag with an invalid value, or an invalid argument format |

- To show angle brackets in a message, write `\<name>`. Otherwise they are read as an argument. A command in a `click` tag is different: write `/msg <player>` there without a backslash.
- A key that your code uses but no language file has is not found here.
