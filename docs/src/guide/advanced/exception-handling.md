# Exceptions and Refusals

This page explains two things: how to return a fallback value when a method fails, and how to tell a player "no".

| Situation | What to do |
|---|---|
| Reading a file fails, and an empty list will do | Put [`@ExceptionCatch`](#basic-usage) on the method |
| The player already has all the homes they may have | Throw a [`Refusal`](#refusals) |
| The database is gone, and no fallback makes sense | Nothing. Let the exception through |

## Returning a Fallback Value {#basic-usage}

<<< @/../examples/src/main/java/com/ultikits/docs/market/PriceFiles.java#read

If the file cannot be read, the caller gets an empty list, and the log has a warning. The compiler does not know this, so `throws IOException` is still needed.

The method must be in a class that the framework creates, such as a `@Service` class.

| Attribute | Default | Purpose |
|---|---|---|
| `value` | `Exception.class` | Which exceptions to catch, including their subclasses |
| `defaultValue` | Empty | What to return, see [fallback values](#default-values) |
| `handler` | Empty | [Another bean](#handler) decides what to return |
| `silent` | `false` | `true` means no warning in the log |

- Name specific exceptions where you can. The default also turns programming errors such as a `NullPointerException` into the fallback.
- Only the exception itself counts, not its cause. With `IOException.class`, a `RuntimeException` around an `IOException` is not caught.
- `Error` is not included by default.
- `silent = true` only removes the warning from the log. If the server owner turned on error reporting, the exception is still reported.

::: danger On the same method as @Transactional, a failure is committed
The exception has become a fallback value, so the transaction sees a normal return and stores the writes made before. If they must be undone, leave `@ExceptionCatch` off this method and catch the exception where you call it.
:::

### Fallback Values {#default-values}

| `defaultValue` | Returned |
|---|---|
| Left out | `null` for objects, 0 for numbers, `false` for `boolean` |
| `"empty"` | An empty `String`, array, `List`, `Set`, `Map`, `Collection` or `Optional` |
| `"true"`, `"false"`, `"null"` | That value |
| A number such as `"10"` | For `int`, `long`, `float`, `double` and their wrappers. If it is not a valid number, the same as when left out |
| Other text | The text itself if the method returns `String` |

::: warning A method that returns String cannot use "true" or "false"
They always become a boolean, in upper or lower case. That does not fit `String`, and the call throws an exception. Specific collection classes such as `LinkedList` cannot use `"empty"` either.
:::

### Deciding What to Return {#handler}

Write a bean that implements `ExceptionHandler`, and refer to it by name:

<<< @/../examples/src/main/java/com/ultikits/docs/market/DefaultPrices.java

<<< @/../examples/src/main/java/com/ultikits/docs/market/PriceFiles.java#handler

The caller gets what it returns, and `defaultValue` is no longer used. The type must fit the method. For a primitive type such as `int`, it must not return `null`. An exception it throws goes to the caller. If the name is wrong, the log has a warning, and `defaultValue` is returned.

`supports` and `getOrder` have no effect here.

### When It Does Not Work {#not-applied}

| Case | What happens |
|---|---|
| You created the object with `new` | Exceptions are thrown as usual, without any notice. Registering it with [`registerSingleton`](./ioc-container#manual) throws |
| A `private`, `static` or `final` method | Exceptions are thrown as usual, and the log has a warning |
| The class is `final` or `sealed` | The module does not load |
| It is only on the method of an interface | Exceptions are thrown as usual, and the log has a warning. Put it on the implementing method |

On a class, it applies to the methods declared in that class. An annotation on the method itself comes first. Methods that a subclass does not override still follow the annotation of the parent class.

## Refusals <Badge type="info" text="7.13+" /> {#refusals}

If the answer is "no", throw a `Refusal` in the service, with a sentence for the player:

<<< @/../examples/src/main/java/com/ultikits/docs/town/HomeService.java#refuse

It is not for failures. If something really went wrong, such as a lost database connection, let the original exception through.

| Thrown in | `Refusal` | Other exceptions |
|---|---|---|
| A command method, or a service it calls | The sender reads the sentence. No error in the log, no cooldown | The sender sees an error. It is logged, and the cooldown starts |
| An action of an icon in a chest menu | The player reads the sentence in chat, and the menu stays open | Only logged |
| A [`@Transactional`](./declarative-transactions#rollback-rules) method | Undone, unless `noRollbackFor` names it | Undone according to the rules |
| An `@ExceptionCatch` method | Passed to the caller, unless `value` names it | Caught if it fits `value` |

If something also fails on the way, such as undoing the transaction, that failure is logged.

How to use it in commands is in [checking permissions and conditions](../essentials/command/guards#refusals).

### Where You Have to Send It Yourself {#uncaught-refusals}

In scheduled tasks, event listeners, callbacks of [`UiSession#result()`](./ui-service#threads) and callbacks of a `SlotContainer`, a `Refusal` is just an ordinary exception, and the player does not see it. Catch it there:

```java
try {
    homes.save(player, name);
} catch (Refusal refusal) {
    messages.send(player, refusal.getText());
}
```

::: danger Thrown in the callback of a future, it is lost
If a callback such as `thenAccept` throws a `Refusal`, the player does not see it, and it is not in the log either. Send the sentence directly in the callback.
:::

In an [asynchronous command](../essentials/command/async), you can also call `join()` on the future. The `Refusal` then reaches the command and is shown as usual. Returning the future is not enough.

### Your Own catch Takes It Too {#own-catch}

`catch (Exception e)` also catches a `Refusal`. To let it through, add this before it:

```java
} catch (Refusal refusal) {
    throw refusal;
} catch (Exception e) {
```

To catch it with `@ExceptionCatch`, name both classes, because `value` replaces the default:

```java
@ExceptionCatch(value = {Exception.class, Refusal.class},
        defaultValue = "false")
```

## Where Old Links Went {#moved}

If you followed an old link, find the former heading here.

| Page | Former heading |
|---|---|
| This page | [Annotation Attributes](#basic-usage){#annotation-attributes .moved-anchor}, [Catching Specific Exceptions](#basic-usage){#catching-specific-exceptions .moved-anchor}, [Silent Mode](#basic-usage){#silent-mode .moved-anchor}, [Error Reports](#basic-usage){#error-reports .moved-anchor}, [Default Return Values](#default-values){#default-return-values .moved-anchor}, [Custom Exception Handlers](#handler){#custom-exception-handlers .moved-anchor}, [Method Requirements](#not-applied){#method-requirements .moved-anchor}, [Complete Example](#basic-usage){#complete-example .moved-anchor}, [See Also](#basic-usage){#see-also .moved-anchor} |
| When the Database Fails | [Failed SQL Statements](../essentials/data/errors#sql-cause){#failed-sql-statements .moved-anchor} |
