# Exception Handling

This guide describes exception handling in UltiTools-API 7.x (examples target 7.14). See the [release notes](../release-notes/7.0.0) and [Migrating from UltiTools 6.x](./upgrading-to-7).

Use `@ExceptionCatch` when a method on a managed bean can return a useful fallback after an expected failure. The framework intercepts the call through the bean's proxy. The annotation does not change Java's checked-exception rules.

## Basic Usage

Add `@ExceptionCatch` to an overridable instance method on a managed bean (such as a `@Service`):

<<< @/../examples/src/main/java/com/ultikits/docs/exception/FileService.java

By default, the advice catches `Exception` and its subclasses, not `Error`. As of v7.13.0, it lets a [`Refusal`](#refusals) pass. It logs the caught exception at `WARNING`, submits it to the error-report collector if available, and returns the default for the declared return type. In this example, that default is `null`.

## Annotation Attributes

| Attribute | Type | Default | Description |
|-----------|------|---------|-------------|
| `value` | `Class<? extends Throwable>[]` | `{Exception.class}` | Exception types to catch. Subclasses are automatically included. |
| `silent` | `boolean` | `false` | Suppresses the caught-exception warning, not error reporting or handler diagnostics. |
| `handler` | `String` | `""` | Name of a custom exception handler bean. The bean must implement `ExceptionHandler`. |
| `defaultValue` | `String` | `""` | Fallback expression used when no custom handler runs. |

## Catching Specific Exceptions

Specify which exception types should be caught:

<<< @/../examples/src/main/java/com/ultikits/docs/exception/DataService.java

The helper methods are placeholders. With real file or database code, declare any checked exceptions as required by Java. Matching uses the thrown object, not its cause: an unchecked wrapper around an `IOException` does not match `IOException.class`.

::: tip Exception Hierarchy
When you specify an exception type, the framework also catches its subclasses. For example, `@ExceptionCatch(IOException.class)` will catch `FileNotFoundException`, `EOFException`, and other subclasses of `IOException`.
:::

## Refusals and Failures {#refusals}

As of v7.13.0, throw `Refusal.of(text)` when the answer is no, for example because a player already has the maximum number of homes. Throw any other exception when something broke, for example a lost database connection. A `Refusal` cannot carry a cause, because it is not meant for failures. It works the same way in modules and in connected external plugins.

| Thrown in | `Refusal` | Other exception |
|---|---|---|
| Command method, or a service it calls | The sender reads the text. No error log, no error report, no cooldown | The sender reads an error message. It is logged and reported, and the cooldown starts |
| Action of a chest icon | The viewer reads the text in chat, and the screen stays open | It is logged, and the viewer sees nothing |
| `@Transactional` method | Rolls back, unless `noRollbackFor` names `Refusal.class` | Follows the [rollback rules](./transactions#custom-rollback-rules) |
| `@ExceptionCatch` method | Passes to the caller, unless `value` names `Refusal.class` | Is caught if `value` matches |

A refusal that passes `@ExceptionCatch` causes no log entry and does not reach the handler, also with the default `value`. To catch it, name `Refusal.class` itself. Keep `Exception.class` beside it, because `value` replaces the default. The method then also catches a refusal that a future passed on with `join()`, and every other exception:

```java
@ExceptionCatch(value = {Exception.class, Refusal.class}, defaultValue = "false")
public boolean tryCreate(Player player, String name) {
    // ...
}
```

In scheduled tasks, event listeners, the callbacks on [`UiSession#result()`](./ui-service#threads) and the callbacks of a `SlotContainer` that store or take items, a `Refusal` is an ordinary exception. Catch it there and send its text yourself:

```java
try {
    homes.create(player, name);
} catch (Refusal refusal) {
    messages.send(player, refusal.getText());
}
```

A `catch (Exception e)` of your own also catches a `Refusal`. If the refusal should reach the sender, put `catch (Refusal refusal) { throw refusal; }` before it. If another failure is attached to a refusal, for example because the rollback failed, the framework logs that failure.

For the rules of commands, see [Refusing with a reason](../essentials/cmd-executor#refusals).

## Silent Mode

Suppress logging for expected or non-critical exceptions:

<<< @/../examples/src/main/java/com/ultikits/docs/exception/ConfigService.java

`silent = true` suppresses only the advice’s `WARNING` message, `Exception caught in <Bean>.<method>(): <message>`, and its attached exception. It does not suppress error reporting, handler lookup warnings, or any logging the handler does itself. The first method in the example still does not catch `Error`.

Use `silent = true` for:
- Non-critical operations (e.g., optional backups)
- Fallback logic (e.g., use default if file not found)
- Operations where exceptions are expected

## Error Reports

When error reporting is enabled, the collector attributes a caught exception to the loaded module whose JAR contains the concrete bean class, even when the bean is proxied or the method is inherited. If there is no unique match, the report is unattributed. The collector deduplicates and samples by fingerprint and module identity and truncates report text to the gateway limits. See [Panel Integration](./panel-integration).

Connected plugins can use the same advice. A plugin bean outside any loaded module JAR does not identify a module for reporting.

For data failures, `DataAccessException` and `UnexpectedRollbackException` both extend `UltiToolsException`, which extends `RuntimeException`. Neither is a subtype of `SQLException`, and `UnexpectedRollbackException` is not a subtype of `DataAccessException`. To distinguish framework failures, inspect `getErrorCode()` rather than parsing the message. `getFormattedMessage()` returns `[ULTI-xxxx] <message>`; `getMessage()` does not add the code prefix.

- `ULTI-3010` (`ENTITY_NOT_OWNED`): the requested entity is not registered to the requesting module or external plugin, or a module or connected external plugin has no data scope. An external plugin that has not connected instead gets `IllegalStateException`. See [Data Storage](../essentials/data-storage) for registration and the refusal messages. This is a setup or ownership error, not a missing row.
- `ULTI-3009` (`TRANSACTION_ROLLBACK_ONLY`): the outer commit encounters a rollback-only transaction and rolls it back instead. The exception text is `Transaction was marked rollback-only by <origin>; the outer commit() performed a real rollback instead of committing.` See [Transactions](./transactions).
- `ULTI-3006` (`TRANSACTION_FAILED`): a transaction could not begin, run, commit or roll back. This code alone does not show that the outcome is unknown. As of v7.10.0, recognize a failed SQLite or MySQL commit by its type, `CommitOutcomeUnknownException`, a subclass of `DataAccessException`. See [When a Commit Fails](./transactions#commit-outcome-unknown).

### Failed SQL Statements {#failed-sql-statements}

As of v7.10.1, the exception of a failed SQL statement does not contain the values of the statement. Its causes, the log and error reports do not contain them either. You see the SQL text with `?` placeholders, on MySQL with the SQLState and the error code, and on SQLite with the name of the result code. The key, column or table is named where the database gives it in a known form.

For a repeated value, catch [`UniqueConstraintException`](../essentials/data-storage#unique-constraints). For other failures, take the first `SQLException` in the `getCause()` chain of the `DataAccessException` and check its `getErrorCode()`, not its message. `DataAccessException#getErrorCode()` is the framework's own code, not this number.

- The numbers differ by database. A repeated unique value is 1062 on MySQL. On SQLite, every violated constraint is 19.
- `getSQLState()` of the same exception works on MySQL. On SQLite it is `null`.
- The type of that exception is often only `SQLException`. The more specific one, such as `SQLIntegrityConstraintViolationException` on MySQL or `org.sqlite.SQLiteException`, is then its `getNextException()`, or the `getCause()` of a `BatchUpdateException`.

If you need the refused value to find a mistake, log it where you make the write.

## Default Return Values

Control what value is returned when an exception is caught:

<<< @/../examples/src/main/java/com/ultikits/docs/exception/MoneyService.java

If `defaultValue` is omitted or `""`, the advice returns `null` for reference types (including wrappers, strings and collections), `false` for `boolean`, `\0` for `char`, and zero for numeric primitives. A `void` method has no return value. The `int` and `boolean` expressions in the example explicitly request the same values as their type defaults; `"empty"` changes the `List` result from `null` to an empty list.

| Expression | Result |
|---|---|
| `"null"`, `"true"`, `"false"` | The corresponding null or boolean value. Use them only with a compatible return type. |
| Numeric literal | Parsed for `int`, `long`, `float`, `double` and their wrappers. If parsing fails, or the numeric type is not supported, the type default applies. |
| `"empty"` | Use with `String`, arrays, `List`, `Set`, `Map`, `Collection`, or `Optional`. For collections the advice supplies an `ArrayList`, `HashSet`, or `HashMap`; do not assume it can return a specific concrete type such as `LinkedList`. |
| Other text for a `String` method | Returned as written, for example `"0"` returns the string `"0"`. |

::: warning defaultValue Type Matching
The reserved words `null`, `true`, `false`, and `empty` are matched after trimming and ignoring case, before numeric or string handling. For example, `"false"` produces a boolean, not the string `"false"`. Numeric parsers receive the original string: `int` and `long` reject surrounding spaces and use the type default, while `float` and `double` accept surrounding whitespace.
:::

## Custom Exception Handlers

Implement custom logic for exception handling by creating an `ExceptionHandler` bean:

<<< @/../examples/src/main/java/com/ultikits/docs/exception/LoggingExceptionHandler.java

Register the handler and reference it by name:

<<< @/../examples/src/main/java/com/ultikits/docs/exception/MyService.java

The advice looks up `loggingExceptionHandler` by name from the bean’s container. Modules and connected plugins can select a handler only by naming it in `@ExceptionCatch(handler = "loggingExceptionHandler")`. If name lookup fails with an exception or resolves to a value that does not implement `ExceptionHandler`, the advice warns and uses `defaultValue` or the type default. A resolved handler’s return value wins, even if it is `null`; its result must be compatible with the method’s return type. Anything the handler throws, including a checked exception or a failure in the handler itself, propagates instead of using the fallback.

For a primitive-returning method, return a non-null value from the named handler and do not set `defaultValue = "null"`. The proxy throws `NullPointerException` if it tries to unbox a null result.

::: tip Handler Interface
`handleException(Throwable, Object, Method, Object[])` returns `Object` and declares `throws Throwable`.
`supports(Class<? extends Throwable>)` defaults to `true` and `getOrder()` to `0`; neither is consulted for a named handler. The annotation’s `value` controls which failures reach it.
:::

## Method Requirements

As of v7.7.2, the container warns when `@ExceptionCatch` is present only on an interface method. Annotate the implementation method, overriding an interface default method if needed. See [IoC Container](./ioc-container) for when the warning runs.

`@ExceptionCatch` requires a bean created and proxied by the IoC container. A virtual call from the bean to its own overridable method can also be intercepted: the proxy is the bean instance.

```java
@Service
public class MyService {

    @ExceptionCatch  // CORRECT - method in a managed @Service bean
    public void safeOperation() {
        // ...
    }
}

public class NonManagedClass {

    @ExceptionCatch  // WRONG - this class is not a bean
    public void unsafeOperation() {
        // The annotation has no effect
    }
}
```

Use a scanned component such as `@Service` or `@Component`, or register a class definition with `registerBean(Class, …)`. An instance you construct yourself is not proxied: `registerSingleton` rejects a preconstructed instance with an AOP annotation, and `registerType` binds the supplied instance without interception.

Use a non-`final`, non-sealed class and an overridable instance method. `private`, `static`, and `final` methods are not interceptable, nor are package-private methods declared in another package. The resolver warns and ignores a method annotation it cannot intercept. If a `final` or `sealed` class has a method that would otherwise be intercepted, proxy creation fails with `ContainerException` (`ULTI-2000`, `BEAN_CREATION_FAILED`). As of v7.0.0, sealed classes are checked explicitly.

You can also annotate a class. For an eligible method, the advice checks the annotation on the method itself, then the nearest annotated class from the method’s declaring class up its superclass chain, then an annotation on an overridden superclass method. A subclass’s class-level annotation does not apply to a method it merely inherits; override the method locally to use the subclass default. Class-level advice skips `equals(Object)`, `hashCode()`, and `canEqual(Object)` unless the method is covered by a method-level annotation.

Eligible getters and virtual self-calls also pay the cost of interception on every call, even when nothing throws. Prefer method annotations or move frequent cached reads to a separate bean.

With `@Transactional` and `@ExceptionCatch` on the same method, transaction advice (order `100`) wraps exception advice (order `200`). If the exception advice returns a fallback, the outer advice sees a normal return and attempts normal transaction completion; that exception does not trigger rollback. A transaction already marked rollback-only still cannot commit. If the failure escapes, the transaction advice applies its rollback rules; failures from its own begin or commit are outside the inner `@ExceptionCatch` on that method. If a failure must roll back the work before you turn it into a fallback, handle it outside the transactional call.

## Complete Example

This example injects `UltiToolsPlugin` and is for modules only. In a connected plugin, inject your `JavaPlugin` and use the [external plugin APIs](./external-plugin-api).

<<< @/../examples/src/main/java/com/ultikits/docs/exception/UserDatabaseService.java

Package `User`, the example `@Table` entity, in the calling module’s JAR so that the framework registers it to that module. Register `LoggingExceptionHandler` in its container as shown above. Its `null` return, not the annotation’s `defaultValue`, determines the export fallback. The file and export helpers are placeholders. In a real data service, avoid a broad fallback if the caller must distinguish no row from a query or ownership failure.

::: tip Best Practices
Custom handlers work best for fault tolerance, catching exceptions in methods where failures are expected or non-critical.
Specify exception types such as `@ExceptionCatch(IOException.class)` instead of catching everything, and keep `silent = false` unless you have a specific reason to suppress the log.
Provide meaningful defaults, for example `defaultValue = "empty"` for collections and `"0"` for counts, and combine `@ExceptionCatch` with `@Service` beans designed for fault tolerance.
:::

## See Also

- [IoC Container](/guide/advanced/ioc-container) — How beans are managed and proxied
- [Transactions](/guide/advanced/transactions) — Declarative transaction management with `@Transactional`
- [Scheduled Tasks](/guide/advanced/scheduled-tasks) — Automatic task scheduling with lifecycle management
