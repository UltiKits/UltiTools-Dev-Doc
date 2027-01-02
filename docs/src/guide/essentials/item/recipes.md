---
description: "Add crafting recipes with RecipeService. UltiTools removes them when the module unloads and adds them again after /minecraft:reload."
---

# Registering Recipes

<Badge type="info" text="7.10+" /> Add crafting recipes with `RecipeService`. The framework removes them when the module unloads or the external plugin disconnects, and adds them again after the server owner runs `/minecraft:reload`.

## Adding a recipe {#register}

<<< @/../examples/src/main/java/com/ultikits/docs/items/CompassRecipe.java

This class is a [bean](../../advanced/ioc-container), so it is created while the module loads. An external plugin can also get the service in `onEnable()`:

```java
UltiToolsAPI.connect(this);
RecipeService recipes = UltiToolsAPI.getBeanRegistry(this).getBean(RecipeService.class);
```

- Call every method on the server thread.
- Furnace, stonecutter and all other Bukkit recipes work too.
- Do not change the recipe object after registering it. It is used again after a reload.
- Register while loading where possible. With players online, every added or removed recipe makes the server save all of them and send its data again.

`recipes.unregister(key)` removes a recipe you added. To replace a recipe, unregister the old one first.

## Registration failures {#failures}

| Exception | Cause |
|---|---|
| `IllegalStateException` | The key is in use, the owner was unloaded, or the call is not on the server thread |
| `IllegalArgumentException` | The recipe has no key, or the server does not accept it |

An uncaught exception makes the module fail to load or the external plugin fail to connect.

A data pack may use the same key. Data packs load first when the server starts, so your registration fails. Catch `IllegalStateException` if you can work without the recipe. If the same key first appears during a reload, the recipe of the data pack stays and a warning is logged. Yours returns once the key is free.

## Crafters {#crafters}

A crafter remembers its last result. After you remove or replace a recipe:

- If the key now leads to a special recipe such as book copying, the crafter stops to protect the ingredients.
- A crafter that tried the ingredients before you added the recipe still treats them as not craftable.

Ask the server owner to run `/minecraft:reload`. This command also drops recipes that other plugins added directly through Bukkit. If those plugins do not add them again, restart the server. A player with an open crafting table has to place the ingredients again to see the change.

## Using Bukkit directly {#bukkit}

When you switch to `RecipeService`, delete your own reload listener. Otherwise the same key is registered twice.

If you still call `Bukkit.addRecipe` or `removeRecipe` directly while players are online, call `Bukkit.savePlayers()` first. Otherwise players can lose recent advancements. Do not remove recipes while the server is stopping. `/minecraft:reload` also drops recipes added this way, and the framework does not add them again.
