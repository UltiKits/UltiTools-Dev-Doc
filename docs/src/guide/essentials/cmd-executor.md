# Command Executor

This page describes command behavior as of v7.0.0. For the old Bukkit wrappers, see the [archived 6.5.0 guide](/v6.5.0/guide/essentials/cmd-executor.html).

## Basic usage

Extend `BaseCommandExecutor`, declare the command with `@CmdExecutor`, and implement `handleHelp(CommandSender)`. As of v7.10.0 you can leave `handleHelp` out and let the framework [generate the help](#generated-help). A `@CmdMapping` method receives arguments already converted to the declared types; it does not implement Bukkit's `onCommand`.

As of v7.5.0, scanning a class annotated with `@CmdExecutor` that neither extends `BaseCommandExecutor` nor implements `BrigadierCommand` logs a `WARNING` naming the class and the owning module or connected external plugin. The class still registers as a bean, not as a command. Extend `BaseCommandExecutor` to use annotation-driven commands.

As of v7.6.0, the warning also applies to a class using an annotation that carries `@CmdExecutor`. The annotation declaration itself does not warn.

<<< @/../examples/src/main/java/com/ultikits/docs/command/ExampleCommand.java

For example, the following mapping inside a `@CmdExecutor(alias = {"point"})` class implements `/point add <name>`. The method-level target ensures that the `Player` parameter is available even if the class allows non-player senders:

```java
@CmdTarget(CmdTarget.CmdTargetType.PLAYER)
@CmdMapping(format = "add <name>", permission = "point.add")
public void addPoint(@CmdSender Player player, @CmdParam("name") String name) {
    player.sendMessage("Point: " + name);
}
```

### Annotation reference

| Annotation | Attributes and defaults |
|---|---|
| `@CmdExecutor` (class) | `alias` is required and must contain at least one label. The first is the primary label; the rest are aliases. `permission` and `description` default to `""`; `requireOp` and `manualRegister` default to `false`. |
| `@CmdMapping` (method) | `format` is required; `""` maps the bare root. `permission` defaults to `""` and `requireOp` to `false`. `description` (v7.10.0+) defaults to `""`; see [Generated help](#generated-help). |
| `@CmdParam` (parameter) | `value` is the required argument name in `format`. `suggest` defaults to `""`. |
| `@CmdSender` (parameter) | No attributes. Injects the sender if its type matches, otherwise `null`. An unannotated `CommandSender` subtype can also receive the sender; parameter type alone does not limit who can invoke the method. |
| `@CmdTarget` (class or method) | Required `value`: `PLAYER`, `CONSOLE` (any non-player sender), or `BOTH`. If absent at class level, the effective default is `BOTH`; a method without its own restriction uses the class target. |
| `@CmdSuggest` | Required `value` array of provider classes. Put it on the executor class: the completion lookup reads it there, not on the mapped method. |
| `@CmdCD` (class or method) | `value` defaults to `0` seconds, `key` to `""`, `config` to `AbstractConfigEntity.class`. |
| `@UsageLimit` (class or method) | Required `value`: `SENDER`, `ALL`, or `NONE`. `ContainConsole` defaults to `true`. |
| `@CmdConfirm` (method, v7.10.0+) | `seconds` defaults to `30` (1 to 43200) and `message` to `""`. See [Confirmation](#confirmation). |
| `@RunAsync` (method) | No attributes. |
| `@AsyncCommand` (method) | `showProcessing = true`, `processingMessageKey = ""`, `timeout = 30` seconds by default. |

## Command engine

### Registration and ownership

The framework compiles literal and typed argument nodes from the annotations and hands the tree to Paper during `LifecycleEvents.COMMANDS`. It does not create `PluginCommand` by reflection or edit Bukkit's private command map.

- A module's scanned executor beans register automatically unless the module disables [auto-registration](/guide/advanced/auto-register) with `@UltiToolsModule(cmdExecutor = false)` or the executor sets `manualRegister = true`. For a manually managed executor, keep it in the module container and use `getCommandManager().register(this, ExampleCommand.class)` in the module's `registerSelf()`; set `manualRegister = true` on that executor. The manager retrieves the bean from the container. An executor without `@CmdExecutor` is not registered.
- For an [external Paper plugin](/guide/advanced/external-plugin-api), call `UltiToolsAPI.connect(this)` in `JavaPlugin.onEnable()`, with the dependency declared so UltiTools is already enabled. The connection registers eligible beans for the same Paper event, including the initial event in normal startup. These annotation commands do not need a `commands:` entry in the external plugin's `plugin.yml`. See [command registration](/guide/advanced/external-plugin-api#command-registration) for the measured routing when the plugin also declares a same-named Bukkit command. The manual registration method is for modules only.
- Either owner can supply a container bean implementing `com.ultikits.ultitools.command.BrigadierCommand`. Implement `node()` to return a `LiteralCommandNode<CommandSourceStack>`; it is called once per registration. `aliases()` and nullable `description()` are optional. Beans are deduplicated by identity. Supply your own access checks and completion: handwritten trees do not receive annotation validators, cooldowns or `@CmdParam` completion. As of v7.13.0, they can [refuse with a reason](#refusals). Redirect targets outside the supplied tree are not controlled by unload and do not rebind with a replacement; use the next commands event or restart to refresh them.

For a module, the `description` of `@CmdExecutor` can be a path that resolves through its message catalogue at registration; otherwise it is used as written. The `@CmdExecutor` description of an external executor is always used as written. The [external plugin message API](/guide/advanced/external-plugin-api) does not make that description or automatic completion hints resolve through an external catalogue. The `description` of `@CmdMapping` (as of v7.10.0) is different: it is a message key for modules and external plugins alike. See [Generated help](#generated-help).

### Registration after start-up

Paper has already received the tree shape after the initial commands event. Unregistering the owner hides its tree and blocks execution. A genuinely registered replacement with the same signature can rebind the existing shape. A new root or a replacement with a different signature waits for `/minecraft:reload` or a restart.

As of v7.7.2, after a module or plugin reconnects, handwritten commands with changed argument settings or custom parsers wait for the next Paper commands event. Even if you reuse a parser instance, register it again on reconnect. Use `/minecraft:reload` or restart to activate the new tree; `/ul reload` does not register command trees.

As of v7.1.0, the command declaration diagnostics on this page have three lines: `What happened:` describes the event, `How to fix:` gives the advice for that code, and `Where to read:` points to its documentation in the UltiTools-API JAR. The late-registration warning below is shown in full; subsequent examples show only the first line.

```text
[ULTI-4020] What happened: Command /<label> from <owner> (<executor class>) was registered after start-up and will stay inactive until the next Paper command lifecycle.
How to fix: Register the command during module startup or, for an external plugin, call UltiToolsAPI.connect(this) during onEnable(), before Paper builds its initial command tree. To activate a late binding, run /minecraft:reload or restart the server.
Where to read: META-INF/ultitools-docs/errors/ULTI-4020.md in the UltiTools-API JAR
```

As of v7.10.0, label conflicts between UltiTools commands are handled as follows:

- **The root label is taken.** The framework logs a `SEVERE` message and rejects only that command, not the owner's other commands. This also applies to two command classes of one module or plugin that share a root; before v7.10.0 the later class replaced the earlier one without a message. The first command registered keeps the root: classes a module registers in `registerSelf()` come first, then scanned annotation executors in bean-name order, then `BrigadierCommand` beans in bean-name order. To put many subcommands under one root, declare their `@CmdMapping` methods in one executor class.
- **Only an alias is taken.** The framework drops that alias, logs a `WARNING` and registers the rest of the command. Before v7.10.0, an alias used by another owner rejected the whole command. Whichever command registers first keeps the alias, so it can depend on load order. If the owner of the alias is unloaded while the server runs, a restart gives the alias to the other command; `/minecraft:reload` does not. Within one module or plugin, a root label wins over an alias.

If the Paper registrar does not register a requested label, the framework also logs a `WARNING`:

```text
[ULTI-4017] What happened: Command /<label> from <owner> (<executor class>) conflicts with <previous owner> (<previous class>); rejected.
[ULTI-4017] What happened: Alias /<alias> of /<label> from <owner> (<executor class>) is already used by <holding owner> (<holding class>); the alias was dropped and /<label> still works.
[ULTI-4019] What happened: Command label /<label> from <owner> (<executor class>) was not registered by Paper (label occupied).
```

As of v7.10.0, two `INFO` messages explain why a command is missing or behaves differently:

- After start-up, one line names the scanned executors with `manualRegister = true` that nobody registered.
- When a root or alias has the same name as a vanilla command, one line names the command that replaces it. The vanilla command stays available with the `minecraft:` prefix, such as `/minecraft:clear`.

`/minecraft:reload` reloads data packs and fires another commands event. `/ul reload` does not recreate executors, rebind trees, or apply changes to conditional command registration; those changes require a restart. The framework does not trigger a data-pack reload automatically. Installing or updating a module JAR still requires a restart: Paper retains argument-type instances, including those holding a custom parser. Bukkit's plugin `/reload` and hot reload are not supported.

### Command names from a configuration file {#runtime-labels}

Suppose the server owner lists menus in a file and each menu should open with a command. Use one fixed command with an argument, such as `/menu open <name>`, and complete the argument from the list. A new entry works as soon as the configuration is reloaded, players see it in completion, and an entry named `stop` cannot replace a server command. Modules and connected external plugins can both use this executor:

<<< @/../examples/src/main/java/com/ultikits/docs/menus/MenuCommand.java

`MenuService#names()` returns the list from the configuration object on every call.

#### Labels of their own

If each entry must have its own label, such as `/shop`, a label that is new since the last commands event needs `/minecraft:reload` or a restart. The framework does not run `/minecraft:reload` itself, because it reloads every data pack of the server. The example keeps one bean per label. Use lower-case labels without spaces, and note that a label can replace a server command of the same name.

Skip the labels and aliases of your own commands, as the example does with `menu`. Up to v7.9.0 a bean with the label `menu` replaces the `/menu` command, no message names the conflict, and removing the entry does not bring the command back until a restart. As of v7.10.0 the command that was registered first keeps its main label. Here that is `/menu`, and the bean is refused with an `ULTI-4017` error that names both classes. An alias is not protected: the bean takes it over in every version, as of v7.10.0 with a warning.

<<< @/../examples/src/main/java/com/ultikits/docs/menus/MenuLabel.java

<<< @/../examples/src/main/java/com/ultikits/docs/menus/MenuModule.java

| Change in the file, then `/ul reload <module>` | Result |
|---|---|
| Entry added | `/menu open <name>` works at once. `/<name>` stays unknown until `/minecraft:reload` or a restart. |
| Entry removed | `/<name>` is refused at once, because `requires` reads the current list. The label itself stays taken: a server command that it replaced comes back only after a restart. |
| Removed entry added again before a restart | `/<name>` works again at once. |

`ReloadReport#partial` puts the reminder into the reply of `/ul reload <module>`, so the person who ran it sees it. Only the reload that first adds a label shows it. The console gets an `ULTI-4020` warning for each waiting label on every reload.

The other public methods of `getCommandManager()` have limits you should know before using them for this:

- `unregisterAll(this)` hides all commands of the module. There is no method that removes one label. A following `registerAll(this)` restores the commands whose form did not change.
- `register(this, type, permission, description, aliases...)` accepts labels known only at run time. The aliases are part of the command's form: adding one to a running command disables the whole command, its old labels included, until the next commands event.

An external plugin cannot register further commands on an existing connection. For labels of its own, it can use Paper's API directly. Paper runs this handler at startup and again on every `/minecraft:reload`, so it always reads the current list. Skip the labels of your own commands here too:

```java
// in onEnable()
getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
    for (String label : menuNames()) {
        event.registrar().register(Commands.literal(label)
                .requires(source -> source.getSender() instanceof Player && menuNames().contains(label))
                .executes(context -> {
                    openMenu((Player) context.getSource().getSender(), label);
                    return Command.SINGLE_SUCCESS;
                })
                .build());
    }
});
```

### Rejected formats {#rejected-formats}

Compilation refuses duplicate normalized paths (including duplicate formats in the same class), competing parameter names or types under one parent, a literal and argument with the same node name, unmatched `@CmdParam` names or placeholders, unsupported types, and non-terminal or invalid `<name...>` arguments. A literal and an argument with different node names may share a parent, except at the position of an [optional parameter](#optional-last-parameter). A subclass may replace an inherited mapping. A mapping cannot occupy the same executable path as an omitted greedy tail.

A format that uses the name of a required parameter more than once, such as `swap <key> <count> <key>`, is not refused, but the method receives only the last value. `transfer <player> <amount> <player>` therefore acts on the second player only. As of v7.13.1, registration logs one warning for each repeated name, with the module or external plugin, the method and the format. Give each placeholder its own name and its own `@CmdParam`. Also as of v7.13.1, the name of the later parameter ends with an underscore in the command tree that players receive, such as `<key_>`, and typing such a command no longer closes the player's game. `minecraft:help` and the client use that name wherever they show it.

A compilation failure rolls back only the failing module or external plugin connection. The framework logs the failure at `SEVERE`. The code depends on the cause, and `How to fix:` gives the advice for that code. In the first line, as of v7.1.0, it names the owner whose commands were unregistered:

```text
[ULTI-<code>] What happened: Cannot register command for <owner>; every command of <owner> was unregistered: <detail>
```

For a rejected format, `<detail>` is `<class>#<method> [<format>]: <reason>`. For `ULTI-4016`, parameters with different names give the reason `competing parameter '<name>' with '<sibling>' in <sibling method>`. As of v7.1.0, if the names match but the types or the greedy form differ, the reason shows both types, for example `competing parameter 'n' (java.lang.String) with 'n' (int) in count`. A greedy parameter has `, greedy` after its type. Other format errors include `duplicate path with <other method>` and `greedy parameter must be last: <part>`.

As of v7.1.0, a compilation failure that carries no specific diagnostic code uses `ULTI-4022` (`Command registration failed`). The framework's own compilation checks always report a specific code, so ordinary command declarations do not reach this fallback. The exception, as of v7.10.0, is an invalid [`@CmdConfirm`](#confirmation): it uses `ULTI-4022`, and `<detail>` is `<class>#<method> [<format>]: <reason>`. Other exceptions thrown while a hand-written tree is built are not reported this way. For a hand-written tree, `<detail>` is `executor <class>: <cause message>`, and the thrown registration exception keeps the original exception as its cause. The advice is:

`How to fix: Fix the command tree that the named executor declares, using the cause below; every command of this owner has been unregistered.`

## Arguments

Separate format parts with whitespace. Literal parts are case-insensitive, including after an argument, and have priority over arguments at the same position. The framework can retry the dispatch once using canonical literals; it does not lowercase argument values. For example, `/trade ACCEPT` matches `accept` beside `<name>`, while `/trade "Accept"` passes `Accept` to a `String` argument.

| Java type | Input and value |
|---|---|
| `String` | One whitespace-delimited token, including non-ASCII text; double quotes group a value such as `"a b"`. An unterminated quote does not parse. |
| `int`, `long`, `float`, `double`, `boolean` and their boxed types | Brigadier's corresponding argument types. Boolean accepts only `true` and `false`. |
| `short`, `byte` and their boxed types | Integer argument constrained to the Java type's range. |
| `Player` | Paper player selector resolved for the source. A missing player is refused. |
| `OfflinePlayer` | Online or cached name for synchronous mappings. Async mappings can look up profiles. |
| `World`, `GameMode`, `UUID`, `Enchantment` | Paper world, game-mode, UUID and enchantment registry arguments. See [Worlds by name](#worlds-by-name) for names instead of keys. |
| `Material` | Lowercase resource key such as `minecraft:diamond`. |
| `Location` | Paper fine position `x y z` in the source's world, including relative coordinates. |
| `Duration` | As of v7.10.0, a length of time such as `1d12h30m`; see [Lengths of time](#lengths-of-time). |
| Other types with a `TypeParser` | One token, optionally double-quoted, parsed by that parser. |
| Other enum types, as of v7.10.0 | One constant name, ignoring case. See [Enum parameters](#enum-parameters). |

Use `<name...>` only at the end, for `String` (the remaining text) or an array (`String[]` splits on whitespace; other arrays parse each element using its type mapping). Omission supplies `""` or an empty array. A plain `<name>` cannot represent an array.

To put a literal or another argument after free text, use a plain `String` argument such as `<reason> silent` in a `/ban` command. The sender then quotes a reason with spaces: `/ban "too many alts" silent`.

### Optional last parameter

As of v7.10.0, in modules and connected external plugins, `[name]` at the end of a format marks an optional parameter. One method handles both inputs and receives `null` when the parameter is omitted:

```java
@CmdMapping(format = "deposit <amount> [currency]")
public void deposit(@CmdSender Player player, @CmdParam("amount") double amount,
                    @CmdParam("currency") String currency) {
    String name = currency == null ? "coins" : currency;
    player.sendMessage(amount + " " + name);
}
```

Validators, cooldowns, usage limits and permissions apply to both inputs as one mapping. Usage replies show the declared format, `/<label> deposit <amount> [currency]`.

The command is refused at registration in these cases:

- The optional parameter is not last, so a format has at most one, or its type is primitive. Use `Integer` instead of `int`. Both report `ULTI-4012`.
- Its name already appears earlier in the format, as in `<amount> [amount]` (`ULTI-4012`).
- It is written as `[name...]`, which also reports `ULTI-4012`. `<name...>` already accepts an empty tail.
- Another mapping claims the shorter path, such as `deposit <amount>` (`ULTI-4011`).
- Another mapping has a literal at the same position, such as `deposit <amount> all` (`ULTI-4016`). The input would be ambiguous.

An optional parameter can directly follow the label, as in `/balance [player]`. The help literal (`help` by default) keeps precedence there, so `/balance help` shows the help. A bracketed word without a matching `@CmdParam` remains a literal. UltiTools versions before 7.10.0 refuse this format with `ULTI-4012`.

### Worlds by name

A `World` parameter reads Paper's resource key, such as `minecraft:the_nether`. As of v7.10.0, set `byName = true` to accept the name players know:

```java
@CmdMapping(format = "visit <world>")
public void visit(@CmdSender Player player,
                  @CmdParam(value = "world", byName = true) World world) {
    player.teleportAsync(world.getSpawnLocation());
}
```

The argument accepts the name of a loaded world, ignoring case, or its key. A name wins over a key. Quote a name that contains whitespace. Default Tab completion lists the names of loaded worlds. For any other input the sender sees `World not found: <name>` in their own language and the method does not run.

Only loaded worlds match, so a command that acts on unloaded worlds still needs a `String`. `byName = true` works on a single `World` parameter only; any other type, including `World[]`, is refused at registration with `ULTI-4015`. UltiTools versions before 7.10.0 ignore the option and read a resource key.

### Offline player names

As of v7.8.0, synchronous commands in modules and connected external plugins check for an exact online name, then consult Paper's profile cache. If any name in an `OfflinePlayer` or `OfflinePlayer[]` argument misses both checks, the sender sees `Player not found: <name>` and the entire invocation stops. Default Tab completion suggests online names without looking up profiles, including earlier elements of an array.

In v7.7.4 an uncached name could block the main thread before the cooldown check, even on an async mapping. If your command needs uncached names, use `@RunAsync` or `@AsyncCommand` as of v7.8.0. The framework calls `Bukkit.getOfflinePlayer(name)` on a worker, finishes validation on the main thread and submits the body for asynchronous execution. Processing feedback and the timeout start at body submission. Schedule any world or entity access on the appropriate thread.

Even in online mode, Paper can return an offline UUID for an unknown name or a failed network request. The body then runs and the usual cooldown applies. Before transfers or bans, check `hasPlayedBefore()` for prior visits or verify the UUID in your own records. A null result or an exception from Bukkit skips the body, releases the lock and leaves no cooldown. Leaving, disabling the plugin or replacing the command discards pending results. Submitted bodies follow the usual unload rules.

Both online and cache checks match the full name case-insensitively. Paper saves up to 1,000 entries by default (`settings.user-cache-size` in `spigot.yml`), so even a previous visitor may miss the cache after restart. In offline mode (`online-mode=false`, no proxy forwarding), async lookups for an absent player derive the UUID from the exact input. A synchronous lookup of `alex` may find cached `Alex` while an async lookup returns a different UUID.

### Finding players by name in your own code {#finding-players}

`Bukkit.getOfflinePlayer(name)` can make the server thread wait for the network. As of v7.10.0, services, listeners and other code can use `PlayerLookup` (package `com.ultikits.ultitools.services`) instead. Modules get it by [constructor injection](../advanced/ioc-container). A connected external plugin can also call `UltiToolsAPI.getBeanRegistry(this).getBean(PlayerLookup.class)`.

```java
public void open(CommandSender sender, String name) {
    players.find(name).thenAcceptAsync(found -> {
        if (found.isEmpty()) {
            sender.sendMessage("Nobody has that name.");
            return;
        }
        showProfile(sender, found.get());
    }, scheduler.global());
}
```

- **Speed.** Online and cached names answer at once. Other names are looked up one at a time in the background, so limit how often one player can cause a lookup, for example with `@CmdCD`.
- **Threads.** Pass your own `scheduler.global()` as shown. The action then runs on the server thread, and never runs once your module or plugin is unloaded. A plain `thenAccept` may run on another thread.
- **Unknown names.** If the server or its proxy authenticates players, the result is empty in two cases: no account has the name, or the profile service cannot be reached. The server does not tell them apart. In offline mode every name that is not blank gives a player.
- **Failures.** The lookup fails if the server throws an error or UltiTools is shutting down. `thenAcceptAsync` then does not run your action and nothing is logged, so add `whenComplete` or `exceptionally` if the player should get a reply. A later version may also fail the lookup when the profile service cannot be reached, instead of returning an empty result.
- **Never joined.** A player who is found may never have joined your server. Check `hasPlayedBefore()` if that matters.

With the UUID you can send game mail. As of v7.10.0, [`GameMailService`](../advanced/sharing-services) has `sendMailTo` and `sendSystemMailTo`, which take the receiver's UUID and return a `MailResult`. Only `SENT` means the mail was stored, so give attached items back for any other result. A mail service that only knows names gets the mail only if the server's profile cache maps the receiver's name to that UUID. Otherwise the result is `UNKNOWN_RECEIVER`. The cache can be out of date: if the receiver was renamed after last joining, the mail still goes to the old name. If you write a mail service, override both methods to report your own reasons, such as `MAILBOX_FULL`.

### Lengths of time

As of v7.10.0, commands in modules and connected external plugins can declare a `java.time.Duration` parameter. A module that uses it must declare `api-version: 71000`; an external plugin needs UltiTools 7.10.0 or later on the server.

```java
@CmdMapping(format = "tempban <player> <time>")
public void tempban(@CmdSender CommandSender sender, @CmdParam("player") String player,
        @CmdParam("time") Duration time) {
    messages.send(sender, messages.key("ban.remaining"), Arg.duration("left", time));
}
```

The units are `w`, `d`, `h`, `m` (minutes) and `s`, in lower case. Use each unit at most once, largest first. These inputs are refused with an explanation in the sender's language, and the method does not run:

- a number without a unit, such as `30` or `1d12`;
- anything else, such as `1m1h`, `1.5h`, `-1h` or `1M`;
- a length above half of `Long.MAX_VALUE` milliseconds. `System.currentTimeMillis() + time.toMillis()` therefore cannot overflow.

Command arguments do not accept `ms`. As of v7.13.0, [configuration settings](./config-file#durations) use the same units and also accept `ms`.

`0s` is accepted, so check for zero if your command needs a positive length. There is no word for "permanent"; declare a separate mapping such as `tempban <player> permanent`. A `TypeParser` for `Duration` replaces this syntax: your own [parser component](#custom-type-parsers) for your commands only, a parser in `TypeParserRegistry` for every module and connected plugin. To show a length of time in a message, use [`Arg.duration`](./messages.md#arguments).

### Verbatim arguments

As of v7.4.0, `@CmdParam(value = "name", raw = true) String name` reads one whitespace-delimited token verbatim. For example, `"abc` keeps the opening quote and `a\b` keeps the backslash. Quotes no longer group spaces for that parameter; other parameters retain their own parsing rules.

The client treats a `raw` parameter without any following command nodes as greedy to avoid marking special characters red. The server still reads one token and rejects extra text. When a node has a continuation, the client treats it as a word and can offer further completions after a word it can parse. It may mark quotes, `@`, `!`, or backslashes red, but the vanilla client still submits the command and the server parses it verbatim.

This applies to both module and external-plugin commands. For a parameter backed by a `TypeParser`, the parser receives the original token and still controls how it is converted. Mappings that share a parameter node must agree on its parsing mode. The option has no effect on other types or on `<name...>` tails. It changes parsing, not logging or redaction.

As of v7.5.0, command registration logs a `WARNING` naming the owner, mapping method and parameter if `raw = true` is ignored. This includes numeric and boolean arguments, platform types such as `Player` and `GameMode`, and greedy `<name...>` arguments. Remove `raw = true` for those parameters; their parsing is unchanged.

Known limitation: A player's raw token can contain a no-break space (`U+00A0`). Paper's console dispatch (`normalizeSpace`) and the panel's remote-command normalizer (`canonicalCommandLine`) convert it to a regular separator before parsing, so the same input can split into two tokens when sent from the console or panel.

### Enum parameters

As of v7.10.0, modules and connected external plugins can declare a parameter of any enum type:

```java
@CmdMapping(format = "difficulty <level>")
public void difficulty(@CmdSender Player player, @CmdParam("level") Difficulty level) {
    player.getWorld().setDifficulty(level);
}
```

`/world difficulty HARD` and `/world difficulty hard` both pass `Difficulty.HARD`. Tab completion offers the constant names in lower case. Any other value is refused with the list of accepted values, at most 20 of them. `<levels...>` with `Difficulty[]` reads each value the same way.

The constant names become part of your command, so renaming a constant changes what players type. To leave out some constants, for example `World.Environment.CUSTOM`, or to use other names, add a [type parser](#custom-type-parsers) for the enum. `GameMode` and `Material` keep the mappings in the table above. In v7.9 and earlier, an enum parameter without a parser stopped the command from registering (`ULTI-4015`).

### Custom type parsers

As of v7.10.0, make the parser a component of your module or external plugin. The framework finds it, injects its dependencies, and uses it for your own annotation commands only:

```java
@Component
public class CurrencyParser implements TypeParser<Currency> {
    private final CurrencyService currencies;
    private final Messages messages;

    public CurrencyParser(CurrencyService currencies, Messages messages) {
        this.currencies = currencies;
        this.messages = messages;
    }

    @Override
    public Class<Currency> getPrimaryType() {
        return Currency.class;
    }

    @Override
    public List<Class<?>> getSupportedTypes() {
        return List.of(Currency.class);
    }

    @Override
    public Currency parse(String value) {
        Currency currency = currencies.find(value);
        if (currency == null) {
            throw TypeParseException.localized(
                    messages.text("currency.not_found", Arg.string("name", value)));
        }
        return currency;
    }

    @Override
    public Collection<String> suggestions(CommandSender sender) {
        return currencies.ids();
    }
}
```

- `TypeParseException.localized` sends the text in the sender's language. An exception with a plain string shows that string to everyone.
- As of v7.10.1, if `parse` returns `null`, the sender receives `'<value>' is not a valid value.` in their language and the method does not run. In an array bound to `<name...>`, one refused element refuses the whole command. In earlier versions, a single value ended in an internal error and an array contained a `null` element.
- `suggestions` supplies Tab completion for every parameter of the type. `@CmdParam(suggest = ...)` and the executor's `suggest` hook take precedence. Return plain values: a value that contains a space or starts with a double quote is offered in quotes, as one argument. This also applies to a provider or `suggest` hook for a single `String`, an enum, a `World` read by name, or a type with a `TypeParser`, whether a component or registered.
- Two modules can each have a parser for the same Java type without affecting each other. If one module has several, the highest `getPriority()` wins, so give them different values.
- An external plugin's parser must be inside the scanned packages, like its other components.

::: warning Look up values in memory only
`parse` and `suggestions` run on the server thread, before cooldowns, usage limits and custom validators, and possibly more than once for one input. Do not query a database, read files or call a web service in them.
:::

As of v7.11.0, [the panel console](../advanced/panel-integration#command-completion) can also ask for suggestions. The sender then has the console's permissions and is not a `Player`, so check the type before you cast it.

To share a parser with the commands of every module and plugin, or on v7.9 and earlier, call `TypeParserRegistry.getInstance().register(new ColorParser())` before compiling commands that use it (for automatic module registration, `registerSelf()` runs first), and unregister it when your module or plugin stops. For the same declared type, your own parser component comes before the registry. A parser registered for the exact parameter type comes before your component for a supertype.

In both cases, use `@CmdParam("color") Color color` with a `<color>` placeholder. Use `<colors...>` with `Color[]` to parse a tail element by element; the tree does not call your `parseArray` override.

<<< @/../examples/src/main/java/com/ultikits/docs/command/ColorParser.java

The following parser accepts a range such as `1-100`; register it the same way before using a `<range>` placeholder with an `IntRange` parameter:

<<< @/../examples/src/main/java/com/ultikits/docs/command/RangeParser.java

## Tab completion

Brigadier supplies literal suggestions. For an argument node, the framework merges explicit providers (`@CmdParam(suggest = ...)`) from accessible mappings that use it. Only when none of those mappings supplies a provider does `protected List<String> suggest(CommandSender sender, String label, String[] args)` receive the typed label and arguments, including the partial token. Return `null` for the suggestions of the parameter type, a list to replace them, or an empty list for no candidates.

As of v7.7.3, if a Brigadier alias redirects directly to a command in a module or connected external plugin, player completion omits the leading command slash from the label. For `/short info ch`, the `label` passed to `suggest` is `short`. A named provider gets the same value from `TabCompletionContext.getCommandName()`. Accepting `choice` replaces only `ch`, leaving `/short info choice` in the input. Paper copies the command tree for aliases declared with `@CmdExecutor(alias = …)`, so their behavior is unchanged.

If the redirect alias itself starts with `/` and completion parses from the first character (for example, in the console or through `Command#tabComplete`), the hook loses one literal slash. For the alias `/short`, it receives `short`. The replacement range stays the same. Use an alias without a leading slash for these entry points.

- `@players` suggests online player names and `@worlds` suggests loaded world names.
- `@materials` suggests non-legacy material enum names. `@blocks` selects blocks and `@items` selects items. All three return uppercase names such as `STONE`. For a `Material` argument, use native suggestions for lowercase resource keys.
- Use `@boolean` for `true` and `false`. `@toggle` suggests `on`, `off`, `enable` and `disable`. Accept those as strings because a `boolean` argument rejects them.
- Register custom keys with `TabCompletionManager.getInstance().register(key, completer)` in a scanned bean’s `@PostConstruct`. Command validation runs after container refresh. Registering in a module’s `registerSelf()` or after an external plugin’s `connect(this)` returns is too late. An unknown key prevents loading or connection (`ULTI-4007`). `TabCompletionContext.getSender()` returns the requester; `getPlayer()` returns `null` for non-players.
- For a method provider, use its name in `suggest`. Return `List<String>` and use exactly one of `()`, `(String)`, `(Player)`, `(Player, String)`, `(Player, Command, String[])`, `(CommandSender)`, `(CommandSender, String)`, or `(CommandSender, Command, String[])`. `String` is the partial token, `Command` is looked up in the public command map by label, and `String[]` contains the arguments. Player-only providers are skipped for non-player requests. Unsupported parameter signatures are refused at load.
- Method lookup starts on the executor. Modules can share providers by listing module container beans in class-level `@CmdSuggest({PointSuggest.class})`. For external executors, keep method providers on the executor itself; the shared-provider bean lookup is module-only.
- As of v7.13.1, input that contains a control character gets no suggestions, and your suggestion code is not called. This also applies to hand-written Brigadier commands, but not to a redirect into another command tree.
- If no method matches, a module can use a [module message path](/guide/essentials/messages#module-annotation-text) as the hint; a missing or invalid path uses the literal value. For an external executor, this missing-method branch supplies no hint, even if the plugin has its own catalogue.

### Values that contain spaces

As of v7.10.0, return plain values from a provider or the `suggest` hook, for example `my shop`. When the parameter is a single `String`, an enum, a `World` read by name, or a type with a `TypeParser`, the framework adds the quotes: accepting the suggestion inserts `"my shop"`, and your method receives `my shop` as one argument. It also quotes a value that starts with a double quote, and escapes quotes and backslashes inside a quoted value. This applies to both modules and connected external plugins. In earlier versions the accepted value was split into two arguments.

- The player can type `my` or `"my` to find the value. Inside an open quote, your provider receives the text without the quote as one argument, for example `my sh`. If nothing matches, the framework calls the provider again with the same input as in earlier versions, split at whitespace with the quote kept. After `"my sh`, the current argument is then `sh`, and only `TabCompletionContext.getPartialArg()` holds the whole text.
- A value you already quoted, such as `"my shop"`, is offered as you wrote it. If you also filter such values yourself, they stop matching once the player types a space, so return plain values instead.
- Parameters with `raw = true`, `<name...>` parameters, other argument types and fixed hint text are not quoted. Use `<name...>` with `String` if a suggestion should fill the rest of the line.
- As of v7.10.1, an earlier quoted argument is one entry, without its quotes, in the `String[]` array your provider or hook receives. After `/warp share "my home" `, the array is `share`, `my home` and an empty string. In earlier versions it was `share`, `"my`, `home"` and an empty string, so remove code that joins the pieces or corrects the index. `raw = true` arguments keep their quotes, and `<name...>` text is still split at whitespace. The second call inside an open quote, described above, still splits all arguments at whitespace.
- Paper's console dispatch and the panel collapse repeated whitespace inside the quotes before the command is parsed.

## Access and feedback

Class and mapping permissions are both required when set; `requireOp = true` at either level also requires OP. Method `@CmdTarget` can repeat or narrow the class target, never widen it or switch between `PLAYER` and `CONSOLE`. This applies to inherited mappings too. If a scanned executor violates this rule, UltiTools rejects the entire executor class before registering it as a bean and logs one `SEVERE` message per violation. As of v7.1.0, its first line is `[ULTI-4018] What happened: Refused to register command class due to ambiguous @CmdTarget composition: <violation>`.

As of v7.7.0, the startup check and default execution validators also honor class-level `@CmdExecutor` and `@CmdTarget` declarations inherited from a superclass or supplied by a runtime-retained custom annotation. This applies to commands in both modules and connected external plugins. On a mapping method, declare `@CmdTarget` directly; a custom annotation on the method does not set its sender target.

<<< @/../examples/src/main/java/com/ultikits/docs/command/PlayerOnlyCommand.java

### Numbers in permissions {#permission-numbers}

As of v7.10.0, modules and external plugins can read a limit that a server owner grants as the last part of a permission, such as `home.max.5`:

```java
int homes = PermissionLimits.highest(player, "home.max").orElse(3);
```

`com.ultikits.ultitools.utils.PermissionLimits.highest` returns the highest granted number, or an empty `OptionalInt` if none is granted. A denied number is skipped. Operator status alone and `home.max.*` name no number, so check a separate permission for "no limit". Call it on the server thread.

Ask server owners to grant the number itself to a player or group, and do not declare numbered permissions in `plugin.yml`. With the server's own permissions, a declared `home.max.1` counts for every player its `default` covers, which is operators if it has none, so an operator would get 1 instead of your fallback. A child of a granted permission counts too. A permission plugin may leave both out: LuckPerms does, although `hasPermission` returns `true` for them.

### Visibility

Root requirements hide inaccessible commands, and mapping requirements hide exclusive paths; shared prefixes remain visible. The framework filters usage lines and parameter-provider calls without running stateful validators for completion. If a real suggesting argument shares a parent with a hidden literal, the server dispatcher may still merge that sibling literal into a completion response. Avoid that layout if the name must stay secret. Seeing a name does not grant execution access.

Through v7.2, typing an unavailable subcommand under a usable root followed the same reply path as an unknown one. As of v7.3.0, if the full input matches a branch blocked only by its `@CmdMapping` permission, the reply names the missing permission. The branch does not execute, nor does the input fall through to a competing catch-all argument. Unmatched input keeps the normal unknown-command or usage reply. If the root itself is inaccessible, do not expect the framework's permission or sender-type reply.

::: warning Restricted branch names (as of v7.3.0)
A sender who can use the root can confirm that a guessed subcommand exists and learn its permission from this reply. Do not rely on a mapping permission to keep a name secret.
:::

As of v7.4.0, missing-permission diagnosis checks only the token structure of parameters backed by a `TypeParser`; it does not call the parser or validate the token's meaning. A permission reply therefore does not prove the value would be accepted during execution.

A live permission change does not refresh the client tree automatically; reconnect or run `/minecraft:reload`. Execution checks access live.

As of v7.7.2, Paper no longer shows operator confirmation for an ordinary command just because it requires a player. If a root or intermediate prefix can itself execute an operator-only action, the client can still prompt before it reaches an ordinary subcommand. Put the operator action under a separate literal to keep ordinary paths independent.

### Permission defaults

A permission node that nobody registered is granted to operators only. To open a command to every player without configuration by the server owner, declare the node and its default.

As of v7.10.0, a module can use the standard `permissions:` section in its `plugin.yml`. It works for any node the module checks, not only those on commands:

```yaml
permissions:
  hello.use:
    description: Use /hello
    default: true
  hello.admin:
    description: Manage greetings
    default: op
    children:
      hello.use: true
```

UltiTools registers the nodes after the module's `registerSelf()` returns `true`. `default` accepts the same values as in a server plugin: `true`, `false`, `op` and `not op`. A node without `default` is granted to operators only. The top-level `default-permission` key is not read.

If a node is already registered, for example in the server's `permissions.yml` or by the module's own code, that definition stays in effect and the console shows an `ULTI-6000` warning naming the node. When the module stops, UltiTools removes only the nodes the module registered. When a newer version replaces a loaded one, its declarations take over.

Before v7.10.0 the section had no effect in a module, so check the defaults of an existing one before you upgrade: `default: true` now opens the node to everyone, and `default: false` now withholds it from operators.

External plugins declare `permissions:` in their own `plugin.yml`, or `paper-plugin.yml`, as usual. The server registers those nodes, and `UltiToolsAPI.connect(this)` does not change them.

### Framework replies

The framework adds a greedy fallback at non-greedy nodes, named `args` (`args_` or more underscores if needed), without asking the server for suggestions there. The fallback can make invalid input appear valid to the client; it does not accept invalid input as a successful mapping. When the input reaches framework recovery:

- An unmatched first token gives `command.reply.unknown` and calls gated help. Failure deeper in the tree can give `command.reply.usage` for the accessible mappings below the deepest matched node. For example, `abc` in place of an `int` after a subcommand gets usage, not a custom parser error. A missing player selector result can also reach the usage path.
- A `TypeParseException` from a custom argument parser gives `command.reply.argument_error` with its detail on the custom parser reply path. The detail is untranslated unless the exception comes from `TypeParseException.localized` (as of v7.10.0). As of v7.10.1, a parser that returns `null` gets this reply too, with translated text. Where the reply receives a native translatable component, it preserves the component. Neither rule guarantees recovery from all native syntax errors: Paper can reject input before a framework callback runs.
- Recovery normalizes repeated or trailing whitespace when reached, preserving quoted and greedy argument content. A native literal with exactly one trailing space (for example `ul reload `) can fail before the callback; trim console or panel input before dispatch.

The `<label>` in framework replies is the primary root. The help literal defaults to `help` (`getHelpCommand()`); the default help path, including the bare root when no mapping handles it, is subject to root requirements and runs the applicable sender-type and permission validators present in the chain before calling `handleHelp`. It does not run the cooldown or execution-lock validators.

### Generated help {#generated-help}

As of v7.10.0, an executor in a module or a connected external plugin that does not override `handleHelp` gets help made from its mappings:

```java
@CmdExecutor(alias = {"mail"})
public class MailCommand extends BaseCommandExecutor {
    @CmdMapping(format = "send <player>", description = "my-module:help.send")
    public void send(@CmdSender CommandSender sender, @CmdParam("player") Player player) { /* ... */ }

    @CmdMapping(format = "clear", permission = "mail.clear", description = "my-module:help.clear")
    public void clear(@CmdSender CommandSender sender) { /* ... */ }
}
```

A sender without `mail.clear` who runs `/mail help` sees:

```text
Commands of /mail:
/mail send <player> - Sends a mail
```

- `description` is a `<namespace>:<path>` key from your catalogue, so each player reads it in their own language. Plain text is not accepted: a malformed key logs a warning at registration, and the command is listed without a description.
- A mapping is left out when the sender lacks its `permission` or operator status, or is excluded by `@CmdTarget`. Custom validators, cooldowns and execution locks are not consulted.
- Lines are ordered by format and are not split into pages. Override `handleHelp` for grouping or paging. An existing override works as before, and the framework does not add descriptions to it.

::: warning Require 7.10.0
On earlier versions, asking for help from an executor without `handleHelp` throws `AbstractMethodError`. Modules must declare `api-version: 71000`. An external plugin must require UltiTools 7.10.0 or keep its override.
:::

The texts are the framework keys `command.help.title`, `command.help.entry`, `command.help.entry_described` and `command.help.empty`. You can override them like the keys below.

### Reply language and message keys

With `language: auto`, framework feedback uses the player's client language; non-player senders such as the console, command blocks, and panel sender use `fallback-language`. The table gives the bundled text of most `ultitools:` command keys. Override them in `plugins/UltiTools/messages/<locale>.yml` with dotted or nested YAML keys and MiniMessage values. A full `/ul reload` re-reads framework catalogue overrides. Inserted text, such as `<words...>` in a format, is not interpreted as MiniMessage; cooldown seconds are ungrouped integers. Help you write by overriding `handleHelp` and replies written by your handler remain yours.

| Key | English | Chinese |
|---|---|---|
| `command.reply.unknown` | `Unknown command, please enter /<label> <help> for help` | `未知指令，请使用/<label> <help>获取帮助` |
| `command.reply.usage` | `Correct Usage: /<label> <format>` | `正确用法: /<label> <format>` |
| `command.reply.argument_error` | `<error>` | `<error>` |
| `command.error.op_required` | `You don't have permission to run this command!` | `你没有权限执行这个指令！` |
| `command.error.no_permission` | `Executing this command requires <permission> permission` | `执行此命令需要 <permission> 权限` |
| `command.error.player_only` | `This command can only be performed in GAME!` | `只有游戏内可以执行这个指令！` |
| `command.error.console_only` | `This command can only be performed in CONSOLE!` | `只可以在后台执行这个指令！` |
| `command.error.sender_locked` | `Please wait for last Command Processing!` | `请先等待上一条命令执行完毕！` |
| `command.error.server_locked` | `Please wait for last Command Processing which sent by other players!` | `请先等待其他玩家发送的命令执行完毕！` |
| `command.error.cooldown` | `Frequent operations, please try again in <seconds> seconds` | `操作频繁，请 <seconds> 秒后再试` |
| `command.error.player_lookup_busy` (v7.8.0+) | `Too many player lookups. Try again shortly.` | `玩家查询繁忙，请稍后重试。` |
| `command.error.player_lookup_failed` (v7.8.0+) | `Player lookup failed. Try again later.` | `玩家查询出错，请稍后重试。` |
| `command.error.player_not_found` (v7.8.0+) | `Player not found: <name>` | `没找到这个玩家：<name>` |
| `command.error.world_not_found` (v7.10.0+) | `World not found: <name>` | `没找到这个世界：<name>` |
| `command.error.execution_failed` | `Command execution failed: <error>` | `命令执行出错: <error>` |
| `command.error.invalid_choice` (v7.10.0+) | `<value> is not an accepted value. Accepted values: <accepted>` | `<value> 不是可用的值。可用的值：<accepted>` |
| `command.async.processing` | `Processing...` | `处理中...` |
| `command.async.timeout` | `Command execution timed out; no longer waiting. The command continues running in the background.` | `命令执行超时，已停止等待，命令仍在后台继续执行` |
| `command.confirm.title` (v7.10.0+) | `Confirm command` | `确认命令` |
| `command.confirm.question` (v7.10.0+) | `Run <command>?` | `要执行 <command> 吗？` |
| `command.confirm.repeat` (v7.10.0+) | `Not run yet. Repeat the same command within <seconds> seconds to confirm.` | `尚未执行。请在 <seconds> 秒内再次输入同一条命令来确认。` |
| `command.confirm.not_run` (v7.10.0+) | `<command> was not run.` | `<command> 没有执行。` |
| `command.confirm.unsupported` (v7.10.0+) | `This command needs confirmation. Only players, the console and the panel can run it.` | `这条命令需要确认，只能由玩家、控制台或面板执行。` |

The default unknown and argument-error replies are red. The usage prefix is yellow and the command format is grey. Access checks on the tree can stop a dispatch before the validators emit their denial messages.

## Validation, cooldown and execution locks

`CommandContext` supplies the sender, the primary command name (`getCommandName()`), the typed label (`getAlias()`), raw arguments (`getRawArgs()`), and the matched method and format. `getArgCount()` counts the raw arguments; `getArg(index)` reads a zero-based raw argument and returns `null` if the index is out of range. Read typed arguments from `getParsedParams()` or `getParam(name)`; `getParamValue(name)` returns the first element for an array. Use this typed result instead of re-parsing `getRawArgs()`.

Normally, after resolving arguments, the framework runs validators in ascending `getOrder()` order. The defaults are `SenderTypeValidator` (100), `PermissionValidator` (200), `UsageLockValidator` (250) and `CooldownValidator` (300). A custom validator defaults to `0`. Use `addValidator(...)` to keep the default chain. `super(chain)` replaces the defaults but does not bypass the command tree's requirements. A declared `@CmdCD` or active `@UsageLimit` without the corresponding validator is refused at load.

As of v7.8.0, mappings with `OfflinePlayer` or `OfflinePlayer[]` run the four installed built-in validator types and their subclasses before lookup, with player arguments still unset. Implement `CommandValidator` directly if you need resolved players. These validators now run after lookup even at order `0`, previously ahead of the defaults. Each group retains its internal order. Async lookups allow one per sender and four server-wide. The console and panel count as separate senders. Excess calls get an immediate retry message. The framework checks cooldowns again before dispatch. As of v7.12.2, the [cooldown](#cooldown-and-execution-lock) of a mapping with `@CmdCD` already runs during the lookup, so a repeated call by the player gets the cooldown message if the mapping has no `@UsageLimit` and the cooldown still runs. With `@UsageLimit`, the lock is checked first, and its message does not change. Use `@UsageLimit` to prevent overlapping bodies when the lookup and the body together take longer than the cooldown.

<<< @/../examples/src/main/java/com/ultikits/docs/command/WorldRestrictionValidator.java

In a class annotated with `@CmdExecutor(alias = {"worldcheck"})`, register the validator in the constructor:

```java
public WorldCheckCommand() {
    addValidator(new WorldRestrictionValidator("world", "world_nether"));
}
```

Here the class is `WorldCheckCommand`. To supply your own chain, build it with `ValidatorChain.builder().add(...).build()` and pass it to `super(...)`. Keep `PermissionValidator` and `SenderTypeValidator` if you rely on those annotations at execution time; a shared node in the tree is not a substitute for validating the selected mapping. If your validator acquires resources, release them in `onComplete` after the body and in `onRefused` if dispatch fails after your validator passes. As of v7.10.1, `onRefused` also runs if a queued body is cancelled before it starts. As of v7.12.1, it also runs if an `executeCommand` override [throws before it calls `super.executeCommand`](#cooldown-and-execution-lock).

As of v7.13.0, `onRefused` can also run after the method has run: when the method, or anything it calls, throws a [`Refusal`](#refusals), your validator receives `onRefused` instead of `onComplete`. Nothing changes until a command throws one. Before it does, check your validator:

- If `onRefused` assumes that the method never ran, for example because it gives back an item that the method may have used, change it.
- If `validate` takes something, override both `onComplete` and `onRefused` and give it back in both. Otherwise a refused command keeps it.

`ValidationResult.failure(Text, String)` accepts deferred text and a diagnostic code. Read `getErrorText()` first; for a text-backed failure `getErrorMessage()` is `null`. Use `getErrorMessage()` for the existing `failure(String)` and `failure(String, String)` factories. The chain exposes the first failure. A custom string failure goes out unchanged, without catalogue translation.

### Cooldown and execution lock

`@CmdCD(60)` applies a 60-second player cooldown per executor instance and mapping. A method annotation takes priority over a class default (including a base class default for mappings declared there). The cooldown starts when the body ends, even if it throws. A call that is refused or cancelled before the body runs leaves no cooldown. As of v7.13.0, neither does a body that throws a [`Refusal`](#refusals). The displayed remaining time is the number of whole seconds left plus one, so `@CmdCD(5)` can display 6 seconds. To query the default validator for a mapping, use `getCooldownValidator().getRemainingCooldown(playerId, this, method.toString())`; if replacing the chain, query the validator actually present in it. Use `clearCooldown(playerId, this, method.toString())` on that validator to clear the cooldown for this executor. The two-argument overload `clearCooldown(playerId, method.toString())` clears the method’s cooldown across all executors served by that validator.

As of v7.12.2, the cooldown of a mapping with `@RunAsync` or `@AsyncCommand` also runs from the moment a call passes its checks, and starts again when the body ends. Earlier versions start it only when the body ends. Mappings without these annotations are unchanged. If the body, together with a name lookup for an `OfflinePlayer` parameter, takes longer than the cooldown, the next call can still overlap with it. Add `@UsageLimit` to prevent that. While the first cooldown runs, `getRemainingCooldown` returns more than 0 although the body has not ended. This applies to modules and connected external plugins.

`@UsageLimit(UsageLimit.LimitType.SENDER)` locks a mapping per player. `ALL` uses one lock per mapping across players; with `ContainConsole = true`, non-player senders are blocked while a player holds it, but cannot acquire it. Non-player senders never acquire a `SENDER` lock either. `NONE` disables the limit; `ContainConsole = false` exempts non-player senders. A method-level annotation overrides the class default. The lock is acquired without waiting, released when the body finishes (even if it throws), and released if a later validation step refuses the invocation. A nested dispatch of the same mapping can therefore be refused while the outer invocation still holds the lock. On unload, shared built-in validator state is retained until its last executor releases it.

As of v7.9.0, in modules and connected external plugins, a lock belongs to the command call that acquired it, and only that call releases it. As of v7.10.1, the lock stays held when the player quits, until the body returns or throws, is refused or cancelled before it starts, or its module or plugin unloads. In v7.9.0 to v7.10.0, quitting released the lock while the body kept running. A body that never returns keeps its lock until the unload or until your code calls `UsageLockValidator#clearPlayerLocks`; with `ALL` that blocks the command for every player, so give each external call in the body a time limit. If you call `UsageLockValidator` directly, pass `releaseLock` the `CommandContext` that acquired the lock, or one derived from it, and build a new one with `CommandContext.builder()` for each call. Contexts derived from one shared template count as the same call.

If you override `executeCommand`, pass the validation result you received to `super.executeCommand`; the lock belongs to it. If you never call `super.executeCommand`, pass `null` as that result, or call it only after the player has quit, quitting still releases the lock. If you extend `UsageLockValidator`, call `super` in `onComplete`, `onRefused` and `releaseLock`.

As of v7.12.1, if your override throws before it calls `super.executeCommand`, the lock is released, no cooldown is recorded and the exception is still thrown on. This applies to modules and connected external plugins. Earlier versions keep the lock until the player quits, the module or plugin unloads, or your code clears it. An exception after the call to `super.executeCommand` changes nothing: the lock is released when the body is done.

To give up a call in your override, throw an exception. An override that returns normally without calling `super.executeCommand` still keeps the lock. As of v7.12.2, on a mapping with `@RunAsync` or `@AsyncCommand`, it also leaves the player waiting for one cooldown; before, it left none. To refuse a call without leaving a lock or a cooldown, use a `CommandValidator` or throw an exception. As of v7.13.0, throw a [`Refusal`](#refusals) to tell the sender why. If you pass `null` as the validation result, the cooldown of such a mapping runs from the checks and ends by itself.

If the override leaves that call to another thread or a later task and throws before the call is made, the body still runs, without the lock. Validators then receive `onRefused` first and `onComplete` when the body is done, and a cooldown is recorded.

As of v7.12.2, `CooldownValidator#validate` starts the cooldown of an asynchronous mapping when it passes, and `onRefused` with the same context removes it. If you extend, wrap or directly call this validator, call `onRefused` (in a subclass, `super.onRefused(context)`) whenever a call must leave no cooldown:

- In an `onComplete` that calls `super.onComplete` only for successful commands: when the command has failed.
- In a `validate` that refuses the call itself: after `super.validate` has passed.
- After your own call to `validate`: if the command does not run. If that call was `getValidatorChain().validate(context)`, call `onRefused(context)` on each validator in `getPassedValidators()` of the result instead.

A class that wraps the validator must pass on `onRefused` as well as `validate` and `onComplete`. An override of `onRefused` should call `super.onRefused`.

### Confirmation {#confirmation}

As of v7.10.0, `@CmdConfirm` makes the sender confirm before a mapping runs. Use it for commands that delete or overwrite something. It works in modules and connected external plugins, but not in a `BrigadierCommand`.

```java
@CmdConfirm(seconds = 30, message = "my-module:world.delete.confirm")
@CmdMapping(format = "delete <world>")
public void delete(@CmdSender CommandSender sender, @CmdParam("world") String name) {
    World world = Bukkit.getWorld(name);
    if (world == null) {
        sender.sendMessage("No such world: " + name);
        return;
    }
    // Delete it.
}
```

| Sender | How to confirm |
|---|---|
| Player | Choose yes in a dialog |
| Server console, remote console, panel | Repeat the same command with the same arguments within `seconds` |
| Command blocks and every other sender | Cannot; the command is refused |

`message` is a `<namespace>:<path>` key from your catalogue and can use `<command>`, the command as typed. If it is empty, the framework asks `Run <command>?`. Registration fails with `ULTI-4022` if the key is malformed or `seconds` is out of range.

::: warning Check your conditions again
The confirmation only says that the sender wants the command. The world may be gone or the player offline by the time the method runs, so look up the current state inside it.
:::

::: warning Require 7.10.0
Earlier versions ignore `@CmdConfirm` and run the command without asking. Modules must declare `api-version: 71000`. An external plugin must not register the command on an older UltiTools.
:::

All validators run before the question and again before the confirmed call. Waiting for an answer holds no `@UsageLimit` lock and starts no cooldown. The console, the remote console and the panel each keep one waiting command per executor, shared by everyone who uses them. A repeat in the same server tick does not count, so one `execute as` with several targets, or one run of a data pack function, only asks. A program that runs the command as the console again in a later tick does confirm it.

### Refusing with a reason {#refusals}

As of v7.13.0, a command can say no by throwing `Refusal.of(text)` from `com.ultikits.ultitools.exceptions`. The sender reads the text in their own language, without an error prefix. No error is logged or reported, the call leaves no `@CmdCD` cooldown, and a `@UsageLimit` lock is released. The command method can throw it, and so can a service that the method calls:

```java
@Service
public class HomeService {
    private static final int MAX_HOMES = 3;

    private final Messages messages;
    private final Map<UUID, Set<String>> homes = new ConcurrentHashMap<>();

    public HomeService(Messages messages) {
        this.messages = messages;
    }

    public void create(Player player, String name) {
        Set<String> names = homes.computeIfAbsent(player.getUniqueId(), id -> ConcurrentHashMap.newKeySet());
        if (!names.contains(name) && names.size() >= MAX_HOMES) {
            throw Refusal.of(messages.text("home.limit_reached", Arg.number("max", MAX_HOMES)));
        }
        names.add(name);
    }
}
```

```java
@CmdCD(60)
@CmdMapping(format = "set <name>")
public void set(@CmdSender Player player, @CmdParam("name") String name) {
    homes.create(player, name); // A refusal ends the method here.
    messages.send(player, messages.key("home.set.success"), Arg.string("home", name));
}
```

This also works in a hand-written [`BrigadierCommand`](#registration-and-ownership), in modules and in connected external plugins. A module that uses it must declare `api-version: 71300`; an external plugin needs UltiTools 7.13.0 or later on the server. `Refusal.of(Text.plain("..."))` sends a fixed sentence.

Use a `Refusal` only when the answer is no. If something broke, let the original exception pass; see [Refusals and failures](../advanced/exception-handling#refusals).

A refusal thrown in a callback of a future reaches the sender only if the command calls `join()` or `get()`, which belongs in an asynchronous command. Here `load` returns a `CompletableFuture<Optional<Location>>`:

```java
@RunAsync
@CmdMapping(format = "visit <name>")
public void visit(@CmdSender Player player, @CmdParam("name") String name) {
    Location home = homes.load(player.getUniqueId(), name).thenApply(found -> found.orElseThrow(
            () -> Refusal.of(messages.text("home.not_found", Arg.string("home", name))))).join();
    scheduler.entity(player).run(() -> player.teleportAsync(home));
}
```

Without `join()`, the refusal is lost, without a message or a log entry. Returning the future from the command method is not enough. If you do not want to wait, send the text in the callback instead.

Limits:

- If you override `executeCommand`, refuse before you call `super.executeCommand`. After that call, the sender still reads the text, but the method runs and its cooldown stays.
- A refused command can be sent again at once. If a command refuses only after a database query or a web request, limit it yourself, for example with [`Cooldowns`](../advanced/player-cache#cooldowns-outside-commands).
- A `Refusal` that you wrap in another exception is an ordinary failure. Only the wrappers of `join()`, `get()` and reflection are recognized.
- A [type parser](#custom-type-parsers) throws `TypeParseException.localized` instead.
- A refusal is not answered when one hand-written command redirects into the tree of another.
- If an asynchronous method refuses only after its module or plugin has finished unloading, the sender may read the key of the text instead of the sentence.

### Command failure handling {#command-failure-handling}

As of v7.4.0, module and connected external-plugin commands run the refusal or completion hooks for all validators that passed, even if validation, parameter binding, scheduling or another hook throws an `Error`. This lets `@UsageLimit` release its lock. As of v7.10.1, this also holds for a checked exception that a validator throws without declaring it. If a failure is already propagating, later hook failures are attached to it as suppressed exceptions rather than replacing it.

As in v7.3.0, a failure thrown by the command body, including an `Error`, is handled within dispatch. As of v7.4.0, the framework reports that failure once when error reporting is enabled, attributing it to the executor's module when available. A command failure in an external plugin is not attributed to a module. Its `SEVERE` entry still appears in the console and in the [panel log stream](../advanced/panel-integration#live-log-stream) when forwarding is enabled, but that entry does not generate a duplicate report.

As of v7.13.0, a [`Refusal`](#refusals) is not a failure. The sender reads its text, and no error is logged or reported.

### Binding the cooldown to a config key {#binding-the-cooldown-to-a-config-key}

Modules and, as of v7.2.0, [connected external plugins](/guide/advanced/external-plugin-api#config-bound-timing) can bind cooldowns. Set `config` to the config entity class and `key` to its `@ConfigEntry` path (or the field name if the path is empty). Leave `value` unset and put the default on the config field:

Before compiling the `BoundCooldownConfig` example, [configure Lombok](../quick-start#lombok).

<<< @/../examples/src/main/java/com/ultikits/docs/command/BoundCooldownConfig.java

<<< @/../examples/src/main/java/com/ultikits/docs/command/BoundCooldownCommand.java

Register the file-backed config exactly once for the module or plugin that owns the command. The field is an `int` or a `long` (boxed forms are accepted) that counts seconds or, as of v7.13.0, a [`Duration`](./config-file#durations) of whole seconds, such as `30s` or `5m`. A missing key, conflicting literal value, field of another type, or value outside `0..Integer.MAX_VALUE` seconds (including `null`) refuses the binding at module load or plugin connection. So does a length such as `1500ms`, which is not rounded. Directory entities cannot use this binding. `0` disables new cooldowns; a non-positive literal also disables them.

With `/ul reload`, a valid new value applies to future cooldowns, not ones already running. The end of a body uses the value that applies then. As of v7.12.2, if that value is `0`, the cooldown that an asynchronous mapping started at its checks is removed. An invalid binding update keeps the running value, logs a warning and reports a partial reload. An out-of-range panel write is refused. Avoid adding `@Range` to the same field: its validation can fail the config reload itself. See [config-bound scheduling](/guide/advanced/scheduled-tasks#config-bound-timing) for the equivalent timing pattern.

## Execution threads and unload

Without an async annotation, a body runs inline on the global tick thread, or is submitted to `global().run(...)` if invoked from another thread. Inline execution can block the server, and a nested synchronous dispatch can run before the outer invocation returns. If a GUI click callback dispatches a command that opens or closes an inventory, defer the dispatch out of the click event. With the panel's capturing sender, replies sent before dispatch returns can appear in the command result; later replies go to the console log stream. See [Panel integration](/guide/advanced/panel-integration#remote-command-results).

`@RunAsync` and `@AsyncCommand` use the framework-owned `Scheduler.async()` for the body, not the module scheduler or a player entity task. Use the worker for CPU or I/O work; send world, entity, block, chunk and inventory access back to the appropriate [scheduler context](/guide/advanced/scheduled-tasks#scheduler-api), such as `scheduler.entity(player).run(...)` using the module's injected `Scheduler`. A player leaving does not skip the accepted body or its completion hooks. A body failure can send feedback from the worker thread.

In this module executor method, `scheduler` is the injected `Scheduler` and `buildReport` is your own CPU or I/O work that does not access Bukkit state. Only the callback sends the result to the player.

```java
@CmdTarget(CmdTarget.CmdTargetType.PLAYER)
@CmdMapping(format = "report <name>")
@RunAsync
public void report(Player player, @CmdParam("name") String name) {
    String result = buildReport(name);
    scheduler.entity(player).run(() -> player.sendMessage(result));
}
```

`@AsyncCommand` can display a processing message. `processingMessageKey` uses `<namespace>:<path>` (for example, `my-module:backup.processing`), with color from that catalogue. An empty or invalid value uses `ultitools:command.async.processing`. As of v7.1.0, each executor logs one `ULTI-4021` warning per method and invalid value, when that command first runs. As of v7.7.0, the warning includes parameter types so overloads can be identified:

```text
[ULTI-4021] What happened: Invalid @AsyncCommand processingMessageKey '<value>' on <executor class>#<method>(<parameter types>); using the default processing message.
```

A non-positive `timeout` disables the watcher. Otherwise it reports once, via `entity(player)` for a player or `global()` for another sender, and is cancelled if the body finishes first. Timeout does not cancel or interrupt the body, and does not release its `@UsageLimit` lock. Before unload, new async submissions to the unloading executor are refused, and accepted bodies and their completion hooks have a shared wait allowance of about ten seconds. A single module unload gets its own allowance; shutdown shares one across all executors, starting with framework commands before services close. As of v7.10.0, [serial queues](/guide/advanced/scheduled-tasks#ordered-background-work) use the same allowance: at shutdown, waiting for one module's queued work leaves less time for the commands of modules that unload later. Only time actually spent waiting counts. When the allowance expires, unloading continues and an executor with pending work logs:

```text
Async command unload wait expired for <executor class>: <n> invocation(s); work continues in the background
```

A timeout watcher can still hold the command context after a module unload until the body finishes, the timeout fires, or the scheduler retires it. This can delay reclamation of the module's class loader. It does not keep the module active.

Do not wait from the body for a global or entity callback while unload waits on the tick thread. Work still running after unload must not depend on resources that have been released; submitting work after scheduler retirement may be refused. The command allowance is independent of the UI storage allowance. See [live-unload waits and Paper watchdog warnings](https://github.com/UltiKits/UltiTools-Reborn/blob/main/COMPATIBILITY.md#live-unload-waits-and-paper-watchdog-warnings).

## Running configured commands

As of v7.10.0, `ConfiguredCommands` runs command lines from a configuration file and reports the lines that did not run. Module authors and external plugin developers pass their own injected `Scheduler`:

```java
ConfiguredCommands.of(config.getRewardCommands())
        .with("player", player.getName())
        .runAsConsole(scheduler)
        .thenAccept(report -> report.notRun().forEach(entry ->
                logger.warning("'" + entry.command() + "' did not run: " + entry.message())));
```

With `player` set, the server owner can write a line such as `give {player} diamond 3`. One leading `/` is optional, and blank entries are skipped. The lines run in order on the server thread on the next tick, so the call is safe inside a click event or a command body. A line that does not run does not stop the next one. `runAsPlayer(scheduler, player)` uses the player as the sender, with that player's permissions.

| `Reason` | Cause |
|---|---|
| `NOT_ACCEPTED` | The command is unknown, or its sender has no permission for it |
| `FAILED` | The command threw an exception, for example for an argument it cannot read. `cause()` returns it |
| `UNKNOWN_PLACEHOLDER` | The line contains a `{name}` without a value |
| `UNSAFE_PLACEHOLDER` | The value is not allowed, or the placeholder is part of the command name |
| `PLAYER_LEFT` | The player who should run the line has left the server |

An entry in `report.accepted()` shows only that the server accepted the command. A command that prints its usage, finds no matching player or finishes its work later is accepted too.

A player name can be `@a` on a server without online mode, and other values can contain spaces that add arguments. A value must therefore be a number, or a word of letters, digits, `_`, `.` and `-` that does not start with `-`. Lines with any other value do not run. This check does not cover words with a special meaning in a command, such as `all`. If the command accepts a unique ID, use that instead of the name. Do not put a placeholder directly after `@` or in place of a nested command name, as in `execute run {name}`.

Placeholders in another form, such as `%name%`, are passed on unchanged. Resolve them first and pass the result through `with(...)`.

If the module is unloaded or the plugin disconnects before the next tick, no line runs and the future fails with a `CancellationException`.

## Command tests

As of v7.1.0, module authors can load a module with the experimental [`com.ultikits:ultitools-testkit`](../advanced/testing) dependency and `@UltiToolsTest(MyModule.class)`, dispatch its registered annotated command through MockBukkit and check the reply without starting Paper.

Without the kit, or to test a handler on its own, call your mapped handler and completion-provider methods directly to check their results or side effects. You can also use reflection to check that the annotations declare the intended aliases, mappings and permissions. Direct calls bypass framework dispatch, so these tests do not show that the framework binds arguments or enforces those permissions.

On Paper, verify that the module's commands register, that players with and without the required permissions see the expected commands and suggestions, and that dispatch and syntax-error feedback work through the actual command tree.
